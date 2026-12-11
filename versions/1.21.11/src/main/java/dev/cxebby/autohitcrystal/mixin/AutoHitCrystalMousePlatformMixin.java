package dev.cxebby.autohitcrystal.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.cxebby.autohitcrystal.AutoHitCrystalClicks;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
abstract class AutoHitCrystalMousePlatformMixin {
    @WrapOperation(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/MouseHandler;simulateRightClick(Lnet/minecraft/client/input/MouseButtonInfo;Z)Lnet/minecraft/client/input/MouseButtonInfo;"))
    private MouseButtonInfo autohitcrystal$routeButton(MouseHandler mouse, MouseButtonInfo event, boolean down, Operation<MouseButtonInfo> original) {
        return AutoHitCrystalClicks.isSimulated(event) ? event : original.call(mouse, event, down);
    }

    @ModifyExpressionValue(method = "onButton", at = @At(value = "INVOKE", target = "Ljava/lang/Boolean;booleanValue()Z", remap = false), require = 2)
    private boolean autohitcrystal$useTouchInput(boolean touchscreen, @Local(argsOnly = true) MouseButtonInfo event) {
        return touchscreen && !AutoHitCrystalClicks.isSimulated(event);
    }
}
