package com.basem.bundlemod;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

/**
 * Handheld bundle ground pickup for Minecraft 1.19.2 (QoL, requested by the user):
 * while holding a bundle, right-clicking while aiming at a dropped item entity in reach stores
 * as many items as fit from that entity directly into the bundle instead of dumping the bundle's
 * contents. If no dropped item is targeted the vanilla {@code BundleItem#use} (dump all) is left
 * untouched.
 */
public final class BundlePickupHandler {
    private static final double REACH = 4.5D;

    private BundlePickupHandler() {
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack held = event.getItemStack();
        if (player == null || level == null || held == null || !(held.getItem() instanceof BundleItem)) {
            return;
        }
        ItemEntity target = findAimedItemEntity(level, player);
        if (target == null) {
            // No dropped item aimed at: let the vanilla bundle use() dump the contents as usual.
            return;
        }
        // Consume the click on both sides so the vanilla dump-all use() never runs.
        event.setCanceled(true);
        if (!level.isClientSide) {
            ItemStack entityStack = target.getItem();
            int moved = BundleSupport.add(held, entityStack);
            if (moved > 0) {
                entityStack.shrink(moved);
                if (entityStack.isEmpty()) {
                    target.discard();
                } else {
                    target.setItem(entityStack);
                }
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F,
                        ((level.random.nextFloat() - level.random.nextFloat()) * 0.7F + 1.0F) * 2.0F);
                player.awardStat(Stats.ITEM_USED.get(held.getItem()));
            }
            // If nothing fits, the click is still consumed and the bundle is not dumped.
        }
    }

    /** Finds the dropped item entity the player is aiming at (4.5 blocks, not behind a solid block). */
    private static ItemEntity findAimedItemEntity(Level level, Player player) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(REACH));
        BlockHitResult blockHit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double limitSq = REACH * REACH;
        if (blockHit.getType() != HitResult.Type.MISS) {
            limitSq = blockHit.getLocation().distanceToSqr(eye);
        }
        AABB searchBox = new AABB(eye, end).inflate(1.0D);
        ItemEntity best = null;
        double bestSq = limitSq;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, searchBox,
                e -> e.isAlive() && !e.getItem().isEmpty())) {
            AABB box = item.getBoundingBox().inflate(0.35D);
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isPresent()) {
                double distSq = hit.get().distanceToSqr(eye);
                if (distSq < bestSq) {
                    bestSq = distSq;
                    best = item;
                }
            }
        }
        return best;
    }
}
