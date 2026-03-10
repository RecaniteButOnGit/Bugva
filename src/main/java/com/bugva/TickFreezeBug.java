package com.bugva;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.random.Random;

public final class TickFreezeBug {
    private static final Random RANDOM = Random.create();
    private static final double TRIGGER_CHANCE = 0.0005D;
    private static final int MIN_FREEZE_TICKS = 20;
    private static final int MAX_FREEZE_TICKS = 80;
    private static final float NORMAL_TICK_RATE = 20.0F;
    private static final float CATCH_UP_TICK_RATE = 200.0F;

    private static int catchUpTicksRemaining = 0;
    private static boolean catchUpJustStarted = false;

    private TickFreezeBug() {
    }

    public static void init() {
        ServerTickEvents.START_SERVER_TICK.register(TickFreezeBug::onStartServerTick);
        ServerTickEvents.END_SERVER_TICK.register(TickFreezeBug::onEndServerTick);
    }

    private static void onStartServerTick(MinecraftServer server) {
        if (catchUpTicksRemaining > 0) {
            return;
        }

        if (RANDOM.nextDouble() >= TRIGGER_CHANCE) {
            return;
        }

        int freezeTicks = MIN_FREEZE_TICKS + RANDOM.nextInt(MAX_FREEZE_TICKS - MIN_FREEZE_TICKS + 1);
        sleepForFrozenTicks(freezeTicks);

        catchUpTicksRemaining = freezeTicks;
        catchUpJustStarted = true;
        setTickRate(server, CATCH_UP_TICK_RATE);
    }

    private static void onEndServerTick(MinecraftServer server) {
        if (catchUpTicksRemaining <= 0) {
            return;
        }

        if (catchUpJustStarted) {
            catchUpJustStarted = false;
            return;
        }

        catchUpTicksRemaining--;
        if (catchUpTicksRemaining <= 0) {
            catchUpTicksRemaining = 0;
            setTickRate(server, NORMAL_TICK_RATE);
        }
    }

    private static void sleepForFrozenTicks(int freezeTicks) {
        try {
            Thread.sleep(freezeTicks * 50L);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private static void setTickRate(MinecraftServer server, float tickRate) {
        try {
            Method getTickManager = server.getClass().getMethod("getTickManager");
            Object tickManager = getTickManager.invoke(server);
            Method setTickRate = tickManager.getClass().getMethod("setTickRate", float.class);
            setTickRate.invoke(tickManager, tickRate);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException ignored) {
            // Older 1.20.x versions do not expose a tick manager. The freeze still happens.
        }
    }
}
