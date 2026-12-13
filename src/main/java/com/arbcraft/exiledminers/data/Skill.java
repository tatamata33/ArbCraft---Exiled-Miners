package com.arbcraft.exiledminers.data;

import net.minecraft.network.chat.Component;

public enum Skill {
    MINING("mining", 1),
    FIGHTING("fighting", 2),
    ADVENTURING("adventuring", 1),
    ARCHERY("archery", 2);

    public static final int MAX_ATTRIBUTE_TIER = 10;

    private final String id;
    private final int attributePercentPerTier;

    Skill(String id, int attributePercentPerTier) {
        this.id = id;
        this.attributePercentPerTier = attributePercentPerTier;
    }

    public String id() {
        return id;
    }

    public Component displayName() {
        return Component.translatable("arbcraftexiledminers.skill." + id);
    }

    public Component attributeName() {
        return Component.translatable("arbcraftexiledminers.attribute." + id);
    }

    public int attributeBonus(int tier) {
        return attributePercentPerTier * tier;
    }
}
