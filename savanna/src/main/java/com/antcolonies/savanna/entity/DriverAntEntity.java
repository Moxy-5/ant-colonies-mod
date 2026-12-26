package com.antcolonies.savanna.entity;

import com.antcolonies.savanna.driver.hunt.BugLoads;
import com.antcolonies.savanna.driver.hunt.CarryPartGoal;
import com.antcolonies.savanna.driver.hunt.CatchGoal;
import com.antcolonies.savanna.driver.hunt.HelpCarryGoal;
import com.antcolonies.savanna.driver.hunt.LayPartGoal;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.entity.ColonyBorn;
import com.antcolonies.entity.goal.CarryEggGoal;
import com.antcolonies.entity.goal.FeedLarvaGoal;
import com.antcolonies.entity.goal.FeedQueenGoal;
import com.antcolonies.entity.goal.GoInsideGoal;
import com.antcolonies.entity.goal.WaitAtNestGoal;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.driver.life.DriverGuardGoal;
import com.antcolonies.savanna.driver.life.DriverNapGoal;
import com.antcolonies.savanna.driver.life.DriverNoticeGoal;
import com.antcolonies.savanna.driver.life.DriverPressGoal;
import com.antcolonies.savanna.driver.life.DriverRules;
import com.antcolonies.savanna.driver.life.DriverSetOutGoal;
import com.antcolonies.savanna.driver.nest.DriverDigGoal;
import com.antcolonies.savanna.driver.nest.DriverHaulGoal;
import com.antcolonies.savanna.driver.nest.DriverOutGoal;
import com.antcolonies.savanna.driver.nest.DriverStep;
import com.antcolonies.savanna.driver.trail.SmellTrailGoal;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.UUID;

/**
 * A driver ant worker (Dorylus): small, medium or soldier ({@code docs/plans/driver-ants-game/README.md}, part 1). Real
 * driver ants have no true castes but one run of sizes, so each ant rolls its own length once and keeps it for life, and
 * the three models' lengths overlap. In a colony ({@code docs/plans/driver-ants-game/nest-plan.md}) she digs, hunts at
 * dusk and feeds the queen and the young; put down with a spawn egg she joins one near her, else she walks about alone.
 */
public class DriverAntEntity extends DriverAnt implements ColonyBorn {
    /**
     * The three builds: which lengths each model is drawn at (mm of real ant, jaws in, feelers out; shortest, commonest,
     * longest). My picks: the commonest is about the size of the films ({@code InsectSizes}); the
     * longest soldier is 11.6 so that she still fits a tunnel 8 pixels wide with her legs out.
     */
    public enum Build {
        SMALL(3.0F, 3.54F, 4.8F),
        MEDIUM(4.4F, 6.08F, 9.0F),
        SOLDIER(8.2F, 11.0F, 11.6F);

        public final float shortest;
        public final float commonest;
        public final float longest;

        Build(float shortest, float commonest, float longest) {
            this.shortest = shortest;
            this.commonest = commonest;
            this.longest = longest;
        }

        /** A new ant's length (mm): a triangle from the shortest through the commonest to the longest. */
        public float roll(RandomSource random) {
            float u = random.nextFloat();
            float rise = (commonest - shortest) / (longest - shortest);
            return u < rise ? shortest + (float) Math.sqrt(u * (longest - shortest) * (commonest - shortest))
                    : longest - (float) Math.sqrt((1.0F - u) * (longest - shortest) * (longest - commonest));
        }
    }

    /** The living curtain she hangs in (its number in the game, 0: none) and her place there ({@code curtain/LivingCurtain}). */
    private static final EntityDataAccessor<Integer> DATA_CURTAIN = SynchedEntityData.defineId(DriverAntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PLACE = SynchedEntityData.defineId(DriverAntEntity.class, EntityDataSerializers.INT);
    /** The ant whose load she carries with her (her number in the game, 0: none). */
    private static final EntityDataAccessor<Integer> DATA_WITH = SynchedEntityData.defineId(DriverAntEntity.class, EntityDataSerializers.INT);

    /** A driver ant put down within this many blocks of a colony joins it. */
    private static final double JOIN_RADIUS = 32.0;

    private final Build build;
    private boolean colonyChecked;
    /** The trail of smell she walks ({@code driver/trail/SmellTrail}); null: none. (No initializer: her goals are signed up before the fields.) */
    @Nullable
    private UUID trail;
    private boolean strays;
    /** Till then (her ticks) she takes no part of a bug; till then another carries hers with her, and how strong that one is. */
    private int noPartUntil, helpedUntil, helper;

    private DriverAntEntity(EntityType<? extends DriverAntEntity> type, Level level, Build build) {
        super(type, level);
        this.build = build;
    }

    /** What the game makes a new ant of this build with. */
    public static EntityType.EntityFactory<DriverAntEntity> of(Build build) {
        return (type, level) -> new DriverAntEntity(type, level, build);
    }

    public Build build() {
        return build;
    }

    @Override
    protected float quickestTurn() {
        return switch (build) {
            case SMALL -> 30.0F;
            case MEDIUM -> 22.0F;
            case SOLDIER -> 14.0F;
        };
    }

    /** A player's aim is met a little round her (blocks): the small one's own box is 0.055 wide. Aim only, not her walking box. */
    @Override
    public float getPickRadius() {
        return 0.05F;
    }

    @Override
    protected float rollLength() {
        return build.roll(getRandom());
    }

    /** Also out of a slope's soil: the shared legs' step out, and the rescue, may set her at the bottom of its block. */
    @Override
    public void liftIfSunk() {
        super.liftIfSunk();
        if (!isPassenger() && !isDeadOrDying() && curtain() == 0 && !isClimbing() && getNavigator().getTunnelPose() == null
                && level().getBlockState(blockPosition()).getBlock() instanceof com.antcolonies.nav.Slope) {
            DriverStep.lift(this);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new LayPartGoal(this));
        goalSelector.addGoal(2, new CarryPartGoal(this));
        goalSelector.addGoal(2, new CatchGoal(this));
        goalSelector.addGoal(3, new HelpCarryGoal(this));
        goalSelector.addGoal(3, new DriverSetOutGoal(this));
        goalSelector.addGoal(3, new DriverOutGoal(this));
        goalSelector.addGoal(3, new DriverHaulGoal(this));
        goalSelector.addGoal(4, new FeedQueenGoal(this));
        goalSelector.addGoal(4, new FeedLarvaGoal(this));
        goalSelector.addGoal(4, new CarryEggGoal(this));
        goalSelector.addGoal(5, new DriverDigGoal(this));
        goalSelector.addGoal(6, new GoInsideGoal(this) {
            @Override
            public boolean canUse() {
                return DriverRules.hasRoom(DriverAntEntity.this) && super.canUse(); // (before it is dug there is no way in: a full search for nothing)
            }
        });
        goalSelector.addGoal(7, new WaitAtNestGoal(this));
        goalSelector.addGoal(7, new SmellTrailGoal(this));
        goalSelector.addGoal(8, new DriverPressGoal(this));
        goalSelector.addGoal(8, new DriverGuardGoal(this));
        goalSelector.addGoal(8, new DriverNapGoal(this));
        goalSelector.addGoal(8, new DriverNoticeGoal(this));
        walkAbout(1.6, 15, 5); // always in a hurry: she stands a second or two between strolls
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CURTAIN, 0);
        builder.define(DATA_PLACE, 0);
        builder.define(DATA_WITH, 0);
    }

    // ---------------------------------------------------------------- her colony

    /** A smaller worker's body, by the dice: 2 in 3 small, the others medium. */
    public static EntityType<DriverAntEntity> pickSmaller(RandomSource random) {
        return (random.nextInt(3) < 2 ? SavannaEntities.DRIVER_ANT_SMALL : SavannaEntities.DRIVER_ANT_MEDIUM).get();
    }

    /** A new worker's body, by the dice: 6 in 10 small, 3 medium, 1 soldier (my picks). */
    public static EntityType<DriverAntEntity> pickBody(RandomSource random) {
        float roll = random.nextFloat();
        return (roll < 0.6F ? SavannaEntities.DRIVER_ANT_SMALL : roll < 0.9F ? SavannaEntities.DRIVER_ANT_MEDIUM : SavannaEntities.DRIVER_ANT_SOLDIER).get();
    }

    @Override
    protected boolean hasColonyRole() {
        return true;
    }

    @Override
    public String nestCaste() {
        return curtain() == 0 ? Caste.WORKER : null;
    }

    @Override
    public void keepOutOfColonies() {
        colonyChecked = true;
    }

    @Override
    public void joinColony(Colony colony) {
        setColonyId(colony.getId());
        colonyChecked = true;
        colony.setCount(Caste.WORKER, colony.getCount(Caste.WORKER) + 1);
    }

    /** Out on her own way only for the hunt, digging and carrying, or while there is no room to be in. */
    @Override
    public boolean mayGoOut() {
        return !isKeepingIn() && DriverRules.mayGoOut(this); // (not the shared rule: that asks the colony's foraging hours, and driver ants have none)
    }

    /** Any small ant nurses, whatever job her age would give her. */
    @Override
    public boolean mayDo(ColonyRole role) {
        return role == ColonyRole.NURSE && getColonyId() != null ? DriverRules.mayNurse(this) : super.mayDo(role);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) {
            goesWith(null);
        }
        if (isCarrying(BugLoads.PART) && level() instanceof ServerLevel server) {
            BugLoads.PART.drop(server, getColony(), this, getLoad()); // (also with no colony: another finds it there)
            letGoOf(BugLoads.PART);
        }
        if (getColonyId() != null && level() instanceof ServerLevel server) {
            ColonyManager manager = ColonyManager.get(server);
            Colony colony = manager.getColony(getColonyId());
            if (colony != null) {
                dropLoadOnDeath(server, colony);
                colony.setCount(Caste.WORKER, colony.getCount(Caste.WORKER) - 1);
                manager.markChanged();
            }
        }
    }

    /** Once: put down with a spawn egg she joins the nearest driver ants. */
    private void lookForColony(ServerLevel server) {
        colonyChecked = true;
        ColonyManager manager = ColonyManager.get(server);
        if (getColonyId() == null || manager.getColony(getColonyId()) == null) {
            setColonyId(null);
            Colony colony = manager.findNearest(blockPosition(), JOIN_RADIUS, SavannaSpecies.DORYLUS);
            if (colony != null) {
                joinColony(colony);
                manager.markChanged();
            }
        }
    }

    // ---------------------------------------------------------------- her trail of smell

    @Nullable
    public UUID trail() {
        return trail;
    }

    /** Whether she has lost her trail and given up looking for a while; only then does an ant with a trail stroll about. */
    public void setStrays(boolean strays) {
        this.strays = strays;
    }

    public boolean strays() {
        return strays;
    }

    @Override
    protected boolean strolls() {
        return super.strolls() && (trail == null || strays);
    }

    /** From now on she goes out and home along this trail (null: along none). */
    public void setTrail(@Nullable UUID trail) {
        this.trail = trail;
    }

    /**
     * On a trail each keeps to her own right, so that the two streams pass each other; one with a load has the middle. And
     * the trail itself weaves a little over the ground, the same for all who walk there, so it is never a ruler's line.
     */
    @Override
    public double lane(double own) {
        if (trail == null) {
            return super.lane(own);
        }
        double yaw = Math.toRadians(yBodyRot), x = getX(), z = getZ();
        double weaves = -Math.cos(yaw) * Math.sin(0.9 * z + 0.5 * x) - Math.sin(yaw) * Math.sin(0.8 * x - 0.4 * z + 1.3);
        return Mth.clamp((hasFullMandibles() ? 0.1 : 0.4 + 0.3 * Math.abs(own)) + 0.4 * weaves, -1.0, 1.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (trail != null) {
            tag.putUUID("SmellTrail", trail);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        trail = tag.hasUUID("SmellTrail") ? tag.getUUID("SmellTrail") : null;
    }

    // ---------------------------------------------------------------- what she carries home of a bug (driver/hunt)

    /** How much weight she is on a bug, and how heavy a part she carries at her full pace. My picks. */
    public int strength() {
        return switch (build) {
            case SMALL -> 1;
            case MEDIUM -> 2;
            case SOLDIER -> 4;
        };
    }

    /** Whether she would take a part of a dead bug home now: she has a trail that leads there. */
    public boolean carriesParts() {
        return trail != null && tickCount >= noPartUntil; // (one of a colony has one only while she is out on the raid)
    }

    public void takesNoPartFor(int ticks) {
        noPartUntil = tickCount + ticks;
    }

    /**
     * With a part too heavy for her she is slower, at the worst half as fast; hardly when another helps her. For the legs: a mob goes with the square
     * of what they are told, and the root of so little is still over the speed at which the game stands a small one still ({@link DriverAnt#speedFor}).
     */
    public double loadPace() {
        BugLoads.Held held = BugLoads.heldBy(this);
        return held == null ? 1.0 : Math.sqrt(Mth.clamp((strength() + (isHelped() ? helper : 0)) / (double) held.part().weight(), isHelped() ? 0.85 : 0.5, 1.0));
    }

    /** Said every tick by the one who carries with her. */
    public void helpComes(int strength) {
        helpedUntil = tickCount + 3;
        helper = strength;
    }

    public boolean isHelped() {
        return tickCount < helpedUntil;
    }

    /** Whether another can go beside her with her load: on the open ground, not up a wall nor in a hole. */
    public boolean takesAlong() {
        return onGround() && !isClimbing() && getNavigator().getTunnelPose() == null && !getNavigator().isInChannel();
    }

    /** How far round the other one stands to the load (degrees), and how far from the load's middle her jaws have it (blocks). My picks. */
    private static final float BESIDE_TURNED = 50.0F;
    private static final double BESIDE_WIDTH = 0.02;

    /** Where the other one stands who has the far side of her load; to her left or right by that one's number. */
    public Vec3 beside(DriverAntEntity other, float partialTick) {
        BugLoads.Held held = BugLoads.heldBy(this);
        int side = besideTurn(other) > 0.0F ? 1 : -1;
        double ahead = 0.45 * bodyLength() + (held == null ? 0.0 : held.part().reach() * held.bug().modelScale * held.size() / 16.0);
        double yaw = Math.toRadians(Mth.rotLerp(partialTick, yBodyRotO, yBodyRot)), turned = yaw + Math.toRadians(besideTurn(other)), jaws = 0.45 * other.bodyLength();
        return getPosition(partialTick).add(-Math.sin(yaw) * ahead + Math.cos(yaw) * side * BESIDE_WIDTH + Math.sin(turned) * jaws, 0.0,
                Math.cos(yaw) * ahead + Math.sin(yaw) * side * BESIDE_WIDTH - Math.cos(turned) * jaws);
    }

    private static float besideTurn(DriverAntEntity other) {
        return other.getId() % 2 == 0 ? BESIDE_TURNED : -BESIDE_TURNED;
    }

    /** Server, every tick: she has the far side of that one's load and is where that one takes her; null: she is by herself again. */
    public void goesWith(@Nullable DriverAntEntity first) {
        entityData.set(DATA_WITH, first == null ? 0 : first.getId());
        if (first != null) {
            getNavigator().stop();
            Vec3 at = first.beside(this, 1.0F);
            setPos(at.x, at.y, at.z);
            setDeltaMovement(Vec3.ZERO);
            float yaw = first.yBodyRot + besideTurn(this);
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
    }

    public boolean goesWith() {
        return entityData.get(DATA_WITH) != 0;
    }

    @Override
    public boolean isTakenAlong() {
        return goesWith();
    }

    /** The players' side: she is where the first one is drawn, not where her own last message had her, or the two would swim against each other. */
    private void goAlong() {
        if (goesWith() && level().getEntity(entityData.get(DATA_WITH)) instanceof DriverAntEntity first) {
            Vec3 at = first.beside(this, 1.0F);
            lerpX = at.x;
            lerpY = at.y;
            lerpZ = at.z;
            lerpYRot = first.yBodyRot + besideTurn(this);
            lerpSteps = 1;
        }
    }

    // ---------------------------------------------------------------- hanging in a living curtain

    /**
     * Takes her place in a living curtain: from now the curtain moves her and draws her with its other ants, and she thinks
     * nothing, so she costs next to nothing. She is never saved: the curtain makes her anew.
     */
    public void hangIn(LivingCurtain curtain, int place) {
        entityData.set(DATA_CURTAIN, curtain.getId());
        entityData.set(DATA_PLACE, place);
        setNoGravity(true);
        setLengthMm(build.commonest);
        setPersistenceRequired();
    }

    /** The curtain she hangs in, 0 when she is an ant like any other. */
    public int curtain() {
        return entityData.get(DATA_CURTAIN);
    }

    /** Her place in it. */
    public int curtainPlace() {
        return entityData.get(DATA_PLACE);
    }

    /** She lets go for good: her place stays empty, and she falls, lands and runs off. */
    private void letGo() {
        int curtain = curtain();
        if (curtain == 0 || level().isClientSide) {
            return;
        }
        entityData.set(DATA_CURTAIN, 0);
        setNoGravity(false);
        if (level().getEntity(curtain) instanceof LivingCurtain of) {
            of.lost(entityData.get(DATA_PLACE));
        }
    }

    @Override
    public void tick() {
        if (curtain() == 0) {
            if (level().isClientSide) {
                goAlong();
            }
            super.tick();
            if (!colonyChecked && trail == null && !isRemoved() && level() instanceof ServerLevel server) {
                lookForColony(server);
            }
            return;
        }
        if (!level().isClientSide && !(level().getEntity(curtain()) instanceof LivingCurtain)) {
            discard();                          // her curtain's land was unloaded: it makes its ants anew when it comes back
            return;
        }
        if (level().isClientSide && lerpSteps > 0) {
            setPos(lerpX, lerpY, lerpZ);
            lerpSteps = 0;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (curtain() != 0) {
            if (source.is(DamageTypes.IN_WALL) || isInvulnerableTo(source)) {
                return false;
            }
            letGo();
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean shouldBeSaved() {
        return curtain() == 0 && super.shouldBeSaved();
    }

    @Override
    public boolean isPushable() {
        return curtain() == 0 && super.isPushable();
    }
}
