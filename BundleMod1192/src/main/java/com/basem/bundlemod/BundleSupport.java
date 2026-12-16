package com.basem.bundlemod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Standalone re-implementation of the vanilla 1.19.2 BundleItem storage helpers
 * ({@code add} / {@code getWeight} / {@code getContentWeight} are private there), used by the
 * handheld ground-pickup feature. The NBT layout ("Items" list of ItemStack compounds, newest first)
 * and the weight rules match the vanilla 1.19.2 BundleItem exactly:
 *  - 64-stackable item = 1, 16-stackable = 4, unstackable = 64;
 *  - a bundle weighs 4 + its own contents;
 *  - a bee nest / beehive with bees weighs 64;
 *  - items rejected by {@code Item#canFitInsideContainerItems()} (shulker boxes) cannot be stored;
 *  - non-bundle stacks merge with an existing matching stack, which is moved to the front.
 */
public final class BundleSupport {
    public static final int MAX_WEIGHT = 64;
    private static final int BUNDLE_IN_BUNDLE_WEIGHT = 4;
    private static final String TAG_ITEMS = "Items";

    private BundleSupport() {
    }

    public static int getContentWeight(ItemStack bundle) {
        if (bundle == null || bundle.isEmpty()) {
            return 0;
        }
        CompoundTag tag = bundle.getTag();
        if (tag == null || !tag.contains(TAG_ITEMS, Tag.TAG_LIST)) {
            return 0;
        }
        ListTag list = tag.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
        int total = 0;
        for (int i = 0; i < list.size(); i++) {
            ItemStack stored = ItemStack.of(list.getCompound(i));
            if (!stored.isEmpty()) {
                total += getWeight(stored) * stored.getCount();
            }
        }
        return total;
    }

    public static int getWeight(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        if (stack.is(Items.BUNDLE)) {
            return BUNDLE_IN_BUNDLE_WEIGHT + getContentWeight(stack);
        }
        if ((stack.is(Items.BEEHIVE) || stack.is(Items.BEE_NEST)) && stack.hasTag()) {
            CompoundTag blockEntity = stack.getTagElement("BlockEntityTag");
            if (blockEntity != null && !blockEntity.getList("Bees", Tag.TAG_COMPOUND).isEmpty()) {
                return MAX_WEIGHT;
            }
        }
        int maxStack = stack.getMaxStackSize();
        return maxStack <= 0 ? MAX_WEIGHT : MAX_WEIGHT / maxStack;
    }

    /**
     * Stores up to {@code toAdd.getCount()} items from {@code toAdd} into {@code bundle}.
     * Mutates the bundle's NBT only; the caller is responsible for shrinking/removing the source stack.
     *
     * @return the number of items actually moved (0..toAdd.getCount())
     */
    public static int add(ItemStack bundle, ItemStack toAdd) {
        if (bundle == null || bundle.isEmpty() || !bundle.is(Items.BUNDLE) || bundle.getCount() != 1) {
            return 0;
        }
        if (toAdd == null || toAdd.isEmpty() || !toAdd.getItem().canFitInsideContainerItems()) {
            return 0;
        }
        int unitWeight = getWeight(toAdd);
        if (unitWeight <= 0) {
            return 0;
        }
        int toMove = Math.min(toAdd.getCount(), (MAX_WEIGHT - getContentWeight(bundle)) / unitWeight);
        if (toMove <= 0) {
            return 0;
        }
        CompoundTag tag = bundle.getOrCreateTag();
        ListTag items;
        if (tag.contains(TAG_ITEMS, Tag.TAG_LIST)) {
            items = tag.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
        } else {
            items = new ListTag();
            tag.put(TAG_ITEMS, items);
        }
        int matchIndex = -1;
        if (!toAdd.is(Items.BUNDLE)) {
            for (int i = 0; i < items.size(); i++) {
                ItemStack existing = ItemStack.of(items.getCompound(i));
                if (ItemStack.isSameItemSameTags(existing, toAdd)) {
                    matchIndex = i;
                    break;
                }
            }
        }
        if (matchIndex >= 0) {
            CompoundTag oldEntry = items.getCompound(matchIndex);
            ItemStack merged = ItemStack.of(oldEntry);
            merged.grow(toMove);
            CompoundTag newEntry = new CompoundTag();
            merged.save(newEntry);
            items.remove(matchIndex);
            items.add(0, newEntry);
        } else {
            ItemStack copy = toAdd.copy();
            copy.setCount(toMove);
            CompoundTag newEntry = new CompoundTag();
            copy.save(newEntry);
            items.add(0, newEntry);
        }
        return toMove;
    }
}
