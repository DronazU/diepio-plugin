package diepio;

import diepio.EvoTree.Layout;
import diepio.EvoTree.LinkCell;
import diepio.EvoTree.Node;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.type.UnitType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EvoTreeTest {

    private static int nextId;

    private static UnitType unit(String name) {
        return new UnitType(name + (nextId++));
    }

    @BeforeAll
    static void initContent() {
        if (Vars.content == null) Vars.content = new ContentLoader();
    }

    @BeforeEach
    void reset() {
        EvoTree.evoTree.clear();
    }

    @Test
    void levelsAreTieredBy15() {
        assertEquals(0, EvoTree.requiredLevel(0));
        assertEquals(15, EvoTree.requiredLevel(1));
        assertEquals(30, EvoTree.requiredLevel(2));
        assertEquals(45, EvoTree.requiredLevel(3));
        assertEquals(60, EvoTree.requiredLevel(4));
    }

    @Test
    void chainIsHorizontalByDepth() {
        UnitType alpha = unit("alpha"), dagger = unit("dagger"), mace = unit("mace"), fortress = unit("fortress");
        EvoTree.evoTree.put(alpha, dagger)
                .put(dagger, mace)
                .put(mace, fortress);

        Layout layout = EvoTree.evoTree.layout();

        assertEquals(4, layout.nodes.size());
        assertEquals(3, layout.maxDepth);
        assertEquals(1, layout.rows);

        Node alphaNode = layout.byUnit.get(alpha);
        Node daggerNode = layout.byUnit.get(dagger);
        Node maceNode = layout.byUnit.get(mace);
        Node fortressNode = layout.byUnit.get(fortress);

        assertEquals(0, alphaNode.depth);
        assertEquals(1, daggerNode.depth);
        assertEquals(2, maceNode.depth);
        assertEquals(3, fortressNode.depth);

        assertEquals(0, alphaNode.row);
        assertEquals(0, daggerNode.row);
        assertEquals(0, maceNode.row);
        assertEquals(0, fortressNode.row);

        assertTrue(EvoTree.canEvolve(alphaNode, daggerNode, 15));
        assertFalse(EvoTree.canEvolve(alphaNode, daggerNode, 14));
        assertTrue(EvoTree.canEvolve(daggerNode, maceNode, 30));
        assertFalse(EvoTree.canEvolve(daggerNode, maceNode, 29));
        assertTrue(EvoTree.canEvolve(maceNode, fortressNode, 45));
        assertFalse(EvoTree.canEvolve(maceNode, fortressNode, 44));
    }

    @Test
    void treeNodesNeverOverlapAndEdgesHaveGeometry() {
        UnitType alpha = unit("alpha"), dagger = unit("dagger"), nova = unit("nova");
        UnitType mace = unit("mace"), horizon = unit("horizon"), beta = unit("beta"), pulsar = unit("pulsar");
        UnitType fortress = unit("fortress"), locus = unit("locus"), zenith = unit("zenith"), avert = unit("avert");
        UnitType anthicus = unit("anthicus"), cleroi = unit("cleroi"), quasar = unit("quasar"), obviate = unit("obviate");

        EvoTree.evoTree
                .put(alpha, dagger, nova)
                .put(dagger, mace, horizon)
                .put(nova, beta, pulsar)
                .put(mace, fortress, locus)
                .put(horizon, zenith, avert)
                .put(beta, anthicus, cleroi)
                .put(pulsar, quasar, obviate);

        Layout layout = EvoTree.evoTree.layout();

        assertEquals(3, layout.maxDepth);
        assertEquals(8, layout.rows);

        checkNoOverlaps(layout);

        // Every edge must contribute some connector geometry.
        for (EvoTree.Edge edge : layout.edges) {
            boolean found = false;
            for (int depth = edge.from.depth; depth < edge.to.depth && !found; depth++) {
                for (LinkCell cell : layout.links[depth]) {
                    if (cell != null && cell.edgeFlags.containsKey(edge)) {
                        found = true;
                        break;
                    }
                }
            }
            for (int depth = edge.from.depth + 1; depth < edge.to.depth && !found; depth++) {
                for (LinkCell cell : layout.passes[depth]) {
                    if (cell != null && cell.edgeFlags.containsKey(edge)) {
                        found = true;
                        break;
                    }
                }
            }
            assertTrue(found, "Missing geometry for edge " + edge.from.unit.name + " -> " + edge.to.unit.name);
        }
    }

    @Test
    void convergenceKeepsOneNodeWithoutOverlaps() {
        UnitType alpha = unit("alpha"), dagger = unit("dagger"), nova = unit("nova");
        UnitType mace = unit("mace"), fortress = unit("fortress");

        EvoTree.evoTree
                .put(alpha, dagger, nova)
                .put(dagger, mace)
                .put(nova, mace)
                .put(mace, fortress);

        Layout layout = EvoTree.evoTree.layout();
        Node maceNode = layout.byUnit.get(mace);

        assertNotNull(maceNode);
        assertEquals(2, maceNode.parents.size());
        assertEquals(2, maceNode.depth);
        checkNoOverlaps(layout);
    }

    @Test
    void rejectsCyclesAndDuplicates() {
        UnitType alpha = unit("alpha"), dagger = unit("dagger"), mace = unit("mace");
        EvoTree.evoTree.put(alpha, dagger);
        EvoTree.evoTree.put(dagger, mace);
        EvoTree.evoTree.put(mace, alpha); // cycle
        EvoTree.evoTree.put(alpha, alpha); // self
        EvoTree.evoTree.put(alpha, dagger); // duplicate
        EvoTree.evoTree.put(alpha, (UnitType) null);

        Layout layout = EvoTree.evoTree.layout();
        assertEquals(3, layout.nodes.size());
        assertEquals(2, layout.edges.size());
        assertEquals(1, layout.byUnit.get(alpha).children.size());
    }

    @Test
    void layoutRebuildsAfterLaterPut() {
        UnitType alpha = unit("alpha"), dagger = unit("dagger"), mace = unit("mace");
        EvoTree.evoTree.put(alpha, dagger);
        Layout before = EvoTree.evoTree.layout();
        assertEquals(1, before.maxDepth);

        EvoTree.evoTree.put(dagger, mace);
        Layout after = EvoTree.evoTree.layout();

        assertNotSame(before, after);
        assertEquals(2, after.maxDepth);
        assertEquals(2, after.byUnit.get(mace).depth);
    }

    private static void checkNoOverlaps(Layout layout) {
        Map<Integer, List<Node>> byDepth = new HashMap<>();
        for (Node node : layout.nodes) {
            byDepth.computeIfAbsent(node.depth, k -> new ArrayList<>()).add(node);
        }
        for (List<Node> column : byDepth.values()) {
            column.sort((a, b) -> Integer.compare(a.row, b.row));
            int end = -1;
            for (Node node : column) {
                assertTrue(node.row >= end, "Overlap in column for " + node.unit.name);
                end = node.row + node.span;
            }
        }
    }
}
