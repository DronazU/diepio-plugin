package diepio.content;

import diepio.evolution.EvoTree;
import mindustry.content.UnitTypes;

public final class Evolutions {
    private static boolean initialized;

    private Evolutions() {}

    public static void init() {
        if (initialized) return;
        initialized = true;

        EvoTree evoTree = EvoTree.evoTree;

        evoTree.put(UnitTypes.alpha, UnitTypes.dagger);
        evoTree.put(UnitTypes.alpha, UnitTypes.nova);
        evoTree.put(UnitTypes.alpha, UnitTypes.crawler);
        evoTree.put(UnitTypes.alpha, UnitTypes.flare);
        evoTree.put(UnitTypes.alpha, UnitTypes.mono);
        evoTree.put(UnitTypes.alpha, UnitTypes.risso);
        evoTree.put(UnitTypes.alpha, UnitTypes.retusa);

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
}
