package diepio.ui;

import diepio.System;
import diepio.Tank;
import mindustry.gen.Call;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;
import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import static mindustry.ui.builder.UiBuilder.*;

public class UpgradeMenuUI {

    private static final String ROOT_ID = "upgrade-root";
    private static final String RESULT_PREFIX = "upgrade:";

    private static final String C_CARD_BG      = "0d0d0d";
    private static final String C_CARD_BORDER  = "5a5a5a";
    private static final String C_HEADER_BG    = "2d3a24";
    private static final String C_BTN_BG       = "1c1c1c";
    private static final String C_ACCENT       = "ffd37f";
    private static final String C_LOCKED       = "333333";

    private static int menuId = -1;

    public static void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(UpgradeMenuUI::handle);
    }

    public static void open(Player player) {
        if (player == null || player.con == null) return;
        init();

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        EvolutionMenuUI.close(player);

        MenuBuilder.of(table().add(pane().id(ROOT_ID).grow().add(build(tank))))
                .id(menuId)
                .title("Улучшения")
                .hideOnClick(false)
                .show(player);
    }

    /** Hides the upgrades menu for this player. */
    public static void close(Player player) {
        if (player == null) return;
        if (menuId != -1 && player.con != null && player.con.isConnected()) {
            Call.hideMenuBuilder(player.con, menuId);
        }
    }

    public static void refresh(Player player) {
        if (player == null || player.con == null || !player.con.isConnected()) return;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        MenuBuilder.of(table().add(pane().id(ROOT_ID).grow().add(build(tank))))
                .id(menuId)
                .update(player, ROOT_ID);
    }

    private static void handle(Player player, MenuResult result) {
        if (result.wasCancelled()) return;
        if (result.result == null || !result.result.startsWith(RESULT_PREFIX)) return;

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null || player.con == null || !player.con.isConnected()) return;

        String action = result.result.substring(RESULT_PREFIX.length());

        if (action.equals("nav:evo")) {
            EvolutionMenuUI.open(player);
            return;
        }

        int level = getLevel(tank, action);
        if (level == -1 || tank.statPoints <= 0 || level >= tank.maxStatLevel) {
            refresh(player);
            return;
        }

        switch (action) {
            case "healthRegeneration" -> tank.bonus.healthRegeneration++;
            case "maxHealth"          -> {
                tank.bonus.maxHealth++;
                tank.health = Math.min(tank.health, tank.maxHealth());
            }
            case "bodyDamage"         -> tank.bonus.bodyDamage++;
            case "bulletDamage"       -> tank.bonus.bulletDamage++;
            case "reload"             -> tank.bonus.reload++;
            case "movementSpeed"      -> tank.bonus.movementSpeed++;
            default -> { return; }
        }

        tank.statPoints--;
        refresh(player);
    }

    private static int getLevel(Tank tank, String stat) {
        return switch (stat) {
            case "healthRegeneration" -> tank.bonus.healthRegeneration;
            case "maxHealth"          -> tank.bonus.maxHealth;
            case "bodyDamage"         -> tank.bonus.bodyDamage;
            case "bulletDamage"       -> tank.bonus.bulletDamage;
            case "reload"             -> tank.bonus.reload;
            case "movementSpeed"      -> tank.bonus.movementSpeed;
            default -> -1;
        };
    }

    private static NodeBuilder<?> build(Tank tank) {
        TableBuilder content = table();

        content.add(card("Upgrades", C_HEADER_BG, buildBody(tank))
                .growX()).row();
        content.add(space().height(8f)).row();
        content.add(navButton("Древо эволюции", RESULT_PREFIX + "nav:evo")
                .width(200f).height(34f)).row();

        return content;
    }

    private static NodeBuilder<?> navButton(String text, String result) {
        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f)
                .add(label("[#ffd37f]" + text).labelAlign("center").growX().growY());
        btn.clicked(result);

        TableBuilder inner = table().background("whiteui").color(C_BTN_BG);
        inner.add(btn.growX().growY());

        TableBuilder outer = table().background("whiteui").color(C_ACCENT);
        outer.add(inner.padTop(3f).padBottom(3f).padLeft(3f).padRight(3f).growX().growY());
        return outer;
    }

    private static TableBuilder buildBody(Tank tank) {
        TableBuilder body = table();

        body.add(statRow(tank, "[#ecb68f]Health Regen",    "healthRegeneration", tank.bonus.healthRegeneration)
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#eb6cef]Max Health",      "maxHealth",          tank.bonus.maxHealth)
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#996cec]Body Damage",     "bodyDamage",         tank.bonus.bodyDamage)
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#f06b6c]Bullet Damage",   "bulletDamage",       tank.bonus.bulletDamage)
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#99f069]Reload",          "reload",             tank.bonus.reload)
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#6bf0eb]Movement Speed",  "movementSpeed",      tank.bonus.movementSpeed)
                .growX()).row();

        return body;
    }

    private static TableBuilder card(String title, String headerBg, TableBuilder body) {
        TableBuilder inner = table().background("whiteui").color(C_CARD_BG);

        TableBuilder head = table()
                .background("whiteui")
                .color(headerBg)
                .padTop(14f).padBottom(14f).padLeft(20f).padRight(20f);
        head.add(label("[#ffd37f]" + title).labelAlign("center").growX());

        TableBuilder bodyWrap = table()
                .background("whiteui")
                .color(C_CARD_BG)
                .padTop(12f).padBottom(12f).padLeft(14f).padRight(14f);
        bodyWrap.add(body.growX());

        inner.add(head.growX()).row();
        inner.add(bodyWrap.growX());

        TableBuilder outer = table().background("whiteui").color(C_CARD_BORDER);
        outer.add(inner.padTop(3f).padBottom(3f).padLeft(3f).padRight(3f));
        return outer;
    }

    private static TableBuilder statRow(Tank tank, String title, String stat, int level) {
        TableBuilder row = table();

        boolean maxed = level >= tank.maxStatLevel;
        boolean canUpgrade = tank.statPoints > 0 && !maxed;

        String text = title + ": [white]" + level + "[gray] / " + tank.maxStatLevel;
        row.add(label(text).labelAlign("left").growX().padRight(10f));

        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f).add(label(maxed ? "[gray]MAX" : "[#ffd37f]+").labelAlign("center").growX().growY());

        if (canUpgrade) {
            btn.clicked(RESULT_PREFIX + stat);
        } else {
            btn.disabled(true);
        }

        TableBuilder btnInner = table()
                .background("whiteui")
                .color(C_BTN_BG);
        btnInner.add(btn.growX().growY());

        TableBuilder btnOuter = table()
                .background("whiteui")
                .color(canUpgrade ? "ffd37f" : C_LOCKED);
        btnOuter.add(btnInner.padTop(3f).padBottom(3f).padLeft(3f).padRight(3f).growX().growY());

        row.add(btnOuter.width(56f).height(32f));
        return row;
    }
}