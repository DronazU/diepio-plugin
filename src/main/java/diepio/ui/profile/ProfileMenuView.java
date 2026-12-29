package diepio.ui.profile;

import arc.util.Scaling;
import diepio.entity.Tank;
import diepio.ui.research.ItemIconResolver;
import mindustry.gen.Iconc;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.type.UnitType;
import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.StackBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import static mindustry.ui.builder.UiBuilder.*;

public final class ProfileMenuView {

    private static final String TAB_PREFIX = "tab:";

    private static final String C_WINDOW_BG = "0d0d0d";
    private static final String C_PANEL_BG = "0d0d0d";
    private static final String C_CARD_BG = "0d0d0d";
    private static final String C_BTN_BG = "1c1c1c";
    private static final String C_TAB_ACTIVE_BG = "0d0d0d";
    private static final String C_TAB_IDLE_BG = "0d0d0d";
    private static final String C_HEADER_BG = "2d3a24";

    private static final String C_WINDOW_BORDER = "5a5a5a";
    private static final String C_CARD_BORDER = "5a5a5a";
    private static final String C_DIVIDER = "5a5a5a";
    private static final String C_BTN_BORDER = "ffd37f";
    private static final String C_ACCENT = "ffd37f";
    private static final String C_HEAL = "98ffa9";
    private static final String C_WHITE = "ffffff";
    private static final String C_LIGHT_GRAY = "bfbfbf";
    private static final String C_LABEL = "bfbfbf";
    private static final String C_MUTED = "8d96a5";
    private static final String C_SOON = "8a8a8a";

    private static final float FRAME_BORDER = 3f;
    private static final float CARD_WIDTH = 360f;
    private static final float CARD_GAP = 10f;
    private static final float BUTTON_GAP = 8f;
    private static final float WINDOW_PAD = 12f;
    private static final float BREAKPOINT = 720f;
    private static final float BUTTON_HEIGHT = 52f;

    private static final TabDef[] TABS = {
            new TabDef("overview", "Overview", Iconc.info, true, TAB_PREFIX + "overview"),
            new TabDef("statistics", "Statistics", Iconc.chartBar, false, TAB_PREFIX + "statistics")
    };

    private static final StatDef[] CURRENT_STATS = {
            new StatDef("Health", C_HEAL, c -> (int) c.tank.health + " / " + (int) c.tank.maxHealth()),
            new StatDef("Level", C_HEAL, c -> String.valueOf(c.tank.level)),
            new StatDef("Score", C_WHITE, c -> String.valueOf(c.tank.score)),
            new StatDef("Stat Points", C_ACCENT, c -> String.valueOf(c.tank.statPoints))
    };

    private static final StatDef[] GLOBAL_STATS = {
            new StatDef("Rank", C_ACCENT, c -> c.tank.rang == null || c.tank.rang.isBlank() ? "—" : c.tank.rang),
            new StatDef("Kills", C_WHITE, c -> String.valueOf(c.tank.kills)),
            new StatDef("Frags", C_WHITE, c -> String.valueOf(c.tank.frags)),
            new StatDef("Global Score", C_HEAL, c -> String.valueOf(c.tank.globalScore))
    };

    private static final CardDef[] CARDS = {
            new CardDef("current", "Current Game", Iconc.units, C_CARD_BG, C_ACCENT, true, CURRENT_STATS),
            new CardDef("global", "Global Stats", Iconc.chartBar, C_CARD_BG, C_ACCENT, false, GLOBAL_STATS)
    };

    private static final MenuButton[] MENU_BUTTONS = {
            new MenuButton("stats", "View Statistics", Iconc.chartBar, "Detailed stats", null),
            new MenuButton("research", "Research", Iconc.book, "Research tree",
                    ProfileMenuUI.RESULT_PREFIX + ProfileMenuUI.NAV_RESEARCH),
            new MenuButton("evolution", "Evolution Tree", Iconc.up, "Evolve your tank",
                    ProfileMenuUI.RESULT_PREFIX + ProfileMenuUI.NAV_EVOLUTION),
            new MenuButton("upgrades", "Upgrades", Iconc.hammer, "Spend stat points",
                    ProfileMenuUI.RESULT_PREFIX + ProfileMenuUI.NAV_UPGRADES),
            new MenuButton("ability", "Abilities", Iconc.star, "Choose your ability",
                    ProfileMenuUI.RESULT_PREFIX + ProfileMenuUI.NAV_ABILITY),
            new MenuButton("about", "About", Iconc.info, "Server info", null),
            new MenuButton("exit", "Exit", Iconc.exit, "Close menu",
                    ProfileMenuUI.RESULT_PREFIX + ProfileMenuUI.CLOSE)
    };

    private ProfileMenuView() {}

    public static StackBuilder framed(NodeBuilder<?> content, String borderColor, String bgColor, float borderWidth) {
        StackBuilder stack = stack();
        stack.add(table().background("whiteui").color(borderColor));
        TableBuilder bgWrap = table();
        bgWrap.add(table().background("whiteui").color(bgColor).grow().pad(borderWidth));
        stack.add(bgWrap);
        stack.add(content);
        return stack;
    }

    public static NodeBuilder<?> buildWindow(Player player, Tank tank) {
        Unit unit = player.unit();
        ProfileContext ctx = new ProfileContext(player, tank, unit != null ? unit.type : null);

        TableBuilder content = table();

        TableBuilder wide = buildLayout(ctx, false);
        wide.condition("width >= " + (int) BREAKPOINT);
        content.add(wide.pad(WINDOW_PAD)).row();

        TableBuilder narrow = buildLayout(ctx, true);
        narrow.condition("width < " + (int) BREAKPOINT);
        content.add(narrow.pad(WINDOW_PAD)).row();

        return framed(content, C_WINDOW_BORDER, C_WINDOW_BG, FRAME_BORDER).maxWidth(760f);
    }

    private static TableBuilder buildLayout(ProfileContext ctx, boolean narrow) {
        float contentWidth = narrow ? CARD_WIDTH : CARD_WIDTH * 2f + CARD_GAP;

        TableBuilder content = table();

        content.add(buildHeader(ctx, contentWidth)).row();
        content.add(space().height(10f)).row();
        content.add(buildTabs(contentWidth)).row();
        content.add(space().height(10f)).row();

        if (narrow) {
            content.add(buildCard(CARDS[0], ctx, CARD_WIDTH)).row();
            content.add(space().height(CARD_GAP)).row();
            content.add(buildCard(CARDS[1], ctx, CARD_WIDTH)).row();
        } else {
            TableBuilder columns = table();
            columns.add(buildCard(CARDS[0], ctx, CARD_WIDTH).growY().uniform().align("top").padRight(CARD_GAP));
            columns.add(buildCard(CARDS[1], ctx, CARD_WIDTH).growY().uniform().align("top"));
            content.add(columns).row();
        }

        content.add(space().height(12f)).row();
        content.add(label("[#" + C_LABEL + "]Sections").labelAlign("left").growX()).row();
        content.add(space().height(6f)).row();
        content.add(buildStubGrid(narrow ? 2 : 3, contentWidth)).row();
        content.add(space().height(12f)).row();

        TableBuilder divider = table().background("whiteui").color(C_CARD_BORDER).height(1f);
        content.add(divider.growX()).row();
        content.add(space().height(10f)).row();

        TableBuilder footer = table();
        footer.add(framedButton(Iconc.exit, "Close", ProfileMenuUI.RESULT_PREFIX + ProfileMenuUI.CLOSE,
                C_ACCENT, C_ACCENT, C_WHITE, C_BTN_BG, null, FRAME_BORDER).width(220f).height(40f));
        content.add(footer).row();

        return content;
    }

    private static StackBuilder buildHeader(ProfileContext ctx, float width) {
        TableBuilder contentWrap = table();
        TableBuilder body = table();

        body.add(label("[#" + C_ACCENT + "]XCore - Diep.IO")
                .labelAlign("center").growX()).row();
        body.add(space().height(4f)).row();

        String className = ctx.type != null ? ctx.type.name : "—";
        body.add(label("[#" + C_ACCENT + "]" + Iconc.players + "[] " + ctx.player.coloredName()
                + " [#" + C_MUTED + "]| " + className)
                .labelAlign("center").growX()).row();
        body.add(label("[#" + C_MUTED + "]UUID: " + ctx.player.uuid())
                .labelAlign("center").growX()).row();

        contentWrap.add(body.grow().padTop(12f).padBottom(12f).padLeft(14f).padRight(14f));

        return framed(contentWrap, C_CARD_BORDER, C_PANEL_BG, FRAME_BORDER).width(width);
    }

    private static TableBuilder buildTabs(float width) {
        TableBuilder row = table();
        int count = TABS.length;
        float tabWidth = (width - BUTTON_GAP * (count - 1)) / count;

        for (int i = 0; i < count; i++) {
            TabDef tab = TABS[i];
            StackBuilder button = tabButton(tab, ProfileMenuUI.RESULT_PREFIX + tab.onClick())
                    .width(tabWidth).height(34f);
            if (i < count - 1) button.padRight(BUTTON_GAP);
            row.add(button);
        }

        return row;
    }

    private static StackBuilder tabButton(TabDef tab, String result) {
        boolean active = tab.active();
        String textColor = active ? C_WHITE : C_SOON;
        String iconColor = active ? C_ACCENT : C_MUTED;

        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f)
                .add(label("[#" + iconColor + "]" + tab.icon() + " [#" + textColor + "]" + tab.label())
                        .labelAlign("center").growX().growY());
        btn.clicked(result);

        StackBuilder stack = stack();
        stack.add(table().background("whiteui").color(active ? C_TAB_ACTIVE_BG : C_TAB_IDLE_BG));
        stack.add(active ? activeTabBorderOverlay() : inactiveTabUnderlineOverlay());
        stack.add(btn);
        return stack;
    }

    private static TableBuilder activeTabBorderOverlay() {
        TableBuilder overlay = table();

        TableBuilder top = table().background("whiteui").color(C_ACCENT).height(FRAME_BORDER);
        overlay.add(top.growX()).row();

        TableBuilder middle = table();
        TableBuilder left = table().background("whiteui").color(C_ACCENT).width(FRAME_BORDER).growY();
        TableBuilder right = table().background("whiteui").color(C_ACCENT).width(FRAME_BORDER).growY();
        middle.add(left);
        middle.add(space().grow());
        middle.add(right);
        overlay.add(middle.grow());

        return overlay;
    }

    private static TableBuilder inactiveTabUnderlineOverlay() {
        TableBuilder overlay = table();
        overlay.add(space().grow()).row();
        TableBuilder bottom = table().background("whiteui").color(C_CARD_BORDER).height(FRAME_BORDER);
        overlay.add(bottom.growX()).row();
        return overlay;
    }

    private static StackBuilder buildCard(CardDef card, ProfileContext ctx, float width) {
        TableBuilder contentWrap = table();

        TableBuilder headerBar = table().background("whiteui").color(C_HEADER_BG);
        headerBar.add(label("[#" + card.headerColor() + "]" + card.icon() + " " + card.title())
                .labelAlign("left").growX().padTop(8f).padBottom(8f).padLeft(12f).padRight(12f)).row();
        contentWrap.add(headerBar.growX().padTop(10f).padLeft(14f).padRight(14f)).row();

        TableBuilder body = table().align("top");
        TableBuilder divider = table().background("whiteui").color(C_DIVIDER).height(1f);
        body.add(divider.growX().padBottom(8f)).row();

        if (card.showTank()) {
            body.add(buildTankRow(ctx).growX().padBottom(10f)).row();
        }
        for (StatDef stat : card.rows()) {
            body.add(buildStatRow(stat, ctx).growX().padBottom(6f)).row();
        }
        if ("global".equals(card.id())) {
            body.add(buildItemsSection(ctx).growX().padTop(6f)).row();
        }

        contentWrap.add(body.growX().growY().padTop(10f).padBottom(14f).padLeft(14f).padRight(14f)).row();

        return framed(contentWrap, C_CARD_BORDER, C_CARD_BG, FRAME_BORDER).width(width);
    }

    private static TableBuilder buildItemsSection(ProfileContext ctx) {
        TableBuilder section = table().align("left");
        section.add(label("[#" + C_LABEL + "]Предметы").labelAlign("left").growX().padBottom(6f)).row();

        Map<String, Integer> counts = itemCounts(ctx.tank);
        if (counts.isEmpty()) {
            section.add(label("[#" + C_MUTED + "]No items").labelAlign("left").growX()).row();
            return section;
        }

        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            section.add(buildItemRow(entry.getKey(), entry.getValue()).growX().padBottom(4f)).row();
        }
        return section;
    }

    private static Map<String, Integer> itemCounts(Tank tank) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        if (tank == null || tank.items == null) return counts;
        for (int i = 0; i < tank.items.size; i++) {
            String itemId = tank.items.get(i);
            if (itemId == null || itemId.isBlank()) continue;
            counts.merge(itemId, 1, Integer::sum);
        }
        return counts;
    }

    private static TableBuilder buildItemRow(String itemId, int count) {
        TableBuilder row = table();
        String region = ItemIconResolver.region(itemId);
        if (region != null) {
            row.add(image(region).placeholder("clear").scaling(Scaling.fit)
                    .size(22f).padRight(6f));
        } else {
            row.add(label("[#" + C_MUTED + "]" + Iconc.book)
                    .labelAlign("center").width(22f).padRight(6f));
        }
        row.add(label("[#" + C_WHITE + "]" + ItemIconResolver.displayName(itemId))
                .labelAlign("left").growX());
        row.add(label("[#" + C_ACCENT + "]x" + count).labelAlign("right"));
        return row;
    }

    private static TableBuilder buildTankRow(ProfileContext ctx) {
        TableBuilder row = table();
        if (ctx.type != null) {
            row.add(image("unit-" + ctx.type.name + "-ui")
                    .placeholder("units")
                    .scaling(Scaling.fit)
                    .size(52f).padRight(10f));
            row.add(label("[white]" + ctx.type.name).labelAlign("left").growX());
        } else {
            row.add(label("[#" + C_MUTED + "]No unit").labelAlign("left").growX());
        }
        return row;
    }

    private static TableBuilder buildStatRow(StatDef stat, ProfileContext ctx) {
        TableBuilder row = table();
        row.add(label("[#" + C_LABEL + "]" + stat.label())
                .labelAlign("left").growX());
        row.add(label("[#" + stat.color() + "]" + stat.value().apply(ctx))
                .labelAlign("right").width(110f));
        return row;
    }

    private static TableBuilder buildStubGrid(int columns, float width) {
        TableBuilder grid = table();
        float buttonWidth = (width - BUTTON_GAP * (columns - 1)) / columns;

        for (int i = 0; i < MENU_BUTTONS.length; i++) {
            MenuButton entry = MENU_BUTTONS[i];
            StackBuilder button = framedButton(entry.icon(), entry.label(), entry.onClick(),
                    C_BTN_BORDER, C_ACCENT, C_LIGHT_GRAY, C_BTN_BG, entry.description(), FRAME_BORDER)
                    .width(buttonWidth).height(BUTTON_HEIGHT).uniform().growX();
            if (i % columns != columns - 1) button.padRight(BUTTON_GAP);
            if (i + columns < MENU_BUTTONS.length) button.padBottom(BUTTON_GAP);
            grid.add(button);
            if (i % columns == columns - 1) grid.row();
        }
        if (MENU_BUTTONS.length % columns != 0) grid.row();

        return grid;
    }

    private static StackBuilder framedButton(char icon, String text, String result,
                                             String borderColor, String iconColor, String textColor,
                                             String innerBg, String description, float borderWidth) {
        String caption = "[#" + iconColor + "]" + icon + " [#" + textColor + "]" + text
                + (description != null ? "\n[#" + C_SOON + "]" + description : "");

        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f)
                .add(label(caption).labelAlign("center").growX().growY());
        if (result != null) btn.clicked(result);

        return framed(btn, borderColor, innerBg, borderWidth);
    }

    private record TabDef(String id, String label, char icon, boolean active, String onClick) {}

    private record StatDef(String label, String color, Function<ProfileContext, String> value) {}

    private record CardDef(String id, String title, char icon, String headerBg, String headerColor,
                           boolean showTank, StatDef[] rows) {}

    private record MenuButton(String id, String label, char icon, String description, String onClick) {}

    private static final class ProfileContext {
        final Player player;
        final Tank tank;
        final UnitType type;

        ProfileContext(Player player, Tank tank, UnitType type) {
            this.player = player;
            this.tank = tank;
            this.type = type;
        }
    }
}
