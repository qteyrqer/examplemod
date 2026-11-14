package com.example.witherstorm.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Settings that apply to every world and both sides.
 */
public final class CommonConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue AUTO_SPAWN = BUILDER
        .comment("Spawn a Wither Storm automatically once the world has been loaded for a while.")
        .define("autoSpawnWitherStorm", false);

    public static final ModConfigSpec.IntValue AUTO_SPAWN_DELAY_MINUTES = BUILDER
        .comment("Minutes to wait before the automatically spawned Wither Storm appears (1-120).")
        .defineInRange("autoSpawnDelayMinutes", 1, 1, 120);

    public static final ModConfigSpec.DoubleValue EVOLUTION_RATE_DEFAULT = BUILDER
        .comment("Default value of the witherstorm:evolution_rate attribute. 0.1 evolves 10x faster, 10 is the slowest.")
        .defineInRange("evolutionRateDefault", 1.0D, 0.1D, 10.0D);

    public static final ModConfigSpec.IntValue ABSORB_BLOCK_BUDGET = BUILDER
        .comment("Maximum number of blocks the storm may absorb per absorption scan.")
        .defineInRange("absorbBlockBudget", 8, 1, 1024);

    public static final ModConfigSpec.IntValue ABSORB_SCAN_INTERVAL = BUILDER
        .comment("Ticks between absorption scans. Higher values cost less CPU but eat slower.")
        .defineInRange("absorbScanInterval", 20, 1, 200);

    public static final ModConfigSpec.IntValue TRACTOR_BEAM_RANGE = BUILDER
        .comment("Range in blocks of a single tractor beam.")
        .defineInRange("tractorBeamRange", 24, 4, 96);

    public static final ModConfigSpec.IntValue MAX_ACTIVE_CLUSTERS = BUILDER
        .comment("Maximum number of flying block clusters a single storm may have at once.")
        .defineInRange("maxActiveBlockClusters", 32, 0, 256);

    public static final ModConfigSpec.BooleanValue SKY_DARKENING = BUILDER
        .comment("Darken the sky around the Wither Storm according to its phase.")
        .define("skyDarkening", true);

    public static final ModConfigSpec.BooleanValue BOSS_MUSIC = BUILDER
        .comment("Play the Wither Storm boss music. Disabled by default, matching the reference mod.")
        .define("bossMusic", false);

    public static final ModConfigSpec.ConfigValue<String> TARGETING_MODE = BUILDER
        .comment("Ultimate target selection: nearest, furthest, random, or randomized.")
        .define("ultimateTargetingMode", "nearest");

    public static final ModConfigSpec.IntValue CHUNK_LOAD_RADIUS = BUILDER
        .comment("Chunk radius kept force loaded around the storm so it stays active without players.")
        .defineInRange("chunkLoadRadius", 2, 0, 8);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private CommonConfig() {
    }
}
