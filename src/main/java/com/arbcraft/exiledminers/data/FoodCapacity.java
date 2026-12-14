package com.arbcraft.exiledminers.data;

import net.minecraft.world.food.FoodConstants;

public interface FoodCapacity {
    void arbcraft$setFoodCapacity(int capacity);
    void arbcraft$setExhaustionMultiplier(float multiplier);

    static int fromAdventuring(LevelData.Entry progress) {
        // FoodData stores whole food points. Each five levels add one point.
        long levels = progress.heartyAppetiteUnlocked() ? progress.level() : 0;
        return FoodConstants.MAX_FOOD + (int) ((levels + progress.appetiteUpgrades()) / 5);
    }
}
