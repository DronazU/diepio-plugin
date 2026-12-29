package diepio;

import arc.util.io.Writes;
import diepio.evolution.EvoLayout;
import diepio.evolution.EvoTree;
import diepio.ui.evolution.EvolutionMenuUI;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.type.UnitType;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

class UiSizeTest {

    private static int n;
    static UnitType u(String name) { return new UnitType(name + "ui" + (n++)); }

    @Test
    void measure() throws Exception {
        if (Vars.content == null) Vars.content = new ContentLoader();
        EvoTree.evoTree.clear();
        UnitType alpha = u("alpha");
        UnitType[] t1 = {u("dagger"), u("nova"), u("crawler"), u("flare"), u("mono"), u("risso"), u("retusa")};
        UnitType[] t2 = {u("mace"), u("horizon"), u("beta"), u("pulsar"), u("atrax"), u("gamma"), u("poly"), u("minke"), u("elude"), u("stell"), u("oxynoe")};
        UnitType[] t3 = {u("fortress"), u("locus"), u("zenith"), u("avert"), u("anthicus"), u("cleroi"), u("quasar"), u("obviate"), u("spiroct"), u("evoke"), u("mega"), u("bryde"), u("cyerce")};
        for (UnitType x : t1) EvoTree.evoTree.put(alpha, x);
        EvoTree.evoTree.put(t1[0], t2[0], t2[1]);
        EvoTree.evoTree.put(t1[1], t2[2], t2[3]);
        EvoTree.evoTree.put(t1[2], t2[4]);
        EvoTree.evoTree.put(t1[3], t2[5]);
        EvoTree.evoTree.put(t1[4], t2[6]);
        EvoTree.evoTree.put(t1[5], t2[7], t2[8], t2[9]);
        EvoTree.evoTree.put(t1[6], t2[10]);
        EvoTree.evoTree.put(t2[0], t3[0], t3[1]);
        EvoTree.evoTree.put(t2[1], t3[2], t3[3]);
        EvoTree.evoTree.put(t2[2], t3[4], t3[5]);
        EvoTree.evoTree.put(t2[3], t3[6], t3[7]);
        EvoTree.evoTree.put(t2[4], t3[8]);
        EvoTree.evoTree.put(t2[5], t3[9]);
        EvoTree.evoTree.put(t2[6], t3[10]);
        EvoTree.evoTree.put(t2[7], t3[11]);
        EvoTree.evoTree.put(t2[10], t3[12]);

        EvoLayout layout = EvoTree.evoTree.layout();
        Class<?> viewClass = Class.forName("diepio.ui.evolution.EvolutionMenuUI$View");
        var vc = viewClass.getDeclaredConstructor();
        vc.setAccessible(true);
        Object v = vc.newInstance();
        set(v, "layout", layout);
        set(v, "currentNode", layout.byUnit.get(alpha));
        set(v, "level", 20);
        set(v, "pulse", false);

        Method build = EvolutionMenuUI.class.getDeclaredMethod("build", viewClass);
        build.setAccessible(true);
        NodeBuilder<?> node = (NodeBuilder<?>) build.invoke(null, v);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        node.write(new Writes(new DataOutputStream(bos)));
        java.lang.System.out.println("SIZE=" + bos.size());
        java.lang.System.out.println("DSL_LEN=" + node.toString().length());
        java.util.Map<String,Integer> counts = new java.util.TreeMap<>();
        java.util.Map<String,Integer> props = new java.util.TreeMap<>();
        count(node, counts, props);
        java.lang.System.out.println("COUNTS=" + counts);
        java.lang.System.out.println("PROPS=" + props);
    }

    private static void count(NodeBuilder<?> node, java.util.Map<String,Integer> counts, java.util.Map<String,Integer> props) throws Exception {
        counts.merge(node.getClass().getSimpleName(), 1, Integer::sum);
        Field ef = NodeBuilder.class.getDeclaredField("entries");
        ef.setAccessible(true);
        arc.struct.Seq<?> entries = (arc.struct.Seq<?>) ef.get(node);
        for (Object e : entries) {
            Field kf = e.getClass().getDeclaredField("key");
            kf.setAccessible(true);
            props.merge(String.valueOf(kf.get(e)), 1, Integer::sum);
            Field vf = e.getClass().getDeclaredField("value");
            vf.setAccessible(true);
            Object val = vf.get(e);
            if (val instanceof NodeBuilder<?> nb) count(nb, counts, props);
        }
    }

    private static void set(Object o, String name, Object val) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, val);
    }

}

