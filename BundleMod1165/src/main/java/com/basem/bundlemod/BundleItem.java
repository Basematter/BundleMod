package com.basem.bundlemod;

import net.minecraft.block.Blocks;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.stats.Stats;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Bundle item for Minecraft 1.16.5, modelled after the vanilla 1.20.1 BundleItem.
 *
 * Storage format (NBT): root compound key "Items" (list of compound ItemStack tags),
 * newest stack first. Weight rules (identical to 1.20.1):
 *   - bundle          : 4 + content weight
 *   - bee nest/hive   : 64 if BlockEntityTag.Bees is non-empty
 *   - anything else   : 64 / maxStackSize  (64-stackable = 1, 16-stackable = 4, unstackable = 64)
 *   - shulker boxes   : cannot be stored
 * Additional rule required by this backport: at most 16 empty bundles may be stored in one bundle.
 */
public class BundleItem extends Item {
    public static final String TAG_ITEMS = "Items";
    public static final int MAX_WEIGHT = 64;
    public static final int BUNDLE_IN_BUNDLE_WEIGHT = 4;
    public static final int MAX_EMPTY_BUNDLES = 16;
    /** Mth.color(0.4F, 0.4F, 1.0F) from 1.20.1. */
    public static final int BAR_COLOR = 0x6666FF;

    public BundleItem(Item.Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------
    // Weight / capacity
    // ------------------------------------------------------------------

    /** Total weight of everything stored inside the given bundle (0 if none). */
    public static int getContentWeight(ItemStack bundle) {
        int total = 0;
        for (ItemStack stored : getContents(bundle)) {
            total += getWeight(stored) * stored.getCount();
        }
        return total;
    }

    public static int getWeight(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        if (stack.getItem() instanceof BundleItem) {
            return BUNDLE_IN_BUNDLE_WEIGHT + getContentWeight(stack);
        }
        if ((stack.getItem() == Blocks.BEEHIVE.asItem() || stack.getItem() == Blocks.BEE_NEST.asItem()) && stack.hasTag()) {
            CompoundNBT blockEntityTag = stack.getChildTag("BlockEntityTag");
            if (blockEntityTag != null && !blockEntityTag.getList("Bees", Constants.NBT.TAG_COMPOUND).isEmpty()) {
                return MAX_WEIGHT;
            }
        }
        int maxStack = stack.getMaxStackSize();
        return maxStack <= 0 ? MAX_WEIGHT : MAX_WEIGHT / maxStack;
    }

    /** 1.20.1 Item#canFitInsideContainerItems: shulker boxes are rejected. */
    public static boolean canFitInsideContainerItems(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return !(item instanceof BlockItem && ((BlockItem) item).getBlock() instanceof ShulkerBoxBlock);
    }

    /** Returns a fresh list of the stored stacks (copies are read from NBT). */
    public static List<ItemStack> getContents(ItemStack bundle) {
        List<ItemStack> list = new ArrayList<>();
        if (bundle == null || bundle.isEmpty()) {
            return list;
        }
        CompoundNBT tag = bundle.getTag();
        if (tag == null || !tag.contains(TAG_ITEMS, Constants.NBT.TAG_LIST)) {
            return list;
        }
        ListNBT items = tag.getList(TAG_ITEMS, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            ItemStack stored = ItemStack.read(items.getCompound(i));
            if (!stored.isEmpty()) {
                list.add(stored);
            }
        }
        return list;
    }

    public static boolean isEmpty(ItemStack bundle) {
        return getContentWeight(bundle) <= 0;
    }

    private static int countEmptyBundles(ItemStack bundle) {
        int count = 0;
        for (ItemStack stored : getContents(bundle)) {
            if (stored.getItem() instanceof BundleItem && getContentWeight(stored) == 0) {
                count += stored.getCount();
            }
        }
        return count;
    }

    /**
     * Tries to add items of {@code toAdd} into {@code bundle}. Mutates {@code bundle} only.
     *
     * @return the number of items actually moved into the bundle (0..toAdd.getCount()).
     */
    public static int add(ItemStack bundle, ItemStack toAdd) {
        if (bundle == null || bundle.isEmpty() || !(bundle.getItem() instanceof BundleItem) || bundle.getCount() != 1) {
            return 0;
        }
        if (toAdd == null || toAdd.isEmpty() || !canFitInsideContainerItems(toAdd)) {
            return 0;
        }
        int currentWeight = getContentWeight(bundle);
        int unitWeight = getWeight(toAdd);
        if (unitWeight <= 0) {
            return 0;
        }
        int toMove = Math.min(toAdd.getCount(), (MAX_WEIGHT - currentWeight) / unitWeight);

        if (toAdd.getItem() instanceof BundleItem && getContentWeight(toAdd) == 0) {
            // 1.16.5 backport rule: at most 16 empty bundles inside a bundle.
            toMove = Math.min(toMove, MAX_EMPTY_BUNDLES - countEmptyBundles(bundle));
        }
        if (toMove <= 0) {
            return 0;
        }

        CompoundNBT tag = bundle.getOrCreateTag();
        ListNBT items;
        if (tag.contains(TAG_ITEMS, Constants.NBT.TAG_LIST)) {
            items = tag.getList(TAG_ITEMS, Constants.NBT.TAG_COMPOUND);
        } else {
            items = new ListNBT();
            tag.put(TAG_ITEMS, items);
        }

        // Bundles never merge with an existing entry (1.20.1 getMatchingItem returns empty for bundles).
        int matchIndex = -1;
        if (!(toAdd.getItem() instanceof BundleItem)) {
            for (int i = 0; i < items.size(); i++) {
                ItemStack existing = ItemStack.read(items.getCompound(i));
                if (isSameItemSameTags(existing, toAdd)) {
                    matchIndex = i;
                    break;
                }
            }
        }

        if (matchIndex >= 0) {
            CompoundNBT oldEntry = items.getCompound(matchIndex);
            ItemStack merged = ItemStack.read(oldEntry);
            merged.grow(toMove);
            CompoundNBT newEntry = merged.write(new CompoundNBT());
            items.remove(matchIndex);
            items.add(0, newEntry);
        } else {
            ItemStack copy = toAdd.copy();
            copy.setCount(toMove);
            items.add(0, copy.write(new CompoundNBT()));
        }
        tag.put(TAG_ITEMS, items);
        return toMove;
    }

    /** Removes and returns the first (most recently stored) stack of the bundle. */
    public static ItemStack removeOne(ItemStack bundle) {
        if (bundle == null || bundle.isEmpty() || !(bundle.getItem() instanceof BundleItem)) {
            return ItemStack.EMPTY;
        }
        CompoundNBT tag = bundle.getTag();
        if (tag == null || !tag.contains(TAG_ITEMS, Constants.NBT.TAG_LIST)) {
            return ItemStack.EMPTY;
        }
        ListNBT items = tag.getList(TAG_ITEMS, Constants.NBT.TAG_COMPOUND);
        if (items.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = ItemStack.read(items.getCompound(0));
        items.remove(0);
        if (items.isEmpty()) {
            tag.remove(TAG_ITEMS);
        } else {
            tag.put(TAG_ITEMS, items);
        }
        if (tag.isEmpty()) {
            bundle.setTag(null);
        }
        return removed;
    }

    /**
     * Drops every stored stack in front of the player and clears the bundle contents.
     * Items are spawned only on the logical server. Returns true if the bundle had an "Items" tag.
     */
    public static boolean dropContents(ItemStack bundle, PlayerEntity player) {
        if (bundle == null || bundle.isEmpty()) {
            return false;
        }
        CompoundNBT tag = bundle.getTag();
        if (tag == null || !tag.contains(TAG_ITEMS, Constants.NBT.TAG_LIST)) {
            return false;
        }
        if (!player.world.isRemote) {
            ListNBT items = tag.getList(TAG_ITEMS, Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                ItemStack stored = ItemStack.read(items.getCompound(i));
                if (!stored.isEmpty()) {
                    // Toss the stored stacks slightly forward (user request: do not pile them up at the feet,
                    // but also do not let them fly all over the place): spawn just in front of the player and
                    // give a modest forward/upward velocity with a tiny random spread per stack.
                    double lookX = player.getLookVec().x;
                    double lookZ = player.getLookVec().z;
                    double spreadX = (player.world.rand.nextDouble() - 0.5D) * 0.12D;
                    double spreadZ = (player.world.rand.nextDouble() - 0.5D) * 0.12D;
                    ItemEntity dropped = new ItemEntity(player.world,
                            player.getPosX() + lookX * 0.3D, player.getPosY() + 0.35D, player.getPosZ() + lookZ * 0.3D, stored);
                    dropped.setMotion(lookX * 0.30D + spreadX, 0.12D + player.world.rand.nextDouble() * 0.06D, lookZ * 0.30D + spreadZ);
                    dropped.setDefaultPickupDelay();
                    player.world.addEntity(dropped);
                }
            }
        }
        tag.remove(TAG_ITEMS);
        if (tag.isEmpty()) {
            bundle.setTag(null);
        }
        return true;
    }

    private static boolean isSameItemSameTags(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty() || a.getItem() != b.getItem()) {
            return false;
        }
        CompoundNBT tagA = a.getTag();
        CompoundNBT tagB = b.getTag();
        if (tagA == null) {
            return tagB == null;
        }
        return tagB != null && tagA.equals(tagB);
    }

    // ------------------------------------------------------------------
    // Behaviour
    // ------------------------------------------------------------------

    /**
     * Creative tab placement: in the vanilla 1.16.5 "Tools" tab (ItemGroup.TOOLS; renamed to
     * "Tools & Utilities"/"工具与实用物品" by this mod's language files) the bundle is inserted right after
     * the fire charge, matching its 1.20.1 position. It is also listed in the search tab.
     */
    @Override
    public void fillItemGroup(ItemGroup group, NonNullList<ItemStack> items) {
        if (group == ItemGroup.TOOLS) {
            for (ItemStack existing : items) {
                if (existing.getItem() == this) {
                    return;
                }
            }
            int fireChargeIndex = -1;
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).getItem() == Items.FIRE_CHARGE) {
                    fireChargeIndex = i;
                    break;
                }
            }
            if (fireChargeIndex >= 0) {
                items.add(fireChargeIndex + 1, new ItemStack(this));
            } else {
                items.add(new ItemStack(this));
            }
        } else if (group == ItemGroup.SEARCH) {
            items.add(new ItemStack(this));
        }
    }

    /** Using the bundle in the air (right click / use key) drops all of its contents. */
    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, PlayerEntity playerIn, Hand handIn) {
        ItemStack stack = playerIn.getHeldItem(handIn);

        // QoL (1.21.2+ style): while holding the bundle, right-clicking a dropped item entity in reach
        // absorbs it (as much as fits) directly into the bundle instead of dropping the bundle's contents.
        ItemEntity target = findAimedItemEntity(worldIn, playerIn);
        if (target != null) {
            if (!worldIn.isRemote) {
                ItemStack entityStack = target.getItem();
                int moved = add(stack, entityStack);
                if (moved > 0) {
                    entityStack.shrink(moved);
                    if (entityStack.isEmpty()) {
                        target.remove();
                    } else {
                        target.setItem(entityStack);
                    }
                    worldIn.playSound(null, playerIn.getPosX(), playerIn.getPosY(), playerIn.getPosZ(),
                            SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS,
                            0.2F, ((worldIn.rand.nextFloat() - worldIn.rand.nextFloat()) * 0.7F + 1.0F) * 2.0F);
                    playerIn.addStat(Stats.ITEM_USED.get(this));
                    return ActionResult.resultSuccess(stack);
                }
                // Aiming at a dropped item but nothing fits: consume the click, do not drop the contents.
                return ActionResult.resultFail(stack);
            }
            playerIn.addStat(Stats.ITEM_USED.get(this));
            return ActionResult.resultSuccess(stack);
        }

        if (dropContents(stack, playerIn)) {
            if (!worldIn.isRemote) {
                worldIn.playSound(null, playerIn.getPosX(), playerIn.getPosY(), playerIn.getPosZ(),
                        SoundEvents.ITEM_BUCKET_EMPTY, SoundCategory.PLAYERS,
                        0.8F, 0.8F + worldIn.rand.nextFloat() * 0.4F);
            }
            playerIn.addStat(Stats.ITEM_USED.get(this));
            return ActionResult.resultSuccess(stack);
        }
        return ActionResult.resultFail(stack);
    }

    /**
     * Finds the dropped item entity the player is currently aiming at (within 4.5 blocks, not behind a block).
     * Used by the handheld bundle pickup feature; runs on both sides so the client does not drop contents when
     * aiming at a drop.
     */
    @Nullable
    private static ItemEntity findAimedItemEntity(World world, PlayerEntity player) {
        Vector3d eye = player.getEyePosition(1.0F);
        Vector3d look = player.getLookVec();
        double reach = 4.5D;
        Vector3d end = eye.add(look.scale(reach));
        BlockRayTraceResult blockHit = world.rayTraceBlocks(new RayTraceContext(eye, end,
                RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
        double limitSq = reach * reach;
        if (blockHit.getType() != RayTraceResult.Type.MISS) {
            limitSq = blockHit.getHitVec().squareDistanceTo(eye);
        }
        AxisAlignedBB searchBox = new AxisAlignedBB(eye, end).grow(1.0D);
        ItemEntity best = null;
        double bestSq = limitSq;
        for (ItemEntity item : world.getEntitiesWithinAABB(ItemEntity.class, searchBox,
                e -> e.isAlive() && e.getItem() != null && !e.getItem().isEmpty())) {
            AxisAlignedBB box = item.getBoundingBox().grow(0.35D);
            java.util.Optional<Vector3d> hit = box.rayTrace(eye, end);
            if (hit.isPresent()) {
                double distSq = hit.get().squareDistanceTo(eye);
                if (distSq < bestSq) {
                    bestSq = distSq;
                    best = item;
                }
            }
        }
        return best;
    }

    // --- 1.16.5 durability-bar hooks (rendered by ItemRenderer.renderItemOverlayIntoGUI) ---

    private static int getBarWidthFor(ItemStack stack) {
        return Math.min(1 + 12 * getContentWeight(stack) / MAX_WEIGHT, 13);
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return getContentWeight(stack) > 0;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1.0D - (double) getBarWidthFor(stack) / 13.0D;
    }

    @Override
    public int getRGBDurabilityForDisplay(ItemStack stack) {
        return BAR_COLOR;
    }

    // ------------------------------------------------------------------
    // Tooltip (only used as a fallback; the client renders the 1.20.1-style
    // bundle tooltip itself in ClientEventHandler when this mod is installed).
    // ------------------------------------------------------------------

    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<ITextComponent> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        tooltip.add(new StringTextComponent(getContentWeight(stack) + "/" + MAX_WEIGHT).mergeStyle(TextFormatting.GRAY));
    }
}
