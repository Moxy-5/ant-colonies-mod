package com.antcolonies.savanna.animal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A slow walker's speed kept from tick to tick. Minecraft drops each part of a speed under 0.003 blocks a tick before
 * an animal travels (its stop against jitter), and a slow walk carries less than that from one tick to the next, so it
 * never builds up speed and walks at under half its pace (measured: the cricket's walk 0.10 blocks a second where its
 * clip's is 0.22, 2026-12-03; the leopard tortoise's 0.10 where its plod is 0.23, 2026-12-10). While it walks on the
 * ground the speed it carried out of its last travel is kept. Fast walks carry more and are not touched.
 */
final class SlowWalk {

    /** Its speed carried over from its last tick's travel (blocks a tick). */
    private Vec3 carried = Vec3.ZERO;

    /** Just before its travel: puts back what Minecraft dropped of its carried speed, while it walks on the ground. */
    void keep(LivingEntity mob, boolean walking) {
        Vec3 d = mob.getDeltaMovement();
        if (mob.onGround() && walking) {
            double x = d.x == 0.0 && Math.abs(carried.x) < 0.003 ? carried.x : d.x;
            double z = d.z == 0.0 && Math.abs(carried.z) < 0.003 ? carried.z : d.z;
            mob.setDeltaMovement(x, d.y, z);
        }
    }

    /** Just after its travel: remembers what it carries into the next tick. */
    void carried(LivingEntity mob) {
        carried = mob.getDeltaMovement();
    }

    /** It was set on its place, not walked: nothing carried. */
    void stop() {
        carried = Vec3.ZERO;
    }
}
