package com.arbcraft.exiledminers.network;

import com.arbcraft.exiledminers.ArbCraftExiledMiners;
import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import com.arbcraft.exiledminers.data.Skill;
import com.arbcraft.exiledminers.events.TalentEvents;
import com.arbcraft.exiledminers.events.WorldBorderProgression;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpgradeProgressionPayload(int skillIndex, int expectedUpgrades, boolean heartyAppetite) implements CustomPacketPayload {
    private static final int WORLD_BORDER = -1;
    private static final Skill[] SKILLS = Skill.values();
    public static final Type<UpgradeProgressionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ArbCraftExiledMiners.MODID, "upgrade_progression"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeProgressionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UpgradeProgressionPayload::skillIndex,
            ByteBufCodecs.VAR_INT, UpgradeProgressionPayload::expectedUpgrades,
            ByteBufCodecs.BOOL, UpgradeProgressionPayload::heartyAppetite,
            UpgradeProgressionPayload::new);

    public static UpgradeProgressionPayload border(int expansions) {
        return new UpgradeProgressionPayload(WORLD_BORDER, expansions, false);
    }

    public static UpgradeProgressionPayload attribute(Skill skill, int upgrades, boolean heartyAppetite) {
        return new UpgradeProgressionPayload(skill.ordinal(), upgrades, heartyAppetite);
    }

    @Override
    public Type<UpgradeProgressionPayload> type() {
        return TYPE;
    }

    static void handle(UpgradeProgressionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        int index = payload.skillIndex();
        if (index == WORLD_BORDER && !payload.heartyAppetite()) {
            WorldBorderProgression.expand(player, payload.expectedUpgrades());
        } else if (index >= 0 && index < SKILLS.length) {
            LevelData data = LevelData.get(player.serverLevel());
            if (data.upgradeAttribute(player.getUUID(), SKILLS[index], payload.heartyAppetite(), payload.expectedUpgrades())) {
                TalentEvents.applyTalents(player, data);
            }
            LevelProgress.syncAll(player, data);
        }
    }
}
