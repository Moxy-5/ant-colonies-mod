package com.antcolonies.savanna.bee;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.savanna.animal.HoneyBeeEntity;
import com.antcolonies.savanna.animal.HoneyBeeEntity.Role;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;

/**
 * The real bees a hive sends out (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 3): what a player near a
 * wild hive sees of its life. By day (6:30 to 18:00) and dry, a hive in the hive book within {@link #NEAR} blocks of a
 * player has a few bees out ({@link #quota}: 4, 6 or 8 by its comb), at most {@link #CAP} for all the hives near any
 * one player together, the nearest hive first; one comes out a second until it has its share. At dusk, in rain, with
 * no player near or over its share, its bees are called home and go in; one more than {@link #GONE} blocks from every
 * player is simply gone. The bees are never saved: a hive loaded again sends new ones.
 *
 * <p>Its share, guards first: 1 guard on a young hanging comb, 2 on a bigger one or a hollow's apron; 2 drones from a
 * mature hive in the afternoon (14:00 to 17:00); 1 water carrier in the hot hours when it knows water; the rest
 * foragers, when it knows flowers. Spectators count as players here: the bees are looks only (the plan said "not a
 * spectator" at first; the user explores in spectator, 2026-12-08, my pick).
 *
 * <p>An angry hive (stage 4, {@link HiveDefence}) comes before every other near its swarm's target, at any hour and in
 * any weather: it keeps {@link #DEFENDERS} stingers out of its swarm's cloud (each one bee fewer in the cloud), within
 * the same cap, and its other bees are called home.
 */
public final class HiveBees {
    /** How often the hives' bees are looked at (ticks). */
    static final int EVERY = 20;
    /** A hive sends bees within this many blocks of a player; the bees of all the hives near one player, at most this many. */
    public static final int NEAR = 32, CAP = 10;
    /** A bee this far from every player is gone. */
    static final int GONE = 48;
    /** Out from 6:30 to 18:00 (the day clock). */
    static final long OUT_FROM = 500, OUT_TO = 12000;
    /** Drones fly from 14:00 to 17:00. */
    static final long DRONES_FROM = 8000, DRONES_TO = 11000;
    /** An angry hive's stingers out at once (the card's 4 to 6; my pick, within the cap). */
    public static final int DEFENDERS = 4;

    private static final Map<ServerLevel, Map<Long, List<HoneyBeeEntity>>> OUT = new WeakHashMap<>();
    /** The queens kept on opened hollows (stage 5), by their hive. */
    private static final Map<ServerLevel, Map<Long, com.antcolonies.savanna.animal.HoneyBeeQueenEntity>> QUEENS = new WeakHashMap<>();

    private HiveBees() {
    }

    /** The bees a hive of this much comb has out (a share of its foragers and guards). */
    public static int quota(int comb) {
        return comb <= 2 ? 4 : comb <= 4 ? 6 : 8;
    }

    /** Whether a hive's bees are out now: by day and not in rain at the hive. */
    public static boolean out(ServerLevel level, BlockPos hive) {
        long time = Math.floorMod(HiveBook.clock(level, hive), 24000L);
        if (time < OUT_FROM || time >= OUT_TO) {
            return false;
        }
        return !(level.isRaining() && level.getBiome(hive).value().getPrecipitationAt(hive) == Biome.Precipitation.RAIN);
    }

    /** What this hive wants out now, by job (each at most as many as its quota allows, guards first). */
    static Map<Role, Integer> wants(ServerLevel level, Hive h, boolean hollow) {
        Map<Role, Integer> want = new EnumMap<>(Role.class);
        int left = quota(h.comb);
        int guards = Math.min(left, hollow || h.comb > 2 ? 2 : 1);
        want.put(Role.GUARD, guards);
        left -= guards;
        long time = Math.floorMod(HiveBook.clock(level, h.pos), 24000L);
        int drones = h.comb >= HiveLife.MATURE && time >= DRONES_FROM && time < DRONES_TO ? Math.min(left, 2) : 0;
        want.put(Role.DRONE, drones);
        left -= drones;
        int water = HoneyBeeEntity.hot(level, h.pos) && h.water != null ? Math.min(left, 1) : 0;
        want.put(Role.WATER, water);
        left -= water;
        want.put(Role.FORAGER, h.spots.isEmpty() ? 0 : left);
        return want;
    }

    /** A hive near players: its upper block, its page (none for a broken hive whose swarm is out), its swarm when angry. */
    private record Near(BlockPos pos, @javax.annotation.Nullable Hive hive, @javax.annotation.Nullable com.antcolonies.savanna.animal.AngryBeeSwarm swarm,
            double far, List<ServerPlayer> players) {
    }

    /** The time the hives' sending has taken since the last ask (nanoseconds; the cost test reads it). */
    private static long spent;

    /** The time the hives' sending has taken since the last ask (nanoseconds), and the count started again. */
    public static long spent() {
        long s = spent;
        spent = 0;
        return s;
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 7) {
            return;
        }
        long began = System.nanoTime();
        try {
            send(level);
            queens(level);
        } finally {
            spent += System.nanoTime() - began;
        }
    }

    private static void send(ServerLevel level) {
        Map<Long, List<HoneyBeeEntity>> out = OUT.computeIfAbsent(level, l -> new HashMap<>());
        List<ServerPlayer> players = level.players();
        for (List<HoneyBeeEntity> bees : out.values()) {
            bees.removeIf(b -> b.isRemoved() || !b.isAlive());
            for (HoneyBeeEntity b : bees) {
                if (players.stream().noneMatch(p -> p.distanceToSqr(b) <= GONE * GONE)) {
                    b.discard();
                }
            }
            bees.removeIf(HoneyBeeEntity::isRemoved);
        }
        out.values().removeIf(List::isEmpty);

        // the hives near a player, nearest first (angry ones before all), and each one's share under the cap of each player near it
        List<Near> near = new ArrayList<>();
        HiveBook book = HiveBook.get(level);
        java.util.Set<Long> angry = new java.util.HashSet<>();
        if (!players.isEmpty()) {
            for (HiveDefence.Angry a : HiveDefence.angry(level)) {
                List<ServerPlayer> by = new ArrayList<>();
                for (ServerPlayer p : players) {
                    if (p.distanceToSqr(a.swarm()) <= NEAR * NEAR) {
                        by.add(p);
                    }
                }
                angry.add(a.hive().asLong());
                if (!by.isEmpty()) {
                    near.add(new Near(a.hive(), book.at(a.hive()), a.swarm(), -1, by));
                }
            }
            for (Hive h : book.all()) {
                if (angry.contains(h.pos.asLong())) {
                    continue;
                }
                List<ServerPlayer> by = new ArrayList<>();
                double far = Double.MAX_VALUE;
                for (ServerPlayer p : players) {
                    double d = p.distanceToSqr(h.pos.getX() + 0.5, h.pos.getY() + 0.5, h.pos.getZ() + 0.5);
                    if (d <= NEAR * NEAR) {
                        by.add(p);
                        far = Math.min(far, d);
                    }
                }
                if (!by.isEmpty() && HiveBook.landReady(level, h.pos) && out(level, h.pos) && !HiveSmoke.smoked(level, h.pos)) {
                    near.add(new Near(h.pos, h, null, far, by));
                }
            }
        }
        near.sort(Comparator.comparingDouble(Near::far));
        Map<ServerPlayer, Integer> used = new HashMap<>();
        Map<Long, Integer> share = new HashMap<>();
        Map<Long, Map<Role, Integer>> wanted = new HashMap<>();
        for (Near n : near) {
            Map<Role, Integer> want;
            if (n.swarm != null) {
                want = new EnumMap<>(Role.class);
                want.put(Role.DEFENDER, n.swarm.chasing() ? DEFENDERS : 0);
            } else {
                want = wants(level, n.hive, level.getBlockState(n.pos).getBlock() instanceof CavityHiveBlock);
            }
            int all = want.values().stream().mapToInt(Integer::intValue).sum();
            for (ServerPlayer p : n.players) {
                all = Math.min(all, CAP - used.getOrDefault(p, 0));
            }
            all = Math.max(0, all);
            for (ServerPlayer p : n.players) {
                used.merge(p, all, Integer::sum);
            }
            share.put(n.pos.asLong(), all);
            wanted.put(n.pos.asLong(), want);
        }

        // over its share or not out now: the last sent go home (an angry hive's other bees before its stingers); under
        // it, one more comes out
        for (Map.Entry<Long, List<HoneyBeeEntity>> e : out.entrySet()) {
            int mine = share.getOrDefault(e.getKey(), 0);
            boolean mad = angry.contains(e.getKey());
            List<HoneyBeeEntity> busy = e.getValue().stream().filter(b -> !b.goingIn())
                    .sorted(Comparator.comparingInt(b -> mad && b.role() != Role.DEFENDER ? 1 : 0)).toList();
            for (int i = busy.size() - 1; i >= mine; i--) {
                busy.get(i).callHome();
            }
        }
        for (Near n : near) {
            long key = n.pos.asLong();
            int mine = share.get(key);
            List<HoneyBeeEntity> bees = out.computeIfAbsent(key, k -> new ArrayList<>());
            List<HoneyBeeEntity> busy = bees.stream().filter(b -> !b.goingIn()).toList();
            if (busy.size() >= mine) {
                continue;
            }
            Role role = next(wanted.get(key), busy);
            if (role == null) {
                continue;
            }
            if (role == Role.DEFENDER) {
                if (n.swarm == null || n.swarm.bees() <= 0) {
                    continue;
                }
                HoneyBeeEntity bee = HoneyBeeEntity.defender(level, SavannaEntities.HONEY_BEE.get(), n.pos, n.swarm);
                if (bee != null && level.addFreshEntity(bee)) {
                    bees.add(bee);
                    n.swarm.takeOne();
                }
                continue;
            }
            HoneyBeeEntity bee = HoneyBeeEntity.out(level, SavannaEntities.HONEY_BEE.get(), n.pos, role);
            if (bee != null && level.addFreshEntity(bee)) {
                bees.add(bee);
            }
        }
    }

    /**
     * Every opened live hollow whose stage has a queen's perch keeps its queen while a player (a spectator too) is within
     * {@link #NEAR} blocks (stage 5, part E): made if she is missing, gone past it. She sees to herself that her hive still
     * keeps her ({@code HoneyBeeQueenEntity}).
     */
    private static void queens(ServerLevel level) {
        Map<Long, com.antcolonies.savanna.animal.HoneyBeeQueenEntity> kept = QUEENS.computeIfAbsent(level, l -> new HashMap<>());
        kept.values().removeIf(q -> q.isRemoved());
        List<ServerPlayer> players = level.players();
        java.util.Set<Long> wanted = new java.util.HashSet<>();
        for (Hive h : HiveBook.get(level).all()) {
            if (!HiveBook.landReady(level, h.pos) || com.antcolonies.savanna.animal.HoneyBeeQueenEntity.perchOf(level, h.pos) == null) {
                continue;
            }
            boolean near = false;
            for (ServerPlayer p : players) {
                near |= p.distanceToSqr(h.pos.getX() + 0.5, h.pos.getY() + 0.5, h.pos.getZ() + 0.5) <= NEAR * NEAR;
            }
            if (!near) {
                continue;
            }
            wanted.add(h.pos.asLong());
            if (!kept.containsKey(h.pos.asLong())) {
                var q = com.antcolonies.savanna.animal.HoneyBeeQueenEntity.on(level, SavannaEntities.HONEY_BEE_QUEEN.get(), h.pos);
                if (q != null && level.addFreshEntity(q)) {
                    kept.put(h.pos.asLong(), q);
                }
            }
        }
        kept.entrySet().removeIf(e -> {
            if (!wanted.contains(e.getKey())) {
                e.getValue().discard();
                return true;
            }
            return false;
        });
    }

    /** The queen kept on the hive whose upper block is at {@code hive}, or null (the tests and the command). */
    @javax.annotation.Nullable
    public static com.antcolonies.savanna.animal.HoneyBeeQueenEntity queenOf(ServerLevel level, BlockPos hive) {
        var q = QUEENS.getOrDefault(level, Map.of()).get(hive.asLong());
        return q == null || q.isRemoved() ? null : q;
    }

    /** The job of the next bee out: the first whose want is not met, guards first. */
    static Role next(Map<Role, Integer> want, List<HoneyBeeEntity> busy) {
        for (Role r : new Role[] {Role.DEFENDER, Role.GUARD, Role.DRONE, Role.WATER, Role.FORAGER}) {
            long have = busy.stream().filter(b -> b.role() == r).count();
            if (have < want.getOrDefault(r, 0)) {
                return r;
            }
        }
        return null;
    }

    /** The bees out of a hive now (the tests and the command). */
    public static List<HoneyBeeEntity> outOf(ServerLevel level, BlockPos hive) {
        List<HoneyBeeEntity> bees = OUT.getOrDefault(level, Map.of()).getOrDefault(hive.asLong(), List.of());
        return bees.stream().filter(b -> !b.isRemoved()).toList();
    }
}
