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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static mindustry.ui.builder.UiBuilder.*;

/**
 * Test evolution tree, opened with /tt.
 *
 * <p>The menu is built on the server with Mindustry's UI builder system
 * ({@link MenuBuilder}/{@link mindustry.ui.builder.UiBuilder}) and sent to a vanilla client,
 * so only this plugin has to be installed — no client-side mod is needed.
 * The layout technique (half-cell grid + streamed connector sprites) follows the
 * evolution menu of the Red vs Blue plugin.
 */
public final class TestTree {

    // layout, in UI units
    private static final float HALF = 40f;      // half of a leaf column
    private static final float LINK_H = 16f;    // connector row height (sprites are 80x32 = 2x)
    private static final float ICON = 40f;
    private static final float TEXT_H = 16f;

    // colours (hex, no #)
    private static final String C_ACCENT = "ffd37f";      // Pal.accent, same as [accent]
    private static final String C_SELECTED = "38d667";    // selected / double-click confirm
    private static final String C_EXPENSIVE = "e55454";   // not enough balance
    private static final String C_CURRENT = "c8c8c8";     // current unit frame
    private static final String C_LOCKED = "333333";      // locked frame
    private static final String C_LOCKED_ICON = "5a5a5a"; // locked icon tint
    private static final String C_LINK = "6a6a6a";        // idle connector

    private static final String ROOT_ID = "tt-root";
    private static final String RESULT_PREFIX = "tt:";

    // connector sprite flags (same layout as the rvsb evo-link sprites)
    private static final int TL = 1, TR = 2, BL = 4, BR = 8, H = 16;

    private static final String LINK_TEXTURE = "tt-link-";
    private static final String LINK_REGION = DataImagePacker.serverRegionPrefix + LINK_TEXTURE;
    private static final String LINK_PLACEHOLDER = "clear";
    private static final String MISSING_ICON = "units";
    private static final String LINK_RESOURCE = "/testtree/links/evo-link-";
    private static final int LINK_SPRITES = 31;

    /** seconds a first click stays selected before it is dropped */
    private static final float SELECT_TIMEOUT = 1f;

    private static final String[] LINK_COLORS = {C_LINK, C_EXPENSIVE, C_ACCENT, C_SELECTED};

    // ------------------------------------------------------------------ demo tree model

    private enum State {
        /** owned/base unit: gold frame + green check */
        GOLD,
        /** completed/unlocked unit: grey frame + green check */
        GRAY,
        /** currently selected unit: white frame + ТЕКУЩИЙ + green check */
        CURRENT,
        /** evolution option: grey frame (red if unaffordable) + green price */
        COST
    }

    private static final class TreeNode {
        final Branch branch;
        final String unit;
        final int row, col, span;
        final int cost;
        final State initial;
        float x, y; // unused, kept for debugging coordinates
        int index;

        TreeNode(Branch branch, String unit, int row, int col, int span, int cost, State initial) {
            this.branch = branch;
            this.unit = unit;
            this.row = row;
            this.col = col;
            this.span = span;
            this.cost = cost;
            this.initial = initial;
        }

        /** Centre of this node in half-cell boundary coordinates. */
        int center() {
            return col * 2 + span;
        }
    }

    private static final class Branch {
        final String title;
        final int width;
        final List<TreeNode> nodes = new ArrayList<>();
        int maxRow;
        Geometry geometry;

        Branch(String title, int width) {
            this.title = title;
            this.width = width;
        }

        TreeNode nodeStartingAt(int row, int col) {
            for (TreeNode n : nodes) {
                if (n.row == row && n.col == col) return n;
            }
            return null;
        }
    }

    private static final class Edge {
        final TreeNode from, to;

        Edge(TreeNode from, TreeNode to) {
            this.from = from;
            this.to = to;
        }
    }

    private static final List<Branch> branches = new ArrayList<>();
    private static final List<TreeNode> allNodes = new ArrayList<>();
    private static final List<Edge> edges = new ArrayList<>();
    private static final Map<String, TreeNode> byUnit = new LinkedHashMap<>();

    private static Branch branch(String title, int width) {
        Branch b = new Branch(title, width);
        branches.add(b);
        return b;
    }

    private static TreeNode node(Branch b, String unit, int row, int col, int span, int cost, State initial) {
        TreeNode n = new TreeNode(b, unit, row, col, span, cost, initial);
        n.index = allNodes.size();
        b.nodes.add(n);
        allNodes.add(n);
        byUnit.put(unit, n);
        b.maxRow = Math.max(b.maxRow, row);
        return n;
    }

    private static void edge(String from, String to) {
        edges.add(new Edge(byUnit.get(from), byUnit.get(to)));
    }

    static {
        // Пульсар
        Branch pulsar = branch("Пульсар", 1);
        node(pulsar, "pulsar", 0, 0, 1, 0, State.GOLD);
        node(pulsar, "quasar", 1, 0, 1, 1, State.COST);
        node(pulsar, "vela", 2, 0, 1, 3, State.COST);
        node(pulsar, "corvus", 3, 0, 1, 16, State.COST);
        edge("pulsar", "quasar");
        edge("quasar", "vela");
        edge("vela", "corvus");

        // Атракс: базовая ветка слева и текущий юнит справа сходятся в один узел ниже
        Branch atrax = branch("Атракс", 2);
        node(atrax, "atrax", 0, 0, 1, 0, State.GOLD);
        node(atrax, "spiroct", 0, 1, 1, 0, State.CURRENT);
        node(atrax, "arkyid", 1, 0, 2, 0, State.GOLD);
        node(atrax, "toxopid", 2, 0, 2, 3, State.COST);
        node(atrax, "collaris", 3, 0, 2, 7, State.COST);
        edge("atrax", "arkyid");
        edge("spiroct", "arkyid");
        edge("arkyid", "toxopid");
        edge("toxopid", "collaris");

        // Риссо
        Branch risso = branch("Риссо", 1);
        node(risso, "risso", 0, 0, 1, 0, State.GOLD);
        node(risso, "minke", 1, 0, 1, 2, State.COST);
        node(risso, "bryde", 2, 0, 1, 3, State.COST);
        node(risso, "sei", 3, 0, 1, 5, State.COST);
        edge("risso", "minke");
        edge("minke", "bryde");
        edge("bryde", "sei");

        // Поли
        Branch poly = branch("Поли", 1);
        node(poly, "poly", 0, 0, 1, 0, State.GOLD);
        node(poly, "mega", 1, 0, 1, 0, State.GRAY);
        node(poly, "quad", 2, 0, 1, 0, State.GRAY);
        node(poly, "oct", 3, 0, 1, 1, State.COST);
        edge("poly", "mega");
        edge("mega", "quad");
        edge("quad", "oct");

        // Уклонение
        Branch elude = branch("Уклонение", 1);
        node(elude, "elude", 0, 0, 1, 0, State.GOLD);
        node(elude, "avert", 1, 0, 1, 0, State.GRAY);
        node(elude, "obviate", 2, 0, 1, 2, State.COST);
        node(elude, "eclipse", 3, 0, 1, 4, State.COST);
        edge("elude", "avert");
        edge("avert", "obviate");
        edge("obviate", "eclipse");

        // Булава
        Branch mace = branch("Булава", 1);
        node(mace, "mace", 0, 0, 1, 0, State.GOLD);
        node(mace, "fortress", 1, 0, 1, 0, State.GRAY);
        node(mace, "scepter", 2, 0, 1, 2, State.COST);
        node(mace, "reign", 3, 0, 1, 4, State.COST);
        edge("mace", "fortress");
        edge("fortress", "scepter");
        edge("scepter", "reign");

        for (Branch b : branches) {
            b.geometry = computeGeometry(b);
        }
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
        final State[] states = new State[allNodes.size()];
        Selection selection;

        Session() {
            for (TreeNode n : allNodes) {
                states[n.index] = n.initial;
            }
        }

        State stateOf(TreeNode n) {
            return states[n.index];
        }

        void setState(TreeNode n, State state) {
            states[n.index] = state;
        }
    }

    /** uuid -> demo state */
    private static final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private static int menuId = -1;

    private TestTree() {}

    /** Registers the menu handler. Safe to call more than once. */
    public static synchronized void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(TestTree::handle);
        Events.on(EventType.PlayerLeave.class, e -> sessions.remove(e.player.uuid()));
        Events.on(EventType.WorldLoadEvent.class, e -> sessions.clear());
    }

    // ------------------------------------------------------------------ server side

    /** Opens the test tree menu for the player. */
    public static void open(Player player) {
        if (player == null || player.con == null) return;
        init();

        Session session = sessions.computeIfAbsent(player.uuid(), k -> new Session());
        session.selection = null;
        sendTextures(player);

        // the root node's children are built into the dialog, so the pane must be a child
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
        TreeNode node = byUnit.get(unit);
        if (node == null || session.stateOf(node) != State.COST || node.initial != State.COST) {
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

    /** Drops a selection that wasn't confirmed in time (runs on the main thread). */
    private static void expire(Player player, Session session, Selection selection) {
        if (session.selection == selection && sessions.get(player.uuid()) == session) {
            session.selection = null;
            if (player.con != null && player.con.isConnected()) {
                refresh(player);
            }
        }
    }

    private static void evolve(Session session, TreeNode target) {
        session.balance -= target.cost;
        for (TreeNode n : allNodes) {
            if (session.stateOf(n) == State.CURRENT) {
                session.setState(n, State.GRAY);
            }
        }
        session.setState(target, State.CURRENT);
    }

    // ------------------------------------------------------------------ streaming

    private static byte[][] linkSprites;

    private static synchronized byte[][] links() {
        if (linkSprites != null) return linkSprites;
        linkSprites = new byte[LINK_SPRITES + 1][];
        for (int flags = 1; flags <= LINK_SPRITES; flags++) {
            String path = LINK_RESOURCE + flags + ".png";
            try (InputStream in = TestTree.class.getResourceAsStream(path)) {
                if (in == null) {
                    Log.err("[TestTree] Missing resource @", path);
                    continue;
                }
                linkSprites[flags] = in.readAllBytes();
            } catch (IOException e) {
                Log.err("[TestTree] Could not read @: @", path, e.toString());
            }
        }
        return linkSprites;
    }

    /** Streams connector sprites to the player. Call right before showing the menu. */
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
        Selection selection;
        State[] states;
    }

    private static View viewFor(Session session) {
        View v = new View();
        v.balance = session.balance;
        v.selection = session.selection;
        v.states = session.states;
        return v;
    }

    private static State stateOf(View v, TreeNode n) {
        return v.states[n.index];
    }

    private static boolean selected(View v, TreeNode n) {
        return v.selection != null && v.selection.unit.equals(n.unit);
    }

    /** Builds the menu content: header, hint, and every branch tree side by side. */
    private static NodeBuilder<?> build(View v) {
        TableBuilder trees = table();
        for (Branch tree : branches) {
            trees.add(buildTree(tree, v).align("top").padLeft(10f).padRight(10f));
        }

        return table()
                .add(label("Баланс: [green]" + v.balance).padBottom(2f)).row()
                .add(label("Дважды нажмите на [gold]выделенного[] юнита, чтобы эволюционировать.").padBottom(10f)).row()
                .add(trees);
    }

    private static NodeBuilder<?> buildTree(Branch tree, View v) {
        int cols = tree.width * 2;
        // every single half-cell is HALF wide; multi-column cells set their own width
        TableBuilder t = table().add(defaults().width(HALF));

        t.add(label(tree.title).color("bfbfbfff")
                .labelAlign("center").colspan(cols).width(HALF * cols).padBottom(4f)).row();

        for (int r = 0; r <= tree.maxRow; r++) {
            // node row
            for (int i = 0; i < cols; ) {
                TreeNode n = tree.nodeStartingAt(r, i / 2);
                if (n != null && i % 2 == 0) {
                    t.add(nodeCell(n, v).colspan(n.span * 2).width(HALF * n.span * 2));
                    i += n.span * 2;
                    continue;
                }
                int j = i + 1;
                while (j < cols && !(j % 2 == 0 && tree.nodeStartingAt(r, j / 2) != null)) j++;
                t.add(space().colspan(j - i).width(HALF * (j - i)));
                i = j;
            }
            t.row();

            if (r == tree.maxRow) break;

            // connector row below it
            for (int i = 0; i < cols; ) {
                LinkCell link = tree.geometry.link(r, i);
                if (link != null) {
                    t.add(linkCell(link, v).height(LINK_H));
                    i++;
                    continue;
                }
                int j = i + 1;
                while (j < cols && tree.geometry.link(r, j) == null) j++;
                t.add(space().colspan(j - i).width(HALF * (j - i)).height(LINK_H));
                i = j;
            }
            t.row();
        }
        return t;
    }

    private static NodeBuilder<?> nodeCell(TreeNode n, View v) {
        State state = stateOf(v, n);
        boolean cost = state == State.COST;
        boolean affordable = cost && n.cost <= v.balance;
        boolean isSelected = affordable && selected(v, n);

        String frame = isSelected ? C_SELECTED
                : state == State.CURRENT ? C_CURRENT
                : state == State.GOLD ? C_ACCENT
                : cost && !affordable ? C_EXPENSIVE
                : C_LOCKED;

        ImageBuilder icon = image("unit-" + n.unit + "-ui")
                .placeholder(MISSING_ICON)
                .scaling(Scaling.fit)
                .size(ICON);
        if (state != State.CURRENT && state != State.GOLD && !isSelected) {
            icon.color(C_LOCKED_ICON);
        }

        ButtonTableBuilder button = buttonTable().style("flatt").margin(4f).add(icon);
        if (affordable) {
            button.clicked(RESULT_PREFIX + n.unit);
        } else {
            button.disabled(true);
        }

        return table()
                .add(label(state == State.CURRENT ? "[gold]ТЕКУЩИЙ" : " ").labelAlign("center").height(TEXT_H)).row()
                .add(table().background("whiteui").margin(3f).add(button).color(frame)).row()
                .add(label(statusText(n, state)).labelAlign("center").height(TEXT_H));
    }

    private static String statusText(TreeNode n, State state) {
        if (state == State.COST) return "[green]" + n.cost;
        return "[green]" + Iconc.ok;
    }

    /** 0 idle, 1 too expensive, 2 affordable, 3 selected. */
    private static int edgeRank(Edge e, View v) {
        State from = stateOf(v, e.from);
        State to = stateOf(v, e.to);
        if (from != State.CURRENT) return 0;
        if (to == State.COST) {
            if (e.to.cost > v.balance) return 1;
            return selected(v, e.to) ? 3 : 2;
        }
        if (to == State.GOLD || to == State.CURRENT) return 2;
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
        for (int rank = 0; rank < bitsByRank.length; rank++) { // highlighted layers drawn last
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

    // ------------------------------------------------------------------ connector geometry

    /** One half-cell of connector drawing: which sprite segments each edge uses here. */
    private static final class LinkCell {
        final Map<Edge, Integer> edgeFlags = new LinkedHashMap<>();

        void add(int flag, Edge edge) {
            edgeFlags.merge(edge, flag, (a, b) -> a | b);
        }
    }

    /** Connector cells of a tree, indexed by link row (between node rows r and r+1) and half-cell. */
    private static final class Geometry {
        final LinkCell[][] links; // links[r][i] = connector row between node rows r and r+1

        Geometry(int rows, int cols) {
            links = new LinkCell[rows][cols];
        }

        LinkCell link(int row, int i) {
            return links[row][i];
        }
    }

    private static Geometry computeGeometry(Branch tree) {
        int cols = tree.width * 2;
        Geometry g = new Geometry(tree.maxRow, cols);

        for (Edge e : edges) {
            if (e.from.branch != tree) continue;
            int pr = e.from.row, cr = e.to.row;
            int pc = e.from.center(), cc = e.to.center();

            if (cr != pr + 1) {
                Log.warn("[TestTree] Non-adjacent edge @ -> @ is not supported", e.from.unit, e.to.unit);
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
}
