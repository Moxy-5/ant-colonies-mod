package com.antcolonies.savanna.driver.life;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.nav.Route;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.driver.DriverGround;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A whole driver ant colony made at once, by the command or by new land ({@link WildDriverNests}): on the march to its new home, or living in a finished nest. */
public final class DriverColonies {
    /** Of those who arrive one in ten is a soldier, as the dice have it on average, but never fewer than these: they guard the queen while the others dig ({@link DriverGuardGoal}). My picks. */
    private static final int SOLDIERS_LEAST = 3, SOLDIERS_ONE_IN = 10;

    private DriverColonies() {
    }

    /** {@code nestCut} false: they arrive and dig. True: the nest of this many ants is cut and everybody is at home. */
    @Nullable
    public static Colony make(ServerLevel level, Vec3 queenAt, DriverPlan plan, int workers, boolean nestCut) {
        return make(level, queenAt, plan, workers, workers, nestCut);
    }

    /** The same with at most {@code mostReal} of them real ants from the start: the others are numbers, and come out when somebody is near. */
    @Nullable
    static Colony make(ServerLevel level, Vec3 queenAt, DriverPlan plan, int workers, int mostReal, boolean nestCut) {
        DriverAntQueenEntity queen = SavannaEntities.DRIVER_ANT_QUEEN.get().create(level);
        if (queen == null) {
            return null;
        }
        Colony colony = ColonyManager.get(level).createColony(SavannaSpecies.DORYLUS, queen.getUUID(), plan.waitPlace());
        DriverHome home = DriverHome.of(colony).orElseThrow();
        home.begin(level, plan);
        if (nestCut) {
            home.cutNow(level, workers);
        }
        boolean inside = nestCut && home.roomReady();
        Vec3 at = inside ? plan.queenPlace() : queenAt;
        Vec3 toHome = Vec3.atBottomCenterOf(plan.waitPlace()).subtract(at);
        toHome = toHome.lengthSqr() < 0.01 ? Vec3.atLowerCornerOf(plan.front().getNormal()) : toHome;
        float yaw = inside ? plan.queenYaw() : (float) Math.toDegrees(Math.atan2(-toHome.x, toHome.z));
        queen.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        queen.setYBodyRot(yaw);
        queen.setYHeadRot(yaw);
        queen.becomeQueenOf(colony);
        level.addFreshEntity(queen);
        long now = level.getGameTime(), oldest = Math.round(colony.profile().worker().lifespanTicks() * 0.6);
        int real = Math.min(mostReal, Math.min(workers, colony.profile().colony().realCap()));
        RandomSource random = colony.random();
        List<BlockPos> way = inside ? List.of() : way(level, plan, BlockPos.containing(at));
        // (they walk beside her: onMarch puts the queen near the end of the column)
        int soldiers = inside ? 0 : Math.min(real / 2, Math.max(SOLDIERS_LEAST, Math.round((float) real / SOLDIERS_ONE_IN))), firstSoldier = real / 10;
        for (int i = 0; i < workers; i++) {
            long grownUpAt = now - colony.profile().worker().nurseUntilTicks() - oldest * i / Math.max(1, workers);
            DriverAntEntity ant = i < real ? body(random, inside, i >= firstSoldier && i < firstSoldier + soldiers).create(level) : null;
            if (ant == null) {
                colony.population().addNewMembers(Caste.WORKER, grownUpAt, 1);
                continue;
            }
            Vec3 stands = inside ? inRoom(plan, home.openRoom(), random) : onMarch(level, at, way, plan, (i + 0.5) / real, random);
            float faces = inside ? random.nextFloat() * 360.0F : yaw + Mth.nextFloat(random, -25.0F, 25.0F);
            ant.moveTo(stands.x, stands.y, stands.z, faces, 0.0F);
            ant.joinColony(colony);
            ant.setGrownUpAt(grownUpAt);
            ant.setPersistenceRequired();
            level.addFreshEntity(ant);
        }
        if (inside) {
            DriverLife.of(colony).ifPresent(DriverLife::fillNow);
        }
        ColonyManager.get(level).markChanged();
        return colony;
    }

    private static EntityType<DriverAntEntity> body(RandomSource random, boolean inside, boolean soldier) {
        return inside ? DriverAntEntity.pickBody(random) : soldier ? SavannaEntities.DRIVER_ANT_SOLDIER.get() : DriverAntEntity.pickSmaller(random);
    }

    private static Vec3 inRoom(DriverPlan plan, AABB open, RandomSource random) {
        return plan.point(Mth.nextDouble(random, open.minX + 0.2, open.maxX - 0.2), 0.0, Mth.nextDouble(random, open.minZ + 0.2, open.maxZ - 0.2));
    }

    /** Where a queen and her workers come from: open ground some steps away with a plain way to the waiting place, outward from the tree if it can be. */
    public static Vec3 comesFrom(ServerLevel level, DriverPlan plan) {
        BlockPos wait = plan.waitPlace();
        Vec3 out = Vec3.atBottomCenterOf(wait).subtract(plan.point(0.0, 0.0, 0.0)).multiply(1.0, 0.0, 1.0);
        out = out.lengthSqr() < 0.01 ? Vec3.atLowerCornerOf(plan.front().getNormal()) : out.normalize();
        for (int far = 7; far >= 4; far--) {
            for (int turn : new int[] {0, 25, -25, 50, -50, 75, -75, 100, -100}) {
                Vec3 to = out.yRot(turn * Mth.DEG_TO_RAD).scale(far);
                BlockPos at = DriverGround.highest(level, wait.offset(Mth.floor(to.x + 0.5), 0, Mth.floor(to.z + 0.5)));
                int steps = at == null ? 0 : way(level, plan, at).size();
                if (steps >= far && steps < 2 * far + 2) {
                    return Vec3.atBottomCenterOf(at);
                }
            }
        }
        return Vec3.atBottomCenterOf(wait);
    }

    /** The cells from there to the waiting place; none if there is no way. */
    private static List<BlockPos> way(ServerLevel level, DriverPlan plan, BlockPos from) {
        Route route = AntPathFinder.find(new LevelCellMap(level), from, plan.waitPlace(), 1500);
        return route == null ? List.of() : route.cells();
    }

    /** One of the column that walks up with the queen, {@code part} (0 to 1) of its length ahead of its end: she goes near the end, most are before her. */
    private static Vec3 onMarch(ServerLevel level, Vec3 queenAt, List<BlockPos> way, DriverPlan plan, double part, RandomSource random) {
        double along = -1.5 + (Math.min(7.0, Math.max(3.0, way.size() - 1.0)) + 1.5) * part, side = random.nextGaussian() * 0.4;
        if (Math.abs(along) < 0.9 && Math.abs(side) < 0.6) {
            side = side < 0.0 ? -0.6 : 0.6;     // (not in the queen)
        }
        // on the way itself where there is one: it goes round roots and up steps
        int cell = (int) Math.max(0.0, Math.floor(along));
        boolean onWay = along >= 0.0 && cell + 1 < way.size();
        Vec3 from = onWay ? Vec3.atBottomCenterOf(way.get(cell)) : queenAt;
        Vec3 ahead = (way.size() > 1 ? Vec3.atBottomCenterOf(way.get(Math.min(cell + 1, way.size() - 1))) : Vec3.atBottomCenterOf(plan.waitPlace())).subtract(from).multiply(1.0, 0.0, 1.0);
        ahead = ahead.lengthSqr() < 0.01 ? Vec3.atLowerCornerOf(plan.front().getNormal()) : ahead.normalize();
        double on = onWay ? along - cell : along;
        for (int tries = 0; tries < 4; tries++, side *= 0.5) {
            double x = from.x + ahead.x * on - ahead.z * side, z = from.z + ahead.z * on + ahead.x * side;
            BlockPos ground = DriverGround.highest(level, BlockPos.containing(x, from.y, z));
            if (ground != null && Math.abs(ground.getY() - from.y) <= 1.5) {
                return new Vec3(ground.getX() + Mth.clamp(Mth.frac(x), 0.15, 0.85), ground.getY(), ground.getZ() + Mth.clamp(Mth.frac(z), 0.15, 0.85));
            }
        }
        return from;
    }
}
