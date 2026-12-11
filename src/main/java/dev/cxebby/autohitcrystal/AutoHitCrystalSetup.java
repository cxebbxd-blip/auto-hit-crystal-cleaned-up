package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.HashMap;
import java.util.Map;

final class AutoHitCrystalSetup {
    private static final int PLACEMENT_RETRY = 6;
    private static final int CHANGE_BASE_TICKS = 2;
    private static final int FIRST_CRYSTAL_GRACE = 6;
    private final Map<BlockPos, Long> retryBaseAfter = new HashMap<>();
    private BlockHitResult floorHit;
    private BlockPos floorCell;
    private BlockPos base;
    private boolean inCrystalLoop;
    private boolean builtHere;
    private BlockPos handledItemUse;
    private long lastFloorTick = Long.MIN_VALUE;
    private int floorTicks;
    private BlockPos lastFloorCandidate;
    private long nextSwitch;
    private long nextPlace;

    AutoHitCrystalSetup(Minecraft c, HitResult initialAim, long now, AutoHitCrystalSettings s, boolean directCrystal) {
        inCrystalLoop = directCrystal;
        if (initialAim instanceof EntityHitResult hit && hit.getEntity() instanceof EndCrystal) {
            base = hit.getEntity().blockPosition().below();
        } else if (initialAim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos support = AutoHitCrystalTargeting.supportAt(c, hit);
            if ((s.preferExistingBase() || directCrystal) && AutoHitCrystalTargeting.validBase(c, support)) base = support;
            else rememberFloor(c, hit);
        }
        nextSwitch = now + s.switchDelayTicks();
        nextPlace = now + s.basePlaceDelayTicks();
    }

    static boolean canStart(Minecraft c, HitResult aim, AutoHitCrystalSettings s) {
        if (AutoHitCrystalController.slot(c, Items.END_CRYSTAL) < 0) return false;
        if (aim instanceof EntityHitResult e) return e.getEntity() instanceof EndCrystal;
        if (!(aim instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos support = AutoHitCrystalTargeting.supportAt(c, hit);
        if (chargedAnchor(c, support)) return false;
        if (AutoHitCrystalTargeting.validBase(c, support) && s.preferExistingBase())
            return !s.checkPlace() || AutoHitCrystalTargeting.crystalAt(c, support) != null
                || AutoHitCrystalTargeting.spaceForCrystalAfterClearing(c, support);
        if (AutoHitCrystalController.slot(c, Items.OBSIDIAN) < 0) return false;
        BlockPlaceContext placement = placement(c, hit);
        return placement.canPlace() && c.level.getWorldBorder().isWithinBounds(placement.getClickedPos())
            && (!s.checkPlace() || clearForSetup(c, placement.getClickedPos()));
    }

    boolean ready(AutoHitCrystalController session, AutoCrystalLoop crystals, Minecraft c, AutoHitCrystalSettings s, HitResult aim, long now) {
        retryBaseAfter.values().removeIf(deadline -> deadline <= now);
        if (crystals.ownsSword()) return true;
        if (AutoHitCrystalController.slot(c, Items.END_CRYSTAL) < 0) {
            if (!inCrystalLoop) session.returnBorrowedObsidian(c);
            return inCrystalLoop;
        }
        if (aim instanceof EntityHitResult entity && entity.getEntity() instanceof EndCrystal crystal) {
            return handoff(session, crystals, c, s, now, crystal.blockPosition().below());
        }
        BlockHitResult hit = aim instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK
            ? block : null;
        if (hit == null || !hit.getBlockPos().equals(handledItemUse)) handledItemUse = null;
        BlockPos support = hit == null ? null : AutoHitCrystalTargeting.supportAt(c, hit);
        if (support != null && AutoHitCrystalTargeting.validBase(c, support)
                && (s.preferExistingBase() || inCrystalLoop || support.equals(base))) {
            return handoff(session, crystals, c, s, now, support);
        }
        if (base == null && !inCrystalLoop && crystals.aimedAtBase(c, aim)) {
            return handoff(session, crystals, c, s, now, crystals.rememberedBase());
        }
        if (base == null && inCrystalLoop) {
            if (hit == null || !canChangeFloor(c, hit, s)) return true;
            inCrystalLoop = false;
            rememberFloor(c, hit);
        }
        if (base != null) {
            if (AutoHitCrystalTargeting.validBase(c, base)) {
                if (!inCrystalLoop) return handoff(session, crystals, c, s, now, base);
                if (crystals.aimedAtBase(c, aim) || hit == null || !canChangeFloor(c, hit, s)) return true;
                boolean firstCrystal = builtHere && !crystals.sawCrystalAt(base);
                BlockPos newCell = placement(c, hit).getClickedPos();
                if (!heldOnNewFloor(now, newCell, firstCrystal)) return true;
            } else if (retryBaseAfter.containsKey(base)) {
                return inCrystalLoop;
            } else if (hit == null || !legalFloor(c, hit, s)) {
                hit = visibleFoundation(c, base, aim, s);
                if (hit == null) return inCrystalLoop;
            }
            base = null;
            inCrystalLoop = false;
            builtHere = false;
            rememberFloor(c, hit);
        }
        if (hit != null && legalFloor(c, hit, s)) {
            if (floorCell != null && !floorCell.equals(placement(c, hit).getClickedPos())
                    && !heldOnNewFloor(now, placement(c, hit).getClickedPos(), false)) return false;
            rememberFloor(c, hit);
        } else {
            if (floorCell == null) return false;
            hit = visibleFoundation(c, floorCell, aim, s);
            if (hit == null) return false;
        }
        if (!select(session, c, s, Items.OBSIDIAN, now) || now < nextPlace || retryBaseAfter.containsKey(floorCell)) return false;
        if (s.autoHitCrystalClickSimulation()) AutoHitCrystalClicks.right(c);
        if (!AutoHitCrystalController.passes(s.basePlaceChancePercent())) return false;
        boolean conditionalUse = AutoHitCrystalUsePriority.hasItemUse(c, hit);
        int obsidianCount = c.player.getMainHandItem().getCount();
        nextPlace = now + s.basePlaceDelayTicks();
        retryBaseAfter.put(floorCell, now + PLACEMENT_RETRY);
        if (AutoHitCrystalPlatform.useOn(c, hit)) {
            if (conditionalUse && !AutoHitCrystalTargeting.validBase(c, floorCell)
                    && c.player.getMainHandItem().getCount() == obsidianCount) {
                handledItemUse = hit.getBlockPos().immutable();
                return false;
            }
            builtHere = true;
            base = floorCell;
        }
        return false;
    }

    private boolean heldOnNewFloor(long now, BlockPos cell, boolean firstCrystal) {
        if (lastFloorTick != now) {
            boolean continuous = lastFloorTick == now - 1 && (!firstCrystal || cell.equals(lastFloorCandidate));
            floorTicks = continuous ? floorTicks + 1 : 1;
            lastFloorCandidate = cell.immutable();
            lastFloorTick = now;
        }
        return floorTicks >= (firstCrystal ? FIRST_CRYSTAL_GRACE : CHANGE_BASE_TICKS);
    }

    private BlockHitResult visibleFoundation(Minecraft c, BlockPos cell, HitResult aim, AutoHitCrystalSettings s) {
        if (!AutoHitCrystalTargeting.stillAiming(c, cell, null, aim)) return null;
        BlockHitResult face = cell.equals(floorCell) ? AutoHitCrystalTargeting.placementFace(c, floorHit) : null;
        if (face == null) face = AutoHitCrystalTargeting.supportFaceBelow(c, cell);
        return face != null && placement(c, face).getClickedPos().equals(cell) && legalFloor(c, face, s) ? face : null;
    }

    private boolean canChangeFloor(Minecraft c, BlockHitResult hit, AutoHitCrystalSettings s) {
        return s.basePlaceChancePercent() > 0 && s.switchChancePercent() > 0
            && AutoHitCrystalController.slot(c, Items.OBSIDIAN) >= 0 && legalFloor(c, hit, s);
    }

    private boolean legalFloor(Minecraft c, BlockHitResult hit, AutoHitCrystalSettings s) {
        if (hit.getBlockPos().equals(handledItemUse) || chargedAnchor(c, AutoHitCrystalTargeting.supportAt(c, hit))) return false;
        if ((inCrystalLoop || floorHit == null || !floorHit.getBlockPos().equals(hit.getBlockPos()))
                && AutoHitCrystalUsePriority.deferDuringSetup(c, hit)) return false;
        BlockPlaceContext context = placement(c, hit);
        BlockPos cell = context.getClickedPos();
        return context.canPlace() && c.level.getWorldBorder().isWithinBounds(cell)
            && c.level.isUnobstructed(Blocks.OBSIDIAN.defaultBlockState(), cell, CollisionContext.placementContext(c.player))
            && (c.level.isEmptyBlock(cell.above()) || AutoHitCrystalTargeting.isFire(c, cell.above()))
            && (!s.checkPlace() || clearForSetup(c, cell));
    }

    private void rememberFloor(Minecraft c, BlockHitResult hit) {
        floorHit = hit;
        floorCell = placement(c, hit).getClickedPos().immutable();
    }

    private boolean handoff(AutoHitCrystalController session, AutoCrystalLoop crystals, Minecraft c, AutoHitCrystalSettings s, long now,
                            BlockPos target) {
        if (!target.equals(base)) builtHere = false;
        base = target.immutable();
        if (inCrystalLoop) {
            crystals.rememberBase(base);
            return true;
        }
        boolean ready = select(session, c, s, Items.END_CRYSTAL, now);
        inCrystalLoop = c.player.getMainHandItem().is(Items.END_CRYSTAL);
        if (inCrystalLoop) crystals.rememberBase(base);
        return ready;
    }

    boolean isSettingUp() {
        return !inCrystalLoop;
    }

    static BlockPos tapBase(Minecraft c, BlockHitResult hit, AutoHitCrystalSettings s) {
        BlockPos support = AutoHitCrystalTargeting.supportAt(c, hit);
        return s.preferExistingBase() && AutoHitCrystalTargeting.validBase(c, support) ? support : placement(c, hit).getClickedPos();
    }

    private boolean select(AutoHitCrystalController session, Minecraft c, AutoHitCrystalSettings s, Item item, long now) {
        if (c.player.getMainHandItem().is(item)) return true;
        int slot = AutoHitCrystalController.slot(c, item);
        if (slot < 0 || now < nextSwitch || !AutoHitCrystalController.passes(s.switchChancePercent())) return false;
        session.select(c, slot);
        nextSwitch = now + s.switchDelayTicks();
        return false;
    }

    private static BlockPlaceContext placement(Minecraft c, BlockHitResult hit) {
        return new BlockPlaceContext(c.player, InteractionHand.MAIN_HAND, new ItemStack(Items.OBSIDIAN), hit);
    }

    private static boolean clearForSetup(Minecraft c, BlockPos cell) {
        return (c.level.isEmptyBlock(cell.above()) || AutoHitCrystalTargeting.isFire(c, cell.above()))
            && c.level.getEntities((Entity) null, new AABB(cell), entity -> !(entity instanceof ItemEntity)).isEmpty();
    }

    private static boolean chargedAnchor(Minecraft c, BlockPos pos) {
        var state = c.level.getBlockState(pos);
        return state.is(Blocks.RESPAWN_ANCHOR) && state.getValue(RespawnAnchorBlock.CHARGE) > 0;
    }
}
