package diepio;

import arc.Events;
import arc.util.Log;
import arc.util.Scaling;
import arc.util.Timer;
import mindustry.Vars;
import mindustry.game.EventType;
import mindustry.gen.Iconc;
import mindustry.gen.Player;
import mindustry.mod.DataImagePacker;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;
import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.ImageBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.StackBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static mindustry.ui.builder.UiBuilder.*;

/**
 * Example implementation of a Diep.io-style upgrade tree built with the server-side
 * UI builder system (works on a vanilla client, no client mod needed).
 *
 * <p>This class is intentionally NOT connected to {@code Main} or any command.
 * To use it later: call {@link #init()} from {@code Main.init()} and
 * {@link #open(Player)} from a command.
 *
 * <p>Implementation variant: data-driven tree with automatic layout.
 * To add/change a unit you only edit {@link #defineTree()}: the node rows,
 * columns, node spans and connector sprites are computed automatically.
 * All 32 units of the old diep.io map (tiers 0-3) are registered here.
 */
public final class UpgradeTreeExample {

    // layout, in UI units (compact: the 32-unit tree has 15 leaf columns)
    private static final float HALF = 36f;      // half of a leaf column
    private static final float LINK_H = 15f;    // connector row height
    private static final float ICON = 36f;
    private static final float TEXT_H = 15f;

    // colours (hex, no #)
    private static final String C_ACCENT = "ffd37f";
    private static final String C_SELECTED = "38d667";
    private static final String C_EXPENSIVE = "e55454";
    private static final String C_CURRENT = "c8c8c8";
    private static final String C_LOCKED = "333333";
    private static final String C_LOCKED_ICON = "5a5a5a";
    private static final String C_LINK = "6a6a6a";

    private static final String ROOT_ID = "ut-root";
    private static final String RESULT_PREFIX = "ut:";

    // connector sprite flags (same layout as the rvsb evo-link sprites)
    private static final int TL = 1, TR = 2, BL = 4, BR = 8, H = 16;

    private static final String LINK_TEXTURE = "ut-link-";
    private static final String LINK_REGION = DataImagePacker.serverRegionPrefix + LINK_TEXTURE;
    private static final String LINK_PLACEHOLDER = "clear";
    private static final String MISSING_ICON = "units";
    private static final String LINK_RESOURCE = "/upgradetree/links/evo-link-";
    private static final int LINK_SPRITES = 31;

    /** seconds a first click stays selected before it is dropped */
    private static final float SELECT_TIMEOUT = 1f;

    private static final String[] LINK_COLORS = {C_LINK, C_EXPENSIVE, C_ACCENT, C_SELECTED};

    // ------------------------------------------------------------------ tree model

    private enum State {
        /** current unit: white frame + ТЕКУЩИЙ + green check */
        CURRENT,
        /** already unlocked ancestor: grey frame + green check */
        OWNED,
        /** direct evolution of the current unit: gold frame (red if unaffordable) + price */
        AVAILABLE,
        /** not reachable from the current unit yet: dark frame + dim icon + grey price */
        LOCKED
    }

    private static final class Node {
        final String unit;
        final int cost;
        Node parent;
        final List<Node> children = new ArrayList<>();
        int index;
        int row, col, span, width;
        int maxRow;

        Node(String unit, int cost) {
            this.unit = unit;
            this.cost = cost;
        }

        /** Centre of this node in half-cell boundary coordinates. */
        int center() {
            return col * 2 + span;
        }
    }

    private static final class Edge {
        final Node from, to;

        Edge(Node from, Node to) {
            this.from = from;
            this.to = to;
        }
    }

    private static final class LinkCell {
        final Map<Edge, Integer> edgeFlags = new LinkedHashMap<>();

        void add(int flag, Edge edge) {
            edgeFlags.merge(edge, flag, (a, b) -> a | b);
        }
    }

    private static final class Geometry {
        final LinkCell[][] links; // links[r][i] = connector row between node rows r and r+1

        Geometry(int rows, int cols) {
            links = new LinkCell[rows][cols];
        }

        LinkCell link(int row, int i) {
            return links[row][i];
        }
    }

    private static final Map<String, Node> nodes = new LinkedHashMap<>();
    private static final List<Node> allNodes = new ArrayList<>();
    private static final List<Edge> edges = new ArrayList<>();
    private static Node root;
    private static int leafColumns;
    private static int maxRow;
    private static Geometry geometry;

    private static Node node(String unit, int cost) {
        Node n = new Node(unit, cost);
        n.index = allNodes.size();
        nodes.put(unit, n);
        allNodes.add(n);
        return n;
    }

    private static void link(String parent, String... children) {
        Node p = nodes.get(parent);
        for (String childName : children) {
            Node c = nodes.get(childName);
            if (p == null || c == null) {
                throw new IllegalArgumentException("Unknown unit in upgrade tree: " + parent + " -> " + childName);
            }
            if (c.parent != null) {
                throw new IllegalArgumentException("Unit '" + childName + "' already has parent '" + c.parent.unit + "'");
            }
            c.parent = p;
            p.children.add(c);
            edges.add(new Edge(p, c));
        }
    }

    /**
     * The only place that has to be edited when the tree changes.
     * 32 units, tiers 0-3 of the old diep.io map. A pure tree (one parent per unit)
     * keeps the automatic layout simple; if convergence (several parents) is needed,
     * see the rvsb EvolutionTree approach.
     */
    private static void defineTree() {
        // tier 0
        node("alpha", 0);

        // tier 1
        node("dagger", 1);
        node("nova", 1);
        node("crawler", 1);
        node("flare", 1);
        node("mono", 1);
        node("risso", 1);
        node("retusa", 1);

        // tier 2
        node("mace", 3);
        node("horizon", 2);
        node("beta", 3);
        node("pulsar", 3);
        node("atrax", 2);
        node("gamma", 2);
        node("poly", 3);
        node("minke", 2);
        node("elude", 2);
        node("stell", 2);
        node("oxynoe", 2);

        // tier 3
        node("fortress", 7);
        node("locus", 7);
        node("zenith", 5);
        node("avert", 4);
        node("evoke", 5);
        node("cleroi", 5);
        node("anthicus", 6);
        node("quasar", 5);
        node("obviate", 5);
        node("spiroct", 4);
        node("mega", 7);
        node("bryde", 6);
        node("cyerce", 5);

        // parent -> child units, same idea as Dictionary<string, string[]> in C#
        Map<String, String[]> evos = new LinkedHashMap<>();
        evos.put("alpha", new String[]{"dagger", "nova", "crawler", "flare", "mono", "risso", "retusa"});

        evos.put("dagger", new String[]{"mace", "horizon"});
        evos.put("nova", new String[]{"beta", "pulsar"});
        evos.put("crawler", new String[]{"atrax"});
        evos.put("flare", new String[]{"gamma"});
        evos.put("mono", new String[]{"poly"});
        evos.put("risso", new String[]{"minke", "elude", "stell"});
        evos.put("retusa", new String[]{"oxynoe"});

        evos.put("mace", new String[]{"fortress", "locus"});
        evos.put("horizon", new String[]{"zenith", "avert"});
        evos.put("beta", new String[]{"anthicus", "cleroi"});
        evos.put("pulsar", new String[]{"quasar", "obviate"});
        evos.put("atrax", new String[]{"spiroct"});
        evos.put("gamma", new String[]{"evoke"});
        evos.put("poly", new String[]{"mega"});
        evos.put("minke", new String[]{"bryde"});
        evos.put("oxynoe", new String[]{"cyerce"});

        evos.forEach((parent, children) -> link(parent, children));
    }

    // ------------------------------------------------------------------ automatic layout

    private static void computeLayout() {
        root = nodes.get("alpha");
        if (root == null) throw new IllegalStateException("Upgrade tree root 'alpha' is missing");

        assignRows(root, 0);
        leafColumns = computeWidth(root);
        place(root, 0);
        geometry = computeGeometry();
    }

    private static void assignRows(Node n, int row) {
        n.row = row;
        n.maxRow = row;
        for (Node c : n.children) {
            assignRows(c, row + 1);
            n.maxRow = Math.max(n.maxRow, c.maxRow);
        }
        maxRow = Math.max(maxRow, row);
    }

    /** Width of a subtree in leaf columns (a leaf takes one column, a parent spans its children). */
    private static int computeWidth(Node n) {
        int sum = 0;
        for (Node c : n.children) sum += computeWidth(c);
        n.width = Math.max(1, sum);
        return n.width;
    }

    private static void place(Node n, int col) {
        n.col = col;
        n.span = n.width;
        int x = col;
        for (Node c : n.children) {
            place(c, x);
            x += c.width;
        }
    }

    private static Geometry computeGeometry() {
        int cols = leafColumns * 2;
        Geometry g = new Geometry(maxRow, cols);

        for (Edge e : edges) {
            int pr = e.from.row, cr = e.to.row;
            int pc = e.from.center(), cc = e.to.center();
            if (cr != pr + 1) {
                Log.warn("[UpgradeTreeExample] Non-adjacent edge @ -> @ is not supported", e.from.unit, e.to.unit);
                continue;
            }
            LinkCell[] last = g.links[pr];
            vertical(last, cols, pc, true, e);
            for (int i = Math.min(pc, cc); i < Math.max(pc, cc); i++) cell(last, i).add(H, e);
            vertical(last, cols, cc, false, e);
        }
        return g;
    }

    /** Vertical line on half-cell boundary {@code b}: right edge of cell b-1 and left edge of cell b. */
    private static void vertical(LinkCell[] row, int cols, int b, boolean top, Edge e) {
        if (b - 1 >= 0) cell(row, b - 1).add(top ? TR : BR, e);
        if (b < cols) cell(row, b).add(top ? TL : BL, e);
    }

    private static LinkCell cell(LinkCell[] row, int i) {
        if (row[i] == null) row[i] = new LinkCell();
        return row[i];
    }

    static {
        defineTree();
        computeLayout();
    }

    // ------------------------------------------------------------------ per-player demo state

    private static final class Selection {
        final String unit;

        Selection(String unit) {
            this.unit = unit;
        }
    }

    private static final class Session {
        long balance = 51;
        String current = "alpha";
        final Set<String> owned = new HashSet<>();
        Selection selection;

        Session() {
            owned.add("alpha");
        }
    }

    /** uuid -> demo state */
    private static final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private static int menuId = -1;

    private UpgradeTreeExample() {}

    /** Registers the menu handler. Safe to call more than once. */
    public static synchronized void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(UpgradeTreeExample::handle);
        Events.on(EventType.PlayerLeave.class, e -> sessions.remove(e.player.uuid()));
        Events.on(EventType.WorldLoadEvent.class, e -> sessions.clear());
    }

    // ------------------------------------------------------------------ server side

    /** Opens the upgrade tree menu for the player. */
    public static void open(Player player) {
        if (player == null || player.con == null) return;
        init();

        Session session = sessions.computeIfAbsent(player.uuid(), k -> new Session());
        session.selection = null;
        sendTextures(player);

        MenuBuilder.of(table().add(pane().id(ROOT_ID).grow().add(build(viewFor(session)))))
                .id(menuId)
                .hideOnClick(false)
                .show(player);
    }

    /** Rebuilds the open menu in place (keeps the dialog and its scroll position). */
    public static void refresh(Player player) {
        Session session = sessions.get(player.uuid());
        if (session == null || player.con == null || !player.con.isConnected()) return;
        MenuBuilder.of(table().add(build(viewFor(session))))
                .id(menuId)
                .update(player, ROOT_ID);
    }

    private static void handle(Player player, MenuResult result) {
        if (result.wasCancelled()) {
            Session cancelled = sessions.get(player.uuid());
            if (cancelled != null) cancelled.selection = null;
            return;
        }
        if (result.result == null || !result.result.startsWith(RESULT_PREFIX)) return;

        Session session = sessions.get(player.uuid());
        if (session == null || player.con == null || !player.con.isConnected()) return;

        String unit = result.result.substring(RESULT_PREFIX.length());
        Node node = nodes.get(unit);
        if (node == null || node.parent == null || !node.parent.unit.equals(session.current)) {
            session.selection = null;
            refresh(player);
            return;
        }

        if (node.cost > session.balance) {
            session.selection = null;
            player.sendMessage("[scarlet]Недостаточно баланса для эволюции.");
            refresh(player);
            return;
        }

        if (session.selection != null && session.selection.unit.equals(unit)) {
            session.selection = null;
            evolve(session, node);
        } else {
            Selection next = new Selection(unit);
            session.selection = next;
            Timer.schedule(() -> expire(player, session, next), SELECT_TIMEOUT);
        }
        refresh(player);
    }

    private static void expire(Player player, Session session, Selection selection) {
        if (session.selection == selection && sessions.get(player.uuid()) == session) {
            session.selection = null;
            if (player.con != null && player.con.isConnected()) {
                refresh(player);
            }
        }
    }

    private static void evolve(Session session, Node target) {
        session.balance -= target.cost;
        session.current = target.unit;
        session.owned.add(target.unit);
    }

    // ------------------------------------------------------------------ streaming

    private static byte[][] linkSprites;

    private static synchronized byte[][] links() {
        if (linkSprites != null) return linkSprites;
        linkSprites = new byte[LINK_SPRITES + 1][];
        for (int flags = 1; flags <= LINK_SPRITES; flags++) {
            String path = LINK_RESOURCE + flags + ".png";
            try (InputStream in = UpgradeTreeExample.class.getResourceAsStream(path)) {
                if (in == null) {
                    Log.err("[UpgradeTreeExample] Missing resource @", path);
                    continue;
                }
                linkSprites[flags] = in.readAllBytes();
            } catch (IOException e) {
                Log.err("[UpgradeTreeExample] Could not read @: @", path, e.toString());
            }
        }
        return linkSprites;
    }

    private static void sendTextures(Player player) {
        if (Vars.netServer == null || player.con == null) return;
        byte[][] data = links();
        for (int flags = 1; flags <= LINK_SPRITES; flags++) {
            if (data[flags] != null) {
                Vars.netServer.sendTexture(player.con, LINK_TEXTURE + flags, data[flags]);
            }
        }
    }

    // ------------------------------------------------------------------ UI building

    private static final class View {
        long balance;
        String current;
        Set<String> owned;
        Selection selection;
    }

    private static View viewFor(Session session) {
        View v = new View();
        v.balance = session.balance;
        v.current = session.current;
        v.owned = session.owned;
        v.selection = session.selection;
        return v;
    }

    private static State stateOf(Node n, View v) {
        if (n.unit.equals(v.current)) return State.CURRENT;
        if (v.owned.contains(n.unit)) return State.OWNED;
        if (n.parent != null && n.parent.unit.equals(v.current)) return State.AVAILABLE;
        return State.LOCKED;
    }

    private static boolean selected(Node n, View v) {
        return v.selection != null && v.selection.unit.equals(n.unit);
    }

    private static NodeBuilder<?> build(View v) {
        TableBuilder tree = table().add(defaults().width(HALF));

        int cols = leafColumns * 2;
        for (int r = 0; r <= maxRow; r++) {
            // node row
            for (int i = 0; i < cols; ) {
                Node n = nodeStartingAt(r, i / 2);
                if (n != null && i % 2 == 0) {
                    tree.add(nodeCell(n, v).colspan(n.span * 2).width(HALF * n.span * 2));
                    i += n.span * 2;
                    continue;
                }
                int j = i + 1;
                while (j < cols && !(j % 2 == 0 && nodeStartingAt(r, j / 2) != null)) j++;
                tree.add(space().colspan(j - i).width(HALF * (j - i)));
                i = j;
            }
            tree.row();

            if (r == maxRow) break;

            // connector row below it
            for (int i = 0; i < cols; ) {
                LinkCell link = geometry.link(r, i);
                if (link != null) {
                    tree.add(linkCell(link, v).height(LINK_H));
                    i++;
                    continue;
                }
                int j = i + 1;
                while (j < cols && geometry.link(r, j) == null) j++;
                tree.add(space().colspan(j - i).width(HALF * (j - i)).height(LINK_H));
                i = j;
            }
            tree.row();
        }

        return table()
                .add(label("Баланс: [green]" + v.balance).padBottom(2f)).row()
                .add(label("Дважды нажмите на [gold]выделенного[] юнита, чтобы эволюционировать.").padBottom(10f)).row()
                .add(tree);
    }

    private static Node nodeStartingAt(int row, int col) {
        for (Node n : allNodes) {
            if (n.row == row && n.col == col) return n;
        }
        return null;
    }

    private static NodeBuilder<?> nodeCell(Node n, View v) {
        State state = stateOf(n, v);
        boolean available = state == State.AVAILABLE;
        boolean affordable = available && n.cost <= v.balance;
        boolean isSelected = affordable && selected(n, v);

        String frame = isSelected ? C_SELECTED
                : state == State.CURRENT ? C_CURRENT
                : available ? (affordable ? C_ACCENT : C_EXPENSIVE)
                : C_LOCKED;

        ImageBuilder icon = image("unit-" + n.unit + "-ui")
                .placeholder(MISSING_ICON)
                .scaling(Scaling.fit)
                .size(ICON);
        if (state != State.CURRENT && !(affordable && isSelected) && !(available && affordable)) {
            icon.color(C_LOCKED_ICON);
        }

        ButtonTableBuilder button = buttonTable().style("flatt").margin(4f).add(icon);
        if (affordable) {
            button.clicked(RESULT_PREFIX + n.unit);
        } else {
            button.disabled(true);
        }

        String status = state == State.CURRENT || state == State.OWNED
                ? "[green]" + Iconc.ok
                : available ? "[green]" + n.cost
                : "[gray]" + n.cost;

        return table()
                .add(label(state == State.CURRENT ? "[gold]ТЕКУЩИЙ" : " ").labelAlign("center").height(TEXT_H)).row()
                .add(table().background("whiteui").margin(3f).add(button).color(frame)).row()
                .add(label(status).labelAlign("center").height(TEXT_H));
    }

    /** 0 idle, 1 too expensive, 2 affordable, 3 selected. */
    private static int edgeRank(Edge e, View v) {
        State from = stateOf(e.from, v);
        State to = stateOf(e.to, v);
        if (from != State.CURRENT) return 0;
        if (to == State.AVAILABLE) {
            if (e.to.cost > v.balance) return 1;
            return selected(e.to, v) ? 3 : 2;
        }
        return 0;
    }

    private static NodeBuilder<?> linkCell(LinkCell cell, View v) {
        int[] bitsByRank = new int[LINK_COLORS.length];
        for (int bit = TL; bit <= H; bit <<= 1) {
            int rank = -1;
            for (Map.Entry<Edge, Integer> entry : cell.edgeFlags.entrySet()) {
                if ((entry.getValue() & bit) != 0) rank = Math.max(rank, edgeRank(entry.getKey(), v));
            }
            if (rank >= 0) bitsByRank[rank] |= bit;
        }

        List<ImageBuilder> layers = new ArrayList<>();
        for (int rank = 0; rank < bitsByRank.length; rank++) {
            if (bitsByRank[rank] != 0) {
                layers.add(image(LINK_REGION + bitsByRank[rank])
                        .placeholder(LINK_PLACEHOLDER).color(LINK_COLORS[rank]));
            }
        }
        if (layers.size() == 1) return layers.get(0);

        StackBuilder stack = stack();
        layers.forEach(stack::add);
        return stack;
    }
}
