package diepio;

import arc.Events;
import arc.util.CommandHandler;
import arc.util.Log;
import diepio.ability.AbilityManager;
import diepio.ui.UI;
import diepio.ui.ability.AbilityMenuUI;
import diepio.ui.evolution.EvolutionMenuUI;
import diepio.ui.profile.ProfileMenuUI;
import diepio.ui.research.ResearchMenuUI;
import diepio.ui.upgrade.UpgradeMenuUI;
import mindustry.game.EventType;
import mindustry.mod.Plugin;

public class Main extends Plugin {

    @Override
    public void init() {
        Log.info("diepio plugin loaded.");
        AbilityManager.init();
        AbilityMenuUI.init();
        UpgradeMenuUI.init();
        EvolutionMenuUI.init();
        ResearchMenuUI.init();
        ProfileMenuUI.init();
        System.init();

        Events.run(EventType.Trigger.update, () -> {
            UI.update();
            System.update();
        });
        Events.on(EventType.PlayerJoin.class, System::onPlayerJoin);
        Events.on(EventType.PlayerLeave.class, System::onPlayerLeave);
        Events.on(EventType.WorldLoadEvent.class, event -> System.onWorldLoad());
        Events.on(EventType.GameOverEvent.class, event -> System.onGameOver());
        Events.on(EventType.BuildDamageEvent.class, System::onBuildDamage);
        Events.on(EventType.UnitBulletDestroyEvent.class, System::onUnitBulletDestroy);
        Events.on(EventType.UnitDamageEvent.class, System::onUnitDamage);
        Events.on(EventType.UnitDestroyEvent.class, event -> System.onUnitDestroyed(event.unit));
    }

    @Override
    public void registerClientCommands(CommandHandler handler) {
        Commands.register(handler);
    }
}
