package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class AutoHitCrystalPlatform {
    private AutoHitCrystalPlatform() {}

    static boolean gameInputOpen(Minecraft client) {
        return client.screen == null && client.getOverlay() == null;
    }

    static boolean isSlime(Entity entity) {
        return entity instanceof Slime;
    }

    static AABB crystalBounds(BlockPos base) {
        return EntityType.END_CRYSTAL.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(base.above()));
    }

    static boolean withinAttackRange(LocalPlayer player, ItemStack item, AABB bounds) {
        return player.isWithinAttackRange(bounds, 0);
    }

    static boolean withinAttackRange(LocalPlayer player, Vec3 point) {
        return player.entityAttackRange().isInRange(player, point);
    }

    static void breakParticles(Minecraft client, BlockHitResult hit) {
        client.level.addBreakingBlockEffect(hit.getBlockPos(), hit.getDirection());
    }

    static void swing(Minecraft client) {
        client.player.swing(InteractionHand.MAIN_HAND);
    }

    static boolean useOn(Minecraft client, BlockHitResult hit) {
        ItemStack held = client.player.getMainHandItem();
        if (client.player.getCooldowns().isOnCooldown(held)) return false;
        int before = held.getCount();
        InteractionResult result = client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
        if (result instanceof InteractionResult.Success success
                && success.swingSource() == InteractionResult.SwingSource.CLIENT) {
            client.player.swing(InteractionHand.MAIN_HAND);
            if (!held.isEmpty() && (before != held.getCount() || client.player.hasInfiniteMaterials()))
                client.gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);
        }
        return result.consumesAction();
    }
}
