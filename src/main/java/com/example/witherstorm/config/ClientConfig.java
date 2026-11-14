package com.example.witherstorm.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client only rendering / comfort settings.
 */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue DISTANT_STORM_RENDERER = BUILDER
        .comment("Draw a level-of-detail silhouette of the Wither Storm far beyond normal entity render distance.")
        .define("distantStormRenderer", true);

    public static final ModConfigSpec.IntValue DISTANT_RENDER_DISTANCE = BUILDER
        .comment("Maximum distance in blocks at which the distant silhouette is drawn.")
        .defineInRange("distantRenderDistance", 12000, 512, 30000);

    public static final ModConfigSpec.BooleanValue CAMERA_SHAKE = BUILDER
        .comment("Shake the camera during roars and close passes.")
        .define("cameraShake", true);

    public static final ModConfigSpec.DoubleValue PARTICLE_DENSITY = BUILDER
        .comment("Multiplier for storm particles and debris. Use 0 to disable them.")
        .defineInRange("particleDensity", 1.0D, 0.0D, 2.0D);

    public static final ModConfigSpec.BooleanValue SHOW_PHASE_HUD = BUILDER
        .comment("Show the current phase next to the boss bar.")
        .define("showPhaseHud", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
