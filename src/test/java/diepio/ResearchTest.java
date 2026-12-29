package diepio;

import diepio.content.Abilities;
import diepio.content.DpContent;
import diepio.content.Researches;
import diepio.entity.Tank;
import diepio.research.ResearchEffect;
import diepio.research.ResearchEffects;
import diepio.research.ResearchLayout;
import diepio.research.ResearchManager;
import diepio.research.ResearchNode;
import diepio.research.ResearchRequirement;
import diepio.research.ResearchTree;
import diepio.ui.research.ItemIconResolver;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.gen.Player;
import mindustry.type.Item;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResearchTest {

    @AfterEach
    void clearTree() {
        ResearchTree.tree.clear();
    }

    @Test
    void testTreeIsRegisteredOnInitWithMainRootAndBerylResearch() {
        ResearchTree.tree.clear();
        Researches.init();

        assertEquals(13, ResearchTree.tree.all().size());
        ResearchNode root = ResearchTree.tree.get("main-root");
        ResearchNode beryl = ResearchTree.tree.get("resource-beryl");
        ResearchNode simplifiedCounter = ResearchTree.tree.get("simplified-counter");
        ResearchNode maxStatLevel = ResearchTree.tree.get("increace-max-stat-level");
        ResearchNode maxStatLevel6 = ResearchTree.tree.get("increace-max-stat-level-6");
        ResearchNode fireball = ResearchTree.tree.get("ability.fireball");
        ResearchNode fireballTier4 = ResearchTree.tree.get("ability.fireball.tier4");
        ResearchNode fireballTier7 = ResearchTree.tree.get("ability.fireball.tier7");
        ResearchNode fireballDoubleCast = ResearchTree.tree.get("ability.fireball.double_cast");

        assertNotNull(root);
        assertEquals("Diep.IO Root", root.title);
        assertTrue(root.parents.isEmpty());
        assertTrue(root.costs.isEmpty());
        assertTrue(root.requirements.isEmpty());
        assertEquals(mindustry.gen.Iconc.tree, root.icon);
        assertNull(root.iconItemId);
        assertNotNull(root.description);

        assertNotNull(beryl);
        assertEquals("Beryl", beryl.title);
        assertTrue(beryl.parents.contains(root));
        assertNotNull(beryl.effect);

        assertNotNull(simplifiedCounter);
        assertTrue(simplifiedCounter.parents.contains(beryl));
        assertNotNull(maxStatLevel);
        assertTrue(maxStatLevel.parents.contains(beryl));
        ResearchNode previousStat = maxStatLevel;
        for (int i = 2; i <= 6; i++) {
            ResearchNode node = ResearchTree.tree.get("increace-max-stat-level-" + i);
            assertNotNull(node);
            assertTrue(node.parents.contains(previousStat));
            previousStat = node;
        }
        assertNotNull(maxStatLevel6);

        assertNotNull(fireball);
        assertTrue(fireball.parents.contains(root));
        assertNotNull(fireballTier4);
        assertTrue(fireballTier4.parents.contains(fireball));
        assertNotNull(fireballTier7);
        assertTrue(fireballTier7.parents.contains(fireballTier4));
        assertNotNull(fireballDoubleCast);
        assertTrue(fireballDoubleCast.parents.contains(fireballTier7));

        ResearchLayout layout = ResearchTree.tree.layout();
        assertEquals(7, layout.maxDepth);
        assertEquals(1, layout.roots.size());
        assertEquals(0, root.depth);
        assertEquals(1, beryl.depth);
        assertEquals(2, simplifiedCounter.depth);
        assertEquals(2, maxStatLevel.depth);
        assertEquals(1, fireball.depth);
        assertEquals(2, fireballTier4.depth);
        assertEquals(3, fireballTier7.depth);
        assertEquals(4, fireballDoubleCast.depth);
        assertEquals(7, maxStatLevel6.depth);
    }

    @Test
    void maxStatLevelResearchChainRaisesCapFromSixToTwelve() {
        ResearchTree.tree.clear();
        Researches.init();

        Tank tank = new Tank();
        tank.researches.add("main-root");
        tank.researches.add("resource-beryl");
        assertEquals(6, tank.maxStatLevel);

        String previous = "resource-beryl";
        for (int i = 1; i <= 6; i++) {
            String id = i == 1 ? "increace-max-stat-level" : "increace-max-stat-level-" + i;
            ResearchNode node = ResearchTree.tree.get(id);
            assertNotNull(node);
            assertTrue(node.parents.contains(ResearchTree.tree.get(previous)));
            tank.researches.add(id);
            ResearchManager.applyAll(null, tank);
            assertEquals(6 + i, tank.maxStatLevel);
            previous = id;
        }
        assertEquals(12, tank.maxStatLevel);
    }

    @Test
    void rootAndNodesAcceptResearchEffectInConstructorOrBuilder() {
        ResearchTree.tree.clear();
        ResearchEffect rootEffect = (player, tank) -> tank.globalScore += 5;
        ResearchNode root = Researches.root("root_effect", "Root Effect", "desc", rootEffect);
        assertNotNull(root.effect);

        ResearchEffect builderEffect = (player, tank) -> tank.kills += 1;
        ResearchNode builderNode = new ResearchNode("builder_effect", "Builder Effect", "desc", null)
                .effect(builderEffect);
        assertNotNull(builderNode.effect);

        Tank tank = new Tank();
        tank.researches.add(root.id);
        ResearchTree.tree.add(root, builderNode.id, builderNode.title, builderNode.description, builderNode.effect);
        tank.researches.add(builderNode.id);
        ResearchManager.applyAll(null, tank);
        assertEquals(5L, tank.globalScore);
        assertEquals(1, tank.kills);
    }

    @Test
    void setItemAvailableEffectGrantsItemOnUnlockAndReapply() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            Item beryl = new Item("dp-beryl");
            ResearchNode root = ResearchTree.tree.root("resource-root", "Resources", "desc");
            ResearchNode berylResearch = ResearchTree.tree.add(
                    root,
                    "resource-beryl",
                    "Beryl",
                    "desc",
                    ResearchEffects.setItemAvailable(beryl)
            );

            Tank tank = new Tank();
            tank.researches.add(root.id);
            assertTrue(ResearchManager.unlock(Player.create(), tank, berylResearch));
            assertTrue(tank.avaliableItems.contains(beryl, true));

            tank.avaliableItems.clear();
            ResearchManager.applyAll(null, tank);
            assertTrue(tank.avaliableItems.contains(beryl, true));
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void iconCanBeSetToAnyIconcCharOrItem() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            ResearchNode node = new ResearchNode("icon_test", "Icon Test", "desc", null);
            assertEquals(mindustry.gen.Iconc.book, node.icon);

            node.icon(mindustry.gen.Iconc.up);
            assertEquals(mindustry.gen.Iconc.up, node.icon);
            assertNull(node.iconItemId);

            node.iconItem("dp-beryl");
            assertEquals("dp-beryl", node.iconItemId);
            node.icon(mindustry.gen.Iconc.star);
            assertEquals(mindustry.gen.Iconc.star, node.icon);
            assertNull(node.iconItemId);

            node.icon("dp-agate");
            assertEquals("dp-agate", node.iconItemId);

            node.icon(new Item("dp-beryl"));
            assertEquals("dp-beryl", node.iconItemId);
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void facadeStartsWithEmptyTreeAndRegistersNodes() {
        Researches.init();
        ResearchTree.tree.clear();
        assertTrue(ResearchTree.tree.all().isEmpty());

        ResearchNode root = Researches.root("energy", "Energy", "Base research branch");
        ResearchNode lightning = Researches.add(root, "lightning", "Lightning",
                "Unlocks the Lightning ability.", Abilities.lightning());
        ResearchNode power = Researches.add(root, "power_1", "Power I",
                "Grants score.", (player, tank) -> tank.globalScore += 1_000);

        assertNotNull(root);
        assertNotNull(lightning);
        assertNotNull(power);
        assertTrue(root.costs.isEmpty());
        assertTrue(lightning.parents.contains(root));
        assertNotNull(ResearchTree.tree.ability("lightning"));

        Tank tank = new Tank();
        assertTrue(ResearchManager.canUnlock(tank, root));
        assertFalse(ResearchManager.canUnlock(tank, lightning));

        tank.researches.add(root.id);
        assertTrue(ResearchManager.canUnlock(tank, lightning));

        tank.researches.add("power_1");
        tank.researches.add("lightning");
        ResearchManager.applyAll(null, tank);

        assertEquals(1_000L, tank.globalScore);
        assertTrue(tank.hasAbility("lightning"));
    }

    @Test
    void itemCostsSupportSeveralTypesAndAreConsumedOnUnlock() {
        ResearchNode node = new ResearchNode("multi_cost", "Multi Cost", "Costs two item types.", null)
                .costItem("dp-beryl", 5)
                .costItem("dp-agate", 2);

        Tank tank = new Tank();
        assertFalse(ResearchManager.canUnlock(tank, node));
        tank.addItem("dp-beryl", 5);
        assertFalse(ResearchManager.canUnlock(tank, node));
        tank.addItem("dp-agate", 1);
        assertFalse(ResearchManager.canUnlock(tank, node));
        tank.addItem("dp-agate", 1);
        assertTrue(ResearchManager.canUnlock(tank, node));

        assertTrue(ResearchManager.unlock(Player.create(), tank, node));
        assertEquals(0, tank.itemCount("dp-beryl"));
        assertEquals(0, tank.itemCount("dp-agate"));
        assertTrue(tank.hasResearch("multi_cost"));
    }

    @Test
    void customRequirementsBlockUnlockUntilMet() {
        ResearchNode node = new ResearchNode("core_power", "Core Power", "Requires score and kills.", null)
                .requireScore(100_000)
                .require(ResearchRequirement.custom(t -> t.kills >= 10, t -> "Kills: " + t.kills + " / 10"));

        Tank tank = new Tank();

        assertFalse(ResearchManager.canUnlock(tank, node));
        tank.globalScore = 50_000L;
        assertFalse(ResearchManager.canUnlock(tank, node));
        assertEquals("Total score: 50k / 100k", node.requirements.get(0).describe(tank));

        tank.globalScore = 100_000L;
        assertFalse(ResearchManager.canUnlock(tank, node));
        tank.kills = 5;
        assertFalse(ResearchManager.canUnlock(tank, node));
        assertEquals("Kills: 5 / 10", node.requirements.get(1).describe(tank));

        tank.kills = 10;
        assertTrue(ResearchManager.canUnlock(tank, node));
    }

    @Test
    void itemIconsResolveVanillaBeforeCustom() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("copper");
            String[] custom = {"beryl", "agate", "morion", "eidolite", "cryonite"};
            for (String name : custom) {
                new Item("dp-" + name);
            }

            assertEquals("item-copper-ui", ItemIconResolver.region("copper"));
            for (String name : custom) {
                assertEquals("dp-" + name, ItemIconResolver.region(name));
                assertEquals("dp-" + name, ItemIconResolver.region("dp-" + name));
            }
            assertNull(ItemIconResolver.region("unknown"));
            assertNull(ItemIconResolver.region(null));

            new Item("shared");
            new Item("dp-shared");
            assertEquals("item-shared-ui", ItemIconResolver.region("shared"));
            assertEquals("dp-shared", ItemIconResolver.region("dp-shared"));
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void itemCostsUseOnlyCustomItemsAndResolveIcons() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("plastanium");
            Item beryl = new Item("dp-beryl");
            new Item("dp-agate");
            new Item("dp-morion");
            new Item("dp-eidolite");
            new Item("dp-cryonite");
            new Item("dp-unknown");
            DpContent.init();

            ResearchNode node = new ResearchNode("item_icons", "Item Icons", "Custom items only.", null)
                    .costItem(DpContent.dpBeryl, 5)
                    .costItem("agate", 2)
                    .costItem("plastanium", 10)
                    .costItem("unknown", 1);

            assertEquals(2, node.costs.size());
            assertEquals("dp-beryl", node.costs.get(0).itemId());
            assertEquals("dp-agate", node.costs.get(1).itemId());
            assertEquals("dp-beryl", ItemIconResolver.region(node.costs.get(0).itemId()));
            assertEquals("dp-agate", ItemIconResolver.region(node.costs.get(1).itemId()));
            assertEquals("Beryl: 0 / 5", node.costs.get(0).describe(new Tank()));

            Tank tank = new Tank();
            tank.addItem(beryl.name, 4);
            tank.addItem("dp-agate", 2);
            assertFalse(ResearchManager.canUnlock(tank, node));
            tank.addItem(beryl.name, 1);
            assertTrue(ResearchManager.canUnlock(tank, node));
        } finally {
            Vars.content = previous;
            if (previous != null) {
                DpContent.init();
            } else {
                DpContent.dpBeryl = null;
            }
        }
    }
}
