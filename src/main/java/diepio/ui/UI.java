package diepio.ui;

import arc.util.Align;
import diepio.Shape;
import diepio.System;
import diepio.Tank;
import mindustry.game.EventType;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.gen.Unit;

import static diepio.System.tanks;

public class UI {

    public static void update() {
        for (Player player : Groups.player) {
            if (player == null || !player.isAdded()) continue;
            showHud();
        }
    }

    public static void showHud() {
        for (Player player : Groups.player) {
            if (player == null || !player.isAdded()) continue;

            Tank tank = tanks.get(player.uuid());
            if (tank == null) continue;

            StringBuilder hud = new StringBuilder();

            hud.append("[grey]\uE80E[goldenrod]X[gold]Core [][]>[] [cyan]Diep.IO")
                    .append("\n").append(player.coloredName())
                    .append("\n")
                    .append("\n").append("[lightgray]====================")
                    .append("\n").append("[white]Health: [white]").append((int)tank.health).append("/").append((int)tank.maxHealth())
                    .append("\n").append("[white]Level: [white]").append(tank.level)
                    .append("\n").append("[white]Score: [white]").append(tank.score)
                    .append("\n").append("[white]Stat Points: ").append(tank.statPoints == 0 ? "[scarlet]" : "[white]").append(tank.statPoints)
                    .append("\n")
                    .append("\n").append("[#ecb68f]Health Regen: [white]").append(tank.bonus.healthRegeneration)
                    .append("\n").append("[#eb6cef]Max Health: [white]").append(tank.bonus.maxHealth)
                    .append("\n").append("[#996cec]Body Damage: [white]").append(tank.bonus.bodyDamage)
                    .append("\n").append("[#f06b6c]Bullet Damage: [white]").append(tank.bonus.bulletDamage)
                    .append("\n").append("[#99f069]Reload: [white]").append(tank.bonus.reload)
                    .append("\n").append("[#6bf0eb]Movement Speed: [white]").append(tank.bonus.movementSpeed);
            Call.infoPopup(player.con(), hud.toString(), "diepio-hud", 1f, Align.topLeft, 250, 0, 0, 0);
        }
    }

    public static void showShapesHud(EventType.BuildDamageEvent event) {
        if (event.source == null || !(event.source.owner instanceof Unit unit)) return;

        Player player = unit.getPlayer();
        if (player == null) return;

        Shape shape = System.activeShapes.find(s -> s.tile == event.build.tile);
        if (shape == null) return;

        Call.label(player.con(), "hp: " + shape.health, 0.5f, shape.tile.worldx(), shape.tile.worldy() - 20f);
    }
}
