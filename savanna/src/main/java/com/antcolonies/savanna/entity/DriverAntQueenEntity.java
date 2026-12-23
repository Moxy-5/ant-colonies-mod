package com.antcolonies.savanna.entity;

import com.antcolonies.savanna.species.InsectSizes;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * The driver ant queen, the largest ant alive: wingless, almost all belly, about 1.4 blocks long. She founds nothing by
 * herself (a new colony is an old one that splits), so alone she only walks a little, slowly, and rests long.
 */
public class DriverAntQueenEntity extends DriverAnt {
    public DriverAntQueenEntity(EntityType<? extends DriverAntQueenEntity> type, Level level) {
        super(type, level);
    }

    /** Within a twentieth of her model's own length. */
    @Override
    protected float rollLength() {
        return InsectSizes.DRIVER_ANT_QUEEN.realMm() * (0.95F + 0.1F * getRandom().nextFloat());
    }

    @Override
    protected void registerGoals() {
        walkAbout(1.3, 150, 4);
    }
}
