package com.arbcraft.exiledminers.data;

import net.minecraft.world.food.FoodConstants;

public interface FoodCapacity {
    void arbcraft$setFoodCapacity(int capacity);

    static int fromAdventuring(LevelData.Entry progress) {
        // FoodData stores whole food points. Each five levels add one point.
        return FoodConstants.MAX_FOOD + (progress.heartyAppetiteUnlocked() ? progress.level() / 5 : 0);
    }
}
