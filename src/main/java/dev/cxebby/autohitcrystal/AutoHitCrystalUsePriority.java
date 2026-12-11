package dev.cxebby.autohitcrystal;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

final class AutoHitCrystalUsePriority {
    private static final Class<?>[] USE_BLOCK = {
        BlockState.class, Level.class, BlockPos.class, Player.class, BlockHitResult.class
    };
    private static final Class<?>[] USE_ITEM_ON_BLOCK = {
        ItemStack.class, BlockState.class, Level.class, BlockPos.class, Player.class, InteractionHand.class, BlockHitResult.class
    };

    // Inspect override signatures once without running a block's potentially stateful use code.
    private static final int DEFAULT_USE = 1;
    private static final int ITEM_USE = 2;
    private static final ClassValue<Integer> INTERACTIONS = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> blockType) {
            try {
                int interactions = 0;
                for (Class<?> type = blockType; type != BlockBehaviour.class; type = type.getSuperclass()) {
                    for (Method method : type.getDeclaredMethods()) {
                        if (method.getReturnType() != InteractionResult.class || Modifier.isStatic(method.getModifiers())) continue;
                        Class<?>[] params = method.getParameterTypes();
                        if (Arrays.equals(params, USE_BLOCK)) interactions |= DEFAULT_USE;
                        if (Arrays.equals(params, USE_ITEM_ON_BLOCK)) interactions |= ITEM_USE;
                    }
                }
                return interactions;
            } catch (SecurityException | LinkageError unavailable) {
                // An uninspectable modded block gets its normal interaction.
                return DEFAULT_USE | ITEM_USE;
            }
        }
    };

    private AutoHitCrystalUsePriority() {}

    static boolean deferToVanilla(Minecraft client, BlockHitResult hit) {
        return defer(client, hit, DEFAULT_USE | ITEM_USE);
    }

    static boolean deferDuringSetup(Minecraft client, BlockHitResult hit) {
        // Conditional item uses (such as igniting TNT) are resolved by the real
        // obsidian block use. An ordinary interactive block still owns right-click.
        return defer(client, hit, DEFAULT_USE);
    }

    static boolean hasItemUse(Minecraft client, BlockHitResult hit) {
        return (INTERACTIONS.get(client.level.getBlockState(hit.getBlockPos()).getBlock().getClass()) & ITEM_USE) != 0;
    }

    private static boolean defer(Minecraft client, BlockHitResult hit, int mask) {
        ItemStack main = client.player.getMainHandItem();
        ItemStack off = client.player.getOffhandItem();
        if (canBlock(client, main) || (!(main.getItem() instanceof BlockItem) && canBlock(client, off))) return true;
        if (client.player.isSecondaryUseActive() && (!main.isEmpty() || !off.isEmpty())) return false;
        return (INTERACTIONS.get(client.level.getBlockState(hit.getBlockPos()).getBlock().getClass()) & mask) != 0;
    }

    private static boolean canBlock(Minecraft client, ItemStack stack) {
        return stack.has(DataComponents.BLOCKS_ATTACKS) && !client.player.getCooldowns().isOnCooldown(stack);
    }
}
