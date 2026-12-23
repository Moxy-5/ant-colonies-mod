package com.antcolonies.savanna.entity;

import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.animal.HitChain;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.savanna.driver.DriverClips;
import com.antcolonies.savanna.driver.life.DriverLife;
import com.antcolonies.savanna.driver.life.DriverQueenGoal;
import com.antcolonies.savanna.species.InsectSizes;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The driver ant queen, the largest ant alive: wingless, almost all belly, about 1.4 blocks long. She founds nothing by
 * herself (a new colony is an old one that splits), so alone she only walks a little, slowly, and rests long. With a
 * colony ({@code /antcolonies driver colony}) she waits at the trunk till the room is dug, then lies in it and lays.
 */
public class DriverAntQueenEntity extends DriverAnt {
    /** Hit boxes along her belly (blocks at size 1): it reaches a block behind her walking box, which holds only her front. */
    private final HitChain belly = new HitChain(this, new HitChain.Link("belly1", -0.25, 0.0, 0.28F, 0.22F),
            new HitChain.Link("belly2", -0.51, 0.0, 0.28F, 0.23F), new HitChain.Link("belly3", -0.77, 0.0, 0.24F, 0.17F));

    /** Ticks until the egg of the clip she plays comes out; -1: none. */
    private int layIn = -1;
    /** Not more than once in half a minute she turns to one that touches her head. */
    private static final int FEELS_AGAIN = 600;
    private int feltAt = -FEELS_AGAIN;
    /** Her body from the tail to the neck, from her own point (blocks), and how fast one who walks into it is moved out (blocks a tick). */
    private static final double TAIL = -0.85, NECK = 0.25, ASIDE = 0.02;

    public DriverAntQueenEntity(EntityType<? extends DriverAntQueenEntity> type, Level level) {
        super(type, level);
        setId(ENTITY_COUNTER.getAndAdd(belly.size() + 1) + 1); // the belly's boxes take the ids right after her own
    }

    /** She is the queen of this colony (made for her). */
    public void becomeQueenOf(Colony colony) {
        setColonyId(colony.getId());
        setPersistenceRequired();
    }

    /** Once a second in a colony: unfed for days, or left with nobody, she dies; an egg that is due comes out as her clip lays it. */
    private void care(ServerLevel server) {
        Colony colony = getColony();
        if (colony == null) {
            layIn = -1;
            return;
        }
        if (layIn > 0 && --layIn == 0) {
            layIn = -1;
            colony.queenCare().layStreamEgg(server, getX(), getY(), getZ(), 0.0F);
            DriverLife.of(colony).ifPresent(life -> {
                life.beside(server); // (from under her to its place at her side)
                life.laid(server.getGameTime());
            });
            ColonyManager.get(server).markChanged();
        }
        if (getNavigator().isDone()) {
            keepOut(server);
        }
        if (tickCount % 20 != 0 || layIn >= 0) {
            return;
        }
        if (colony.queenCare().queenStarves(server) || DriverLife.of(colony).map(life -> life.leftAlone(server)).orElse(false)) {
            hurt(damageSources().starve(), 1000.0F);
        } else if (!isActing() && colony.queenCare().layInStream(server, 0.0F)) {
            act("lay");
            layIn = DriverClips.at(this, DriverClips.Moment.EGG_OUT);
        } else if (!isActing() && getNavigator().isDone() && tickCount - feltAt > FEELS_AGAIN) {
            touched(server);
        }
    }

    /** Nobody walks through her: who comes into her outline goes out of it again to the nearer side. (Those who press to her stand just outside.) */
    private void keepOut(ServerLevel server) {
        double yaw = Math.toRadians(yBodyRot), ax = -Math.sin(yaw), az = Math.cos(yaw);
        DriverHome home = getColony() == null ? null : DriverHome.of(getColony()).orElse(null);
        for (DriverAntEntity ant : server.getEntitiesOfClass(DriverAntEntity.class, getBoundingBox().inflate(1.0, 0.1, 1.0), ant -> ant.isAlive() && ant.curtain() == 0 && ant.onGround())) {
            double dx = ant.getX() - getX(), dz = ant.getZ() - getZ(), along = dx * ax + dz * az, left = dx * az - dz * ax;
            double half = ant.build() == DriverAntEntity.Build.SOLDIER ? 0.21 : 0.15;
            if (home != null && home.isWorking(ant.getUUID())) {
                continue; // (she digs or carries just there: her own steps bring her on)
            }
            if (along > TAIL && along < NECK && Math.abs(left) < half) {
                double out = Math.min(ASIDE, half - Math.abs(left)) * (left >= 0 ? 1 : -1);
                ant.move(MoverType.SELF, new Vec3(az * out, 0.0, -ax * out));
            }
        }
    }

    /** One of hers stands at her head: her feeler goes out to her, and slowly the head comes round. */
    private void touched(ServerLevel server) {
        double yaw = Math.toRadians(yBodyRot), ax = -Math.sin(yaw), az = Math.cos(yaw);
        Vec3 head = position().add(ax * 0.5, 0.05, az * 0.5);
        for (DriverAntEntity ant : server.getEntitiesOfClass(DriverAntEntity.class, AABB.ofSize(head, 0.6, 0.3, 0.6), ant -> ant.isAlive() && ant.curtain() == 0)) {
            double left = (ant.getX() - getX()) * az - (ant.getZ() - getZ()) * ax;
            if (Math.abs(left) > 0.08 && Math.abs(left) < 0.22) {
                act(left > 0 ? "touched_l" : "touched_r");
                feltAt = tickCount;
                return;
            }
        }
    }

    @Override
    protected boolean settlesOnSlopes() {
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (getColonyId() != null && level() instanceof ServerLevel server) {
            ColonyManager.queenDied(server, getColonyId());
        }
    }

    /** In her colony soil and blocks never hurt her: the room is dug round her. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !(getColonyId() != null && source.is(DamageTypes.IN_WALL)) && super.hurt(source, amount);
    }

    @Override
    protected boolean strolls() {
        return getColonyId() == null;
    }

    @Override
    protected boolean runsWhenHurt() {
        return getColonyId() == null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive() && !isRemoved()) {
            care(server);
        }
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
        goalSelector.addGoal(2, new DriverQueenGoal(this));
        walkAbout(1.3, 150, 4);
    }
}
