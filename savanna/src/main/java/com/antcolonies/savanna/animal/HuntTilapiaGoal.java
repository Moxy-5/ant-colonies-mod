package com.antcolonies.savanna.animal;

import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A hungry catfish hunts a tilapia (M9 river life, 2026-11-14, my picks): it picks the nearest wild tilapia it can see in
 * the water near it, glides after it, puts on a burst of speed for the last few blocks, then lunges with its mouth
 * thrown open ({@link CatfishEntity#strike}) and catches the fish if it is still in front of its mouth when the
 * mouth snaps: it is held in the open mouth, shaken and gulped down ({@link CatfishEntity#hold}); the school round it scatters. Then it is fed for 4 to 8 minutes. A chase that takes longer than
 * 30 s is given up for a minute. A tilapia from a bucket or with a name is never hunted (the player's own fish).
 * A barb (2026-11-20) is hunted the same way, the nearest of either, but gulped down whole at the snap, a snack: fed
 * for 2 to 4 minutes.
 *
 * <p>Balance (the rule that food chains must not crash): a few catfish round a player eat one tilapia each every 4 to 8
 * minutes, while the river fish group of 45 (and the barbs' of 40) refills from natural spawning; a catfish with
 * nothing to hunt just swims on and never starves.
 */
public class HuntTilapiaGoal extends Goal {
    /** How far it looks for a tilapia (blocks across and up or down). */
    static final double LOOK_ACROSS = 14, LOOK_UP_DOWN = 5;
    /** Gliding speed, and the burst for the last {@link #DASH_FROM} blocks (FishMoveControl's speed factors). */
    static final double STALK_SPEED = 1.0, DASH_SPEED = 2.2, DASH_FROM = 4.0;
    /** It lunges once the tilapia is this near its mouth (blocks). */
    static final double LUNGE_FROM = 1.3;
    /** The lunge's push toward the prey (blocks a tick, added once). */
    static final double LUNGE_PUSH = 0.35;
    /** The tick of the strike the mouth snaps shut on the prey (the strike clip's mouth is widest at 0.2 s). */
    static final int SNAP_AT = 5;
    /** The prey is swallowed if it is still this near the mouth when it snaps shut (blocks). */
    static final double SWALLOW_WITHIN = 1.6;
    /** How long a chase may last before it gives up (ticks), and how long it then waits before hunting again. */
    static final int GIVE_UP_TICKS = 600, REST_AFTER_GIVING_UP = 1200;
    /** How soon it looks again after losing its prey before the chase ran out (ticks; as with nothing near). */
    static final int LOST_IT = 200;
    /** How long a meal lasts (ticks; 4 to 8 minutes), and a barb (2 to 4 minutes, my pick). */
    static final int FED_MIN = 4800, FED_MORE = 4800, FED_BARB_MIN = 2400, FED_BARB_MORE = 2400;
    /** How far the school round a strike scatters from (blocks), and how hard. */
    static final double SCATTER_WITHIN = 6, SCATTER_PUSH = 0.4;

    private final CatfishEntity fish;
    @Nullable
    private AbstractSchoolingFish prey;
    private int ticks, planned, strikeTick = -1;

    public HuntTilapiaGoal(CatfishEntity fish) {
        this.fish = fish;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        // the young never hunt (they hide in the shallows); a female scattering her eggs or courting does not either
        if (!fish.isHungry() || !fish.isInWater() || fish.life().isYoung() || fish.eggsToScatter() > 0
                || fish.life().partner() != null || fish.getRandom().nextInt(20) != 0) {
            return false;
        }
        prey = findPrey();
        if (prey == null) {
            fish.hungryIn = 200;    // nothing near: look again in 10 s, swimming on meanwhile
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return prey != null && ticks < GIVE_UP_TICKS && fish.isInWater() && huntable(prey);
    }

    @Override
    public void start() {
        ticks = 0;
        planned = 0;
        strikeTick = -1;
    }

    @Override
    public void stop() {
        if (prey != null && fish.hungryIn <= 0) {
            // a chase run out (30 s) is given up for a minute; prey lost sooner (it broke the surface a moment, or the
            // catfish was knocked out of the water) is looked for again in 10 s, as with nothing near (2026-11-23: a
            // barb at the surface for one tick cost the catfish a whole minute, BUGS 291/292/303)
            fish.hungryIn = ticks >= GIVE_UP_TICKS ? REST_AFTER_GIVING_UP : LOST_IT;
        }
        prey = null;
        fish.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ticks++;
        AbstractSchoolingFish target = prey;
        if (target == null) {
            return;
        }
        fish.getLookControl().setLookAt(target, 30, 30);
        double near = fish.mouth().distanceTo(target.position().add(0, target.getBbHeight() / 2, 0));
        if (strikeTick >= 0) {
            if (++strikeTick == SNAP_AT) {
                if (near <= SWALLOW_WITHIN) {
                    swallow(target);
                } else {
                    strikeTick = -1;    // missed: chase on
                }
            }
            return;
        }
        if (near <= LUNGE_FROM) {
            lunge(target);
            return;
        }
        // A new route on the 10-tick beat, or when the route has run out, but then not on every tick (review R9-25: with
        // prey it cannot reach, the route "runs out" at once and a full failed search was made every tick of the chase).
        if (ticks % 10 == 1 || fish.getNavigation().isDone() && ticks - planned >= 4) {
            planned = ticks;
            Vec3 at = underTheSurface(target);
            fish.getNavigation().moveTo(at.x, at.y, at.z, near < DASH_FROM ? DASH_SPEED : STALK_SPEED);
        }
    }

    /**
     * Where it swims to after the prey: the prey's middle, but never higher than its own height under the water's top
     * there (2026-11-23: dashing at a barb at the surface carried it out of the water, which ended the hunt; a catfish
     * strikes up at fish at the top from just under it).
     */
    private Vec3 underTheSurface(AbstractSchoolingFish target) {
        Vec3 at = target.position().add(0, target.getBbHeight() / 2, 0);
        net.minecraft.core.BlockPos.MutableBlockPos p = net.minecraft.core.BlockPos.containing(at).mutable();
        if (!fish.level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) {
            p.move(0, -1, 0);       // the prey just over the top: the water under it
        }
        int up = 0;
        while (up < 8 && fish.level().getFluidState(p.above()).is(net.minecraft.tags.FluidTags.WATER)) {
            p.move(0, 1, 0);
            up++;
        }
        double highest = p.getY() + 0.85 - fish.getBbHeight();      // the top water block's surface, less its own height
        return at.y > highest ? new Vec3(at.x, highest, at.z) : at;
    }

    private void lunge(AbstractSchoolingFish target) {
        strikeTick = 0;
        fish.strike();
        fish.getNavigation().stop();
        Vec3 aim = underTheSurface(target);
        Vec3 push = aim.subtract(fish.position()).normalize().scale(LUNGE_PUSH);
        fish.setDeltaMovement(fish.getDeltaMovement().add(push));
        scatter();
    }

    private void scatter() {
        scatter(fish, prey);
    }

    /**
     * The school round a strike darts away from the hunter (the catfish's, and the crocodile's), all but the fish struck
     * at: tilapia pushed away, barbs bursting outward with their fast start ({@link BarbEntity#startle}).
     */
    static void scatter(net.minecraft.world.entity.Entity hunter, @Nullable net.minecraft.world.entity.Entity struckAt) {
        Vec3 at = hunter.position();
        List<AbstractSchoolingFish> school = hunter.level().getEntitiesOfClass(AbstractSchoolingFish.class, hunter.getBoundingBox().inflate(SCATTER_WITHIN),
                f -> f instanceof TilapiaEntity || f instanceof BarbEntity || f instanceof TadpoleEntity || f instanceof DistichodusEntity);
        for (AbstractSchoolingFish other : school) {
            if (other == struckAt) {
                continue;
            }
            RiverCover.scare(other);        // into the reeds, if any are near (the food web's step 4)
            if (other instanceof DistichodusEntity big) {
                // a hard scare: half the time it leaps clear of the water first (the food web's step 5)
                if (big.getRandom().nextFloat() < DistichodusEntity.LEAP_ON_STRIKE) {
                    big.leap(at);
                }
                continue;
            }
            if (other instanceof BarbEntity barb) {
                barb.startle(at);
                continue;
            }
            if (other instanceof TadpoleEntity tadpole) {
                tadpole.startle(at);
                continue;
            }
            Vec3 away = other.position().subtract(at);
            if (away.lengthSqr() < 1.0E-4) {
                continue;
            }
            other.setDeltaMovement(other.getDeltaMovement().add(away.normalize().scale(SCATTER_PUSH)));
        }
    }

    private void swallow(AbstractSchoolingFish target) {
        BloodMist.puff(target, target instanceof BarbEntity ? 0.6F : 1.0F);     // a red cloud at the snap (2026-11-23)
        if (fish.level() instanceof ServerLevel level) {
            Vec3 m = fish.mouth();
            level.sendParticles(ParticleTypes.BUBBLE, m.x, m.y, m.z, target instanceof BarbEntity ? 5 : 12, 0.3, 0.2, 0.3, 0.05);
        }
        if (target instanceof TilapiaEntity tilapia) {
            fish.hold(tilapia);      // shown in its mouth, shaken and gulped down; the gulp is heard then
            fish.hungryIn = FED_MIN + fish.getRandom().nextInt(FED_MORE);
        } else {
            fish.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT, 0.6F, 1.4F);       // a barb, gulped at the snap
            fish.hungryIn = FED_BARB_MIN + fish.getRandom().nextInt(FED_BARB_MORE);
        }
        target.discard();
        prey = null;
    }

    @Nullable
    private AbstractSchoolingFish findPrey() {
        AABB around = fish.getBoundingBox().inflate(LOOK_ACROSS, LOOK_UP_DOWN, LOOK_ACROSS);
        AbstractSchoolingFish best = null;
        double bestDist = Double.MAX_VALUE;
        for (AbstractSchoolingFish t : fish.level().getEntitiesOfClass(AbstractSchoolingFish.class, around, this::huntable)) {
            double d = t.distanceToSqr(fish);
            if (d < bestDist && fish.hasLineOfSight(t)) {
                best = t;
                bestDist = d;
            }
        }
        return best;
    }

    /**
     * A wild tilapia, barb or tadpole (a snack, as a barb: 2026-11-23) in the water near it (never the player's own fish,
     * from a bucket or named), not keeping still in the reeds out of its sight ({@link RiverCover#hiddenFrom}: a chase is
     * lost when the fish hides).
     */
    private boolean huntable(AbstractSchoolingFish t) {
        return (t instanceof TilapiaEntity || t instanceof BarbEntity || t instanceof TadpoleEntity) && t.isAlive() && t.isInWater() && !t.fromBucket() && !t.hasCustomName()
                && t.distanceToSqr(fish) < (LOOK_ACROSS + 4) * (LOOK_ACROSS + 4) && !RiverCover.hiddenFrom(fish, t);
    }
}
