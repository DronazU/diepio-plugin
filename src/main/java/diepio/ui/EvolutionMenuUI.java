package diepio.ui;

import arc.util.Scaling;
import diepio.EvoTree;
import diepio.EvoTree.Edge;
import diepio.EvoTree.Layout;
import diepio.EvoTree.LinkCell;
import diepio.EvoTree.Node;
import diepio.System;
import diepio.Tank;
import mindustry.content.Fx;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.type.UnitType;
import mindustry.ui.Menus;
import mindustry.ui.builder.MenuBuilder;
import mindustry.ui.builder.MenuResult;
import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.ImageBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;


import static mindustry.ui.builder.UiBuilder.*;

/**
 * Horizontal (left-to-right) evolution tree menu, opened with /e.
 *
 * <p>Style follows {@link UpgradeMenuUI}: dark cards, thin borders and accent highlights.
 * Available evolutions of the current unit are highlighted brighter and pulse slightly.
 * Clicking an available unit evolves the player into it immediately.
 *
 * <p>Connectors are drawn with the vanilla {@code whiteui} sprite (no custom textures
 * or client mods), and the whole tree lives in a {@code ScrollPane} so it can be
 * dragged with the mouse and scrolled with the wheel.
 */
public final class EvolutionMenuUI {

    // layout, in UI units
    private static final float HALF = 40f;          // half of a leaf row
    private static final float LINK_W = 16f;        // connector column width
    private static final float NODE_COL_W = 96f;    // width of one unit column
    private static final float ICON = 40f;
    private static final float TEXT_H = 16f;
    private static final float HEADER_H = 20f;
    private static final float LINK_THICK = 2f;     // thickness of one side of a connector line
    private static final float LINK_VERT_W = 4f;    // thickness of the vertical connector bar

    // colours (hex, no #), same palette as UpgradeMenuUI
    private static final String C_CARD_BG = "0d0d0d";
    private static final String C_CARD_BORDER = "5a5a5a";
    private static final String C_HEADER_BG = "2d3a24";
    private static final String C_BTN_BG = "1c1c1c";
    private static final String C_ACCENT = "ffd37f";
    private static final String C_CURRENT = "e6e6e6";
    private static final String C_LEVEL_LOCKED = "5a2f2f";
    private static final String C_LOCKED = "333333";
    private static final String C_LOCKED_ICON = "666666";
    private static final String C_CURRENT_ICON = "f0f0f0";
    private static final String C_AVAILABLE_ICON = "ffffff";
    private static final String C_LINK = "5f5f5f";
    private static final String C_LINK_LOCKED = "7a4444";

    private static final String ROOT_ID = "evo-root";
    private static final String RESULT_PREFIX = "evo:";
    private static final String NAV_UPGRADES = "nav:upgrades";
    private static final String MISSING_ICON = "units";

    private static int menuId = -1;

    private EvolutionMenuUI() {}

    public static synchronized void init() {
        if (menuId != -1) return;
        menuId = Menus.registerMenuBuilder(EvolutionMenuUI::handle);
    }

    public static void open(Player player) {
        if (player == null || player.con == null) return;
        init();

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        UpgradeMenuUI.close(player);

        MenuBuilder.of(table().add(pane().id(ROOT_ID).grow().add(build(viewFor(player, tank)))))
                .id(menuId)
                .title("Древо эволюции")
                .hideOnClick(false)
                .show(player);
    }

    /** Hides the evolution menu for this player. */
    public static void close(Player player) {
        if (player == null) return;
        if (menuId != -1 && player.con != null && player.con.isConnected()) {
            Call.hideMenuBuilder(player.con, menuId);
        }
    }

    public static void refresh(Player player) {
        if (player == null || player.con == null || !player.con.isConnected()) return;
        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;
        sendRefresh(player, tank);
    }

    private static void sendRefresh(Player player, Tank tank) {
        MenuBuilder.of(table().add(pane().id(ROOT_ID).grow().add(build(viewFor(player, tank)))))
                .id(menuId)
                .update(player, ROOT_ID);
    }

    // ------------------------------------------------------------------ server side

    private static void handle(Player player, MenuResult result) {
        if (player == null) return;
        if (result.wasCancelled()) return;
        if (result.result == null || !result.result.startsWith(RESULT_PREFIX)) return;

        String action = result.result.substring(RESULT_PREFIX.length());

        if (NAV_UPGRADES.equals(action)) {
            UpgradeMenuUI.open(player);
            return;
        }

        if (player.con == null || !player.con.isConnected()) return;

        Tank tank = System.tanks.get(player.uuid());
        Unit unit = player.unit();
        if (tank == null || unit == null || unit.dead()) return;

        Layout layout = EvoTree.evoTree.layout();
        Node target = layout.byName.get(action);
        Node current = layout.byUnit.get(unit.type());
        if (!EvoTree.canEvolve(current, target, Integer.MAX_VALUE)) {
            refresh(player);
            return;
        }

        int required = EvoTree.requiredLevel(target.depth);
        if (tank.level < required) {
            player.sendMessage("[scarlet]Нужен " + required + " уровень для эволюции в " + target.unit.name + ".");
            refresh(player);
            return;
        }

        evolve(player, target.unit);
        refresh(player);
    }

    private static void evolve(Player player, UnitType targetType) {
        Unit old = player.unit();
        if (old == null || targetType == null) return;

        Team team = old.team();
        float x = old.x;
        float y = old.y;
        float rotation = old.rotation;

        Unit next = targetType.create(team);
        if (next == null) return;

        next.set(x, y);
        next.rotation(rotation);
        next.team(team);
        next.add();
        next.controller(player);
        player.unit(next);
        player.team(team);
        old.kill();
        Call.effect(player.con, Fx.spawn, x, y, 0f, team.color);
    }

    // ------------------------------------------------------------------ view

    private static final class View {
        Layout layout;
        Node currentNode;
        int level;
    }

    private static View viewFor(Player player, Tank tank) {
        View v = new View();
        v.layout = EvoTree.evoTree.layout();
        v.level = tank.level;
        Unit unit = player.unit();
        if (unit != null) v.currentNode = v.layout.byUnit.get(unit.type());
        return v;
    }

    private static NodeBuilder<?> build(View v) {
        TableBuilder content = table();

        content.add(label("[white]Уровень: [accent]" + v.level + "    "
                + "[gray]Эволюции: [accent]15[] / [accent]30[] / [accent]45")
                .labelAlign("left").growX().padBottom(3f)).row();
        content.add(label("[gray]Нажмите на подсвеченного юнита для эволюции.")
                .labelAlign("left").growX().padBottom(3f)).row();
        content.add(label("[gray]Перетаскивайте мышью, колесо — прокрутка.")
                .labelAlign("left").growX().padBottom(8f)).row();
        if (v.currentNode == null) {
            content.add(label("[scarlet]Текущий юнит не участвует в древе эволюции.")
                    .labelAlign("left").growX().padBottom(8f)).row();
        }
        if (v.layout.nodes.isEmpty()) {
            content.add(label("[gray]Древо эволюции пусто.")
                    .labelAlign("left").growX().padBottom(8f)).row();
        } else {
            content.add(buildTree(v).padBottom(10f)).row();
        }
        content.add(navButton("Улучшения", RESULT_PREFIX + NAV_UPGRADES).width(200f).height(34f)).row();

        return table().add(card("Эволюции", C_HEADER_BG, content).growX());
    }

    private static NodeBuilder<?> buildTree(View v) {
        Layout layout = v.layout;
        TableBuilder trees = table();

        for (int depth = 0; depth <= layout.maxDepth; depth++) {
            trees.add(buildNodeColumn(depth, v).align("top"));
            if (depth < layout.maxDepth) {
                trees.add(buildLinkColumn(depth, v).align("top"));
            }
        }
        return trees;
    }

    private static NodeBuilder<?> buildNodeColumn(int depth, View v) {
        Layout layout = v.layout;
        TableBuilder col = table();

        String header = depth == 0 ? "База" : "Ур. " + EvoTree.requiredLevel(depth);
        col.add(label(header).color("bfbfbfff").labelAlign("center")
                .width(NODE_COL_W).height(HEADER_H)).row();

        int halfRows = layout.rows * 2;
        int i = 0;
        while (i < halfRows) {
            Node node = layout.nodeStartingAt(depth, i);
            if (node != null) {
                col.add(nodeCell(node, v)
                        .width(NODE_COL_W)
                        .height(2f * HALF * node.span)).row();
                i += 2 * node.span;
            } else {
                col.add(gapCell(depth, i, v)
                        .width(NODE_COL_W)
                        .height(HALF)).row();
                i++;
            }
        }
        return col;
    }

    private static NodeBuilder<?> buildLinkColumn(int depth, View v) {
        Layout layout = v.layout;
        TableBuilder col = table();

        col.add(space().width(LINK_W).height(HEADER_H)).row();

        int halfRows = layout.rows * 2;
        for (int i = 0; i < halfRows; i++) {
            LinkCell cell = layout.links[depth][i];
            if (cell != null && !cell.edgeFlags.isEmpty()) {
                col.add(linkCell(cell, v).width(LINK_W).height(HALF)).row();
            } else {
                col.add(space().width(LINK_W).height(HALF)).row();
            }
        }
        return col;
    }

    private static NodeBuilder<?> nodeCell(Node node, View v) {
        boolean current = node == v.currentNode;
        boolean option = v.currentNode != null && v.currentNode.children.contains(node);
        boolean levelLocked = option && v.level < EvoTree.requiredLevel(node.depth);
        boolean available = option && !levelLocked;

        String frame;
        if (available) {
            frame = C_ACCENT;
        } else if (current) {
            frame = C_CURRENT;
        } else if (levelLocked) {
            frame = C_LEVEL_LOCKED;
        } else {
            frame = C_LOCKED;
        }

        ImageBuilder icon = image("unit-" + node.unit.name + "-ui")
                .placeholder(MISSING_ICON)
                .scaling(Scaling.fit)
                .size(ICON);
        if (available) {
            icon.color(C_AVAILABLE_ICON);
        } else if (current) {
            icon.color(C_CURRENT_ICON);
        } else {
            icon.color(C_LOCKED_ICON);
        }

        ButtonTableBuilder button = buttonTable().style("flatt").margin(4f).add(icon);
        if (available) {
            button.clicked(RESULT_PREFIX + node.unit.name);
        } else {
            button.disabled(true);
        }

        String nameColor = current ? "[gold]"
                : available ? "[white]"
                : levelLocked ? "[#c9a0a0]"
                : "[gray]";

        TableBuilder frameTable = table().background("whiteui").margin(3f).color(frame);
        frameTable.add(button);

        TableBuilder cell = table();
        cell.add(label(nameColor + node.unit.name).labelAlign("center")
                .width(NODE_COL_W - 8f).height(TEXT_H)).row();
        cell.add(frameTable).row();
        return cell;
    }

    /** Empty half-row inside a node column, optionally drawing pass-through lines on its edges. */
    private static NodeBuilder<?> gapCell(int depth, int halfRow, View v) {
        LinkCell passTop = depth < v.layout.passes.length ? v.layout.passes[depth][halfRow] : null;
        LinkCell passBottom = depth < v.layout.passes.length ? v.layout.passes[depth][halfRow + 1] : null;

        int topRank = bestRank(passTop, v);
        int bottomRank = bestRank(passBottom, v);

        if (topRank < 0 && bottomRank < 0) {
            return space();
        }

        TableBuilder gap = table();
        if (topRank >= 0) {
            gap.add(image("whiteui").color(linkColor(topRank)).growX().height(LINK_THICK)).row();
        } else {
            gap.add(space().growX().height(LINK_THICK)).row();
        }
        gap.add(space().growX().height(HALF - LINK_THICK * 2f)).row();
        if (bottomRank >= 0) {
            gap.add(image("whiteui").color(linkColor(bottomRank)).growX().height(LINK_THICK)).row();
        } else {
            gap.add(space().growX().height(LINK_THICK)).row();
        }
        return gap;
    }

    // ------------------------------------------------------------------ connector rendering

    /** 0 idle, 1 level-locked child of the current unit, 2 available evolution of the current unit. */
    private static int edgeRank(Edge edge, View v) {
        if (v.currentNode == null || edge.from != v.currentNode) return 0;
        int required = EvoTree.requiredLevel(edge.to.depth);
        if (v.level < required) return 1;
        return 2;
    }

    private static int bestRank(LinkCell cell, View v) {
        if (cell == null || cell.edgeFlags.isEmpty()) return -1;
        int rank = -1;
        for (Edge edge : cell.edgeFlags.keySet()) {
            rank = Math.max(rank, edgeRank(edge, v));
        }
        return rank;
    }

    private static int bitRank(LinkCell cell, int bit, View v) {
        int rank = -1;
        for (var entry : cell.edgeFlags.entrySet()) {
            if ((entry.getValue() & bit) != 0) {
                rank = Math.max(rank, edgeRank(entry.getKey(), v));
            }
        }
        return rank;
    }

    private static String linkColor(int rank) {
        return switch (rank) {
            case 2 -> C_ACCENT;
            case 1 -> C_LINK_LOCKED;
            default -> C_LINK;
        };
    }

    /**
     * One connector cell (16x40 UI), drawn from vanilla {@code whiteui} bars.
     *
     * <p>Bits {@link EvoTree#TL}/{@link EvoTree#TR}/{@link EvoTree#BL}/{@link EvoTree#BR}
     * are 8 UI wide horizontal stubs on the top/bottom edges (2 UI thick each side, so
     * two neighbouring cells form a 4 UI line across the boundary). {@link EvoTree#V}
     * is a 4 UI wide vertical bar centred in the cell and spanning its full height.
     */
    private static NodeBuilder<?> linkCell(LinkCell cell, View v) {
        int topLeft = bitRank(cell, EvoTree.TL, v);
        int topRight = bitRank(cell, EvoTree.TR, v);
        int bottomLeft = bitRank(cell, EvoTree.BL, v);
        int bottomRight = bitRank(cell, EvoTree.BR, v);
        int vertical = bitRank(cell, EvoTree.V, v);

        TableBuilder t = table();

        addEdgeBar(t, Math.max(topLeft, topRight), topLeft >= 0, topRight >= 0);
        t.row();

        if (vertical >= 0) {
            t.add(image("whiteui").color(linkColor(vertical)).width(LINK_VERT_W)
                    .height(HALF - LINK_THICK * 2f).padLeft(6f).padRight(6f));
        } else {
            t.add(space().width(LINK_VERT_W).height(HALF - LINK_THICK * 2f)
                    .padLeft(6f).padRight(6f));
        }
        t.row();

        addEdgeBar(t, Math.max(bottomLeft, bottomRight), bottomLeft >= 0, bottomRight >= 0);
        return t;
    }

    /**
     * Horizontal 2 UI thick bar along one boundary of a connector cell. A bar needed by
     * only one half of the cell is drawn 8 UI wide and padded to the cell's 16 UI width,
     * so every link cell still serializes to the same tiny shape.
     */
    private static void addEdgeBar(TableBuilder t, int rank, boolean left, boolean right) {
        if (rank < 0) {
            t.add(space().width(LINK_W).height(LINK_THICK));
            return;
        }
        float width = left && right ? LINK_W : LINK_W / 2f;
        ImageBuilder bar = image("whiteui").color(linkColor(rank)).width(width).height(LINK_THICK);
        if (left && !right) {
            bar.padRight(LINK_W / 2f);
        } else if (right && !left) {
            bar.padLeft(LINK_W / 2f);
        }
        t.add(bar);
    }

    // ------------------------------------------------------------------ styling helpers

    private static TableBuilder card(String title, String headerBg, TableBuilder body) {
        TableBuilder inner = table().background("whiteui").color(C_CARD_BG);

        TableBuilder head = table().background("whiteui").color(headerBg);
        head.add(label("[#ffd37f]" + title).labelAlign("center").growX().height(34f)).row();

        TableBuilder bodyWrap = table().background("whiteui").color(C_CARD_BG);
        bodyWrap.add(body.growX().padTop(10f).padBottom(12f).padLeft(14f).padRight(14f));

        inner.add(head.growX()).row();
        inner.add(bodyWrap.growX());

        TableBuilder outer = table().background("whiteui").color(C_CARD_BORDER);
        outer.add(inner.pad(3f));
        return outer;
    }

    private static NodeBuilder<?> navButton(String text, String result) {
        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f)
                .add(label("[#ffd37f]" + text).labelAlign("center").growX().growY());
        btn.clicked(result);

        TableBuilder inner = table().background("whiteui").color(C_BTN_BG);
        inner.add(btn.growX().growY());

        TableBuilder outer = table().background("whiteui").color(C_ACCENT);
        outer.add(inner.pad(3f).growX().growY());
        return outer;
    }
}
