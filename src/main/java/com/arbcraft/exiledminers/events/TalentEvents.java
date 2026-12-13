package com.arbcraft.exiledminers.events;

import com.arbcraft.exiledminers.ArbCraftExiledMiners;
import com.arbcraft.exiledminers.data.FoodCapacity;
import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import com.arbcraft.exiledminers.data.Skill;
import com.arbcraft.exiledminers.data.TalentConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ArbCraftExiledMiners.MODID)
public final class TalentEvents {
    private static final ResourceLocation MINING_SPEED = id("talent_mining_speed");
    private static final ResourceLocation ATTACK_SPEED = id("talent_attack_speed");
    private static final ResourceLocation MOVEMENT_SPEED = id("talent_movement_speed");

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LevelData data = LevelData.get(player.serverLevel());
        updateFoodCapacity(player, data);
        updateMovement(player, data);
        if (player.tickCount % 20 == 0) {
            updateMiningAndFighting(player, data);
            LevelProgress.syncAll(player, data);
        }
    }

    public static void applyTalents(ServerPlayer player, LevelData data) {
        updateMiningAndFighting(player, data);
        updateFoodCapacity(player, data);
        updateMovement(player, data);
    }

    private static void updateFoodCapacity(ServerPlayer player, LevelData data) {
        LevelData.Entry adventuring = data.getEntry(player.getUUID(), Skill.ADVENTURING);
        ((FoodCapacity) player.getFoodData()).arbcraft$setFoodCapacity(FoodCapacity.fromAdventuring(adventuring));
    }

    static void rewardArrowKill(ServerPlayer player, LevelData data) {
        int arrows = unlockedBonus(player, data, Skill.ARCHERY);
        if (arrows > 0) {
            ItemStack reward = new ItemStack(Items.ARROW, arrows);
            player.getInventory().add(reward);
            if (!reward.isEmpty()) {
                player.drop(reward, false);
            }
        }
    }

    private static void updateMiningAndFighting(ServerPlayer player, LevelData data) {
        updateModifier(player.getAttribute(Attributes.BLOCK_BREAK_SPEED), MINING_SPEED,
                attributeAndTalentBonus(player, data, Skill.MINING));
        updateModifier(player.getAttribute(Attributes.ATTACK_SPEED), ATTACK_SPEED,
                attributeAndTalentBonus(player, data, Skill.FIGHTING));
    }

    private static void updateMovement(ServerPlayer player, LevelData data) {
        LevelData.Entry entry = data.getEntry(player.getUUID(), Skill.ADVENTURING);
        int percent = Skill.ADVENTURING.attributeBonus(entry.attributeUpgrades());
        if (entry.talentUnlocked() && player.getFoodData().getFoodLevel() > TalentConfig.FOOD_LEVEL_THRESHOLD) {
            percent += TalentConfig.bonus(Skill.ADVENTURING);
        }
        updateModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOVEMENT_SPEED, percent);
    }

    private static int attributeAndTalentBonus(ServerPlayer player, LevelData data, Skill skill) {
        LevelData.Entry entry = data.getEntry(player.getUUID(), skill);
        return skill.attributeBonus(entry.attributeUpgrades()) + (entry.talentUnlocked() ? TalentConfig.bonus(skill) : 0);
    }

    private static int unlockedBonus(ServerPlayer player, LevelData data, Skill skill) {
        return data.getEntry(player.getUUID(), skill).talentUnlocked() ? TalentConfig.bonus(skill) : 0;
    }

    private static void updateModifier(AttributeInstance attribute, ResourceLocation id, int percent) {
        if (attribute == null) {
            return;
        }
        AttributeModifier existing = attribute.getModifier(id);
        double amount = percent / 100.0;
        if (percent == 0 && existing != null) {
            attribute.removeModifier(id);
        } else if (percent > 0 && (existing == null || existing.amount() != amount)) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ArbCraftExiledMiners.MODID, path);
    }

    private TalentEvents() {
    }
}
