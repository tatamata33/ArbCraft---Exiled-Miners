package com.arbcraft.exiledminers.events;

import com.arbcraft.exiledminers.ArbCraftExiledMiners;
import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

@EventBusSubscriber(modid = ArbCraftExiledMiners.MODID)
public final class WorldBorderProgression {
    public static final int INITIAL_SIZE = 10;
    public static final int SIZE_INCREASE = 10;
    public static final int INITIAL_COST = 30;
    private static final int MAX_COST = 1000;

    public static int nextCost(int expansions) {
        return (int) Math.min(MAX_COST, INITIAL_COST + 2L * Math.max(0, expansions));
    }

    public static double nextSize(double currentSize) {
        return Math.min(WorldBorder.MAX_SIZE, currentSize + SIZE_INCREASE);
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        ServerLevel overworld = event.getServer().overworld();
        if (LevelData.get(overworld).initializeBorder()) {
            BlockPos spawn = overworld.getSharedSpawnPos();
            WorldBorder border = overworld.getWorldBorder();
            border.setCenter(spawn.getX(), spawn.getZ());
            border.setSize(INITIAL_SIZE);
        }
    }

    public static void returnToBorder(ServerPlayer player) {
        if (player.serverLevel().getWorldBorder().isWithinBounds(player.position())) {
            return;
        }
        ServerLevel overworld = player.server.overworld();
        BlockPos spawn = player.adjustSpawnLocation(overworld, overworld.getSharedSpawnPos());
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                overworld.getSharedSpawnAngle(), 0);
    }

    public static boolean expand(ServerPlayer player, int expectedExpansions) {
        ServerLevel overworld = player.server.overworld();
        WorldBorder border = overworld.getWorldBorder();
        LevelData data = LevelData.get(overworld);
        int expansions = data.borderExpansions();
        int cost = nextCost(expansions);
        double size = border.getLerpTarget();
        if (!player.isAlive() || expansions < 0 || expansions != expectedExpansions
                || player.experienceLevel < cost || size >= WorldBorder.MAX_SIZE) {
            return false;
        }

        player.giveExperienceLevels(-cost);
        border.setSize(nextSize(size));
        data.recordBorderExpansion();
        for (ServerPlayer connected : player.server.getPlayerList().getPlayers()) {
            LevelProgress.syncBorder(connected, data);
        }
        return true;
    }

    private WorldBorderProgression() {
    }
}
