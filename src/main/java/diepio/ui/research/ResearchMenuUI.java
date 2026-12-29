package diepio.ui.research;

import arc.util.Log;
import arc.util.Scaling;
import arc.util.Timer;
import diepio.System;
import diepio.entity.Tank;
import diepio.research.ResearchLayout;
import diepio.research.ResearchManager;
import diepio.research.ResearchNode;
import diepio.research.ResearchRequirement;
import diepio.research.ResearchTree;
import diepio.ui.MenuAccess;
import diepio.ui.UiWidgets;
import diepio.ui.evolution.EvolutionMenuUI;
import diepio.ui.profile.ProfileMenuUI;
import diepio.ui.upgrade.UpgradeMenuUI;
import mindustry.Vars;
import mindustry.gen.Call;
import mindustry.gen.Iconc;
import mindustry.gen.Player;
import mindustry.gen.Sounds;
import mindustry.mod.DataImagePacker;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;
import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.PaneBuilder;
import mindustry.ui.builder.UiBuilder.StackBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static mindustry.ui.builder.UiBuilder.*;

public final class ResearchMenuUI {

    private static final float SCALE_Y = 1.25f;
    private static final float HALF = 70f;
    private static final float NODE_CELL_WIDTH = HALF * 2f;
    private static final float LINK_H = 20f;
    private static final float ICON = 40f;
    private static final float FRAME_H = (ICON + 14f) * SCALE_Y;
    private static final float BUTTON_MARGIN = 8f;
    private static final float PULSE_INTERVAL = 0.45f;
    private static final int GRID_COLS = 20;
    private static final int TREE_COLS = 13;
    private static final int DETAIL_COLS = GRID_COLS - TREE_COLS;
    private static final float GRID_MIN_CELL = 60f;
    private static final float CONTENT_PAD = 16f;
    private static final float DETAIL_BORDER = 3f;
    private static final float DETAIL_PANEL_PAD = 12f;
    private static final float DETAIL_CONTENT_WIDTH = 360f;
    private static final float DETAIL_ICON_H = 42f;
    private static final float DETAIL_BUTTON_H = 32f;
    private static final float REQUIREMENT_ICON = 24f;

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
    private static final String C_PANEL_BG = "0d0d0d";
    private static final String C_PANEL_BORDER = "5a5a5a";
    private static final String C_TEXT = "c8c8c8";

    private static final String LINK_REGION = DataImagePacker.serverRegionPrefix + "evo-link-";
    private static final String LINK_PLACEHOLDER = "clear";
    private static final String LINK_TEXTURE = "evo-link-";
    private static final String LINK_RESOURCE = "/upgradetree/links/";
    private static final int LINK_SPRITES = 31;

    private static final int SPRITE_TL = 1, SPRITE_TR = 2, SPRITE_BL = 4, SPRITE_BR = 8, SPRITE_H = 16;

    private static final String ROOT_ID = "research-root";
    private static final String RESULT_PREFIX = "research:";
    private static final String NAV_PROFILE = "nav:profile";
    private static final String SELECT_PREFIX = "select:";
    private static final String UNLOCK_PREFIX = "unlock:";
    private static final String CLOSE = "close";

    private static final String FX_NODE_PREFIX = "fx-n:";
    private static final String FX_LINK_PREFIX = "fx-l:";

    private static int menuId = -1;
    private static byte[][] linkTextures;
    private static final Map<String, Viewer> viewers = new HashMap<>();
    private static boolean pulseBright = true;

    private ResearchMenuUI() {}

    public static synchronized void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(ResearchMenuUI::handle);
        Timer.schedule(ResearchMenuUI::tick, PULSE_INTERVAL, PULSE_INTERVAL);
    }

    public static void open(Player player) {
        if (!MenuAccess.canUse(player)) return;
        init();

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        View view = viewFor(player, tank);
        ProfileMenuUI.close(player);
        EvolutionMenuUI.close(player);
        UpgradeMenuUI.close(player);
        sendLinkTextures(player);

        MenuBuilder.of(table().add(build(view).id(ROOT_ID).grow()))
                .id(menuId)
                .title("Research")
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
        if (player == null) return;
        Viewer existing = viewers.get(player.uuid());
        String selected = existing != null && existing.view != null ? existing.view.selectedId : null;
        refresh(player, selected);
    }

    private static void refresh(Player player, String selectedId) {
        if (player == null || player.con == null || !player.con.isConnected()) return;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) {
            viewers.remove(player.uuid());
            return;
        }

        View view = viewFor(player, tank);
        view.selectedId = selectedId;
        MenuBuilder.of(build(view))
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
            if (view == null || view.layout != ResearchTree.tree.layout()) {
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
            try (InputStream in = ResearchMenuUI.class.getResourceAsStream(path)) {
                if (in == null) {
                    Log.err("[ResearchMenu] Missing resource @", path);
                    continue;
                }
                result[flags] = in.readAllBytes();
            } catch (IOException e) {
                Log.err("[ResearchMenu] Could not read " + path, e);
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

        if (CLOSE.equals(action)) {
            close(player);
            return;
        }

        if (NAV_PROFILE.equals(action)) {
            ProfileMenuUI.open(player);
            return;
        }

        if (!MenuAccess.canUse(player)) return;

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        if (action.startsWith(SELECT_PREFIX)) {
            String id = action.substring(SELECT_PREFIX.length());
            if (ResearchTree.tree.get(id) != null) refresh(player, id);
            return;
        }

        if (action.startsWith(UNLOCK_PREFIX)) {
            String id = action.substring(UNLOCK_PREFIX.length());
            ResearchNode node = ResearchTree.tree.get(id);
            if (node == null) return;
            if (!ResearchManager.unlock(player, tank, node)) {
                if (!tank.hasResearch(node.id)) {
                    player.sendMessage("[scarlet]Cannot research " + node.title + ".");
                }
                refresh(player, node.id);
                return;
            }

            if (player.con != null) {
                Call.sound(player.con, Sounds.uiUnlock, 1f, 1f, 0f);
            }
            player.sendMessage("[lime]Researched:[] " + node.title);
            refresh(player, node.id);
        }
    }

    private static final class View {
        ResearchLayout layout;
        Tank tank;
        String selectedId;
        boolean pulse;
        final List<FxTarget> fx = new ArrayList<>();
        final Set<ResearchTree.Edge> passedEdges = new HashSet<>();
        final Set<ResearchNode> passedNodes = new HashSet<>();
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
        v.layout = ResearchTree.tree.layout();
        v.tank = tank;
        v.pulse = true;
        return v;
    }

    private static void collectPassed(View v) {
        v.passedEdges.clear();
        v.passedNodes.clear();
        if (v.layout == null || v.tank == null) return;

        for (ResearchNode node : v.layout.nodes) {
            if (v.tank.hasResearch(node.id)) v.passedNodes.add(node);
        }
        for (ResearchTree.Edge edge : v.layout.edges) {
            if (v.passedNodes.contains(edge.from) && v.passedNodes.contains(edge.to)) {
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

    private static NodeBuilder<?> build(View v) {
        v.fx.clear();
        collectPassed(v);

        TableBuilder root = table();
        float grid = gridCell(v.layout);
        for (int i = 0; i < GRID_COLS; i++) {
            root.add(space().minWidth(grid).expandX());
        }
        root.row();

        PaneBuilder treePane = pane().add(leftPanel(v).pad(CONTENT_PAD).grow());
        root.add(treePane.colspan(TREE_COLS).fill().expandY());
        root.add(detailWindow(v).colspan(DETAIL_COLS).fill());
        return root;
    }

    private static float gridCell(ResearchLayout layout) {
        float treeWidth = layout.nodes.isEmpty() ? 0f : layout.rows * 2f * HALF;
        return Math.max(GRID_MIN_CELL, (treeWidth + CONTENT_PAD * 2f) / TREE_COLS);
    }

    private static TableBuilder leftPanel(View v) {
        TableBuilder content = table().align("top");

        content.add(label("[lightgray]Researched: " + v.passedNodes.size() + "/" + v.layout.nodes.size())
                .padBottom(2f)).row();
        content.add(label("[lightgray]Click a research to view its details and requirements.")
                .padBottom(10f)).row();

        if (v.layout.nodes.isEmpty()) {
            content.add(label("[gray]Research tree is empty.")
                    .padBottom(10f)).row();
        } else {
            content.add(buildTree(v).align("top").padBottom(10f)).row();
        }

        TableBuilder buttons = table();
        buttons.add(UiWidgets.navButton(Iconc.left, "Profile", RESULT_PREFIX + NAV_PROFILE)
                .width(200f).height(34f)).padRight(8f);
        buttons.add(UiWidgets.navButton(Iconc.exit, "Exit", RESULT_PREFIX + CLOSE)
                .width(160f).height(34f));
        content.add(buttons).row();

        return content;
    }

    private static NodeBuilder<?> detailWindow(View v) {
        ResearchNode node = selectedNode(v);
        if (node == null) return space();

        String border = statusColor(node, v);
        TableBuilder rows = table();
        rows.add(space().grow().uniformY()).row();
        rows.add(detailHalf(detailTop(node, v), border, true).grow().uniformY()).row();
        rows.add(detailHalf(detailBottom(node, v), border, false).grow().uniformY()).row();
        rows.add(space().grow().uniformY());
        return rows;
    }

    private static TableBuilder detailHalf(TableBuilder content, String border, boolean top) {
        TableBuilder inner = table().background("whiteui").color(C_PANEL_BG).margin(DETAIL_PANEL_PAD);
        inner.add(pane().add(content.grow()).grow());

        TableBuilder outer = table().background("whiteui").color(border);
        if (top) {
            outer.add(inner.padTop(DETAIL_BORDER).padLeft(DETAIL_BORDER).padRight(DETAIL_BORDER)
                    .padBottom(0f).grow());
        } else {
            outer.add(inner.padTop(0f).padLeft(DETAIL_BORDER).padRight(DETAIL_BORDER)
                    .padBottom(DETAIL_BORDER).grow());
        }
        return outer;
    }

    private static TableBuilder detailTop(ResearchNode node, View v) {
        String color = statusColor(node, v);
        TableBuilder content = table().align("top");

        content.add(nodeIcon(node, color, DETAIL_ICON_H).height(DETAIL_ICON_H)).row();
        content.add(label("[white]" + node.title).labelAlign("center")
                .wrap().width(DETAIL_CONTENT_WIDTH).padTop(2f)).row();
        content.add(table().background("whiteui").color(C_PANEL_BORDER).height(1f)
                .growX().padTop(8f).padBottom(8f)).row();

        boolean hasDescription = node.description != null && !node.description.isBlank();
        String description = hasDescription ? node.description : "No description.";
        String descriptionColor = hasDescription ? C_TEXT : C_LOCKED_ICON;
        content.add(label("[#" + descriptionColor + "]" + description)
                .wrap().width(DETAIL_CONTENT_WIDTH).labelAlign("left").padBottom(6f)).row();

        return content;
    }

    private static TableBuilder detailBottom(ResearchNode node, View v) {
        boolean researched = v.tank.hasResearch(node.id);
        boolean canUnlock = ResearchManager.canUnlock(v.tank, node);
        TableBuilder content = table().align("topLeft");

        content.add(label("[accent]Requirements").labelAlign("left").align("left")
                .padLeft(8f).padBottom(4f)).row();

        for (ResearchNode parent : node.parents) {
            boolean met = v.tank.hasResearch(parent.id);
            appendRequirement(content, met, "Research: " + parent.title);
        }

        for (ResearchRequirement cost : node.costs) {
            if (cost == null) continue;
            boolean met = researched || cost.isMet(v.tank);
            String icon = ItemIconResolver.region(cost.itemId());
            if (icon != null) {
                appendItemRequirement(content, met, icon, cost.value(v.tank));
            } else {
                String text = cost.describe(v.tank);
                appendRequirement(content, met, text == null ? "" : text);
            }
        }

        for (ResearchRequirement requirement : node.requirements) {
            if (requirement == null) continue;
            boolean met = researched || requirement.isMet(v.tank);
            String icon = ItemIconResolver.region(requirement.itemId());
            if (icon != null) {
                appendItemRequirement(content, met, icon, requirement.value(v.tank));
            } else {
                String text = requirement.describe(v.tank);
                appendRequirement(content, met, text == null ? "" : text);
            }
        }

        content.add(space().height(8f)).row();

        if (researched) {
            content.add(detailButton("Researched", C_PASSED, null).growX().height(DETAIL_BUTTON_H)).row();
        } else if (canUnlock) {
            content.add(UiWidgets.navButton(Iconc.ok, "Research", RESULT_PREFIX + UNLOCK_PREFIX + node.id)
                    .growX().height(DETAIL_BUTTON_H)).row();
        } else {
            content.add(detailButton("Requirements not met", C_EXPENSIVE, null)
                    .growX().height(DETAIL_BUTTON_H)).row();
        }

        return content;
    }

    private static TableBuilder buildTree(View v) {
        ResearchLayout layout = v.layout;
        int cols = layout.rows * 2;
        TableBuilder tree = table().add(defaults().width(HALF));

        for (int depth = 0; depth <= layout.maxDepth; depth++) {
            for (int i = 0; i < cols; ) {
                ResearchNode node = layout.nodeStartingAt(depth, i);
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

            ResearchTree.LinkCell[] links = depth < layout.links.length ? layout.links[depth] : null;
            for (int i = 0; i < cols; ) {
                ResearchTree.LinkCell link = links != null && i < links.length ? links[i] : null;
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

    private static boolean parentsResearched(ResearchNode node, Tank tank) {
        for (ResearchNode parent : node.parents) {
            if (!tank.hasResearch(parent.id)) return false;
        }
        return true;
    }

    private static TableBuilder nodeCell(ResearchNode node, View v) {
        boolean researched = v.tank.hasResearch(node.id);
        boolean available = !researched && parentsResearched(node, v.tank);
        boolean canUnlock = available && ResearchManager.canUnlock(v.tank, node);
        boolean animated = canUnlock;
        boolean selected = node.id.equals(v.selectedId);

        String bright = researched ? C_PASSED : canUnlock ? C_ACCENT : available ? C_EXPENSIVE : C_CURRENT;
        String dim = researched ? C_PASSED_DIM : canUnlock ? C_ACCENT_DIM : available ? C_EXPENSIVE : C_CURRENT_DIM;
        String frame = researched ? C_PASSED
                : animated ? (v.pulse ? bright : dim)
                : available ? C_EXPENSIVE
                : C_LOCKED;
        String iconColor = researched || available ? bright : C_LOCKED_ICON;

        ButtonTableBuilder button = buttonTable().style("flatt").margin(BUTTON_MARGIN)
                .add(nodeIcon(node, iconColor, ICON - 12f).growX().growY());
        button.clicked(RESULT_PREFIX + SELECT_PREFIX + node.id);

        NodeBuilder<?> frameContent;
        if (animated) {
            String fxId = FX_NODE_PREFIX + node.id;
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

        String nameColor = selected ? "[#" + C_ACCENT + "]" : researched || available ? "[white]" : "[gray]";

        return table()
                .add(frameWrap).row()
                .add(label(nameColor + node.title).labelAlign("center").wrap().width(NODE_CELL_WIDTH));
    }

    private static NodeBuilder<?> nodeIcon(ResearchNode node, String color, float size) {
        String region = ItemIconResolver.region(node.iconItemId);
        if (region != null) {
            NodeBuilder<?> icon = image(region).placeholder(LINK_PLACEHOLDER).scaling(Scaling.fit).size(size);
            if (C_LOCKED.equals(color) || C_LOCKED_ICON.equals(color)) icon.color(C_LOCKED_ICON);
            return icon;
        }
        return label("[#" + color + "]" + node.icon).labelAlign("center");
    }

    private static ResearchNode selectedNode(View v) {
        if (v == null || v.layout == null || v.selectedId == null) return null;
        return v.layout.byId.get(v.selectedId);
    }

    private static String statusColor(ResearchNode node, View v) {
        if (v.tank.hasResearch(node.id)) return C_PASSED;
        if (!parentsResearched(node, v.tank)) return C_LOCKED;
        return ResearchManager.canUnlock(v.tank, node) ? C_ACCENT : C_EXPENSIVE;
    }

    private static void appendRequirement(TableBuilder content, boolean met, String text) {
        String color = met ? C_PASSED : C_EXPENSIVE;
        String mark = met ? "+ " : "- ";
        content.add(label("[#" + color + "]" + mark + text)
                .wrap().width(DETAIL_CONTENT_WIDTH).labelAlign("left").align("left")
                .padBottom(2f)).row();
    }

    private static void appendItemRequirement(TableBuilder content, boolean met, String icon, String text) {
        String color = met ? C_PASSED : C_EXPENSIVE;
        String mark = met ? "+" : "-";
        TableBuilder row = table().align("left");
        row.add(label("[#" + color + "]" + mark).labelAlign("left"));
        row.add(image(icon).placeholder(LINK_PLACEHOLDER).scaling(Scaling.fit)
                .size(REQUIREMENT_ICON).padLeft(4f).padRight(6f));
        row.add(label("[#" + color + "]" + (text == null ? "" : text)).labelAlign("left"));
        // Fill the whole detail column so the table content is placed at its left edge
        // instead of being centered in the parent cell.
        content.add(row.growX().padBottom(2f)).row();
    }

    private static TableBuilder detailButton(String text, String color, String result) {
        ButtonTableBuilder button = buttonTable().style("flatt").margin(0f)
                .add(label("[#" + color + "]" + text).labelAlign("center").growX().growY());
        if (result != null) {
            button.clicked(result);
        } else {
            button.disabled(true);
        }

        TableBuilder inner = table().background("whiteui").color(C_PANEL_BG).margin(3f);
        inner.add(button.growX().growY());
        TableBuilder outer = table().background("whiteui").color(C_PANEL_BORDER);
        outer.add(inner.growX().growY());
        return outer;
    }

    private static NodeBuilder<?> passCell(ResearchLayout layout, int depth, int halfCol, View v) {
        if (depth < 0 || depth >= layout.passes.length) return null;
        ResearchTree.LinkCell[] row = layout.passes[depth];
        if (row == null) return null;

        Map<ResearchTree.Edge, Integer> flags = null;
        if (halfCol >= 0 && halfCol < row.length) {
            ResearchTree.LinkCell left = row[halfCol];
            if (left != null && !left.edgeFlags.isEmpty()) {
                flags = new LinkedHashMap<>();
                for (ResearchTree.Edge edge : left.edgeFlags.keySet()) {
                    flags.merge(edge, SPRITE_TL | SPRITE_BL, (a, b) -> a | b);
                }
            }
        }
        if (halfCol + 1 >= 0 && halfCol + 1 < row.length) {
            ResearchTree.LinkCell right = row[halfCol + 1];
            if (right != null && !right.edgeFlags.isEmpty()) {
                if (flags == null) flags = new LinkedHashMap<>();
                for (ResearchTree.Edge edge : right.edgeFlags.keySet()) {
                    flags.merge(edge, SPRITE_TR | SPRITE_BR, (a, b) -> a | b);
                }
            }
        }
        if (flags == null) return null;
        return linkCell(flags, v, "p" + depth + ":" + halfCol);
    }

    private static Map<ResearchTree.Edge, Integer> toSpriteFlags(Map<ResearchTree.Edge, Integer> edgeFlags) {
        Map<ResearchTree.Edge, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<ResearchTree.Edge, Integer> entry : edgeFlags.entrySet()) {
            result.put(entry.getKey(), transposeFlags(entry.getValue()));
        }
        return result;
    }

    private static int transposeFlags(int flags) {
        int sprite = 0;
        if ((flags & ResearchTree.TL) != 0) sprite |= SPRITE_TL;
        if ((flags & ResearchTree.TR) != 0) sprite |= SPRITE_BL;
        if ((flags & ResearchTree.BL) != 0) sprite |= SPRITE_TR;
        if ((flags & ResearchTree.BR) != 0) sprite |= SPRITE_BR;
        if ((flags & ResearchTree.V) != 0) sprite |= SPRITE_H;
        return sprite;
    }

    private static final String[] LINK_COLORS = {C_LINK, C_EXPENSIVE, C_ACCENT, C_PASSED};

    private static int edgeRank(ResearchTree.Edge edge, View v) {
        if (v.passedEdges.contains(edge)) return 3;
        if (!v.tank.hasResearch(edge.from.id)) return 0;
        if (v.tank.hasResearch(edge.to.id)) return 3;
        if (!parentsResearched(edge.to, v.tank)) return 0;
        return ResearchManager.canUnlock(v.tank, edge.to) ? 2 : 1;
    }

    private static NodeBuilder<?> linkCell(Map<ResearchTree.Edge, Integer> edgeFlags, View v, String fxKey) {
        int[] bitsByRank = new int[LINK_COLORS.length];
        for (int bit = SPRITE_TL; bit <= SPRITE_H; bit <<= 1) {
            int rank = -1;
            for (Map.Entry<ResearchTree.Edge, Integer> entry : edgeFlags.entrySet()) {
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
