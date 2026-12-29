package diepio.ability;

import arc.graphics.Color;
import arc.math.Mathf;
import diepio.entity.Tank;
import mindustry.content.Fx;
import mindustry.gen.Player;
import mindustry.gen.Unit;

/**
 * Handles super charge accumulation according to the ability rules.
 */
public final class AbilityCharge {
    private AbilityCharge() {}

    public static boolean canAccumulate(Tank tank) {
        if (tank == null) return false;
        AbilityState state = tank.abilityState;
        if (state == null) return false;
        if (tank.level < AbilityTuning.MIN_LEVEL) return false;
        if (state.selectedId == null || state.selectedId.isBlank()) return false;
        if (state.awaitingSecondCast) return false;
        return true;
    }

    public static boolean isFull(Tank tank) {
        return tank != null
                && tank.superCharge >= AbilityTuning.MAX_CHARGE - 0.001f;
    }

    /** Formula: charge += 100 * superChargeRate * virtualDamage, where virtualDamage = Tank.damage(). */
    public static float gainFor(Tank tank) {
        if (tank == null) return 0f;
        return AbilityTuning.MAX_CHARGE * tank.superChargeRate * tank.damage();
    }

    /**
     * Adds an arbitrary charge amount while respecting level, selection and double-cast blocks.
     */
    public static float addCharge(Player player, Tank tank, float amount) {
        if (!canAccumulate(tank) || amount <= 0f) return 0f;
        AbilityState state = tank.abilityState;
        float before = tank.superCharge;
        if (before >= AbilityTuning.MAX_CHARGE) return 0f;

        tank.superCharge = Mathf.clamp(before + amount, 0f, AbilityTuning.MAX_CHARGE);
        boolean justFilled = false;
        if (!state.fullFxShown && tank.superCharge >= AbilityTuning.MAX_CHARGE) {
            state.fullFxShown = true;
            justFilled = true;
        }
        AbilityItemSync.sync(player, tank);
        if (justFilled) {
            notifyFull(player, tank);
        }
        return tank.superCharge - before;
    }

    /** Adds charge for damage dealt to an enemy player. */
    public static float addFromAttack(Player player, Tank tank) {
        if (!canAccumulate(tank)) return 0f;
        return addCharge(player, tank, gainFor(tank));
    }

    private static void notifyFull(Player player, Tank tank) {
        if (player == null) return;
        Unit unit = player.unit();
        if (unit == null) return;
        AbilityManager.broadcastEffect(Fx.sparkExplosion, unit.x, unit.y, 0f, Color.valueOf("ffd37f"));
        AbilityManager.broadcastEffect(Fx.fireHit, unit.x, unit.y, 0f, Color.valueOf("ff9d5c"));
    }
}
