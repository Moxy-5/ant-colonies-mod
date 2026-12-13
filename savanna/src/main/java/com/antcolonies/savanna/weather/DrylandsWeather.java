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
 * near or looking. Spectators count too (the user looks round that way). Nothing here is saved with the world.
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

    private static final Map<ServerLevel, List<TumbleweedEntity>> SENT = new WeakHashMap<>();

    private DrylandsWeather() {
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
