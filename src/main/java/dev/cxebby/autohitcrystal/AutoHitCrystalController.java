package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.concurrent.ThreadLocalRandom;

/** Owns the input gesture so the two modules and vanilla cannot all handle one click. */
public final class AutoHitCrystalController {
    private enum ActivationMode { IDLE, HIT_CRYSTAL, CRYSTAL }

    private AutoHitCrystalSetup setup;
    private AutoCrystalLoop crystals;
    private ActivationMode mode = ActivationMode.IDLE;
    private ClientLevel world;
    private LocalPlayer player;
    private long tick;
    private long tapDeadline;
    private BlockPos tapSurface;
    private BlockPos tapBase;
    private int selectedSlot;
    private int startingTotem;
    private int starterSlot;
    private LocalPlayer resumePlayer;
    private int resumeObsidianSlot;
    private int resumeStarterSlot;
    private long resumeUntil;
    private boolean oneShot;
    private boolean waitForRelease;
    private boolean suppressMining;

    public boolean onUse(Minecraft c) {
        if (mode != ActivationMode.IDLE) return samePlayer(c) && playable(c);
        return startHeld(c, false);
    }

    public void onUnusedBlockUse(Minecraft c) {
        if (mode == ActivationMode.IDLE) startHeld(c, true);
    }

    public boolean onAttack(Minecraft c) {
        AutoHitCrystalSettings s = AutoHitCrystalSettings.load();
        if (!s.autoHitCrystal() || !s.leftClickSetup() || mode != ActivationMode.IDLE || !playable(c)
                || c.player.getMainHandItem().is(ItemTags.SWORDS)) return false;
        HitResult aim = AutoHitCrystalTargeting.aim(c);
        if (!(aim instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !AutoHitCrystalSetup.canStart(c, aim, s)) return false;
        begin(c, ActivationMode.HIT_CRYSTAL, s, aim);
        oneShot = true;
        tapSurface = hit.getBlockPos().immutable();
        tapBase = AutoHitCrystalSetup.tapBase(c, hit, s).immutable();
        tapDeadline = tick + 80 + s.switchDelayTicks() * 2L + s.basePlaceDelayTicks() + s.placeDelayTicks();
        suppressMining = true;
        c.gameMode.stopDestroyBlock();
        AutoHitCrystalPunch.swing(c);
        return true;
    }

    public boolean suppressMining(Minecraft c) {
        if (!c.options.keyAttack.isDown()) suppressMining = false;
        return suppressMining;
    }

    private boolean startHeld(Minecraft c, boolean vanillaPassed) {
        if (waitForRelease || !c.options.keyUse.isDown() || !playable(c)) return false;
        AutoHitCrystalSettings s = AutoHitCrystalSettings.load();
        if (!s.autoCrystal() && !s.autoHitCrystal()) return false;
        HitResult aim = AutoHitCrystalTargeting.aim(c);
        boolean block = aim instanceof BlockHitResult && aim.getType() == HitResult.Type.BLOCK;
        if (vanillaPassed && !block) return false;
        boolean holdingCrystal = c.player.getMainHandItem().is(Items.END_CRYSTAL);
        boolean crystalTarget = holdingCrystal && s.autoCrystal() && AutoCrystalLoop.primaryTarget(c, aim, s);
        boolean setupCrystalTarget = block && holdingCrystal && s.autoHitCrystal() && s.rightClickCrystal()
            && s.preferExistingBase() && AutoHitCrystalTargeting.validBase(c, AutoHitCrystalTargeting.supportAt(c, (BlockHitResult) aim));
        // Valid main-hand crystal use takes priority over an offhand shield just as it does in vanilla.
        if (block && !vanillaPassed && !crystalTarget && !setupCrystalTarget
                && AutoHitCrystalUsePriority.deferToVanilla(c, (BlockHitResult) aim)) return false;
        if (crystalTarget) {
            begin(c, ActivationMode.CRYSTAL, s, aim);
        } else if (s.autoHitCrystal() && (setupItemAllowed(c.player.getMainHandItem(), s) || canResume(c, s))
                && AutoHitCrystalSetup.canStart(c, aim, s)) {
            boolean resumed = canResume(c, s);
            begin(c, ActivationMode.HIT_CRYSTAL, s, aim);
            if (resumed) starterSlot = resumeStarterSlot;
        } else if (s.autoCrystal() && holdingCrystal && s.punchOnMiss()) {
            begin(c, ActivationMode.CRYSTAL, s, aim);
        } else {
            return false;
        }
        return true;
    }

    private boolean canResume(Minecraft c, AutoHitCrystalSettings s) {
        return c.player == resumePlayer && tick <= resumeUntil
            && c.player.getInventory().getSelectedSlot() == resumeObsidianSlot
            && c.player.getMainHandItem().is(Items.OBSIDIAN)
            && setupItemAllowed(c.player.getInventory().getItem(resumeStarterSlot), s);
    }

    private static boolean setupItemAllowed(ItemStack item, AutoHitCrystalSettings s) {
        if (item.is(ItemTags.SWORDS)) return s.rightClickSword();
        if (item.is(Items.TOTEM_OF_UNDYING)) return s.rightClickTotem();
        if (item.is(Items.END_CRYSTAL)) return s.rightClickCrystal();
        return s.rightClickOther();
    }

    private void begin(Minecraft c, ActivationMode next, AutoHitCrystalSettings s, HitResult aim) {
        resumePlayer = null;
        mode = next;
        world = c.level;
        player = c.player;
        selectedSlot = player.getInventory().getSelectedSlot();
        starterSlot = selectedSlot;
        startingTotem = player.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? selectedSlot : -1;
        crystals = new AutoCrystalLoop(tick, s);
        if (next == ActivationMode.CRYSTAL && aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos base = AutoHitCrystalTargeting.supportAt(c, hit);
            if (AutoHitCrystalTargeting.validBase(c, base)) crystals.rememberBase(base);
        }
        boolean mayBuild = next == ActivationMode.HIT_CRYSTAL || (s.autoHitCrystal() && s.rightClickCrystal());
        setup = mayBuild ? new AutoHitCrystalSetup(c, aim, tick, s, next == ActivationMode.CRYSTAL) : null;
    }

    public void tick(Minecraft c) {
        // Input callbacks and this end-of-tick update share the same timestamp.
        update(c);
        tick++;
    }

    private void update(Minecraft c) {
        boolean held = c.options.keyUse.isDown();
        if (!held) waitForRelease = false;
        if (!c.options.keyAttack.isDown()) suppressMining = false;
        if (mode == ActivationMode.IDLE) {
            if (resumePlayer != null && (c.player != resumePlayer || tick > resumeUntil
                    || c.player.getInventory().getSelectedSlot() != resumeObsidianSlot)) resumePlayer = null;
            if (!held || !startHeld(c, false)) return;
        }
        if (!samePlayer(c) || player.getInventory().getSelectedSlot() != selectedSlot) {
            clear(held);
            return;
        }
        AutoHitCrystalSettings s = AutoHitCrystalSettings.load();
        if (!playable(c) || (mode == ActivationMode.HIT_CRYSTAL ? !s.autoHitCrystal() : !s.autoCrystal())) {
            finish(c, s, held, !oneShot);
            return;
        }
        if (oneShot && held) oneShot = false;
        if ((!oneShot && !held) || (oneShot && tick > tapDeadline)) {
            finish(c, s, false, !oneShot);
            return;
        }

        HitResult aim = AutoHitCrystalTargeting.aim(c);
        if (oneShot && !stillAimingTap(c, aim)) {
            finish(c, s, false, false);
            return;
        }
        if (setup != null && !setup.ready(this, crystals, c, s, aim, tick)) return;
        boolean placed = crystals.tick(this, c, s, aim, tick, !oneShot);
        if (oneShot && placed) finish(c, s, false, false);
    }

    private boolean stillAimingTap(Minecraft c, HitResult aim) {
        if (aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && (hit.getBlockPos().equals(tapSurface) || AutoHitCrystalTargeting.supportAt(c, hit).equals(tapBase))) return true;
        return AutoHitCrystalTargeting.validBase(c, tapBase) && AutoHitCrystalTargeting.stillAiming(c, tapBase, null);
    }

    void select(Minecraft c, int slot) {
        c.player.getInventory().setSelectedSlot(slot);
        selectedSlot = slot;
    }

    void returnBorrowedObsidian(Minecraft c) {
        if (selectedSlot != starterSlot && c.player.getMainHandItem().is(Items.OBSIDIAN)) select(c, starterSlot);
    }

    static int slot(Minecraft c, Item item) {
        Inventory inventory = c.player.getInventory();
        if (c.player.getMainHandItem().is(item)) return inventory.getSelectedSlot();
        for (int i = 0; i < Inventory.getSelectionSize(); i++)
            if (inventory.getItem(i).is(item)) return i;
        return -1;
    }

    static boolean passes(int percent) {
        return percent >= 100 || percent > 0 && ThreadLocalRandom.current().nextInt(100) < percent;
    }

    static boolean use(Minecraft c, BlockHitResult hit) {
        ItemStack held = c.player.getMainHandItem();
        if (c.player.getCooldowns().isOnCooldown(held)) return false;
        int before = held.getCount();
        var animation = held.getInteractAnimation();
        InteractionResult result = c.gameMode.useItemOn(c.player, InteractionHand.MAIN_HAND, hit);
        if (result instanceof InteractionResult.Success success
                && success.swingSource() == InteractionResult.SwingSource.PREDICTED) {
            c.player.swing(InteractionHand.MAIN_HAND, animation, false);
            if (!held.isEmpty() && (before != held.getCount() || c.player.hasInfiniteMaterials()))
                c.player.itemUsed(InteractionHand.MAIN_HAND);
        }
        return result.consumesAction();
    }

    private void finish(Minecraft c, AutoHitCrystalSettings s, boolean held, boolean returnSlot) {
        crystals.releaseSword(this, c);
        if (returnSlot && s.returnToTotem()) {
            Inventory inventory = player.getInventory();
            int slot = startingTotem >= 0 && inventory.getItem(startingTotem).is(Items.TOTEM_OF_UNDYING)
                ? startingTotem : slot(c, Items.TOTEM_OF_UNDYING);
            if (slot >= 0) select(c, slot);
            else if (setup != null && setup.isSettingUp()) returnBorrowedObsidian(c);
        } else if (returnSlot && !held && setup != null && setup.isSettingUp()
                && selectedSlot != starterSlot && c.player.getMainHandItem().is(Items.OBSIDIAN)) {
            // Return-to-totem is off. Keep the visible slot, but allow a quick repeat
            // press to finish the setup that borrowed it. A manual slot change disarms it.
            resumePlayer = c.player;
            resumeObsidianSlot = selectedSlot;
            resumeStarterSlot = starterSlot;
            resumeUntil = tick + 12;
        }
        clear(held);
    }

    private void clear(boolean held) {
        mode = ActivationMode.IDLE;
        player = null;
        world = null;
        setup = null;
        crystals = null;
        oneShot = false;
        tapSurface = null;
        tapBase = null;
        waitForRelease = held;
    }

    private boolean samePlayer(Minecraft c) {
        return c.player == player && c.level == world;
    }

    private static boolean playable(Minecraft c) {
        return c.player != null && c.level != null && c.gameMode != null && c.gui.screen() == null
            && c.gui.overlay() == null && c.isWindowActive() && !c.isPaused() && c.getCameraEntity() == c.player
            && c.player.isAlive() && !c.player.isSpectator() && !c.player.isUsingItem() && !c.player.isPassenger();
    }
}
