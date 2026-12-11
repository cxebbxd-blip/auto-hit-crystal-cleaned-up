package dev.cxebby.autohitcrystal.mixin;

import dev.cxebby.autohitcrystal.AutoHitCrystalClicks;
import dev.cxebby.autohitcrystal.AutoHitCrystalController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class AutoHitCrystalClientMixin {
    @Unique private final AutoHitCrystalController autohitcrystal$cycle = new AutoHitCrystalController();

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void autohitcrystal$onAttack(CallbackInfoReturnable<Boolean> info) {
        if (autohitcrystal$cycle.onAttack((Minecraft)(Object)this)) info.setReturnValue(true);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void autohitcrystal$onMine(boolean breaking, CallbackInfo info) {
        if (breaking && autohitcrystal$cycle.suppressMining((Minecraft)(Object)this)) info.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void autohitcrystal$onUse(CallbackInfo info) {
        if (autohitcrystal$cycle.onUse((Minecraft)(Object)this)) info.cancel();
    }

    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void autohitcrystal$afterUnusedUse(CallbackInfo info) {
        autohitcrystal$cycle.onUnusedBlockUse((Minecraft)(Object)this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void autohitcrystal$tick(CallbackInfo info) {
        AutoHitCrystalClicks.update((Minecraft)(Object)this);
        autohitcrystal$cycle.tick((Minecraft)(Object)this);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void autohitcrystal$close(CallbackInfo info) {
        AutoHitCrystalClicks.close((Minecraft)(Object)this);
    }
}
