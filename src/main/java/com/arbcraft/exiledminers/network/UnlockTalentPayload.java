package com.arbcraft.exiledminers.network;

import com.arbcraft.exiledminers.ArbCraftExiledMiners;
import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import com.arbcraft.exiledminers.data.Skill;
import com.arbcraft.exiledminers.events.TalentEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = ArbCraftExiledMiners.MODID)
public record UnlockTalentPayload(int skillIndex, boolean heartyAppetite, boolean spendPoint) implements CustomPacketPayload {
    private static final Skill[] SKILLS = Skill.values();
    public static final Type<UnlockTalentPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ArbCraftExiledMiners.MODID, "unlock_talent"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UnlockTalentPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UnlockTalentPayload::skillIndex,
            ByteBufCodecs.BOOL, UnlockTalentPayload::heartyAppetite,
            ByteBufCodecs.BOOL, UnlockTalentPayload::spendPoint,
            UnlockTalentPayload::new);

    @Override
    public Type<UnlockTalentPayload> type() {
        return TYPE;
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("5")
                .playToServer(TYPE, CODEC, UnlockTalentPayload::handle)
                .playToServer(UpgradeProgressionPayload.TYPE, UpgradeProgressionPayload.CODEC,
                        UpgradeProgressionPayload::handle);
    }

    private static void handle(UnlockTalentPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || payload.skillIndex() < 0 || payload.skillIndex() >= SKILLS.length) {
            return;
        }
        Skill skill = SKILLS[payload.skillIndex()];
        LevelData data = LevelData.get(player.serverLevel());
        if (data.unlockTalent(player.getUUID(), skill, payload.heartyAppetite(), payload.spendPoint())) {
            TalentEvents.applyTalents(player, data);
        }
        LevelProgress.syncAll(player, data);
    }
}
