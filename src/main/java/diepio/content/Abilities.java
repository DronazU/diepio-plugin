package diepio.content;

import arc.graphics.Color;
import arc.math.Angles;
import arc.math.Mathf;
import arc.struct.ObjectMap;
import arc.struct.Seq;
import diepio.System;
import diepio.ability.AbilityCharge;
import diepio.ability.AbilityDefinition;
import diepio.ability.AbilityItemSync;
import diepio.ability.AbilityManager;
import diepio.ability.AbilityRegistry;
import diepio.ability.AbilityState;
import diepio.ability.AbilityTuning;
import diepio.entity.Shape;
import diepio.entity.Tank;
import diepio.research.Ability;
import mindustry.Vars;
import mindustry.content.Fx;
import mindustry.content.StatusEffects;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.gen.Sounds;
import mindustry.gen.Unit;
import mindustry.type.Item;

import java.util.function.Consumer;

/**
 * Каталог способностей и их реализаций.
 *
 * Общие правила (выбор, заряд, кулдаун, предмет в инвентаре, DropItem-активация)
 * живут в пакете {@code diepio.ability}. Здесь находится только конкретный контент
 * способностей и его регистрация.
 */
public final class Abilities {
    private Abilities() {}

    /** Регистрирует все реализованные способности в глобальном реестре. */
    public static void register() {
        AbilityRegistry.register(new FireballAbility());
    }

    public static Lightning lightning() {
        return new Lightning();
    }

    public static FireballAbility fireball() {
        return new FireballAbility();
    }

    /**
     * Пример старой research-способности (не часть нового ability-фреймворка).
     * Оставлен для совместимости с деревом исследований.
     */
    public static final class Lightning extends Ability {
        public float baseDamage = 120f;
        public float range = 300f;

        public Lightning() {
            super("lightning", "Lightning", "Strikes the nearest shape.");
        }

        @Override
        public void use(Player player, Tank tank) {
            Shape target = null;
            float best = range * range;
            for (int i = 0; i < System.activeShapes.size; i++) {
                Shape shape = System.activeShapes.get(i);
                float dx = shape.tile.worldx() - player.x;
                float dy = shape.tile.worldy() - player.y;
                float distance = dx * dx + dy * dy;
                if (distance <= best) {
                    best = distance;
                    target = shape;
                }
            }
            if (target == null) {
                player.sendMessage("[scarlet]No targets in range.");
                return;
            }

            Shape.damage(target, baseDamage, player);
            Call.effect(player.con(), Fx.smokePuff, target.tile.worldx(), target.tile.worldy(), 0f, Color.yellow);
        }
    }

    /**
     * =====================================================================
     * ЭТАЛОННАЯ СПОСОБНОСТЬ: FIREBALL
     * =====================================================================
     *
     * Что делает способность:
     *  - запускает один или несколько снарядов в сторону прицела;
     *  - по окончании времени жизни снаряда взрывается;
     *  - наносит урон вражеским игрокам и фигурам в радиусе взрыва;
     *  - на 12-м эффективном тире поджигает территорию и получает double cast.
     *
     * Прогрессия:
     *  - тир 1  (база):       1 снаряд;
     *  - тир 4  (Ability >= 4 + исследование tier4):  3 снаряда веером;
     *  - тир 7  (Ability >= 7 + исследование tier7):  больше урона, размера и радиуса;
     *  - тир 12 (Ability >= 12 + исследование double_cast): огонь на земле + double cast.
     *
     * Важно: эффективный тир требует ОДНОВРЕМЕННО прокачанного стата Ability
     * и открытого узла исследования. Одно без другого тир не повышает.
     *
     * Жизненный цикл (точки входа из {@link AbilityDefinition}):
     *  1. item()             — предмет-активатор в инвентаре юнита;
     *  2. researchId()       — базовый узел исследования;
     *  3. canCast()          — можно ли кастовать выбранную способность;
     *  4. supportsDoubleCast() — нужен ли цикл заряда 100 -> 50 -> 0;
     *  5. cast()             — создание снарядов и стартовый звук/визуал;
     *  6. update(float)      — глобальный тик: движение снарядов и горение земли;
     *  7. update(Player, Tank, AbilityState) — персональный тик игрока (здесь не нужен);
     *  8. onRemoved()        — очистка эффектов владельца при смерти/сбросе жизни.
     *
     * Всё, что относится только к Fireball (снаряды, взрывы, горящая земля,
     * урон, визуал, звуки), находится внутри этого класса. Пакет
     * {@code diepio.ability} не содержит fireball-специфичного кода.
     */
    public static class FireballAbility extends AbilityDefinition {
        // -----------------------------------------------------------------
        // 1. Идентификаторы и исследовательские узлы
        // -----------------------------------------------------------------

        /** Внутренний id способности (используется в AbilityState.selectedId). */
        public static final String ID = "id-ability-fireball";
        /** Базовый узел исследования, открывающий выбор Fireball. */
        public static final String RESEARCH_ID = "rid-ability-fireball";
        /** Узел исследования 4-го тира (три снаряда веером). */
        public static final String TIER1_RESEARCH_ID = "rid-ability-fireball-1";
        /** Узел исследования 7-го тира (усиленный урон/размер). */
        public static final String TIER2_RESEARCH_ID = "rid-ability-fireball-2";
        /** Узел исследования 12-го тира (горящая земля + double cast). */
        public static final String TIER3_RESEARCH_ID = "rid-ability-fireball-3";

        // -----------------------------------------------------------------
        // 2. Визуал и настройки снаряда
        // -----------------------------------------------------------------

        /** Основной цвет огня (вспышка взрыва, стартовая вспышка, огонь на земле). */
        private static final Color FIRE_COLOR = Color.valueOf("ff7043");
        /** Дополнительный/более светлый цвет огня (дым, след, вспышка попадания). */
        private static final Color HIT_COLOR = Color.valueOf("ffb066");

        /** Скорость снаряда в мировых единицах за тик. */
        public static final float PROJECTILE_SPEED = 6f;
        /** Угол разброса между соседними снарядами на 4+ тире (в градусах). */
        public static final float SPREAD_DEGREES = 14f;

        /** Радиус поджигаемой земли на 12-м тире (в тайлах). */
        public static final float BURNING_RADIUS_TILES = 7f;
        /** Время жизни горящей земли (в секундах). */
        public static final float BURNING_DURATION = 5f;

        /** Маленький допуск для сравнения float-дистанций. */
        private static final float EPS = 0.001f;
        /** Минимальная длина полёта снаряда в мировых единицах. */
        private static final float MIN_TRAVEL_DISTANCE = 8f;
        /** Резервный размер тайла, если мир/настройки ещё не инициализированы. */
        private static final float FALLBACK_TILE_SIZE = 8f;

        // -----------------------------------------------------------------
        // 3. Параметры урона и размеров (публичные для удобной настройки)
        // -----------------------------------------------------------------

        public final float baseDamage = 35f;
        public final float damagePerAbilityLevel = 5f;
        public final float tier7DamageMultiplier = 1.75f;
        public final float tier7SizeMultiplier = 1.6f;
        public final float baseImpactRadiusTiles = 3.5f;
        public final float tier7ImpactRadiusTiles = 6f;

        // -----------------------------------------------------------------
        // 4. Мировое состояние способности
        // -----------------------------------------------------------------
        // Списки статические, потому что способность одна на весь мир:
        // реестр хранит один экземпляр, а снаряды/зоны живут между тиками.

        /** Активные снаряды Fireball. */
        private static final Seq<Projectile> projectiles = new Seq<>();
        /** Активные зоны горения земли (12-й тир). */
        private static final Seq<BurningGround> burningGrounds = new Seq<>();

        // -----------------------------------------------------------------
        // 5. Конструктор и метаданные способности
        // -----------------------------------------------------------------

        public FireballAbility() {
            super(ID, "Fireball", "Launches a fireball that explodes on impact.");
        }

        /** Узел исследования, открывающий базовую способность. */
        @Override
        public String researchId() {
            return RESEARCH_ID;
        }

        /** Предмет, который лежит в инвентаре юнита и активирует способность. */
        @Override
        public Item item() {
            return DpContent.dpFireball;
        }

        // -----------------------------------------------------------------
        // 6. Прогрессия, тиры и производные характеристики
        // -----------------------------------------------------------------

        /** Проверяет, открыта ли базовая способность (исследованием или флагом танка). */
        public boolean isUnlocked(Tank tank) {
            return tank != null && (tank.hasResearch(RESEARCH_ID) || tank.hasAbility(ID));
        }

        /**
         * Эффективный тир способности: 0, 1, 4, 7 или 12.
         * 0 — способность не открыта; иначе проверяем от старшего тира к младшему.
         * Условие каждого тира: достаточно очков стата Ability И открыт его узел.
         */
        public int effectiveTier(Tank tank) {
            if (!isUnlocked(tank)) return 0;

            int abilityStat = tank.bonus.ability;
            if (abilityStat >= 12 && tank.hasResearch(TIER3_RESEARCH_ID)) return 12;
            if (abilityStat >= 7 && tank.hasResearch(TIER2_RESEARCH_ID)) return 7;
            if (abilityStat >= 4 && tank.hasResearch(TIER1_RESEARCH_ID)) return 4;
            return 1;
        }

        /** Количество снарядов за один каст для текущего тира. */
        public int projectileCount(Tank tank) {
            return projectileCountForTier(effectiveTier(tank));
        }

        private static int projectileCountForTier(int tier) {
            return tier >= 4 ? 3 : 1;
        }

        /** Радиус взрыва (оставлен как удобный алиас для impactRadius). */
        public float explosionRadius(Tank tank) {
            return impactRadius(tank);
        }

        /** Урон одного снаряда с учётом стата Ability и множителя 7-го тира. */
        public float damage(Tank tank) {
            int stat = tank != null ? Math.max(0, tank.bonus.ability) : 0;
            float result = baseDamage + damagePerAbilityLevel * stat;
            if (effectiveTier(tank) >= 7) {
                result *= tier7DamageMultiplier;
            }
            return result;
        }

        /** Можно ли вообще кастовать способность при текущем состоянии танка. */
        @Override
        public boolean canCast(Player player, Tank tank, AbilityState state) {
            return effectiveTier(tank) > 0;
        }

        /** Double cast включается только на 12-м эффективном тире. */
        @Override
        public boolean supportsDoubleCast(Tank tank) {
            return effectiveTier(tank) >= 12;
        }

        /** Радиус взрыва в мировых единицах: 3.5 тайла базово, 6 тайлов на 7+ тире. */
        @Override
        public float impactRadius(Tank tank) {
            float tiles = effectiveTier(tank) >= 7 ? tier7ImpactRadiusTiles : baseImpactRadiusTiles;
            return tiles * tileSize();
        }

        // -----------------------------------------------------------------
        // 7. Каст способности
        // -----------------------------------------------------------------

        /**
         * Запускает снаряды в сторону aimX/aimY.
         *
         * Алгоритм:
         *  1. Проверяем игрока, танк и живой юнит.
         *  2. Считаем направление на курсор и ограничиваем дальность общим
         *     ability-радиусом (AbilityTuning.actionRadius()).
         *  3. Определяем количество снарядов, разброс, урон, радиус и размер.
         *  4. Для каждого снаряда вычисляем угол, скорость и время жизни,
         *     создаём снаряд и проигрываем звук выстрела (1 снаряд = 1 звук).
         *  5. Проигрываем стартовый визуальный эффект у юнита.
         */
        @Override
        public boolean cast(Player player, Tank tank, AbilityState state, float aimX, float aimY) {
            if (player == null || tank == null) return false;
            Unit unit = player.unit();
            if (unit == null || unit.dead() || !unit.isValid()) return false;

            int tier = effectiveTier(tank);
            if (tier <= 0) return false;

            float dx = aimX - unit.x;
            float dy = aimY - unit.y;
            float maxRange = actionRadius(tank);
            float distance = (float) Math.sqrt(dx * dx + dy * dy);

            float baseAngle;
            if (distance < EPS) {
                // Курсор практически в центре юнита — стреляем по направлению взгляда
                // на максимальную дальность.
                baseAngle = unit.rotation;
                distance = maxRange;
            } else {
                baseAngle = Angles.angle(dx, dy);
            }

            float travelDistance = Mathf.clamp(distance, MIN_TRAVEL_DISTANCE, maxRange);

            int count = projectileCountForTier(tier);
            float spread = tier >= 4 ? SPREAD_DEGREES : 0f;
            float damage = damage(tank);
            float radius = impactRadius(tank);
            float size = tier >= 7 ? tier7SizeMultiplier : 1f;

            for (int i = 0; i < count; i++) {
                float angle = baseAngle;
                if (count > 1) {
                    // Распределяем снаряды симметрично вокруг базового угла.
                    angle += (i - (count - 1) / 2f) * spread;
                }

                addProjectile(createProjectile(unit, player, tier, angle,
                        travelDistance, damage, radius, size));
                // Звук выстрела на каждый снаряд: 3 снаряда = 3 звука.
                AbilityManager.broadcastSound(Sounds.shootMissileShort, unit.x, unit.y, 0.8f, 1f);
            }

            AbilityManager.broadcastEffect(Fx.fireHit, unit.x, unit.y, baseAngle, FIRE_COLOR);
            AbilityManager.broadcastEffect(Fx.fire, unit.x, unit.y, baseAngle, HIT_COLOR);
            return true;
        }

        /** Создаёт снаряд с нужным направлением, временем жизни и параметрами урона. */
        private static Projectile createProjectile(Unit unit, Player player, int tier, float angle,
                                                   float travelDistance, float damage, float radius, float size) {
            float vx = Angles.trnsx(angle, PROJECTILE_SPEED);
            float vy = Angles.trnsy(angle, PROJECTILE_SPEED);
            float life = Math.max(4f, travelDistance / Math.max(0.01f, PROJECTILE_SPEED));
            return new Projectile(
                    unit.x, unit.y, vx, vy, life,
                    damage, radius, size, tier, player,
                    FireballAbility::explodeFireball
            );
        }

        /**
         * Публичная точка создания огня на земле (используется при взрыве 12-го тира).
         * Проверка тира оставлена для явности и обратной совместимости.
         */
        public void spawnBurningGround(Player player, float x, float y, int tier) {
            if (tier < 12) return;
            createBurningGround(player, x, y);
        }

        // -----------------------------------------------------------------
        // 8. Жизненный цикл: обновление мира и очистка
        // -----------------------------------------------------------------

        /** Глобальный тик способности: двигаем снаряды и обновляем зоны горения. */
        @Override
        public void update(float deltaTicks) {
            float delta = Math.max(0f, deltaTicks);
            updateProjectiles(delta);
            updateBurningGrounds(delta);
        }

        /**
         * Вызывается при смерти/сбросе жизни игрока.
         * Удаляем только эффекты, принадлежащие этому игроку; чужие снаряды
         * и зоны продолжают существовать.
         */
        @Override
        public void onRemoved(Player player, Tank tank) {
            if (player == null) return;
            String uuid = player.uuid();
            if (uuid == null) return;

            for (int i = projectiles.size - 1; i >= 0; i--) {
                Projectile p = projectiles.get(i);
                if (p == null || uuid.equals(p.ownerUuid)) projectiles.remove(i);
            }
            for (int i = burningGrounds.size - 1; i >= 0; i--) {
                BurningGround g = burningGrounds.get(i);
                if (g == null || uuid.equals(g.ownerUuid)) burningGrounds.remove(i);
            }
        }

        /** Активные снаряды (для тестов/отладки). */
        public static Seq<Projectile> projectiles() {
            return projectiles;
        }

        /** Активные зоны горения (для тестов/отладки). */
        public static Seq<BurningGround> burningGrounds() {
            return burningGrounds;
        }

        /** Полностью очищает все временные эффекты Fireball. */
        public static void clearEffects() {
            projectiles.clear();
            burningGrounds.clear();
        }

        private static void addProjectile(Projectile projectile) {
            if (projectile != null) projectiles.add(projectile);
        }

        private static void addBurningGround(BurningGround ground) {
            if (ground == null) return;
            burningGrounds.add(ground);
            ground.spawnCreateFx();
        }

        /** Двигает снаряды; по истечении жизни они сами вызывают explodeFireball. */
        private static void updateProjectiles(float delta) {
            for (int i = projectiles.size - 1; i >= 0; i--) {
                Projectile projectile = projectiles.get(i);
                if (projectile == null) {
                    projectiles.remove(i);
                    continue;
                }

                boolean alive = projectile.update(delta);
                if (alive && Mathf.chance(0.35f)) {
                    // Небольшой огненный след, видимый всем игрокам.
                    AbilityManager.broadcastEffect(Fx.fire, projectile.x, projectile.y, 0f, HIT_COLOR);
                }
                if (!alive) {
                    projectiles.remove(i);
                }
            }
        }

        /** Обновляет зоны горения и удаляет завершённые. */
        private static void updateBurningGrounds(float delta) {
            for (int i = burningGrounds.size - 1; i >= 0; i--) {
                BurningGround ground = burningGrounds.get(i);
                if (ground == null) {
                    burningGrounds.remove(i);
                    continue;
                }
                if (!ground.update(delta)) {
                    burningGrounds.remove(i);
                }
            }
        }

        // -----------------------------------------------------------------
        // 9. Взрыв снаряда
        // -----------------------------------------------------------------

        /**
         * Колбэк, который снаряд вызывает по истечении времени жизни.
         * Порядок: визуал -> звук -> урон игрокам -> урон фигурам -> огонь (12 тир).
         */
        public static void explodeFireball(Projectile projectile) {
            if (projectile == null) return;

            Player owner = resolveOwner(projectile.owner, projectile.ownerUuid);
            Tank ownerTank = owner != null ? System.tanks.get(owner.uuid()) : null;

            playExplosionFx(projectile);
            playExplosionSound(projectile);

            damagePlayers(projectile, owner, ownerTank);
            damageShapes(projectile, owner);

            if (projectile.tier >= 12) {
                createBurningGround(owner, projectile.x, projectile.y);
            }
        }

        /** Визуальные эффекты взрыва для всех игроков. */
        private static void playExplosionFx(Projectile projectile) {
            AbilityManager.broadcastEffect(Fx.fireHit, projectile.x, projectile.y, 0f, HIT_COLOR);
            AbilityManager.broadcastEffect(Fx.explosion, projectile.x, projectile.y, 0f, FIRE_COLOR);
            if (projectile.size > 1.1f) {
                // Усиленный снаряд 7-го тира получает дополнительный эффект.
                AbilityManager.broadcastEffect(Fx.sparkExplosion, projectile.x, projectile.y, 0f, HIT_COLOR);
            }
        }

        /** Звук взрыва: на 7+ тире используется более тяжёлый вариант. */
        private static void playExplosionSound(Projectile projectile) {
            if (projectile.tier < 7) {
                AbilityManager.broadcastSound(Sounds.explosion, projectile.x, projectile.y, 0.85f, 1f);
            } else {
                AbilityManager.broadcastSound(Sounds.blockExplodeFlammable, projectile.x, projectile.y, 1f, 1f);
            }
        }

        // -----------------------------------------------------------------
        // 10. Урон по игрокам и фигурам
        // -----------------------------------------------------------------

        /**
         * Наносит урон вражеским игрокам в радиусе взрыва.
         * Радиус учитывает половину hitSize юнита (unitPad).
         * За урон по вражескому игроку владелец получает заряд супера.
         * Если юнит погиб — засчитываем убийство через System.onPlayerKilled.
         */
        private static void damagePlayers(Projectile projectile, Player owner, Tank ownerTank) {
            if (owner == null || Groups.player == null) return;
            float reach = projectile.radius + 8f;

            for (Player player : Groups.player) {
                if (player == null || player == owner) continue;
                if (player.uuid() != null && player.uuid().equals(owner.uuid())) continue;
                if (player.team() == owner.team()) continue;

                Unit unit = player.unit();
                if (unit == null || unit.dead() || !unit.isValid()) continue;

                float unitPad = Math.max(0f, unit.hitSize * 0.5f);
                if (!within(unit.x, unit.y, projectile.x, projectile.y, reach + unitPad)) continue;

                unit.damage(projectile.damage);
                if (ownerTank != null) {
                    AbilityCharge.addFromAttack(owner, ownerTank);
                }
                if (unit.dead() || !unit.isValid()) {
                    System.onPlayerKilled(owner, player);
                }
            }
        }

        /**
         * Наносит урон фигурам в радиусе взрыва.
         * Радиус увеличен на один тайл, чтобы учитывать размер фигуры.
         */
        private static void damageShapes(Projectile projectile, Player owner) {
            if (owner == null || System.activeShapes == null) return;
            float reach = projectile.radius + tileSize();

            for (int i = System.activeShapes.size - 1; i >= 0; i--) {
                Shape shape = System.activeShapes.get(i);
                if (shape == null || shape.tile == null) continue;
                if (within(shape.tile.worldx(), shape.tile.worldy(),
                        projectile.x, projectile.y, reach)) {
                    Shape.damage(shape, projectile.damage, owner);
                }
            }
        }

        // -----------------------------------------------------------------
        // 11. Вспомогательные методы мира
        // -----------------------------------------------------------------

        /** Создаёт и сразу добавляет зону горения (визуал создания играется в addBurningGround). */
        private static void createBurningGround(Player owner, float x, float y) {
            BurningGround ground = new BurningGround(
                    x, y,
                    BURNING_RADIUS_TILES * tileSize(),
                    BURNING_DURATION,
                    owner
            );
            addBurningGround(ground);
        }

        /**
         * Ищет актуального владельца эффекта.
         * Сначала используем объект Player, если он ещё в игре; иначе ищем по UUID
         * (например, после переподключения).
         */
        private static Player resolveOwner(Player owner, String uuid) {
            if (owner != null && owner.isAdded()) return owner;
            if (uuid != null && Groups.player != null) {
                for (Player player : Groups.player) {
                    if (player != null && uuid.equals(player.uuid())) return player;
                }
            }
            return owner;
        }

        /** Размер тайла с безопасным fallback для тестов/ранней инициализации. */
        private static float tileSize() {
            return Vars.tilesize > 0 ? Vars.tilesize : FALLBACK_TILE_SIZE;
        }

        /** Проверка попадания точки в круг радиуса reach. */
        private static boolean within(float px, float py, float cx, float cy, float reach) {
            float dx = px - cx;
            float dy = py - cy;
            return dx * dx + dy * dy <= reach * reach;
        }

        // -----------------------------------------------------------------
        // 12. Тестовый помощник для /testability*
        // -----------------------------------------------------------------

        /**
         * Настраивает игроку Fireball нужного тира для проверки:
         * выдаёт исследования, стат Ability, выбор способности, полный заряд
         * и проигрывает заметный эффект. Используется командами /testability1|4|7|12.
         */
        public static boolean configureForTests(Player player, int abilityStat) {
            if (player == null) return false;
            Tank tank = System.tanks.get(player.uuid());
            if (tank == null) return false;

            ensureResearch(tank, RESEARCH_ID);
            if (abilityStat >= 4) ensureResearch(tank, TIER1_RESEARCH_ID);
            if (abilityStat >= 7) ensureResearch(tank, TIER2_RESEARCH_ID);
            if (abilityStat >= 12) ensureResearch(tank, TIER3_RESEARCH_ID);
            if (!tank.researchAbilities.contains(ID)) {
                tank.researchAbilities.add(ID);
            }

            tank.level = Math.max(tank.level, AbilityTuning.MIN_LEVEL);
            tank.bonus.ability = Math.max(0, abilityStat);

            AbilityDefinition definition = AbilityRegistry.get(ID);
            if (definition == null) return false;

            AbilityState state = tank.abilityState;
            if (state == null) state = tank.abilityState = new AbilityState();
            state.reset();
            state.selectedId = definition.id;
            tank.superCharge = AbilityTuning.MAX_CHARGE;
            state.awaitingSecondCast = false;
            state.cooldown = 0f;
            state.fullFxShown = true;
            tank.abilityItem = definition.item();
            definition.onSelected(player, tank);
            AbilityItemSync.sync(player, tank);

            Unit unit = player.unit();
            if (unit != null && !unit.dead()) {
                AbilityManager.broadcastEffect(Fx.sparkExplosion, unit.x, unit.y, 0f, HIT_COLOR);
                AbilityManager.broadcastEffect(Fx.fireHit, unit.x, unit.y, 0f, FIRE_COLOR);
            }
            return true;
        }

        /** Добавляет узел исследования, если его ещё нет. */
        private static void ensureResearch(Tank tank, String id) {
            if (tank != null && id != null && !tank.researches.contains(id)) {
                tank.researches.add(id);
            }
        }

        // -----------------------------------------------------------------
        // 13. Вложенный класс: снаряд Fireball
        // -----------------------------------------------------------------

        /**
         * Простой логический снаряд без физики Mindustry:
         *  - движется по прямой с постоянной скоростью;
         *  - хранит время жизни и параметры взрыва;
         *  - по окончании жизни вызывает onExpire (взрыв).
         *
         * Один экземпляр = один снаряд. Для 3 снарядов создаются 3 экземпляра.
         */
        public static class Projectile {
            /** Текущая позиция в мировых координатах. */
            public float x;
            public float y;
            /** Скорость по осям (мировые единицы за тик). */
            public float vx;
            public float vy;
            /** Оставшееся время жизни в тиках. */
            public float life;
            /** Полное время жизни (для прогресса/отладки). */
            public float maxLife;
            /** Урон при взрыве. */
            public float damage;
            /** Радиус взрыва в мировых единицах. */
            public float radius;
            /** Визуальный/логический размер (множитель 7-го тира). */
            public float size;
            /** Эффективный тир на момент каста. */
            public int tier = 1;
            /** Игрок-владелец. */
            public Player owner;
            /** UUID владельца на случай, если объект Player станет недоступен. */
            public String ownerUuid;
            /** Колбэк взрыва; обнуляется после вызова, чтобы взрыв был ровно один. */
            public Consumer<Projectile> onExpire;

            /** Пустой конструктор для тестов/ручного создания. */
            public Projectile() {}

            public Projectile(float x, float y, float vx, float vy, float life,
                              float damage, float radius, float size, int tier,
                              Player owner, Consumer<Projectile> onExpire) {
                this.x = x;
                this.y = y;
                this.vx = vx;
                this.vy = vy;
                this.life = life;
                this.maxLife = life;
                this.damage = damage;
                this.radius = radius;
                this.size = size;
                this.tier = tier;
                this.owner = owner;
                this.ownerUuid = owner != null ? owner.uuid() : null;
                this.onExpire = onExpire;
            }

            /**
             * Продвигает снаряд на delta тиков.
             * Возвращает true, пока снаряд жив; при достижении конца жизни
             * вызывает explode() и возвращает false.
             */
            public boolean update(float delta) {
                if (life <= 0f) return false;

                float step = Math.min(delta, life);
                x += vx * step;
                y += vy * step;
                life -= step;

                if (life <= 0f) {
                    explode();
                    return false;
                }
                return true;
            }

            /** Однократно вызывает колбэк взрыва. */
            public void explode() {
                if (onExpire == null) return;
                Consumer<Projectile> callback = onExpire;
                onExpire = null;
                callback.accept(this);
            }

            /** Прогресс полёта от 0 до 1 (для визуала/отладки). */
            public float progress() {
                return maxLife <= 0f ? 1f : Mathf.clamp(1f - life / maxLife, 0f, 1f);
            }
        }

        // -----------------------------------------------------------------
        // 14. Вложенный класс: горящая земля (12-й тир)
        // -----------------------------------------------------------------

        /**
         * Зона горения, оставленная взрывом на 12-м тире.
         *
         * Что делает:
         *  - периодически применяет ванильный статус melting всем юнитам в радиусе;
         *  - периодически наносит урон фигурам в радиусе;
         *  - отслеживает вражеских игроков в зоне и начисляет владельцу заряд супера;
         *  - засчитывает убийства от остаточного melting даже после окончания огня;
         *  - проигрывает визуал всем игрокам.
         *
         * Поля radius/duration/shapeDamagePerSecond/tickInterval публичные,
         * чтобы их можно было настраивать без изменения логики.
         */
        public static class BurningGround {
            /** Позиция центра зоны. */
            public float x;
            public float y;
            /** Радиус зоны в мировых единицах. */
            public float radius = 64f;
            /** Полное время жизни в секундах. */
            public float duration = 5f;
            /** Урон фигурам в секунду. */
            public float shapeDamagePerSecond = 14f;
            /** Интервал между тиками урона/заряда в секундах. */
            public float tickInterval = 0.5f;

            /** Оставшееся время жизни в секундах. */
            public float remaining;
            public Player owner;
            public String ownerUuid;

            /** Сколько тиков после потухания ещё ждём смерть от остаточного melting. */
            private static final float LINGER_TICKS = 60f;
            /** Период применения статуса melting в тиках. */
            private static final float STATUS_INTERVAL = 10f;
            /** Длительность статуса melting при каждом применении. */
            private static final float MELTING_DURATION = 45f;
            /** Период фонового визуала в тиках. */
            private static final float FX_INTERVAL = 7f;

            private float tickTimer;
            private float statusTimer;
            private float fxTimer;
            private float lingerTimer = LINGER_TICKS;
            /** Юниты-жертвы, смерть которых нужно засчитать владельцу. */
            private final ObjectMap<Unit, Player> trackedVictims = new ObjectMap<>();

            public BurningGround(float x, float y, float radius, float duration, Player owner) {
                this.x = x;
                this.y = y;
                this.radius = radius;
                this.duration = duration;
                this.remaining = duration;
                this.owner = owner;
                this.ownerUuid = owner != null ? owner.uuid() : null;
            }

            /** Пустой конструктор для тестов/ручного создания. */
            public BurningGround() {}

            /**
             * Обновляет зону на deltaTicks тиков.
             * Возвращает true, пока зона (или её linger-фаза) ещё активна.
             */
            public boolean update(float deltaTicks) {
                float delta = Math.max(0f, deltaTicks);
                if (remaining <= 0f) {
                    return updateLinger(delta);
                }

                remaining -= delta / 60f;

                statusTimer -= delta;
                if (statusTimer <= 0f) {
                    statusTimer = STATUS_INTERVAL;
                    applyMelting();
                }

                tickTimer -= delta;
                if (tickTimer <= 0f) {
                    tickTimer = Math.max(1f, tickInterval * 60f);
                    burnTick();
                }

                fxTimer -= delta;
                if (fxTimer <= 0f) {
                    fxTimer = FX_INTERVAL;
                    spawnAmbientFx();
                }

                trackDeaths();

                if (remaining <= 0f) {
                    lingerTimer = LINGER_TICKS;
                    return updateLinger(delta);
                }
                return true;
            }

            /** Дожидается смертей от остаточного melting, не нанося нового урона. */
            private boolean updateLinger(float delta) {
                if (trackedVictims.isEmpty()) return false;
                lingerTimer -= delta;
                trackDeaths();
                return !trackedVictims.isEmpty() && lingerTimer > 0f;
            }

            public boolean isFinished() {
                return remaining <= 0f;
            }

            /** Накладывает ванильный melting на всех юнитов в радиусе зоны. */
            private void applyMelting() {
                if (StatusEffects.melting == null || Groups.unit == null) return;
                Player ownerPlayer = resolveOwner();
                float reach = radius + 8f;

                for (Unit unit : Groups.unit) {
                    if (unit == null || unit.dead() || !unit.isValid()) continue;
                    if (!within(unit.x, unit.y, x, y, reach)) continue;

                    unit.apply(StatusEffects.melting, MELTING_DURATION);
                    Player victim = unit.getPlayer();
                    if (victim != null && ownerPlayer != null && isEnemy(ownerPlayer, victim)) {
                        trackedVictims.put(unit, victim);
                    }
                }
            }

            /** Один тик урона: фигуры горят всегда, игроки дают заряд владельцу. */
            private void burnTick() {
                Player ownerPlayer = resolveOwner();
                // Огонь жжёт всё в радиусе даже без владельца.
                burnShapes(ownerPlayer);
                if (ownerPlayer != null) {
                    chargeAndTrackEnemies(ownerPlayer);
                }
            }

            /** Наносит урон всем фигурам в радиусе зоны. */
            private void burnShapes(Player ownerPlayer) {
                Seq<Shape> shapes = System.activeShapes;
                if (shapes == null) return;

                float damage = shapeDamagePerSecond * Math.max(0.05f, tickInterval);
                float reach = radius + tileSize();

                for (int i = shapes.size - 1; i >= 0; i--) {
                    Shape shape = shapes.get(i);
                    if (shape == null || shape.tile == null) continue;
                    if (within(shape.tile.worldx(), shape.tile.worldy(), x, y, reach)) {
                        Shape.damage(shape, damage, ownerPlayer);
                    }
                }
            }

            /** Начисляет заряд владельцу за врагов в зоне и запоминает их для убийств. */
            private void chargeAndTrackEnemies(Player ownerPlayer) {
                Tank ownerTank = System.tanks.get(ownerPlayer.uuid());
                if (ownerTank == null || Groups.player == null) return;

                float reach = radius + 8f;
                for (Player player : Groups.player) {
                    if (player == null || player == ownerPlayer) continue;
                    Unit unit = player.unit();
                    if (unit == null || unit.dead() || !unit.isValid()) continue;
                    if (!within(unit.x, unit.y, x, y, reach)) continue;
                    if (!isEnemy(ownerPlayer, player)) continue;

                    trackedVictims.put(unit, player);
                    AbilityCharge.addFromAttack(ownerPlayer, ownerTank);
                }
            }

            /** Засчитывает смерти отслеживаемых жертв (включая linger-фазу). */
            private void trackDeaths() {
                if (trackedVictims.isEmpty()) return;
                Player ownerPlayer = resolveOwner();

                for (Unit unit : trackedVictims.keys().toSeq()) {
                    Player victim = trackedVictims.get(unit);
                    if (unit != null && !unit.dead() && unit.isValid()) continue;
                    trackedVictims.remove(unit);
                    if (ownerPlayer != null && victim != null && isEnemy(ownerPlayer, victim)) {
                        System.onPlayerKilled(ownerPlayer, victim, unit);
                    }
                }
            }

            /** Враг ли other для ownerPlayer (учитываем и команду, и UUID). */
            private boolean isEnemy(Player ownerPlayer, Player other) {
                if (ownerPlayer == null || other == null || other == ownerPlayer) return false;
                String ownerId = ownerPlayer.uuid();
                String otherId = other.uuid();
                if (ownerId != null && ownerId.equals(otherId)) return false;
                return ownerPlayer.team() != other.team();
            }

            /** Фоновые искры/дым внутри зоны (видны всем игрокам). */
            private void spawnAmbientFx() {
                float angle = Mathf.random(360f);
                float dist = Mathf.random(radius);
                float rad = angle * Mathf.degRad;
                float fx = x + Mathf.cos(rad) * dist;
                float fy = y + Mathf.sin(rad) * dist;

                AbilityManager.broadcastEffect(Fx.fire, fx, fy, angle, FIRE_COLOR);
                if (Mathf.chance(0.35f)) {
                    AbilityManager.broadcastEffect(Fx.fireSmoke, fx, fy, angle, HIT_COLOR);
                }
            }

            /** Разовый визуал при создании зоны (виден всем игрокам). */
            public void spawnCreateFx() {
                AbilityManager.broadcastEffect(Fx.fireHit, x, y, 0f, FIRE_COLOR);
                AbilityManager.broadcastEffect(Fx.burning, x, y, 0f, FIRE_COLOR);
                for (int i = 0; i < 6; i++) {
                    float angle = i * 60f;
                    float rad = angle * Mathf.degRad;
                    AbilityManager.broadcastEffect(Fx.fire,
                            x + Mathf.cos(rad) * radius * 0.6f,
                            y + Mathf.sin(rad) * radius * 0.6f,
                            angle,
                            FIRE_COLOR);
                }
            }

            /** Находит актуального владельца зоны (или возвращает сохранённую ссылку). */
            public Player resolveOwner() {
                Player resolved = FireballAbility.resolveOwner(owner, ownerUuid);
                if (resolved != null) owner = resolved;
                return resolved;
            }
        }
    }
}