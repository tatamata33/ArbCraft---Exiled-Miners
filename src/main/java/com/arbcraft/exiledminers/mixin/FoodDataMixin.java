package com.arbcraft.exiledminers.mixin;

import com.arbcraft.exiledminers.data.FoodCapacity;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(FoodData.class)
public abstract class FoodDataMixin implements FoodCapacity {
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
