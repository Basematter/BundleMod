package com.basem.bundlemod;

import com.mojang.logging.LogUtils;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Bundle Mod for Minecraft 1.20.1 (Forge / NeoForge).
 *
 * <p>Minecraft 1.20.1 already ships the complete Bundle item, its storage logic and its
 * slot-grid tooltip, but hides the item behind the {@code bundle} experimental data pack:
 * without the experiment there is no recipe and the item is missing from the creative
 * inventory. This mod restores normal access without enabling any experiment flag:</p>
 *
 * <ul>
 *     <li>puts the vanilla {@code minecraft:bundle} item into the Tools &amp; Utilities
 *         creative tab (right after Fire Charge, the same position vanilla uses when the
 *         experiment is enabled);</li>
 *     <li>adds both the classic 1.21.1 recipe (2 string + 6 rabbit hide) and the modern
 *         1.21.2+ recipe (1 string + 1 leather) in the {@code bundlemod} data pack, so no
 *         experimental data pack is required.</li>
 * </ul>
 *
 * <p>Everything else shown in the tooltip is vanilla 1.20.1: the slot grid, stack counts,
 * the blocked "X" slots when full, the {@code used/64} readout, the blue fullness bar on
 * the item icon, the search-tab creative-tab line ("Tools &amp; Utilities") and bundle
 * capacity rules are already implemented by {@code net.minecraft.world.item.BundleItem}
 * and {@code ClientBundleTooltip}.</p>
 */
@Mod(BundleMod.MOD_ID)
public final class BundleMod {
    public static final String MOD_ID = "bundlemod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BundleMod() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(BundleMod::onBuildCreativeTabContents);
        // QoL: handheld bundle right-click pickup of dropped item entities (works on both sides).
        MinecraftForge.EVENT_BUS.addListener(BundlePickupHandler::onRightClickItem);
    }

    /**
     * Adds the vanilla bundle to the Tools &amp; Utilities tab. If the vanilla bundle
     * experimental data pack is enabled, the item is already present and the event does
     * nothing, avoiding a duplicate entry.
     */
    private static void onBuildCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) {
            return;
        }

        ItemStack bundle = new ItemStack(Items.BUNDLE);
        if (event.getEntries().contains(bundle)) {
            return;
        }

        // putAfter() places the bundle directly after Fire Charge (falling back to the end
        // of the tab if Fire Charge is absent, e.g. in a heavily modified pack).
        event.getEntries().putAfter(
                new ItemStack(Items.FIRE_CHARGE),
                bundle,
                CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS
        );
    }
}
