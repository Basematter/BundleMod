package com.basem.bundlemod;

import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.item.ItemExpireEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;

@Mod(BundleMod.MOD_ID)
public class BundleMod {
    public static final String MOD_ID = "bundlemod";
    public static final Logger LOGGER = LogManager.getLogger();

    private static final String PROTOCOL_VERSION = "1";

    public static BundleItem BUNDLE_ITEM;

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public BundleMod() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::doClientStuff);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void setup(final FMLCommonSetupEvent event) {
        int id = 0;
        CHANNEL.registerMessage(id++, BundleClickPacket.class,
                BundleClickPacket::encode,
                BundleClickPacket::decode,
                BundleClickPacket::handle);
        // Note: there is deliberately no creative-mode sync packet. In 1.16.5 the creative cursor is a
        // client-side concept and the client CreativeCraftingListener already forwards changed player
        // inventory slots to the server when player.container.detectAndSendChanges() runs. Setting the
        // server-side cursor in creative mode made the server drop a duplicate bundle when the screen closed.
        LOGGER.info("BundleMod (1.16.5) setup complete");
    }

    private void doClientStuff(final FMLClientSetupEvent event) {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT) {
            ClientSetup.clientSetup(event);
        }
    }

    /**
     * Server-side authoritative handling of a bundle right-click in a normal (server-synced) container.
     */
    public static void handleServerBundleClick(ServerPlayerEntity player, int windowId, int slotId) {
        if (player == null) {
            return;
        }
        Container container = player.openContainer;
        if (windowId != container.windowId) {
            return;
        }
        if (slotId < 0 || slotId >= container.inventorySlots.size()) {
            return;
        }
        Slot slot = container.getSlot(slotId);
        if (slot == null || !slot.isEnabled() || !slot.canTakeStack(player)) {
            return;
        }
        ItemStack cursor = player.inventory.getItemStack();
        if (cursor == null) {
            cursor = ItemStack.EMPTY;
        }
        ItemStack slotStack = slot.getStack();
        boolean cursorBundle = cursor.getItem() instanceof BundleItem && cursor.getCount() == 1;
        boolean slotBundle = slotStack.getItem() instanceof BundleItem && slotStack.getCount() == 1;
        if (!cursorBundle && !slotBundle) {
            return;
        }

        BundleInteraction.Result result = BundleInteraction.interact(cursor, slotStack, slot::isItemValid);
        if (!result.handled) {
            return;
        }

        if (!ItemStack.areItemStacksEqual(slotStack, result.slotStack)) {
            slot.putStack(result.slotStack);
        }
        if (!ItemStack.areItemStacksEqual(cursor, result.cursorStack)) {
            player.inventory.setItemStack(result.cursorStack);
        }
        if (result.inserted || result.removed) {
            // 1.16.5 has no bundle sound events; use vanilla fallbacks.
            player.world.playSound(null, player.getPosX(), player.getPosY(), player.getPosZ(),
                    SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS,
                    0.8F, 0.8F + player.world.rand.nextFloat() * 0.4F);
        }

        container.detectAndSendChanges();
        player.updateHeldItem();
    }

    /**
     * Dropping contents when a bundle item entity despawns (approximates 1.20.1 Item#onDestroyed,
     * which also drops the contents of container items that are destroyed).
     */
    @SubscribeEvent
    public void onItemExpire(ItemExpireEvent event) {
        ItemEntity entity = event.getEntityItem();
        if (entity == null || entity.world.isRemote) {
            return;
        }
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof BundleItem)) {
            return;
        }
        List<ItemStack> contents = BundleItem.getContents(stack);
        if (contents.isEmpty()) {
            return;
        }
        for (ItemStack stored : contents) {
            entity.entityDropItem(stored, 0.5F);
        }
        if (stack.getTag() != null) {
            stack.getTag().remove(BundleItem.TAG_ITEMS);
            if (stack.getTag().isEmpty()) {
                stack.setTag(null);
            }
        }
    }

    @Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class RegistryEvents {
        @SubscribeEvent
        public static void onItemsRegistry(final RegistryEvent.Register<Item> event) {
            BUNDLE_ITEM = new BundleItem(new Item.Properties().group(ItemGroup.TOOLS).maxStackSize(1));
            BUNDLE_ITEM.setRegistryName(new ResourceLocation(MOD_ID, "bundle"));
            event.getRegistry().register(BUNDLE_ITEM);
        }
    }
}
