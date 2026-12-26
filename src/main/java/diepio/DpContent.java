package diepio;

import mindustry.Vars;
import mindustry.ctype.ContentType;
import mindustry.type.StatusEffect;
import mindustry.world.Block;

public class DpContent {
    public static Block dpSquare, dpTriangle, dpPentagon, dpAlphaPentagon;
    public static StatusEffect
            dpReload1, dpReload2, dpReload3, dpReload4, dpReload5, dpReload6, dpReload7,
            dpSpeed1, dpSpeed2, dpSpeed3, dpSpeed4, dpSpeed5, dpSpeed6, dpSpeed7;

    public static void init() {
        // Shapes
        dpSquare = Vars.content.getByName(ContentType.block, "dp-square");
        dpTriangle = Vars.content.getByName(ContentType.block, "dp-triangle");
        dpPentagon = Vars.content.getByName(ContentType.block, "dp-pentagon");
        dpAlphaPentagon = Vars.content.getByName(ContentType.block, "dp-alpha-pentagon");

        // Effects
        dpReload1 = Vars.content.getByName(ContentType.status, "dp-reload-1");
        dpReload2 = Vars.content.getByName(ContentType.status, "dp-reload-2");
        dpReload3 = Vars.content.getByName(ContentType.status, "dp-reload-3");
        dpReload4 = Vars.content.getByName(ContentType.status, "dp-reload-4");
        dpReload5 = Vars.content.getByName(ContentType.status, "dp-reload-5");
        dpReload6 = Vars.content.getByName(ContentType.status, "dp-reload-6");
        dpReload7 = Vars.content.getByName(ContentType.status, "dp-reload-7");

        dpSpeed1 = Vars.content.getByName(ContentType.status, "dp-speed-1");
        dpSpeed2 = Vars.content.getByName(ContentType.status, "dp-speed-2");
        dpSpeed3 = Vars.content.getByName(ContentType.status, "dp-speed-3");
        dpSpeed4 = Vars.content.getByName(ContentType.status, "dp-speed-4");
        dpSpeed5 = Vars.content.getByName(ContentType.status, "dp-speed-5");
        dpSpeed6 = Vars.content.getByName(ContentType.status, "dp-speed-6");
        dpSpeed7 = Vars.content.getByName(ContentType.status, "dp-speed-7");
    }
}