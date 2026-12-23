package com.antcolonies.savanna.driver.life;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.entity.DriverAntEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** What a driver ant of a colony may do now: by her build and what she does, never by the shared jobs of age. */
public final class DriverRules {
    private DriverRules() {
    }

    /** Every build digs; not one who is out hunting. */
    public static boolean mayDig(DriverAntEntity ant) {
        Colony colony = ant.getColony();
        return colony != null && ant.isAlive() && !DriverHunt.of(colony).map(hunt -> hunt.isOut(ant.getUUID())).orElse(false);
    }

    /** Whether her colony's room is dug. */
    public static boolean hasRoom(DriverAntEntity ant) {
        Colony colony = ant.getColony();
        return colony != null && DriverHome.of(colony).map(DriverHome::roomReady).orElse(false);
    }

    /** While there is no room, those with nothing to do stay this near the waiting place (blocks). */
    private static final int ROUND_THE_TREE = 5;

    /** Measured along the longest side, as the goal that walks strays back measures. */
    private static boolean near(BlockPos ant, BlockPos centre) {
        return Math.max(Math.abs(ant.getY() - centre.getY()), Math.max(Math.abs(ant.getX() - centre.getX()), Math.abs(ant.getZ() - centre.getZ()))) <= ROUND_THE_TREE;
    }

    /** Whoever hunts, digs or carries; while there is no room to be in, everybody by the tree (who strayed is walked back there). */
    public static boolean mayGoOut(DriverAntEntity ant) {
        Colony colony = ant.getColony();
        if (colony == null) {
            return true;
        }
        DriverHome home = DriverHome.of(colony).orElse(null);
        return home == null || !home.roomReady() && near(ant.blockPosition(), colony.getCenter()) || home.isWorking(ant.getUUID())
                || DriverHunt.of(colony).map(hunt -> hunt.isOut(ant.getUUID())).orElse(false);
    }

    /** Small ones at home; medium ones only while no small one is there and free. */
    public static boolean mayNurse(DriverAntEntity ant) {
        Colony colony = ant.getColony();
        if (colony == null || ant.build() == DriverAntEntity.Build.SOLDIER || !(ant.level() instanceof ServerLevel level)
                || isBusy(colony, ant)) {
            return false;
        }
        return ant.build() == DriverAntEntity.Build.SMALL || colony.population().realMembers(level).stream()
                .noneMatch(member -> member instanceof DriverAntEntity other && other.build() == DriverAntEntity.Build.SMALL && !isBusy(colony, other));
    }

    private static boolean isBusy(Colony colony, DriverAntEntity ant) {
        return DriverHome.of(colony).map(home -> home.isWorking(ant.getUUID())).orElse(false)
                || DriverHunt.of(colony).map(hunt -> hunt.isOut(ant.getUUID())).orElse(false);
    }
}
