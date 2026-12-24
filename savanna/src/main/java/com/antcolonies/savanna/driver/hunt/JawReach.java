package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.driver.nest.DriverStep;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The last bit up to something she takes in her jaws, on her own small steps. Every number is my pick. */
final class JawReach {
    /** So fast she goes straight for it (blocks a tick). */
    static final double RUSH = 0.07;
    /** To the far side she goes round it: at most so many degrees on at a time, this far from its middle (blocks). */
    private static final double ROUND = 40.0, ROUND_IT = 0.3;

    private JawReach() {
    }

    /** From an ant's middle to where her jaws close as she hangs on ({@code clamp_hold}: she leans back), in her own lengths. */
    static double jaws(DriverAntEntity ant) {
        return switch (ant.build()) {
            case SMALL -> 0.43;
            case MEDIUM -> 0.38;
            case SOLDIER -> 0.49;
        } * ant.bodyLength();
    }

    /** So long after the start of her {@code bite} her jaws are shut (ticks, the blend into the clip too). */
    static int closesAfter(DriverAntEntity ant) {
        return ant.build() == DriverAntEntity.Build.SOLDIER ? 19 : 12;
    }

    /** A tick nearer to where she stands to take it, round the thing's middle if that is between. False: something is in her way. */
    static boolean goTo(DriverAntEntity ant, Vec3 stand, Vec3 middle, Vec3 looks) {
        if (!ant.getNavigator().isDone()) {
            ant.getNavigator().stop();
        }
        double is = Math.atan2(ant.getZ() - middle.z, ant.getX() - middle.x), be = Math.atan2(stand.z - middle.z, stand.x - middle.x);
        double round = Mth.wrapDegrees(Math.toDegrees(be - is));
        Vec3 to = stand;
        if (Math.abs(round) > ROUND) {
            double on = is + Math.toRadians(Math.copySign(ROUND, round));
            to = new Vec3(middle.x + Math.cos(on) * ROUND_IT, stand.y, middle.z + Math.sin(on) * ROUND_IT);
        }
        boolean free = DriverStep.toward(ant, to, RUSH);
        turn(ant, far(ant, stand) < 0.12 ? looks : to);
        return free;
    }

    static double far(DriverAntEntity ant, Vec3 point) {
        return Math.hypot(point.x - ant.getX(), point.z - ant.getZ());
    }

    static boolean faces(DriverAntEntity ant, Vec3 to) {
        return Mth.degreesDifferenceAbs(ant.yBodyRot, yaw(ant, to)) < 5.0F;
    }

    static void turn(DriverAntEntity ant, Vec3 to) {
        turn(ant, Mth.approachDegrees(ant.yBodyRot, yaw(ant, to), 25.0F));
    }

    static void turn(DriverAntEntity ant, float now) {
        ant.setYRot(now);
        ant.setYBodyRot(now);
        ant.setYHeadRot(now);
    }

    private static float yaw(DriverAntEntity ant, Vec3 to) {
        return (float) (Mth.atan2(to.z - ant.getZ(), to.x - ant.getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }
}
