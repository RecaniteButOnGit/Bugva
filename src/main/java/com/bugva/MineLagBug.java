package com.bugva;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;

public final class MineLagBug {
    private static final Random RANDOM = Random.create();
    private static final int BREAK_CHANCE = 5;
    private static final int REAPPEAR_DELAY_TICKS = 20;

    private static final List<ScheduledRestore> SCHEDULED_RESTORES = new ArrayList<>();

    private MineLagBug() {
    }

    public static void init() {
        PlayerBlockBreakEvents.BEFORE.register(MineLagBug::beforeBlockBreak);
        ServerTickEvents.END_SERVER_TICK.register(MineLagBug::onEndServerTick);
    }

    private static boolean beforeBlockBreak(World world, PlayerEntity player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (world.isClient() || state.isAir()) {
            return true;
        }

        if (RANDOM.nextInt(BREAK_CHANCE) != 0) {
            return true;
        }

        ServerWorld serverWorld = (ServerWorld) world;
        int restoreTick = serverWorld.getServer().getTicks() + REAPPEAR_DELAY_TICKS;

        SCHEDULED_RESTORES.add(new ScheduledRestore(world.getRegistryKey(), pos, state, restoreTick));

        world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, pos, Block.getRawIdFromState(state));
        return false;
    }

    private static void onEndServerTick(MinecraftServer server) {
        int currentTick = server.getTicks();
        Iterator<ScheduledRestore> iterator = SCHEDULED_RESTORES.iterator();

        while (iterator.hasNext()) {
            ScheduledRestore scheduledRestore = iterator.next();
            if (currentTick < scheduledRestore.restoreTick()) {
                continue;
            }

            ServerWorld world = server.getWorld(scheduledRestore.worldKey());
            if (world != null) {
                world.setBlockState(scheduledRestore.pos(), scheduledRestore.state(), Block.NOTIFY_ALL);
            }

            iterator.remove();
        }
    }

    private record ScheduledRestore(RegistryKey<World> worldKey, BlockPos pos, BlockState state, int restoreTick) {
    }
}
