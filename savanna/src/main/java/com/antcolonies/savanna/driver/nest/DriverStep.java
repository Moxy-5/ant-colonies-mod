package com.antcolonies.savanna.driver.nest;

import com.antcolonies.savanna.entity.DriverAnt;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * Our own small steps: straight at a point over the floor she stands on, also into a block that is only half dug, where the
 * shared legs plan no way. For the last bit up to a wall and the first bit back; the walks between are the shared legs'.
 */
public final class DriverStep {
    /** Near enough (blocks). */
    static final double THERE = 0.012;

    private DriverStep() {
    }

    /**
     * One tick nearer to the point, at most {@code blocksATick}; the floor may rise or fall a little under her. She keeps
     * the way she faces. False when the space is not free.
     */
    public static boolean toward(DriverAnt ant, Vec3 point, double blocksATick) {
        // (the shared legs must not shuffle her aside for a neighbour: she is where she wants to be)
        ant.getNavigator().stepToward(ant.position(), 1.0);
        double dx = point.x - ant.getX(), dz = point.z - ant.getZ(), far = Math.sqrt(dx * dx + dz * dz);
        if (far <= THERE) {
            return true;
        }
        double go = Math.min(1.0, blocksATick / far), x = ant.getX(), z = ant.getZ();
        Vec3 was = ant.getDeltaMovement();
        ant.move(MoverType.SELF, new Vec3(dx * go, -0.04, dz * go));
        ant.setDeltaMovement(0.0, Math.min(was.y, 0.0), 0.0);
        double went = Math.hypot(ant.getX() - x, ant.getZ() - z);
        return went > 0.2 * far * go;
    }

    static boolean isAt(DriverAnt ant, Vec3 point, double near) {
        double dx = point.x - ant.getX(), dz = point.z - ant.getZ();
        return dx * dx + dz * dz < near * near;
    }

    /** Turns her body and head towards a way she faces, at most {@code most} degrees now. True once she faces it. */
    static boolean turn(DriverAnt ant, float yaw, float most) {
        float now = ant.yBodyRot, to = Mth.approachDegrees(now, yaw, most);
        ant.setYRot(to);
        ant.setYBodyRot(to);
        ant.setYHeadRot(to);
        return Mth.degreesDifferenceAbs(to, yaw) < 1.0F;
    }

    static float yawTo(DriverAnt ant, Vec3 point) {
        return (float) (Mth.atan2(point.z - ant.getZ(), point.x - ant.getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /**
     * Walks these last steps as an ant does: she turns to where she goes, goes there head first, and turns to
     * {@code yaw} at the end. {@code back}: she backs away instead, facing it all the while. True once she is there and faces it.
     */
    static boolean walk(DriverAnt ant, Vec3 point, float yaw, double blocksATick, boolean back) {
        double far = Math.hypot(point.x - ant.getX(), point.z - ant.getZ());
        if (far < 0.02) {
            toward(ant, point, blocksATick);
            return turn(ant, yaw, 14.0F);
        }
        float way = back || far < 0.06 ? yaw : yawTo(ant, point);
        boolean faces = turn(ant, way, 14.0F);
        if (faces || Mth.degreesDifferenceAbs(ant.yBodyRot, way) < 50.0F) {
            toward(ant, point, blocksATick);
        } else {
            ant.getNavigator().stepToward(ant.position(), 1.0);
        }
        return false;
    }
}
