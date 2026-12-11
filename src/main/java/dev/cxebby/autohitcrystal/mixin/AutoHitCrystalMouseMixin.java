package dev.cxebby.autohitcrystal.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.InputConstants;
import dev.cxebby.autohitcrystal.AutoHitCrystalClicks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MouseHandler.class)
abstract class AutoHitCrystalMouseMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;getFramerateLimitTracker()Lcom/mojang/blaze3d/platform/FramerateLimitTracker;"),
        cancellable = true)
    private void autohitcrystal$handleSimulatedClick(long window, MouseButtonInfo event, int action, CallbackInfo info) {
        if (AutoHitCrystalClicks.isSimulated(event) && !AutoHitCrystalClicks.acceptsInput(minecraft)) info.cancel();
    }

    @WrapWithCondition(method = "onButton", at = {
        @At(value = "FIELD", target = "Lnet/minecraft/client/MouseHandler;isLeftPressed:Z", opcode = Opcodes.PUTFIELD),
        @At(value = "FIELD", target = "Lnet/minecraft/client/MouseHandler;isRightPressed:Z", opcode = Opcodes.PUTFIELD)
    }, require = 2)
    private boolean autohitcrystal$writePhysicalButton(MouseHandler mouse, boolean value, @Local(argsOnly = true) MouseButtonInfo event) {
        return !AutoHitCrystalClicks.isSimulated(event);
    }

    @WrapWithCondition(method = "onButton", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/MouseHandler;activeButton:Lnet/minecraft/client/input/MouseButtonInfo;", opcode = Opcodes.PUTFIELD), require = 2)
    private boolean autohitcrystal$writeDragButton(MouseHandler mouse, MouseButtonInfo value, @Local(argsOnly = true) MouseButtonInfo event) {
        return !AutoHitCrystalClicks.isSimulated(event);
    }

    @WrapWithCondition(method = "onButton", at = @At(value = "FIELD",
        target = "Lnet/minecraft/client/MouseHandler;mousePressedTime:D", opcode = Opcodes.PUTFIELD))
    private boolean autohitcrystal$writeDragTime(MouseHandler mouse, double time, @Local(argsOnly = true) MouseButtonInfo event) {
        return !AutoHitCrystalClicks.isSimulated(event);
    }

    @WrapWithCondition(method = "onButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;grabMouse()V"))
    private boolean autohitcrystal$grabPhysicalMouse(MouseHandler mouse, @Local(argsOnly = true) MouseButtonInfo event) {
        return !AutoHitCrystalClicks.isSimulated(event);
    }

    @WrapWithCondition(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/KeyMapping;set(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)V"))
    private boolean autohitcrystal$setPhysicalKey(InputConstants.Key key, boolean down, @Local(argsOnly = true) MouseButtonInfo event) {
        return !AutoHitCrystalClicks.isSimulated(event);
    }

    @WrapWithCondition(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V"))
    private boolean autohitcrystal$queuePhysicalClick(InputConstants.Key key, @Local(argsOnly = true) MouseButtonInfo event) {
        return !AutoHitCrystalClicks.isSimulated(event);
    }

    @Inject(method = "isLeftPressed", at = @At("RETURN"), cancellable = true)
    private void autohitcrystal$leftPressed(CallbackInfoReturnable<Boolean> info) {
        if (AutoHitCrystalClicks.leftDown((MouseHandler)(Object)this)) info.setReturnValue(true);
    }

    @Inject(method = "isRightPressed", at = @At("RETURN"), cancellable = true)
    private void autohitcrystal$rightPressed(CallbackInfoReturnable<Boolean> info) {
        if (AutoHitCrystalClicks.rightDown((MouseHandler)(Object)this)) info.setReturnValue(true);
    }
}
