package com.antcolonies.savanna.driver.life;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A whole driver ant colony made at once, by the command: on the march to its new home, or living in a finished nest. */
public final class DriverColonies {
    /** So many are put into a finished room as real ants at once; the rest come out of the numbers by themselves (my pick). */
    private static final int AT_HOME = 30;

    private DriverColonies() {
    }

    /** {@code nestCut} false: they arrive and dig. True: the nest of this many ants is cut and everybody is at home. */
    @Nullable
    public static Colony make(ServerLevel level, Vec3 queenAt, DriverPlan plan, int workers, boolean nestCut) {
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
        float yaw = inside ? plan.queenYaw() : (float) Math.toDegrees(Math.atan2(-toHome.x, toHome.z));
        queen.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        queen.setYBodyRot(yaw);
        queen.setYHeadRot(yaw);
        queen.becomeQueenOf(colony);
        level.addFreshEntity(queen);
        long now = level.getGameTime(), oldest = Math.round(colony.profile().worker().lifespanTicks() * 0.6);
        int real = Math.min(workers, inside ? AT_HOME : colony.profile().colony().realCap());
        RandomSource random = colony.random();
        for (int i = 0; i < workers; i++) {
            long grownUpAt = now - colony.profile().worker().nurseUntilTicks() - oldest * i / Math.max(1, workers);
            DriverAntEntity ant = i < real ? DriverAntEntity.pickBody(random).create(level) : null;
            if (ant == null) {
                colony.population().addNewMembers(Caste.WORKER, grownUpAt, 1);
                continue;
            }
            Vec3 stands = inside ? inRoom(plan, home.openRoom(), random) : onMarch(level, at, toHome.normalize(), random);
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

    private static Vec3 inRoom(DriverPlan plan, AABB open, RandomSource random) {
        return plan.point(Mth.nextDouble(random, open.minX + 0.2, open.maxX - 0.2), 0.0, Mth.nextDouble(random, open.minZ + 0.2, open.maxZ - 0.2));
    }

    /** Round the queen in a loose column, most of them ahead of her. */
    private static Vec3 onMarch(ServerLevel level, Vec3 queenAt, Vec3 ahead, RandomSource random) {
        double along = Mth.nextDouble(random, -1.5, 3.0), side = random.nextGaussian() * 0.45;
        double x = queenAt.x + ahead.x * along - ahead.z * side, z = queenAt.z + ahead.z * along + ahead.x * side;
        BlockPos cell = BlockPos.containing(x, queenAt.y, z), ground = DriverHunt.groundAt(level, cell);
        return new Vec3(cell.getX() + Mth.clamp(Mth.frac(x), 0.15, 0.85), ground == null ? queenAt.y : ground.getY(), cell.getZ() + Mth.clamp(Mth.frac(z), 0.15, 0.85));
    }
}
