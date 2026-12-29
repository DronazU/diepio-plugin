package diepio;

import arc.util.io.ByteBufferOutput;
import arc.util.io.Writes;
import diepio.evolution.EvoLayout;
import diepio.evolution.EvoTree;
import diepio.evolution.EvoTree.Node;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.type.UnitType;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;

class PacketSizeTest {

    private static UnitType u(String name) {
        return new UnitType(name);
    }

    @Test
    void measureEvolutionMenuPayload() throws Exception {
        if (Vars.content == null) Vars.content = new ContentLoader();

        UnitType alpha = u("alpha");
        UnitType dagger = u("dagger"), nova = u("nova"), crawler = u("crawler"), flare = u("flare"),
                mono = u("mono"), risso = u("risso"), retusa = u("retusa");
        UnitType mace = u("mace"), horizon = u("horizon"), beta = u("beta"), pulsar = u("pulsar"),
                atra = u("atrax"), gamma = u("gamma"), poly = u("poly"), minke = u("minke"),
                elude = u("elude"), stell = u("stell"), oxynoe = u("oxynoe");
        UnitType fortress = u("fortress"), locus = u("locus"), zenith = u("zenith"), avert = u("avert"),
                anthicus = u("anthicus"), cleroi = u("cleroi"), quasar = u("quasar"), obviate = u("obviate"),
                spiroct = u("spiroct"), evoke = u("evoke"), mega = u("mega"), bryde = u("bryde"),
                cyerce = u("cyerce");

        EvoTree tree = EvoTree.evoTree;
        tree.clear();
        tree.put(alpha, dagger, nova, crawler, flare, mono, risso, retusa);
        tree.put(dagger, mace, horizon);
        tree.put(nova, beta, pulsar);
        tree.put(crawler, atra);
        tree.put(flare, gamma);
        tree.put(mono, poly);
        tree.put(risso, minke, elude, stell);
        tree.put(retusa, oxynoe);
        tree.put(mace, fortress, locus);
        tree.put(horizon, zenith, avert);
        tree.put(beta, anthicus, cleroi);
        tree.put(pulsar, quasar, obviate);
        tree.put(atra, spiroct);
        tree.put(gamma, evoke);
        tree.put(poly, mega);
        tree.put(minke, bryde);
        tree.put(oxynoe, cyerce);

        EvoLayout layout = tree.layout();
        Node current = layout.byUnit.get(alpha);

        Class<?> viewClass = Class.forName("diepio.ui.evolution.EvolutionMenuUI$View");
        var ctor = viewClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object view = ctor.newInstance();

        Field layoutField = viewClass.getDeclaredField("layout");
        layoutField.setAccessible(true);
        layoutField.set(view, layout);
        Field currentField = viewClass.getDeclaredField("currentNode");
        currentField.setAccessible(true);
        currentField.set(view, current);
        Field levelField = viewClass.getDeclaredField("level");
        levelField.setAccessible(true);
        levelField.set(view, 15);
        Class<?> menuClass = Class.forName("diepio.ui.evolution.EvolutionMenuUI");
        Method build = menuClass.getDeclaredMethod("build", viewClass);
        build.setAccessible(true);
        NodeBuilder<?> root = (NodeBuilder<?>) build.invoke(null, view);

        ByteBuffer buf = ByteBuffer.allocate(1 << 20);
        Writes out = new Writes(new ByteBufferOutput(buf));
        root.write(out);
        java.lang.System.out.println("TOTAL_NODES=" + layout.nodes.size() + " ROWS=" + layout.rows + " MAX_DEPTH=" + layout.maxDepth);
        java.lang.System.out.println("SERIALIZED_BYTES=" + buf.position());
        org.junit.jupiter.api.Assertions.assertTrue(buf.position() < 32768, "UI payload must fit the 32 KiB network packet buffer, was " + buf.position());
    }
}
