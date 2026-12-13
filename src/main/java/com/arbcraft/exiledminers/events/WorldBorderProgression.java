package com.arbcraft.exiledminers.events;

import com.arbcraft.exiledminers.ArbCraftExiledMiners;
import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

@EventBusSubscriber(modid = ArbCraftExiledMiners.MODID)
public final class WorldBorderProgression {
    public static final int INITIAL_SIZE = 10;
    public static final int SIZE_INCREASE = 1;
    public static final int INITIAL_COST = 30;
    private static final int MAX_COST = 1000;
    private static final int SPAWN_SEARCH_RADIUS = 4;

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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || containsPlayer(player.serverLevel().getWorldBorder(), player, player.position())) {
            return;
        }
        ServerLevel overworld = player.server.overworld();
        Vec3 spawn = findSpawnInsideBorder(overworld, player);
        player.teleportTo(overworld, spawn.x, spawn.y, spawn.z, overworld.getSharedSpawnAngle(), 0);
        player.resetFallDistance();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRespawnPosition(PlayerRespawnPositionEvent event) {
        ServerPlayer player = (ServerPlayer) event.getEntity();
        DimensionTransition target = event.getDimensionTransition();
        if (!containsPlayer(target.newLevel().getWorldBorder(), player, target.pos())) {
            ServerLevel overworld = player.server.overworld();
            Vec3 spawn = findSpawnInsideBorder(overworld, player);
            event.setDimensionTransition(new DimensionTransition(overworld, spawn, Vec3.ZERO,
                    overworld.getSharedSpawnAngle(), 0, target.missingRespawnBlock(), target.postDimensionTransition()));
        }
    }

    private static Vec3 findSpawnInsideBorder(ServerLevel level, ServerPlayer player) {
        WorldBorder border = level.getWorldBorder();
        BlockPos spawn = level.getSharedSpawnPos();
        if (isSafeSpawn(level, player, spawn)) {
            return Vec3.atBottomCenterOf(spawn);
        }

        BlockPos center = BlockPos.containing((border.getMinX() + border.getMaxX()) / 2, 0,
                (border.getMinZ() + border.getMaxZ()) / 2);
        for (BlockPos column : BlockPos.spiralAround(center, SPAWN_SEARCH_RADIUS, Direction.EAST, Direction.SOUTH)) {
            if (!containsPlayer(border, player, Vec3.atBottomCenterOf(column))) {
                continue;
            }
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
            if (isSafeSpawn(level, player, surface)) {
                return Vec3.atBottomCenterOf(surface);
            }
        }

        // Even when every nearby surface is unsuitable, keep the fallback above the center column.
        BlockPos surface = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, center);
        return new Vec3((border.getMinX() + border.getMaxX()) / 2, surface.getY(),
                (border.getMinZ() + border.getMaxZ()) / 2);
    }

    private static boolean isSafeSpawn(ServerLevel level, ServerPlayer player, BlockPos pos) {
        Vec3 feet = Vec3.atBottomCenterOf(pos);
        if (!containsPlayer(level.getWorldBorder(), player, feet)) {
            return false;
        }
        AABB bounds = player.getDimensions(Pose.STANDING).makeBoundingBox(feet);
        BlockPos floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                && level.noCollision(player, bounds) && !level.containsAnyLiquid(bounds);
    }

    private static boolean containsPlayer(WorldBorder border, ServerPlayer player, Vec3 position) {
        AABB bounds = player.getDimensions(Pose.STANDING).makeBoundingBox(position);
        return bounds.minX >= border.getMinX() && bounds.maxX <= border.getMaxX()
                && bounds.minZ >= border.getMinZ() && bounds.maxZ <= border.getMaxZ();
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
