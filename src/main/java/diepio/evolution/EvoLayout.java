package diepio.evolution;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EvoLayout {
    public final List<EvoTree.Node> nodes = new ArrayList<>();
    public final List<EvoTree.Node> roots = new ArrayList<>();
    public final List<EvoTree.Edge> edges = new ArrayList<>();
    public final Map<mindustry.type.UnitType, EvoTree.Node> byUnit = new HashMap<>();
    public final Map<String, EvoTree.Node> byName = new HashMap<>();

    public int rows;
    public int maxDepth;

    public EvoTree.LinkCell[][] links = new EvoTree.LinkCell[0][0];
    public EvoTree.LinkCell[][] passes = new EvoTree.LinkCell[1][1];

    public EvoTree.Node nodeStartingAt(int depth, int halfRow) {
        for (EvoTree.Node node : nodes) {
            if (node.depth == depth && node.row * 2 == halfRow) return node;
        }
        return null;
    }

    public static EvoLayout build(EvoTree tree) {
        EvoLayout res = new EvoLayout();

        for (EvoTree.Node n : tree.nodeMap.values()) {
            n.owner = null;
            n.depth = 0;
            n.row = 0;
            n.span = 1;
            n.index = res.nodes.size();
            res.nodes.add(n);
            res.byUnit.put(n.unit, n);
            if (n.unit != null) res.byName.put(n.unit.name, n);
        }
        for (EvoTree.Node n : res.nodes) {
            if (n.parents.isEmpty()) res.roots.add(n);
            for (EvoTree.Node child : n.children) res.edges.add(new EvoTree.Edge(n, child));
        }

        if (res.nodes.isEmpty()) {
            res.rows = 0;
            res.maxDepth = 0;
            res.links = new EvoTree.LinkCell[0][0];
            res.passes = new EvoTree.LinkCell[1][1];
            return res;
        }

        Map<EvoTree.Node, Integer> indegree = new HashMap<>();
        Deque<EvoTree.Node> queue = new ArrayDeque<>();
        for (EvoTree.Node n : res.nodes) {
            indegree.put(n, n.parents.size());
            if (n.parents.isEmpty()) {
                n.depth = 0;
                queue.add(n);
            }
        }
        int visited = 0;
        while (!queue.isEmpty()) {
            EvoTree.Node n = queue.poll();
            visited++;
            for (EvoTree.Node child : n.children) {
                child.depth = Math.max(child.depth, n.depth + 1);
                int left = indegree.merge(child, -1, Integer::sum);
                if (left == 0) queue.add(child);
            }
        }
        if (visited < res.nodes.size()) {
            for (EvoTree.Node n : res.nodes) if (n.depth == 0) n.depth = 1;
        }
        for (EvoTree.Node n : res.nodes) {
            res.maxDepth = Math.max(res.maxDepth, n.depth);
            if (!n.parents.isEmpty()) n.owner = n.parents.get(0);
        }

        Map<EvoTree.Node, Integer> heights = new HashMap<>();
        for (EvoTree.Node n : res.nodes) height(n, heights);

        int y = 0;
        for (EvoTree.Node root : res.roots) {
            place(root, y, heights);
            y += heights.get(root);
        }
        res.rows = Math.max(1, y);

        int halfRows = res.rows * 2;
        res.links = new EvoTree.LinkCell[res.maxDepth][halfRows];
        res.passes = new EvoTree.LinkCell[res.maxDepth + 1][halfRows + 1];
        for (EvoTree.Edge edge : res.edges) {
            computeEdge(res, edge);
        }

        for (EvoTree.Node n : res.nodes) {
            int depth = n.depth;
            for (int b = n.row * 2; b <= (n.row + n.span) * 2; b++) {
                if (depth < res.passes.length && b < res.passes[depth].length) {
                    res.passes[depth][b] = null;
                }
            }
        }

        return res;
    }

    private static int height(EvoTree.Node node, Map<EvoTree.Node, Integer> heights) {
        Integer cached = heights.get(node);
        if (cached != null) return cached;
        int sum = 0;
        for (EvoTree.Node child : node.children) {
            if (child.owner == node) sum += height(child, heights);
        }
        int result = Math.max(1, sum);
        heights.put(node, result);
        return result;
    }

    private static void place(EvoTree.Node node, int startRow, Map<EvoTree.Node, Integer> heights) {
        node.row = startRow;
        node.span = heights.get(node);
        int y = startRow;
        for (EvoTree.Node child : node.children) {
            if (child.owner != node) continue;
            place(child, y, heights);
            y += heights.get(child);
        }
    }

    private static void computeEdge(EvoLayout layout, EvoTree.Edge edge) {
        int fromDepth = edge.from.depth;
        int toDepth = edge.to.depth;
        if (toDepth <= fromDepth) return;

        int fromCenter = edge.from.center();
        int toCenter = edge.to.center();

        for (int k = fromDepth; k <= toDepth - 2; k++) {
            horizontal(layout.links[k], fromCenter, true, edge);
            horizontal(layout.links[k], fromCenter, false, edge);
        }

        for (int k = fromDepth + 1; k <= toDepth - 1; k++) {
            pass(layout.passes, k, fromCenter, edge);
        }

        int last = toDepth - 1;
        horizontal(layout.links[last], fromCenter, true, edge);
        for (int i = Math.min(fromCenter, toCenter); i < Math.max(fromCenter, toCenter); i++) {
            cell(layout.links[last], i).add(EvoTree.V, edge);
        }
        horizontal(layout.links[last], toCenter, false, edge);
    }

    private static void horizontal(EvoTree.LinkCell[] cells, int b, boolean left, EvoTree.Edge edge) {
        if (cells == null) return;
        if (b - 1 >= 0 && b - 1 < cells.length) {
            cell(cells, b - 1).add(left ? EvoTree.BL : EvoTree.BR, edge);
        }
        if (b >= 0 && b < cells.length) {
            cell(cells, b).add(left ? EvoTree.TL : EvoTree.TR, edge);
        }
    }

    private static void pass(EvoTree.LinkCell[][] passes, int depth, int boundary, EvoTree.Edge edge) {
        if (depth < 0 || depth >= passes.length) return;
        EvoTree.LinkCell[] column = passes[depth];
        if (boundary < 0 || boundary >= column.length) return;
        if (column[boundary] == null) column[boundary] = new EvoTree.LinkCell();
        column[boundary].add(1, edge);
    }

    private static EvoTree.LinkCell cell(EvoTree.LinkCell[] cells, int index) {
        if (cells[index] == null) cells[index] = new EvoTree.LinkCell();
        return cells[index];
    }
}
