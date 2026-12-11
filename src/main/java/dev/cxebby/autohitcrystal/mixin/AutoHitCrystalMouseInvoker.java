package dev.cxebby.autohitcrystal.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface AutoHitCrystalMouseInvoker {
    @Invoker("onButton")
    void autohitcrystal$onButton(long window, MouseButtonInfo event, int action);
}
