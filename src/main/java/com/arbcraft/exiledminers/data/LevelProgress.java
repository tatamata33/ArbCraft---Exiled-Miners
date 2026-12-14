package com.arbcraft.exiledminers.data;

import com.arbcraft.exiledminers.ArbCraftExiledMiners;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.EnumMap;
import java.util.Map;

public final class LevelProgress {
    public record View(LevelData.Entry progress, int requiredLevel, int bonus, int skillPoints,
                       int heartyAppetiteRequiredLevel) {
    }

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ArbCraftExiledMiners.MODID);

    private static final StreamCodec<RegistryFriendlyByteBuf, LevelData.Entry> ENTRY_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LevelData.Entry::level,
            ByteBufCodecs.VAR_INT, LevelData.Entry::xp,
            ByteBufCodecs.BOOL, LevelData.Entry::talentUnlocked,
            ByteBufCodecs.BOOL, LevelData.Entry::heartyAppetiteUnlocked,
            ByteBufCodecs.VAR_INT, LevelData.Entry::attributeUpgrades,
            ByteBufCodecs.VAR_INT, LevelData.Entry::appetiteUpgrades,
            LevelData.Entry::new);

    private static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(
            ENTRY_CODEC, View::progress,
            ByteBufCodecs.VAR_INT, View::requiredLevel,
            ByteBufCodecs.VAR_INT, View::bonus,
            ByteBufCodecs.VAR_INT, View::skillPoints,
            ByteBufCodecs.VAR_INT, View::heartyAppetiteRequiredLevel,
            View::new);

    private static final Map<Skill, DeferredHolder<AttachmentType<?>, AttachmentType<View>>> PROGRESS =
            new EnumMap<>(Skill.class);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> BORDER_EXPANSIONS =
            ATTACHMENTS.register("border_expansions", () -> AttachmentType.builder(() -> -1)
                    .sync((holder, recipient) -> holder == recipient, ByteBufCodecs.VAR_INT)
                    .build());

    static {
        for (Skill skill : Skill.values()) {
            String id = skill == Skill.MINING ? "level_progress" : skill.id() + "_progress";
            PROGRESS.put(skill, ATTACHMENTS.register(id, () -> AttachmentType
                    .builder(() -> new View(LevelData.Entry.INITIAL, 2, 0, 0,
                            skill == Skill.ADVENTURING ? TalentConfig.DEFAULT_HEARTY_APPETITE_LEVEL : 0))
                    .sync((holder, recipient) -> holder == recipient, CODEC)
                    .build()));
        }
    }

    public static AttachmentType<View> attachment(Skill skill) {
        return PROGRESS.get(skill).get();
    }

    public static void sync(ServerPlayer player, LevelData data, Skill skill) {
        AttachmentType<View> attachment = attachment(skill);
        View view = new View(data.getEntry(player.getUUID(), skill),
                TalentConfig.requiredLevel(skill), TalentConfig.bonus(skill), data.skillPoints(player.getUUID()),
                skill == Skill.ADVENTURING ? TalentConfig.heartyAppetiteRequiredLevel() : 0);
        if (!view.equals(player.getExistingDataOrNull(attachment))) {
            player.setData(attachment, view);
        }
    }

    public static void syncAll(ServerPlayer player, LevelData data) {
        for (Skill skill : Skill.values()) {
            sync(player, data, skill);
        }
        syncBorder(player, data);
    }

    public static void syncBorder(ServerPlayer player, LevelData data) {
        AttachmentType<Integer> attachment = BORDER_EXPANSIONS.get();
        Integer previous = player.getExistingDataOrNull(attachment);
        if (previous == null || previous != data.borderExpansions()) {
            player.setData(attachment, data.borderExpansions());
        }
    }

    private LevelProgress() {
    }
}
