package diepio.ui.ability;

import diepio.System;
import diepio.ability.AbilityManager;
import diepio.entity.Tank;
import diepio.ui.MenuAccess;
import diepio.ui.evolution.EvolutionMenuUI;
import diepio.ui.profile.ProfileMenuUI;
import diepio.ui.research.ResearchMenuUI;
import diepio.ui.upgrade.UpgradeMenuUI;
import mindustry.gen.Call;
import mindustry.gen.Player;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;

import static mindustry.ui.builder.UiBuilder.*;

public class AbilityMenuUI {

    public static final String ROOT_ID = "ability-root";
    public static final String RESULT_PREFIX = "ability:";
    public static final String CLOSE = "close";
    public static final String NAV_PROFILE = "nav:profile";
    public static final String SELECT_PREFIX = "select:";

    private static int menuId = -1;

    private AbilityMenuUI() {}

    public static void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(AbilityMenuUI::handle);
    }

    public static void open(Player player) {
        if (!MenuAccess.canUse(player)) return;
        init();

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        ProfileMenuUI.close(player);
        UpgradeMenuUI.close(player);
        EvolutionMenuUI.close(player);
        ResearchMenuUI.close(player);

        MenuBuilder.of(table().add(pane().id(ROOT_ID).grow().add(AbilityMenuView.build(tank))))
                .id(menuId)
                .title("Abilities")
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

        MenuBuilder.of(table().add(AbilityMenuView.build(tank)))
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

        if (NAV_PROFILE.equals(action)) {
            if (!MenuAccess.canUse(player)) return;
            ProfileMenuUI.open(player);
            return;
        }

        if (action.startsWith(SELECT_PREFIX)) {
            if (!MenuAccess.canUse(player)) return;
            String id = action.substring(SELECT_PREFIX.length());
            AbilityManager.selectAbility(player, id);
            refresh(player);
        }
    }
}
