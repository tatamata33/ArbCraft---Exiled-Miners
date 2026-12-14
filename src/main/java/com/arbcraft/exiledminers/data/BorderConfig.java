package com.arbcraft.exiledminers.data;

import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class BorderConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ENABLED = BUILDER
            .comment("Enable the expandable world border. Reopen the world after editing these settings.")
            .worldRestart().define("enabled", true);
    public static final ModConfigSpec.IntValue INITIAL_SIZE = BUILDER
            .comment("Starting width in blocks. Changing this recalculates the width using purchased expansions.")
            .worldRestart().defineInRange("initialSize", 10, 2, (int) WorldBorder.MAX_SIZE);
    public static final ModConfigSpec.IntValue SIZE_INCREASE = BUILDER
            .comment("Blocks added to the total width per expansion, including previously purchased expansions.")
            .worldRestart().defineInRange("sizeIncreasePerLevel", 1, 1, (int) WorldBorder.MAX_SIZE);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private BorderConfig() {
    }
}
