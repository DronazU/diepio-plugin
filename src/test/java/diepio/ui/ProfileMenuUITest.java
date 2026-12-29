package diepio.ui;

import arc.graphics.Color;
import arc.struct.Seq;
import arc.util.io.Writes;
import diepio.entity.Tank;
import diepio.ui.profile.ProfileMenuView;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.gen.Player;
import mindustry.type.Item;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileMenuUITest {

    @Test
    void globalCardShowsItemInventoryWithIconsNamesAndCounts() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-beryl");
            new Item("dp-agate");

            Tank tank = new Tank();
            tank.addItem("dp-beryl", 3);
            tank.addItem("dp-agate", 1);
            tank.addItem("dp-beryl", 2);

            Player player = Player.create();
            player.name = "Tester";
            player.color = Color.white;

            NodeBuilder<?> root = ProfileMenuView.buildWindow(player, tank);
            List<String> values = new ArrayList<>();
            collectStrings(root, values);

            int heading = indexOf(values, "Предметы");
            int beryl = indexOf(values, "Beryl");
            int agate = indexOf(values, "Agate");
            assertTrue(heading >= 0, "missing items heading");
            assertTrue(beryl > heading, "Beryl row must be after heading");
            assertTrue(agate > heading, "Agate row must be after heading");
            assertTrue(values.contains("dp-beryl"));
            assertTrue(values.contains("dp-agate"));
            assertTrue(values.stream().anyMatch(v -> v.contains("x5")), "expected aggregated Beryl count x5");
            assertTrue(values.stream().anyMatch(v -> v.contains("x1")), "expected Agate count x1");
            assertFalse(values.stream().anyMatch(v -> v.contains("x3")), "duplicate item rows should be aggregated");

            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            root.write(new Writes(new DataOutputStream(bos)));
            assertTrue(bos.size() < 32768, "profile menu payload must fit a network packet, was " + bos.size());
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void globalCardShowsEmptyItemsPlaceholder() throws Exception {
        Tank tank = new Tank();
        Player player = Player.create();
        player.name = "Tester";
        player.color = Color.white;

        NodeBuilder<?> root = ProfileMenuView.buildWindow(player, tank);
        List<String> values = new ArrayList<>();
        collectStrings(root, values);

        assertTrue(indexOf(values, "Предметы") >= 0);
        assertTrue(indexOf(values, "No items") >= 0);
    }

    private static int indexOf(List<String> values, String needle) {
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i).contains(needle)) return i;
        }
        return -1;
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
}
