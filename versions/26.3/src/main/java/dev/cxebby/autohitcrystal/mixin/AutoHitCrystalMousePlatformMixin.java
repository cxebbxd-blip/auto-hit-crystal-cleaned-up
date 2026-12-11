package dev.cxebby.autohitcrystal.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.InputConstants;
import dev.cxebby.autohitcrystal.AutoHitCrystalClicks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
abstract class AutoHitCrystalMousePlatformMixin {
    @WrapOperation(method = "onButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;handleGlobalKeyPress(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)Z"))
    private boolean autohitcrystal$handleShortcut(Minecraft client, InputConstants.Key key, boolean control,
            Operation<Boolean> original, @Local(argsOnly = true) MouseButtonInfo event) {
        return !AutoHitCrystalClicks.isSimulated(event) && original.call(client, key, control);
    }
}
