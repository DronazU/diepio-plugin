package diepio.ui;

import mindustry.ui.builder.UiBuilder.ButtonTableBuilder;
import mindustry.ui.builder.UiBuilder.NodeBuilder;
import mindustry.ui.builder.UiBuilder.TableBuilder;

import static mindustry.ui.builder.UiBuilder.*;

public final class UiWidgets {
    public static final String BTN_BG = "1c1c1c";
    public static final String ACCENT = "ffd37f";

    private UiWidgets() {}

    public static NodeBuilder<?> navButton(char icon, String text, String result) {
        ButtonTableBuilder btn = buttonTable().style("flatt").margin(0f)
                .add(label("[#" + ACCENT + "]" + icon + " " + text).labelAlign("center").growX().growY());
        btn.clicked(result);

        TableBuilder inner = table().background("whiteui").color(BTN_BG);
        inner.add(btn.growX().growY());

        TableBuilder outer = table().background("whiteui").color(ACCENT);
        outer.add(inner.padTop(3f).padBottom(3f).padLeft(3f).padRight(3f).growX().growY());
        return outer;
    }
}
