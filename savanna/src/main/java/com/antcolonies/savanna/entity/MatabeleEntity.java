package com.antcolonies.savanna.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyNews;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.ColonyBorn;
import com.antcolonies.entity.WorkerHunger;
import com.antcolonies.entity.goal.AllogroomGoal;
import com.antcolonies.entity.goal.AntWanderGoal;
import com.antcolonies.entity.goal.CarryEggGoal;
import com.antcolonies.entity.goal.ClampCareGoal;
import com.antcolonies.entity.goal.DigGoal;
import com.antcolonies.entity.goal.EatGoal;
import com.antcolonies.entity.goal.FeedLarvaGoal;
import com.antcolonies.entity.goal.FeedQueenGoal;
import com.antcolonies.entity.goal.FightGoal;
import com.antcolonies.entity.goal.GoInsideGoal;
import com.antcolonies.entity.goal.GroomGoal;
import com.antcolonies.entity.goal.NapGoal;
import com.antcolonies.entity.goal.RescueGoal;
import com.antcolonies.entity.goal.WaitAtNestGoal;
import com.antcolonies.entity.goal.WoundCareGoal;
import com.antcolonies.fight.Fights;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.block.MoundSoil;
import com.antcolonies.savanna.colony.Raid;
import com.antcolonies.savanna.colony.Raids;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.goal.BringPreyGoal;
import com.antcolonies.savanna.entity.goal.CarryRemainsGoal;
import com.antcolonies.savanna.entity.goal.MatabeleBiteOutGoal;
import com.antcolonies.savanna.entity.goal.MatabeleRaidGoal;
import com.antcolonies.savanna.entity.goal.MatabeleWayHomeGoal;
import com.antcolonies.savanna.entity.goal.MatabeleScoutGoal;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.antcolonies.savanna.registry.SavannaTags;
import com.antcolonies.savanna.species.SavannaNumbers;
import com.antcolonies.species.SpeciesProfile;
import com.antcolonies.species.SpeciesProfiles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Matabele ant worker (Megaponera analis), a major or a minor: the model, clips and climbing made in M8 step 1, put
 * into the game by the user 2026-10-23 with a spawn egg each. M8 step 1c: it belongs to a colony. Real Matabele workers
 * are one caste on a continuous spread of sizes (5 to 18 mm, the majors about twice the minors' length), so majors and
 * minors are both the colony's workers ({@link Caste#WORKER}); each rolls its own length from the species file's
 * {@code worker_sizes} once, keeps it for life, and is drawn (and its box sized) at that length with whichever of the
 * two models is nearer. Step 1d: it digs the way into its colony's nest (only to join the spaces already there) and
 * stays inside (real Megaponera leave the nest only to raid), except a scout out on its trip (step 3a,
 * {@link MatabeleScoutGoal}); the raids, the fights and the
 * prey pile come with M8's steps ({@code docs/plans/m8-matabele.md}). It joins the nearest Matabele colony when put
 * down with a spawn egg, and it gets hungry (the user's pick, 2026-10-24: with no prey pile yet, a colony with workers
 * starves).
 */
public class MatabeleEntity extends AbstractAntEntity implements ColonyBorn {
    /** Its species id. */
    public static final ResourceLocation SPECIES = SavannaSpecies.MATABELE;
    /** Majors and minors are the colony's workers, one caste on one size spread. */
    public static final String CASTE = Caste.WORKER;
    /** How close (in blocks) a Matabele colony must be for a new worker to join it. */
    private static final double JOIN_RADIUS = 32.0;
    private static final String LENGTH_TAG = "BodyLength";

    /** A foe this far below it (blocks) is stabbed down into. */
    private static final double BELOW = 0.4;
    /**
     * The two attacks, their moments read from the clips' key frames ({@code tools/matabele_anims.py}, M8 fight polish,
     * round A): attack_a, 1.2 s, the jaws shut on the termite at 0.23 s, the sting in at 0.56 s, let go at 1.05 s;
     * attack_b, 1.0 s, the bite into the hole at 0.21 s, the first stab at 0.55 s, let go at 0.88 s.
     */
    private static final Attack GRAB_AND_STING = new Attack("attack_a", 24, 5, 11, 21);
    private static final Attack STAB_DOWN = new Attack("attack_b", 20, 4, 11, 18);
    /** Biting a cover open: the clip of attack_b, a bite landing at once. */
    private static final Attack BITE_COVER = new Attack("attack_b", 20);
    /** How near (blocks, to the block's middle) it must be to bite a cover open, and how many bites it takes. */
    private static final double BITE_REACH = 1.8;
    private static final int BITES_TO_OPEN = 3;
    /** At most this many blocks a major opens at one fight spot (my pick: a few broken trenches, not a quarry). */
    private static final int OPENS_PER_SPOT = 6;
    /** A breach it found no way to is left this long (ticks). */
    private static final int NO_WAY_TICKS = 200;

    private boolean colonyChecked;
    /** The cover it is biting open, and how many bites it has given it (not saved). */
    @Nullable
    private BlockPos breaking;
    private int bites;
    /**
     * Step 2g, breaking in (not saved): the fight spot its count is for, the blocks it has opened there, the breach it is
     * working at (others leave it to it), where it is walking to bite it, and breaches it found no way to, until when.
     */
    @Nullable
    private BlockPos breachSpot;
    private int opened;
    @Nullable
    private BlockPos breach;
    @Nullable
    private BlockPos walkingToBreach;
    private final Map<BlockPos, Long> noWayTo = new HashMap<>();
    /** Its length in mm (0 until rolled, on its first tick). */
    private float lengthMm;
    @Nullable
    private WorkerHunger hunger; // (made on first use: the goals are set up before the fields, in the mob's constructor)

    public MatabeleEntity(EntityType<? extends MatabeleEntity> type, Level level) {
        super(type, level);
    }

    private WorkerHunger hunger() {
        if (hunger == null) {
            hunger = new WorkerHunger(this);
        }
        return hunger;
    }

    @Override
    public ResourceLocation species() {
        return SPECIES;
    }

    @Override
    public SpeciesProfile profile() {
        return SpeciesProfiles.get(SPECIES);
    }

    /** No body of its own kind yet (M8 step 5 has the dead carried home): it goes as any mob does. */
    @Override
    protected boolean leavesBody() {
        return false;
    }

    /**
     * A major: big and strong (the health and damage it really has come from the species file's {@code fight} numbers,
     * M8 step 2a; these are only the game's starting values). Majors and minors march
     * at one speed, about 2.5 blocks a second (the user's pick, 2026-10-24, lowered from 3 with the smaller majors; attribute 0.2275), the speed their walks are fitted to ({@code tools/anim_lab.py WALK_SPEED}).
     */
    public static AttributeSupplier.Builder createMajorAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2275)
                .add(Attributes.ATTACK_DAMAGE, 3.0);
    }

    /** A minor: half the length, lighter. */
    public static AttributeSupplier.Builder createMinorAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2275)
                .add(Attributes.ATTACK_DAMAGE, 1.5);
    }

    /** Majors and minors have the clamped walks and the twist (M8 step 2c). */
    @Override
    protected boolean hasClampClips() {
        return true;
    }

    /**
     * The goal table's number of the nest chores (feeding the queen and the young, carrying eggs, remains and prey home,
     * clamp care, rescue, wound care); review R6-8: "busy with a chore" asks this number ({@link #isBusyWithChore}).
     */
    private static final int CHORES = 2;

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // BUGS 102: shut in by the termites' seals, it bites its way out (ahead of the fight, see the goal).
        this.goalSelector.addGoal(-1, new MatabeleBiteOutGoal(this));
        // M8 step 2b: sent to fight (the skirmish command; the raids later), or hurt by a termite, it fights.
        this.goalSelector.addGoal(0, new FightGoal(this));
        // Step 1e: they eat from the prey pile, feed the queen and the larvae from it, carry eggs and carry the waste out
        // (real Megaponera: any nestmate does any of it, no special nurses).
        this.goalSelector.addGoal(1, new EatGoal(this, hunger()));
        this.goalSelector.addGoal(CHORES, new FeedQueenGoal(this));
        this.goalSelector.addGoal(CHORES, new FeedLarvaGoal(this));
        this.goalSelector.addGoal(CHORES, new CarryEggGoal(this));
        this.goalSelector.addGoal(CHORES, new CarryRemainsGoal(this));
        this.goalSelector.addGoal(CHORES, new ClampCareGoal(this)); // M8 2c: termites off nestmates' legs in the nest
        rescueGoal = new RescueGoal(this);
        this.goalSelector.addGoal(CHORES, rescueGoal); // M8 5: the hurt carried home, clamps pulled off on the field
        this.goalSelector.addGoal(CHORES, new WoundCareGoal(this)); // M8 5: wounds licked, infected ones treated
        // (the raid code review, finding 3: priority 1, so a scout or raider is really taken off its nest chores; chores
        // that carry something are never called to a raid or a scout's trip, and eating stands aside while it is out)
        scoutGoal = new MatabeleScoutGoal(this);
        this.goalSelector.addGoal(1, scoutGoal); // M8 3a: a major out scouting for termites
        this.goalSelector.addGoal(1, new MatabeleRaidGoal(this)); // M8 3b: walking in a raid (3c: fetching the stung)
        this.goalSelector.addGoal(1, new MatabeleWayHomeGoal(this)); // 3c: going home from the field by itself
        this.goalSelector.addGoal(CHORES, new BringPreyGoal(this)); // M8 3c: the termites carried home onto the prey pile
        this.goalSelector.addGoal(3, new DigGoal(this, () -> true));
        this.goalSelector.addGoal(4, new GoInsideGoal(this));
        this.goalSelector.addGoal(5, new WaitAtNestGoal(this));
        // M8 step 3Q: with nothing to do it mostly stands, by the queen and the prey pile (body_language.idle).
        // M8 3Q: at rest, now and then a nap, cleaning its antennae or a nestmate (each when idle; the wander rests first)
        this.goalSelector.addGoal(6, new NapGoal(this, false));
        this.goalSelector.addGoal(6, new GroomGoal(this));
        this.goalSelector.addGoal(6, new AllogroomGoal(this));
        this.goalSelector.addGoal(7, new AntWanderGoal(this, 1.0, 120, 8, () -> true).restsFirst(1.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** The body a new worker of the colony gets, by the dice: the major's or the minor's, as often as the size spread draws each. */
    public static EntityType<MatabeleEntity> pickBody(RandomSource random) {
        SavannaNumbers.WorkerSizes sizes = sizes();
        boolean major = sizes == null || sizes.majorModelFor(sizes.roll(random));
        return major ? SavannaEntities.MATABELE_MAJOR.get() : SavannaEntities.MATABELE_MINOR.get();
    }

    @Nullable
    private static SavannaNumbers.WorkerSizes sizes() {
        return SpeciesProfiles.get(SPECIES).section(SavannaNumbers.WORKER_SIZES).orElse(null);
    }

    /**
     * How many paralysed termites it can carry home from a raid (M8 step 3c): a major 4 to 10, a minor 1 to 3, the bigger
     * the more (real Megaponera: majors a bundle of up to about 12, minors 1 to 3; the species file's {@code raids.carry}).
     */
    public int termitesItCanCarry() {
        SavannaNumbers.WorkerSizes sizes = sizes();
        SavannaNumbers.CarryNumbers carry = SpeciesProfiles.get(SPECIES).section(SavannaNumbers.CARRY).orElse(null);
        if (sizes == null || carry == null) {
            return hasMajorBody() ? 6 : 2;
        }
        float length = lengthMm > 0.0F ? lengthMm : hasMajorBody() ? sizes.majorModelMm() : sizes.minorModelMm();
        return carry.loadFor(hasMajorBody(), length, sizes);
    }

    /**
     * Carrying termites the head is held up (M8 step 3c, the clips made in step 1): a stack of three or more with the
     * jaws opened round it ({@code carry}), one or two with the jaws nearly shut ({@code carry_small}). Any other load
     * as before (none: the head as the walk has it).
     */
    @Override
    @Nullable
    protected software.bernie.geckolib.animation.RawAnimation carryClip() {
        int held = MatabeleLoads.termitesHeldBy(this);
        return held >= 3 ? CARRY_STACK : held > 0 ? CARRY_FEW : null;
    }

    private static final software.bernie.geckolib.animation.RawAnimation CARRY_STACK =
            software.bernie.geckolib.animation.RawAnimation.begin().thenLoop("carry");
    private static final software.bernie.geckolib.animation.RawAnimation CARRY_FEW =
            software.bernie.geckolib.animation.RawAnimation.begin().thenLoop("carry_small");

    /** Whether this ant has the major's model (else the minor's). */
    public boolean hasMajorBody() {
        return getType() == SavannaEntities.MATABELE_MAJOR.get();
    }

    /** Its length in mm (0 before its first tick). */
    public float getLengthMm() {
        return lengthMm;
    }

    /**
     * Sets its length in mm (a test may: the largest and smallest for climbing) and with it the size it is drawn at and
     * its box, as {@link Attributes#SCALE} (the game sends it to the players and keeps it in the save).
     */
    public void setLengthMm(float length) {
        lengthMm = length;
        applyBodySize();
    }

    /**
     * Its own size on top of its model's (real sizes, 2026-11-05: the model's size factor, {@code InsectSizes}, makes
     * the model mm long on the scale; this makes it its own length): its length over its model's.
     */
    @Override
    protected float ownSize() {
        if (lengthMm <= 0.0F) {
            // (Review R6-1: no length yet, so no species file is asked. A screen never has a length, and the species
            // files are the server's alone: asking threw for a guest on a LAN world or a server. Its size comes
            // from the server, which sends the scale.)
            return 1.0F;
        }
        SavannaNumbers.WorkerSizes sizes = sizes();
        return sizes != null ? lengthMm / (hasMajorBody() ? sizes.majorModelMm() : sizes.minorModelMm()) : 1.0F;
    }

    @Override
    protected boolean hasColonyRole() {
        return true;
    }

    @Override
    public void keepOutOfColonies() {
        colonyChecked = true;
    }

    @Override
    public void joinColony(Colony colony) {
        setColonyId(colony.getId());
        colonyChecked = true;
        colony.setCount(CASTE, colony.getCount(CASTE) + 1);
    }

    @Override
    public long getLastMeal() {
        return hunger().getLastAte();
    }

    @Override
    public void setLastMeal(long gameTime) {
        hunger().setLastAte(gameTime);
    }

    /** Whether it has gone long enough without a meal to slow down. */
    public boolean isHungry() {
        return hunger().isHungry();
    }

    /** Tests: it last ate a meal interval and a little ago (hungry now, not yet slowed). */
    public void hungryForTests() {
        hunger().setLastAte(level().getGameTime() - profile().worker().mealIntervalTicks() - 20);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 20 == 0 && level() instanceof ServerLevel serverLevel) {
            hunger().tick(serverLevel);
        }
        if ((tickCount + getId()) % HEAL_EVERY == 0 && getHealth() < getMaxHealth() && isAlive() && !isDowned()) {
            Colony colony = getColony();
            if (colony != null && colony.nest().isInside(level(), blockPosition())) {
                heal(1.0F); // (resting in the nest, its wounds close slowly; wound care by nestmates is step 5)
            }
        }
    }

    /**
     * M8 step 3S: below this share of its health a raider is badly wounded, leaves the fight and walks home along the
     * trail (my pick, 40 percent; since the alarm rework's step 5, soldier bites of 1 and 1.5: about six bites send a major home, three a minor). Real: hurt Matabele call for help
     * and are carried home or limp (Frank et al. 2017); the carrying is step 5.
     */
    private static final float BADLY_WOUNDED = 0.4F;
    /** In its nest it gets back 1 health this often (ticks, a minute; my pick: a major badly hurt is well in about 8). */
    private static final int HEAL_EVERY = 1200;

    @Override
    public boolean badlyWounded() {
        return isAlive() && getHealth() <= getMaxHealth() * BADLY_WOUNDED;
    }

    /** What it remembers of its own scouting (its direction, its reach; saved). */
    private final ScoutMemory scoutMemory = new ScoutMemory();
    /** Its scouting goal (tests: the shape of its search walk). */
    @Nullable
    private MatabeleScoutGoal scoutGoal;

    @Nullable
    public MatabeleScoutGoal scoutGoalForTests() {
        return scoutGoal;
    }

    /** Its rescue goal (review R6-5: its walk home asks it whether it would answer a call now). */
    @Nullable
    private RescueGoal rescueGoal;

    @Nullable
    public RescueGoal rescueGoal() {
        return rescueGoal;
    }

    /**
     * Tests (BUGS 185): push its running scouting goal aside, as a higher goal (the bite-out reflex, a fight) does when
     * it takes the legs for a moment. Whether a scouting goal was running.
     */
    public boolean pushScoutAsideForTests() {
        for (net.minecraft.world.entity.ai.goal.WrappedGoal goal : goalSelector.getAvailableGoals()) {
            if (goal.getGoal() == scoutGoal && goal.isRunning()) {
                goal.stop();
                return true;
            }
        }
        return false;
    }

    /** Tests (BUGS 185): whether its scouting goal is running right now. */
    public boolean scoutRunningForTests() {
        for (net.minecraft.world.entity.ai.goal.WrappedGoal goal : goalSelector.getAvailableGoals()) {
            if (goal.getGoal() == scoutGoal && goal.isRunning()) {
                return true;
            }
        }
        return false;
    }

    /** What it remembers of its own scouting: its favourite direction, how far out it searches (saved). */
    public ScoutMemory scoutMemory() {
        return scoutMemory;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        hunger().save(tag);
        tag.putFloat(LENGTH_TAG, lengthMm);
        scoutMemory.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        hunger().load(tag);
        scoutMemory.load(tag);
        if (tag.contains(LENGTH_TAG)) {
            setLengthMm(tag.getFloat(LENGTH_TAG));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved() || !(level() instanceof ServerLevel serverLevel)) {
            return; // (back from being frozen, it may have gone into its colony's numbers, see colony.AwayLife)
        }
        // Once, on its first tick: its own length, from the size spread its model draws.
        if (lengthMm <= 0.0F) {
            SavannaNumbers.WorkerSizes sizes = sizes();
            if (sizes != null) {
                setLengthMm(sizes.rollFor(hasMajorBody(), getRandom()));
            }
        }
        // Once, on its first tick: a worker put down with a spawn egg joins the nearest Matabele colony.
        if (!colonyChecked) {
            colonyChecked = true;
            ColonyManager manager = ColonyManager.get(serverLevel);
            if (getColonyId() == null || manager.getColony(getColonyId()) == null) {
                Colony colony = manager.findNearest(blockPosition(), JOIN_RADIUS, SPECIES);
                setColonyId(null);
                if (colony != null) {
                    joinColony(colony);
                    manager.markChanged();
                }
            }
        }
    }

    // A dead worker leaves the colony's headcount.
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (getColonyId() != null && level() instanceof ServerLevel serverLevel) {
            ColonyManager manager = ColonyManager.get(serverLevel);
            Colony colony = manager.getColony(getColonyId());
            if (colony != null) {
                dropLoadOnDeath(serverLevel, colony);
                colony.setCount(CASTE, colony.getCount(CASTE) - 1);
                manager.markChanged();
            }
        }
    }

    @Override
    public String nestCaste() {
        return CASTE;
    }

    /** Its body in the species file's fight numbers: the major's or the minor's (M8 step 2a). */
    @Override
    public String fightBody() {
        return hasMajorBody() ? "major" : "minor";
    }

    /**
     * How it attacks (M8 step 2b, the user's pick, 2026-10-23): a termite in front is grabbed in the jaws and stung under
     * the body (attack_a); one below it, down in a broken tunnel, is bitten and stabbed down into (attack_b).
     */
    @Override
    protected Attack attackFor(LivingEntity foe) {
        return foe.getY() < getY() - BELOW ? STAB_DOWN : GRAB_AND_STING;
    }

    /**
     * A termite it cannot reach, under mud or in a gallery just under the ground (M8 step 2b): a major bites the cover
     * open (real Megaponera: the big workers break the termites' mud open, the small ones go in and sting). The cover is
     * the termites' mud over or beside the termite (sheeting, a cast), or a soft plug of termite soil over its gallery when
     * the sky is right above that; never the mound. It walks up to the cover, bites at it {@link #BITES_TO_OPEN} times
     * and the block falls away. A minor leaves it.
     */
    @Override
    public boolean openWayTo(ServerLevel level, LivingEntity foe) {
        if (!hasMajorBody()) {
            return false;
        }
        BlockPos cover = coverOver(level, foe.blockPosition());
        if (cover == null) {
            breaking = null;
            return false;
        }
        if (distanceToSqr(Vec3.atCenterOf(cover)) > BITE_REACH * BITE_REACH) {
            breaking = null;
            List<BlockPos> stands = new ArrayList<>();
            stands.add(cover.above());
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = cover.relative(side);
                if (!beside.equals(foe.blockPosition()) && level.getBlockState(beside).getCollisionShape(level, beside).isEmpty()) {
                    stands.add(beside);
                }
            }
            return getNavigator().moveTo(stands, 1.2);
        }
        return bite(level, cover);
    }

    /** One bite at the cover it is in reach of (its clip, the third bite opening it); false if it may not bite now. */
    private boolean bite(ServerLevel level, BlockPos cover) {
        return bite(level, cover, BITES_TO_OPEN, true);
    }

    /**
     * BUGS 102, shut in by the termites (a gallery packed behind it, a plug in a hole, a leak walled up while it was in
     * the pocket): one bite at a block of its trap in reach (see {@link #mayBiteOut}). A major opens it in
     * {@link #BITES_TO_OPEN} bites, a minor in {@link #MINOR_BITES_OUT} (my pick: the small jaws, slower; real Megaponera
     * minors dig too). The termites hear nothing of it: it is a way out, not a break-in. False if it may not bite now.
     */
    public boolean biteOut(ServerLevel level, BlockPos block) {
        if (distanceToSqr(Vec3.atCenterOf(block)) > BITE_REACH * BITE_REACH) {
            return false;
        }
        return bite(level, block, hasMajorBody() ? BITES_TO_OPEN : MINOR_BITES_OUT, false);
    }

    /** BUGS 102: how many bites a minor needs to open a block of its trap. */
    private static final int MINOR_BITES_OUT = 6;

    /** BUGS 102: whether the block is in its bite reach. */
    public boolean inBiteReach(BlockPos block) {
        return distanceToSqr(Vec3.atCenterOf(block)) <= BITE_REACH * BITE_REACH;
    }

    /**
     * BUGS 102: whether a Matabele shut in may bite through this block to get out: soil or termite mud (what it breaks open
     * at a raid), or the termites' plug of mound soil where it is a fresh seal: a raid seal, or a plug in or beside the
     * termites' tunnels and holes. Never the mound itself (its walls are hard, cemented with saliva), never wood or stone.
     */
    public static boolean mayBiteOut(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (mayBite(level, pos, state)) {
            return true;
        }
        if (state.is(BlockTags.DIRT)) {
            return true; // (raid flow: the ground is bitten only to get out of a trap, never to break in)
        }
        for (Colony colony : ColonyManager.get(level).getColonies()) {
            if (!SavannaSpecies.MACROTERMES.equals(colony.getSpecies()) || colony.getCenter().distSqr(pos) > 96 * 96
                    || !colony.profile().nest().isPlug(state)) {
                continue;
            }
            if (colony.part(SavannaParts.RAID_DEFENCE).map(part -> part.seals().contains(pos)).orElse(false)) {
                return true;
            }
            if (colony.part(SavannaParts.MOUND).map(part -> part.getParts(level).containsKey(pos)).orElse(false)) {
                return false;
            }
            if (colony.nest().isInside(level, pos)) {
                return true;
            }
            for (Direction side : Direction.values()) {
                if (colony.nest().isInside(level, pos.relative(side))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean bite(ServerLevel level, BlockPos cover, int needed, boolean tellTermites) {
        getNavigator().stop();
        getLookControl().setLookAt(Vec3.atCenterOf(cover));
        if (isStriking()) {
            return true; // the last bite's clip still plays
        }
        if (!standsToFight()) {
            return false; // not from a wall (the user's rule)
        }
        if (!cover.equals(breaking)) {
            breaking = cover;
            bites = 0;
        }
        playAttack(BITE_COVER);
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 0.6F, 1.4F);
        if (++bites >= needed) {
            if (tellTermites && level.getBlockState(cover).is(BlockTags.DIRT)) {
                groundBroken++; // (raid flow: never, the watch rule "no-ground-dug" looks)
            }
            level.destroyBlock(cover, false, this);
            breaking = null;
            if (tellTermites) {
                com.antcolonies.fight.FightDiary.note(this, "bites " + cover.toShortString() + " open");
            }
            if (!tellTermites) {
                return true;
            }
            opened++;
            // M8 step 2f: the colonies whose ground it is hear of it (the termites drum and seal the gallery behind them).
            for (Colony colony : ColonyManager.get(level).getColonies()) {
                double reach = colony.foragingRadius() + 8.0;
                if (colony.getCenter().distSqr(cover) <= reach * reach) {
                    colony.news().tell(level, ColonyNews.BROKEN_OPEN, new ColonyNews.BrokenOpen(cover.immutable(), this));
                }
            }
        }
        return true;
    }

    /** Raid flow: how many blocks of the ground (grass, dirt) it bit open to get at termites; 0 (watch rule "no-ground-dug"). */
    private int groundBroken;

    public int groundBroken() {
        return groundBroken;
    }

    /** Step 2g: the majors break in; the minors go in after the termites. */
    @Override
    public boolean breaksIn() {
        return hasMajorBody();
    }

    /**
     * Step 2g, the majors break in (real Megaponera: on arrival the big workers bite the termites' galleries and sheeting
     * open at once, the small ones go in): with no termite to go at, a major picks its own breach where it smells
     * termites round the spot ({@link #scentCells}): a block of termite mud or a soft plug over or beside a closed gallery cell
     * (or a mud cast itself), with open air over it to stand in; never wood, never the mound, never one another major
     * is at. It walks there and bites it open, then the next, up to {@link #OPENS_PER_SPOT} at the spot.
     */
    /** Game time until which it looks for no breach: it found none to open (review R3-10). */
    private long noBreachUntil;

    @Override
    public boolean breakIn(ServerLevel level, BlockPos spot, double reach) {
        if (!hasMajorBody()) {
            return false;
        }
        if (!spot.equals(breachSpot)) {
            breachSpot = spot.immutable();
            opened = 0;
            breach = null;
        }
        long now = level.getGameTime();
        noWayTo.values().removeIf(until -> until <= now);
        if (breach != null && (!isCover(level, breach) || noWayTo.containsKey(breach))) {
            breach = null; // opened (by it or another), or no way to it
        }
        if (breach == null) {
            if (opened >= OPENS_PER_SPOT) {
                return false;
            }
            if (now < noBreachUntil) {
                return false; // (review R3-10: it found none a moment ago; the look is two entity searches and every gallery cell)
            }
            breach = pickBreach(level, spot, reach);
            walkingToBreach = null;
            if (breach == null) {
                noBreachUntil = now + 20;
                return false;
            }
            com.antcolonies.fight.FightDiary.note(this, "picks a breach at " + breach.toShortString() + " (" + opened + " opened so far)");
        }
        if (distanceToSqr(Vec3.atCenterOf(breach)) <= BITE_REACH * BITE_REACH && standsToFight()) {
            walkingToBreach = null;
            return bite(level, breach);
        }
        if (walkingToBreach != null && !getNavigator().isDone()) {
            return true; // on its way
        }
        if (walkingToBreach != null && !standsToFight()) {
            // (BUGS 91: there, but not on a floor to bite from, a wall's foot say: it leaves this breach a while rather
            // than hold it for ever, so the others may take one near it)
            noWayTo.put(breach, now + NO_WAY_TICKS);
            breach = null;
            walkingToBreach = null;
            return false;
        }
        BlockPos target = breach;
        walkingToBreach = target;
        // (BUGS 91: a spot on a floor, as it bites only standing; a foothold on a bank's foot beside the cover was in
        // reach, but on the wall, so it waited there for ever)
        if (!getNavigator().moveTo(at -> at.surface() == Direction.DOWN
                && at.cell().distToCenterSqr(Vec3.atCenterOf(target)) <= (BITE_REACH - 0.3) * (BITE_REACH - 0.3)
                && !at.cell().equals(target), target, 2, 1.2)) {
            noWayTo.put(target, now + NO_WAY_TICKS);
            com.antcolonies.fight.FightDiary.note(this, "no way to the breach at " + target.toShortString());
            breach = null;
            walkingToBreach = null;
            return false;
        }
        return true;
    }

    /**
     * The breach it is working at, or null: one it still can work at (BUGS 189). A major bitten while breaking in (legs
     * gone, a soldier clamped on, badly wounded) leaves the fight and its breach with it: its claim kept every other major
     * off that cover and the one beside it for as long as it lived, carried home and all, so a feeding spot with one
     * gallery was never opened again and the raid stung nothing.
     */
    @Nullable
    public BlockPos holdsBreach() {
        return breach != null && getFightSpot() != null && !fightsNoMore() && !needsRescue() ? breach : null;
    }

    /**
     * <b>The one answer to "can a raid get at termites round this spot"</b> (BUGS 202, the soak of 2026-11-27: 13 of 27
     * watched attacks found nothing they might go for, most at a gallery dug in plain dirt under a whole log, with no mud
     * anywhere): some cell the raiders smell termites in ({@link #scentCells}: the termites there and their feeding
     * galleries and runways within {@code reach}) is open to walk into, or lies under or beside a cover a major may bite
     * open ({@link #coversOf}). The same cells and covers {@link #pickBreach} and {@link #scentNear} work from, so the
     * judge that sends a raid ({@code Raid.termitesThere}) and the raiders at the spot cannot disagree.
     */
    public static boolean wayIn(ServerLevel level, BlockPos spot, double reach) {
        for (BlockPos cell : scentCells(level, spot, reach, termiteCells(level, spot, reach))) {
            if (wayInto(level, cell)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a raider can get into this cell: open and not shut in (the small ones walk in), or under a cover a major bites open. */
    public static boolean wayInto(ServerLevel level, BlockPos cell) {
        return wayInto(level, cell, null);
    }

    /**
     * {@link #wayInto(ServerLevel, BlockPos)} with the raid's word on where its raiders' legs reach (BUGS 452), or null
     * for the blocks alone: a cell to walk in to counts only if a raider's legs reach it, one behind mud only if a
     * major's legs reach a floor to bite the mud from. The blocks say how one gets in; the legs whether one can.
     */
    public static boolean wayInto(ServerLevel level, BlockPos cell, @Nullable com.antcolonies.savanna.colony.RaidReach legs) {
        WayIn kind = wayIntoKind(level, cell);
        if (legs == null || !kind.wayIn()) {
            return kind.wayIn();
        }
        return kind == WayIn.WALK_IN ? legs.walksInto(cell) : coversOf(level, cell).stream().anyMatch(legs::bitesFrom);
    }

    /** How near (blocks, the middle of the block) a major stands to a cover it bites ({@link #breakIn}). */
    public static double biteReach() {
        return BITE_REACH;
    }

    /**
     * How a raider gets into a cell termites are in ({@link #wayInto}): it walks in, a major bites a cover open first
     * (with open sky over it, or, BUGS 452, only beside it under a roof: {@link #standBeside}, told apart in the raid
     * diary to measure how many termites the second rule opens), or no way (and of those, the ones by termite mud).
     */
    public enum WayIn {
        WALK_IN, BREAK_IN, BREAK_IN_UNDER_ROOF, BY_MUD, NONE;

        public boolean wayIn() {
            return this == WALK_IN || this == BREAK_IN || this == BREAK_IN_UNDER_ROOF;
        }
    }

    public static WayIn wayIntoKind(ServerLevel level, BlockPos cell) {
        if (level.getBlockState(cell).getCollisionShape(level, cell).isEmpty() && !Fights.isShutIn(level, cell)) {
            return WayIn.WALK_IN;
        }
        List<BlockPos> covers = coversOf(level, cell);
        if (!covers.isEmpty()) {
            return covers.stream().anyMatch(cover -> skyOver(level, cover)) ? WayIn.BREAK_IN : WayIn.BREAK_IN_UNDER_ROOF;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = cell.relative(side);
            if (side != Direction.DOWN && isMud(level.getBlockState(next))) {
                return WayIn.BY_MUD;
            }
        }
        return WayIn.NONE;
    }

    /** The breach to work at: the nearest cover over a cell it smells termites in, cells with a termite first. */
    @Nullable
    private BlockPos pickBreach(ServerLevel level, BlockPos spot, double reach) {
        Set<BlockPos> taken = new HashSet<>();
        for (MatabeleEntity other : level.getEntitiesOfClass(MatabeleEntity.class, getBoundingBox().inflate(reach * 2),
                other -> other != this && other.holdsBreach() != null)) {
            taken.add(other.breach);
        }
        Set<BlockPos> termites = termiteCells(level, spot, reach);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos cell : scentCells(level, spot, reach, termites)) {
            BlockState inCell = level.getBlockState(cell);
            if (!Fights.isShutIn(level, cell) && !isMud(inCell) && !isSoftTermiteSoil(inCell)) {
                continue; // open already: the minors go in
            }
            for (BlockPos cover : coversOf(level, cell)) {
                if (noWayTo.containsKey(cover) || taken.stream().anyMatch(other -> other.distManhattan(cover) <= 1)) {
                    continue;
                }
                double score = distanceToSqr(Vec3.atCenterOf(cover)) + (termites.contains(cell) ? 0.0 : 16.0);
                if (score < bestScore) {
                    bestScore = score;
                    best = cover;
                }
            }
        }
        return best;
    }

    /**
     * The covers a major may bite open into this closed cell: the cell itself if it is termite mud (a cast, a crust),
     * the block over it, or one beside it, each termite mud or a soft plug with open air over it to stand in.
     */
    private static List<BlockPos> coversOf(ServerLevel level, BlockPos cell) {
        List<BlockPos> covers = new ArrayList<>();
        BlockState inCell = level.getBlockState(cell);
        if (isMud(inCell) || isSoftTermiteSoil(inCell) && mayBite(level, cell, inCell)) {
            covers.add(cell.immutable()); // the termites' own mud, or a soft plug packed into the gallery
        }
        BlockPos above = cell.above();
        if (isCover(level, above)) {
            covers.add(above);
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = cell.relative(side);
            if (isCover(level, beside)) {
                covers.add(beside);
            }
        }
        return covers;
    }

    /**
     * Whether a Matabele may bite this block open (the user's rule, 2026-11-05; raid flow 2026-11-06: no longer grass or
     * dirt, real majors break the termites' sheeting open and never dig down through the ground): the termites' thin mud
     * (crust and casts) always, and the termites' building soil while it is still soft: fresh or setting ({@link MoundSoil#AGE} 0 or
     * 1, what a player digs with a shovel), as a plug packed into a hole or a gallery during the raid is. Real
     * Macrotermes build with soil mixed with saliva that sets hard as it dries; dry and old soil (a pickaxe for a player)
     * is too hard for the jaws. Never the mound's own standing pieces, however fresh (raiders do not attack the mound).
     */
    public static boolean mayBite(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(SavannaTags.MATABELE_BREAKS_OPEN)) {
            return true;
        }
        return isSoftTermiteSoil(state) && !isMoundPiece(level, pos);
    }

    /** Termite building soil still soft: fresh or setting (a finished block, or one still being built up in layers). */
    public static boolean isSoftTermiteSoil(BlockState state) {
        return state.hasProperty(MoundSoil.AGE) && !MoundSoil.isStoneHard(state.getValue(MoundSoil.AGE));
    }

    /** Whether this is a standing piece of a living termite colony's mound. */
    private static boolean isMoundPiece(ServerLevel level, BlockPos pos) {
        for (Colony colony : ColonyManager.get(level).getColonies()) {
            if (SavannaSpecies.MACROTERMES.equals(colony.getSpecies()) && colony.getCenter().distSqr(pos) <= 48 * 48
                    && colony.part(SavannaParts.MOUND).map(part -> part.getParts(level).containsKey(pos)).orElse(false)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a major may bite this block open: termite mud or soft termite soil it can get at, with open air over it
     * to stand in ({@link #skyOver}), or, for the termites' mud, beside it under a roof ({@link #standBeside}).
     */
    private static boolean isCover(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return mayBite(level, pos, state) && (skyOver(level, pos) || isMud(state) && standBeside(level, pos));
    }

    /** Open air over the block, under the open sky: a major stands on it and bites down (mud lying on the ground). */
    private static boolean skyOver(ServerLevel level, BlockPos pos) {
        BlockPos up = pos.above();
        return level.getBlockState(up).getCollisionShape(level, up).isEmpty() && Fights.isInTheOpen(level, up);
    }

    /**
     * BUGS 452: the termites' mud with an open cell beside it a raider can get to from the open (at most
     * {@link #STAND_STEPS} steps in from it): a crust plate on a log's side under the log's overhang, the open side of
     * a mud wall. Real Megaponera majors break the termites' sheeting wherever it lies; the old rule wanted open sky over
     * every cover, so such sheeting was no way in, and the termites behind it were counted as prey no raider went for.
     * The major still has to find a floor in bite reach to stand on (the legs' word, {@link #breakIn}).
     */
    private static boolean standBeside(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = pos.relative(side);
            if (level.getBlockState(beside).getCollisionShape(level, beside).isEmpty() && level.getFluidState(beside).isEmpty()
                    && Fights.stepsToTheOpen(level, beside, STAND_STEPS, cell -> false) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** How far in from the open (steps) a cell beside the termites' mud may lie for a major to stand in it and bite (my pick). */
    private static final int STAND_STEPS = 2;

    /** Where termites are round the spot, out or shut in (felt through the ground with the antennae). */
    private static Set<BlockPos> termiteCells(ServerLevel level, BlockPos spot, double reach) {
        Set<BlockPos> cells = new HashSet<>();
        for (AbstractAntEntity termite : level.getEntitiesOfClass(AbstractAntEntity.class, new AABB(spot).inflate(reach),
                insect -> SavannaSpecies.MACROTERMES.equals(insect.species()) && insect.isAlive() && !insect.isDowned()
                        && !insect.isSheltered())) {
            cells.add(termite.blockPosition());
        }
        return cells;
    }

    /**
     * Where it smells termites round the spot (step 2g): the termites themselves, and the feeding galleries and sheeting
     * runways of the termite colonies there (termite scent soaks their galleries), within {@code reach} of the spot.
     */
    private static Set<BlockPos> scentCells(ServerLevel level, BlockPos spot, double reach, Set<BlockPos> termites) {
        Set<BlockPos> cells = new HashSet<>(termites);
        for (Colony colony : ColonyManager.get(level).getColonies()) {
            if (!SavannaSpecies.MACROTERMES.equals(colony.getSpecies())) {
                continue;
            }
            for (BlockPos cell : colony.nest().foodWays().galleryCells()) {
                if (cell.closerThan(spot, reach)) {
                    cells.add(cell);
                }
            }
        }
        return cells;
    }

    /**
     * Step 2g: where it smells termites round the spot that it may walk to, the galleries opened and the termites in
     * them (the minors go in after them); for a major too, when it has nothing to break.
     */
    @Override
    public List<BlockPos> scentNear(ServerLevel level, BlockPos spot, double reach) {
        List<BlockPos> open = new ArrayList<>();
        for (BlockPos cell : scentCells(level, spot, reach, termiteCells(level, spot, reach))) {
            if (level.getBlockState(cell).getCollisionShape(level, cell).isEmpty() && !Fights.isShutIn(level, cell)) {
                open.add(cell);
            }
        }
        return open;
    }

    /** What covers this termite's cell that a major may bite open, nearest the sky first; null for nothing it may open. */
    @Nullable
    private static BlockPos coverOver(ServerLevel level, BlockPos cell) {
        BlockPos above = cell.above();
        BlockState roof = level.getBlockState(above);
        if (mayBite(level, above, roof) && (isMud(roof) || isSoftTermiteSoil(roof) || level.canSeeSky(above.above()))) {
            return above;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = cell.relative(side);
            BlockState wall = level.getBlockState(beside);
            if (isMud(wall) || isSoftTermiteSoil(wall) && mayBite(level, beside, wall)) {
                return beside;
            }
        }
        return null;
    }

    private static boolean isMud(BlockState state) {
        return state.is(SavannaBlocks.MUD_CRUST.get()) || state.is(SavannaBlocks.MUD_CAST.get());
    }

    @Override
    public void comeOutOfNest(Colony colony, long grownUpAt) {
        super.comeOutOfNest(colony, grownUpAt);
        colonyChecked = true;
        hunger().eat();
    }

    /** Out scouting it may be outside (M8 step 3a); otherwise the colony keeps it in (it leaves the nest only to raid). */
    @Override
    public boolean mayGoOut() {
        if (super.mayGoOut()) {
            return true;
        }
        return onRaidErrand();
    }

    /** The raid code review, finding 3: scouting, in a raid column or going home from one, it does not leave to eat. */
    @Override
    public boolean isOnColonyErrand() {
        return onRaidErrand();
    }

    /** Whether its colony has it out scouting, in a raid column or walking home from a raid (the raid tidy-up: was written twice). */
    private boolean onRaidErrand() {
        Colony colony = getColony();
        return colony != null && colony.part(SavannaParts.RAIDS)
                .map(raids -> raids.scouts().isScouting(getUUID()) || raids.isRaider(getUUID()) || raids.isGoingHome(getUUID())).orElse(false);
    }

    /**
     * Whether it is busy with a nest chore now: it runs a goal of the table's chore number (feeding the queen or the
     * young, carrying eggs, waste or prey, clamp care, rescue, wound care). Review R6-8: a hand-kept list of goal classes
     * forgot the rescue and the wound care, so the ants tending the wounded were the first taken for a raid.
     */
    public boolean isBusyWithChore() {
        return runsGoalAt(CHORES);
    }

    /** M8 step 3b: whether it walks in its colony's raid column now. */
    @Override
    public boolean isInAColumn() {
        Colony colony = getColony();
        return colony != null && colony.part(SavannaParts.RAIDS)
                .map(raids -> raids.isRaider(getUUID())).orElse(false);
    }

    /**
     * M8 step 3b, food first (the user, 2026-10-25; real raiders go for the termite workers, the prey, and fight the
     * soldiers only when they are in the way): on a raid a minor leaves a termite soldier for later unless it is right
     * there (within {@link #IN_THE_WAY} blocks) or clamped on a nestmate. M8 step 3S: a major takes on the soldiers as
     * readily as the workers (real Matabele majors attack termite soldiers more than the minors do, Corbara and Dejean
     * 2000). Off a raid (the skirmish, defending the nest) every foe ranks the same, nearest first.
     */
    @Override
    public int foeRank(LivingEntity foe) {
        if (!(foe instanceof TermiteSoldierEntity soldier) || !isInAColumn() || hasMajorBody()
                || foe.distanceToSqr(this) <= IN_THE_WAY * IN_THE_WAY) {
            return 0;
        }
        AbstractAntEntity held = soldier.clampingOn();
        return held != null && held.getColonyId() != null && held.getColonyId().equals(getColonyId()) ? 0 : 1;
    }

    /** A termite soldier this near a raider (blocks) is in its way, and fought like any termite. */
    private static final double IN_THE_WAY = 2.5;

    /**
     * Raid rework R7: a raider's warning squeak at a player near its column, this loud (real Megaponera columns
     * stridulate as a warning to big animals, Hoelldobler et al. 1994); the column decides who squeaks and how often.
     */
    public void warningSqueak(float volume) {
        if (!level().isClientSide && volume > 0.0F) {
            playSound(squeakSound(), volume, 0.9F + getRandom().nextFloat() * 0.25F);
        }
    }

    /** Its squeak (M8 step 2e): real Megaponera stridulate when held or when the nest is broken into. */
    @Override
    protected SoundEvent squeakSound() {
        return SavannaSounds.MATABELE_SQUEAK.get();
    }

    /**
     * M8 step 3Q: with nothing to do, staying in, it settles by the queen and the prey pile in her room (real Megaponera
     * crowd the brood chamber between raids, Yusuf 2026); none while it may go out or before the room is open.
     */
    @Override
    @Nullable
    public BlockPos idlePlace() {
        Colony colony = getColony();
        if (colony == null || !restsInRooms()) {
            return null;
        }
        if (wounds().isOpen()) {
            // M8 step 5: the hurt rest in the room nearest the entrance, where they are tended (my pick)
            List<BlockPos> hurtRoom = colony.nest().getHurtRoomCells(level());
            if (!hurtRoom.isEmpty()) {
                return hurtRoom.get(Math.floorMod(getId(), hurtRoom.size()));
            }
        }
        return colony.nest().getFinishedRoomCenter(level());
    }

    /**
     * M8 step 5: not while it is in a raid column (the column fetches its own hurt, {@code Raid}), nor out scouting
     * alone (review R6-5: its trip holds it, so a hurt nestmate calling for it stood calling for nobody). Walking home by
     * itself it does answer (the user's call, 2026-11-28, on R6-5: real Megaponera coming back from a raid pick up a
     * calling nestmate, Frank et al. 2017; {@code MatabeleWayHomeGoal} stands aside for the rescue).
     */
    @Override
    public boolean answersHelpCalls() {
        Colony colony = getColony();
        Raids raids = colony == null ? null : colony.part(SavannaParts.RAIDS).orElse(null);
        if (raids == null) {
            return true;
        }
        Raid column = raids.column();
        return (column == null || !column.has(getUUID())) && !(raids.scouts().isScouting(getUUID()) && !raids.isGoingHome(getUUID()));
    }

    /** M8 step 5: its clip file has the rescue clips (carried, gland_dab; tools/matabele_anims.py). */
    @Override
    protected boolean hasRescueClips() {
        return true;
    }

    /** M8 step 3Q: its clip file has the cleaning clips (tools/groom_motion.py), not the digging and carrying ones. */
    @Override
    protected boolean hasGroomClips() {
        return true;
    }
}
