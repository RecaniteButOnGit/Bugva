package com.bugva;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.random.Random;

public final class ElytraVoidBug {
    private static final Random RANDOM = Random.create();
    private static final double TRIGGER_CHANCE = 0.0008D;

    private ElytraVoidBug() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(ElytraVoidBug::onEndServerTick);
    }

    private static void onEndServerTick(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!player.isGliding()) {
                continue;
            }

            if (RANDOM.nextDouble() >= TRIGGER_CHANCE) {
                continue;
            }

            player.damage(player.getEntityWorld(), player.getDamageSources().outOfWorld(), Float.MAX_VALUE);
        }
    }
}
