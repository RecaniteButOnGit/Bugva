package com.bugva;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;

public final class GhostBlockBug {
    private static final Random RANDOM = Random.create();
    private static final int PLACE_CHANCE = 30;
    private static final int CHECK_DELAY_TICKS = 1;
    private static final int DISAPPEAR_DELAY_TICKS = 20;

    private static final List<PendingPlacement> PENDING_PLACEMENTS = new ArrayList<>();
    private static final List<ScheduledBreak> SCHEDULED_BREAKS = new ArrayList<>();

    private GhostBlockBug() {
    }

    public static void init() {
        UseBlockCallback.EVENT.register(GhostBlockBug::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(GhostBlockBug::onEndServerTick);
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient() || player.isSpectator()) {
            return ActionResult.PASS;
        }

        ItemStack stack = player.getStackInHand(hand);
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return ActionResult.PASS;
        }

        if (RANDOM.nextInt(PLACE_CHANCE) != 0) {
            return ActionResult.PASS;
        }

        ItemPlacementContext context = new ItemPlacementContext(player, hand, stack, hitResult);
        BlockPos placementPos = context.getBlockPos();
        int checkTick = ((ServerWorld) world).getServer().getTicks() + CHECK_DELAY_TICKS;

        PENDING_PLACEMENTS.add(new PendingPlacement(world.getRegistryKey(), placementPos, blockItem.getBlock(), checkTick));
        return ActionResult.PASS;
    }

    private static void onEndServerTick(MinecraftServer server) {
        int currentTick = server.getTicks();
        processPendingPlacements(server, currentTick);
        processScheduledBreaks(server, currentTick);
    }

    private static void processPendingPlacements(MinecraftServer server, int currentTick) {
        Iterator<PendingPlacement> iterator = PENDING_PLACEMENTS.iterator();
        while (iterator.hasNext()) {
            PendingPlacement pending = iterator.next();
            if (currentTick < pending.checkTick()) {
                continue;
            }

            ServerWorld world = server.getWorld(pending.worldKey());
            if (world != null) {
                BlockState state = world.getBlockState(pending.pos());
                if (state.isOf(pending.expectedBlock())) {
                    int breakTick = currentTick + (DISAPPEAR_DELAY_TICKS - CHECK_DELAY_TICKS);
                    SCHEDULED_BREAKS.add(new ScheduledBreak(pending.worldKey(), pending.pos(), pending.expectedBlock(), breakTick));
                }
            }

            iterator.remove();
        }
    }

    private static void processScheduledBreaks(MinecraftServer server, int currentTick) {
        Iterator<ScheduledBreak> iterator = SCHEDULED_BREAKS.iterator();
        while (iterator.hasNext()) {
            ScheduledBreak scheduledBreak = iterator.next();
            if (currentTick < scheduledBreak.breakTick()) {
                continue;
            }

            ServerWorld world = server.getWorld(scheduledBreak.worldKey());
            if (world != null) {
                BlockState state = world.getBlockState(scheduledBreak.pos());
                if (state.isOf(scheduledBreak.expectedBlock())) {
                    world.setBlockState(scheduledBreak.pos(), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                    world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, scheduledBreak.pos(), Block.getRawIdFromState(state));
                }
            }

            iterator.remove();
        }
    }

    private record PendingPlacement(RegistryKey<World> worldKey, BlockPos pos, Block expectedBlock, int checkTick) {
    }

    private record ScheduledBreak(RegistryKey<World> worldKey, BlockPos pos, Block expectedBlock, int breakTick) {
    }
}
