package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class AutoHitCrystalPlatform {
    private AutoHitCrystalPlatform() {}

    static boolean gameInputOpen(Minecraft client) {
        return client.gui.screen() == null && client.gui.overlay() == null;
    }

    static boolean isSlime(Entity entity) {
        return entity instanceof Slime;
    }

    static AABB crystalBounds(BlockPos base) {
        return EntityTypes.END_CRYSTAL.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(base.above()));
    }

    static boolean withinAttackRange(LocalPlayer player, ItemStack item, AABB bounds) {
        return player.isWithinAttackRange(item, bounds, 0);
    }

    static boolean withinAttackRange(LocalPlayer player, Vec3 point) {
        return player.getAttackRangeWith(player.getActiveItem()).isInRange(player, point);
    }

    static void breakParticles(Minecraft client, BlockHitResult hit) {
        client.level.addBreakingBlockEffects(hit.getBlockPos(), hit.getDirection(), false);
    }

    static void swing(Minecraft client) {
        client.player.swing(InteractionHand.MAIN_HAND, client.player.getMainHandItem().getAttackAnimation(), false);
        client.player.connection.send(ServerboundPunchPacket.INSTANCE);
    }

    static boolean useOn(Minecraft client, BlockHitResult hit) {
        ItemStack held = client.player.getMainHandItem();
        if (client.player.getCooldowns().isOnCooldown(held)) return false;
        int before = held.getCount();
        var animation = held.getInteractAnimation();
        InteractionResult result = client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
        if (result instanceof InteractionResult.Success success
                && success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
            client.player.swing(InteractionHand.MAIN_HAND, animation, false);
            if (!held.isEmpty() && (before != held.getCount() || client.player.hasInfiniteMaterials()))
                client.player.itemUsed(InteractionHand.MAIN_HAND);
        }
        return result.consumesAction();
    }
}
