package diepio.ability;

import arc.math.Mathf;
import diepio.entity.Tank;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.type.Item;

/**
 * Synchronizes a tank's super charge with the vanilla unit item stack so the
 * ability item (0..100) is rendered by the client HUD.
 */
public final class AbilityItemSync {
    private AbilityItemSync() {}

    public static void sync(Player player, Tank tank) {
        if (player == null || tank == null) return;
        Unit unit = player.unit();
        if (unit == null || unit.dead() || unit.stack == null) return;

        AbilityState state = tank.abilityState;
        if (state == null) return;

        String id = state.selectedId;
        if (id == null || id.isBlank()) {
            if (unit.stack.item != null && isAbilityItem(unit.stack.item)) {
                unit.clearItem();
            }
            return;
        }

        AbilityDefinition definition = AbilityRegistry.get(id);
        Item item = tank.abilityItem != null ? tank.abilityItem : (definition != null ? definition.item() : null);
        if (item == null) return;

        ensureCapacity(unit);
        unit.stack.item = item;
        unit.stack.amount = inventoryAmount(tank);
    }

    /** Restores the item after a drop packet, keeping its remaining charge. */
    public static void restoreAfterDrop(Player player, Tank tank) {
        if (player == null || tank == null) return;
        Unit unit = player.unit();
        if (unit == null || unit.stack == null) return;
        AbilityState state = tank.abilityState;
        if (state == null || state.selectedId == null) return;
        AbilityDefinition definition = AbilityRegistry.get(state.selectedId);
        Item item = tank.abilityItem != null ? tank.abilityItem : (definition != null ? definition.item() : null);
        if (item == null) return;
        ensureCapacity(unit);
        unit.stack.item = item;
        unit.stack.amount = inventoryAmount(tank);
    }

    /** Unit inventory item count is the tank's stored super charge. */
    public static int inventoryAmount(Tank tank) {
        if (tank == null) return 0;
        return Mathf.clamp(Math.round(tank.superCharge), 0, Math.round(AbilityTuning.MAX_CHARGE));
    }

    public static void ensureCapacity(Unit unit) {
        if (unit == null || unit.type == null) return;
        int required = (int) AbilityTuning.MAX_CHARGE;
        if (unit.type.itemCapacity < required) {
            unit.type.itemCapacity = required;
        }
    }

    private static boolean isAbilityItem(Item item) {
        if (item == null) return false;
        for (AbilityDefinition definition : AbilityRegistry.all()) {
            if (definition != null && definition.item() == item) return true;
        }
        return false;
    }
}
