package com.arbcraft.exiledminers.events;

import com.arbcraft.exiledminers.ArbCraftExiledMiners;
import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import com.arbcraft.exiledminers.data.Skill;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ArbCraftExiledMiners.MODID)
public class LevelEvents {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!earnsXp(player)) return;

        BlockState state = event.getState();
        if (state.getBlock() instanceof GameMasterBlock && !player.canUseGameMasterBlocks()) return;
        if (player.blockActionRestricted(level, event.getPos(), player.gameMode.getGameModeForPlayer())) return;
        float hardness = state.getDestroySpeed(level, event.getPos());

        String blockName = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        boolean bonus = blockName.contains("ore") || blockName.contains("lucky");
        if (hardness < 0f || (hardness == 0f && !bonus)) return;
        int xp = Math.max(1, Math.round(hardness));
        if (bonus) {
            xp = (int) Math.min(Integer.MAX_VALUE, 3L * xp);
        }
        award(player, LevelData.get(level), Skill.MINING, xp);
    }

    @SubscribeEvent
    public static void onArrowDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof ServerPlayer player && isArrow(source)) {
            LevelData data = LevelData.get(player.serverLevel());
            int upgrades = data.getEntry(player.getUUID(), Skill.ARCHERY).attributeUpgrades();
            if (upgrades > 0) {
                event.setAmount(event.getAmount() * (1 + Skill.ARCHERY.attributeBonus(upgrades) / 100F));
            }
        }
    }

    @SubscribeEvent
    public static void onArcheryHit(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (event.getNewDamage() <= 0 || !(source.getEntity() instanceof ServerPlayer player)
                || !earnsXp(player) || !isArchery(source)) return;

        boolean boss = target.getType().is(Tags.EntityTypes.BOSSES);
        if (boss || target instanceof Enemy) {
            award(player, LevelData.get(player.serverLevel()), Skill.ARCHERY, boss ? 8 : 2);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMobDeath(LivingDeathEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || !earnsXp(player)) return;

        LevelData data = LevelData.get(player.serverLevel());
        if (target instanceof Mob && isArrow(source)) {
            TalentEvents.rewardArrowKill(player, data);
        }

        boolean boss = target.getType().is(Tags.EntityTypes.BOSSES);
        if (!boss && !(target instanceof Enemy)) return;

        if (isArchery(source)) {
            award(player, data, Skill.ARCHERY, boss ? 60 : 10);
        } else {
            award(player, data, Skill.FIGHTING, boss ? 100 : 10);
        }
    }

    @SubscribeEvent
    public static void onTravel(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !earnsXp(player)
                || player.level().dimension() != Level.OVERWORLD) return;

        BlockPos spawn = player.serverLevel().getSharedSpawnPos();
        double distance = Math.hypot(player.getX() - (spawn.getX() + 0.5), player.getZ() - (spawn.getZ() + 0.5));
        LevelData data = LevelData.get(player.serverLevel());
        award(player, data, Skill.ADVENTURING, data.claimExplorationXp(player.getUUID(), distance));
    }

    private static boolean earnsXp(ServerPlayer player) {
        return !player.isCreative() && !player.isSpectator();
    }

    private static boolean isArchery(DamageSource source) {
        return isArrow(source)
                || (source.getDirectEntity() instanceof FireworkRocketEntity rocket && rocket.isShotAtAngle());
    }

    private static boolean isArrow(DamageSource source) {
        return source.getDirectEntity() instanceof AbstractArrow && !(source.getDirectEntity() instanceof ThrownTrident);
    }

    private static void award(ServerPlayer player, LevelData data, Skill skill, int xp) {
        if (xp <= 0) return;

        int gained = data.addXp(player.getUUID(), skill, xp);
        LevelData.Entry progress = data.getEntry(player.getUUID(), skill);
        if (gained > 0) {
            LevelProgress.syncAll(player, data);
            player.sendSystemMessage(Component.translatable("arbcraftexiledminers.level.up",
                    skill.displayName(), progress.level()));
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                    SoundSource.PLAYERS, 1.0f, 1.0f);
        } else {
            LevelProgress.sync(player, data, skill);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var persistent = player.getPersistentData();
            var saved = persistent.getCompound(Player.PERSISTED_NBT_TAG);
            if (!saved.getBoolean("arbcraftStarterItems")) {
                if (player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(Items.OAK_SAPLING, 3));
                    player.getInventory().placeItemBackInInventory(new ItemStack(Items.DIRT, 3));
                }
                saved.putBoolean("arbcraftStarterItems", true);
                persistent.put(Player.PERSISTED_NBT_TAG, saved);
            }
        }
        syncProgress(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        syncProgress(event.getEntity());
    }

    private static void syncProgress(Player playerEntity) {
        if (playerEntity instanceof ServerPlayer player) {
            LevelData data = LevelData.get(player.serverLevel());
            LevelProgress.syncAll(player, data);
            TalentEvents.applyTalents(player, data);
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("skillpoints")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("add")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                .executes(ctx -> grantSkillPoints(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, "amount")))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> grantSkillPoints(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                IntegerArgumentType.getInteger(ctx, "amount")))))));

        event.getDispatcher().register(Commands.literal("level").executes(ctx -> {
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            LevelData data = LevelData.get(p.serverLevel());
            for (Skill skill : Skill.values()) {
                LevelData.Entry progress = data.getEntry(p.getUUID(), skill);
                ctx.getSource().sendSuccess(() -> Component.translatable("arbcraftexiledminers.level.status",
                        skill.displayName(), progress.level(), progress.xp(), LevelData.xpForNext(progress.level())), false);
            }
            return Command.SINGLE_SUCCESS;
        }));
    }

    private static int grantSkillPoints(CommandSourceStack source, ServerPlayer player, int amount) {
        LevelData data = LevelData.get(player.serverLevel());
        if (!data.addSkillPoints(player.getUUID(), amount)) {
            source.sendFailure(Component.translatable("arbcraftexiledminers.skill_point.limit", player.getDisplayName()));
            return 0;
        }
        LevelProgress.syncAll(player, data);
        Component message = Component.translatable("arbcraftexiledminers.skill_point.granted",
                player.getDisplayName(), amount, data.skillPoints(player.getUUID()));
        source.sendSuccess(() -> message, true);
        if (source.getEntity() != player) {
            player.sendSystemMessage(message);
        }
        return Command.SINGLE_SUCCESS;
    }
}
