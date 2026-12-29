package diepio;

import arc.struct.Seq;
import arc.util.io.Reads;
import arc.util.io.Writes;
import diepio.entity.Tank;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.game.MapObjectives;
import mindustry.game.MapObjectives.ObjectiveMarker;
import mindustry.game.MapObjectives.TextureMarker;
import mindustry.io.TypeIO;
import mindustry.type.Item;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerKillTest {

    @Test
    void killingPlayerTransfersHalfOfVictimScore() {
        Tank killer = new Tank();
        Tank victim = new Tank();
        killer.addScore(100);
        victim.score = 301;

        int reward = System.rewardPlayerKill(null, killer, victim);

        assertEquals(150, reward);
        assertEquals(150, victim.score);
        assertEquals(250, killer.score);
        assertEquals(250L, killer.globalScore);
        assertEquals(1, killer.kills);
        assertTrue(victim.respawnPenaltyApplied);
    }

    @Test
    void victimRespawnScoreIsCappedAtHalfOfMaxLevelRequirement() {
        Tank killer = new Tank();
        Tank victim = new Tank();
        victim.score = 60_000;

        int reward = System.rewardPlayerKill(null, killer, victim);

        assertEquals(30_000, reward);
        assertEquals(Tank.maxRespawnScore(), victim.score);
        assertEquals(30_000, killer.score);
    }

    @Test
    void maxLevelRequirementMatchesLevelFormula() {
        assertEquals(45, Tank.MAX_LEVEL);
        assertEquals(22_748, Tank.scoreForMaxLevel());
        assertEquals(11_374, Tank.maxRespawnScore());
        assertEquals(Tank.MAX_LEVEL, Tank.levelForScore(Tank.scoreForMaxLevel()));
        assertEquals(Tank.MAX_LEVEL - 1, Tank.levelForScore(Tank.scoreForMaxLevel() - 1));
    }

    @Test
    void respawnScoreKeepsHalfButNotMoreThanCap() {
        assertEquals(500, Tank.respawnScore(1_000));
        assertEquals(150, Tank.respawnScore(301));
        assertEquals(11_374, Tank.respawnScore(30_000));
        assertEquals(0, Tank.respawnScore(0));
        assertEquals(0, Tank.respawnScore(-100));
    }

    @Test
    void killWithZeroScoreStillCountsKill() {
        Tank killer = new Tank();
        Tank victim = new Tank();

        int reward = System.rewardPlayerKill(null, killer, victim);

        assertEquals(0, reward);
        assertEquals(0, killer.score);
        assertEquals(0L, killer.globalScore);
        assertEquals(1, killer.kills);
    }

    @Test
    void killingSelfDoesNothing() {
        Tank tank = new Tank();
        tank.score = 500;

        int reward = System.rewardPlayerKill(null, tank, tank);

        assertEquals(0, reward);
        assertEquals(500, tank.score);
        assertEquals(0, tank.kills);
    }

    @Test
    void giveItemAddsFixedItemAmount() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            Tank tank = new Tank();
            Item beryl = new Item("dp-beryl");

            assertTrue(System.giveItem(tank, beryl, 3));
            assertEquals(3, tank.itemCount(beryl.name));

            assertFalse(System.giveItem(tank, (Item) null, 1));
            assertFalse(System.giveItem(tank, beryl, 0));
            assertFalse(System.giveItem((Tank) null, beryl, 1));
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void giveItemRewardShowsLabelsCustomIconsAndAmounts() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            Item beryl = new Item("dp-beryl");
            Item agate = new Item("dp-agate");

            Seq<System.RewardLabel> singleLabels = System.buildItemRewardLabels(
                    Seq.with(beryl, beryl, beryl), 100f, 50f);
            assertEquals(2, singleLabels.size); // plus sign and count
            assertNotNull(findLabel(singleLabels, "+"));
            System.RewardLabel singleCount = findLabel(singleLabels, "x3");
            assertNotNull(singleCount);
            assertTrue(singleCount.y > 50f);
            assertFalse(hasLabelContaining(singleLabels, "beryl"));
            assertFalse(hasLabelContaining(singleLabels, "Beryl"));

            Seq<ObjectiveMarker> singleMarkers = System.buildItemRewardMarkers(
                    Seq.with(beryl, beryl, beryl), 100f, 50f);
            assertEquals(1, singleMarkers.size); // one icon
            TextureMarker berylIcon = findTexture(singleMarkers, "dp-beryl");
            assertNotNull(berylIcon);
            assertEquals(1, countTextures(singleMarkers, "dp-beryl"));
            assertEquals(0, countTextures(singleMarkers, "dp-agate"));
            assertTrue(berylIcon.pos.y > 50f);
            assertTrue(berylIcon.width > 0f && berylIcon.height > 0f);

            Seq<System.RewardLabel> mixedLabels = System.buildItemRewardLabels(
                    Seq.with(beryl, beryl, agate), 100f, 50f);
            assertEquals(3, mixedLabels.size); // plus sign and two counts
            assertNotNull(findLabel(mixedLabels, "+"));
            assertNotNull(findLabel(mixedLabels, "x2"));
            assertNotNull(findLabel(mixedLabels, "x1"));
            for (System.RewardLabel label : mixedLabels) {
                assertTrue(label.y > 50f);
            }

            Seq<ObjectiveMarker> mixedMarkers = System.buildItemRewardMarkers(
                    Seq.with(beryl, beryl, agate), 100f, 50f);
            assertEquals(2, mixedMarkers.size); // two icons
            assertNotNull(findTexture(mixedMarkers, "dp-beryl"));
            assertNotNull(findTexture(mixedMarkers, "dp-agate"));
            assertEquals(1, countTextures(mixedMarkers, "dp-beryl"));
            assertEquals(1, countTextures(mixedMarkers, "dp-agate"));
            for (ObjectiveMarker marker : mixedMarkers) {
                assertTrue(((MapObjectives.PosMarker) marker).pos.y > 50f);
            }

            assertTrue(System.buildItemRewardLabels(new Seq<>(), 0f, 0f).isEmpty());
            assertTrue(System.buildItemRewardMarkers(new Seq<>(), 0f, 0f).isEmpty());
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void customItemIconsUseActualCustomRegions() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            assertEquals("dp-beryl", System.itemIconRegion(new Item("dp-beryl")));
            assertEquals("dp-agate", System.itemIconRegion(new Item("dp-agate")));
            assertEquals("dp-morion", System.itemIconRegion(new Item("dp-morion")));
            assertEquals("dp-eidolite", System.itemIconRegion(new Item("dp-eidolite")));
            assertEquals("dp-cryonite", System.itemIconRegion(new Item("dp-cryonite")));
            assertEquals("dp-plus-one", System.itemIconRegion(new Item("dp-plus-one")));
            assertEquals("dp-unknown", System.itemIconRegion(new Item("dp-unknown")));
            assertEquals("item-copper-ui", System.itemIconRegion(new Item("copper")));

            Item overridden = new Item("dp-overridden");
            overridden.fullOverride = "custom-region";
            assertEquals("custom-region", System.itemIconRegion(overridden));
            assertNull(System.itemIconRegion(null));
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void itemRewardTextureMarkerRoundTripsThroughNetworkSerialization() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new MapObjectives();
            TextureMarker texture = new TextureMarker("dp-beryl", 10f, 20f, 12f, 12f);

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            Writes out = new Writes(new DataOutputStream(bytes));
            TypeIO.writeObjectiveMarker(out, texture);

            Reads in = new Reads(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
            ObjectiveMarker readTexture = TypeIO.readObjectiveMarker(in);

            assertTrue(readTexture instanceof TextureMarker);
            assertEquals("dp-beryl", ((TextureMarker) readTexture).texture.value);
            assertEquals(12f, ((TextureMarker) readTexture).width);
        } finally {
            Vars.content = previous;
        }
    }

    private static TextureMarker findTexture(Seq<ObjectiveMarker> markers, String region) {
        for (ObjectiveMarker marker : markers) {
            if (marker instanceof TextureMarker texture && region.equals(texture.texture.value)) {
                return texture;
            }
        }
        return null;
    }

    private static System.RewardLabel findLabel(Seq<System.RewardLabel> labels, String text) {
        for (System.RewardLabel label : labels) {
            if (text.equals(label.text)) return label;
        }
        return null;
    }

    private static boolean hasLabelContaining(Seq<System.RewardLabel> labels, String text) {
        for (System.RewardLabel label : labels) {
            if (label.text != null && label.text.contains(text)) return true;
        }
        return false;
    }

    private static int countTextures(Seq<ObjectiveMarker> markers, String region) {
        int count = 0;
        for (ObjectiveMarker marker : markers) {
            if (marker instanceof TextureMarker texture && region.equals(texture.texture.value)) {
                count++;
            }
        }
        return count;
    }

    @Test
    void giveItemRandomGivesAvailableItems() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            Tank tank = new Tank();
            Item beryl = new Item("dp-beryl");
            Item agate = new Item("dp-agate");

            assertFalse(System.giveItem(tank, true, 1, 1));

            tank.avaliableItems.add(beryl);
            tank.avaliableItems.add(agate);

            assertTrue(System.giveItem(tank, false, 2, 2));
            assertEquals(2, tank.itemCount(beryl.name));
            assertEquals(2, tank.itemCount(agate.name));

            Tank single = new Tank();
            single.avaliableItems.add(beryl);
            single.avaliableItems.add(agate);
            assertTrue(System.giveItem(single, true, 1, 1));
            assertEquals(1, single.items.size);
            assertTrue(single.itemCount(beryl.name) == 1 || single.itemCount(agate.name) == 1);

            Tank multiple = new Tank();
            multiple.avaliableItems.add(beryl);
            multiple.avaliableItems.add(agate);
            assertTrue(System.giveItem(multiple, true, 1, 1, 2));
            assertTrue(multiple.items.size >= 1 && multiple.items.size <= 2);
            assertTrue(multiple.itemCount(beryl.name) <= 1);
            assertTrue(multiple.itemCount(agate.name) <= 1);
        } finally {
            Vars.content = previous;
        }
    }
}
