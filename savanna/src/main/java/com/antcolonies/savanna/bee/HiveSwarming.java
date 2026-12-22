package com.antcolonies.savanna.bee;

import javax.annotation.Nullable;

import com.antcolonies.savanna.animal.BeeSwarm;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveStage;
import com.antcolonies.savanna.block.hive.HiveModels;
import com.antcolonies.savanna.block.hive.HiveWall;
import com.antcolonies.savanna.block.hole.TreeHoleBlock;
import com.antcolonies.savanna.registry.HiveBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Swarming and leaving (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 6): what happens when a hive's sums
 * say a swarm or a leaving is due ({@link HiveLife#due}), a fire burns near it, or a swarm's cluster sees its morning.
 * The one place a hive's bees go out to a new home, whether a player sees it (a {@link BeeSwarm} flies) or not (the sums
 * put the new hive at its home at once).
 *
 * <ul>
 * <li><b>A swarm:</b> {@link HiveLife#SWARM_SHARE} of the bees and {@link HiveLife#SWARM_HONEY} of the honey go with the
 * old queen; the hive keeps its comb, the rest and a new queen ({@link HiveLife#swarmed}: its wall thins, its cups
 * go).</li>
 * <li><b>A leaving:</b> every bee and all the honey go; the comb is left empty ({@code abandoned}, an old home for a later
 * swarm) or, a small hanging comb, gone.</li>
 * <li><b>A cluster's morning:</b> the cluster (Neon's bivouac) goes whole to its new home, its block gone.</li>
 * </ul>
 * Seen (a player, a spectator too, within {@link #SEEN} blocks), a swarm or a leaving goes out between 9:00 and 15:00 and
 * dry (a fire's at once): it pours off, mills, clusters on a limb near by for a night, then flies to its home. Unseen it is
 * worked out at once: no cluster, the new hive put at its home with its numbers (or, with no home, lost).
 */
public final class HiveSwarming {
    /** A player this near a hive sees its swarm fly (blocks). */
    public static final int SEEN = 64;
    /** Swarms go out from 9:00 to 15:00 (the day clock). */
    public static final long FROM = 3000, TO = 9000;
    /** A cluster leaves the morning after it hangs, from 9:00 to 12:00. */
    static final long MORNING = 3000, MORNING_SPREAD = 3000;
    /** A fire this near a hive drives it out (blocks). */
    public static final int FIRE = 6;

    /**
     * Why a hive's bees go: a swarm of some of them (the comb kept), the whole colony leaving its comb (starving, robbed,
     * a fire), a cluster setting off, or the whole colony out of a hollow whose tree has fallen, or off a comb whose
     * limb is gone ({@code FELLED}: the comb gone with the wood, BUGS 626).
     */
    public enum Why {
        SWARM, LEAVE, CLUSTER, FELLED
    }

    private HiveSwarming() {
    }

    // ---------------------------------------------------------------- the hive book asks

    /** Whether a player (a spectator too) is within {@link #SEEN} blocks of the hive. */
    public static boolean watched(ServerLevel level, BlockPos hive) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(Vec3.atCenterOf(hive)) <= SEEN * SEEN) {
                return true;
            }
        }
        return false;
    }

    /** Whether a swarm flies now: from 9:00 to 15:00 and dry at the hive. */
    public static boolean flyingWeather(ServerLevel level, BlockPos hive) {
        long time = Math.floorMod(HiveBook.clock(level, hive), 24000L);
        if (time < FROM || time >= TO) {
            return false;
        }
        return !(level.isRaining() && level.getBiome(hive).value().getPrecipitationAt(hive) == Biome.Precipitation.RAIN);
    }

    /** Whether a fire (fire or soul fire, not a campfire: that is the honey hunter's smoke) burns within {@link #FIRE}. */
    public static boolean fireNear(ServerLevel level, BlockPos hive) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -FIRE; dx <= FIRE; dx++) {
            for (int dz = -FIRE; dz <= FIRE; dz++) {
                for (int dy = -FIRE; dy <= FIRE; dy++) {
                    p.set(hive.getX() + dx, hive.getY() + dy, hive.getZ() + dz);
                    if (level.getBlockState(p).is(BlockTags.FIRE)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * The tree a hollow stands in has fallen or slumped, its wood going from where the hollow stands
     * ({@code worldgen/TreePlacer.housedIn}, BUGS 626): the colony leaves whole, straight off to a new home (no cluster
     * on a tree that is coming down), and the comb goes with the wood; an old empty or raided comb just goes.
     */
    public static void felled(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof HiveBlock)) {
            return;
        }
        BlockPos upper = HiveBlock.upper(s) ? pos : pos.above();
        Hive h = HiveBook.get(level).at(upper);
        if (h != null) {
            go(level, h, Why.FELLED, watched(level, upper));
        }
        HiveBlock.take(level, upper);
    }

    /**
     * What a hanging comb hung from is gone (its limb chopped, burned, pushed away or blown up, or its tree falling; the
     * comb's block still stands): the colony leaves whole, straight off to a new home, as out of a felled hollow, and the
     * comb breaks and drops its wax. (Before, the comb popped and the colony was gone unseen, review R20-18.) A player
     * chopping the wood right over it angers it first ({@link HiveDefence#onBreak}).
     */
    public static void cutLoose(ServerLevel level, BlockPos upper, HiveBlock hive, BlockState state) {
        int wax = HiveHarvest.wax(hive, state);
        level.levelEvent(2001, upper, net.minecraft.world.level.block.Block.getId(state));
        felled(level, upper);
        if (wax > 0) {
            net.minecraft.world.level.block.Block.popResource(level, upper,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.HONEYCOMB, wax));
        }
    }

    /** A new home for a swarm setting out from {@code from} (the plan's numbers), or null. */
    @Nullable
    public static BlockPos findHome(ServerLevel level, BlockPos from) {
        return HiveHomes.home(level, from, level.getRandom());
    }

    /**
     * Where a swarm comes down to land on a hive (its comb's middle), at an empty tree hole (its mouth on the bark, where
     * the hollow it makes there will have it: {@link HiveSlots#mouth}), or at the spot a comb will hang.
     */
    public static Vec3 landingPoint(ServerLevel level, BlockPos upper) {
        if (level.getBlockState(upper).getBlock() instanceof HiveBlock) {
            return HiveDefence.middle(level, upper);
        }
        if (HiveHomes.emptyHole(level, upper)) {
            return HiveSlots.place(upper, HiveSlots.mouth(), HiveModels.quarterTurns(HiveHomes.hollowIn(level, upper, HiveWall.THINNED)));
        }
        return Vec3.atCenterOf(upper);
    }

    // ---------------------------------------------------------------- going out

    /** {@link #go(ServerLevel, Hive, Why, boolean, BlockPos, BlockPos)}, its cluster spot and home found by itself. */
    public static void go(ServerLevel level, Hive h, Why why, boolean seen) {
        go(level, h, why, seen, null, null);
    }

    /**
     * The hive {@code h} sends its swarm out (or leaves, or its cluster sets off): its page and block changed at once,
     * then, {@code seen}, a swarm pours off it to {@code cluster} (a cluster's own way: straight to {@code home}); else
     * the new hive is put at {@code home} by the sums. Null spots are found here (the tests give their own).
     */
    public static void go(ServerLevel level, Hive h, Why why, boolean seen, @Nullable BlockPos cluster, @Nullable BlockPos home) {
        BlockState was = level.getBlockState(h.pos);
        if (!(was.getBlock() instanceof HiveBlock block) || !HiveBlock.upper(was)) {
            return;
        }
        HiveBook book = HiveBook.get(level);
        Vec3 middle = HiveDefence.middle(level, h.pos);
        long when = h.time;
        double colony, honey;
        boolean all = why != Why.SWARM;
        // (leaving whole, the bees its wall shows now: those of an angry hive already in the air are drawn there)
        int drawn = all && !(block instanceof CavityHiveBlock) ? HiveSlots.shown(block, was).length : HiveSlots.launchers(block, was).length;
        if (why == Why.SWARM) {
            colony = h.bees * HiveLife.SWARM_SHARE;
            honey = h.honey * HiveLife.SWARM_HONEY;
            HiveLife.swarmed(h);
            book.setDirty();
            book.show(level, h);              // its cups gone, its wall thinned: one swap, the swarm bridges it
        } else {
            colony = h.bees;
            honey = h.honey;
            if (why == Why.CLUSTER || why == Why.FELLED) {
                book.forget(h.pos);
                HiveBlock.take(level, h.pos);
            } else {
                book.leaveEmpty(level, h);
            }
        }
        if (colony < HiveLife.GONE) {
            return;
        }
        if (seen) {
            if (why != Why.CLUSTER && why != Why.FELLED && cluster == null) {
                cluster = HiveHomes.cluster(level, h.pos, level.getRandom());
            }
            if (why == Why.CLUSTER || why == Why.FELLED || cluster == null) {
                cluster = null;
                if (home == null) {
                    home = findHome(level, h.pos);
                }
            }
            Direction f = was.getValue(HiveBlock.FACING);
            BeeSwarm.pour(level, h.pos, was, all, middle, new Vec3(f.getStepX(), 0, f.getStepZ()), Math.max(1, drawn), colony, honey, cluster, home);
        } else {
            settle(level, home != null ? home : findHome(level, h.pos), colony, honey, when);
        }
    }

    /** A swarm in the air unloaded with its land: it settles at its home by the sums (or, with none, is lost). */
    public static void settleBySums(ServerLevel level, @Nullable BlockPos home, double colony, double honey) {
        if (home != null) {
            settle(level, home, colony, honey, HiveBook.clock(level, home));
        }
    }

    private static void settle(ServerLevel level, @Nullable BlockPos home, double colony, double honey, long when) {
        if (home != null && HiveBook.landReady(level, home)) {
            found(level, home, colony, honey, when, false, false);
        }
    }

    /**
     * A swarm in the air reaches its spot ({@link BeeSwarm}): its hive put there thinned, for its bees to land on (a
     * cluster that leaves the next morning, or its new home). False when the spot is no longer free.
     */
    public static boolean arrive(ServerLevel level, BeeSwarm swarm, BlockPos at, boolean cluster) {
        if (!HiveBook.landReady(level, at)) {
            return false;
        }
        return found(level, at, swarm.colony(), swarm.honey(), HiveBook.clock(level, at), true, cluster) != null;
    }

    /** A swarm's bees have landed on its hive: the hive book judges its wall again (full for a cluster). */
    public static void landed(ServerLevel level, BlockPos at) {
        HiveBook book = HiveBook.get(level);
        Hive h = book.at(at);
        if (h != null) {
            h.landing = false;
            book.show(level, h);
        }
    }

    /**
     * A hive founded at {@code at} by a swarm of {@code colony} bees with {@code honey} kg, its clock from {@code when}: an
     * empty old comb taken over (its comb kept); an empty tree hole moved into, its two blocks swapped at once for a young
     * hollow ({@code stage_1}, no comb yet: the tree holes' step 4), so it leaves the holes' list; or a new comb
     * ({@code stage_0}) hung under the limb there; a cluster marked as one, leaving the next morning. Its wall thinned
     * while its swarm lands on it. Null when the spot is not free.
     */
    @Nullable
    static Hive found(ServerLevel level, BlockPos at, double colony, double honey, long when, boolean landing, boolean cluster) {
        HiveBook book = HiveBook.get(level);
        BlockState s = level.getBlockState(at);
        HiveWall wall = landing ? HiveWall.THINNED : HiveWall.FULL;
        int comb;
        if (!cluster && HiveHomes.emptyComb(level, at)) {
            HiveBlock hive = (HiveBlock) s.getBlock();
            comb = book.emptyComb(at);
            book.takeEmpty(at);
            HiveBook.restate(level, at, s, hive, HiveLife.stageFor(comb, hive instanceof CavityHiveBlock), wall);
        } else if (!cluster && HiveHomes.emptyHole(level, at)) {
            BlockState top = HiveHomes.hollowIn(level, at, wall);
            TreeHoleBlock.setPair(level, at, top, top.setValue(HiveBlock.HALF, DoubleBlockHalf.LOWER));
            if (!(level.getBlockState(at).getBlock() instanceof CavityHiveBlock)) {
                return null;
            }
            comb = 0;
        } else {
            if (!HiveHomes.free(level, at) || !HiveBlock.holds(level, at.above())) {
                return null;
            }
            Direction facing = Direction.from2DDataValue(level.getRandom().nextInt(4));
            if (HiveBlocks.HANGING_HIVE.get().put(level, at, HiveStage.STAGE_0, facing, wall, false) != null) {
                return null;
            }
            comb = 0;
        }
        Hive h = book.page(at);
        h.comb = comb;
        h.building = 0;
        h.bees = colony;
        h.honey = Math.min(honey, HiveLife.STORE[comb]);
        h.time = when;
        h.settledAt = when;
        h.cupsSince = Long.MIN_VALUE;
        h.robbed = 0;
        h.cuts = 0;
        h.bivouac = cluster;
        h.landing = landing;
        if (cluster) {
            long day = Math.floorDiv(when, 24000L);
            h.leaveAt = (day + 1) * 24000L + MORNING + level.getRandom().nextInt((int) MORNING_SPREAD);
        }
        book.setDirty();
        if (!landing) {
            book.show(level, h);
        }
        return h;
    }
}
