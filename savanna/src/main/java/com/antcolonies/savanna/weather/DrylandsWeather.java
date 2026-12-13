package com.antcolonies.savanna.weather;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.worldgen.DrylandsWind;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * What the drylands' wind sends past a player ({@code docs/plans/drylands-wind.md}): tumbleweeds, off the deadwood flats' bare ground
 * ({@link GroundBlocks#onFlats}). By day one sets off upwind of them about every half minute, more in a gust than in a lull; fewer at night, none in the rain,
 * and never more than {@link #MOST} near one player. They set off too far away to be seen coming up, and are gone once nobody is
 * near or looking. And on a clear day, from {@link #DEVILS_FROM} to {@link #DEVILS_TO}, two or three dust devils ({@link DustDevilEntity}) rise on the open pan in a player's
 * sight, never more than two at once, so far upwind and aside that most go past a few blocks off.
 * Spectators count too (the user looks round that way). Nothing here is saved with the world.
 */
public final class DrylandsWeather {
    /** The most tumbleweeds near one player, and how near that is (blocks); one this far from everybody is gone. */
    public static final int MOST = 5;
    static final double NEAR = 64, GONE = 76;
    /** They set off this far upwind: Minecraft draws one to about 55 blocks. With no bare ground there, from half as far on, out of view. */
    static final double FROM = 54, TO = 62;
    /** How far to either side of the wind's own line through the player. */
    private static final double ASIDE = 14;
    /** One in so many is a silver one. */
    static final int SILVER_ONE_IN = 4;
    /** After so long on its way, or held fast for so long, one goes as soon as nobody looks (ticks). */
    private static final int OLD = 1800, HELD = 900;
    private static final int EVERY = 20;

    /** The hours of the dust devils, 10:00 to 16:00 in the world's own time of day, and the most near one player at once. */
    public static final int DEVILS_FROM = 4000, DEVILS_TO = 10000, MOST_DEVILS = 2;
    /** How many rise near a player in those hours. */
    static final double DEVILS_A_DAY = 2.5;
    /** How far upwind of a player one rises, and how far aside (blocks). */
    static final double UPWIND = 10, UPWIND_TO = 34, BY = 5, BY_TO = 24;

    private static final Map<ServerLevel, List<TumbleweedEntity>> SENT = new WeakHashMap<>();
    private static final Map<ServerLevel, List<DustDevilEntity>> DEVILS = new WeakHashMap<>();

    private DrylandsWeather() {
    }

    /** Forgets every world's tumbleweeds and dust devils (the server stopped: each would keep its closed world in memory, BUGS 658). */
    public static void clear() {
        SENT.clear();
        DEVILS.clear();
    }

    /** How likely one sets off in a second of this wind: over a day's gusts and lulls one in about 30 seconds. */
    public static double chance(double gust) {
        return gust / 17;
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 11) {
            return;
        }
        List<TumbleweedEntity> sent = SENT.computeIfAbsent(level, l -> new ArrayList<>());
        List<ServerPlayer> players = level.players();
        for (TumbleweedEntity weed : sent) {
            if (!weed.isRemoved() && weed.state() != TumbleweedEntity.OPENING && done(weed, players)) {
                weed.discard();
            }
        }
        sent.removeIf(TumbleweedEntity::isRemoved);
        double chance = chance(DrylandsWind.gust(level.getGameTime(), level.getDayTime())) * (1 - level.getRainLevel(1));
        for (ServerPlayer player : players) {
            if (level.random.nextDouble() < chance) {
                send(level, player, sent, FROM, TO);
            }
        }
        List<DustDevilEntity> devils = DEVILS.computeIfAbsent(level, l -> new ArrayList<>());
        devils.stream().filter(DustDevilEntity::over).forEach(DustDevilEntity::discard); // (one whose land has stopped does not see to it itself)
        devils.removeIf(DustDevilEntity::isRemoved);
        double rises = devilChance(level.getDayTime(), level.isRaining() || level.getRainLevel(1) > 0);
        for (ServerPlayer player : players) {
            if (rises > 0 && level.random.nextDouble() < rises) {
                sendDevil(level, player, devils);
            }
        }
    }

    /** How likely a dust devil rises near a player in a second of this time of day. */
    public static double devilChance(long dayTime, boolean rain) {
        long time = Math.floorMod(dayTime, 24000L);
        return rain || time < DEVILS_FROM || time >= DEVILS_TO ? 0 : DEVILS_A_DAY * 20 / (DEVILS_TO - DEVILS_FROM);
    }

    /** One rises on open, level, bare ground upwind of a player and a little aside, unless two are near already or there is no such ground; null then. */
    @Nullable
    public static DustDevilEntity sendDevil(ServerLevel level, ServerPlayer player, List<DustDevilEntity> devils) {
        if (devils.stream().filter(d -> !d.isRemoved() && d.distanceToSqr(player) < NEAR * NEAR).count() >= MOST_DEVILS) {
            return null;
        }
        RandomSource random = level.random;
        double wx = DrylandsWind.x(level.getGameTime()), wz = DrylandsWind.z(level.getGameTime());
        for (int n = 0; n < 16; n++) {
            double back = Mth.lerp(random.nextDouble(), UPWIND, UPWIND_TO), aside = Mth.lerp(random.nextDouble(), BY, BY_TO) * (random.nextBoolean() ? 1 : -1);
            BlockPos at = top(level, player.getX() - wx * back - wz * aside, player.getZ() - wz * back + wx * aside);
            if (at == null || !openPan(level, at)) {
                continue;
            }
            DustDevilEntity devil = putDevil(level, at, Math.atan2(wz, wx) + (random.nextDouble() - 0.5) * 0.5);
            if (devil != null) {
                devils.add(devil);
            }
            return devil;
        }
        return null;
    }

    /** One rises this far upwind of a player and comes straight for them, on whatever ground is there (the command). */
    @Nullable
    public static DustDevilEntity sendDevilNow(ServerLevel level, ServerPlayer player, double back) {
        double wx = DrylandsWind.x(level.getGameTime()), wz = DrylandsWind.z(level.getGameTime());
        BlockPos at = top(level, player.getX() - wx * back, player.getZ() - wz * back);
        return at == null ? null : putDevil(level, at, Math.atan2(player.getZ() - at.getZ() - 0.5, player.getX() - at.getX() - 0.5));
    }

    /** Bare, level and open for three blocks round. */
    private static boolean openPan(ServerLevel level, BlockPos at) {
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                BlockPos there = top(level, at.getX() + dx, at.getZ() + dz);
                BlockState ground = there == null ? null : level.getBlockState(there.below());
                if (ground == null || Math.abs(there.getY() - at.getY()) > 1 || !GroundBlocks.onFlats(ground) && !GroundBlocks.driedPan(ground)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    private static DustDevilEntity putDevil(ServerLevel level, BlockPos at, double way) {
        DustDevilEntity devil = SavannaEntities.DUST_DEVIL.get().create(level);
        if (devil == null) {
            return null;
        }
        devil.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        devil.begin(devil.anySize(), devil.anyLife(), way);
        return level.addFreshEntity(devil) ? devil : null;
    }

    /** Whether one may go: nobody is near it, or it has been about for long and nobody looks its way. */
    public static boolean done(TumbleweedEntity weed, List<ServerPlayer> players) {
        boolean near = false, seen = false;
        for (ServerPlayer p : players) {
            double far = p.distanceTo(weed);
            near |= far < GONE;
            seen |= far < 8 || far < GONE && looks(p, weed.position());
        }
        return !near || !seen && (weed.tickCount > OLD || weed.heldInAll() > HELD);
    }

    /** Whether a spot may be in this player's picture (Minecraft's widest). */
    private static boolean looks(ServerPlayer player, Vec3 at) {
        return player.getLookAngle().dot(at.subtract(player.getEyePosition()).normalize()) > 0.35;
    }

    /** One sets off this far upwind of a player, unless enough are near already or there is no bare ground for it; null then. */
    @Nullable
    public static TumbleweedEntity send(ServerLevel level, ServerPlayer player, List<TumbleweedEntity> sent, double from, double to) {
        if (sent.stream().filter(w -> w.distanceToSqr(player) < NEAR * NEAR).count() >= MOST) {
            return null;
        }
        RandomSource random = level.random;
        double wx = DrylandsWind.x(level.getGameTime()), wz = DrylandsWind.z(level.getGameTime());
        for (int n = 0; n < 12; n++) {
            boolean far = n < 7;
            double back = far ? Mth.lerp(random.nextDouble(), from, to) : Mth.lerp(random.nextDouble(), from / 2, from);
            double aside = (random.nextDouble() * 2 - 1) * Math.min(ASIDE, from / 2);
            BlockPos at = top(level, player.getX() - wx * back - wz * aside, player.getZ() - wz * back + wx * aside);
            BlockState ground = at == null ? null : level.getBlockState(at.below());
            if (ground == null || !GroundBlocks.onFlats(ground) && !GroundBlocks.driedPan(ground) || !far && looks(player, Vec3.atCenterOf(at))) {
                continue;
            }
            TumbleweedEntity weed = put(level, at, random.nextInt(SILVER_ONE_IN) == 0);
            if (weed != null) {
                sent.add(weed);
            }
            return weed;
        }
        return null;
    }

    /** One just upwind of a player, on whatever the ground is there (the command, to look at one at once). */
    @Nullable
    public static TumbleweedEntity sendNow(ServerLevel level, ServerPlayer player, boolean silver) {
        double wx = DrylandsWind.x(level.getGameTime()), wz = DrylandsWind.z(level.getGameTime());
        BlockPos at = top(level, player.getX() - wx * 10, player.getZ() - wz * 10);
        return at == null ? null : put(level, at, silver);
    }

    @Nullable
    private static TumbleweedEntity put(ServerLevel level, BlockPos at, boolean silver) {
        TumbleweedEntity weed = SavannaEntities.TUMBLEWEED.get().create(level);
        if (weed == null) {
            return null;
        }
        weed.moveTo(at.getX() + 0.5, at.getY() + 0.05, at.getZ() + 0.5, 0, 0);
        weed.look(silver);
        return level.noCollision(weed) && level.addFreshEntity(weed) ? weed : null;
    }

    /** The block over a column's ground, under the open sky; null where the land is not loaded. */
    @Nullable
    private static BlockPos top(ServerLevel level, double x, double z) {
        BlockPos at = BlockPos.containing(x, level.getSeaLevel(), z);
        return level.isLoaded(at) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, at) : null;
    }
}
