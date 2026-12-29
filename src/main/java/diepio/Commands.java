package diepio;

import arc.util.CommandHandler;
import diepio.content.Abilities;
import diepio.ui.ability.AbilityMenuUI;
import diepio.ui.evolution.EvolutionMenuUI;
import diepio.ui.profile.ProfileMenuUI;
import diepio.ui.research.ResearchMenuUI;
import diepio.ui.upgrade.UpgradeMenuUI;
import mindustry.gen.Player;

public final class Commands {
    private Commands() {}

    public static void register(CommandHandler handler) {
        handler.<Player>register("u", "", "Open upgrades menu.", (args, player) -> UpgradeMenuUI.open(player));
        handler.<Player>register("e", "", "Open evolution tree.", (args, player) -> EvolutionMenuUI.open(player));
        handler.<Player>register("r", "", "Open research tree.", (args, player) -> ResearchMenuUI.open(player));
        handler.<Player>register("me", "", "Open player profile.", (args, player) -> ProfileMenuUI.open(player));
        handler.<Player>register("a", "", "Open abilities menu.", (args, player) -> AbilityMenuUI.open(player));
        handler.<Player>register("s", "", "Respawn player.", (args, player) -> System.respawnPlayer(player));
        handler.<Player>register("ddd", "", "Respawn player.", (args, player) -> System.giveItem(System.tanks.get(player.uuid()), false, 10, 20));

        registerTestAbility(handler, "testability1", 3);
        registerTestAbility(handler, "testability4", 4);
        registerTestAbility(handler, "testability7", 7);
        registerTestAbility(handler, "testability12", 12);
    }

    private static void registerTestAbility(CommandHandler handler, String name, int abilityStat) {
        handler.<Player>register(name, "", "Test ability tier " + abilityStat + ".",
                (args, player) -> Abilities.FireballAbility.configureForTests(player, abilityStat));
    }
}
