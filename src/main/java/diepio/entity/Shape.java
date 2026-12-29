package diepio.entity;

import arc.graphics.Color;
import arc.math.Mathf;
import diepio.System;
import diepio.ability.AbilityManager;
import diepio.content.DpContent;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.content.Fx;
import mindustry.game.EventType;
import mindustry.game.Team;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.world.Block;
import mindustry.world.Tile;

public class Shape {
    public Type type;
    public int health;
    public int maxHealth;
    public int score;
    public Block block;
    public Tile tile;

    public enum Type {
        square(10, 10, DpContent.dpSquare),
        triangle(35, 25, DpContent.dpTriangle),
        pentagon(240, 130, DpContent.dpPentagon),
        alphaPentagon(4500, 2000, DpContent.dpAlphaPentagon);

        public final int maxHealth;
        public final int score;
        public final Block block;

        Type(int maxHealth, int score, Block block) {
            this.maxHealth = maxHealth;
            this.score = score;
            this.block = block;
        }
    }

    public Shape(Type type, Tile tile) {
        this.type = type;
        this.maxHealth = type.maxHealth;
        this.health = type.maxHealth;
        this.score = type.score;
        this.block = type.block;
        this.tile = tile;
    }

    public static void spawnShape(int x, int y, boolean isAlpha) {
        Tile tile = Vars.world.tile(x, y);
        if (tile == null) return;

        if (System.activeShapes.size >= System.MAX_SHAPES) return;

        int roll = Mathf.random(99);
        Type type = isAlpha ? Type.alphaPentagon : roll < 50 ? Type.square : roll < 80 ? Type.triangle : Type.pentagon;

        Shape shape = new Shape(type, tile);
        tile.setNet(shape.block, Team.sharded, 0);
        System.activeShapes.add(shape);
    }

    public static void onShapeDamage(EventType.BuildDamageEvent event) {
        if (event.source == null || !(event.source.owner instanceof Unit unit)) return;

        Player player = unit.getPlayer();
        if (player == null) return;

        Tank tank = System.tanks.get(player.uuid());
        if (tank == null) return;

        Shape shape = System.activeShapes.find(s -> s.tile == event.build.tile);
        if (shape == null) return;

        damage(shape, tank.damage(), player);
    }

    public static void damage(Shape shape, float amount, Player player) {
        if (shape == null || amount <= 0f) return;

        shape.health -= Math.max(1, Math.round(amount));
        if (shape.health <= 0) onShapeDestroy(player, shape);
    }

    private static void onShapeDestroy(Player player, Shape shape) {
        Tank tank = player == null ? null : System.tanks.get(player.uuid());
        if (tank != null && player != null) {
            tank.addScore(shape.score);
            tank.updateLevel(player);
        }
        System.activeShapes.remove(shape);
        if (shape.tile != null) {
            float x = shape.tile.worldx();
            float y = shape.tile.worldy();
            shape.tile.setNet(Blocks.air);

            Color color = switch (shape.type) {
                case square -> Color.yellow;
                case triangle -> Color.red;
                case pentagon -> Color.blue;
                case alphaPentagon -> Color.blue;
                default -> Color.white;
            };

            AbilityManager.broadcastEffect(Fx.smokePuff, x, y, 0f, color);
        }
    }
}
