package com.example.witherstorm.storm;

/**
 * Phase table of the Wither Storm.
 *
 * <p>Phases are stored as a single {@code int} code: {@code major * 100 + hundredths}. For example
 * {@code 5.25 -> 525} and {@code 7.5 -> 750}. This keeps sub-phases (1.1, 1.2, 2.1, 3.1, 3.2, 4.5,
 * 5.25, 6.5, 7.5) exact without floating point drift in synced entity data or NBT.</p>
 */
public final class StormPhase {
    public static final int PHASE_0 = 0;
    public static final int PHASE_1_1 = 110;
    public static final int PHASE_2_1 = 210;
    public static final int PHASE_3_1 = 310;
    public static final int PHASE_3_2 = 320;
    public static final int PHASE_4 = 400;
    public static final int PHASE_4_5 = 450;
    public static final int PHASE_5 = 500;
    public static final int PHASE_5_25 = 525;
    public static final int PHASE_5_5 = 550;
    public static final int PHASE_6 = 600;
    public static final int PHASE_6_5 = 650;
    public static final int PHASE_7 = 700;
    public static final int PHASE_7_5 = 750;
    public static final int MAX_PHASE = PHASE_7_5;

    /** Health of phase 0: the vanilla Wither's 300 points. */
    public static final float HEALTH_PHASE_0 = 300.0F;
    /** Health of the "hunchback" phases (1 - 3). */
    public static final float HEALTH_EARLY = 400.0F;
    /** Health once the storm becomes the "destroyer" (phase 4+). */
    public static final float HEALTH_LATE = 1024.0F;

    /** Entity size multiplier at scale 1.0. Phase 0 matches the vanilla Wither hitbox (0.9 x 3.5). */
    public static final float BASE_WIDTH = 0.9F;
    public static final float BASE_HEIGHT = 3.5F;

    /**
     * Multiplier between the authored GeckoLib model and blocks. The model is about 1.57 blocks tall,
     * so 2.2 puts phase 0 at roughly the vanilla Wither's 3.5 block height.
     */
    public static final float MODEL_SCALE = 2.2F;

    private static final long[] MASS_THRESHOLDS = {0L, 200L, 600L, 1200L, 2400L, 4000L, 6000L, 9000L, 13000L, 18000L, 24000L};
    private static final int[] MASS_PHASES = {
        PHASE_0, PHASE_1_1, PHASE_2_1, PHASE_3_1, PHASE_4, PHASE_4_5, PHASE_5, PHASE_5_5, PHASE_6, PHASE_7, PHASE_7_5
    };

    private StormPhase() {
    }

    public static int major(int phaseCode) {
        return phaseCode / 100;
    }

    /** Human readable phase, e.g. {@code 5.25}. */
    public static String display(int phaseCode) {
        int major = phaseCode / 100;
        int hundredths = phaseCode % 100;
        if (hundredths == 0) {
            return Integer.toString(major);
        }
        return hundredths % 10 == 0
            ? major + "." + (hundredths / 10)
            : major + String.format(".%02d", hundredths);
    }

    public static float maxHealth(int phaseCode) {
        if (phaseCode >= PHASE_4) {
            return HEALTH_LATE;
        }
        return phaseCode >= PHASE_1_1 ? HEALTH_EARLY : HEALTH_PHASE_0;
    }

    /** Model / hitbox scale for a phase. */
    public static float scale(int phaseCode) {
        if (phaseCode >= PHASE_7_5) return 8.0F;
        if (phaseCode >= PHASE_7) return 7.5F;
        if (phaseCode >= PHASE_6_5) return 6.5F;
        if (phaseCode >= PHASE_6) return 6.0F;
        if (phaseCode >= PHASE_5_5) return 4.8F;
        if (phaseCode >= PHASE_5_25) return 4.4F;
        if (phaseCode >= PHASE_5) return 4.0F;
        if (phaseCode >= PHASE_4_5) return 3.2F;
        if (phaseCode >= PHASE_4) return 2.6F;
        if (phaseCode >= PHASE_3_2) return 1.9F;
        if (phaseCode >= PHASE_3_1) return 1.6F;
        if (phaseCode >= PHASE_2_1) return 1.35F;
        if (phaseCode >= PHASE_1_1) return 1.15F;
        return 1.0F;
    }

    /** Number of tractor beams available at a phase. */
    public static int tractorBeams(int phaseCode) {
        if (phaseCode >= PHASE_4) return 3;
        if (phaseCode >= PHASE_2_1) return 1;
        return 0;
    }

    public static boolean hasCoreExposed(int phaseCode) {
        return phaseCode >= PHASE_7_5;
    }

    /**
     * Maps consumed mass to a phase code. Values between thresholds keep the lower phase, matching the
     * "grows while it eats" behaviour of the reference mod.
     */
    public static int fromMass(long mass) {
        int phase = MASS_PHASES[0];
        for (int i = 0; i < MASS_THRESHOLDS.length; i++) {
            if (mass >= MASS_THRESHOLDS[i]) {
                phase = MASS_PHASES[i];
            } else {
                break;
            }
        }
        return phase;
    }

    /** Mass needed for the next phase, or {@code -1} if the storm is fully evolved. */
    public static long massForNextPhase(long mass) {
        for (int i = 0; i < MASS_THRESHOLDS.length; i++) {
            if (mass < MASS_THRESHOLDS[i]) {
                return MASS_THRESHOLDS[i];
            }
        }
        return -1L;
    }

    public static int clamp(int phaseCode) {
        if (phaseCode < 0) return 0;
        return Math.min(phaseCode, MAX_PHASE);
    }
}
