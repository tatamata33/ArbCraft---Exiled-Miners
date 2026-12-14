package com.arbcraft.exiledminers.data;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.EnumMap;
import java.util.Map;

public final class TalentConfig {
    public static final int FOOD_LEVEL_THRESHOLD = 10;
    public static final int DEFAULT_HEARTY_APPETITE_LEVEL = 5;

    private record Settings(ModConfigSpec spec, ModConfigSpec.IntValue requiredLevel, ModConfigSpec.IntValue bonus) {
    }

    private static final Map<Skill, Settings> SETTINGS = new EnumMap<>(Skill.class);
    private static final ModConfigSpec.IntValue HEARTY_APPETITE_REQUIRED_LEVEL;

    static {
        SETTINGS.put(Skill.MINING, create("miningSpeedPercent", 1, 100, "Bonus mining speed in percent."));
        SETTINGS.put(Skill.FIGHTING, create("attackSpeedPercent", 2, 100, "Bonus attack speed in percent."));
        ModConfigSpec.Builder adventuring = new ModConfigSpec.Builder();
        HEARTY_APPETITE_REQUIRED_LEVEL = adventuring
                .comment("Minimum Adventuring level required to unlock Hearty Appetite.")
                .defineInRange("heartyAppetiteRequiredLevel", DEFAULT_HEARTY_APPETITE_LEVEL, 1, Integer.MAX_VALUE);
        SETTINGS.put(Skill.ADVENTURING, create(adventuring, "exhaustionReductionPercent", 5, 100,
                "Well Fed reduces exhaustion by this percent while food is above " + FOOD_LEVEL_THRESHOLD + "."));
        SETTINGS.put(Skill.ARCHERY, create("arrowsPerKill", 1, 64, "Normal arrows granted per mob killed with an arrow."));
    }

    private static Settings create(String bonusKey, int defaultBonus, int maximumBonus, String description) {
        return create(new ModConfigSpec.Builder(), bonusKey, defaultBonus, maximumBonus, description);
    }

    private static Settings create(ModConfigSpec.Builder builder, String bonusKey, int defaultBonus,
                                   int maximumBonus, String description) {
        ModConfigSpec.IntValue requiredLevel = builder
                .comment("Minimum level in this skill required to unlock its talent.")
                .defineInRange("requiredLevel", 2, 1, Integer.MAX_VALUE);
        ModConfigSpec.IntValue bonus = builder.comment(description)
                .defineInRange(bonusKey, defaultBonus, 0, maximumBonus);
        return new Settings(builder.build(), requiredLevel, bonus);
    }

    public static void register(ModContainer container) {
        SETTINGS.forEach((skill, settings) ->
                container.registerConfig(ModConfig.Type.SERVER, settings.spec(), skill.id() + "_config.toml"));
    }

    public static int requiredLevel(Skill skill) {
        return SETTINGS.get(skill).requiredLevel().getAsInt();
    }

    public static int bonus(Skill skill) {
        return SETTINGS.get(skill).bonus().getAsInt();
    }

    public static int heartyAppetiteRequiredLevel() {
        return HEARTY_APPETITE_REQUIRED_LEVEL.getAsInt();
    }

    private TalentConfig() {
    }
}
