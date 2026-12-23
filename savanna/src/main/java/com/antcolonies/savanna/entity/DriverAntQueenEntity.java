package com.antcolonies.savanna.entity;

import com.antcolonies.animal.HitChain;
import com.antcolonies.savanna.species.InsectSizes;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * The driver ant queen, the largest ant alive: wingless, almost all belly, about 1.4 blocks long. She founds nothing by
 * herself (a new colony is an old one that splits), so alone she only walks a little, slowly, and rests long.
 */
public class DriverAntQueenEntity extends DriverAnt {
    /** Hit boxes along her belly (blocks at size 1): it reaches a block behind her walking box, which holds only her front. */
    private final HitChain belly = new HitChain(this, new HitChain.Link("belly1", -0.25, 0.0, 0.28F, 0.22F),
            new HitChain.Link("belly2", -0.51, 0.0, 0.28F, 0.23F), new HitChain.Link("belly3", -0.77, 0.0, 0.24F, 0.17F));

    public DriverAntQueenEntity(EntityType<? extends DriverAntQueenEntity> type, Level level) {
        super(type, level);
        setId(ENTITY_COUNTER.getAndAdd(belly.size() + 1) + 1); // the belly's boxes take the ids right after her own
    }

    @Override
    public void tick() {
        super.tick();
        if (!isClimbing()) {
            belly.place();
            return;
        }
        // On a wall she hangs head up, nearly always: the boxes under her, not out in the air behind.
        for (int i = 0; i < belly.size(); i++) {
            belly.placeAt(i, getX(), getY() + belly.link(i).ahead() * getScale(), getZ());
        }
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (belly != null) { // null while Entity's own constructor runs
            belly.setIds(id);
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return belly.parts();
    }

    /** Drawn while any of her is in view. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return belly.cullingBox(0.15, 0.15);
    }

    @Override
    protected float quickestTurn() {
        return 7.0F;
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
