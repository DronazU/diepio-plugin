package diepio.ui.profile;

import diepio.System;
import diepio.entity.Tank;
import diepio.ui.MenuAccess;
import diepio.ui.ability.AbilityMenuUI;
import diepio.ui.evolution.EvolutionMenuUI;
import diepio.ui.research.ResearchMenuUI;
import diepio.ui.upgrade.UpgradeMenuUI;
import mindustry.gen.Call;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;

import static mindustry.ui.builder.UiBuilder.*;

public class ProfileMenuUI {

    public static final String RESULT_PREFIX = "profile:";
    public static final String CLOSE = "close";
    public static final String NAV_RESEARCH = "nav:research";
    public static final String NAV_EVOLUTION = "nav:evolution";
    public static final String NAV_UPGRADES = "nav:upgrades";
    public static final String NAV_ABILITY = "nav:ability";

    private static int menuId = -1;

    public static void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(ProfileMenuUI::handle);
    }

    public static void open(Player player) {
        if (player == null || player.con == null) return;
        init();

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        UpgradeMenuUI.close(player);
        EvolutionMenuUI.close(player);
        ResearchMenuUI.close(player);
        AbilityMenuUI.close(player);

        MenuBuilder.of(table().add(ProfileMenuView.buildWindow(player, tank)))
                .id(menuId)
                .title("Player Profile")
                .hideOnClick(false)
                .show(player);
    }

    public static void close(Player player) {
        if (player == null) return;
        if (menuId != -1 && player.con != null && player.con.isConnected()) {
            Call.hideMenuBuilder(player.con, menuId);
        }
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

        if (NAV_RESEARCH.equals(action)) {
            if (!MenuAccess.canUse(player)) return;
            ResearchMenuUI.open(player);
            return;
        }

        if (NAV_EVOLUTION.equals(action)) {
            if (!MenuAccess.canUse(player)) return;
            EvolutionMenuUI.open(player);
            return;
        }

        if (NAV_UPGRADES.equals(action)) {
            if (!MenuAccess.canUse(player)) return;
            UpgradeMenuUI.open(player);
            return;
        }

        if (NAV_ABILITY.equals(action)) {
            if (!MenuAccess.canUse(player)) return;
            AbilityMenuUI.open(player);
        }
    }
}
