package diepio.entity;

import arc.graphics.Color;
import arc.math.Mathf;
import arc.struct.Seq;
import arc.util.Time;
import diepio.System;
import diepio.ability.AbilityState;
import diepio.ability.AbilityTuning;
import diepio.content.DpContent;
import mindustry.content.Fx;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.type.Item;
import mindustry.type.StatusEffect;

public class Tank {
    // ---------------------------------------------------------------------
    // Constants
    // ---------------------------------------------------------------------
    public static final int MAX_LEVEL = 45;
    public static final float LEVEL_SCORE_FACTOR = 11.75f;
    public static final float DEFAULT_SUPER_CHARGE_RATE = 0.08f;

    // ---------------------------------------------------------------------
    // Per-life state (reset on death / respawn)
    // ---------------------------------------------------------------------
    public float health = System.BASE_TANK_HEALTH;
    public int level = MAX_LEVEL;
    public int score = 0;
    public int statPoints = 0;
    public Bonus bonus = new Bonus();

    public static class Bonus {
        public int healthRegeneration = 0;
        public int maxHealth = 0;
        public int bodyDamage = 0;
        public int bulletDamage = 0;
        public int reload = 0;
        public int movementSpeed = 0;
        public int shield = 0;
        public int ability = 0;
    }

    /** The item shown in the inventory and used to activate the selected ability. */
    public Item abilityItem;
    /** Stored super charge, 0..100. Mirrored by the ability item count in the unit inventory. */
    public float superCharge = 0f;
    /** Super charge rate, e.g. 0.08 means +8% of virtual damage per hit. */
    public float superChargeRate = DEFAULT_SUPER_CHARGE_RATE;
    /** Per-life state of the selected ability. */
    public AbilityState abilityState = new AbilityState();

    // ---------------------------------------------------------------------
    // Persistent player data (not reset on death)
    // ---------------------------------------------------------------------
    public int maxStatLevel = 6;
    public String uuid = "";
    public int tier = 0;

    public long globalScore;
    public int kills;
    public int frags;
    public String rang = "";
    public boolean respawnPenaltyApplied;

    public Seq<String> researchTanks = new Seq<>();
    public Seq<String> researchAbilities = new Seq<>();
    public Seq<String> researchEvolutionTree = new Seq<>();
    public Seq<String> items = new Seq<>();
    public Seq<Item> avaliableItems = new Seq<>();
    public Seq<String> researches = new Seq<>();

    /** Research bonus. */
    public float scoreGainBonus = 0f;
    public float resourceGainBonus = 0f;
    public float damageBonus = 0f;

    // ---------------------------------------------------------------------
    // Research helpers
    // ---------------------------------------------------------------------
    public boolean hasResearch(String id) {
        return id != null && researches.contains(id);
    }

    public boolean hasAbility(String id) {
        return id != null && researchAbilities.contains(id);
    }

    public void resetResearchStats() {
        researchAbilities.clear();
        avaliableItems.clear();
        scoreGainBonus = 0f;
        resourceGainBonus = 0f;
        maxStatLevel = 6;
    }

    // ---------------------------------------------------------------------
    // Life state helpers
    // ---------------------------------------------------------------------
    /**
     * Resets all per-life state (stats, stat points and the selected ability).
     * Persistent data (level, research, score) is preserved.
     */
    public void resetLifeStats() {
        bonus = new Bonus();
        health = maxHealth();
        statPoints = statPointsForLevel(level);
        abilityItem = null;
        superCharge = 0f;
        if (abilityState == null) {
            abilityState = new AbilityState();
        } else {
            abilityState.reset();
        }
    }

    /** Total stat points granted by the given level. */
    public static int statPointsForLevel(int level) {
        int points = 0;
        for (int i = 2; i <= level; i++) {
            if (grantsStatPoint(i)) points++;
        }
        return points;
    }

    public static boolean grantsStatPoint(int level) {
        if (level <= 1) return false;
        if (level <= 15) return true;
        if (level <= 30) return level % 2 == 0;
        return level % 3 == 0;
    }

    // ---------------------------------------------------------------------
    // Score and level
    // ---------------------------------------------------------------------
    public void addScore(int amount) {
        if (amount <= 0) return;
        int gained = Math.round(amount * (1f + scoreGainBonus));
        score += gained;
        globalScore += gained;
    }

    public void updateLevel(Player player) {
        int newLevel = levelForScore(score);

        if (newLevel > level) {
            for (int i = level + 1; i <= newLevel; i++) {
                if (grantsStatPoint(i)) statPoints++;
            }

            level = newLevel;
            if (player != null && player.con != null) {
                Call.effect(player.con(), Fx.explosion, player.x, player.y, 0f, Color.white);
            }
        }
    }

    public static int levelForScore(int score) {
        return Math.min(MAX_LEVEL, 1 + (int) Mathf.sqrt(Math.max(0, score) / LEVEL_SCORE_FACTOR));
    }

    public static int scoreForLevel(int targetLevel) {
        int steps = Math.max(0, targetLevel - 1);
        return (int) Math.ceil(steps * (double) steps * LEVEL_SCORE_FACTOR);
    }

    public static int scoreForMaxLevel() {
        return scoreForLevel(MAX_LEVEL);
    }

    public static int maxRespawnScore() {
        return scoreForMaxLevel() / 2;
    }

    public static int respawnScore(int score) {
        return Math.min(Math.max(0, score) / 2, maxRespawnScore());
    }

    public int applyRespawnPenalty() {
        score = respawnScore(score);
        return score;
    }

    // ---------------------------------------------------------------------
    // Items
    // ---------------------------------------------------------------------
    public int itemCount(String itemId) {
        if (itemId == null) return 0;
        int count = 0;
        for (int i = 0; i < items.size; i++) {
            if (itemId.equals(items.get(i))) count++;
        }
        return count;
    }

    public void addItem(String itemId) {
        addItem(itemId, 1);
    }

    public void addItem(String itemId, int amount) {
        if (itemId == null || itemId.isBlank() || amount <= 0) return;
        for (int i = 0; i < amount; i++) items.add(itemId);
    }

    public boolean consumeItem(String itemId, int amount) {
        if (itemId == null || amount <= 0) return true;
        if (itemCount(itemId) < amount) return false;
        for (int i = items.size - 1; i >= 0 && amount > 0; i--) {
            if (itemId.equals(items.get(i))) {
                items.remove(i);
                amount--;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------------
    // Stat upgrades
    // ---------------------------------------------------------------------
    public int upgradeLevel(String stat) {
        if (stat == null) return -1;
        return switch (stat) {
            case "healthRegeneration" -> bonus.healthRegeneration;
            case "maxHealth" -> bonus.maxHealth;
            case "bodyDamage" -> bonus.bodyDamage;
            case "bulletDamage" -> bonus.bulletDamage;
            case "reload" -> bonus.reload;
            case "movementSpeed" -> bonus.movementSpeed;
            case "ability" -> bonus.ability;
            default -> -1;
        };
    }

    public boolean upgrade(String stat) {
        int current = upgradeLevel(stat);
        if (current < 0 || statPoints <= 0 || current >= maxStatLevel) return false;

        switch (stat) {
            case "healthRegeneration" -> bonus.healthRegeneration++;
            case "maxHealth" -> {
                bonus.maxHealth++;
                health = Math.min(health, maxHealth());
            }
            case "bodyDamage" -> bonus.bodyDamage++;
            case "bulletDamage" -> bonus.bulletDamage++;
            case "reload" -> bonus.reload++;
            case "movementSpeed" -> bonus.movementSpeed++;
            case "ability" -> bonus.ability++;
            default -> {
                return false;
            }
        }

        statPoints--;
        return true;
    }

    // ---------------------------------------------------------------------
    // Combat stats and periodic update
    // ---------------------------------------------------------------------
    public int damage() {
        return Math.round(System.BASE_TANK_DAMAGE * (1 + this.bonus.bulletDamage) * (1 + this.damageBonus));
    }

    public float maxHealth() {
        return System.BASE_TANK_HEALTH * (1 + bonus.maxHealth);
    }

    public void regenHealth() {
        this.health = Math.min(maxHealth(), this.health + System.BASE_TANK_HEALTH_REGEN * Time.delta * (1 + bonus.healthRegeneration));
    }

    public void update() {
        Player player = Groups.player.find(p -> p.uuid().equals(this.uuid));
        if (player == null) return;

        this.regenHealth();
        this.applySpeedEffect(player);
        this.applyReloadEffect(player);
    }

    public void applyReloadEffect(Player player) {
        if (player == null || player.unit() == null) return;
        StatusEffect effect = switch (this.bonus.reload) {
            case 1 -> DpContent.dpReload1;
            case 2 -> DpContent.dpReload2;
            case 3 -> DpContent.dpReload3;
            case 4 -> DpContent.dpReload4;
            case 5 -> DpContent.dpReload5;
            case 6 -> DpContent.dpReload6;
            case 7 -> DpContent.dpReload7;
            default -> null;
        };

        if (effect != null) player.unit().apply(effect, 60f);
    }

    public void applySpeedEffect(Player player) {
        if (player == null || player.unit() == null) return;
        StatusEffect effect = switch (this.bonus.movementSpeed) {
            case 1 -> DpContent.dpSpeed1;
            case 2 -> DpContent.dpSpeed2;
            case 3 -> DpContent.dpSpeed3;
            case 4 -> DpContent.dpSpeed4;
            case 5 -> DpContent.dpSpeed5;
            case 6 -> DpContent.dpSpeed6;
            case 7 -> DpContent.dpSpeed7;
            default -> null;
        };

        if (effect != null) player.unit().apply(effect, 60f);
    }
}
