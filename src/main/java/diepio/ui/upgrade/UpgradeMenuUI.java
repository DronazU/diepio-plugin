package diepio.ui.upgrade;

import diepio.System;
import diepio.entity.Tank;
import diepio.ui.MenuAccess;
import diepio.ui.evolution.EvolutionMenuUI;
import diepio.ui.research.ResearchMenuUI;
import mindustry.gen.Call;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;

import static mindustry.ui.builder.UiBuilder.*;

public class UpgradeMenuUI {

    public static final String ROOT_ID = "upgrade-root";
    public static final String RESULT_PREFIX = "upgrade:";
    public static final String NAV_EVO = "nav:evo";
    public static final String CLOSE = "close";

    private static int menuId = -1;

    public static void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(UpgradeMenuUI::handle);
    }

    public static void open(Player player) {
        if (!MenuAccess.canUse(player)) return;
        init();

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        EvolutionMenuUI.close(player);
        ResearchMenuUI.close(player);

        MenuBuilder.of(table().add(pane().id(ROOT_ID).grow().add(UpgradeMenuView.build(tank))))
                .id(menuId)
                .title("Upgrades")
                .hideOnClick(false)
                .show(player);
    }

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

        MenuBuilder.of(table().add(UpgradeMenuView.build(tank)))
                .id(menuId)
                .update(player, ROOT_ID);
    }

    private static void handle(Player player, MenuResult result) {
        if (player == null) return;
        if (result.wasCancelled()) return;
        if (result.result == null || !result.result.startsWith(RESULT_PREFIX)) return;

        String action = result.result.substring(RESULT_PREFIX.length());

        if (CLOSE.equals(action)) {
            close(player);
            return;
        }

        if (NAV_EVO.equals(action)) {
            EvolutionMenuUI.open(player);
            return;
        }

        if (!MenuAccess.canUse(player)) return;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        if (!tank.upgrade(action)) {
            refresh(player);
            return;
        }

        refresh(player);
    }
}
