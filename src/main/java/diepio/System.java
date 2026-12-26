package diepio;

import arc.math.Mathf;
import arc.math.geom.Vec2;
import arc.struct.ObjectMap;
import arc.struct.Seq;
import mindustry.Vars;
import mindustry.content.UnitTypes;
import mindustry.game.Team;
import mindustry.gen.Unit;
import mindustry.game.EventType;

public class System {
    public static int MAX_SHAPES = 500;
    public static int BASE_TANK_DAMAGE = 5;
    public static int BASE_TANK_HEALTH = 100;
    public static float BASE_TANK_HEALTH_REGEN = 2.5f; // per second

    public static Seq<Team> avaliableTeams = new Seq<>(Team.all);
    public static ObjectMap<String, Tank> tanks = new ObjectMap<>();
    public static Seq<Shape> activeShapes = new Seq<>();

    public static void spawnPlayer(EventType.PlayerJoin event) {
        if (event.player == null) return;

        Tank tank = new Tank();
        tank.uuid = event.player.uuid();
        tanks.put(event.player.uuid(), tank);

        Vec2 pos = new Vec2(
                Mathf.rand.nextFloat() * Vars.world.width() * Vars.tilesize,
                Mathf.rand.nextFloat() * Vars.world.height() * Vars.tilesize
        );

        Unit unit = UnitTypes.alpha.create(Team.sharded);
        unit.set(pos);
        unit.add();
        unit.controller(event.player);
        event.player.unit(unit);

        Team team = Seq.with(Team.all).select(_team -> _team.id > 2 && !_team.active()).random();
        avaliableTeams.remove(team);
        if (team == null) return;

        unit.team(team);
        event.player.team(team);
    }

    public static void restoreBuildHealth(EventType.BuildDamageEvent event) {
        event.build.health = event.build.maxHealth();
    }
}