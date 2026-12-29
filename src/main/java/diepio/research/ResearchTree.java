package diepio.research;

import arc.util.Log;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ResearchTree {
    public static final ResearchTree tree = new ResearchTree();
    public static final int TL = 1, TR = 2, BL = 4, BR = 8, V = 16;

    public static final class Edge {
        public final ResearchNode from, to;

        public Edge(ResearchNode from, ResearchNode to) {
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

    final Map<String, ResearchNode> nodes = new LinkedHashMap<>();
    final Map<String, Ability> abilities = new LinkedHashMap<>();
    public ResearchLayout layout;
    public boolean dirty = true;

    private ResearchTree() {}

    public synchronized ResearchNode root(String id, String title, String description) {
        return root(id, title, description, null);
    }

    public synchronized ResearchNode root(String id, String title, String description, ResearchEffect effect) {
        return addInternal(null, id, title, description, effect);
    }

    public synchronized ResearchNode add(ResearchNode parent, String id, String title,
                                         String description, ResearchEffect effect) {
        if (parent == null) {
            Log.err("[Research] Node '@' has no parent.", id);
            return null;
        }
        if (!nodes.containsValue(parent)) {
            Log.err("[Research] Parent of '@' is not registered.", id);
            return null;
        }
        return addInternal(parent, id, title, description, effect);
    }

    public synchronized ResearchNode add(String parentId, String id, String title,
                                         String description, ResearchEffect effect) {
        ResearchNode parent = nodes.get(parentId);
        if (parent == null) {
            Log.err("[Research] Parent '@' not found for '@'.", parentId, id);
            return null;
        }
        return addInternal(parent, id, title, description, effect);
    }

    private ResearchNode addInternal(ResearchNode parent, String id, String title,
                                     String description, ResearchEffect effect) {
        if (id == null || id.isBlank()) {
            Log.err("[Research] Node id cannot be empty.");
            return null;
        }
        if (nodes.containsKey(id)) {
            Log.warn("[Research] Node '@' is already registered.", id);
            return nodes.get(id);
        }

        ResearchNode node = new ResearchNode(id, title, description, effect);
        node.depth = parent == null ? 0 : parent.depth + 1;
        if (parent != null) {
            node.parents.add(parent);
            parent.children.add(node);
        }
        nodes.put(id, node);
        if (effect instanceof Ability ability) abilities.put(id, ability);
        dirty = true;
        return node;
    }

    public synchronized ResearchNode get(String id) {
        return nodes.get(id);
    }

    public synchronized boolean contains(String id) {
        return nodes.containsKey(id);
    }

    public synchronized Collection<ResearchNode> all() {
        return Collections.unmodifiableCollection(nodes.values());
    }

    public synchronized Ability ability(String id) {
        return abilities.get(id);
    }

    public synchronized ResearchLayout layout() {
        if (layout == null || dirty) {
            layout = ResearchLayout.build(this);
            dirty = false;
        }
        return layout;
    }

    public synchronized void clear() {
        nodes.clear();
        abilities.clear();
        layout = null;
        dirty = true;
    }
}
