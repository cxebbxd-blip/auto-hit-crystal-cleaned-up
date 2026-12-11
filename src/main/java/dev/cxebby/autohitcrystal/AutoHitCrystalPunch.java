package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.concurrent.ThreadLocalRandom;

final class AutoHitCrystalPunch {
    private AutoHitCrystalPunch() {}

    static boolean tryPunch(Minecraft client, HitResult aim) {
        if (aim == null) return false;
        if (aim instanceof EntityHitResult hit) {
            var entity = hit.getEntity();
            if (entity instanceof EndCrystal || entity.isRemoved() || !entity.isAttackable()
                    || !client.level.getWorldBorder().isWithinBounds(entity.blockPosition())
                    || !client.player.isWithinAttackRange(client.player.getMainHandItem(), entity.getBoundingBox(), 0)) return false;
            client.gameMode.attack(client.player, entity);
        } else if (aim.getType() == HitResult.Type.BLOCK && aim instanceof BlockHitResult hit) {
            var pos = hit.getBlockPos();
            if (AutoHitCrystalTargeting.validBase(client, pos) || AutoHitCrystalTargeting.isFire(client, pos)
                    || !client.level.getWorldBorder().isWithinBounds(pos)
                    || !client.player.isWithinBlockInteractionRange(pos, 0)) return false;
            if (!client.gameMode.continueDestroyBlock(pos, hit.getDirection())) return false;
            client.level.addBreakingBlockEffects(pos, hit.getDirection(), false);
        } else if (aim.getType() == HitResult.Type.MISS) {
            client.player.resetAttackStrengthTicker();
        } else {
            return false;
        }
        swing(client);
        return true;
    }

    static void swing(Minecraft client) {
        client.player.swing(InteractionHand.MAIN_HAND, client.player.getMainHandItem().getAttackAnimation(), false);
        client.player.connection.send(ServerboundPunchPacket.INSTANCE);
    }

    static void placementParticles(Minecraft client, BlockHitResult hit, int chance) {
        if (hit.getDirection() == Direction.UP && chance > 0
                && (chance == 100 || ThreadLocalRandom.current().nextInt(100) < chance)) {
            client.level.addBreakingBlockEffects(hit.getBlockPos(), hit.getDirection(), false);
        }
    }
}
