package com.antcolonies.savanna.driver.life;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.entity.DriverAntEntity;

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

    /** Whoever hunts, digs or carries; everybody while there is no room to be in. */
    public static boolean mayGoOut(DriverAntEntity ant) {
        Colony colony = ant.getColony();
        if (colony == null) {
            return true;
        }
        DriverHome home = DriverHome.of(colony).orElse(null);
        return home == null || !home.roomReady() || home.isWorking(ant.getUUID())
                || DriverHunt.of(colony).map(hunt -> hunt.isOut(ant.getUUID())).orElse(false);
    }

    /** Small ones at home; medium ones only while no small one is real. */
    public static boolean mayNurse(DriverAntEntity ant) {
        Colony colony = ant.getColony();
        if (colony == null || ant.build() == DriverAntEntity.Build.SOLDIER || !(ant.level() instanceof ServerLevel level)
                || DriverHome.of(colony).map(home -> home.isWorking(ant.getUUID())).orElse(false)
                || DriverHunt.of(colony).map(hunt -> hunt.isOut(ant.getUUID())).orElse(false)) {
            return false;
        }
        return ant.build() == DriverAntEntity.Build.SMALL || colony.population().realMembers(level).stream()
                .noneMatch(member -> member instanceof DriverAntEntity other && other.build() == DriverAntEntity.Build.SMALL);
    }
}
