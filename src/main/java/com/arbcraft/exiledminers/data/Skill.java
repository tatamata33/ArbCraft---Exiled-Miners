package com.arbcraft.exiledminers.data;

import net.minecraft.network.chat.Component;

public enum Skill {
    MINING("mining", 1),
    FIGHTING("fighting", 2),
    ADVENTURING("adventuring", 1),
    ARCHERY("archery", 2);

    public static final int UPGRADES_PER_ATTRIBUTE_TIER = 100;
    public static final int MAX_ATTRIBUTE_UPGRADES = 10 * UPGRADES_PER_ATTRIBUTE_TIER;

    private final String id;
    private final int attributePercentPerUpgrade;

    Skill(String id, int attributePercentPerUpgrade) {
        this.id = id;
        this.attributePercentPerUpgrade = attributePercentPerUpgrade;
    }

    public String id() {
        return id;
    }

    public Component displayName() {
        return Component.translatable("arbcraftexiledminers.skill." + id);
    }

    public int attributeBonus(int upgrades) {
        return attributePercentPerUpgrade * upgrades;
    }
}
