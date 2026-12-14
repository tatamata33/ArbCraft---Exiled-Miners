package com.arbcraft.exiledminers.mixin;

import com.arbcraft.exiledminers.data.FoodCapacity;
import com.arbcraft.exiledminers.data.TalentConfig;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(FoodData.class)
public abstract class FoodDataMixin implements FoodCapacity {
    @Shadow
    private int foodLevel;

    @Unique
    private float arbcraft$exhaustionMultiplier = 1.0F;

    @Override
    public void arbcraft$setExhaustionMultiplier(float multiplier) {
        arbcraft$exhaustionMultiplier = multiplier;
    }

    @ModifyVariable(method = "addExhaustion(F)V", at = @At("HEAD"), argsOnly = true, require = 1)
    private float arbcraft$reduceExhaustion(float amount) {
        return amount > 0 && foodLevel > TalentConfig.FOOD_LEVEL_THRESHOLD
                ? amount * arbcraft$exhaustionMultiplier : amount;
    }

    @Unique
    private int arbcraft$foodCapacity = FoodConstants.MAX_FOOD;

    @Override
    public void arbcraft$setFoodCapacity(int capacity) {
        arbcraft$foodCapacity = capacity;
    }

    @ModifyConstant(method = {"add(IF)V", "needsFood()Z"}, constant = @Constant(intValue = FoodConstants.MAX_FOOD),
            require = 2)
    private int arbcraft$useFoodCapacity(int vanillaCapacity) {
        return arbcraft$foodCapacity;
    }
}
