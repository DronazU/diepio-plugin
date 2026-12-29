package diepio.content;

import diepio.research.ResearchEffect;
import diepio.research.ResearchEffects;
import diepio.research.ResearchNode;
import diepio.research.ResearchRequirement;
import diepio.research.ResearchTree;
import mindustry.gen.Iconc;

public final class Researches {
    private Researches() {}

    public static void init() {
        DpContent.init();
        Abilities.register();
        if (!ResearchTree.tree.all().isEmpty()) return;
        registerTechTree();
    }

    public static ResearchNode root(String id, String title, String description) {
        return ResearchTree.tree.root(id, title, description);
    }

    public static ResearchNode root(String id, String title, String description, ResearchEffect effect) {
        return ResearchTree.tree.root(id, title, description, effect);
    }

    public static ResearchNode add(ResearchNode parent, String id, String title,
                                   String description, ResearchEffect effect) {
        return ResearchTree.tree.add(parent, id, title, description, effect);
    }

    public static ResearchNode add(String parentId, String id, String title,
                                   String description, ResearchEffect effect) {
        return ResearchTree.tree.add(parentId, id, title, description, effect);
    }

    private static void registerTechTree() {
        ResearchNode mainRoot = root(
                "main-root",
                "Diep.IO Root",
                "Main root of gamemode. Begining...",
                null
        ).icon(Iconc.tree);

        // mainRoot {
        ResearchNode beryl = add(
                mainRoot,
                "resource-beryl",
                "Beryl",
                "A simple little gemstone. Too simple. Worth nothing. Probably.",
                ResearchEffects.setItemAvailable(DpContent.dpBeryl)
        ).icon(DpContent.dpBeryl)
                .requireScore(1000);

        ResearchNode betterBarrel = add(
                beryl,
                "better-barrel",
                "Better barrel",
                "Stronger. \n+8% damage",
                ResearchEffects.increaceDamageBonus(0.08f)
        ).icon(DpContent.dpBetterBarrel)
                .costItem(DpContent.dpBeryl, 45);

        ResearchNode simplifiedCounter = add(
                beryl,
                "simplified-counter",
                "Simple",
                "Simplified table management. \n+8% score gain",
                ResearchEffects.increaceScoreGainBonus(0.08f)
        ).icon(Iconc.paste)
                .costItem(DpContent.dpBeryl, 55);

        ResearchNode insertionSort = add(
                simplifiedCounter,
                "insertion-sort",
                "Insertion sort",
                "Fast and efficient sorting. \n+5% resource gain",
                ResearchEffects.increaceResourceGainBonus(0.05f)
        ).icon(DpContent.dpInsertionSort)
                .costItem(DpContent.dpBeryl, 70);

        ResearchNode agate = add(
                insertionSort,
                "resource-agate",
                "Agate",
                "Filled with an unknown substance. \n+2% damage",
                ResearchEffects.increaceDamageBonus(0.02f)
        ).icon(DpContent.dpAgate)
                .requireScore(10000)
                .requireKills(1)
                .costItem(DpContent.dpBeryl, 120);

        ResearchNode fireball = add(
                agate,
                Abilities.FireballAbility.RESEARCH_ID,
                "Fireball",
                "Ability available: fireball",
                ResearchEffects.unlockAbility(Abilities.FireballAbility.ID)
        ).icon(DpContent.dpFireball)
                .costItem(DpContent.dpBeryl, 75)
                .costItem(DpContent.dpAgate, 30);

        ResearchNode fireball1 = add(
                fireball,
                Abilities.FireballAbility.TIER1_RESEARCH_ID,
                "Spread",
                "Fireball fires 3 projectiles in a spread.",
                ResearchEffects.unlockAbilityTier(Abilities.FireballAbility.ID, 1)
        ).icon(DpContent.dpFireball1)
                .costItem(DpContent.dpBeryl, 115)
                .costItem(DpContent.dpAgate, 80)
                .costItem(DpContent.dpMorion, 60);

        ResearchNode fireball2 = add(
                fireball1,
                Abilities.FireballAbility.TIER2_RESEARCH_ID,
                "Blaze",
                "Fireball deals more damage and has a larger explosion.",
                ResearchEffects.unlockAbilityTier(Abilities.FireballAbility.ID, 2)
        ).icon(DpContent.dpFireball2)
                .require(ResearchRequirement.maxStatLevel(7))
                .costItem(DpContent.dpBeryl, 140)
                .costItem(DpContent.dpAgate, 125)
                .costItem(DpContent.dpMorion, 110)
                .costItem(DpContent.dpEidolite, 90);

        ResearchNode fireball3 = add(
                fireball2,
                Abilities.FireballAbility.TIER3_RESEARCH_ID,
                "Inferno",
                "Fireball burns the ground, can be casted twice.",
                ResearchEffects.unlockAbilityTier(Abilities.FireballAbility.ID, 3)
        ).icon(DpContent.dpFireball3)
                .require(ResearchRequirement.maxStatLevel(12))
                .costItem(DpContent.dpBeryl, 210)
                .costItem(DpContent.dpAgate, 195)
                .costItem(DpContent.dpMorion, 150)
                .costItem(DpContent.dpEidolite, 130)
                .costItem(DpContent.dpCryonite, 115);
        // mainRoot }
    }
}
