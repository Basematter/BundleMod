package com.basem.bundlemod;

import net.minecraft.item.ItemStack;

import java.util.function.Predicate;

/**
 * Shared, side-independent implementation of the 1.20.1 bundle right-click interaction
 * (BundleItem#overrideStackedOnOther / overrideOtherStackedOnMe).
 *
 * 1.20.1 order of evaluation when clicking a slot with SECONDARY (right click):
 *   1. if the carried (cursor) stack is a bundle (count 1):
 *        - slot empty        -> take one stored stack out and place it into the slot
 *        - slot has an item  -> store as many of the slot items into the bundle as fit
 *   2. else if the slot stack is a bundle (count 1) and the slot may be modified:
 *        - cursor empty      -> take one stored stack out into the cursor
 *        - cursor has items  -> store as many cursor items into the bundle as fit
 * Both paths consume the click even when nothing could be moved.
 */
public final class BundleInteraction {
    private BundleInteraction() {
    }

    public static final class Result {
        public final boolean handled;
        public final ItemStack cursorStack;
        public final ItemStack slotStack;
        public final boolean inserted;
        public final boolean removed;

        public Result(boolean handled, ItemStack cursorStack, ItemStack slotStack, boolean inserted, boolean removed) {
            this.handled = handled;
            this.cursorStack = cursorStack;
            this.slotStack = slotStack;
            this.inserted = inserted;
            this.removed = removed;
        }
    }

    /**
     * @param cursorIn     the carried stack (player.inventory.getItemStack())
     * @param slotIn       the stack in the hovered slot
     * @param slotAccepts  Slot#isItemValid test, used when placing a removed stack into an empty slot
     */
    public static Result interact(ItemStack cursorIn, ItemStack slotIn, Predicate<ItemStack> slotAccepts) {
        ItemStack cursor = cursorIn == null || cursorIn.isEmpty() ? ItemStack.EMPTY : cursorIn.copy();
        ItemStack slot = slotIn == null || slotIn.isEmpty() ? ItemStack.EMPTY : slotIn.copy();

        boolean handled = false;
        boolean inserted = false;
        boolean removedOne = false;

        if (!cursor.isEmpty() && cursor.getItem() instanceof BundleItem && cursor.getCount() == 1) {
            // --- carried bundle is stacked on the slot (overrideStackedOnOther) ---
            handled = true;
            if (slot.isEmpty()) {
                ItemStack removed = BundleItem.removeOne(cursor);
                if (!removed.isEmpty()) {
                    if (slotAccepts.test(removed)) {
                        slot = removed;
                        removedOne = true;
                    } else {
                        // Slot refuses the stack: put it back into the bundle (1.20.1 re-adds leftovers).
                        BundleItem.add(cursor, removed);
                    }
                }
            } else if (BundleItem.canFitInsideContainerItems(slot)) {
                int moved = BundleItem.add(cursor, slot);
                if (moved > 0) {
                    inserted = true;
                    slot.shrink(moved);
                    if (slot.isEmpty()) {
                        slot = ItemStack.EMPTY;
                    }
                }
            }
        } else if (!slot.isEmpty() && slot.getItem() instanceof BundleItem && slot.getCount() == 1) {
            // --- carried items are stacked on the bundle in the slot (overrideOtherStackedOnMe) ---
            handled = true;
            if (cursor.isEmpty()) {
                ItemStack removed = BundleItem.removeOne(slot);
                if (!removed.isEmpty()) {
                    cursor = removed;
                    removedOne = true;
                }
            } else {
                int moved = BundleItem.add(slot, cursor);
                if (moved > 0) {
                    inserted = true;
                    cursor.shrink(moved);
                    if (cursor.isEmpty()) {
                        cursor = ItemStack.EMPTY;
                    }
                }
            }
        }

        return new Result(handled, cursor, slot, inserted, removedOne);
    }
}
