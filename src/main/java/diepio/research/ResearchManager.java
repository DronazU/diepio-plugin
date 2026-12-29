package diepio.research;

import diepio.System;
import diepio.entity.Tank;
import diepio.storage.PlayerStorage;
import mindustry.gen.Groups;
import mindustry.gen.Player;

public final class ResearchManager {
    private ResearchManager() {}

    public static boolean has(Tank tank, String id) {
        return tank != null && tank.hasResearch(id);
    }

    public static boolean canUnlock(Tank tank, ResearchNode node) {
        if (tank == null || node == null) return false;
        if (tank.hasResearch(node.id)) return false;
        for (ResearchNode parent : node.parents) {
            if (!tank.hasResearch(parent.id)) return false;
        }
        for (ResearchRequirement cost : node.costs) {
            if (cost != null && !cost.isMet(tank)) return false;
        }
        for (ResearchRequirement requirement : node.requirements) {
            if (requirement != null && !requirement.isMet(tank)) return false;
        }
        return true;
    }

    public static boolean unlock(Player player, Tank tank, ResearchNode node) {
        if (player == null || tank == null || node == null) return false;
        if (!canUnlock(tank, node)) return false;

        for (ResearchRequirement cost : node.costs) {
            if (cost != null) cost.consume(tank);
        }
        for (ResearchRequirement requirement : node.requirements) {
            if (requirement != null) requirement.consume(tank);
        }
        tank.researches.add(node.id);
        apply(player, tank, node);
        PlayerStorage.save(tank);
        return true;
    }

    public static boolean unlock(Player player, String id) {
        if (player == null || id == null) return false;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return false;
        return unlock(player, tank, ResearchTree.tree.get(id));
    }

    public static boolean useAbility(Player player, String id) {
        if (player == null || id == null) return false;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null || !tank.hasAbility(id)) return false;
        Ability ability = ResearchTree.tree.ability(id);
        if (ability == null) return false;
        ability.use(player, tank);
        return true;
    }

    public static void applyAll(Player player, Tank tank) {
        if (tank == null) return;
        tank.resetResearchStats();
        for (int i = 0; i < tank.researches.size; i++) {
            ResearchNode node = ResearchTree.tree.get(tank.researches.get(i));
            if (node != null) apply(player, tank, node);
        }
    }

    private static void apply(Player player, Tank tank, ResearchNode node) {
        if (node.effect != null) node.effect.apply(player, tank);
    }

    public static void update() {
        for (Player player : Groups.player) {
            if (player == null || !player.isAdded()) continue;
            Tank tank = System.tanks.get(player.uuid());
            if (tank == null) continue;
            for (int i = 0; i < tank.researches.size; i++) {
                ResearchNode node = ResearchTree.tree.get(tank.researches.get(i));
                if (node != null && node.effect != null) node.effect.update(player, tank);
            }
        }
    }
}
