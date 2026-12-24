package com.antcolonies.savanna.driver.trail;

import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Driver ants with no nest and no queen, only a spot they come from and a trail of smell they make: to watch how plain ants walk and meet. */
public final class PlainAnts {
    private PlainAnts() {
    }

    /** So many ants round this open block on the ground, of mixed sizes as in a colony, at the start of a new trail. */
    public static List<DriverAntEntity> make(ServerLevel level, BlockPos home, int count) {
        SmellTrail trail = SmellTrails.get(level).begin(home);
        RandomSource random = level.getRandom();
        List<DriverAntEntity> ants = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            DriverAntEntity ant = DriverAntEntity.pickBody(random).create(level);
            if (ant == null) {
                continue;
            }
            ant.moveTo(home.getX() + 0.15 + random.nextDouble() * 0.7, home.getY(), home.getZ() + 0.15 + random.nextDouble() * 0.7, random.nextFloat() * 360.0F, 0.0F);
            ant.keepOutOfColonies();
            ant.setTrail(trail.id);
            ant.setPersistenceRequired();
            level.addFreshEntity(ant);
            ants.add(ant);
        }
        return ants;
    }

    /** Takes away every such ant this near, and their trails. How many went. */
    public static int clear(ServerLevel level, Vec3 at, double reach) {
        List<DriverAntEntity> ants = level.getEntitiesOfClass(DriverAntEntity.class, AABB.ofSize(at, reach * 2, reach * 2, reach * 2), ant -> ant.trail() != null && ant.getColonyId() == null);
        for (DriverAntEntity ant : ants) {
            SmellTrails.get(level).end(ant.trail());
            ant.discard();
        }
        return ants.size();
    }
}
