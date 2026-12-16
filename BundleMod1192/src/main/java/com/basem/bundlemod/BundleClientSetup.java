package com.basem.bundlemod;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Client-side creative inventory integration for Minecraft 1.19.2.
 *
 * <p>1.19.2 has no {@code CreativeModeTabs} registry and Forge 43.x has no
 * creative-tab content event, so the vanilla static {@link CreativeModeTab}
 * objects are augmented directly:</p>
 *
 * <ul>
 *     <li>{@code Item.category} of {@code minecraft:bundle} is set to
 *         {@link CreativeModeTab#TAB_TOOLS}. That makes vanilla's
 *         {@code Item#allowedIn} accept the bundle in the Tools tab and in the
 *         search tab, and it also enables vanilla's own blue
 *         {@code itemGroup.tools} line in the search-tab tooltip.</li>
 *     <li>The Tools tab entry in {@link CreativeModeTab#TABS} (index 8) is
 *         replaced by a thin wrapper tab whose {@code fillItemList} first
 *         delegates to the original Tools tab and then places the bundle right
 *         after the Fire Charge, exactly where the 1.20.1 mod puts it.</li>
 * </ul>
 */
public final class BundleClientSetup {
    private static final String CATEGORY_FIELD_OFFICIAL = "category";
    private static final String CATEGORY_FIELD_SRG = "f_41377_";
    private static boolean installed;

    private BundleClientSetup() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;

        final CreativeModeTab originalTools = CreativeModeTab.TAB_TOOLS;
        setBundleCategory(originalTools);

        CreativeModeTab replacement = new CreativeModeTab(originalTools.getId(), "tools") {
            @Override
            public ItemStack makeIcon() {
                return new ItemStack(Items.IRON_AXE);
            }

            @Override
            public void fillItemList(NonNullList<ItemStack> items) {
                originalTools.fillItemList(items);
                insertBundleAfterFireCharge(items);
            }
        };
        replacement.setRecipeFolderName(originalTools.getRecipeFolderName());
        replacement.setBackgroundSuffix(originalTools.getBackgroundSuffix());
        replacement.setEnchantmentCategories(originalTools.getEnchantmentCategories());

        // Forge's CreativeModeTab(int, String) constructor calls addGroupSafe(id, this)
        // and already writes the new tab into TABS; assign again defensively.
        CreativeModeTab.TABS[originalTools.getId()] = replacement;

        BundleMod.LOGGER.info("[bundlemod] Installed Tools creative tab replacement (id={}, folder={})",
                originalTools.getId(), originalTools.getRecipeFolderName());
    }

    /**
     * Sets the (private final) {@code Item.category} of the vanilla bundle to the
     * Tools tab. Resolved by official name in dev and by SRG name in production,
     * with a type-based fallback so it does not depend on one naming scheme.
     */
    private static void setBundleCategory(CreativeModeTab tab) {
        Item bundle = Items.BUNDLE;
        Field target = null;
        for (String name : new String[]{CATEGORY_FIELD_OFFICIAL, CATEGORY_FIELD_SRG}) {
            try {
                Field f = Item.class.getDeclaredField(name);
                if (f.getType() == CreativeModeTab.class) {
                    target = f;
                    break;
                }
            } catch (NoSuchFieldException ignored) {
                // try next candidate
            }
        }
        if (target == null) {
            for (Field f : Item.class.getDeclaredFields()) {
                if (f.getType() == CreativeModeTab.class) {
                    target = f;
                    break;
                }
            }
        }
        if (target == null) {
            BundleMod.LOGGER.error("[bundlemod] Could not locate Item.category; bundle will not appear in the search tab or show the blue tab label.");
            return;
        }
        try {
            target.setAccessible(true);
            target.set(bundle, tab);
            BundleMod.LOGGER.info("[bundlemod] Set Item.category of minecraft:bundle to {} via field '{}'", tab, target.getName());
        } catch (Throwable t) {
            BundleMod.LOGGER.error("[bundlemod] Failed to set Item.category of minecraft:bundle", t);
        }
    }

    /**
     * Removes any existing bundle stacks and inserts one directly after the
     * Fire Charge (or at the end if Fire Charge is not part of the tab, which
     * would only happen with heavy modpacks).
     */
    static void insertBundleAfterFireCharge(NonNullList<ItemStack> items) {
        List<ItemStack> rebuilt = new ArrayList<>(items.size() + 1);
        boolean bundleInserted = false;
        boolean fireChargeSeen = false;
        for (ItemStack stack : items) {
            if (stack.is(Items.BUNDLE)) {
                continue; // drop duplicates / stale entries; we re-add one below
            }
            rebuilt.add(stack);
            if (!fireChargeSeen && stack.is(Items.FIRE_CHARGE)) {
                fireChargeSeen = true;
                rebuilt.add(new ItemStack(Items.BUNDLE));
                bundleInserted = true;
            }
        }
        if (!bundleInserted) {
            BundleMod.LOGGER.warn("[bundlemod] Fire Charge not found in the Tools tab; appending bundle at the end.");
            rebuilt.add(new ItemStack(Items.BUNDLE));
        }
        items.clear();
        items.addAll(rebuilt);
    }
}
