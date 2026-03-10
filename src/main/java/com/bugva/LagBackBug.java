package com.bugva;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

public final class LagBackBug {
    private static final Random RANDOM = Random.create();
    private static final double TRIGGER_CHANCE = 0.001D;
    private static final int HISTORY_TICKS = 60;

    private static final Map<UUID, Deque<PositionSnapshot>> POSITION_HISTORY = new HashMap<>();

    private LagBackBug() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(LagBackBug::onEndServerTick);
    }

    private static void onEndServerTick(MinecraftServer server) {
        Set<UUID> onlinePlayers = new HashSet<>();

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            onlinePlayers.add(player.getUuid());
            tryLagBack(server, player);
            recordPosition(player);
        }

        POSITION_HISTORY.keySet().removeIf(uuid -> !onlinePlayers.contains(uuid));
    }

    private static void tryLagBack(MinecraftServer server, ServerPlayerEntity player) {
        Deque<PositionSnapshot> history = POSITION_HISTORY.get(player.getUuid());
        if (history == null || history.size() < HISTORY_TICKS) {
            return;
        }

        if (RANDOM.nextDouble() >= TRIGGER_CHANCE) {
            return;
        }

        PositionSnapshot snapshot = history.peekFirst();
        if (snapshot == null) {
            return;
        }

        ServerWorld targetWorld = server.getWorld(snapshot.worldKey());
        if (targetWorld == null) {
            return;
        }

        player.teleport(targetWorld, snapshot.x(), snapshot.y(), snapshot.z(), Set.of(), snapshot.yaw(), snapshot.pitch(), false);
    }

    private static void recordPosition(ServerPlayerEntity player) {
        Deque<PositionSnapshot> history = POSITION_HISTORY.computeIfAbsent(player.getUuid(), uuid -> new ArrayDeque<>(HISTORY_TICKS));
        if (history.size() >= HISTORY_TICKS) {
            history.removeFirst();
        }

        history.addLast(new PositionSnapshot(
            player.getEntityWorld().getRegistryKey(),
            player.getX(),
            player.getY(),
            player.getZ(),
            player.getYaw(),
            player.getPitch()
        ));
    }

    private record PositionSnapshot(
        RegistryKey<World> worldKey,
        double x,
        double y,
        double z,
        float yaw,
        float pitch
    ) {
    }
}
