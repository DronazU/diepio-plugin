package diepio;

import arc.graphics.Color;
import arc.math.Mathf;
import arc.util.Time;
import mindustry.content.Fx;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.type.StatusEffect;

public class Tank {
    public float health = System.BASE_TANK_HEALTH;
    public int level = 0;
    public int score = 0;
    public int statPoints = 15;

    public Bonus bonus = new Bonus();

    public static class Bonus {
        public int healthRegeneration = 0;
        public int maxHealth = 0;
        public int bodyDamage = 0;
        public int bulletDamage = 0;
        public int reload = 0;
        public int movementSpeed = 0;
        public int shield = 0; // later
        public int ability = 0; // later
    }

    public int maxStatLevel = 7;

    public String uuid = "";
    public int tier = 0;

    public void update() {
        Player player = Groups.player.find(p -> p.uuid().equals(this.uuid));
        if (player == null) return;

        this.regenHealth();
        this.applySpeedEffect(player);
        this.applyReloadEffect(player);
    }
    public int damage() {
        return System.BASE_TANK_DAMAGE * (1 + this.bonus.bulletDamage);
    }

    public float maxHealth() {
        return System.BASE_TANK_HEALTH * (1 + bonus.maxHealth);
    }

    public void regenHealth() {
        this.health = Math.min(maxHealth(), this.health + System.BASE_TANK_HEALTH_REGEN * Time.delta * (1 + bonus.healthRegeneration));
    }

    public void applyReloadEffect(Player player) {
        if (player.unit() == null) return;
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

        player.unit().apply(effect, 60f);
    }

    public void applySpeedEffect(Player player) {
        if (player.unit() == null) return;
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

        player.unit().apply(effect, 60f);
    }

    public void updateLevel(Player player) {
        int newLevel = Math.min(45, 1 + (int)Mathf.sqrt(score / 11.75f));

        if (newLevel > level) {
            for (int i = level + 1; i <= newLevel; i++) {
                if (i <= 15) statPoints++;
                else if (i <= 30 && i % 2 == 0) statPoints++;
                else if (i > 30 && i % 3 == 0) statPoints++;
            }

            level = newLevel;
            Call.effect(player.con(), Fx.explosion, player.x, player.y, 0f, Color.white);
        }
    }
}