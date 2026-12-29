package diepio;

import arc.util.serialization.Jval;
import diepio.entity.Tank;
import diepio.storage.PlayerStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PlayerStorageTest {

    private static final String UUID = "0123456789abcdef0123456789abcdef";

    @TempDir
    Path tempDir;

    @BeforeEach
    void useTempDirectory() {
        java.lang.System.setProperty("diepio.userDataDir", tempDir.toString());
    }

    @AfterEach
    void clearDirectoryOverride() {
        java.lang.System.clearProperty("diepio.userDataDir");
    }

    @Test
    void savesAndLoadsOnlyGlobalData() throws Exception {
        Tank tank = new Tank();
        tank.uuid = UUID;
        tank.globalScore = 111_000L + 16_000L;
        tank.addScore(45_000);
        tank.frags = 42;
        tank.kills = 7;
        tank.researches.add("lightning");
        tank.rang = "Veteran";
        tank.researchTanks.add("dagger");
        tank.researchTanks.add("mace");
        tank.researchAbilities.add("shield");
        tank.researchEvolutionTree.add("alpha->dagger");
        tank.items.add("potion");
        tank.addItem("power_core", 20);

        assertEquals(45_000, tank.score);
        assertEquals(172_000L, tank.globalScore);
        assertTrue(PlayerStorage.save(tank));

        Path file = tempDir.resolve(UUID + ".json");
        assertTrue(Files.exists(file));

        Jval root = Jval.read(Files.readString(file, StandardCharsets.UTF_8));
        assertTrue(root.isObject());
        assertEquals(UUID, root.getString("uuid"));
        assertEquals(172_000L, root.getLong("globalScore", -1L));
        assertFalse(root.has("score"));
        assertFalse(root.has("level"));
        assertFalse(root.has("health"));
        assertFalse(root.has("bonus"));
        assertEquals("dagger", root.get("research").get("tanks").asArray().get(0).asString());
        assertEquals("potion", root.get("items").asArray().get(0).asString());

        Tank loaded = PlayerStorage.load(UUID);
        assertEquals(UUID, loaded.uuid);
        assertEquals(172_000L, loaded.globalScore);
        assertEquals(42, loaded.frags);
        assertEquals(7, loaded.kills);
        assertEquals("lightning", loaded.researches.first());
        assertEquals("Veteran", loaded.rang);
        assertEquals(2, loaded.researchTanks.size);
        assertEquals("dagger", loaded.researchTanks.first());
        assertEquals("mace", loaded.researchTanks.get(1));
        assertEquals("shield", loaded.researchAbilities.first());
        assertEquals("alpha->dagger", loaded.researchEvolutionTree.first());
        assertEquals("potion", loaded.items.first());
        assertEquals(20, loaded.itemCount("power_core"));

        assertEquals(0, loaded.score);
        assertEquals(new Tank().level, loaded.level);
        assertEquals(new Tank().health, loaded.health);
    }

    @Test
    void missingSaveReturnsFreshTank() {
        Tank loaded = PlayerStorage.load(UUID);

        assertEquals(UUID, loaded.uuid);
        assertEquals(0L, loaded.globalScore);
        assertEquals(0, loaded.frags);
        assertEquals(0, loaded.kills);
        assertEquals("", loaded.rang);
        assertTrue(loaded.researchTanks.isEmpty());
        assertTrue(loaded.researchAbilities.isEmpty());
        assertTrue(loaded.researchEvolutionTree.isEmpty());
        assertTrue(loaded.items.isEmpty());
    }

    @Test
    void missingFieldsUseDefaults() throws Exception {
        Files.writeString(tempDir.resolve(UUID + ".json"),
                "{\"globalScore\": 100, \"frags\": 5}", StandardCharsets.UTF_8);

        Tank loaded = PlayerStorage.load(UUID);

        assertEquals(100L, loaded.globalScore);
        assertEquals(5, loaded.frags);
        assertEquals(0, loaded.kills);
        assertEquals("", loaded.rang);
        assertTrue(loaded.researchTanks.isEmpty());
        assertTrue(loaded.items.isEmpty());
    }

    @Test
    void doesNotSaveWithoutUuid() {
        Tank tank = new Tank();
        assertFalse(PlayerStorage.save(tank));
        assertFalse(PlayerStorage.save(null));
    }
}
