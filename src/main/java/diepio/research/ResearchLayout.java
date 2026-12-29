package diepio.research;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ResearchLayout {
    public final List<ResearchNode> nodes = new ArrayList<>();
    public final List<ResearchNode> roots = new ArrayList<>();
    public final List<ResearchTree.Edge> edges = new ArrayList<>();
    public final Map<String, ResearchNode> byId = new HashMap<>();

    public int rows;
    public int maxDepth;

    public ResearchTree.LinkCell[][] links = new ResearchTree.LinkCell[0][0];
    public ResearchTree.LinkCell[][] passes = new ResearchTree.LinkCell[1][1];

    public ResearchNode nodeStartingAt(int depth, int halfRow) {
        for (ResearchNode node : nodes) {
            if (node.depth == depth && node.row * 2 == halfRow) return node;
        }
        return null;
    }

    public static ResearchLayout build(ResearchTree tree) {
        ResearchLayout res = new ResearchLayout();

        for (ResearchNode n : tree.nodes.values()) {
            n.owner = null;
            n.depth = 0;
            n.row = 0;
            n.span = 1;
            n.index = res.nodes.size();
            res.nodes.add(n);
            res.byId.put(n.id, n);
        }
        for (ResearchNode n : res.nodes) {
            if (n.parents.isEmpty()) res.roots.add(n);
            for (ResearchNode child : n.children) res.edges.add(new ResearchTree.Edge(n, child));
        }

        if (res.nodes.isEmpty()) {
            res.rows = 0;
            res.maxDepth = 0;
            res.links = new ResearchTree.LinkCell[0][0];
            res.passes = new ResearchTree.LinkCell[1][1];
            return res;
        }

        Map<ResearchNode, Integer> indegree = new HashMap<>();
        Deque<ResearchNode> queue = new ArrayDeque<>();
        for (ResearchNode n : res.nodes) {
            indegree.put(n, n.parents.size());
            if (n.parents.isEmpty()) {
                n.depth = 0;
                queue.add(n);
            }
        }
        int visited = 0;
        while (!queue.isEmpty()) {
            ResearchNode n = queue.poll();
            visited++;
            for (ResearchNode child : n.children) {
                child.depth = Math.max(child.depth, n.depth + 1);
                int left = indegree.merge(child, -1, Integer::sum);
                if (left == 0) queue.add(child);
            }
        }
        if (visited < res.nodes.size()) {
            for (ResearchNode n : res.nodes) if (n.depth == 0) n.depth = 1;
        }
        for (ResearchNode n : res.nodes) {
            res.maxDepth = Math.max(res.maxDepth, n.depth);
            if (!n.parents.isEmpty()) n.owner = n.parents.get(0);
        }

        Map<ResearchNode, Integer> heights = new HashMap<>();
        for (ResearchNode n : res.nodes) height(n, heights);

        int y = 0;
        for (ResearchNode root : res.roots) {
            place(root, y, heights);
            y += heights.get(root);
        }
        res.rows = Math.max(1, y);

        int halfRows = res.rows * 2;
        res.links = new ResearchTree.LinkCell[res.maxDepth][halfRows];
        res.passes = new ResearchTree.LinkCell[res.maxDepth + 1][halfRows + 1];
        for (ResearchTree.Edge edge : res.edges) {
            computeEdge(res, edge);
        }

        for (ResearchNode n : res.nodes) {
            int depth = n.depth;
            for (int b = n.row * 2; b <= (n.row + n.span) * 2; b++) {
                if (depth < res.passes.length && b < res.passes[depth].length) {
                    res.passes[depth][b] = null;
                }
            }
        }

        return res;
    }

    private static int height(ResearchNode node, Map<ResearchNode, Integer> heights) {
        Integer cached = heights.get(node);
        if (cached != null) return cached;
        int sum = 0;
        for (ResearchNode child : node.children) {
            if (child.owner == node) sum += height(child, heights);
        }
        int result = Math.max(1, sum);
        heights.put(node, result);
        return result;
    }

    private static void place(ResearchNode node, int startRow, Map<ResearchNode, Integer> heights) {
        node.row = startRow;
        node.span = heights.get(node);
        int y = startRow;
        for (ResearchNode child : node.children) {
            if (child.owner != node) continue;
            place(child, y, heights);
            y += heights.get(child);
        }
    }

    private static void computeEdge(ResearchLayout layout, ResearchTree.Edge edge) {
        int fromDepth = edge.from.depth;
        int toDepth = edge.to.depth;
        if (toDepth <= fromDepth) return;

        int fromCenter = edge.from.row * 2 + edge.from.span;
        int toCenter = edge.to.row * 2 + edge.to.span;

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
            cell(layout.links[last], i).add(ResearchTree.V, edge);
        }
        horizontal(layout.links[last], toCenter, false, edge);
    }

    private static void horizontal(ResearchTree.LinkCell[] cells, int b, boolean left, ResearchTree.Edge edge) {
        if (cells == null) return;
        if (b - 1 >= 0 && b - 1 < cells.length) {
            cell(cells, b - 1).add(left ? ResearchTree.BL : ResearchTree.BR, edge);
        }
        if (b >= 0 && b < cells.length) {
            cell(cells, b).add(left ? ResearchTree.TL : ResearchTree.TR, edge);
        }
    }

    private static void pass(ResearchTree.LinkCell[][] passes, int depth, int boundary, ResearchTree.Edge edge) {
        if (depth < 0 || depth >= passes.length) return;
        ResearchTree.LinkCell[] column = passes[depth];
        if (boundary < 0 || boundary >= column.length) return;
        if (column[boundary] == null) column[boundary] = new ResearchTree.LinkCell();
        column[boundary].add(1, edge);
    }

    private static ResearchTree.LinkCell cell(ResearchTree.LinkCell[] cells, int index) {
        if (cells[index] == null) cells[index] = new ResearchTree.LinkCell();
        return cells[index];
    }
}
