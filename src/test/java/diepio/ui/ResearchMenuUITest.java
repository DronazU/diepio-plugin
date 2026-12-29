package diepio.ui;

import arc.struct.Seq;
import arc.util.io.Writes;
import diepio.content.Researches;
import diepio.entity.Tank;
import diepio.research.ResearchLayout;
import diepio.research.ResearchNode;
import diepio.research.ResearchTree;
import diepio.ui.research.ResearchMenuUI;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.type.Item;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResearchMenuUITest {

    @AfterEach
    void clearTree() {
        ResearchTree.tree.clear();
    }

    @Test
    void emptyTreeShowsPlaceholderWithoutDetails() throws Exception {
        Researches.init();
        ResearchTree.tree.clear();
        Tank tank = new Tank();

        NodeBuilder<?> root = buildView(tank, null);
        List<String> values = new ArrayList<>();
        collectStrings(root, values);

        assertTrue(contains(values, "Research tree is empty."));
        assertTrue(values.contains("research:nav:profile"));
        assertTrue(values.contains("research:close"));
        assertFalse(contains(values, "Requirements"));

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        root.write(new Writes(new DataOutputStream(bos)));
        assertTrue(bos.size() < 32768, "research menu payload must fit a network packet, was " + bos.size());
    }

    @Test
    void selectedResearchShowsDetailsAndRequirements() throws Exception {
        Researches.init();
        ResearchTree.tree.clear();
        ResearchNode energy = ResearchTree.tree.root("energy", "Energy", "Base research branch");
        ResearchTree.tree.add(energy, "lightning", "Lightning",
                "Unlocks the Lightning ability.", null);

        Tank tank = new Tank();
        tank.researches.add("energy");

        NodeBuilder<?> root = buildView(tank, "lightning");
        List<String> values = new ArrayList<>();
        collectStrings(root, values);

        assertTrue(contains(values, "Unlocks the Lightning ability."));
        assertTrue(contains(values, "Research: Energy"));
        assertFalse(contains(values, "Tier "));
        assertFalse(contains(values, "Base"));
        assertFalse(contains(values, "Plastany"));
        assertFalse(contains(values, "PLASTANY"));
        assertTrue(values.contains("research:select:lightning"));
        assertTrue(values.contains("research:unlock:lightning"));

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        root.write(new Writes(new DataOutputStream(bos)));
        assertTrue(bos.size() < 32768, "research menu payload must fit a network packet, was " + bos.size());
    }

    @Test
    void itemCostsShowIconsInsteadOfNames() throws Exception {
        Researches.init();
        ResearchTree.tree.clear();
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            Item beryl = new Item("dp-beryl");
            new Item("dp-agate");

            ResearchNode energy = ResearchTree.tree.root("energy", "Energy", "Base research branch");
            ResearchNode node = ResearchTree.tree.add(energy, "test_item_icons", "Item Test",
                    "Item cost test.", null);
            node.costItem(beryl, 5);
            node.costItem("agate", 2);

            Tank tank = new Tank();
            tank.researches.add("energy");
            tank.addItem("dp-beryl", 1);
            tank.addItem("dp-agate", 2);

            NodeBuilder<?> root = buildView(tank, node.id);
            List<String> values = new ArrayList<>();
            collectStrings(root, values);

            assertTrue(values.contains("dp-beryl"));
            assertTrue(values.contains("dp-agate"));
            assertTrue(contains(values, "1 / 5"));
            assertTrue(contains(values, "2 / 2"));
            assertFalse(contains(values, "Beryl:"));
            assertFalse(contains(values, "Agate:"));

            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            root.write(new Writes(new DataOutputStream(bos)));
            assertTrue(bos.size() < 32768, "research menu payload must fit a network packet, was " + bos.size());
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void builtInRootShowsDescriptionAndTreeIcon() throws Exception {
        ResearchTree.tree.clear();
        Researches.init();

        NodeBuilder<?> rootView = buildView(new Tank(), "main-root");
        List<String> rootValues = new ArrayList<>();
        collectStrings(rootView, rootValues);

        assertTrue(contains(rootValues, "Diep.IO Root"));
        assertTrue(contains(rootValues, "Main root of gamemode"));
        assertTrue(contains(rootValues, "Requirements"));
        assertTrue(contains(rootValues, String.valueOf(mindustry.gen.Iconc.tree)));
        assertTrue(rootValues.contains("research:unlock:main-root"));
        assertTrue(rootValues.contains("research:select:main-root"));
        assertFalse(contains(rootValues, "Plastany"));

        ByteArrayOutputStream rootOut = new ByteArrayOutputStream();
        rootView.write(new Writes(new DataOutputStream(rootOut)));
        assertTrue(rootOut.size() < 32768, "research menu payload must fit a network packet, was " + rootOut.size());
    }

    private static NodeBuilder<?> buildView(Tank tank, String selectedId) throws Exception {
        ResearchLayout layout = ResearchTree.tree.layout();
        Class<?> viewClass = Class.forName("diepio.ui.research.ResearchMenuUI$View");
        var ctor = viewClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object view = ctor.newInstance();
        set(view, "layout", layout);
        set(view, "tank", tank);
        set(view, "selectedId", selectedId);
        set(view, "pulse", true);

        Method build = ResearchMenuUI.class.getDeclaredMethod("build", viewClass);
        build.setAccessible(true);
        return (NodeBuilder<?>) build.invoke(null, view);
    }

    private static boolean contains(List<String> values, String text) {
        return values.stream().anyMatch(value -> value.contains(text));
    }

    private static void collectStrings(NodeBuilder<?> node, List<String> out) throws Exception {
        Field entriesField = NodeBuilder.class.getDeclaredField("entries");
        entriesField.setAccessible(true);
        Seq<?> entries = (Seq<?>) entriesField.get(node);
        for (Object entry : entries) {
            Field valueField = entry.getClass().getDeclaredField("value");
            valueField.setAccessible(true);
            Object value = valueField.get(entry);
            if (value instanceof String text) {
                out.add(text);
            } else if (value instanceof NodeBuilder<?> child) {
                collectStrings(child, out);
            }
        }
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
