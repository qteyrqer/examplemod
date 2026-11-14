package com.example.witherstorm.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Per-world settings. NeoForge stores these in {@code serverconfig/witherstorm-server.toml} inside the
 * save folder, so two worlds can have different Wither Storm tuning.
 */
public final class ServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue RESUMMON_PHASE = BUILDER
        .comment("Phase a Wither Storm is summoned at when rebuilt with a Withered Beacon.")
        .defineInRange("resummonPhase", 400, 0, 750);

    public static final ModConfigSpec.IntValue RESUMMON_GRACE_MINUTES = BUILDER
        .comment("Minutes the re-summoned storm ignores players before it starts hunting again.")
        .defineInRange("resummonGraceMinutes", 3, 0, 120);

    public static final ModConfigSpec.IntValue CHASE_DURATION_SECONDS = BUILDER
        .comment("How long a single chase lasts before the storm gives up on an unreachable target.")
        .defineInRange("chaseDurationSeconds", 90, 10, 600);

    public static final ModConfigSpec.IntValue PLAYING_DEAD_SECONDS = BUILDER
        .comment("How long the storm plays dead after being hit by a Formidibomb.")
        .defineInRange("playingDeadSeconds", 20, 0, 300);

    public static final ModConfigSpec.BooleanValue FORMIDIBOMB_ENABLED = BUILDER
        .comment("Allow the Formidibomb to knock the storm out of its shell (phase 4+ only).")
        .define("formidibombEnabled", true);

    public static final ModConfigSpec.BooleanValue ABSORB_BLOCKS = BUILDER
        .comment("Let the storm destroy terrain. Ignored when the mobGriefing game rule is off.")
        .define("absorbBlocks", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ServerConfig() {
    }
}
