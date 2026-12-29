package diepio.evolution;

import arc.util.Log;
import mindustry.type.UnitType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class EvoTree {

    public static final EvoTree evoTree = new EvoTree();

    public static final int TL = 1, TR = 2, BL = 4, BR = 8, V = 16;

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

        public Node(UnitType unit) {
            this.unit = unit;
        }

        public int center() {
            return row * 2 + span;
        }
    }

    public static final class Edge {
        public final Node from, to;

        public Edge(Node from, Node to) {
            this.from = from;
            this.to = to;
        }
    }

    public static final class LinkCell {
        public final Map<Edge, Integer> edgeFlags = new LinkedHashMap<>();

        public void add(int flag, Edge edge) {
            edgeFlags.merge(edge, flag, (a, b) -> a | b);
        }
    }

    public Map<UnitType, Node> nodeMap = new LinkedHashMap<>();
    public EvoLayout layout;
    public boolean dirty = true;

    private EvoTree() {}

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

    public synchronized EvoTree put(UnitType parent, UnitType... children) {
        if (children == null) return this;
        for (UnitType child : children) put(parent, child);
        return this;
    }

    public synchronized void clear() {
        nodeMap.clear();
        layout = null;
        dirty = true;
    }

    public synchronized boolean contains(UnitType unit) {
        return nodeMap.containsKey(unit);
    }

    public static int requiredLevel(int depth) {
        return Math.max(0, depth) * LEVEL_PER_TIER;
    }

    public static boolean canEvolve(Node from, Node to, int level) {
        return from != null && to != null
                && from.children.contains(to)
                && level >= requiredLevel(to.depth);
    }

    public synchronized EvoLayout layout() {
        if (layout == null || dirty) {
            layout = EvoLayout.build(this);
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
}
