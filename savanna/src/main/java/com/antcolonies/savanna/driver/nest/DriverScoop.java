package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.driver.DriverClips;
import com.antcolonies.savanna.driver.life.DriverRules;
import com.antcolonies.savanna.entity.DriverAntEntity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * How loose soil is taken up: who comes for it, where she stands, and how it goes into her arms hug by hug. What she has scooped
 * counts as lying on the pile until she lifts her load, so whoever is called away in between leaves nothing behind but the pile
 * as it was.
 */
final class DriverScoop {
    /** At most so many come for one pile; so many a digger calls. */
    static final int MOST_AT_ONE = 3;
    /** A digger calls when more cubes than this lie behind her that nobody comes for; again after so long (ticks). */
    static final int CALLS_AT = 12, CALLS_AGAIN = 300;
    /** Who is called comes from no farther than this (blocks). */
    private static final double HEARS = 16;
    /** Loose soil farther off than this nobody knows of who was not called (blocks). */
    private static final double SEES = 2.5;
    /** The hugs of {@code load}: the first, and from one to the next, as shares of the time till she lifts it (the film: 0.95 to 2.07 of 2.75 s). */
    private static final float FIRST = 0.345F, NEXT = 0.102F;
    private static final int HUGS = 5;
    /** Nobody loads nearer than this to another who loads, or to a digger (blocks). */
    private static final double APART = 0.28;
    /** So many places to stand at are tried. */
    private static final int TRIES = 40;

    private DriverScoop() {
    }

    /** One who comes for a pile: how much she will take, until when that holds, what she has in her arms already, and where she stands. */
    static final class Comer {
        final UUID ant;
        final int load;
        final boolean called;
        long until;
        int taken;
        @Nullable
        Vec3 stand;

        Comer(UUID ant, int load, boolean called, long until) {
            this.ant = ant;
            this.load = load;
            this.called = called;
            this.until = until;
        }
    }

    /** A load, by her size (cubes; 8 are one layer of 2 pixels over a whole block). */
    static int load(DriverAntEntity.Build build) {
        return switch (build) {
            case SMALL -> 6;
            case MEDIUM -> 10;
            case SOLDIER -> 16;
        };
    }

    /** How big it is drawn in her jaws, for her body (which is bigger or smaller itself). */
    static float drawn(DriverAntEntity.Build build) {
        return switch (build) {
            case SMALL -> 1.0F;
            case MEDIUM -> 1.25F;
            case SOLDIER -> 1.7F;
        };
    }

    /** Whether she sees to a pile unasked: a small one that is near it, alone, as soon as there is a load; all the others are called, or come when it is far too much. */
    static boolean unasked(DriverAntEntity ant, DriverHome.Pile pile) {
        boolean hers = ant.build() == DriverAntEntity.Build.SMALL && pile.comers.isEmpty() && ant.distanceToSqr(pile.at) < SEES * SEES;
        return pile.free() >= (hers ? load(ant.build()) : DriverHome.PILE_FULL);
    }

    /** From the middle of what she hugs to hers, for a medium one (the film: 2.9 pixels). */
    static double from(DriverAntEntity ant) {
        return 0.18 * (ant.build() == DriverAntEntity.Build.SMALL ? 0.6 : ant.build() == DriverAntEntity.Build.SOLDIER ? 1.5 : 1.0);
    }

    /** From her middle to the soil between her front feet ({@code clips.md}: 0.118 for a medium one, 0.070 for a small one). */
    static double mouth(DriverAntEntity.Build build) {
        return build == DriverAntEntity.Build.SMALL ? 0.070 : build == DriverAntEntity.Build.SOLDIER ? 0.19 : 0.118;
    }

    /** What she plays to take it up: a soldier has no {@code load}, she bites a lump out of it. */
    static String clip(DriverAntEntity ant) {
        return DriverClips.or(ant, "load", "pick_up");
    }

    /** When she has it, in ticks from {@link DriverAntEntity#act}. */
    static int liftsAt(DriverAntEntity ant) {
        return DriverClips.at(ant, clip(ant).equals("load") ? DriverClips.Moment.LOAD_UP : DriverClips.Moment.PICK_UP);
    }

    /** When she draws soil to her: a tick for each hug. A soldier draws it together with three quick strokes before her jaws close. */
    static int[] hugs(DriverAntEntity ant) {
        int up = liftsAt(ant);
        if (!clip(ant).equals("load")) {
            return new int[] {up - 11, up - 8, up - 5};
        }
        int[] at = new int[HUGS];
        int blend = 3;
        for (int i = 0; i < HUGS; i++) {
            at[i] = blend + Math.round((up - blend) * (FIRST + NEXT * i));
        }
        return at;
    }

    /**
     * A digger calls: the nearest who have nothing to do, a small one rather than a big one a little nearer, and a soldier last.
     * As many as the soil needs, at most {@code most}.
     */
    static List<DriverAntEntity> hear(ServerLevel level, Colony colony, DriverHome home, DriverAntEntity caller, int free, int most) {
        List<DriverAntEntity> idle = new ArrayList<>();
        for (var member : colony.population().realMembers(level)) {
            if (member instanceof DriverAntEntity ant && ant != caller && ant.isAlive() && !ant.isActing() && !ant.isClimbing() && !ant.hasFullMandibles() && ant.curtain() == 0
                    && ant.distanceToSqr(caller) < HEARS * HEARS && !home.isWorking(ant.getUUID()) && !home.knowsNoWay(level, ant.getUUID()) && DriverRules.mayDig(ant)) {
                idle.add(ant);
            }
        }
        idle.sort(Comparator.comparingDouble(a -> Math.sqrt(a.distanceToSqr(caller)) + 4.0 * a.build().ordinal()));
        List<DriverAntEntity> come = new ArrayList<>();
        for (DriverAntEntity ant : idle) {
            if (free <= 0 || come.size() >= most) {
                break;
            }
            come.add(ant);
            free -= load(ant.build()) * DriverHome.pace;
        }
        return come;
    }

    /**
     * Where she stands to scoop, and how she faces: soil before her, none under her, nobody in her way, and she can walk
     * straight there. Null: nothing like that, she goes to the pile's middle.
     */
    @Nullable
    static DriverFace.Loading spot(ServerLevel level, DriverPlan plan, LyingSoil dirt, DriverAntEntity ant, float wall, List<Vec3> others) {
        int[] lies = dirt.all();
        if (lies.length == 0) {
            return null;
        }
        Vec3[] at = new Vec3[lies.length];
        for (int i = 0; i < lies.length; i++) {
            at[i] = LyingSoil.middle(dirt.base(), lies[i]);
        }
        double from = from(ant), under = Mth.square(0.55 * from + 0.06);
        record Try(Vec3 stand, float yaw, double worth) {
        }
        List<Try> all = new ArrayList<>();
        int step = Math.max(1, (lies.length + TRIES - 1) / TRIES), first = ant.getRandom().nextInt(step);
        for (int i = first; i < lies.length; i += step) {
            double much = 0;
            for (Vec3 soil : at) {
                double x = soil.x - at[i].x, z = soil.z - at[i].z;
                much += x * x + z * z < 0.17 * 0.17 ? 0.6 : 0;
            }
            for (int turn = 0; turn < 8; turn++) {
                float yaw = wall + 45.0F * turn;
                Vec3 stand = at[i].subtract(Vec3.directionFromRotation(0, yaw).scale(from));
                double worth = much - 0.6 * Math.hypot(stand.x - ant.getX(), stand.z - ant.getZ()) * 8 - (turn > 2 && turn < 6 ? 2 : 0); // (rather not with her back to the wall)
                boolean free = !plan.inQueen(stand);
                for (Vec3 other : others) {
                    free &= Math.hypot(other.x - stand.x, other.z - stand.z) > APART;
                }
                if (!free) {
                    continue;
                }
                for (Vec3 soil : at) {
                    double x = soil.x - stand.x, z = soil.z - stand.z;
                    worth -= x * x + z * z < under ? 1.2 : 0;
                }
                all.add(new Try(stand, yaw, worth));
            }
        }
        all.sort(Comparator.comparingDouble(t -> -t.worth));
        for (int i = 0; i < Math.min(all.size(), TRIES); i++) {
            Try t = all.get(i);
            Vec3 floor = floor(level, ant, t.stand);
            // (the ground goes on under what she hugs: not over the edge of a pit)
            if (floor != null && Math.abs(SoilPile.groundUnder(level, floor.add(Vec3.directionFromRotation(0, t.yaw).scale(mouth(ant.build())))) - floor.y) < 0.14 && level.clip(new ClipContext(ant.position().add(0, 0.2, 0), floor.add(0, 0.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType()
                    == HitResult.Type.MISS) {
                return new DriverFace.Loading(floor, t.yaw);
            }
        }
        return null;
    }

    /** That place on the floor, if she has room there. */
    @Nullable
    private static Vec3 floor(ServerLevel level, DriverAntEntity ant, Vec3 at) {
        double y = SoilPile.groundUnder(level, at);
        Vec3 on = new Vec3(at.x, y, at.z);
        double half = Math.min(ant.getBbWidth() / 2, 0.12);
        AABB box = new AABB(on.x - half, on.y + 0.13, on.z - half, on.x + half, on.y + 0.24, on.z + half); // (a slope's next step is no hindrance)
        return level.getBlockState(BlockPos.containing(on.x, on.y - 0.01, on.z)).getCollisionShape(level, BlockPos.containing(on.x, on.y - 0.01, on.z)).isEmpty() || !level.noCollision(ant, box) ? null : on;
    }

    /** The way a job's wall faces, for {@link #spot}. */
    static float wall(DriverPlan.Job job) {
        Direction facing = DriverFace.facing(job);
        return facing.toYRot();
    }
}
