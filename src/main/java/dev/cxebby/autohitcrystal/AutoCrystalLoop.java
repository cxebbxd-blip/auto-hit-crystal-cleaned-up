package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.HashMap;
import java.util.Map;

final class AutoCrystalLoop {
    private final Map<BlockPos, Long> awaitingSpawn = new HashMap<>();
    private long nextPlace;
    private long nextBreak;
    private long nextFire;
    private EndCrystal lastAttack;
    private long retryAttack;
    private BlockPos lastBase;
    private AABB lastBounds;
    private BlockPos lastItemBase;
    private long lastItemExpires;
    private EndCrystal lastItemCrystal;
    private int crystalSlot = -1;
    private Entity swordTarget;
    private long swordReadyAt;
    private long swordDeadline;

    AutoCrystalLoop(long now, AutoHitCrystalSettings settings) {
        nextPlace = now + settings.placeDelayTicks();
        nextBreak = now + settings.breakDelayTicks();
    }

    static boolean primaryTarget(Minecraft c, HitResult aim, AutoHitCrystalSettings s) {
        if (aim instanceof EntityHitResult hit)
            return hit.getEntity() instanceof EndCrystal || s.attackSlimes() && hit.getEntity() instanceof Slime;
        return aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            && AutoHitCrystalTargeting.validBase(c, AutoHitCrystalTargeting.supportAt(c, hit));
    }

    boolean tick(AutoHitCrystalController session, Minecraft c, AutoHitCrystalSettings s, HitResult aim, long now, boolean attackAllowed) {
        awaitingSpawn.values().removeIf(deadline -> deadline <= now);
        if (ownsSword()) {
            if (swordTarget == null || !attackAllowed || !s.antiWeakness() || now >= swordDeadline
                    || pause(c, s) || !sameTarget(c, aim, swordTarget)
                    || !c.player.getMainHandItem().is(ItemTags.SWORDS)) {
                releaseSword(session, c);
            } else if (now >= swordReadyAt && now >= nextBreak
                    && (swordTarget != lastAttack || now >= retryAttack)
                    && !c.player.cannotAttackWithItem(c.player.getMainHandItem(), 0)) {
                // Keep the sword selected until the crystal disappears. The server may apply its
                // equipment attributes a tick after it receives the real hotbar selection.
                strike(c, s, swordTarget, now);
                if (!(swordTarget instanceof EndCrystal)) swordTarget = null;
            }
            return false;
        }
        if (pause(c, s)) return false;
        if (!c.player.getMainHandItem().is(Items.END_CRYSTAL)) {
            int refill = AutoHitCrystalController.slot(c, Items.END_CRYSTAL);
            if (refill >= 0) session.select(c, refill);
            else if (attackAllowed && c.player.getMainHandItem().isEmpty()) finishLastItem(session, c, s, aim, now);
            return false;
        }
        if (aim instanceof EntityHitResult hit) {
            Entity target = hit.getEntity();
            if (target instanceof EndCrystal crystal) {
                remember(crystal);
                if (attackAllowed) attemptAttack(session, c, s, crystal, now);
                return false;
            } else if (target instanceof Slime && s.attackSlimes()) {
                if (attackAllowed) attemptAttack(session, c, s, target, now);
                return false;
            }
        }

        BlockPos base = null;
        if (aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos direct = AutoHitCrystalTargeting.supportAt(c, hit);
            if (AutoHitCrystalTargeting.validBase(c, direct)) base = direct;
        }
        // A disappearing crystal may expose air behind it. Keep its visible base under
        // the same ray, but always prefer a newly aimed crystal or another valid base.
        if (base == null && aimedAtBase(c, aim)) base = lastBase;
        if (base == null) {
            if (attackAllowed) miss(c, s, aim, now);
            return false;
        }
        rememberBase(base);
        EndCrystal existing = AutoHitCrystalTargeting.crystalAt(c, base);
        if (existing != null) {
            remember(existing);
            if (attackAllowed && AutoHitCrystalTargeting.canHit(c, existing, aim)) attemptAttack(session, c, s, existing, now);
            return false;
        }
        if (now < nextPlace || awaitingSpawn.containsKey(base) || s.placeChancePercent() == 0) return false;
        if (AutoHitCrystalTargeting.isFire(c, base.above())) {
            if (now >= nextFire && AutoHitCrystalTargeting.spaceForCrystalAfterClearing(c, base)) {
                nextFire = now + 4;
                AutoHitCrystalTargeting.extinguish(c, base.above());
            }
            return false;
        }
        if (!AutoHitCrystalTargeting.spaceForCrystal(c, base) || !AutoHitCrystalController.passes(s.placeChancePercent())) return false;
        BlockHitResult hit = AutoHitCrystalTargeting.baseHit(c, base, aim);
        boolean usingLastItem = c.player.getMainHandItem().getCount() == 1;
        if (hit == null || !AutoHitCrystalController.use(c, hit)) return false;
        int retry = retryTicks(c);
        awaitingSpawn.put(base.immutable(), now + retry);
        lastItemBase = usingLastItem ? base.immutable() : null;
        lastItemCrystal = null;
        lastItemExpires = now + Math.max(60, 2 * retry);
        nextPlace = now + s.placeDelayTicks() + 1;
        if (s.punchOnMiss()) AutoHitCrystalPunch.placementParticles(c, hit, s.particleChancePercent());
        return true;
    }

    private void remember(EndCrystal crystal) {
        rememberBase(crystal.blockPosition().below());
        lastBounds = crystal.getBoundingBox();
        awaitingSpawn.remove(lastBase);
    }

    BlockPos rememberedBase() {
        return lastBase;
    }

    boolean sawCrystalAt(BlockPos base) {
        return base.equals(lastBase) && lastBounds != null;
    }

    boolean aimedAtBase(Minecraft c, HitResult aim) {
        return lastBase != null && AutoHitCrystalTargeting.validBase(c, lastBase)
            && AutoHitCrystalTargeting.stillAiming(c, lastBase, lastBounds, aim);
    }

    void rememberBase(BlockPos base) {
        if (!base.equals(lastBase)) {
            lastBase = base.immutable();
            lastBounds = null;
        }
    }

    private void finishLastItem(AutoHitCrystalController session, Minecraft c, AutoHitCrystalSettings s, HitResult aim, long now) {
        if (lastItemBase == null || now > lastItemExpires) return;
        if (lastItemCrystal == null) lastItemCrystal = AutoHitCrystalTargeting.crystalAt(c, lastItemBase);
        if (lastItemCrystal != null && !lastItemCrystal.isRemoved()
                && AutoHitCrystalTargeting.canHit(c, lastItemCrystal, aim)) {
            attemptAttack(session, c, s, lastItemCrystal, now);
        }
    }

    private static int retryTicks(Minecraft c) {
        var entry = c.getConnection().getPlayerInfo(c.player.getUUID());
        // Give a successful interaction time to show up in the world. On a responsive server,
        // an unchanged target can be retried at the ordinary held-use cadence.
        return entry == null ? 8 : Math.clamp((Math.max(0, entry.getLatency()) + 49L) / 50 + 2, 4, 60);
    }

    private void miss(Minecraft c, AutoHitCrystalSettings s, HitResult aim, long now) {
        if (!s.punchOnMiss() || now < nextBreak || !AutoHitCrystalController.passes(s.breakChancePercent())) return;
        if (aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && AutoHitCrystalTargeting.isFire(c, hit.getBlockPos())) return;
        if (AutoHitCrystalPunch.tryPunch(c, aim)) nextBreak = now + s.breakDelayTicks() + 1;
    }

    private void attemptAttack(AutoHitCrystalController session, Minecraft c, AutoHitCrystalSettings s, Entity target, long now) {
        if (now < nextBreak || target == lastAttack && now < retryAttack || !canAttack(c, target)
                || !AutoHitCrystalController.passes(s.breakChancePercent())) return;
        if (s.antiWeakness() && weak(c)) {
            Inventory inventory = c.player.getInventory();
            for (int i = 0; i < Inventory.getSelectionSize(); i++) {
                if (inventory.getItem(i).is(ItemTags.SWORDS)) {
                    crystalSlot = inventory.getSelectedSlot();
                    swordTarget = target;
                    swordReadyAt = now + 3;
                    swordDeadline = now + 40;
                    session.select(c, i);
                    return;
                }
            }
        }
        strike(c, s, target, now);
    }

    private static boolean sameTarget(Minecraft c, HitResult aim, Entity target) {
        if (!canAttack(c, target)) return false;
        if (aim instanceof EntityHitResult hit) return hit.getEntity() == target;
        return target instanceof EndCrystal crystal && AutoHitCrystalTargeting.canHit(c, crystal, aim);
    }

    private static boolean canAttack(Minecraft c, Entity target) {
        return !target.isRemoved() && target.isAlive() && c.level.getWorldBorder().isWithinBounds(target.blockPosition())
            && c.player.isWithinAttackRange(c.player.getActiveItem(), target.getBoundingBox(), 0);
    }

    private void strike(Minecraft c, AutoHitCrystalSettings s, Entity target, long now) {
        c.gameMode.attack(c.player, target);
        AutoHitCrystalPunch.swing(c);
        nextBreak = now + s.breakDelayTicks() + 1;
        if (target instanceof EndCrystal crystal) {
            lastAttack = crystal;
            retryAttack = now + retryTicks(c);
        }
    }

    boolean ownsSword() {
        return crystalSlot >= 0;
    }

    void releaseSword(AutoHitCrystalController session, Minecraft c) {
        if (ownsSword()) session.select(c, crystalSlot);
        crystalSlot = -1;
        swordTarget = null;
    }

    private static boolean weak(Minecraft c) {
        var weakness = c.player.getEffect(MobEffects.WEAKNESS);
        if (weakness == null) return false;
        var strength = c.player.getEffect(MobEffects.STRENGTH);
        return strength == null || strength.getAmplifier() <= weakness.getAmplifier();
    }

    private static boolean pause(Minecraft c, AutoHitCrystalSettings s) {
        if (!s.stopOnKill() && !s.damageTick()) return false;
        for (Player other : c.level.players()) {
            if (other == c.player) continue;
            double distance = other.distanceToSqr(c.player);
            if (s.stopOnKill() && distance <= 36 && other.getHealth() <= 0) return true;
            if (s.damageTick() && distance < 36 && !other.onGround() && other.hurtTime >= 2
                    && other.getLastAttacker() == null && !(c.player.getLastHurtMob() instanceof Player)) return true;
        }
        return false;
    }
}
