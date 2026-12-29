package diepio.ui.ability;

import diepio.ability.AbilityDefinition;
import diepio.ability.AbilityManager;
import diepio.ability.AbilityRegistry;
import diepio.ability.AbilityState;
import diepio.ability.AbilityTuning;
import diepio.entity.Tank;
import diepio.ui.UiWidgets;
import mindustry.gen.Iconc;
import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import static mindustry.ui.builder.UiBuilder.*;

public final class AbilityMenuView {

    private static final String C_CARD_BG = "0d0d0d";
    private static final String C_CARD_BORDER = "5a5a5a";
    private static final String C_HEADER_BG = "2d3a24";
    private static final String C_BTN_BG = "1c1c1c";
    private static final String C_ACCENT = "ffd37f";
    private static final String C_LOCKED = "333333";
    private static final String C_GRAY = "8a8a8a";
    private static final String C_YELLOW = "ffd37f";
    private static final String C_GREEN = "5fd35f";

    private AbilityMenuView() {}

    public static NodeBuilder<?> build(Tank tank) {
        TableBuilder content = table();

        content.add(card("Abilities", C_HEADER_BG, buildBody(tank)).growX()).row();
        content.add(space().height(8f)).row();

        TableBuilder buttons = table();
        buttons.add(UiWidgets.navButton(Iconc.left, "Profile", AbilityMenuUI.RESULT_PREFIX + AbilityMenuUI.NAV_PROFILE)
                .width(180f).height(34f)).padRight(8f);
        buttons.add(UiWidgets.navButton(Iconc.exit, "Exit", AbilityMenuUI.RESULT_PREFIX + AbilityMenuUI.CLOSE)
                .width(160f).height(34f));
        content.add(buttons).row();

        return content;
    }

    private static TableBuilder buildBody(Tank tank) {
        TableBuilder body = table();
        AbilityState state = tank != null ? tank.abilityState : null;
        String selectedId = state != null ? state.selectedId : null;
        boolean levelOk = tank != null && tank.level >= AbilityTuning.MIN_LEVEL;

        body.add(label("[#c8c8c8]Select one ability per life at level " + AbilityTuning.MIN_LEVEL + "+.")
                .labelAlign("left").growX().padBottom(8f)).row();

        for (AbilityDefinition definition : AbilityRegistry.all()) {
            if (definition == null) continue;
            body.add(abilityRow(tank, definition, selectedId, levelOk).growX().padBottom(6f)).row();
        }
        return body;
    }

    private static TableBuilder abilityRow(Tank tank, AbilityDefinition definition,
                                           String selectedId, boolean levelOk) {
        TableBuilder row = table();
        boolean selected = definition.id.equals(selectedId);
        boolean unlocked = levelOk && AbilityManager.isUnlocked(tank, definition);
        boolean canSelect = AbilityManager.canSelect(tank, definition);

        String color;
        String status;
        if (!levelOk) {
            color = C_GRAY;
            status = "Requires level " + AbilityTuning.MIN_LEVEL;
        } else if (selected) {
            color = C_GREEN;
            status = "Selected";
        } else if (unlocked) {
            color = C_YELLOW;
            status = "Available";
        } else {
            color = C_GRAY;
            status = "Not researched";
        }

        TableBuilder info = table();
        info.add(label("[#" + color + "]" + definition.name)
                .labelAlign("left").growX()).row();
        info.add(label("[#bfbfbf]" + definition.description)
                .labelAlign("left").growX()).row();
        info.add(label("[#" + color + "]" + status)
                .labelAlign("left").growX()).row();
        row.add(info.growX().padRight(10f));

        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f)
                .add(label(selected ? "[#5fd35f]SELECTED" : canSelect ? "[#ffd37f]SELECT" : "[#8a8a8a]LOCKED")
                        .labelAlign("center").growX().growY());
        if (canSelect) {
            btn.clicked(AbilityMenuUI.RESULT_PREFIX + AbilityMenuUI.SELECT_PREFIX + definition.id);
        } else {
            btn.disabled(true);
        }

        TableBuilder btnInner = table().background("whiteui").color(C_BTN_BG);
        btnInner.add(btn.growX().growY());

        TableBuilder btnOuter = table().background("whiteui")
                .color(canSelect ? C_ACCENT : C_LOCKED);
        btnOuter.add(btnInner.padTop(3f).padBottom(3f).padLeft(3f).padRight(3f).growX().growY());

        row.add(btnOuter.width(110f).height(40f));
        return row;
    }

    private static TableBuilder card(String title, String headerBg, TableBuilder body) {
        TableBuilder inner = table().background("whiteui").color(C_CARD_BG);

        TableBuilder head = table()
                .background("whiteui")
                .color(headerBg)
                .padTop(14f).padBottom(14f).padLeft(20f).padRight(20f);
        head.add(label("[#ffd37f]" + title).labelAlign("center").growX());

        TableBuilder bodyWrap = table()
                .background("whiteui")
                .color(C_CARD_BG)
                .padTop(12f).padBottom(12f).padLeft(14f).padRight(14f);
        bodyWrap.add(body.growX());

        inner.add(head.growX()).row();
        inner.add(bodyWrap.growX());

        TableBuilder outer = table().background("whiteui").color(C_CARD_BORDER);
        outer.add(inner.padTop(3f).padBottom(3f).padLeft(3f).padRight(3f));
        return outer;
    }
}
