package com.basem.bundlemod;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Client-side tooltip hook that mirrors Minecraft 1.20.1's blue creative-tab
 * label on Minecraft 1.19.2.
 *
 * <p>Vanilla 1.19.2 already inserts the blue category name in
 * {@code CreativeModeInventoryScreen.renderTooltip} while the search tab is
 * selected (using {@code Item.getCategory()}, which is now the Tools tab for the
 * bundle). On normal category tabs it does not. This handler adds the same line
 * when the creative inventory is open, the search tab is not selected and the
 * hovered slot is not a creative inventory slot, i.e. for the player inventory
 * and hotbar.</p>
 */
public final class ClientTooltipHandler {
    private static final String HOVERED_SLOT_OFFICIAL = "hoveredSlot";
    private static final String HOVERED_SLOT_SRG = "f_97734_";

    private static Field hoveredSlotField;
    private static boolean lookedUp;

    private ClientTooltipHandler() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.BUNDLE)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof CreativeModeInventoryScreen screen)) {
            return;
        }
        // The search tab already gets the blue line from vanilla (see class javadoc).
        if (screen.getSelectedTab() == CreativeModeTab.TAB_SEARCH.getId()) {
            return;
        }
        Slot hovered = getHoveredSlot(screen);
        if (hovered == null || !hovered.hasItem() || !hovered.getItem().is(Items.BUNDLE)) {
            return;
        }
        // Category tab + hovering a creative inventory grid slot: no blue line (same as 1.20.1).
        if (hovered.getClass().getName().contains("CustomCreativeSlot")) {
            return;
        }
        List<Component> tooltip = event.getToolTip();
        if (tooltip == null) {
            return;
        }
        Component label = Component.translatable("itemGroup.tools").withStyle(ChatFormatting.BLUE);
        for (Component line : tooltip) {
            if (line.getString().equals(label.getString())) {
                return; // never duplicate
            }
        }
        // Title stays at index 0; the bundle slot-grid image is inserted at component
        // index 1 by vanilla's tooltip renderer, so the blue line ends up right below
        // the grid and above the grey "x/64" line (same order as 1.20.1).
        tooltip.add(Math.min(1, tooltip.size()), label);
    }

    private static Slot getHoveredSlot(CreativeModeInventoryScreen screen) {
        try {
            if (!lookedUp) {
                lookedUp = true;
                Class<?> abstractScreen = Class.forName("net.minecraft.client.gui.screens.inventory.AbstractContainerScreen");
                for (String name : new String[]{HOVERED_SLOT_OFFICIAL, HOVERED_SLOT_SRG}) {
                    try {
                        Field f = abstractScreen.getDeclaredField(name);
                        if (f.getType() == Slot.class) {
                            f.setAccessible(true);
                            hoveredSlotField = f;
                            break;
                        }
                    } catch (NoSuchFieldException ignored) {
                        // try next candidate
                    }
                }
                if (hoveredSlotField == null) {
                    BundleMod.LOGGER.warn("[bundlemod] Could not locate AbstractContainerScreen.hoveredSlot; blue label will only be available on the search tab.");
                }
            }
            return hoveredSlotField == null ? null : (Slot) hoveredSlotField.get(screen);
        } catch (Throwable t) {
            return null;
        }
    }
}
