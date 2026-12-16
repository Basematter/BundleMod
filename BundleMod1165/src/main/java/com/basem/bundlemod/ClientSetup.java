package com.basem.bundlemod;

import net.minecraft.item.ItemModelsProperties;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only setup, kept in its own class so that the common mod class never exposes client-only
 * types (ClientWorld/LivingEntity in the item property getter lambda) in its method signatures.
 */
@OnlyIn(Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    public static void clientSetup(FMLClientSetupEvent event) {
        MinecraftForge.EVENT_BUS.register(new ClientEventHandler());
        event.enqueueWork(() -> ItemModelsProperties.registerProperty(BundleMod.BUNDLE_ITEM,
                new ResourceLocation(BundleMod.MOD_ID, "filled"),
                (stack, world, entity) -> BundleItem.isEmpty(stack) ? 0.0F : 1.0F));
    }
}
