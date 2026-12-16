package com.basem.bundlemod;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/**
 * Bundle Mod for Minecraft 1.19.2 (Forge 43.x).
 *
 * <p>Minecraft 1.19.2 still ships the complete vanilla Bundle implementation
 * ({@code net.minecraft.world.item.BundleItem}, {@code BundleTooltip},
 * {@code ClientBundleTooltip} and all textures), but the item was never given a
 * creative tab ({@code Item.category == null}) or a recipe, so it is only
 * obtainable through commands. This mod restores normal access:</p>
 *
 * <ul>
 *     <li>puts the vanilla {@code minecraft:bundle} into the vanilla Tools
 *         creative tab right after Fire Charge, and makes it searchable;</li>
 *     <li>adds both a classic recipe (2 string + 6 rabbit hide) and a modern
 *         recipe (1 string + 1 leather) with recipe-unlock advancements;</li>
 *     <li>restores the blue creative-tab name line in the tooltip of the bundle
 *         (vanilla 1.19.2 shows it only in the search tab; a client event adds
 *         it for the player inventory / hotbar on category tabs, matching the
 *         1.20.1 behaviour).</li>
 * </ul>
 */
@Mod(BundleMod.MOD_ID)
public final class BundleMod {
    public static final String MOD_ID = "bundlemod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BundleMod() {
        // QoL: handheld bundle right-click pickup of dropped item entities (works on both sides).
        MinecraftForge.EVENT_BUS.addListener(BundlePickupHandler::onRightClickItem);
        if (FMLEnvironment.dist.isClient()) {
            BundleClientSetup.install();
            MinecraftForge.EVENT_BUS.register(ClientTooltipHandler.class);
        }
    }
}
