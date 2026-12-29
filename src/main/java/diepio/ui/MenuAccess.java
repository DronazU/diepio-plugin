package diepio.ui;

import mindustry.gen.Player;
import mindustry.gen.Unit;

public final class MenuAccess {
    private MenuAccess() {}

    public static boolean canUse(Player player) {
        if (player == null || player.con == null || !player.con.isConnected()) return false;
        Unit unit = player.unit();
        return unit != null && !unit.dead();
    }
}
