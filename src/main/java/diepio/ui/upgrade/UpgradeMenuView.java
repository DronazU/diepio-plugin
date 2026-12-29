package diepio.ui.upgrade;

import diepio.entity.Tank;
import diepio.ui.UiWidgets;
import mindustry.gen.Iconc;
import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import static mindustry.ui.builder.UiBuilder.*;

public final class UpgradeMenuView {

    private static final String C_CARD_BG = "0d0d0d";
    private static final String C_CARD_BORDER = "5a5a5a";
    private static final String C_HEADER_BG = "2d3a24";
    private static final String C_BTN_BG = "1c1c1c";
    private static final String C_ACCENT = "ffd37f";
    private static final String C_LOCKED = "333333";

    private UpgradeMenuView() {}

    public static NodeBuilder<?> build(Tank tank) {
        TableBuilder content = table();

        content.add(card("Upgrades", C_HEADER_BG, buildBody(tank))
                .growX()).row();
        content.add(space().height(8f)).row();

        TableBuilder buttons = table();
        buttons.add(UiWidgets.navButton(Iconc.left, "Evolution Tree", UpgradeMenuUI.RESULT_PREFIX + UpgradeMenuUI.NAV_EVO)
                .width(200f).height(34f)).padRight(8f);
        buttons.add(UiWidgets.navButton(Iconc.exit, "Exit", UpgradeMenuUI.RESULT_PREFIX + UpgradeMenuUI.CLOSE)
                .width(160f).height(34f));
        content.add(buttons).row();

        return content;
    }

    private static TableBuilder buildBody(Tank tank) {
        TableBuilder body = table();

        body.add(statRow(tank, "[#ecb68f]Health Regen", "healthRegeneration")
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#eb6cef]Max Health", "maxHealth")
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#996cec]Body Damage", "bodyDamage")
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#f06b6c]Bullet Damage", "bulletDamage")
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#99f069]Reload", "reload")
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#6bf0eb]Movement Speed", "movementSpeed")
                .growX().padBottom(6f)).row();
        body.add(statRow(tank, "[#ffb066]Ability", "ability")
                .growX()).row();

        return body;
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

    private static TableBuilder statRow(Tank tank, String title, String stat) {
        TableBuilder row = table();

        int level = tank.upgradeLevel(stat);
        boolean maxed = level >= tank.maxStatLevel;
        boolean canUpgrade = tank.statPoints > 0 && !maxed;

        String text = title + ": [white]" + level + "[gray] / " + tank.maxStatLevel;
        row.add(label(text).labelAlign("left").growX().padRight(10f));

        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f)
                .add(label(maxed ? "[gray]MAX" : "[#ffd37f]+").labelAlign("center").growX().growY());

        if (canUpgrade) {
            btn.clicked(UpgradeMenuUI.RESULT_PREFIX + stat);
        } else {
            btn.disabled(true);
        }

        TableBuilder btnInner = table()
                .background("whiteui")
                .color(C_BTN_BG);
        btnInner.add(btn.growX().growY());

        TableBuilder btnOuter = table()
                .background("whiteui")
                .color(canUpgrade ? C_ACCENT : C_LOCKED);
        btnOuter.add(btnInner.padTop(3f).padBottom(3f).padLeft(3f).padRight(3f).growX().growY());

        row.add(btnOuter.width(56f).height(32f));
        return row;
    }
}
