package diepio.ui;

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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvolutionMenuUIPulseTest {

    @Test
    void pulseTargetsAndFrames() throws Exception {
        if (Vars.content == null) Vars.content = new ContentLoader();

        EvoTree tree = EvoTree.evoTree;
        tree.clear();
        UnitType alpha = new UnitType("alphaPulse");
        UnitType dagger = new UnitType("daggerPulse");
        UnitType nova = new UnitType("novaPulse");
        UnitType mace = new UnitType("macePulse");
        tree.put(alpha, dagger, nova);
        tree.put(dagger, mace);

        EvoLayout layout = tree.layout();
        Class<?> viewClass = Class.forName("diepio.ui.evolution.EvolutionMenuUI$View");
        var ctor = viewClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object view = ctor.newInstance();
        set(view, "layout", layout);
        set(view, "currentNode", layout.byUnit.get(alpha));
        set(view, "level", 20);
        set(view, "pulse", true);

        Method build = EvolutionMenuUI.class.getDeclaredMethod("build", viewClass);
        build.setAccessible(true);
        build.invoke(null, view);

        Field fxField = viewClass.getDeclaredField("fx");
        fxField.setAccessible(true);
        List<?> fx = (List<?>) fxField.get(view);
        assertFalse(fx.isEmpty(), "expected animated card frames and connectors");

        Set<String> ids = new HashSet<>();
        for (Object target : fx) {
            Class<?> targetClass = target.getClass();
            Field idField = targetClass.getDeclaredField("id");
            idField.setAccessible(true);
            String id = (String) idField.get(target);
            assertTrue(ids.add(id), "duplicate animation target id " + id);
            assertTrue(id.startsWith("fx-n:") || id.startsWith("fx-l:"), "unexpected id " + id);

            Method content = EvolutionMenuUI.class.getDeclaredMethod("fxContent", targetClass, boolean.class);
            content.setAccessible(true);
            byte[] bright = serialize((NodeBuilder<?>) content.invoke(null, target, true));
            byte[] dim = serialize((NodeBuilder<?>) content.invoke(null, target, false));
            assertTrue(bright.length > 0 && bright.length < 512, "frame too large: " + bright.length);
            assertFalse(java.util.Arrays.equals(bright, dim), "bright and dim frames should differ for " + id);
        }

        String[] names = ids.toArray(new String[0]);
        for (String name : names) {
            if (name.startsWith("fx-n:")) {
                assertTrue(ids.contains("fx-n:" + alpha.name) || ids.contains("fx-n:" + dagger.name)
                        || ids.contains("fx-n:" + nova.name), "unexpected node target " + name);
            }
        }
        assertTrue(ids.contains("fx-n:" + alpha.name), "current card must pulse");
        assertTrue(ids.contains("fx-n:" + dagger.name), "available child card must pulse");
        assertTrue(ids.contains("fx-n:" + nova.name), "available child card must pulse");
        assertTrue(ids.stream().anyMatch(id -> id.startsWith("fx-l:")), "available connectors must pulse");
        assertFalse(ids.contains("fx-n:" + mace.name), "locked descendant should stay static");
        assertEquals(ids.size(), fx.size());
    }

    private static byte[] serialize(NodeBuilder<?> node) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        node.write(new Writes(new DataOutputStream(bos)));
        return bos.toByteArray();
    }

    private static void set(Object o, String name, Object val) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, val);
    }
}
