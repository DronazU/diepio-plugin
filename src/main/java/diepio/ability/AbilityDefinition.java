package diepio.ability;

import diepio.entity.Tank;
import mindustry.gen.Player;
import mindustry.type.Item;

/**
 * Contract for an ability. New abilities only need to implement this contract
 * and register themselves in {@link AbilityRegistry}.
 */
public abstract class AbilityDefinition {
    public final String id;
    public final String name;
    public final String description;

    protected AbilityDefinition(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    /** Item shown in the unit inventory and used to activate the ability. */
    public abstract Item item();

    /** Research node that unlocks this ability (may be null for test abilities). */
    public String researchId() {
        return "ability." + id;
    }

    /** Called when the player chooses this ability for the current life. */
    public void onSelected(Player player, Tank tank) {
    }

    /** Called when the player dies or the state is reset. */
    public void onRemoved(Player player, Tank tank) {
    }

    /** Per-tick update for the selected ability. */
    public void update(Player player, Tank tank, AbilityState state) {
    }

    /** Global per-tick update for ability-owned world state (projectiles, areas, etc.). */
    public void update(float deltaTicks) {
    }

    /** Whether the ability currently has enough unlocked features to be cast. */
    public boolean canCast(Player player, Tank tank, AbilityState state) {
        return true;
    }

    /** Executes the ability toward the given world position. */
    public abstract boolean cast(Player player, Tank tank, AbilityState state, float aimX, float aimY);

    /** Shared action radius in world units for every ability. */
    public float actionRadius(Tank tank) {
        return AbilityTuning.actionRadius();
    }

    /** Radius of the impact area. */
    public float impactRadius(Tank tank) {
        return 24f;
    }

    /** Whether the next cast uses the double-cast cycle (100 -> 50 -> 0). */
    public boolean supportsDoubleCast(Tank tank) {
        return false;
    }
}
