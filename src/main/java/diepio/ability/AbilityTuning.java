package diepio.ability;

import mindustry.Vars;

/**
 * Central tuning constants for the ability system.
 */
public final class AbilityTuning {
    private AbilityTuning() {}

    /** Maximum super charge. */
    public static final float MAX_CHARGE = 100f;
    /** Minimum level required to choose an ability. */
    public static final int MIN_LEVEL = 15;
    /** Cooldown between any two ability casts, in ticks (2 seconds). */
    public static final float CAST_COOLDOWN = 2f * 60f;
    /** Charge left after the first cast of a double cast. */
    public static final float DOUBLE_CAST_HALF = 50f;
    /** Shared action radius (in tiles) for every ability. */
    public static final float ACTION_RADIUS_TILES = 40f;
    /** Base maximum stat level before research. */
    public static final int BASE_MAX_STAT_LEVEL = 6;
    /** Absolute maximum stat level with all research. */
    public static final int MAX_STAT_LEVEL = 12;

    public static float actionRadius() {
        float tile = Vars.tilesize > 0 ? Vars.tilesize : 8f;
        return ACTION_RADIUS_TILES * tile;
    }
}
