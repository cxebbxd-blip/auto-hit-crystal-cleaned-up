package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.function.Function;

final class AutoHitCrystalTargeting {
    private AutoHitCrystalTargeting() {}

    static HitResult aim(Minecraft client) {
        return client.player.raycastHitResult(1.0F, client.player);
    }

    static boolean isFire(Minecraft client, BlockPos pos) {
        var state = client.level.getBlockState(pos);
        return state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE);
    }

    /** Fire can be selected by its own thin outline even when the player is aiming at the floor. */
    static BlockPos supportAt(Minecraft client, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        return isFire(client, pos) ? pos.below() : pos;
    }

    static boolean validBase(Minecraft client, BlockPos base) {
        var state = client.level.getBlockState(base);
        return state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK);
    }

    static boolean stillAiming(Minecraft client, BlockPos base, AABB crystalBounds) {
        return stillAiming(client, base, crystalBounds, aim(client));
    }

    static boolean stillAiming(Minecraft client, BlockPos base, AABB crystalBounds, HitResult aimed) {
        if (aimed == null) return false;
        if (isBlockHit(aimed, base)) return true;
        if (isBlockHit(aimed, base.above()) && isFire(client, base.above())) return true;
        if (aimed instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof EndCrystal crystal
                && crystal.blockPosition().below().equals(base)) return true;

        // While the server removes and replaces the crystal the same crosshair may
        // temporarily see a block or a player behind it. Test where the view ray
        // enters the previous volume relative to the first current obstruction.
        AABB volume = crystalBounds != null ? crystalBounds
                : EntityTypes.END_CRYSTAL.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(base.above()));
        Vec3 eyes = client.player.getEyePosition();
        // Placement and breaking have different vanilla reaches; each action checks its own range.
        double reach = Math.max(client.player.blockInteractionRange(), client.player.entityInteractionRange());
        Vec3 end = eyes.add(client.player.getViewVector(1.0F).scale(reach));
        Vec3 entry = viewEntry(volume, eyes, end);
        if (entry == null) return false;
        if (aimed.getType() != HitResult.Type.MISS)
            return eyes.distanceToSqr(entry) < eyes.distanceToSqr(aimed.getLocation());

        // Vanilla can report MISS for a foreground entity outside attack reach but inside block reach.
        // The short segment to the remembered volume still has to be clear in that case.
        if (entry.equals(eyes)) return true;
        return blockRay(client, eyes, entry).getType() == HitResult.Type.MISS
            && firstEntity(client, eyes, entry) == null;
    }

    static BlockHitResult baseHit(Minecraft client, BlockPos base, HitResult aimed) {
        if (!client.player.isWithinBlockInteractionRange(base, 0)
                || !client.level.getWorldBorder().isWithinBounds(base)) return null;

        if (isBlockHit(aimed, base)) return (BlockHitResult) aimed;

        return visibleSample(new AABB(base), client.player.getEyePosition(), end -> visibleBlockHit(client, base, end));
    }

    static BlockHitResult placementFace(Minecraft c, BlockHitResult previous) {
        // Recheck the actual face from the current eye position. Another face on that
        // support may place obsidian in a different cell.
        Vec3 inside = previous.getLocation().subtract(
            Vec3.atLowerCornerOf(previous.getDirection().getUnitVec3i()).scale(0.002));
        BlockHitResult hit = visibleBlockHit(c, previous.getBlockPos(), inside);
        return hit != null && hit.getDirection() == previous.getDirection() ? hit : null;
    }

    static BlockHitResult supportFaceBelow(Minecraft c, BlockPos cell) {
        BlockHitResult hit = visibleBlockHit(c, cell.below(), Vec3.atBottomCenterOf(cell).add(0, -0.002, 0));
        return hit != null && hit.getDirection() == Direction.UP ? hit : null;
    }

    private static BlockHitResult visibleBlockHit(Minecraft client, BlockPos base, Vec3 end) {
        Vec3 eyes = client.player.getEyePosition();
        BlockHitResult block = blockRay(client, eyes, end);
        if (!isBlockHit(block, base)) return null;
        double reach = client.player.blockInteractionRange();
        if (eyes.distanceToSqr(block.getLocation()) > reach * reach) return null;
        return firstEntity(client, eyes, block.getLocation()) == null ? block : null;
    }

    private static boolean isBlockHit(HitResult hit, BlockPos base) {
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && block.getBlockPos().equals(base);
    }

    static EndCrystal crystalAt(Minecraft client, BlockPos base) {
        for (EndCrystal crystal : client.level.getEntitiesOfClass(EndCrystal.class,
                new AABB(base.above()), entity -> !entity.isRemoved() && entity.blockPosition().below().equals(base))) {
            return crystal;
        }
        return null;
    }

    static boolean canHit(Minecraft client, EndCrystal crystal, HitResult aimed) {
        AABB bounds = crystal.getBoundingBox();
        if (crystal.isRemoved() || !client.level.getWorldBorder().isWithinBounds(crystal.blockPosition())
                || !client.player.isWithinAttackRange(client.player.getActiveItem(), bounds, 0)) return false;
        if (aimed instanceof EntityHitResult hit && hit.getEntity() == crystal) return true;
        if (!stillAiming(client, crystal.blockPosition().below(), bounds, aimed)) return false;

        Vec3 eyes = client.player.getEyePosition();
        return visibleSample(bounds, eyes, end -> visibleCrystal(client, crystal, eyes, end)) != null;
    }

    private static Vec3 visibleCrystal(Minecraft client, EndCrystal crystal, Vec3 eyes, Vec3 end) {
        BlockHitResult block = blockRay(client, eyes, end);
        Vec3 stop = block.getType() == HitResult.Type.BLOCK ? block.getLocation() : end;
        EntityHitResult first = firstEntity(client, eyes, stop);
        if (first == null || first.getEntity() != crystal) return null;
        Vec3 location = first.getLocation();
        return client.player.getAttackRangeWith(client.player.getActiveItem()).isInRange(client.player, location)
            ? location : null;
    }

    private static Vec3 viewEntry(AABB volume, Vec3 eyes, Vec3 end) {
        // AABB.contains excludes the maximum face. If the eye lies on that face the sight line
        // can already be inside at t=0, where AABB.clip by itself returns an empty result.
        if (volume.deflate(1.0e-7).contains(eyes)) return eyes;
        if (volume.inflate(1.0e-7).contains(eyes) && volume.contains(eyes.lerp(end, 1.0e-5))) return eyes;
        return volume.clip(eyes, end).orElse(null);
    }

    /** The closest surface can be reachable even when the center is too far or behind a corner. */
    private static <T> T visibleSample(AABB box, Vec3 eyes, Function<Vec3, T> cast) {
        AABB inner = box.deflate(0.001);
        Vec3 nearest = new Vec3(Math.clamp(eyes.x, inner.minX, inner.maxX),
            Math.clamp(eyes.y, inner.minY, inner.maxY), Math.clamp(eyes.z, inner.minZ, inner.maxZ));
        if (eyes.distanceToSqr(nearest) > 1.0e-12) {
            T hit = cast.apply(nearest);
            if (hit != null) return hit;
        }
        Vec3 center = inner.getCenter();
        T hit = cast.apply(center);
        if (hit != null) return hit;

        // Probe inset face centers, edges and corners only on faces that can be seen from the eye.
        // Every candidate still goes through the same world raycast and reach checks.
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (!facesEye(x, eyes.x, box.minX, box.maxX)
                            && !facesEye(y, eyes.y, box.minY, box.maxY)
                            && !facesEye(z, eyes.z, box.minZ, box.maxZ)) continue;
                    Vec3 point = center.add(x * inner.getXsize() / 2, y * inner.getYsize() / 2,
                        z * inner.getZsize() / 2);
                    hit = cast.apply(point);
                    if (hit != null) return hit;
                }
            }
        }
        return null;
    }

    private static boolean facesEye(int side, double eye, double min, double max) {
        return side < 0 && eye <= min || side > 0 && eye >= max;
    }

    private static BlockHitResult blockRay(Minecraft client, Vec3 eyes, Vec3 end) {
        return client.level.clip(new ClipContext(eyes, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, client.player));
    }

    private static EntityHitResult firstEntity(Minecraft client, Vec3 eyes, Vec3 end) {
        return ProjectileUtil.getEntityHitResult(client.player, eyes, end, new AABB(eyes, end).inflate(1.0),
                EntitySelector.CAN_BE_PICKED, eyes.distanceToSqr(end));
    }

    static boolean extinguish(Minecraft client, BlockPos firePos) {
        if (!isFire(client, firePos) || !client.level.getWorldBorder().isWithinBounds(firePos)
                || !client.player.isWithinBlockInteractionRange(firePos, 0)) return false;

        HitResult aimed = aim(client);
        BlockHitResult hit = isBlockHit(aimed, firePos) ? (BlockHitResult) aimed : null;
        if (hit == null) {
            // The crosshair can be on the exposed side of the base. Aim rays into the
            // actual flame outline, which can lie along the floor or an adjacent face.
            var shape = client.level.getBlockState(firePos)
                .getShape(client.level, firePos, CollisionContext.of(client.player));
            for (AABB box : shape.toAabbs()) {
                hit = visibleBlockHit(client, firePos, box.move(firePos).getCenter());
                if (hit != null) break;
            }
        }
        if (hit == null || !client.gameMode.startDestroyBlock(firePos, hit.getDirection())) return false;
        AutoHitCrystalPunch.swing(client);
        return true;
    }

    static boolean spaceForCrystalAfterClearing(Minecraft client, BlockPos base) {
        return spaceForCrystal(client, base, true);
    }

    static boolean spaceForCrystal(Minecraft client, BlockPos base) {
        return spaceForCrystal(client, base, false);
    }

    private static boolean spaceForCrystal(Minecraft client, BlockPos base, boolean allowFire) {
        BlockPos above = base.above();
        return validBase(client, base) && (client.level.isEmptyBlock(above) || allowFire && isFire(client, above))
                && client.level.getEntities(null, new AABB(above).expandTowards(0, 1, 0)).isEmpty();
    }
}
