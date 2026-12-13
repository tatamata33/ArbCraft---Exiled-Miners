package com.arbcraft.exiledminers.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Per-world leveling data. Stored in <world>/data/arbcraft_levels.dat,
 * so it survives restarts and belongs to the world, not the client.
 */
public class LevelData extends SavedData {
    private static final String NAME = "arbcraft_levels";
    private static final int BLOCKS_PER_EXPLORATION_XP = 16;
    private static final int MAX_XP_REQUIREMENT = 7_500;
    private static final int[] XP_REQUIREMENTS = IntStream
            .iterate(100, xp -> xp < MAX_XP_REQUIREMENT, LevelData::nextXpRequirement)
            .toArray();

    public record Entry(int level, int xp, boolean talentUnlocked, boolean heartyAppetiteUnlocked, int attributeUpgrades) {
        public static final Entry INITIAL = new Entry(0, 0, false, false, 0);
    }

    private static final class PlayerProgress {
        private final Map<Skill, Entry> skills = new EnumMap<>(Skill.class);
        private int explorationMilestones;
        private int skillPoints;
    }

    private final Map<UUID, PlayerProgress> players = new HashMap<>();
    private int borderExpansions = -1;

    // ---- access -------------------------------------------------------

    public static LevelData get(ServerLevel anyLevel) {
        // Always use the overworld's storage so every dimension shares one file.
        return anyLevel.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LevelData::new, LevelData::load, null), NAME);
    }

    public Entry getEntry(UUID id, Skill skill) {
        PlayerProgress player = players.get(id);
        return player == null ? Entry.INITIAL : player.skills.getOrDefault(skill, Entry.INITIAL);
    }

    /** XP required to go from `level` to `level + 1`. */
    public static int xpForNext(int level) {
        return level < XP_REQUIREMENTS.length ? XP_REQUIREMENTS[Math.max(0, level)] : MAX_XP_REQUIREMENT;
    }

    private static int nextXpRequirement(int previous) {
        // Round the one-percent increase up because XP is earned in whole points.
        int percentageIncrease = Math.ceilDiv(previous, 100);
        return Math.min(MAX_XP_REQUIREMENT, previous + 10 + percentageIncrease);
    }

    /** Adds xp, handles multiple level-ups, marks data dirty. Returns levels gained. */
    public int addXp(UUID id, Skill skill, int amount) {
        if (amount <= 0) {
            return 0;
        }
        PlayerProgress player = players.computeIfAbsent(id, key -> new PlayerProgress());
        Entry entry = player.skills.getOrDefault(skill, Entry.INITIAL);
        Entry updated = advance(entry, (long) entry.xp() + amount);
        int gained = updated.level() - entry.level();
        player.skillPoints = (int) Math.min(Integer.MAX_VALUE, (long) player.skillPoints + gained);
        player.skills.put(skill, updated);
        setDirty();
        return gained;
    }

    private static Entry advance(Entry entry, long xp) {
        int level = entry.level();
        while (level < XP_REQUIREMENTS.length && xp >= XP_REQUIREMENTS[level]) {
            xp -= XP_REQUIREMENTS[level];
            level++;
        }
        if (level >= XP_REQUIREMENTS.length) {
            int levelsGained = (int) Math.min(xp / MAX_XP_REQUIREMENT, Integer.MAX_VALUE - level);
            level += levelsGained;
            xp -= (long) levelsGained * MAX_XP_REQUIREMENT;
        }
        return new Entry(level, (int) Math.min(xp, xpForNext(level) - 1L),
                entry.talentUnlocked(), entry.heartyAppetiteUnlocked(), entry.attributeUpgrades());
    }

    public int skillPoints(UUID id) {
        PlayerProgress player = players.get(id);
        return player == null ? 0 : player.skillPoints;
    }

    public boolean addSkillPoint(UUID id) {
        return addSkillPoints(id, 1);
    }

    public boolean addSkillPoints(UUID id, int amount) {
        if (amount <= 0 || amount > Integer.MAX_VALUE - skillPoints(id)) {
            return false;
        }
        PlayerProgress player = players.computeIfAbsent(id, key -> new PlayerProgress());
        player.skillPoints += amount;
        setDirty();
        return true;
    }

    public boolean unlockTalent(UUID id, Skill skill, boolean heartyAppetite, boolean spendPoint) {
        if (heartyAppetite && skill != Skill.ADVENTURING) {
            return false;
        }
        Entry entry = getEntry(id, skill);
        int requiredLevel = heartyAppetite ? TalentConfig.heartyAppetiteRequiredLevel() : TalentConfig.requiredLevel(skill);
        boolean needsPoint = entry.level() < requiredLevel;
        boolean unlocked = heartyAppetite ? entry.heartyAppetiteUnlocked() : entry.talentUnlocked();
        if (unlocked || (needsPoint && (!spendPoint || skillPoints(id) == 0))) {
            return false;
        }
        PlayerProgress player = players.computeIfAbsent(id, key -> new PlayerProgress());
        if (needsPoint) {
            player.skillPoints--;
        }
        player.skills.put(skill, new Entry(entry.level(), entry.xp(),
                !heartyAppetite || entry.talentUnlocked(), heartyAppetite || entry.heartyAppetiteUnlocked(),
                entry.attributeUpgrades()));
        setDirty();
        return true;
    }

    public boolean upgradeAttribute(UUID id, Skill skill, int expectedUpgrades) {
        PlayerProgress player = players.get(id);
        if (player == null || player.skillPoints == 0) {
            return false;
        }
        Entry entry = getEntry(id, skill);
        if (entry.attributeUpgrades() != expectedUpgrades || entry.attributeUpgrades() >= Skill.MAX_ATTRIBUTE_UPGRADES) {
            return false;
        }
        player.skillPoints--;
        player.skills.put(skill, new Entry(entry.level(), entry.xp(), entry.talentUnlocked(),
                entry.heartyAppetiteUnlocked(), entry.attributeUpgrades() + 1));
        setDirty();
        return true;
    }

    public boolean initializeBorder() {
        if (borderExpansions >= 0) {
            return false;
        }
        borderExpansions = 0;
        setDirty();
        return true;
    }

    public int borderExpansions() {
        return borderExpansions;
    }

    public void recordBorderExpansion() {
        if (borderExpansions < Integer.MAX_VALUE) {
            borderExpansions++;
            setDirty();
        }
    }

    public int claimExplorationXp(UUID id, double distanceFromSpawn) {
        int milestones = (int) (distanceFromSpawn / BLOCKS_PER_EXPLORATION_XP);
        if (milestones <= 0) {
            return 0;
        }
        PlayerProgress player = players.computeIfAbsent(id, key -> new PlayerProgress());
        if (milestones <= player.explorationMilestones) {
            return 0;
        }
        int xp = milestones - player.explorationMilestones;
        player.explorationMilestones = milestones;
        setDirty();
        return xp;
    }

    // ---- persistence --------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("borderExpansions", borderExpansions);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, PlayerProgress> savedPlayer : players.entrySet()) {
            PlayerProgress player = savedPlayer.getValue();
            CompoundTag playerTag = new CompoundTag();
            playerTag.putUUID("id", savedPlayer.getKey());
            playerTag.putInt("explorationMilestones", player.explorationMilestones);
            playerTag.putInt("skillPoints", player.skillPoints);
            CompoundTag skills = new CompoundTag();
            player.skills.forEach((skill, progress) -> {
                CompoundTag entry = new CompoundTag();
                entry.putInt("level", progress.level());
                entry.putInt("xp", progress.xp());
                entry.putBoolean("talentUnlocked", progress.talentUnlocked());
                // Older versions saved the number of purchased upgrades under this key.
                entry.putInt("attributeTier", progress.attributeUpgrades());
                if (skill == Skill.ADVENTURING) {
                    entry.putBoolean("heartyAppetiteUnlocked", progress.heartyAppetiteUnlocked());
                }
                skills.put(skill.id(), entry);
            });
            playerTag.put("skills", skills);
            list.add(playerTag);
        }
        tag.put("players", list);
        return tag;
    }

    public static LevelData load(CompoundTag tag, HolderLookup.Provider registries) {
        LevelData data = new LevelData();
        if (tag.contains("borderExpansions", Tag.TAG_INT)) {
            data.borderExpansions = Math.max(-1, tag.getInt("borderExpansions"));
        }
        ListTag list = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            if (!t.hasUUID("id")) {
                continue;
            }
            PlayerProgress player = new PlayerProgress();
            player.explorationMilestones = Math.max(0, t.getInt("explorationMilestones"));
            player.skillPoints = Math.max(0, t.getInt("skillPoints"));
            CompoundTag skills = t.getCompound("skills");
            for (Skill skill : Skill.values()) {
                if (skills.contains(skill.id(), Tag.TAG_COMPOUND)) {
                    player.skills.put(skill, loadEntry(skills.getCompound(skill.id())));
                }
            }
            // Older saves stored Mining directly on the player record.
            if (t.contains("level", Tag.TAG_ANY_NUMERIC)) {
                player.skills.putIfAbsent(Skill.MINING, loadEntry(t));
            }
            data.players.put(t.getUUID("id"), player);
        }
        return data;
    }

    private static Entry loadEntry(CompoundTag tag) {
        int level = Math.max(0, tag.getInt("level"));
        int xp = Math.max(0, tag.getInt("xp"));
        int upgrades = Math.clamp(tag.getInt("attributeTier"), 0, Skill.MAX_ATTRIBUTE_UPGRADES);
        return advance(new Entry(level, xp, tag.getBoolean("talentUnlocked"),
                tag.getBoolean("heartyAppetiteUnlocked"), upgrades), xp);
    }
}
