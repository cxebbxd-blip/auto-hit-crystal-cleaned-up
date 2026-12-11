package dev.cxebby.autohitcrystal;

import com.mojang.blaze3d.platform.InputConstants;
import dev.cxebby.autohitcrystal.mixin.AutoHitCrystalMouseInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

public final class AutoHitCrystalClicks {
    private static final Executor RELEASE_TIMER = CompletableFuture.delayedExecutor(35, TimeUnit.MILLISECONDS);
    private static final Button LEFT = new Button(InputConstants.MOUSE_BUTTON_LEFT);
    private static final Button RIGHT = new Button(InputConstants.MOUSE_BUTTON_RIGHT);
    private static MouseButtonInfo dispatched;

    private AutoHitCrystalClicks() {}

    public static void left(Minecraft client) {
        LEFT.press(client);
    }

    public static void right(Minecraft client) {
        RIGHT.press(client);
    }

    public static boolean isSimulated(MouseButtonInfo event) {
        return event == dispatched && event != null;
    }

    public static boolean leftDown(MouseHandler mouse) {
        return LEFT.down(mouse);
    }

    public static boolean rightDown(MouseHandler mouse) {
        return RIGHT.down(mouse);
    }

    public static void update(Minecraft client) {
        LEFT.releaseIfInactive(client);
        RIGHT.releaseIfInactive(client);
    }

    public static void close(Minecraft client) {
        if (!client.isSameThread()) {
            client.execute(() -> close(client));
            return;
        }
        LEFT.close(client);
        RIGHT.close(client);
    }

    public static boolean acceptsInput(Minecraft client) {
        return client.player != null && client.level != null && client.isRunning()
            && client.isWindowActive() && AutoHitCrystalPlatform.gameInputOpen(client);
    }

    private record Pulse(Minecraft client, ClientLevel level, LocalPlayer player, long window) {}

    private static final class Button {
        private final int number;
        private volatile Pulse held;

        private Button(int number) {
            this.number = number;
        }

        private void press(Minecraft client) {
            if (!client.isSameThread() || !acceptsInput(client)) return;
            releaseIfInactive(client);
            if (held != null) return;
            long window = client.getWindow().handle();
            if (window == 0) return;
            Pulse pulse = new Pulse(client, client.level, client.player, window);
            held = pulse;
            try {
                dispatch(pulse, InputConstants.PRESS);
            } finally {
                RELEASE_TIMER.execute(() -> client.execute(() -> release(pulse)));
            }
        }

        private void dispatch(Pulse pulse, int action) {
            MouseButtonInfo event = new MouseButtonInfo(number, 0);
            MouseButtonInfo previous = dispatched;
            dispatched = event;
            try {
                ((AutoHitCrystalMouseInvoker) pulse.client.mouseHandler).autohitcrystal$onButton(pulse.window, event, action);
            } finally {
                dispatched = previous;
            }
        }

        private boolean down(MouseHandler mouse) {
            Pulse pulse = held;
            return pulse != null && pulse.client.mouseHandler == mouse;
        }

        private void releaseIfInactive(Minecraft client) {
            Pulse pulse = held;
            if (pulse != null && pulse.client == client && (pulse.level != client.level
                    || pulse.player != client.player || !acceptsInput(client))) release(pulse);
        }

        private void close(Minecraft client) {
            Pulse pulse = held;
            if (pulse != null && pulse.client == client) release(pulse);
        }

        private void release(Pulse pulse) {
            if (held != pulse) return;
            held = null;
            if (pulse.client.getWindow().handle() == pulse.window) dispatch(pulse, InputConstants.RELEASE);
        }
    }
}
