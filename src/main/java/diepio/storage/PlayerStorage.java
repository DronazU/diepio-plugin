package diepio.storage;

import arc.files.Fi;
import arc.struct.Seq;
import arc.util.Log;
import arc.util.serialization.Jval;
import diepio.System;
import diepio.entity.Tank;
import mindustry.Vars;
import mindustry.gen.Groups;
import mindustry.gen.Player;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class PlayerStorage {

    public static final String DIRECTORY_PROPERTY = "diepio.userDataDir";
    public static final String FALLBACK_DIRECTORY = "config/user_data";

    private PlayerStorage() {}

    public static synchronized Tank load(String uuid) {
        Tank tank = new Tank();
        tank.uuid = uuid == null ? "" : uuid;
        if (uuid == null || uuid.isBlank()) return tank;

        Fi file = fileFor(uuid);
        if (!file.exists()) return tank;

        try {
            String json = file.readString("UTF-8");
            Jval root = Jval.read(json);
            if (root == null || !root.isObject()) {
                Log.err("[PlayerStorage] Invalid root object in @", file.path());
                return tank;
            }

            tank.globalScore = Math.max(0L, root.getLong("globalScore", 0L));
            tank.frags = Math.max(0, root.getInt("frags", 0));
            tank.kills = Math.max(0, root.getInt("kills", 0));
            tank.rang = root.getString("rank", root.getString("rang", ""));

            Jval research = root.get("research");
            if (research != null && research.isObject()) {
                readStrings(research, "tanks", tank.researchTanks);
                readStrings(research, "abilities", tank.researchAbilities);
                readStrings(research, "evolutionTree", tank.researchEvolutionTree);
                readStrings(research, "nodes", tank.researches);
            }

            readStrings(root, "items", tank.items);
        } catch (Exception e) {
            Log.err("[PlayerStorage] Failed to load @", file.path(), e);
        }

        return tank;
    }

    public static synchronized boolean save(Tank tank) {
        if (tank == null || tank.uuid == null || tank.uuid.isBlank()) return false;

        try {
            Jval root = Jval.newObject();
            root.put("uuid", tank.uuid);
            root.put("globalScore", tank.globalScore);
            root.put("frags", tank.frags);
            root.put("rank", tank.rang == null ? "" : tank.rang);
            root.put("kills", tank.kills);

            Jval research = Jval.newObject();
            research.put("tanks", toArray(tank.researchTanks));
            research.put("abilities", toArray(tank.researchAbilities));
            research.put("evolutionTree", toArray(tank.researchEvolutionTree));
            research.put("nodes", toArray(tank.researches));
            root.put("research", research);
            root.put("items", toArray(tank.items));

            Path directory = directory().file().toPath();
            Files.createDirectories(directory);

            Path target = directory.resolve(fileName(tank.uuid));
            Path temp = Files.createTempFile(directory, "player-", ".tmp");
            try {
                Files.writeString(temp, root.toString(Jval.Jformat.formatted), StandardCharsets.UTF_8);
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException e) {
            Log.err("[PlayerStorage] Failed to save player @", tank.uuid, e);
            return false;
        }
    }

    public static synchronized void saveOnline() {
        for (Player player : Groups.player) {
            if (player == null || !player.isAdded()) continue;
            Tank tank = System.tanks.get(player.uuid());
            if (tank != null) save(tank);
        }
    }

    public static synchronized void saveAll() {
        System.tanks.each((uuid, tank) -> save(tank));
    }

    public static Fi directory() {
        String override = java.lang.System.getProperty(DIRECTORY_PROPERTY);
        if (override != null && !override.isBlank()) return new Fi(override);
        if (Vars.dataDirectory != null) return Vars.dataDirectory.child("user_data");
        return new Fi(FALLBACK_DIRECTORY);
    }

    public static Fi fileFor(String uuid) {
        return directory().child(fileName(uuid));
    }

    public static String fileName(String uuid) {
        String safe = uuid.replaceAll("[^a-zA-Z0-9_-]", "_");
        return safe + ".json";
    }

    public static Jval toArray(Seq<String> values) {
        Jval array = Jval.newArray();
        if (values == null) return array;
        for (String value : values) {
            if (value != null) array.add(value);
        }
        return array;
    }

    public static void readStrings(Jval parent, String key, Seq<String> target) {
        if (parent == null || !parent.isObject()) return;
        Jval value = parent.get(key);
        if (value == null || !value.isArray()) return;
        for (Jval entry : value.asArray()) {
            if (entry != null && entry.isString()) {
                String text = entry.asString();
                if (text != null && !text.isBlank()) target.add(text);
            }
        }
    }
}
