package com.basem.bundlemod;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.screen.inventory.CreativeScreen;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.gui.GuiUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-side behaviour of the 1.16.5 bundle backport:
 *  - right-click interactions in container screens (1.20.1 semantics). Survival / regular containers are handled
 *    authoritatively by the server (BundleClickPacket). Inside the 1.16.5 creative screen the client is
 *    authoritative: real player.container slots are modified locally and forwarded by the client-side
 *    CreativeCraftingListener when player.container.detectAndSendChanges() runs, the client cursor is only ever
 *    changed locally (the 1.16.5 server cursor stays empty in creative mode), and creative tab/search virtual
 *    slots are never modified.
 *  - a self-drawn tooltip reproducing the 1.20.1 ClientBundleTooltip layout (title, 18x20 slot grid from
 *    textures/gui/container/bundle.png, first-slot highlight, blocked slots at 64/64, blue creative-tab source
 *    line and the gray capacity line) inside the vanilla tooltip background (dark purple + purple gradient
 *    border, square cut-corner style).
 */
@OnlyIn(Dist.CLIENT)
public class ClientEventHandler {
    private static final ResourceLocation TOOLTIP_TEXTURE = new ResourceLocation(BundleMod.MOD_ID, "textures/gui/container/bundle.png");

    // Tooltip sprites (UVs identical to 1.20.1 ClientBundleTooltip.Texture, texture is 128x128).
    private static final int TEX_SIZE = 128;
    private static final int SLOT_X = 0, SLOT_Y = 0, SLOT_W = 18, SLOT_H = 20;
    private static final int BLOCKED_SLOT_Y = 40;
    private static final int BORDER_VERTICAL_X = 0, BORDER_VERTICAL_Y = 18, BORDER_VERTICAL_W = 1, BORDER_VERTICAL_H = 20;
    private static final int BORDER_H_TOP_Y = 20;
    private static final int BORDER_H_BOTTOM_Y = 60;
    private static final int BORDER_CORNER_TOP_X = 0, BORDER_CORNER_TOP_Y = 20;
    private static final int BORDER_CORNER_BOTTOM_X = 0, BORDER_CORNER_BOTTOM_Y = 60;

    private static final int SLOT_STRIDE_X = 18;
    private static final int SLOT_STRIDE_Y = 20;

    // Vanilla tooltip colors (1.16.5 GuiUtils.drawHoveringText defaults / 1.20.1 TooltipRenderUtil).
    private static final int TOOLTIP_BG = 0xF0100010;
    private static final int TOOLTIP_BORDER_START = 0x505000FF;
    private static final int TOOLTIP_BORDER_END = 0x5028007F;
    private static final int TOOLTIP_Z = 400;
    private static final int TITLE_COLOR = 0xFFFFFF;
    private static final int GRAY_COLOR = 0xAAAAAA;
    private static final int BLUE_COLOR = 0x5555FF;

    // Suppresses the matching mouse-release after a right-click we consumed (vanilla ContainerScreen.mouseReleased
    // would otherwise perform a PICKUP with the non-empty cursor and place the bundle into the clicked slot).
    private static boolean swallowRelease = false;

    // ==================================================================
    // Right-click interaction
    // ==================================================================

    @SubscribeEvent
    public void onMouseClicked(GuiScreenEvent.MouseClickedEvent.Pre event) {
        if (event.getButton() != 1) {
            return;
        }
        // A new right-click starts here: drop any stale release-suppression flag from an earlier click.
        swallowRelease = false;
        if (!(event.getGui() instanceof ContainerScreen)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        ContainerScreen<?> screen = (ContainerScreen<?>) event.getGui();
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || !slot.isEnabled() || !slot.canTakeStack(mc.player)) {
            return;
        }
        ItemStack cursor = mc.player.inventory.getItemStack();
        if (cursor == null) {
            cursor = ItemStack.EMPTY;
        }
        ItemStack slotStack = slot.getStack();
        boolean cursorBundle = !cursor.isEmpty() && cursor.getItem() instanceof BundleItem && cursor.getCount() == 1;
        boolean slotBundle = !slotStack.isEmpty() && slotStack.getItem() instanceof BundleItem && slotStack.getCount() == 1;
        if (!cursorBundle && !slotBundle) {
            return;
        }

        if (screen instanceof CreativeScreen) {
            handleCreativeClick(event, mc, (CreativeScreen) screen, slot, cursor, slotStack, cursorBundle);
            return;
        }

        // Survival / regular container: the server recomputes the interaction from its own state.
        event.setCanceled(true);
        swallowRelease = true;
        BundleMod.CHANNEL.sendToServer(new BundleClickPacket(screen.getContainer().windowId, slot.slotNumber));
    }

    private void handleCreativeClick(GuiScreenEvent.MouseClickedEvent.Pre event, Minecraft mc, CreativeScreen screen,
                                     Slot slot, ItemStack cursor, ItemStack slotStack, boolean cursorBundle) {
        // Every right click that involves a bundle in the creative screen is consumed.
        event.setCanceled(true);
        // Also consume the matching mouse release: ContainerScreen.mouseReleased would otherwise treat a
        // non-empty cursor as a normal PICKUP on release (placing the bundle into the just-emptied slot).
        swallowRelease = true;

        boolean inventoryTab = screen.getSelectedTabIndex() == ItemGroup.INVENTORY.getIndex();
        boolean virtualSlot = !inventoryTab && slot.slotNumber >= 0 && slot.slotNumber < 45;
        boolean playerInventorySlot = slot.inventory == mc.player.inventory;

        if (virtualSlot) {
            // Creative tab / search tab virtual slots are infinite: never modify the slot itself.
            // Only a bundle held on the cursor absorbs a copy of the hovered creative item; cursor change is
            // client-only and no packet is sent.
            if (cursorBundle && !slotStack.isEmpty()) {
                ItemStack newCursor = cursor.copy();
                int added = BundleItem.add(newCursor, slotStack.copy());
                if (added > 0) {
                    mc.player.inventory.setItemStack(newCursor);
                    playLocalSound(mc.player, SoundEvents.ENTITY_ITEM_PICKUP);
                }
            }
            return;
        }

        if (!playerInventorySlot) {
            // Crafting grid / result / trash and other special slots: consumed, no change.
            return;
        }

        // Real player-inventory slot:
        //  - INVENTORY tab slots are CreativeScreen$CreativeSlot wrappers around client player.container slots;
        //    slot.putStack writes through to player.container's backing inventory;
        //  - creative tab hotbar slots (45..53) write straight into player.inventory.
        // mc.player.container.detectAndSendChanges() notifies the CreativeCraftingListener registered by
        // CreativeScreen, which sends CCreativeInventoryActionPacket for every changed player.container slot.
        // The server-side cursor is never touched (1.16.5 creative cursor is a client-only concept).
        ItemStack oldCursor = cursor.copy();
        ItemStack oldSlot = slotStack.copy();
        BundleInteraction.Result result = BundleInteraction.interact(cursor, slotStack, slot::isItemValid);
        if (!result.handled) {
            return;
        }

        if (!ItemStack.areItemStacksEqual(oldSlot, result.slotStack)) {
            slot.putStack(result.slotStack);
        }
        if (!ItemStack.areItemStacksEqual(oldCursor, result.cursorStack)) {
            mc.player.inventory.setItemStack(result.cursorStack);
        }
        mc.player.container.detectAndSendChanges();

        if (result.inserted || result.removed) {
            playLocalSound(mc.player, SoundEvents.ENTITY_ITEM_PICKUP);
        }
    }

    @SubscribeEvent
    public void onMouseReleased(GuiScreenEvent.MouseReleasedEvent.Pre event) {
        if (event.getButton() == 1 && swallowRelease) {
            swallowRelease = false;
            event.setCanceled(true);
        }
    }

    private static void playLocalSound(PlayerEntity player, SoundEvent sound) {
        if (player != null) {
            player.playSound(sound, 0.8F, 0.8F + player.world.rand.nextFloat() * 0.4F);
        }
    }

    // ==================================================================
    // Tooltip
    // ==================================================================

    @SubscribeEvent
    public void onTooltipPre(RenderTooltipEvent.Pre event) {
        ItemStack stack = event.getStack();
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof BundleItem)) {
            return;
        }
        event.setCanceled(true);
        renderBundleTooltip(event.getMatrixStack(), event.getFontRenderer(), event.getX(), event.getY(),
                event.getScreenWidth(), event.getScreenHeight(), stack);
    }

    private void renderBundleTooltip(MatrixStack matrix, FontRenderer font, int mouseX, int mouseY, int screenWidth, int screenHeight, ItemStack bundle) {
        Minecraft mc = Minecraft.getInstance();

        String title = bundle.getDisplayName().getString();
        if (title == null || title.isEmpty()) {
            title = new TranslationTextComponent("item.bundlemod.bundle").getString();
        }
        List<ItemStack> items = BundleItem.getContents(bundle);
        int weight = BundleItem.getContentWeight(bundle);
        String capacityText = weight + "/" + BundleItem.MAX_WEIGHT;
        boolean full = weight >= BundleItem.MAX_WEIGHT;
        boolean showSource = shouldShowSourceLabel(mc);
        String sourceText = showSource ? ItemGroup.TOOLS.getGroupName().getString() : "";

        int count = items.size();
        int gridCols = Math.max(2, (int) Math.ceil(Math.sqrt((double) (count + 1))));
        int gridRows = (int) Math.ceil((double) (count + 1) / (double) gridCols);
        int gridW = gridCols * SLOT_STRIDE_X + 2;
        int gridH = gridRows * SLOT_STRIDE_Y + 2;

        int titleW = font.getStringWidth(title);
        int capW = font.getStringWidth(capacityText);
        int sourceW = showSource ? font.getStringWidth(sourceText) : 0;
        int contentW = Math.max(Math.max(titleW, gridW), Math.max(capW, sourceW));

        // Vanilla line layout (line height 10): title at y, grid at y+10, blue source line, capacity line.
        final int lineH = 10;
        int gridY = lineH;
        int labelY = gridY + gridH;
        int capY = labelY + (showSource ? lineH : 0);
        int contentH = capY + 9;

        // Vanilla tooltip positioning (same math as GuiUtils.drawHoveringText).
        int tooltipX = mouseX + 12;
        if (tooltipX + contentW + 4 > screenWidth) {
            tooltipX = mouseX - 16 - contentW;
            if (tooltipX < 4) {
                tooltipX = 4;
            }
        }
        int tooltipY = mouseY - 12;
        if (tooltipY < 4) {
            tooltipY = 4;
        } else if (tooltipY + contentH + 4 > screenHeight) {
            tooltipY = screenHeight - contentH - 4;
        }
        if (tooltipX + contentW + 4 > screenWidth) {
            tooltipX = Math.max(4, screenWidth - contentW - 4);
        }
        if (tooltipY < 4) {
            tooltipY = 4;
        }

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);

        // Vanilla tooltip background: dark purple fill + purple gradient border, cut corners (square style).
        // Drawn at z = 400 like GuiUtils.drawHoveringText, so underlying GUI items are covered properly.
        matrix.push();
        Matrix4f mat = matrix.getLast().getMatrix();
        drawVanillaTooltipBackground(mat, tooltipX, tooltipY, contentW, contentH);

        // All 2D tooltip content is drawn at the same z = 400 (like vanilla text) so it passes the depth test
        // on top of the background.
        matrix.translate(0.0D, 0.0D, (double) TOOLTIP_Z);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);

        // Title: white, left aligned at the tooltip origin.
        font.drawStringWithShadow(matrix, title, (float) tooltipX, (float) tooltipY, TITLE_COLOR);

        // Slot grid (x, y + 10).
        int gridX = tooltipX;
        int gridYAbs = tooltipY + gridY;
        mc.getTextureManager().bindTexture(TOOLTIP_TEXTURE);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        List<int[]> itemPositions = new ArrayList<>();
        for (int row = 0; row < gridRows; row++) {
            for (int col = 0; col < gridCols; col++) {
                int index = row * gridCols + col;
                int slotX = gridX + col * SLOT_STRIDE_X + 1;
                int slotY = gridYAbs + row * SLOT_STRIDE_Y + 1;
                if (index >= count) {
                    if (full) {
                        blit(matrix, slotX, slotY, SLOT_X, BLOCKED_SLOT_Y, SLOT_W, SLOT_H);
                    } else {
                        blit(matrix, slotX, slotY, SLOT_X, SLOT_Y, SLOT_W, SLOT_H);
                    }
                } else {
                    blit(matrix, slotX, slotY, SLOT_X, SLOT_Y, SLOT_W, SLOT_H);
                    itemPositions.add(new int[]{index, slotX, slotY});
                }
            }
        }

        // Border (identical sprite layout to 1.20.1 ClientBundleTooltip#drawBorder).
        int rightEdge = gridX + gridCols * SLOT_STRIDE_X + 1;
        int bottomEdge = gridYAbs + gridRows * SLOT_STRIDE_Y;
        blit(matrix, gridX, gridYAbs, BORDER_CORNER_TOP_X, BORDER_CORNER_TOP_Y, 1, 1);
        blit(matrix, rightEdge, gridYAbs, BORDER_CORNER_TOP_X, BORDER_CORNER_TOP_Y, 1, 1);
        for (int col = 0; col < gridCols; col++) {
            blit(matrix, gridX + 1 + col * SLOT_STRIDE_X, gridYAbs, 0, BORDER_H_TOP_Y, SLOT_STRIDE_X, 1);
            blit(matrix, gridX + 1 + col * SLOT_STRIDE_X, bottomEdge, 0, BORDER_H_BOTTOM_Y, SLOT_STRIDE_X, 1);
        }
        for (int row = 0; row < gridRows; row++) {
            blit(matrix, gridX, gridYAbs + row * SLOT_STRIDE_Y + 1, BORDER_VERTICAL_X, BORDER_VERTICAL_Y, BORDER_VERTICAL_W, BORDER_VERTICAL_H);
            blit(matrix, rightEdge, gridYAbs + row * SLOT_STRIDE_Y + 1, BORDER_VERTICAL_X, BORDER_VERTICAL_Y, BORDER_VERTICAL_W, BORDER_VERTICAL_H);
        }
        blit(matrix, gridX, bottomEdge, BORDER_CORNER_BOTTOM_X, BORDER_CORNER_BOTTOM_Y, 1, 1);
        blit(matrix, rightEdge, bottomEdge, BORDER_CORNER_BOTTOM_X, BORDER_CORNER_BOTTOM_Y, 1, 1);

        // Items, counts, durability bars. ItemRenderer works in absolute RenderSystem coordinates
        // (z = 100 + zLevel), so the model-view is pushed 400 units towards the viewer to render the icons
        // above the tooltip background.
        ItemRenderer itemRenderer = mc.getItemRenderer();
        if (!itemPositions.isEmpty()) {
            RenderSystem.pushMatrix();
            RenderSystem.translatef(0.0F, 0.0F, (float) TOOLTIP_Z);
            for (int[] pos : itemPositions) {
                int index = pos[0];
                int slotX = pos[1];
                int slotY = pos[2];
                ItemStack item = items.get(index);
                if (item.isEmpty()) {
                    continue;
                }
                RenderSystem.enableDepthTest();
                itemRenderer.renderItemAndEffectIntoGUI(item, slotX + 1, slotY + 1);
                itemRenderer.renderItemOverlayIntoGUI(font, item, slotX + 1, slotY + 1, null);
            }
            RenderSystem.popMatrix();
        }

        // First-slot highlight: 1.20.1 renderSlotHighlight (16x16 white 50% overlay drawn above the item).
        for (int[] pos : itemPositions) {
            if (pos[0] == 0) {
                int slotX = pos[1];
                int slotY = pos[2];
                matrix.push();
                matrix.translate(0.0D, 0.0D, 150.0D);
                AbstractGui.fill(matrix, slotX + 1, slotY + 1, slotX + 17, slotY + 17, 0x80FFFFFF);
                matrix.pop();
            }
        }

        // Blue creative-tab source line (if applicable), then the gray capacity line.
        if (showSource) {
            font.drawStringWithShadow(matrix, sourceText, (float) tooltipX, (float) (tooltipY + labelY), BLUE_COLOR);
        }
        font.drawStringWithShadow(matrix, capacityText, (float) tooltipX, (float) (tooltipY + capY), GRAY_COLOR);

        matrix.pop();

        // Restore a sane state for whatever runs after tooltip rendering.
        RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableTexture();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    /**
     * Vanilla tooltip background, copied from Forge 1.16.5 GuiUtils.drawHoveringText / 1.20.1 TooltipRenderUtil:
     * dark purple fill (0xF0100010) with one-pixel cut corners and a purple gradient border
     * (0x505000FF top/left to 0x5028007F bottom/right).
     */
    private static void drawVanillaTooltipBackground(Matrix4f mat, int x, int y, int width, int height) {
        int z = TOOLTIP_Z;
        GuiUtils.drawGradientRect(mat, z, x - 3, y - 4, x + width + 3, y - 3, TOOLTIP_BG, TOOLTIP_BG);
        GuiUtils.drawGradientRect(mat, z, x - 3, y + height + 3, x + width + 3, y + height + 4, TOOLTIP_BG, TOOLTIP_BG);
        GuiUtils.drawGradientRect(mat, z, x - 3, y - 3, x + width + 3, y + height + 3, TOOLTIP_BG, TOOLTIP_BG);
        GuiUtils.drawGradientRect(mat, z, x - 4, y - 3, x - 3, y + height + 3, TOOLTIP_BG, TOOLTIP_BG);
        GuiUtils.drawGradientRect(mat, z, x + width + 3, y - 3, x + width + 4, y + height + 3, TOOLTIP_BG, TOOLTIP_BG);
        GuiUtils.drawGradientRect(mat, z, x - 3, y - 3 + 1, x - 3 + 1, y + height + 3 - 1, TOOLTIP_BORDER_START, TOOLTIP_BORDER_END);
        GuiUtils.drawGradientRect(mat, z, x + width + 2, y - 3 + 1, x + width + 3, y + height + 3 - 1, TOOLTIP_BORDER_START, TOOLTIP_BORDER_END);
        GuiUtils.drawGradientRect(mat, z, x - 3, y - 3, x + width + 3, y - 3 + 1, TOOLTIP_BORDER_START, TOOLTIP_BORDER_START);
        GuiUtils.drawGradientRect(mat, z, x - 3, y + height + 2, x + width + 3, y + height + 3, TOOLTIP_BORDER_END, TOOLTIP_BORDER_END);
    }

    /**
     * 1.20.1 CreativeModeInventoryScreen#getTooltipFromContainerItem hides the blue creative-tab source labels
     * only when the player is on a category tab AND hovering a creative item slot. Everywhere else (search tab,
     * hotbar, player inventory, survival screens, creative "Survival Inventory" tab) the label is shown.
     */
    private static boolean shouldShowSourceLabel(Minecraft mc) {
        Screen screen = mc.currentScreen;
        if (screen instanceof CreativeScreen) {
            CreativeScreen creative = (CreativeScreen) screen;
            int selected = creative.getSelectedTabIndex();
            boolean categoryTab = selected != ItemGroup.SEARCH.getIndex() && selected != ItemGroup.INVENTORY.getIndex();
            Slot hovered = creative.getSlotUnderMouse();
            if (categoryTab && hovered != null && hovered.slotNumber >= 0 && hovered.slotNumber < 45) {
                return false;
            }
        }
        return true;
    }

    private static void blit(MatrixStack matrix, int x, int y, int u, int v, int w, int h) {
        AbstractGui.blit(matrix, x, y, w, h, (float) u, (float) v, w, h, TEX_SIZE, TEX_SIZE);
    }
}
