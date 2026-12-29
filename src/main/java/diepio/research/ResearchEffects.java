package diepio.research;

import diepio.ability.AbilityTuning;
import mindustry.type.Item;

public class ResearchEffects {
    private ResearchEffects() {}

    public static ResearchEffect setItemAvailable(Item item) {
        return (player, tank) -> {
            if (tank != null && item != null && !tank.avaliableItems.contains(item)) {
                tank.avaliableItems.add(item);
            }
        };
    }

    public static ResearchEffect increaceScoreGainBonus(float percent) {
        return (player, tank) -> tank.scoreGainBonus += percent;
    }

    public static ResearchEffect increaceResourceGainBonus(float percent) {
        return (player, tank) -> tank.resourceGainBonus += percent;
    }

    public static ResearchEffect increaceDamageBonus(float percent) {
        return (player, tank) -> tank.damageBonus += percent;
    }

    public static ResearchEffect increaceMaxStatLevel() {
        return (player, tank) -> {
            if (tank != null) {
                tank.maxStatLevel = Math.min(AbilityTuning.MAX_STAT_LEVEL, tank.maxStatLevel + 1);
            }
        };
    }

    /** Unlocks an ability for selection (adds it to the tank's researched abilities). */
    public static ResearchEffect unlockAbility(String abilityId) {
        return (player, tank) -> {
            if (tank != null && abilityId != null && !tank.researchAbilities.contains(abilityId)) {
                tank.researchAbilities.add(abilityId);
            }
        };
    }

    /** Marks a tier research as unlocked; actual gating checks the research node id. */
    public static ResearchEffect unlockAbilityTier(String abilityId, int tier) {
        return (player, tank) -> {
            if (tank != null && abilityId != null && !tank.researchAbilities.contains(abilityId)) {
                tank.researchAbilities.add(abilityId);
            }
        };
    }
}
