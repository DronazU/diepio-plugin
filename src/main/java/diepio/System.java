package diepio;

import arc.math.Mathf;
import arc.math.geom.Vec2;
import arc.struct.ObjectMap;
import arc.struct.Seq;
import arc.util.Time;
import arc.util.Timer;
import diepio.ability.AbilityCharge;
import diepio.ability.AbilityItemSync;
import diepio.ability.AbilityManager;
import diepio.content.Abilities;
import diepio.content.DpContent;
import diepio.content.Evolutions;
import diepio.content.Researches;
import diepio.entity.Shape;
import diepio.entity.Tank;
import diepio.research.ResearchManager;
import diepio.storage.PlayerStorage;
import diepio.ui.UI;
import diepio.ui.research.ItemIconResolver;
import mindustry.Vars;
import mindustry.content.Fx;
import mindustry.content.UnitTypes;
import mindustry.game.EventType;
import mindustry.game.MapObjectives.ObjectiveMarker;
import mindustry.game.MapObjectives.TextureMarker;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.net.NetConnection;
import mindustry.type.Item;
import mindustry.type.UnitType;

public class System {
    public static int MAX_SHAPES = 500;
    public static int BASE_TANK_DAMAGE = 5;
    public static int BASE_TANK_HEALTH = 100;
    public static float BASE_TANK_HEALTH_REGEN = 2.5f;

    public static Seq<Team> avaliableTeams = new Seq<>(Team.all);
    public static ObjectMap<String, Tank> tanks = new ObjectMap<>();
    public static Seq<Shape> activeShapes = new Seq<>();
    /** Maps live unit IDs to the player UUID that owns them. */
    public static ObjectMap<Integer, String> unitOwners = new ObjectMap<>();
    /** Last victim unit ID that already granted a kill reward, keyed by victim UUID. */
    private static final ObjectMap<String, Integer> rewardedKillUnits = new ObjectMap<>();
    private static String evolvingUuid;

    public static void init() {
        AbilityManager.init();
        Abilities.register();
        Timer.schedule(() -> {
            Shape.spawnShape(Mathf.random(Vars.world.width() - 10), Mathf.random(Vars.world.height() - 10), false);
        }, 0f, 0.5f);
        Timer.schedule(() -> {
            Shape.spawnShape(Mathf.random(Vars.world.width() - 10), Mathf.random(Vars.world.height() - 10), true);
        }, 0f, Mathf.random(60, 300));
        Timer.schedule(PlayerStorage::saveOnline, 15f, 15f);
    }

    public static void update() {
        tanks.each((uuid, tank) -> tank.update());
        ResearchManager.update();
        AbilityManager.update();
    }

    public static void onPlayerJoin(EventType.PlayerJoin event) {
        spawnPlayer(event);
        if (event.player == null) return;
        Tank tank = tanks.get(event.player.uuid());
        if (tank != null) PlayerStorage.save(tank);
    }

    public static void onPlayerLeave(EventType.PlayerLeave event) {
        if (event.player == null) return;
        AbilityManager.onPlayerLeave(event.player);
        Tank tank = tanks.get(event.player.uuid());
        if (tank != null) PlayerStorage.save(tank);
    }

    /**
     * Any damage dealt by a player's unit/bullet to an enemy player charges the
     * attacker's ability using the same virtual-damage percentage.
     */
    public static void onUnitDamage(EventType.UnitDamageEvent event) {
        if (event == null || event.unit == null || event.bullet == null) return;
        Player victimPlayer = event.unit.getPlayer();
        if (victimPlayer == null) return;
        if (!(event.bullet.owner instanceof Unit ownerUnit)) return;
        Player attackerPlayer = ownerUnit.getPlayer();
        if (attackerPlayer == null) return;
        if (attackerPlayer == victimPlayer) return;
        if (attackerPlayer.uuid() != null && attackerPlayer.uuid().equals(victimPlayer.uuid())) return;
        if (ownerUnit.team == event.unit.team) return;

        Tank attackerTank = tanks.get(attackerPlayer.uuid());
        if (attackerTank == null) return;
        AbilityCharge.addFromAttack(attackerPlayer, attackerTank);
    }

    public static void onUnitDestroyed(Unit unit) {
        if (unit == null) return;
        String uuid = unitOwners.remove(unit.id);
        Player player = unit.getPlayer();
        if (uuid == null && player != null) uuid = player.uuid();
        if (uuid == null) return;
        if (uuid.equals(evolvingUuid)) return;
        if (player == null) player = findPlayerByUuid(uuid);
        if (player == null) return;

        // Do not reset a freshly spawned unit when an older dead unit finishes falling.
        Unit current = player.unit();
        if (current != null && current != unit) return;

        Tank tank = tanks.get(uuid);
        if (tank == null) return;
        AbilityManager.resetLife(player, tank);
    }

    private static Player findPlayerByUuid(String uuid) {
        if (uuid == null || Groups.player == null) return null;
        for (Player player : Groups.player) {
            if (player != null && uuid.equals(player.uuid())) return player;
        }
        return null;
    }

    public static void onWorldLoad() {
        rewardedKillUnits.clear();
        unitOwners.clear();
        DpContent.init();
        Researches.init();
        Evolutions.init();
    }

    public static void onGameOver() {
        PlayerStorage.saveAll();
    }

    public static void onBuildDamage(EventType.BuildDamageEvent event) {
        restoreBuildHealth(event);
        UI.showShapesHud(event);
        Shape.onShapeDamage(event);
        giveRewardForAlphaPentagons(event);
    }

    public static void giveRewardForAlphaPentagons(EventType.BuildDamageEvent event) {
        if (event == null || event.build == null || event.build.block != DpContent.dpAlphaPentagon) return;
        if (event.build.tile == null || event.build.tile.block() == DpContent.dpAlphaPentagon) return;
        if (event.source == null || !(event.source.owner instanceof Unit unit)) return;

        Player player = unit.getPlayer();
        if (player == null) return;

        Tank tank = tanks.get(player.uuid());
        if (tank == null) return;

        giveItem(tank, false, 5, 15);
    }

    public static void onUnitBulletDestroy(EventType.UnitBulletDestroyEvent event) {
        if (event == null || event.unit == null || event.bullet == null) return;
        Player victimPlayer = event.unit.getPlayer();
        if (victimPlayer == null) return;
        if (!(event.bullet.owner instanceof Unit killerUnit)) return;
        Player killerPlayer = killerUnit.getPlayer();
        if (killerPlayer == null) return;
        onPlayerKilled(killerPlayer, victimPlayer, event.unit);
    }

    public static int onPlayerKilled(Player killerPlayer, Player victimPlayer) {
        return onPlayerKilled(killerPlayer, victimPlayer, victimPlayer == null ? null : victimPlayer.unit());
    }

    /**
     * Awards a player kill at most once per victim unit. This prevents several
     * overlapping damage sources (for example burning ground areas) from
     * granting duplicate rewards for a single death.
     */
    public static int onPlayerKilled(Player killerPlayer, Player victimPlayer, Unit victimUnit) {
        if (killerPlayer == null || victimPlayer == null) return 0;
        if (killerPlayer == victimPlayer) return 0;
        String killerUuid = killerPlayer.uuid();
        String victimUuid = victimPlayer.uuid();
        if (killerUuid == null || victimUuid == null) return 0;
        if (killerUuid.equals(victimUuid)) return 0;

        Tank killer = tanks.get(killerUuid);
        Tank victim = tanks.get(victimUuid);
        if (killer == null || victim == null) return 0;

        if (victimUnit != null) {
            Integer previous = rewardedKillUnits.get(victimUuid);
            if (previous != null && previous == victimUnit.id) return 0;
            rewardedKillUnits.put(victimUuid, victimUnit.id);
        }

        int reward = rewardPlayerKill(killerPlayer, killer, victim);
        PlayerStorage.save(killer);
        PlayerStorage.save(victim);
        return reward;
    }

    /**
     * Transfers 50% of the victim's current score to the killer and counts the kill.
     * Can be called directly from custom events.
     */
    public static int rewardPlayerKill(Player killerPlayer, Tank killer, Tank victim) {
        if (killer == null || victim == null || killer == victim) return 0;
        killer.kills++;
        int reward = Math.max(0, victim.score) / 2;
        victim.applyRespawnPenalty();
        victim.respawnPenaltyApplied = true;
        if (reward <= 0) return 0;

        killer.addScore(reward);
        if (killerPlayer != null) killer.updateLevel(killerPlayer);
        return reward;
    }

    public static boolean giveItem(Tank tank, Item item, int amount) {
        if (tank == null || item == null || amount <= 0) return false;
        tank.addItem(item.name, amount);
        Seq<Item> given = new Seq<>();
        for (int i = 0; i < amount; i++) given.add(item);
        showItemRewardLabel(findPlayer(tank), given);
        return true;
    }

    public static boolean giveItem(Tank tank, boolean random, int from, int to) {
        Seq<Item> given = giveAvailableItems(tank, random, from, to, 0);
        if (given.isEmpty()) return false;
        showItemRewardLabel(findPlayer(tank), given);
        return true;
    }

    public static boolean giveItem(Tank tank, boolean random, int from, int to, int itemTypes) {
        if (itemTypes <= 0) return false;
        Seq<Item> given = giveAvailableItems(tank, random, from, to, itemTypes);
        if (given.isEmpty()) return false;
        showItemRewardLabel(findPlayer(tank), given);
        return true;
    }

    private static Seq<Item> giveAvailableItems(Tank tank, boolean random, int from, int to, int itemTypes) {
        Seq<Item> given = new Seq<>();
        if (tank == null || tank.avaliableItems == null || tank.avaliableItems.isEmpty()) return given;

        Seq<Item> available = new Seq<>();
        for (int i = 0; i < tank.avaliableItems.size; i++) {
            Item item = tank.avaliableItems.get(i);
            if (item != null && !available.contains(item, true)) available.add(item);
        }
        if (available.isEmpty()) return given;

        int min = Math.max(1, Math.min(from, to));
        int max = Math.max(1, Math.max(from, to));
        int limit = itemTypes <= 0 ? available.size : Math.min(itemTypes, available.size);

        Seq<Item> chosen = new Seq<>();
        if (random) {
            int types = itemTypes <= 0 ? 1 : Mathf.random(1, limit);
            Seq<Item> pool = new Seq<>(available);
            for (int i = 0; i < types && !pool.isEmpty(); i++) {
                chosen.add(pool.remove(Mathf.random(pool.size - 1)));
            }
        } else {
            int types = itemTypes <= 0 ? available.size : limit;
            for (int i = 0; i < types; i++) chosen.add(available.get(i));
        }

        for (int i = 0; i < chosen.size; i++) {
            Item item = chosen.get(i);
            int amount = Math.round(Mathf.random(min, max) * (1f + tank.resourceGainBonus));
            tank.addItem(item.name, amount);
            for (int j = 0; j < amount; j++) given.add(item);
        }
        return given;
    }

    private static Player findPlayer(Tank tank) {
        if (tank == null || tank.uuid == null || tank.uuid.isBlank()) return null;
        for (Player player : Groups.player) {
            if (player != null && tank.uuid.equals(player.uuid())) return player;
        }
        return null;
    }

    private static final int REWARD_MARKER_ID_BASE = 0x40000000;
    private static final float REWARD_LABEL_DURATION = 1f;
    private static final float REWARD_ICON_SIZE = 12f;
    private static final float REWARD_SLOT_WIDTH = 28f;
    private static final float REWARD_PLUS_WIDTH = 12f;
    private static final float REWARD_ICON_Y_OFFSET = 28f;
    private static final float REWARD_COUNT_Y_OFFSET = 14f;
    private static int rewardMarkerCounter = 0;

    static final class ItemReward {
        final Item item;
        int count;

        ItemReward(Item item) {
            this.item = item;
        }
    }

    static final class RewardLabel {
        final String text;
        final float x;
        final float y;

        RewardLabel(String text, float x, float y) {
            this.text = text;
            this.x = x;
            this.y = y;
        }
    }

    private static void showItemRewardLabel(Player player, Seq<Item> given) {
        if (player == null || player.con == null || given == null || given.isEmpty()) return;

        NetConnection con = player.con;
        Seq<RewardLabel> labels = buildItemRewardLabels(given, player.x, player.y);
        for (int i = 0; i < labels.size; i++) {
            RewardLabel label = labels.get(i);
            Call.label(con, label.text, REWARD_LABEL_DURATION, label.x, label.y);
        }

        Seq<ObjectiveMarker> markers = buildItemRewardMarkers(given, player.x, player.y);
        if (markers.isEmpty()) return;

        Seq<Integer> ids = new Seq<>();
        for (int i = 0; i < markers.size; i++) {
            int id = nextRewardMarkerId();
            ids.add(id);
            Call.createMarker(con, id, markers.get(i));
        }

        Time.run(REWARD_LABEL_DURATION * 60f, () -> {
            if (!con.isConnected()) return;
            for (int i = 0; i < ids.size; i++) {
                Call.removeMarker(con, ids.get(i));
            }
        });
    }

    private static synchronized int nextRewardMarkerId() {
        return REWARD_MARKER_ID_BASE + (rewardMarkerCounter++ & 0x0fffffff);
    }

    static Seq<RewardLabel> buildItemRewardLabels(Seq<Item> given, float x, float y) {
        Seq<RewardLabel> labels = new Seq<>();
        Seq<ItemReward> groups = groupItemRewards(given);
        if (groups.isEmpty()) return labels;

        float rowWidth = REWARD_PLUS_WIDTH + groups.size * REWARD_SLOT_WIDTH;
        float rowLeft = x - rowWidth / 2f;
        float iconY = y + REWARD_ICON_Y_OFFSET;
        float countY = iconY - REWARD_COUNT_Y_OFFSET;

        labels.add(new RewardLabel("+", rowLeft + REWARD_PLUS_WIDTH / 2f, iconY));
        for (int i = 0; i < groups.size; i++) {
            ItemReward group = groups.get(i);
            float slotX = rowLeft + REWARD_PLUS_WIDTH + REWARD_SLOT_WIDTH * (i + 0.5f);
            labels.add(new RewardLabel("x" + group.count, slotX, countY));
        }
        return labels;
    }

    static Seq<ObjectiveMarker> buildItemRewardMarkers(Seq<Item> given, float x, float y) {
        Seq<ObjectiveMarker> markers = new Seq<>();
        Seq<ItemReward> groups = groupItemRewards(given);
        if (groups.isEmpty()) return markers;

        float rowWidth = REWARD_PLUS_WIDTH + groups.size * REWARD_SLOT_WIDTH;
        float rowLeft = x - rowWidth / 2f;
        float iconY = y + REWARD_ICON_Y_OFFSET;

        for (int i = 0; i < groups.size; i++) {
            ItemReward group = groups.get(i);
            float slotX = rowLeft + REWARD_PLUS_WIDTH + REWARD_SLOT_WIDTH * (i + 0.5f);
            String region = itemIconRegion(group.item);
            if (region != null) {
                markers.add(new TextureMarker(region, slotX, iconY, REWARD_ICON_SIZE, REWARD_ICON_SIZE));
            }
        }
        return markers;
    }

    static Seq<ItemReward> groupItemRewards(Seq<Item> given) {
        Seq<ItemReward> groups = new Seq<>();
        if (given == null) return groups;

        for (int i = 0; i < given.size; i++) {
            Item item = given.get(i);
            if (item == null) continue;

            ItemReward found = null;
            for (int j = 0; j < groups.size; j++) {
                ItemReward group = groups.get(j);
                if (group.item == item || (item.name != null && item.name.equals(group.item.name))) {
                    found = group;
                    break;
                }
            }
            if (found == null) {
                found = new ItemReward(item);
                groups.add(found);
            }
            found.count++;
        }
        return groups;
    }

    static String itemIconRegion(Item item) {
        if (item == null || item.name == null || item.name.isBlank()) return null;
        if (item.fullOverride != null && !item.fullOverride.isBlank()) return item.fullOverride;
        String region = ItemIconResolver.region(item.name);
        if (region != null) return region;
        boolean custom = item.isModded() || item.name.startsWith("dp-") || item.name.startsWith("ability-");
        return custom ? item.name : "item-" + item.name + "-ui";
    }

    public static void spawnPlayer(EventType.PlayerJoin event) {
        if (event.player == null) return;

        Tank tank = PlayerStorage.load(event.player.uuid());
        tank.respawnPenaltyApplied = false;
        ResearchManager.applyAll(event.player, tank);
        tanks.put(event.player.uuid(), tank);

        spawnUnit(event.player);
    }

    public static boolean respawnPlayer(Player player) {
        if (player == null || player.uuid() == null) return false;

        String uuid = player.uuid();
        Tank tank = tanks.get(uuid);
        if (tank == null) {
            tank = PlayerStorage.load(uuid);
            ResearchManager.applyAll(player, tank);
            tanks.put(uuid, tank);
        }

        Unit old = player.unit();
        boolean wasAlive = old != null && old.isValid() && !old.dead();
        if (wasAlive) old.kill();
        player.unit(null);

        AbilityManager.resetLife(player, tank);

        if (wasAlive || !tank.respawnPenaltyApplied) {
            tank.applyRespawnPenalty();
        }
        tank.respawnPenaltyApplied = false;
        tank.health = tank.maxHealth();

        if (!spawnUnit(player)) return false;
        PlayerStorage.save(tank);
        return true;
    }

    private static boolean spawnUnit(Player player) {
        Team team = Seq.with(Team.all).select(_team -> _team.id > 2 && !_team.active()).random();
        if (team == null) return false;

        Vec2 pos = new Vec2(
                Mathf.rand.nextFloat() * Vars.world.width() * Vars.tilesize,
                Mathf.rand.nextFloat() * Vars.world.height() * Vars.tilesize
        );

        Unit unit = UnitTypes.alpha.create(Team.sharded);
        unit.set(pos);
        unit.add();
        unit.controller(player);
        player.unit(unit);
        unit.team(team);
        player.team(team);
        unitOwners.put(unit.id, player.uuid());
        avaliableTeams.remove(team);
        return true;
    }

    public static void restoreBuildHealth(EventType.BuildDamageEvent event) {
        event.build.health = event.build.maxHealth();
    }

    public static void evolve(Player player, UnitType targetType) {
        if (player == null || targetType == null) return;
        Unit old = player.unit();
        if (old == null) return;

        Team oldTeam = player.team();
        float ox = player.x;
        float oy = player.y;
        float rotation = old.rotation;

        // Evolution is not death: preserve stats, stat points and ability.
        String uuid = player.uuid();
        String previousEvolving = evolvingUuid;
        evolvingUuid = uuid;
        try {
            old.kill();
        } finally {
            evolvingUuid = previousEvolving;
        }
        player.unit(null);

        Unit newUnit = targetType.create(Team.sharded);
        newUnit.set(ox, oy);
        newUnit.rotation(rotation);
        newUnit.add();
        newUnit.controller(player);
        player.unit(newUnit);
        newUnit.team(oldTeam);
        player.team(oldTeam);
        unitOwners.put(newUnit.id, uuid);

        Tank tank = tanks.get(uuid);
        if (tank != null) {
            AbilityItemSync.sync(player, tank);
        }
        Call.effect(player.con, Fx.spawn, ox, oy, 0f, oldTeam.color);
    }

}
