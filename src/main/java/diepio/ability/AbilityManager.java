package diepio.ability;

import arc.audio.Sound;
import arc.graphics.Color;
import arc.math.Angles;
import arc.util.Time;
import diepio.System;
import diepio.entity.Tank;
import mindustry.Vars;
import mindustry.entities.Effect;
import mindustry.gen.Call;
import mindustry.gen.DropItemCallPacket;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.input.InputHandler;
import mindustry.net.Net;

/**
 * Facade of the ability system.
 *
 * Everything outside of the ability package interacts with abilities through
 * this class: selection, casting, charge item synchronization and the
 * DropItem activation packet. Concrete ability content lives outside of this
 * package and registers itself through {@link AbilityRegistry}.
 */
public final class AbilityManager {
    private static final float EPS = 0.001f;

    private static boolean initialized;
    private static Net dropHandlerNet;

    private AbilityManager() {}

    /** Initializes the ability registry and intercepts the vanilla drop-item packet. */
    public static synchronized void init() {
        if (!initialized) {
            initialized = true;
            AbilityRegistry.init();
        }
        ensureDropHandler();
    }

    private static synchronized void ensureDropHandler() {
        if (Vars.net == null || dropHandlerNet == Vars.net) return;
        Vars.net.handleServer(DropItemCallPacket.class, (con, packet) -> {
            if (con == null || con.player == null || packet == null) return;
            Player player = con.player;
            Tank tank = System.tanks.get(player.uuid());
            AbilityState state = tank != null ? tank.abilityState : null;
            boolean abilityDrop = tank != null && state != null
                    && state.selectedId != null && !state.selectedId.isBlank();

            if (abilityDrop) {
                handleDropItem(player, packet.angle);
                return;
            }

            // Preserve the vanilla drop behaviour for players without an ability.
            Unit unit = player.unit();
            if (unit != null && unit.stack != null && unit.stack.amount > 0 && unit.stack.item != null) {
                InputHandler.dropItem(player, packet.angle);
            }
        });
        dropHandlerNet = Vars.net;
    }

    public static boolean isUnlocked(Tank tank, AbilityDefinition definition) {
        if (tank == null || definition == null) return false;
        if (tank.hasAbility(definition.id)) return true;
        String researchId = definition.researchId();
        return researchId != null && tank.hasResearch(researchId);
    }

    /** True when the player can currently choose an ability (once per life, level 15+). */
    public static boolean canSelect(Player player, Tank tank, AbilityDefinition definition) {
        if (player == null) return false;
        return canSelect(tank, definition);
    }

    public static boolean canSelect(Tank tank, AbilityDefinition definition) {
        if (tank == null || definition == null) return false;
        if (tank.level < AbilityTuning.MIN_LEVEL) return false;
        AbilityState state = tank.abilityState;
        if (state == null || state.selectedId != null) return false;
        return isUnlocked(tank, definition);
    }

    /** Selects an ability for the current life. */
    public static boolean selectAbility(Player player, String id) {
        if (player == null || id == null) return false;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return false;

        AbilityDefinition definition = AbilityRegistry.get(id);
        if (!canSelect(player, tank, definition)) return false;

        AbilityState state = tank.abilityState;
        if (state == null) {
            state = tank.abilityState = new AbilityState();
        }
        state.reset();
        state.selectedId = definition.id;
        tank.abilityItem = definition.item();
        definition.onSelected(player, tank);
        AbilityItemSync.sync(player, tank);
        return true;
    }

    /**
     * Whether a cast can currently be performed: full charge (or 50 for the
     * second cast of a double cast), cooldown finished, level and selection valid.
     */
    public static boolean isReadyToCast(Tank tank) {
        if (tank == null || tank.level < AbilityTuning.MIN_LEVEL) return false;
        AbilityState state = tank.abilityState;
        if (state == null || state.selectedId == null || state.selectedId.isBlank()) return false;
        if (state.cooldown > EPS) return false;

        AbilityDefinition definition = AbilityRegistry.get(state.selectedId);
        if (definition == null) return false;

        if (state.awaitingSecondCast) {
            return tank.superCharge >= AbilityTuning.DOUBLE_CAST_HALF - EPS;
        }
        return tank.superCharge >= AbilityTuning.MAX_CHARGE - EPS;
    }

    /**
     * Casts the selected ability toward the given world position. Consumes the
     * charge according to the double-cast cycle and starts the cooldown.
     */
    public static boolean castSelected(Player player, Tank tank, float aimX, float aimY) {
        if (player == null || tank == null) return false;
        ensureDropHandler();

        AbilityState state = tank.abilityState;
        if (state == null || state.selectedId == null) return false;
        if (!isReadyToCast(tank)) return false;

        AbilityDefinition definition = AbilityRegistry.get(state.selectedId);
        if (definition == null || !definition.canCast(player, tank, state)) return false;
        if (!definition.cast(player, tank, state, aimX, aimY)) return false;

        if (definition.supportsDoubleCast(tank)) {
            if (state.awaitingSecondCast) {
                tank.superCharge = 0f;
                state.awaitingSecondCast = false;
            } else {
                tank.superCharge = AbilityTuning.DOUBLE_CAST_HALF;
                state.awaitingSecondCast = true;
            }
        } else {
            tank.superCharge = 0f;
            state.awaitingSecondCast = false;
        }
        state.fullFxShown = false;
        state.cooldown = AbilityTuning.CAST_COOLDOWN;

        AbilityItemSync.sync(player, tank);
        return true;
    }

    /**
     * Called by the intercepted DropItemCallPacket. The packet is sent on mouse
     * release while the player holds the ability item; it activates the ability
     * and always restores the item with its remaining charge.
     */
    public static boolean handleDropItem(Player player, float angle) {
        if (player == null) return false;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return false;

        AbilityState state = tank.abilityState;
        AbilityDefinition definition = state != null && state.selectedId != null
                ? AbilityRegistry.get(state.selectedId) : null;
        Unit unit = player.unit();

        boolean cast = false;
        if (definition != null && unit != null && !unit.dead() && unit.isValid()) {
            float maxRange = Math.max(1f, definition.actionRadius(tank));
            float mouseDx = player.mouseX - unit.x;
            float mouseDy = player.mouseY - unit.y;
            float mouseDist = (float) Math.sqrt(mouseDx * mouseDx + mouseDy * mouseDy);
            boolean hasMouse = player.mouseX != 0f || player.mouseY != 0f;

            float useAngle = angle;
            if (Float.isNaN(useAngle)) {
                useAngle = mouseDist > 0.001f ? Angles.angle(mouseDx, mouseDy) : unit.rotation;
            }

            float distance = hasMouse && mouseDist > 0.5f ? Math.min(mouseDist, maxRange) : maxRange;
            float aimX = unit.x + Angles.trnsx(useAngle, distance);
            float aimY = unit.y + Angles.trnsy(useAngle, distance);

            cast = castSelected(player, tank, aimX, aimY);
        }

        // Never lose the ability item: restore it with the remaining charge (50/0/current).
        AbilityItemSync.restoreAfterDrop(player, tank);
        return cast;
    }

    /** Plays an effect for all connected players (visual effects are global). */
    public static void broadcastEffect(Effect effect, float x, float y, float rotation, Color color) {
        if (effect == null) return;
        if (Vars.net == null || !Vars.net.server()) return;
        Call.effect(effect, x, y, rotation, color == null ? Color.white : color);
    }

    /** Plays a positional built-in sound for all connected players. */
    public static void broadcastSound(Sound sound, float x, float y, float volume, float pitch) {
        if (sound == null) return;
        if (Vars.net == null || !Vars.net.server()) return;
        Call.soundAt(sound, x, y, volume, pitch);
    }

    /** Called every server tick. */
    public static void update() {
        update(Time.delta);
    }

    public static void update(float deltaTicks) {
        ensureDropHandler();
        float delta = deltaTicks > 0f ? deltaTicks : 0f;

        updatePlayers(delta);
        for (AbilityDefinition definition : AbilityRegistry.all()) {
            if (definition != null) definition.update(delta);
        }
    }

    private static void updatePlayers(float delta) {
        if (Groups.player == null) return;
        for (Player player : Groups.player) {
            if (player == null || !player.isAdded()) continue;
            Tank tank = System.tanks.get(player.uuid());
            if (tank == null) continue;

            AbilityState state = tank.abilityState;
            if (state == null) {
                state = tank.abilityState = new AbilityState();
            }

            if (state.cooldown > 0f) {
                state.cooldown = Math.max(0f, state.cooldown - delta);
            }

            AbilityDefinition definition = state.selectedId != null
                    ? AbilityRegistry.get(state.selectedId) : null;
            if (definition == null) {
                continue;
            }

            definition.update(player, tank, state);

            Unit unit = player.unit();
            if (unit == null || unit.dead() || !unit.isValid() || tank.level < AbilityTuning.MIN_LEVEL) {
                continue;
            }

            AbilityItemSync.sync(player, tank);
        }
    }

    /** Resets per-life stats and ability state on death/respawn. */
    public static void resetLife(Player player, Tank tank) {
        if (tank == null) return;

        AbilityState state = tank.abilityState;
        if (state != null && state.selectedId != null) {
            AbilityDefinition definition = AbilityRegistry.get(state.selectedId);
            if (definition != null) definition.onRemoved(player, tank);
        }

        if (player != null) {
            Unit unit = player.unit();
            if (unit != null && unit.stack != null) {
                unit.clearItem();
            }
        }

        tank.resetLifeStats();
        tank.abilityItem = null;
        if (player != null) {
            AbilityItemSync.sync(player, tank);
        }
    }

    /** Call when a player leaves the server. */
    public static void onPlayerLeave(Player player) {
        if (player == null) return;
    }
}
