package diepio;

import diepio.ability.AbilityCharge;
import diepio.ability.AbilityDefinition;
import diepio.ability.AbilityItemSync;
import diepio.ability.AbilityManager;
import diepio.ability.AbilityRegistry;
import diepio.ability.AbilityState;
import diepio.ability.AbilityTuning;
import diepio.content.Abilities;
import diepio.content.DpContent;
import diepio.entity.Tank;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.gen.UnitEntity;
import mindustry.net.NetConnection;
import mindustry.type.Item;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AbilityTest {

    @BeforeEach
    void setUp() {
        Abilities.register();
    }

    @AfterEach
    void cleanUp() {
        AbilityRegistry.clear();
        System.tanks.clear();
        Abilities.FireballAbility.clearEffects();
    }

    private static Player playerWithUnit(String uuid, float x, float y) throws Exception {
        Player player = Player.create();
        if (uuid != null) {
            NetConnection con = new NetConnection("local") {
                @Override
                public void send(Object object, boolean reliable) {
                }

                @Override
                public void close() {
                }
            };
            con.uuid = uuid;
            player.con = con;
        }
        Unit unit = UnitEntity.create();
        unit.x = x;
        unit.y = y;
        unit.rotation = 0f;
        Field added = UnitEntity.class.getDeclaredField("added");
        added.setAccessible(true);
        added.setBoolean(unit, true);
        Field playerUnit = Player.class.getDeclaredField("unit");
        playerUnit.setAccessible(true);
        playerUnit.set(player, unit);
        return player;
    }

    @Test
    void chargeRespectsLevelSelectionDoubleCastAndFormula() {
        Tank tank = new Tank();
        tank.level = 14;
        tank.abilityState.selectedId = Abilities.FireballAbility.ID;
        assertEquals(0f, AbilityCharge.addFromAttack(null, tank), 0.001f);

        tank.level = 15;
        tank.abilityState.awaitingSecondCast = true;
        assertEquals(0f, AbilityCharge.addFromAttack(null, tank), 0.001f);

        tank.abilityState.awaitingSecondCast = false;
        float expected = 100f * tank.superChargeRate * tank.damage();
        float gained = AbilityCharge.addFromAttack(null, tank);
        assertEquals(expected, gained, 0.001f);
        assertEquals(expected, tank.superCharge, 0.001f);

        tank.superCharge = 90f;
        float rem = AbilityCharge.addFromAttack(null, tank);
        assertEquals(100f, tank.superCharge, 0.001f);
        assertEquals(10f, rem, 0.001f);

        // Full charge does not overflow.
        assertEquals(0f, AbilityCharge.addFromAttack(null, tank), 0.001f);

        // No selected ability -> no charge.
        tank.abilityState.reset();
        tank.superCharge = 0f;
        assertEquals(0f, AbilityCharge.addFromAttack(null, tank), 0.001f);
    }

    @Test
    void doubleCastCyclesHundredFiftyZeroWithCooldown() {
        AbilityRegistry.register(new AbilityDefinition("test-double", "Test", "Test") {
            @Override
            public Item item() {
                return null;
            }

            @Override
            public boolean cast(Player player, Tank tank, AbilityState state, float aimX, float aimY) {
                return true;
            }

            @Override
            public boolean supportsDoubleCast(Tank tank) {
                return true;
            }
        });

        Tank tank = new Tank();
        tank.abilityState.selectedId = "test-double";
        tank.superCharge = AbilityTuning.MAX_CHARGE;
        Player player = Player.create();

        assertTrue(AbilityManager.isReadyToCast(tank));
        assertTrue(AbilityManager.castSelected(player, tank, 100f, 100f));
        assertEquals(50f, tank.superCharge, 0.001f);
        assertTrue(tank.abilityState.awaitingSecondCast);
        assertFalse(AbilityManager.isReadyToCast(tank), "cooldown must block the second cast");

        tank.abilityState.cooldown = 0f;
        assertTrue(AbilityManager.isReadyToCast(tank));
        assertFalse(AbilityCharge.canAccumulate(tank), "charge is blocked until second cast");
        assertTrue(AbilityManager.castSelected(player, tank, 100f, 100f));
        assertEquals(0f, tank.superCharge, 0.001f);
        assertFalse(tank.abilityState.awaitingSecondCast);
    }

    @Test
    void cooldownIsTwoSeconds() {
        assertEquals(120f, AbilityTuning.CAST_COOLDOWN, 0.001f);
    }

    @Test
    void allAbilitiesShareFortyTileActionRadius() {
        assertEquals(40f, AbilityTuning.ACTION_RADIUS_TILES, 0.001f);
        float tile = Vars.tilesize > 0 ? Vars.tilesize : 8f;
        assertEquals(40f * tile, AbilityTuning.actionRadius(), 0.001f);
        assertEquals(AbilityTuning.actionRadius(),
                new Abilities.FireballAbility().actionRadius(new Tank()), 0.001f);
    }

    @Test
    void fireballTiersRequireBothStatAndResearch() {
        Abilities.FireballAbility fireball = new Abilities.FireballAbility();
        Tank tank = new Tank();
        tank.level = 15;
        tank.researches.add(Abilities.FireballAbility.RESEARCH_ID);
        tank.bonus.ability = 12;

        assertEquals(1, fireball.effectiveTier(tank), "stat alone must not unlock tiers");
        assertEquals(1, fireball.projectileCount(tank));

        tank.researches.add(Abilities.FireballAbility.TIER1_RESEARCH_ID);
        assertEquals(4, fireball.effectiveTier(tank));
        assertEquals(3, fireball.projectileCount(tank));

        tank.researches.add(Abilities.FireballAbility.TIER2_RESEARCH_ID);
        assertEquals(7, fireball.effectiveTier(tank));
        float damage7 = fireball.damage(tank);
        float radius7 = fireball.impactRadius(tank);
        assertTrue(fireball.supportsDoubleCast(tank) == false);

        tank.researches.add(Abilities.FireballAbility.TIER3_RESEARCH_ID);
        assertEquals(12, fireball.effectiveTier(tank));
        assertTrue(fireball.supportsDoubleCast(tank));
        assertEquals(damage7, fireball.damage(tank), 0.001f);
        assertEquals(radius7, fireball.impactRadius(tank), 0.001f);

        // Research alone without the ability stat does not grant tiers.
        Tank lowStat = new Tank();
        lowStat.researches.add(Abilities.FireballAbility.RESEARCH_ID);
        lowStat.researches.add(Abilities.FireballAbility.TIER1_RESEARCH_ID);
        lowStat.researches.add(Abilities.FireballAbility.TIER2_RESEARCH_ID);
        lowStat.researches.add(Abilities.FireballAbility.TIER3_RESEARCH_ID);
        lowStat.bonus.ability = 3;
        assertEquals(1, fireball.effectiveTier(lowStat));
        assertEquals(1, fireball.projectileCount(lowStat));
        assertFalse(fireball.supportsDoubleCast(lowStat));

        // Tier 7 increases damage and radius over tier 4.
        Tank tier4 = new Tank();
        tier4.researches.addAll(Abilities.FireballAbility.RESEARCH_ID, Abilities.FireballAbility.TIER1_RESEARCH_ID);
        tier4.bonus.ability = 4;
        Tank tier7 = new Tank();
        tier7.researches.addAll(Abilities.FireballAbility.RESEARCH_ID, Abilities.FireballAbility.TIER1_RESEARCH_ID,
                Abilities.FireballAbility.TIER2_RESEARCH_ID);
        tier7.bonus.ability = 7;
        assertTrue(fireball.damage(tier7) > fireball.damage(tier4));
        assertTrue(fireball.impactRadius(tier7) > fireball.impactRadius(tier4));
    }

    @Test
    void selectionIsOncePerLifeAtLevelFifteen() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-ability-fireball");
            DpContent.init();
            Player player = Player.create();
            Tank tank = new Tank();
            tank.level = 14;
            tank.researches.add(Abilities.FireballAbility.RESEARCH_ID);
            System.tanks.put(player.uuid(), tank);

            assertFalse(AbilityManager.selectAbility(player, Abilities.FireballAbility.ID));

            tank.level = 15;
            assertTrue(AbilityManager.selectAbility(player, Abilities.FireballAbility.ID));
            assertEquals(Abilities.FireballAbility.ID, tank.abilityState.selectedId);
            assertNotNull(tank.abilityItem);

            // Cannot select a second ability in the same life.
            assertFalse(AbilityManager.selectAbility(player, Abilities.FireballAbility.ID));
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void deathResetsStatsPointsAbilityButKeepsResearchAndMaxStatLevel() {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            Player player = Player.create();
            Tank tank = new Tank();
            tank.level = 20;
            tank.bonus.bulletDamage = 5;
            tank.bonus.ability = 3;
            tank.bonus.maxHealth = 2;
            tank.statPoints = 0;
            tank.maxStatLevel = 9;
            tank.researches.add(Abilities.FireballAbility.RESEARCH_ID);
            tank.abilityState.selectedId = Abilities.FireballAbility.ID;
            tank.superCharge = 100f;
            tank.abilityItem = new Item("test-ability-item");

            AbilityManager.resetLife(player, tank);

            assertEquals(0, tank.bonus.bulletDamage);
            assertEquals(0, tank.bonus.ability);
            assertEquals(0, tank.bonus.maxHealth);
            assertEquals(Tank.statPointsForLevel(20), tank.statPoints);
            assertNull(tank.abilityState.selectedId);
            assertEquals(0f, tank.superCharge, 0.001f);
            assertNull(tank.abilityItem);
            assertTrue(tank.hasResearch(Abilities.FireballAbility.RESEARCH_ID));
            assertEquals(9, tank.maxStatLevel);
            assertEquals(100f, tank.maxHealth(), 0.001f);
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void maxStatLevelStartsAtSixAndCapsAtTwelve() {
        Tank tank = new Tank();
        assertEquals(AbilityTuning.BASE_MAX_STAT_LEVEL, tank.maxStatLevel);
        assertEquals(6, tank.maxStatLevel);
        for (int i = 0; i < 10; i++) {
            diepio.research.ResearchEffects.increaceMaxStatLevel().apply(null, tank);
        }
        assertEquals(12, tank.maxStatLevel);
    }

    @Test
    void dropActivationCastsAndKeepsItemWithRemainingCharge() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-ability-fireball");
            DpContent.init();
            Player player = Player.create();
            Tank tank = new Tank();
            tank.level = 15;
            tank.researches.add(Abilities.FireballAbility.RESEARCH_ID);
            tank.bonus.ability = 3;
            tank.abilityState.selectedId = Abilities.FireballAbility.ID;
            tank.superCharge = 100f;
            System.tanks.put(player.uuid(), tank);

            Unit unit = UnitEntity.create();
            unit.x = 100f;
            unit.y = 100f;
            unit.rotation = 0f;
            java.lang.reflect.Field added = UnitEntity.class.getDeclaredField("added");
            added.setAccessible(true);
            added.setBoolean(unit, true);
            java.lang.reflect.Field playerUnit = Player.class.getDeclaredField("unit");
            playerUnit.setAccessible(true);
            playerUnit.set(player, unit);
            player.mouseX = 300f;
            player.mouseY = 100f;

            assertTrue(AbilityManager.handleDropItem(player, 0f));
            assertEquals(0f, tank.superCharge, 0.001f);
            assertNotNull(unit.stack.item);
            assertEquals(0, unit.stack.amount);
            assertEquals(1, Abilities.FireballAbility.projectiles().size);
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void unitInventoryItemCountEqualsSuperCharge() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-ability-fireball");
            DpContent.init();
            Player player = playerWithUnit("charge-item", 100f, 100f);
            Tank tank = configuredFireballTank("charge-item", player, 1,
                    Abilities.FireballAbility.RESEARCH_ID);
            tank.superCharge = 42f;

            AbilityItemSync.sync(player, tank);

            assertNotNull(player.unit().stack.item);
            assertEquals(42, player.unit().stack.amount);
            assertEquals(AbilityItemSync.inventoryAmount(tank), player.unit().stack.amount);
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void burningGroundExposesTuningFieldsAndUsesVanillaMelting() {
        Abilities.FireballAbility.BurningGround ground =
                new Abilities.FireballAbility.BurningGround(0f, 0f, 64f, 5f, null);
        assertEquals(64f, ground.radius, 0.001f);
        assertEquals(5f, ground.duration, 0.001f);
        assertTrue(ground.update(1f));
        assertFalse(ground.isFinished());
    }

    @Test
    void fireballCastSpawnsProjectilesAccordingToTier() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-ability-fireball");
            DpContent.init();
            Player player = playerWithUnit("tier-1", 100f, 100f);
            player.mouseX = 300f;
            player.mouseY = 100f;

            Tank tier1 = configuredFireballTank("tier-1", player, 1,
                    Abilities.FireballAbility.RESEARCH_ID);
            assertTrue(AbilityManager.castSelected(player, tier1, 200f, 100f));
            assertEquals(1, Abilities.FireballAbility.projectiles().size);
            assertEquals(0f, tier1.superCharge, 0.001f);
            assertEquals(AbilityTuning.CAST_COOLDOWN, tier1.abilityState.cooldown, 0.001f);
            Abilities.FireballAbility.projectiles().clear();

            Tank tier4 = configuredFireballTank("tier-4", player, 4,
                    Abilities.FireballAbility.RESEARCH_ID, Abilities.FireballAbility.TIER1_RESEARCH_ID);
            assertTrue(AbilityManager.castSelected(player, tier4, 200f, 100f));
            assertEquals(3, Abilities.FireballAbility.projectiles().size);
            Abilities.FireballAbility.Projectile spread = Abilities.FireballAbility.projectiles().first();
            assertEquals(tier4.abilityState.cooldown, AbilityTuning.CAST_COOLDOWN, 0.001f);
            assertTrue(spread.damage > 0f);
            Abilities.FireballAbility.projectiles().clear();

            Tank tier7 = configuredFireballTank("tier-7", player, 7,
                    Abilities.FireballAbility.RESEARCH_ID, Abilities.FireballAbility.TIER1_RESEARCH_ID,
                    Abilities.FireballAbility.TIER2_RESEARCH_ID);
            assertTrue(AbilityManager.castSelected(player, tier7, 200f, 100f));
            Abilities.FireballAbility.Projectile big = Abilities.FireballAbility.projectiles().first();
            Abilities.FireballAbility fireball = new Abilities.FireballAbility();
            assertTrue(big.damage > spread.damage);
            assertTrue(big.radius > spread.radius);
            assertTrue(big.size > spread.size);
            assertEquals(fireball.impactRadius(tier7), big.radius, 0.001f);
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void tierTwelveCastCreatesBurningGroundAndDoubleCastCycle() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-ability-fireball");
            DpContent.init();
            Player player = playerWithUnit("tier-12", 100f, 100f);
            Tank tank = configuredFireballTank("tier-12", player, 12,
                    Abilities.FireballAbility.RESEARCH_ID, Abilities.FireballAbility.TIER1_RESEARCH_ID,
                    Abilities.FireballAbility.TIER2_RESEARCH_ID, Abilities.FireballAbility.TIER3_RESEARCH_ID);

            assertTrue(AbilityManager.castSelected(player, tank, 250f, 100f));
            assertEquals(50f, tank.superCharge, 0.001f);
            assertTrue(tank.abilityState.awaitingSecondCast);
            assertEquals(3, Abilities.FireballAbility.projectiles().size);

            // Let all projectiles reach the end of their lifetime and explode.
            AbilityManager.update(200f);
            assertEquals(3, Abilities.FireballAbility.burningGrounds().size);
            assertTrue(Abilities.FireballAbility.burningGrounds().first().duration > 0f);

            // Cooldown blocks the second cast until two seconds pass.
            assertFalse(AbilityManager.castSelected(player, tank, 250f, 100f));
            tank.abilityState.cooldown = 0f;
            assertTrue(AbilityManager.castSelected(player, tank, 250f, 100f));
            assertEquals(0f, tank.superCharge, 0.001f);
            assertFalse(tank.abilityState.awaitingSecondCast);
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void dropActivationDoubleCastRestoresFiftyThenZero() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-ability-fireball");
            DpContent.init();
            Player player = playerWithUnit("drop-12", 100f, 100f);
            player.mouseX = 300f;
            player.mouseY = 100f;
            Tank tank = configuredFireballTank("drop-12", player, 12,
                    Abilities.FireballAbility.RESEARCH_ID, Abilities.FireballAbility.TIER1_RESEARCH_ID,
                    Abilities.FireballAbility.TIER2_RESEARCH_ID, Abilities.FireballAbility.TIER3_RESEARCH_ID);

            assertTrue(AbilityManager.handleDropItem(player, 0f));
            assertEquals(50f, tank.superCharge, 0.001f);
            assertTrue(tank.abilityState.awaitingSecondCast);
            Unit unit = player.unit();
            assertNotNull(unit.stack.item);
            assertEquals(50, unit.stack.amount);

            // While on cooldown the item is still restored and no cast happens.
            assertFalse(AbilityManager.handleDropItem(player, 0f));
            assertEquals(50f, tank.superCharge, 0.001f);
            assertEquals(50, unit.stack.amount);

            tank.abilityState.cooldown = 0f;
            assertTrue(AbilityManager.handleDropItem(player, 0f));
            assertEquals(0f, tank.superCharge, 0.001f);
            assertFalse(tank.abilityState.awaitingSecondCast);
            assertNotNull(unit.stack.item);
            assertEquals(0, unit.stack.amount);
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void configureForTestsSetsRequestedTierAndFullCharge() throws Exception {
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            new Item("dp-ability-fireball");
            DpContent.init();
            Player player = playerWithUnit("test-ability", 100f, 100f);
            Tank tank = new Tank();
            tank.uuid = "test-ability";
            System.tanks.put("test-ability", tank);

            assertTrue(Abilities.FireballAbility.configureForTests(player, 7));
            assertEquals(7, tank.bonus.ability);
            assertTrue(tank.level >= AbilityTuning.MIN_LEVEL);
            assertTrue(tank.hasResearch(Abilities.FireballAbility.RESEARCH_ID));
            assertTrue(tank.hasResearch(Abilities.FireballAbility.TIER1_RESEARCH_ID));
            assertTrue(tank.hasResearch(Abilities.FireballAbility.TIER2_RESEARCH_ID));
            assertFalse(tank.hasResearch(Abilities.FireballAbility.TIER3_RESEARCH_ID));
            assertEquals(Abilities.FireballAbility.ID, tank.abilityState.selectedId);
            assertEquals(100f, tank.superCharge, 0.001f);
            assertNotNull(tank.abilityItem);
            assertFalse(new Abilities.FireballAbility().supportsDoubleCast(tank));

            assertTrue(Abilities.FireballAbility.configureForTests(player, 12));
            assertEquals(12, tank.bonus.ability);
            assertTrue(tank.hasResearch(Abilities.FireballAbility.TIER3_RESEARCH_ID));
            assertTrue(new Abilities.FireballAbility().supportsDoubleCast(tank));
        } finally {
            Vars.content = previous;
        }
    }

    @Test
    void killRewardIsGrantedOncePerVictimUnit() throws Exception {
        Path dir = Files.createTempDirectory("diepio-ability-test-");
        String previousDir = java.lang.System.getProperty("diepio.userDataDir");
        java.lang.System.setProperty("diepio.userDataDir", dir.toString());
        ContentLoader previous = Vars.content;
        Vars.content = new ContentLoader();
        try {
            Player killerPlayer = Player.create();
            NetConnection killerCon = connection("killer-uuid");
            killerPlayer.con = killerCon;
            Player victimPlayer = Player.create();
            victimPlayer.con = connection("victim-uuid");

            Tank killer = new Tank();
            killer.uuid = "killer-uuid";
            Tank victim = new Tank();
            victim.uuid = "victim-uuid";
            victim.score = 200;
            System.tanks.put(killer.uuid, killer);
            System.tanks.put(victim.uuid, victim);

            Unit victimUnit = UnitEntity.create();
            victimUnit.id = 4242;

            assertTrue(System.onPlayerKilled(killerPlayer, victimPlayer, victimUnit) > 0);
            assertEquals(1, killer.kills);
            assertEquals(0, System.onPlayerKilled(killerPlayer, victimPlayer, victimUnit));
            assertEquals(1, killer.kills);
            assertEquals(100, victim.score);
        } finally {
            Vars.content = previous;
            if (previousDir == null) {
                java.lang.System.clearProperty("diepio.userDataDir");
            } else {
                java.lang.System.setProperty("diepio.userDataDir", previousDir);
            }
        }
    }

    private static NetConnection connection(String uuid) {
        NetConnection con = new NetConnection("local") {
            @Override
            public void send(Object object, boolean reliable) {
            }

            @Override
            public void close() {
            }
        };
        con.uuid = uuid;
        return con;
    }

    private static Tank configuredFireballTank(String uuid, Player player, int abilityStat,
                                               String... researchIds) {
        Tank tank = new Tank();
        tank.uuid = uuid;
        tank.level = 15;
        tank.bonus.ability = abilityStat;
        tank.researches.add(Abilities.FireballAbility.RESEARCH_ID);
        for (String researchId : researchIds) {
            if (!tank.researches.contains(researchId)) tank.researches.add(researchId);
        }
        tank.abilityState.selectedId = Abilities.FireballAbility.ID;
        tank.superCharge = AbilityTuning.MAX_CHARGE;
        tank.abilityState.cooldown = 0f;
        tank.abilityItem = new Abilities.FireballAbility().item();
        System.tanks.put(uuid, tank);
        return tank;
    }
}
