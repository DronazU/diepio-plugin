package diepio.content;

import mindustry.Vars;
import mindustry.ctype.ContentType;
import mindustry.type.Item;
import mindustry.type.StatusEffect;
import mindustry.world.Block;

public class DpContent {
    public static Block dpSquare, dpTriangle, dpPentagon, dpAlphaPentagon;
    public static StatusEffect
            dpReload1, dpReload2, dpReload3, dpReload4, dpReload5, dpReload6, dpReload7,
            dpSpeed1, dpSpeed2, dpSpeed3, dpSpeed4, dpSpeed5, dpSpeed6, dpSpeed7;
    public static Item dpBeryl, dpAgate, dpMorion, dpEidolite, dpCryonite;
    public static Item dpPlusOne, dpInsertionSort, dpBetterBarrel;
    public static Item dpFireball, dpFireball1, dpFireball2, dpFireball3;
    public static Item dpLightning, dpLightning1, dpLightning2, dpLightning3;

    public static void init() {
        if (Vars.content == null) return;

        dpSquare = Vars.content.getByName(ContentType.block, "dp-square");
        dpTriangle = Vars.content.getByName(ContentType.block, "dp-triangle");
        dpPentagon = Vars.content.getByName(ContentType.block, "dp-pentagon");
        dpAlphaPentagon = Vars.content.getByName(ContentType.block, "dp-alpha-pentagon");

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

        dpBeryl = Vars.content.getByName(ContentType.item, "dp-beryl");
        dpAgate = Vars.content.getByName(ContentType.item, "dp-agate");
        dpMorion = Vars.content.getByName(ContentType.item, "dp-morion");
        dpEidolite = Vars.content.getByName(ContentType.item, "dp-eidolite");
        dpCryonite = Vars.content.getByName(ContentType.item, "dp-cryonite");

        // items only for icons / ability activation.
        dpPlusOne = Vars.content.getByName(ContentType.item, "dp-plus-one");
        dpFireball = Vars.content.getByName(ContentType.item, "dp-ability-fireball");
        dpFireball1 = Vars.content.getByName(ContentType.item, "dp-ability-fireball-1");
        dpFireball2 = Vars.content.getByName(ContentType.item, "dp-ability-fireball-2");
        dpFireball3 = Vars.content.getByName(ContentType.item, "dp-ability-fireball-3");
        dpLightning = Vars.content.getByName(ContentType.item, "dp-ability-lightning");
        dpLightning1 = Vars.content.getByName(ContentType.item, "dp-ability-lightning-1");
        dpLightning2 = Vars.content.getByName(ContentType.item, "dp-ability-lightning-2");
        dpLightning3 = Vars.content.getByName(ContentType.item, "dp-ability-lightning-3");
        dpInsertionSort = Vars.content.getByName(ContentType.item, "dp-insertion-sort");
        dpBetterBarrel = Vars.content.getByName(ContentType.item, "dp-better-barrel");
    }
}
