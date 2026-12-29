package diepio.ui.evolution;

import arc.util.Log;
import arc.util.Scaling;
import arc.util.Timer;
import diepio.System;
import diepio.entity.Tank;
import diepio.evolution.EvoLayout;
import diepio.evolution.EvoTree;
import diepio.evolution.EvoTree.Edge;
import diepio.evolution.EvoTree.LinkCell;
import diepio.evolution.EvoTree.Node;
import diepio.ui.MenuAccess;
import diepio.ui.UiWidgets;
import diepio.ui.research.ResearchMenuUI;
import diepio.ui.upgrade.UpgradeMenuUI;
import mindustry.Vars;
import mindustry.gen.Call;
import mindustry.gen.Iconc;
import mindustry.gen.Player;
import mindustry.gen.Unit;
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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static mindustry.ui.builder.UiBuilder.*;

public final class EvolutionMenuUI {

    private static final float SCALE_Y = 1.25f;
    private static final float HALF = 50f;
    private static final float LINK_H = 20f;
    private static final float ICON = 40f;
    private static final float TEXT_H = 16f * SCALE_Y;
    private static final float FRAME_H = (ICON + 14f) * SCALE_Y;
    private static final float SIDE_W = 56f;
    private static final float BUTTON_MARGIN = 8f;
    private static final float PULSE_INTERVAL = 0.45f;
    private static final float PANE_MAX_WIDTH = 2100f;
    private static final float PANE_MAX_HEIGHT = 1100f;
    private static final float PANE_PAD = 500f;

    private static final String C_ACCENT = "ffd37f";
    private static final String C_ACCENT_DIM = "a8834c";
    private static final String C_EXPENSIVE = "e55454";
    private static final String C_CURRENT = "c8c8c8";
    private static final String C_CURRENT_DIM = "8f8f8f";
    private static final String C_LOCKED = "333333";
    private static final String C_LOCKED_ICON = "5a5a5a";
    private static final String C_LINK = "6a6a6a";
    private static final String C_PASSED = "5fd35f";
    private static final String C_PASSED_DIM = "3f8f3f";

    private static final String LINK_REGION = DataImagePacker.serverRegionPrefix + "evo-link-";
    private static final String LINK_PLACEHOLDER = "clear";
    private static final String LINK_TEXTURE = "evo-link-";
    private static final String LINK_RESOURCE = "/upgradetree/links/";
    private static final int LINK_SPRITES = 31;

    private static final int SPRITE_TL = 1, SPRITE_TR = 2, SPRITE_BL = 4, SPRITE_BR = 8, SPRITE_H = 16;

    private static final String ROOT_ID = "evo-root";
    private static final String RESULT_PREFIX = "evo:";
    private static final String NAV_UPGRADES = "nav:upgrades";
    private static final String CLOSE = "close";
    private static final String MISSING_ICON = "units";

    private static final String FX_NODE_PREFIX = "fx-n:";
    private static final String FX_LINK_PREFIX = "fx-l:";

    private static int menuId = -1;
    private static byte[][] linkTextures;
    private static final Map<String, Viewer> viewers = new HashMap<>();
    private static boolean pulseBright = true;

    private EvolutionMenuUI() {}

    public static synchronized void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(EvolutionMenuUI::handle);
        Timer.schedule(EvolutionMenuUI::tick, PULSE_INTERVAL, PULSE_INTERVAL);
    }

    public static void open(Player player) {
        if (!MenuAccess.canUse(player)) return;
        init();

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        View view = viewFor(player, tank);
        UpgradeMenuUI.close(player);
        ResearchMenuUI.close(player);
        sendLinkTextures(player);

        MenuBuilder.of(table().add(
                        pane().id(ROOT_ID).grow().maxWidth(PANE_MAX_WIDTH).maxHeight(PANE_MAX_HEIGHT)
                                .add(paneContent(view))
                ))
                .id(menuId)
                .title("Evolution Menu")
                .hideOnClick(false)
                .fillScreen(true)
                .show(player);
        viewers.put(player.uuid(), new Viewer(player, tank, view));
    }

    public static void close(Player player) {
        if (player == null) return;
        viewers.remove(player.uuid());
        if (menuId != -1 && player.con != null && player.con.isConnected()) {
            Call.hideMenuBuilder(player.con, menuId);
        }
    }

    public static void refresh(Player player) {
        if (player == null || player.con == null || !player.con.isConnected()) return;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) {
            viewers.remove(player.uuid());
            return;
        }

        View view = viewFor(player, tank);
        MenuBuilder.of(table().add(paneContent(view)))
                .id(menuId)
                .update(player, ROOT_ID);
        Viewer viewer = viewers.get(player.uuid());
        if (viewer != null && viewer.player == player) {
            viewer.tank = tank;
            viewer.view = view;
        }
    }

    private static void tick() {
        if (viewers.isEmpty()) return;
        pulseBright = !pulseBright;

        Iterator<Viewer> it = viewers.values().iterator();
        while (it.hasNext()) {
            Viewer viewer = it.next();
            Player player = viewer.player;
            if (player == null || player.con == null || !player.con.isConnected()) {
                it.remove();
                continue;
            }
            if (System.tanks.get(player.uuid()) == null) {
                it.remove();
                continue;
            }

            View view = viewer.view;
            if (view == null || view.layout != EvoTree.evoTree.layout()) {
                refresh(player);
                continue;
            }

            for (FxTarget fx : view.fx) {
                MenuBuilder.of(table().add(fxContent(fx, pulseBright)))
                        .id(menuId)
                        .update(player, fx.id);
            }
        }
    }

    private static NodeBuilder<?> fxContent(FxTarget fx, boolean bright) {
        String color = bright ? fx.brightColor : fx.dimColor;
        return fx.bits != 0
                ? image(LINK_REGION + fx.bits).placeholder(LINK_PLACEHOLDER).color(color).grow()
                : table().background("whiteui").color(color).grow();
    }


    private static synchronized byte[][] linkTextures() {
        if (linkTextures != null) return linkTextures;
        byte[][] result = new byte[LINK_SPRITES + 1][];
        for (int flags = 1; flags <= LINK_SPRITES; flags++) {
            String path = LINK_RESOURCE + LINK_TEXTURE + flags + ".png";
            try (InputStream in = EvolutionMenuUI.class.getResourceAsStream(path)) {
                if (in == null) {
                    Log.err("[EvolutionMenu] Missing resource @", path);
                    continue;
                }
                result[flags] = in.readAllBytes();
            } catch (IOException e) {
                Log.err("[EvolutionMenu] Could not read " + path, e);
            }
        }
        linkTextures = result;
        return linkTextures;
    }

    private static void sendLinkTextures(Player player) {
        if (Vars.netServer == null || player.con == null) return;
        byte[][] data = linkTextures();
        for (int flags = 1; flags <= LINK_SPRITES; flags++) {
            if (data[flags] != null) {
                Vars.netServer.sendTexture(player.con, LINK_TEXTURE + flags, data[flags]);
            }
        }
    }

    private static void handle(Player player, MenuResult result) {
        if (player == null) return;
        if (result.wasCancelled() || result.result == null) {
            viewers.remove(player.uuid());
            return;
        }
        if (!result.result.startsWith(RESULT_PREFIX)) return;

        String action = result.result.substring(RESULT_PREFIX.length());

        if (NAV_UPGRADES.equals(action)) {
            UpgradeMenuUI.open(player);
            return;
        }

        if (CLOSE.equals(action)) {
            close(player);
            return;
        }

        if (!MenuAccess.canUse(player)) return;

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;
        Unit unit = player.unit();

        EvoLayout layout = EvoTree.evoTree.layout();
        Node target = layout.byName.get(action);
        Node current = layout.byUnit.get(unit.type());
        if (current == null || target == null || !EvoTree.canEvolve(current, target, Integer.MAX_VALUE)) {
            refresh(player);
            return;
        }

        int required = EvoTree.requiredLevel(target.depth);
        if (tank.level < required) {
            player.sendMessage("[scarlet]Level " + required + " required to evolve into " + target.unit.name + ".");
            refresh(player);
            return;
        }

        System.evolve(player, target.unit);
        refresh(player);
    }

    private static final class View {
        EvoLayout layout;
        Node currentNode;
        int level;
        boolean pulse;
        final List<FxTarget> fx = new ArrayList<>();
        final Set<Edge> passedEdges = new HashSet<>();
        final Set<Node> passedNodes = new HashSet<>();
    }

    private static final class FxTarget {
        final String id;
        final int bits;
        final String brightColor;
        final String dimColor;

        FxTarget(String id, int bits, String brightColor, String dimColor) {
            this.id = id;
            this.bits = bits;
            this.brightColor = brightColor;
            this.dimColor = dimColor;
        }
    }

    private static final class Viewer {
        final Player player;
        Tank tank;
        View view;

        Viewer(Player player, Tank tank, View view) {
            this.player = player;
            this.tank = tank;
            this.view = view;
        }
    }

    private static View viewFor(Player player, Tank tank) {
        View v = new View();
        v.layout = EvoTree.evoTree.layout();
        v.level = tank.level;
        v.pulse = true;
        Unit unit = player.unit();
        if (unit != null) v.currentNode = v.layout.byUnit.get(unit.type());
        return v;
    }

    private static void collectPassedEdges(View v) {
        v.passedEdges.clear();
        v.passedNodes.clear();
        if (v.layout == null || v.currentNode == null) return;

        Set<Node> ancestors = new HashSet<>();
        Deque<Node> queue = new ArrayDeque<>();
        ancestors.add(v.currentNode);
        queue.add(v.currentNode);
        while (!queue.isEmpty()) {
            Node node = queue.poll();
            for (Node parent : node.parents) {
                if (ancestors.add(parent)) queue.add(parent);
            }
        }

        for (Node node : ancestors) {
            if (node.depth > 0) v.passedNodes.add(node);
        }
        for (Edge edge : v.layout.edges) {
            if (ancestors.contains(edge.from) && ancestors.contains(edge.to)) {
                v.passedEdges.add(edge);
            }
        }
    }

    private static void addFx(View v, FxTarget fx) {
        for (FxTarget existing : v.fx) {
            if (existing.id.equals(fx.id)) return;
        }
        v.fx.add(fx);
    }

    private static NodeBuilder<?> paneContent(View v) {
        return build(v).pad(PANE_PAD);
    }

    private static NodeBuilder<?> build(View v) {
        v.fx.clear();
        collectPassedEdges(v);
        TableBuilder content = table();

        content.add(label("[lightgray]Level: [lime]" + v.level + "[]      "
                + "[lightgray]Evolutions: " + levelsText(v.layout))
                .padBottom(2f)).row();
        content.add(label("[lightgray]Click a [accent]highlighted[] unit to evolve.")
                .padBottom(10f)).row();

        if (v.currentNode == null) {
            content.add(label("[scarlet]Current unit is not part of the evolution tree.")
                    .padBottom(10f)).row();
        }

        if (v.layout.nodes.isEmpty()) {
            content.add(label("[gray]Evolution tree is empty.")
                    .padBottom(10f)).row();
        } else {
            content.add(buildTree(v).align("top").padBottom(10f)).row();
        }

        TableBuilder buttons = table();
        buttons.add(UiWidgets.navButton(Iconc.right, "Upgrades", RESULT_PREFIX + NAV_UPGRADES)
                .width(200f).height(34f)).padRight(8f);
        buttons.add(UiWidgets.navButton(Iconc.exit, "Exit", RESULT_PREFIX + CLOSE)
                .width(160f).height(34f));
        content.add(buttons).row();

        return content;
    }

    private static TableBuilder buildTree(View v) {
        EvoLayout layout = v.layout;
        int cols = layout.rows * 2;
        TableBuilder tree = table().add(defaults().width(HALF));

        for (int depth = 0; depth <= layout.maxDepth; depth++) {
            tree.add(label(sideLabel(depth, v)).labelAlign("left").width(SIDE_W));

            for (int i = 0; i < cols; ) {
                Node node = layout.nodeStartingAt(depth, i);
                if (node != null) {
                    tree.add(nodeCell(node, v).colspan(node.span * 2).width(HALF * node.span * 2));
                    i += node.span * 2;
                    continue;
                }

                NodeBuilder<?> pass = passCell(layout, depth, i, v);
                if (pass != null) {
                    tree.add(pass.fillY());
                    i++;
                    continue;
                }

                int j = i + 1;
                while (j < cols && layout.nodeStartingAt(depth, j) == null
                        && passCell(layout, depth, j, v) == null) {
                    j++;
                }
                tree.add(space().colspan(j - i).width(HALF * (j - i)));
                i = j;
            }
            tree.row();

            if (depth == layout.maxDepth) break;

            LinkCell[] links = depth < layout.links.length ? layout.links[depth] : null;
            tree.add(space().width(SIDE_W).height(LINK_H));
            for (int i = 0; i < cols; ) {
                LinkCell link = links != null && i < links.length ? links[i] : null;
                if (link != null && !link.edgeFlags.isEmpty()) {
                    tree.add(linkCell(toSpriteFlags(link.edgeFlags), v, "r" + depth + ":" + i).height(LINK_H));
                    i++;
                    continue;
                }

                int j = i + 1;
                while (j < cols && (links == null || j >= links.length
                        || links[j] == null || links[j].edgeFlags.isEmpty())) {
                    j++;
                }
                tree.add(space().colspan(j - i).width(HALF * (j - i)).height(LINK_H));
                i = j;
            }
            tree.row();
        }
        return tree;
    }

    private static String levelsText(EvoLayout layout) {
        if (layout.maxDepth <= 0) return "[gray]none";
        StringBuilder text = new StringBuilder();
        for (int depth = 1; depth <= layout.maxDepth; depth++) {
            if (depth > 1) text.append("[] / ");
            text.append("[accent]").append(EvoTree.requiredLevel(depth));
        }
        return text.append("[]").toString();
    }

    private static String sideLabel(int depth, View v) {
        if (depth == 0) return "[gray]Base";
        int required = EvoTree.requiredLevel(depth);
        return (v.level < required ? "[#" + C_EXPENSIVE + "]" : "[lightgray]") + "Lv. " + required;
    }

    private static String unitName(Node node) {
        String localized = node.unit.localizedName;
        return localized != null && !localized.isEmpty() ? localized : node.unit.name;
    }

    private static TableBuilder nodeCell(Node node, View v) {
        boolean current = node == v.currentNode;
        boolean passed = v.passedNodes.contains(node);
        boolean option = v.currentNode != null && v.currentNode.children.contains(node);
        boolean locked = option && v.level < EvoTree.requiredLevel(node.depth);
        boolean available = option && !locked;
        boolean animated = available || current;

        String bright = available ? C_ACCENT : passed ? C_PASSED : C_CURRENT;
        String dim = available ? C_ACCENT_DIM : passed ? C_PASSED_DIM : C_CURRENT_DIM;
        String frame = available ? (v.pulse ? bright : dim)
                : locked ? C_EXPENSIVE
                : current ? (v.pulse ? bright : dim)
                : passed ? C_PASSED
                : C_LOCKED;

        ImageBuilder icon = image("unit-" + node.unit.name + "-ui")
                .placeholder(MISSING_ICON)
                .scaling(Scaling.fit)
                .size(ICON);
        if (!option && !current && !passed) icon.color(C_LOCKED_ICON);

        ButtonTableBuilder button = buttonTable().style("flatt").margin(BUTTON_MARGIN).add(icon);
        if (available) {
            button.clicked(RESULT_PREFIX + node.unit.name);
        } else {
            button.disabled(true);
        }

        NodeBuilder<?> frameContent;
        if (animated) {
            String fxId = FX_NODE_PREFIX + node.unit.name;
            addFx(v, new FxTarget(fxId, 0, bright, dim));

            TableBuilder fxLayer = table().id(fxId)
                    .add(table().background("whiteui").color(frame).grow());
            TableBuilder topLayer = table().margin(3f).add(button);
            frameContent = stack().add(fxLayer).add(topLayer);
        } else {
            frameContent = table().background("whiteui").margin(3f).add(button).color(frame);
        }

        TableBuilder frameWrap = table().height(FRAME_H).align("center");
        frameWrap.add(frameContent);

        String nameColor = current || available || passed ? "[white]" : "[gray]";

        return table()
                .add(label(current ? "[accent]CURRENT" : "").labelAlign("center").height(TEXT_H)).row()
                .add(frameWrap).row()
                .add(label(nameColor + unitName(node)).labelAlign("center").height(TEXT_H));
    }

    private static NodeBuilder<?> passCell(EvoLayout layout, int depth, int halfCol, View v) {
        if (depth < 0 || depth >= layout.passes.length) return null;
        LinkCell[] row = layout.passes[depth];
        if (row == null) return null;

        Map<Edge, Integer> flags = null;
        if (halfCol >= 0 && halfCol < row.length) {
            LinkCell left = row[halfCol];
            if (left != null && !left.edgeFlags.isEmpty()) {
                flags = new LinkedHashMap<>();
                for (Edge edge : left.edgeFlags.keySet()) {
                    flags.merge(edge, SPRITE_TL | SPRITE_BL, (a, b) -> a | b);
                }
            }
        }
        if (halfCol + 1 >= 0 && halfCol + 1 < row.length) {
            LinkCell right = row[halfCol + 1];
            if (right != null && !right.edgeFlags.isEmpty()) {
                if (flags == null) flags = new LinkedHashMap<>();
                for (Edge edge : right.edgeFlags.keySet()) {
                    flags.merge(edge, SPRITE_TR | SPRITE_BR, (a, b) -> a | b);
                }
            }
        }
        if (flags == null) return null;
        return linkCell(flags, v, "p" + depth + ":" + halfCol);
    }

    private static Map<Edge, Integer> toSpriteFlags(Map<Edge, Integer> edgeFlags) {
        Map<Edge, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<Edge, Integer> entry : edgeFlags.entrySet()) {
            result.put(entry.getKey(), transposeFlags(entry.getValue()));
        }
        return result;
    }

    private static int transposeFlags(int flags) {
        int sprite = 0;
        if ((flags & EvoTree.TL) != 0) sprite |= SPRITE_TL;
        if ((flags & EvoTree.TR) != 0) sprite |= SPRITE_BL;
        if ((flags & EvoTree.BL) != 0) sprite |= SPRITE_TR;
        if ((flags & EvoTree.BR) != 0) sprite |= SPRITE_BR;
        if ((flags & EvoTree.V) != 0) sprite |= SPRITE_H;
        return sprite;
    }

    private static final String[] LINK_COLORS = {C_LINK, C_EXPENSIVE, C_ACCENT, C_PASSED};

    private static int edgeRank(Edge edge, View v) {
        if (v.passedEdges.contains(edge)) return 3;
        if (v.currentNode == null || edge.from != v.currentNode) return 0;
        if (v.level < EvoTree.requiredLevel(edge.to.depth)) return 1;
        return 2;
    }

    private static NodeBuilder<?> linkCell(Map<Edge, Integer> edgeFlags, View v, String fxKey) {
        int[] bitsByRank = new int[LINK_COLORS.length];
        for (int bit = SPRITE_TL; bit <= SPRITE_H; bit <<= 1) {
            int rank = -1;
            for (Map.Entry<Edge, Integer> entry : edgeFlags.entrySet()) {
                if ((entry.getValue() & bit) != 0) {
                    rank = Math.max(rank, edgeRank(entry.getKey(), v));
                }
            }
            if (rank >= 0) bitsByRank[rank] |= bit;
        }

        List<NodeBuilder<?>> staticLayers = new ArrayList<>();
        for (int rank = 0; rank < LINK_COLORS.length; rank++) {
            if (rank == 2 || bitsByRank[rank] == 0) continue;
            staticLayers.add(image(LINK_REGION + bitsByRank[rank])
                    .placeholder(LINK_PLACEHOLDER)
                    .color(LINK_COLORS[rank]));
        }

        NodeBuilder<?> availLayer = null;
        if (bitsByRank[2] != 0) {
            String fxId = FX_LINK_PREFIX + fxKey;
            addFx(v, new FxTarget(fxId, bitsByRank[2], C_ACCENT, C_ACCENT_DIM));
            String initial = v.pulse ? C_ACCENT : C_ACCENT_DIM;
            availLayer = table().id(fxId).add(image(LINK_REGION + bitsByRank[2])
                    .placeholder(LINK_PLACEHOLDER)
                    .color(initial)
                    .grow());
        }

        if (staticLayers.isEmpty()) return availLayer != null ? availLayer : space();
        if (availLayer == null && staticLayers.size() == 1) return staticLayers.get(0);

        StackBuilder stack = stack();
        staticLayers.forEach(stack::add);
        if (availLayer != null) stack.add(availLayer);
        return stack;
    }

}
