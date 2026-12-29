package diepio.ability;

/**
 * Per-life state of a player's selected ability.
 */
public class AbilityState {
    public String selectedId;
    public boolean awaitingSecondCast;
    public float cooldown;
    public boolean fullFxShown;

    public void reset() {
        selectedId = null;
        awaitingSecondCast = false;
        cooldown = 0f;
        fullFxShown = false;
    }

    public void resetCharge() {
        awaitingSecondCast = false;
        fullFxShown = false;
    }
}
