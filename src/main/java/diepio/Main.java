package diepio;

import arc.Events;
import arc.math.Mathf;
import arc.util.CommandHandler;
import arc.util.Log;
import arc.util.Timer;
import diepio.ui.EvolutionMenuUI;
import diepio.ui.UI;
import diepio.ui.UpgradeMenuUI;
import mindustry.Vars;
import mindustry.content.UnitTypes;
import mindustry.gen.Player;
import mindustry.mod.Plugin;
import mindustry.game.EventType;

public class Main extends Plugin {

    /** Global evolution tree. Add entries with {@code evoTree.put(parent, child)}. */
    public static final EvoTree evoTree = EvoTree.evoTree;

    private boolean evolutionsDefined = false;

    @Override
    public void init() {
        Log.info("diepio plugin loaded.");
        UpgradeMenuUI.init();
        EvolutionMenuUI.init();

        Timer.schedule(() -> { Shape.spawnShape(Mathf.random(Vars.world.width() - 10), Mathf.random(Vars.world.height() - 10), false); }, 0f, 0.5f);
        Timer.schedule(() -> { Shape.spawnShape(Mathf.random(Vars.world.width() - 10), Mathf.random(Vars.world.height() - 10), true); }, 0f, Mathf.random(60, 300));

        Events.run(EventType.Trigger.update, () -> {
            UI.update();
            System.tanks.each((uuid, tank) -> { tank.update(); });
        });

        Events.on(EventType.PlayerJoin.class, event -> {
            System.spawnPlayer(event);
        });

        Events.on(EventType.WorldLoadEvent.class, event -> {
            DpContent.init();
            if (!evolutionsDefined) {
                defineEvolutions();
                evolutionsDefined = true;
            }
        });

        Events.on(EventType.BuildDamageEvent.class, event -> {
            System.restoreBuildHealth(event);
            UI.showShapesHud(event);
            Shape.onShapeDamage(event);
        });
    }

    /**
     * Base evolution tree. Add more evolutions here using
     * {@code evoTree.put(parent, child)}, for example:
     * {@code evoTree.put(UnitTypes.dagger, UnitTypes.mega);}
     */
    private void defineEvolutions() {
        // tier 1 (level 15)
        evoTree.put(UnitTypes.alpha, UnitTypes.dagger);
        evoTree.put(UnitTypes.alpha, UnitTypes.nova);
        evoTree.put(UnitTypes.alpha, UnitTypes.crawler);
        evoTree.put(UnitTypes.alpha, UnitTypes.flare);
        evoTree.put(UnitTypes.alpha, UnitTypes.mono);
        evoTree.put(UnitTypes.alpha, UnitTypes.risso);
        evoTree.put(UnitTypes.alpha, UnitTypes.retusa);

        // tier 2 (level 30)
        evoTree.put(UnitTypes.dagger, UnitTypes.mace);
        evoTree.put(UnitTypes.dagger, UnitTypes.horizon);
        evoTree.put(UnitTypes.nova, UnitTypes.beta);
        evoTree.put(UnitTypes.nova, UnitTypes.pulsar);
        evoTree.put(UnitTypes.crawler, UnitTypes.atrax);
        evoTree.put(UnitTypes.flare, UnitTypes.gamma);
        evoTree.put(UnitTypes.mono, UnitTypes.poly);
        evoTree.put(UnitTypes.risso, UnitTypes.minke);
        evoTree.put(UnitTypes.risso, UnitTypes.elude);
        evoTree.put(UnitTypes.risso, UnitTypes.stell);
        evoTree.put(UnitTypes.retusa, UnitTypes.oxynoe);

        // tier 3 (level 45)
        evoTree.put(UnitTypes.mace, UnitTypes.fortress);
        evoTree.put(UnitTypes.mace, UnitTypes.locus);
        evoTree.put(UnitTypes.horizon, UnitTypes.zenith);
        evoTree.put(UnitTypes.horizon, UnitTypes.avert);
        evoTree.put(UnitTypes.beta, UnitTypes.anthicus);
        evoTree.put(UnitTypes.beta, UnitTypes.cleroi);
        evoTree.put(UnitTypes.pulsar, UnitTypes.quasar);
        evoTree.put(UnitTypes.pulsar, UnitTypes.obviate);
        evoTree.put(UnitTypes.atrax, UnitTypes.spiroct);
        evoTree.put(UnitTypes.gamma, UnitTypes.evoke);
        evoTree.put(UnitTypes.poly, UnitTypes.mega);
        evoTree.put(UnitTypes.minke, UnitTypes.bryde);
        evoTree.put(UnitTypes.oxynoe, UnitTypes.cyerce);
    }

    @Override
    public void registerClientCommands(CommandHandler handler) {
        handler.<Player>register("u", "", "Open upgrades menu.", (args, player) -> {
            UpgradeMenuUI.open(player);
        });
        handler.<Player>register("e", "", "Open evolution tree.", (args, player) -> {
            EvolutionMenuUI.open(player);
        });
    }
}
