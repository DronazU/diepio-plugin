package diepio;

import arc.util.Log;
import mindustry.type.UnitType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Evolution tree model and horizontal (left-to-right) layout.
 *
 * <p>Add units from anywhere with:
 * <pre>
 * EvoTree.evoTree.put(UnitTypes.dagger, UnitTypes.mega);
 * </pre>
 * The first argument is the parent (the unit you evolve from), the second is the child
 * (the unit you evolve into). The tree is rebuilt lazily after every change.
 *
 * <p>Evolution levels are 15 for the first tier, 30 for the second and 45 for the third
 * ({@link #requiredLevel(int)}); no stat points are involved.
 */
public final class EvoTree {

    /** Global tree that the evolution menu reads. */
    public static final EvoTree evoTree = new EvoTree();

    /** Connector sprite flags for the horizontal layout. */
    public static final int TL = 1, TR = 2, BL = 4, BR = 8, V = 16;

    /** Level required for the first evolution step (depth 1). Every next step adds 15. */
    public static final int LEVEL_PER_TIER = 15;

    public static final class Node {
        public final UnitType unit;
        public final List<Node> parents = new ArrayList<>();
        public final List<Node> children = new ArrayList<>();
        public Node owner;
        public int depth;
        public int row;
        public int span = 1;
        public int index;

        Node(UnitType unit) {
            this.unit = unit;
        }

        /** Centre of this node in half-row boundary coordinates. */
        public int center() {
            return row * 2 + span;
        }
    }

    public static final class Edge {
        public final Node from, to;

        Edge(Node from, Node to) {
            this.from = from;
            this.to = to;
        }
    }

    /** One connector half-cell: which sprite segments each edge uses here. */
    public static final class LinkCell {
        public final Map<Edge, Integer> edgeFlags = new LinkedHashMap<>();

        public void add(int flag, Edge edge) {
            edgeFlags.merge(edge, flag, (a, b) -> a | b);
        }
    }

    public static final class Layout {
        public final List<Node> nodes = new ArrayList<>();
        public final List<Node> roots = new ArrayList<>();
        public final List<Edge> edges = new ArrayList<>();
        public final Map<UnitType, Node> byUnit = new HashMap<>();
        public final Map<String, Node> byName = new HashMap<>();

        public int rows;
        public int maxDepth;

        /** Connector columns, indexed by [depth][half-row cell]. */
        public LinkCell[][] links = new LinkCell[0][0];

        /** Pass-through lines inside node columns, indexed by [depth][half-row boundary]. */
        public LinkCell[][] passes = new LinkCell[1][1];

        public Node nodeStartingAt(int depth, int halfRow) {
            for (Node node : nodes) {
                if (node.depth == depth && node.row * 2 == halfRow) return node;
            }
            return null;
        }
    }

    /** Cached layout, rebuilt when {@link #put(UnitType, UnitType)} changes the tree. */
    private Layout layout;
    private boolean dirty = true;
    private final Map<UnitType, Node> nodeMap = new LinkedHashMap<>();

    private EvoTree() {}

    /**
     * Adds an evolution edge.
     *
     * @param parent unit you evolve from
     * @param child  unit you evolve into
     * @return this tree for chaining
     */
    public synchronized EvoTree put(UnitType parent, UnitType child) {
        if (parent == null || child == null) {
            Log.err("[EvoTree] put() got null unit, skipped.");
            return this;
        }
        if (parent == child) {
            Log.warn("[EvoTree] Unit '@' cannot evolve into itself, skipped.", parent.name);
            return this;
        }

        Node p = nodeMap.computeIfAbsent(parent, Node::new);
        Node c = nodeMap.computeIfAbsent(child, Node::new);

        if (p.children.contains(c)) return this;
        if (reaches(c, p)) {
            Log.warn("[EvoTree] Evolution '@' -> '@' would create a cycle, skipped.", parent.name, child.name);
            return this;
        }

        p.children.add(c);
        c.parents.add(p);
        dirty = true;
        return this;
    }

    /** Convenience overload: {@code put(parent, child1, child2, ...)}. */
    public synchronized EvoTree put(UnitType parent, UnitType... children) {
        if (children == null) return this;
        for (UnitType child : children) put(parent, child);
        return this;
    }

    /** Removes every edge and node. Useful for reloading a tree definition. */
    public synchronized void clear() {
        nodeMap.clear();
        layout = null;
        dirty = true;
    }

    public synchronized boolean contains(UnitType unit) {
        return nodeMap.containsKey(unit);
    }

    /** Required player level for a node at the given depth. */
    public static int requiredLevel(int depth) {
        return Math.max(0, depth) * LEVEL_PER_TIER;
    }

    /** Whether {@code from} is allowed to evolve into {@code to} at the given player level. */
    public static boolean canEvolve(Node from, Node to, int level) {
        return from != null && to != null
                && from.children.contains(to)
                && level >= requiredLevel(to.depth);
    }

    public synchronized Layout layout() {
        if (layout == null || dirty) {
            layout = buildLayout();
            dirty = false;
        }
        return layout;
    }

    private boolean reaches(Node from, Node target) {
        Deque<Node> stack = new ArrayDeque<>();
        List<Node> seen = new ArrayList<>();
        stack.push(from);
        while (!stack.isEmpty()) {
            Node n = stack.pop();
            if (n == target) return true;
            if (seen.contains(n)) continue;
            seen.add(n);
            for (Node child : n.children) stack.push(child);
        }
        return false;
    }

    private Layout buildLayout() {
        Layout res = new Layout();

        for (Node n : nodeMap.values()) {
            n.owner = null;
            n.depth = 0;
            n.row = 0;
            n.span = 1;
            n.index = res.nodes.size();
            res.nodes.add(n);
            res.byUnit.put(n.unit, n);
            if (n.unit != null) res.byName.put(n.unit.name, n);
        }
        for (Node n : res.nodes) {
            if (n.parents.isEmpty()) res.roots.add(n);
            for (Node child : n.children) res.edges.add(new Edge(n, child));
        }

        if (res.nodes.isEmpty()) {
            res.rows = 0;
            res.maxDepth = 0;
            res.links = new LinkCell[0][0];
            res.passes = new LinkCell[1][1];
            return res;
        }

        // Longest-path depth from the roots: depth 0 is the leftmost column.
        Map<Node, Integer> indegree = new HashMap<>();
        Deque<Node> queue = new ArrayDeque<>();
        for (Node n : res.nodes) {
            indegree.put(n, n.parents.size());
            if (n.parents.isEmpty()) {
                n.depth = 0;
                queue.add(n);
            }
        }
        int visited = 0;
        while (!queue.isEmpty()) {
            Node n = queue.poll();
            visited++;
            for (Node child : n.children) {
                child.depth = Math.max(child.depth, n.depth + 1);
                int left = indegree.merge(child, -1, Integer::sum);
                if (left == 0) queue.add(child);
            }
        }
        if (visited < res.nodes.size()) {
            // Should not happen because put() rejects cycles; keep the layout safe anyway.
            for (Node n : res.nodes) if (n.depth == 0) n.depth = 1;
        }
        for (Node n : res.nodes) {
            res.maxDepth = Math.max(res.maxDepth, n.depth);
            if (!n.parents.isEmpty()) n.owner = n.parents.get(0);
        }

        // Owner-tree heights: one leaf row per leaf, parents span all of their owned children.
        Map<Node, Integer> heights = new HashMap<>();
        for (Node n : res.nodes) height(n, heights);

        int y = 0;
        for (Node root : res.roots) {
            place(root, y, heights);
            y += heights.get(root);
        }
        res.rows = Math.max(1, y);

        int halfRows = res.rows * 2;
        res.links = new LinkCell[res.maxDepth][halfRows];
        res.passes = new LinkCell[res.maxDepth + 1][halfRows + 1];
        for (Edge edge : res.edges) {
            computeEdge(res, edge);
        }

        // Nodes always win over pass-through lines.
        for (Node n : res.nodes) {
            int depth = n.depth;
            for (int b = n.row * 2; b <= (n.row + n.span) * 2; b++) {
                if (depth < res.passes.length && b < res.passes[depth].length) {
                    res.passes[depth][b] = null;
                }
            }
        }

        return res;
    }

    private static int height(Node node, Map<Node, Integer> heights) {
        Integer cached = heights.get(node);
        if (cached != null) return cached;
        int sum = 0;
        for (Node child : node.children) {
            if (child.owner == node) sum += height(child, heights);
        }
        int result = Math.max(1, sum);
        heights.put(node, result);
        return result;
    }

    private static void place(Node node, int startRow, Map<Node, Integer> heights) {
        node.row = startRow;
        node.span = heights.get(node);
        int y = startRow;
        for (Node child : node.children) {
            if (child.owner != node) continue;
            place(child, y, heights);
            y += heights.get(child);
        }
    }

    private static void computeEdge(Layout layout, Edge edge) {
        int fromDepth = edge.from.depth;
        int toDepth = edge.to.depth;
        if (toDepth <= fromDepth) return;

        int fromCenter = edge.from.center();
        int toCenter = edge.to.center();

        // Straight pass through intermediate connector columns.
        for (int k = fromDepth; k <= toDepth - 2; k++) {
            horizontal(layout.links[k], fromCenter, true, edge);
            horizontal(layout.links[k], fromCenter, false, edge);
        }

        // Pass through intermediate node columns.
        for (int k = fromDepth + 1; k <= toDepth - 1; k++) {
            pass(layout.passes, k, fromCenter, edge);
        }

        // Final connector column: from parent centre, over, then into child centre.
        int last = toDepth - 1;
        horizontal(layout.links[last], fromCenter, true, edge);
        for (int i = Math.min(fromCenter, toCenter); i < Math.max(fromCenter, toCenter); i++) {
            cell(layout.links[last], i).add(V, edge);
        }
        horizontal(layout.links[last], toCenter, false, edge);
    }

    /** Horizontal line on half-row boundary {@code b}: left/right half of the connector cell. */
    private static void horizontal(LinkCell[] cells, int b, boolean left, Edge edge) {
        if (cells == null) return;
        if (b - 1 >= 0 && b - 1 < cells.length) {
            cell(cells, b - 1).add(left ? BL : BR, edge);
        }
        if (b >= 0 && b < cells.length) {
            cell(cells, b).add(left ? TL : TR, edge);
        }
    }

    private static void pass(LinkCell[][] passes, int depth, int boundary, Edge edge) {
        if (depth < 0 || depth >= passes.length) return;
        LinkCell[] column = passes[depth];
        if (boundary < 0 || boundary >= column.length) return;
        if (column[boundary] == null) column[boundary] = new LinkCell();
        column[boundary].add(1, edge);
    }

    private static LinkCell cell(LinkCell[] cells, int index) {
        if (cells[index] == null) cells[index] = new LinkCell();
        return cells[index];
    }
}
