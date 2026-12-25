package com.antcolonies.savanna.animal;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.LifeStage;
import com.antcolonies.animal.Sex;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.colony.Colony;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.SteadyController;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The gemsbok / southern oryx (<i>Oryx gazella</i>; Neon's bull, cow and calf on one 31-bone rig, 14 clips,
 * {@code docs/handoff/gemsbok.md}; how it lives: {@code docs/plans/gemsbok.md}). Fun first, every number my pick.
 * <p>
 * One kind on the animal life kit ({@link AnimalLife}): its look follows its sex and age ({@link #look}), a calf growing
 * on the calf's model, then a teen on a grown one's drawn small. A herd is the gemsbok within {@link #HERD_REACH}, led by
 * its bull ({@link #leader}); its day is {@link GemsbokGoals}': grazing morning and afternoon, the midday rest in shade,
 * the night asleep with one standing watch, a drink in the afternoon where water is near. Whoever sees danger first
 * snorts and the herd stands up and bunches ({@link #alarm}); when it comes on, the herd gallops off ({@link #flee}); a
 * hurt one, a cornered one, and the grown ones round a hurt calf turn and fight with their horns ({@link #fight}). Cows
 * with a bull near carry and drop a calf at the midday rest ({@link #breed}); the newborn lies hidden for a while, its
 * mother keeping near.
 */
public class GemsbokEntity extends PathfinderMob implements GeoEntity, HasLife, IdleMoments.Idler<GemsbokEntity> {
    public static final float MODEL_SCALE = 1.0F;
    public static final int BLEND = 5;
    private static final double DRAW_DISTANCE = 96.0;
    private static final int WALK_HOLD = 3;
    /** Kept while a player is within this many blocks; past it, it may be removed. */
    public static final double KEEP_NEAR = 96.0;
    /** Gemsbok within this many blocks of each other are one herd. */
    public static final double HERD_REACH = 32.0;
    /** The herd's leader: a grown bull before a grown cow before a teen, then the lower id, so every member picks the same one. */
    private static final java.util.Comparator<GemsbokEntity> LEADS = java.util.Comparator
            .comparing((GemsbokEntity g) -> !(g.grown() && g.life.isMale())).thenComparing(g -> !g.grown())
            .thenComparing(Entity::getUUID);

    /** A cow carries this long (ticks: 2 days), looks for a bull this often, and needs him this near (blocks). */
    public static final int GESTATION = 48000, BREED_LOOK = 200;
    public static final double BULL_NEAR = 16.0;
    /** A newborn lies hidden this long (ticks: the midday rest it was born in). */
    public static final int HIDE_TICKS = 3000;
    /** After a scare it stays wary this long (ticks); a fight lasts this long after the last hurt; the horn warning before a charge. */
    static final int WARY_TICKS = 300, FIGHT_TICKS = 240, THREAT_TICKS = 20;
    /** A thing it runs from keeps it running while within this many blocks; one this near a running grown one is fought. */
    static final double RUN_ON = 28.0, CORNERED = 3.5;
    /** The day (ticks of the day clock, 0 is 6:00): the midday rest from 11:00 to 14:30, the night from 18:30 to 5:00. */
    static final int MIDDAY_FROM = 5000, MIDDAY_TO = 8500, NIGHT_FROM = 12500, NIGHT_TO = 23000;

    /**
     * The flats' toll: in the morning (9:00 to 11:00), one time in this many, a herd of at least this many grown ones loses
     * one to age and thirst ({@link #toll}); its body feeds the vultures and the hyenas.
     */
    static final int TOLL_FROM = 3000, TOLL_TO = 5000, TOLL_ONE_IN = 2, TOLL_HERD = 4;

    /** Synced activity states driving the non-locomotion GeckoLib clips. */
    public static final byte CALM = 0, GRAZE = 1, DRINK = 2, REST_START = 3, REST_LOOP = 4,
            SLEEP_LOOP = 5, REST_END = 6, HORN_THREAT = 7, HORN_GORE = 8;
    /** Its idle moments that it has alone, from this doing on, each its clip ({@link IdleMoments}). */
    private static final byte MOMENT = 9;
    private static final List<String> MOMENT_CLIPS = List.of("flies", "shake", "scratch_horn", "calf_play");
    /**
     * Those and its one with another ({@code docs/plans/idle-moments.md}; every number my pick): a calm pause has one in it
     * about one time in four, so long at least after the last (ticks), each with this much flat open room (blocks).
     */
    static final float MOMENT_CHANCE = 0.25F;
    private static final int MOMENT_REST = 240;
    private static final double MOMENT_ROOM = 1.3;
    private static final List<IdleMoments.Moment<GemsbokEntity>> MOMENTS = List.of(
            IdleMoments.Moment.alone("flies", 7, g -> IdleMoments.room(g, 0.7)),
            IdleMoments.Moment.alone("shake", 3, g -> IdleMoments.room(g, 0.7)),
            IdleMoments.Moment.alone("scratch_horn", 2, g -> g.grown() && IdleMoments.room(g, MOMENT_ROOM)),
            IdleMoments.Moment.alone("calf_play", 5, g -> g.isCalf() && IdleMoments.room(g, MOMENT_ROOM)),
            new IdleMoments.Moment<>("nudge", 3, GemsbokEntity::grown, IdleMoments.Stays.B, false,
                    o -> o.grown() && o.doing() == CALM && !o.walking()));

    /**
     * Its looks: each model, the share of a grown one's size the model is made at (the calf's small model 0.63), and its
     * box, eye height and health at the model's own size.
     */
    public enum Look {
        BULL("gemsbok", 1.0, 1.15F, 1.95F, 1.82F, 28.0),
        COW("gemsbok_female", 1.0, 1.08F, 1.88F, 1.75F, 24.0),
        CALF("gemsbok_baby", 0.63, 0.72F, 1.22F, 1.15F, 14.0);

        public final String model;
        public final double share;
        public final float width, height, eyeHeight;
        public final double maxHealth;

        Look(String model, double share, float width, float height, float eyeHeight, double maxHealth) {
            this.model = model;
            this.share = share;
            this.width = width;
            this.height = height;
            this.eyeHeight = eyeHeight;
            this.maxHealth = maxHealth;
        }

        public static Look byIndex(int idx) {
            Look[] values = values();
            return values[Mth.clamp(idx, 0, values.length - 1)];
        }
    }

    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(GemsbokEntity.class);
    private static final EntityDataAccessor<Byte> DATA_DOING =
            SynchedEntityData.defineId(GemsbokEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_DOING_ID =
            SynchedEntityData.defineId(GemsbokEntity.class, EntityDataSerializers.INT);

    /** Its half of the duet it plays now (synced, never saved: after a load it is simply free). */
    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> DATA_DUET =
            SynchedEntityData.defineId(GemsbokEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Its duets: one makes the other move over. */
    public static final Duets DUETS = Duets.of(GemsbokEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "gemsbok");

    private final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, DUETS, DATA_DUET, placement);
    private final IdleMoments<GemsbokEntity> idles = new IdleMoments<>(this, MOMENT_REST, MOMENTS);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    private final Wariness wariness = new Wariness();
    private int movedTick = -100;
    private double stride;
    private int doingTicks;
    private int goreTimer;
    private int shownDoingId = -1;
    @Nullable
    private GemsbokEntity leader;
    private List<GemsbokEntity> herd = List.of();
    private int herdCheck;
    /** Whether it lies down to sleep (the night) or to rest (midday): which loop follows the lying-down clip. */
    private boolean sleepNext;

    /** What scared it last, how long it stays wary (ticks), and until when (game time) it runs. */
    @Nullable
    private LivingEntity scare;
    private int wary;
    private long fleeFrom, fleeUntil;
    /** Where a hurt nothing alive did (a fire, a cactus) sent it running from; null when it runs from something alive. */
    @Nullable
    private Vec3 fleeSpot;
    /** The day (of the day clock) its herd's toll was last looked at. */
    private long tollDay = Long.MIN_VALUE;
    /** Its fight: until when (game time), and the horn warning's ticks left before the charge. */
    private long fightUntil;
    private int threatTicks;

    /** A cow's calf on the way: ticks left, 0 due, -1 none. Her last calf, while it lies hidden. */
    private int carrying = -1;
    @Nullable
    private UUID calf;
    /** A calf's mother, and how long it still lies hidden (ticks). */
    @Nullable
    private UUID mother;
    private int hidden;

    private static final Map<String, RawAnimation> FILM_CLIPS = new ConcurrentHashMap<>(), MOMENT_ANIMS = new ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.gemsbok.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.gemsbok.walk");
    private static final RawAnimation TROT = RawAnimation.begin().thenLoop("animation.gemsbok.trot");
    private static final RawAnimation GALLOP = RawAnimation.begin().thenLoop("animation.gemsbok.gallop");
    private static final RawAnimation GRAZE_ANIM = RawAnimation.begin().thenLoop("animation.gemsbok.graze");
    private static final RawAnimation DRINK_ANIM = RawAnimation.begin().thenLoop("animation.gemsbok.drink");
    private static final RawAnimation REST_START_ANIM = RawAnimation.begin().thenPlayAndHold("animation.gemsbok.rest_start");
    private static final RawAnimation REST_LOOP_ANIM = RawAnimation.begin().thenLoop("animation.gemsbok.rest_loop");
    private static final RawAnimation SLEEP_LOOP_ANIM = RawAnimation.begin().thenLoop("animation.gemsbok.sleep_loop");
    private static final RawAnimation REST_END_ANIM = RawAnimation.begin().thenPlay("animation.gemsbok.rest_end");
    private static final RawAnimation HORN_THREAT_ANIM = RawAnimation.begin().thenLoop("animation.gemsbok.horn_threat");
    private static final RawAnimation HORN_CHARGE_ANIM = RawAnimation.begin().thenLoop("animation.gemsbok.horn_charge");
    private static final RawAnimation HORN_GORE_ANIM = RawAnimation.begin().thenPlay("animation.gemsbok.horn_gore");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("animation.gemsbok.death");
    /** A grown one's: Neon's clip fits the calf's small model, and left a grown one lying a third of a block in the air on one horn's tip. */
    private static final RawAnimation DEATH_GROWN_ANIM = RawAnimation.begin().thenPlayAndHold("animation.gemsbok.death_grown");

    public GemsbokEntity(EntityType<? extends GemsbokEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
        moveControl = new HeavyTurn(this, 90.0F, new RunUp(this, 1.7, () -> 4.5, 5.0,
                () -> doing() == CALM && !duet.on()));   // (Minecraft's own turn; the run-up picks, a little over a zebra's)
        fitHealth();
        refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.2)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
        Duets.Player.define(builder, DATA_DUET);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // walled in by a pool's edge it climbs out before all else: neither its herd nor a flight gets it out of there
        goalSelector.addGoal(0, new SwimOutGoal(this, GemsbokGoals.WALK, 0.01, true));
        goalSelector.addGoal(1, new GemsbokGoals.HornAttackGoal(this, 1.35));
        goalSelector.addGoal(2, new GemsbokGoals.FleeGoal(this));
        goalSelector.addGoal(3, new GemsbokGoals.HideGoal(this));
        goalSelector.addGoal(4, IdleMoments.goal(this));
        goalSelector.addGoal(5, new GemsbokGoals.FollowHerdGoal(this));
        // calm in any water at all it goes ashore: its day does not run there, and a leader's herd stands with it (R14-1)
        goalSelector.addGoal(6, new SwimOutGoal(this, GemsbokGoals.WALK, 0.01));
        goalSelector.addGoal(6, new GemsbokGoals.DayGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F) {
            @Override
            public boolean canUse() {
                return !isSleeping() && super.canUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !isResting() && super.canUse();
            }
        });
    }

    // --- its life and look --------------------------------------------------------------------------------------------

    @Override
    public AnimalLife life() {
        return life;
    }

    /** Its look by its age and sex: a calf while young, then (a teen drawn small) a bull or a cow. */
    public Look look() {
        if (life == null || life.stage() == LifeStage.YOUNG) {
            return Look.CALF;
        }
        return life.isMale() ? Look.BULL : Look.COW;
    }

    /** Makes it a bull, a cow or a calf (tests, and gemsbok saved before the life kit). */
    public void become(Look look) {
        life.setUp(look == Look.CALF, look == Look.CALF ? null : look == Look.BULL ? Sex.MALE : Sex.FEMALE, random);
        grew();
        setHealth(getMaxHealth());
    }

    @Override
    public void grew() {
        fitHealth();
        refreshDimensions();
    }

    private void fitHealth() {
        var hp = getAttribute(Attributes.MAX_HEALTH);
        double max = look().maxHealth;
        if (hp != null && hp.getBaseValue() != max) {
            float share = getHealth() / getMaxHealth();      // (growing up it keeps its share of health, review R14-11)
            hp.setBaseValue(max);
            setHealth((float) (max * share));
        }
    }

    public boolean isCalf() {
        return look() == Look.CALF;
    }

    /** Whether it is fully grown (not a calf, not a teen). */
    public boolean grown() {
        return life.stage().grown();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_LIFE.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (life == null) {
            return super.getDefaultDimensions(pose);         // (asked while it is still being made)
        }
        Look l = look();
        float k = (float) (MODEL_SCALE / l.share);           // Minecraft multiplies this by its life's size
        return EntityDimensions.scalable(l.width * k, l.height * k).withEyeHeight(l.eyeHeight * k);
    }

    // --- its herd -----------------------------------------------------------------------------------------------------

    /** The other living gemsbok within {@link #HERD_REACH} (looked for again every two seconds). Server side. */
    List<GemsbokEntity> herd() {
        if (level().isClientSide) {
            return List.of();
        }
        if (tickCount >= herdCheck || leader != null && !leader.isAlive()) {
            herdCheck = tickCount + 40;
            herd = level().getEntitiesOfClass(GemsbokEntity.class, getBoundingBox().inflate(HERD_REACH, 12.0, HERD_REACH),
                    o -> o != this && o.isAlive());
            GemsbokEntity best = isCalf() ? null : this;
            for (GemsbokEntity other : herd) {
                if (!other.isCalf() && (best == null || LEADS.compare(other, best) < 0)) {
                    best = other;
                }
            }
            leader = best;
        }
        return herd;
    }

    /**
     * The herd's leader: the one that leads among the gemsbok within {@link #HERD_REACH} (itself, if it is that one), or
     * none for a calf with no grown one near. The others keep near it and lie down when it does.
     */
    @Nullable
    public GemsbokEntity leader() {
        if (level().isClientSide) {
            return null;
        }
        herd();
        return leader;
    }

    /**
     * Whom it keeps near: a calf its mother, a cow her hidden newborn, any other its leader (none for the leader itself).
     */
    @Nullable
    GemsbokEntity anchor() {
        if (level() instanceof ServerLevel level) {
            if (isCalf() && mother != null && level.getEntity(mother) instanceof GemsbokEntity m && m.isAlive()
                    && distanceToSqr(m) < 48.0 * 48.0) {
                return m;
            }
            if (calf != null) {
                if (level.getEntity(calf) instanceof GemsbokEntity c && c.isAlive() && c.hidden > 0) {
                    return c;
                }
                calf = null;
            }
        }
        GemsbokEntity lead = leader();
        return lead == this ? null : lead;
    }

    /**
     * Whether the night's watch is its turn: the grown ones of a herd stand watch one at a time, a minute each, in the
     * order of their ids (one alone sleeps).
     */
    boolean onWatch(long dayTime) {
        if (isCalf()) {
            return false;
        }
        int before = 0, others = 0;
        for (GemsbokEntity m : herd()) {
            if (!m.isCalf()) {
                others++;
                if (m.getUUID().compareTo(getUUID()) < 0) {
                    before++;
                }
            }
        }
        return others > 0 && dayTime / 1200 % (others + 1) == before;
    }

    /** The day clock where it stands (0 is 6:00, 24,000 a day, counting on over the days). */
    long dayClock() {
        return Colony.dayTimeAt(level(), blockPosition());
    }

    // --- what it is doing ---------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    public void setDoing(byte state) {
        if (entityData.get(DATA_DOING) != state || state == HORN_GORE) {
            entityData.set(DATA_DOING, state);
            entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
            doingTicks = 0;
        }
    }

    public boolean isResting() {
        byte d = doing();
        return d == REST_START || d == REST_LOOP || d == SLEEP_LOOP || d == REST_END;
    }

    public boolean isSleeping() {
        return doing() == SLEEP_LOOP;
    }

    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    /** Lies down, to sleep or to rest. */
    void lieDown(boolean sleep) {
        sleepNext = sleep;
        getNavigation().stop();
        setDoing(REST_START);
    }

    /** Gets up if it lies: at once (a fright), or with its getting-up clip. */
    void standUp(boolean atOnce) {
        byte d = doing();
        if (d == REST_LOOP || d == SLEEP_LOOP) {
            setDoing(atOnce ? CALM : REST_END);
        } else if (d == REST_START || d == REST_END && atOnce) {
            setDoing(CALM);
        }
    }

    /** Whether nothing is the matter: no fight, no flight, no scare, not lying hidden. */
    boolean calm() {
        return getTarget() == null && !fleeing() && wary <= 0 && hidden <= 0;
    }

    // --- its idle moments ({@link IdleMoments}) -------------------------------------------------------------------------

    @Override
    public Duets.Player duet() {
        return duet;
    }

    @Override
    public IdleMoments<GemsbokEntity> idles() {
        return idles;
    }

    /** For game tests: the idle moment's clip it plays now (a pair's without its part), or "", and how long one lasts (ticks). */
    public String momentClip() {
        String part = duet.clip();
        return part != null ? part.replaceAll("_[ab]$", "") : doing() >= MOMENT ? "animation.gemsbok." + MOMENT_CLIPS.get(doing() - MOMENT) : "";
    }

    public int momentTicks(String moment) {
        Duets.Duet pair = DUETS.duet(moment);
        return pair != null ? pair.ticks() : Clips.of(GemsbokEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "gemsbok").ticks("animation.gemsbok." + moment);
    }

    /** For game tests: whether it is in an idle moment. */
    public boolean inMomentForTests() {
        return idles.on();
    }

    @Override
    public boolean atEase() {
        return isAlive() && calm() && !isResting() && hurtTime == 0 && !isInWater() && !isPassenger();
    }

    @Override
    public boolean toFeet() {
        if (doing() == GRAZE || doing() == DRINK) {
            setDoing(CALM);
        }
        return !isResting();
    }

    @Override
    public void act(String clip) {
        setDoing((byte) (MOMENT + MOMENT_CLIPS.indexOf(clip)));
    }

    @Override
    public boolean acts(String clip) {
        return doing() == MOMENT + MOMENT_CLIPS.indexOf(clip) && doingTicks < Clips.of(GemsbokEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "gemsbok")
                .ticks("animation.gemsbok." + clip) + BLEND;
    }

    @Override
    public void stopActing() {
        if (doing() >= MOMENT) {
            setDoing(CALM);
        }
    }

    @Override
    public double stroll(boolean far) {
        return walkSpeed(GemsbokGoals.WALK);
    }

    /** Water within {@code reach} blocks of its feet, or null. */
    @Nullable
    BlockPos waterNear(int reach) {
        BlockPos origin = blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-reach, -2, -reach), origin.offset(reach, 0, reach))) {
            double d = p.distSqr(origin);
            if (d < bestD && com.antcolonies.colony.LandReady.at(level(), p) && level().getFluidState(p).is(FluidTags.WATER)
                    && level().getFluidState(p.above()).isEmpty()) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    @Override
    public void tick() {
        super.tick();
        duet.tick();                                         // (on its spot this tick: before the placement)
        placement.afterTick();
        double dx = getX() - xo;
        double dz = getZ() - zo;
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004) {
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        if (level().isClientSide) {
            return;
        }
        doingTicks++;
        idles.check();
        Duets.Beat beat = duet.beat();
        if (beat != null && duet.show() != null && beat.name().equals(duet.show().asB() ? "horns" : "push")) {
            playSound(SoundEvents.HORSE_BREATHE, 0.6F, getVoicePitch());
        }
        if (goreTimer > 0) {
            goreTimer--;
            if (goreTimer == 0 && doing() == HORN_GORE) {
                setDoing(getTarget() != null ? HORN_THREAT : CALM);
            }
        }
        byte d = doing();
        if (d == REST_START && doingTicks >= 33) {
            setDoing(sleepNext ? SLEEP_LOOP : REST_LOOP);
        } else if (d == REST_END && doingTicks >= 33) {
            setDoing(CALM);
        } else if (moved > 0.02 && !isResting() && d != CALM && d != HORN_GORE && d != HORN_THREAT) {
            setDoing(CALM);                                  // (its horns stay down through a fight: the charge's clip)
        }
        if (isAlive()) {
            mind();
            breed();
            toll();
        }
    }

    // --- danger -------------------------------------------------------------------------------------------------------

    /**
     * Whether it fears this at all: players (not spectators; a creative one is run from too, as the impala does), lions
     * (not cubs, nor one frozen flat) and crocodiles not under water.
     */
    static boolean danger(Entity e) {
        if (!e.isAlive() || e.isInvisible()) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator();
        }
        if (e instanceof LionEntity lion) {
            return !lion.isCub() && !lion.frozen();
        }
        return e instanceof CrocodileEntity croc && !croc.isUnderWater() || e instanceof AfricanElephantEntity elephant && elephant.scareReach() > 0.0;
    }

    /** How near it lets this come before it notices it (blocks): a player 20 (crouching 8, sprinting 28), a lion 24 (stalking 12), a crocodile 8. */
    static double noticeReach(Entity e) {
        if (e instanceof AfricanElephantEntity elephant) {
            return elephant.scareReach() + 3.0;
        }
        if (e instanceof Player p) {
            return p.isCrouching() ? 8.0 : p.isSprinting() ? 28.0 : 20.0;
        }
        if (e instanceof LionEntity lion) {
            return lion.stalking() ? 12.0 : 24.0;
        }
        return 8.0;
    }

    /** How near it lets this come before the herd runs (blocks): a player 10 (crouching 4, sprinting 16), a lion 16 (stalking 8), a crocodile 5. */
    static double fleeReach(Entity e) {
        if (e instanceof AfricanElephantEntity elephant) {
            return elephant.scareReach();
        }
        if (e instanceof Player p) {
            return p.isCrouching() ? 4.0 : p.isSprinting() ? 16.0 : 10.0;
        }
        if (e instanceof LionEntity lion) {
            return lion.stalking() ? 8.0 : 16.0;
        }
        return 5.0;
    }

    /** How much of its reach it sees with: asleep a third, lying or head down less than standing. */
    private double sight() {
        return switch (doing()) {
            case SLEEP_LOOP -> 0.35;
            case REST_START, REST_LOOP, REST_END -> 0.6;
            case GRAZE, DRINK -> 0.7;
            default -> 1.0;
        };
    }

    /** Whether it would fight this back: a living thing that can be hurt (never a creative player or another gemsbok). */
    private static boolean fightable(Entity e) {
        return e instanceof LivingEntity && e.isAlive() && !(e instanceof GemsbokEntity)
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e);
    }

    public boolean fleeing() {
        return level().getGameTime() < fleeUntil;
    }

    /** What scared it last (server side), or null. */
    @Nullable
    LivingEntity scare() {
        return scare;
    }

    /** The spot it runs from when nothing alive hurt it (server side), or null. */
    @Nullable
    Vec3 fleeSpot() {
        return fleeSpot;
    }

    /**
     * One of its walking paces for one of its size: a mob's pace grows with the square of its speed, so this makes a calf
     * half its mother's size walk half as fast, in its own walk (at the grown one's pace its short legs had to trot).
     */
    double walkSpeed(double pace) {
        return pace * Math.sqrt(getScale());
    }

    public boolean wary() {
        return wary > 0;
    }

    /**
     * Its mind for one server tick: the clocks of its scare, its hiding and its fight, and, every half second, its watch:
     * the worst danger it notices alarms the herd, or sets it running when it is within its flee reach. A player who has
     * stood still for ten seconds is minded no more ({@link Wariness}), so a herd can be watched from close by; a
     * newborn lying hidden lets everything come to 3 blocks. A grown one that has run a while and still has the danger
     * at its heels is cornered and fights.
     */
    private void mind() {
        long now = level().getGameTime();
        if (wary > 0) {
            wary--;
        }
        if (hidden > 0) {
            hidden--;
        }
        LivingEntity foe = getTarget();
        if (foe != null) {
            if (threatTicks > 0) {
                threatTicks--;
                getNavigation().stop();
                getLookControl().setLookAt(foe, 30.0F, 30.0F);
            }
            if (now > fightUntil || !foe.isAlive() || distanceToSqr(foe) > 24.0 * 24.0 || !fightable(foe)) {
                setTarget(null);                             // the fight is over: it makes off
                threatTicks = 0;
                if (doing() == HORN_THREAT) {
                    setDoing(CALM);
                }
                if (foe.isAlive()) {
                    startFlee(foe);
                }
            }
        } else if (wary > 0 && scare != null && !fleeing() && !isResting()) {
            getLookControl().setLookAt(scare, 30.0F, 30.0F);
        }
        if ((tickCount + getId()) % 10 != 0) {
            return;
        }
        if (scare != null && !scare.isAlive()) {
            scare = null;
        }
        LivingEntity worst = null;
        double worstShare = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32.0, 12.0, 32.0), GemsbokEntity::danger)) {
            if (e instanceof Player p && !wariness.minds(p, tickCount)) {
                continue;
            }
            double far = distanceTo(e);
            double notice = hidden > 0 ? 3.0 : e == scare ? RUN_ON : noticeReach(e) * sight();
            double share = far / (hidden > 0 ? 3.0 : fleeReach(e));
            if (far <= notice && share < worstShare) {
                worstShare = share;
                worst = e;
            }
        }
        if (worst == null || getTarget() != null) {
            return;
        }
        if (fleeing() && worst == scare) {
            fleeUntil = Math.max(fleeUntil, now + 40);
            if (!isCalf() && now - fleeFrom >= 30 && distanceTo(worst) < CORNERED && fightable(worst)) {
                fight(worst);
            }
        } else if (worstShare <= 1.0) {
            flee(worst);
        } else {
            alarm(worst);
        }
    }

    /** It has noticed a danger: it stands up and watches it, and at its first snort so does its herd. */
    void alarm(LivingEntity from) {
        boolean first = wary <= 0;
        hear(from);
        if (first) {
            playSound(SoundEvents.HORSE_BREATHE, 1.0F, 0.8F);
            for (GemsbokEntity m : herd()) {
                if (m.hidden <= 0) {
                    m.hear(from);
                }
            }
        }
    }

    private void hear(LivingEntity from) {
        // (galloping off from a fire, it sees one standing off but does not run from it too)
        if ((scare == null || wary <= 0) && !(fleeSpot != null && fleeing())) {
            scare = from;
        }
        wary = WARY_TICKS;
        standUp(false);
    }

    /** It runs from a danger, and its herd with it (a newborn lying hidden stays down; one in a fight fights on). */
    public void flee(LivingEntity from) {
        startFlee(from);
        for (GemsbokEntity m : herd()) {
            if (!m.fleeing() && m.getTarget() == null && m.hidden <= 0) {
                m.startFlee(from);
            }
        }
    }

    private void startFlee(LivingEntity from) {
        long now = level().getGameTime();
        hidden = 0;
        fleeSpot = null;
        scare = from;
        wary = WARY_TICKS;
        if (!fleeing()) {
            fleeFrom = now;
        }
        fleeUntil = Math.max(fleeUntil, now + 100);
        standUp(true);
    }

    /** Hurt by nothing alive (fire, a cactus, a fall): it gallops off from the spot, alone (BUGS 296). */
    private void startFlee(Vec3 spot) {
        long now = level().getGameTime();
        if (!fleeing()) {                                    // still burning as it runs: from where it began
            fleeFrom = now;
            fleeSpot = spot;
            scare = null;
        }
        fleeUntil = Math.max(fleeUntil, now + 100);
        standUp(true);
    }

    /** It turns on a foe: a moment's warning with its horns down, then the charge (never a calf). */
    public void fight(LivingEntity foe) {
        if (isCalf() || !fightable(foe)) {
            return;
        }
        if (getTarget() != foe) {
            setTarget(foe);
            standUp(true);
            getNavigation().stop();
            threatTicks = THREAT_TICKS;
            setDoing(HORN_THREAT);
        }
        fleeUntil = 0;
        fightUntil = level().getGameTime() + FIGHT_TICKS;
    }

    /** Whether its horn warning is still playing (the charge waits for it). */
    boolean warning() {
        return threatTicks > 0;
    }

    /**
     * Hurt, a grown one turns on what hurt it while the others run; when it is a calf that was hurt, the calf runs and
     * every grown one of the herd within 16 blocks turns on what did it. Hurt by nothing alive, it runs from the spot.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) {
            hidden = 0;
            if (source.getEntity() instanceof LivingEntity foe && !(foe instanceof GemsbokEntity)) {
                boolean can = fightable(foe);
                if (can && !isCalf()) {
                    fight(foe);
                } else {
                    startFlee(foe);
                }
                for (GemsbokEntity m : herd()) {
                    if (can && isCalf() && !m.isCalf() && m.distanceToSqr(this) < 16.0 * 16.0) {
                        m.fight(foe);
                    } else if (m.getTarget() == null) {
                        m.startFlee(foe);
                    }
                }
            } else if (source.getEntity() instanceof LivingEntity || !isAlive() || getTarget() != null) {
                standUp(true);
            } else {
                Vec3 spot = source.getSourcePosition();
                startFlee(spot != null ? spot : position());
            }
        }
        return hit;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!level().isClientSide) {
            setDoing(HORN_GORE);
            goreTimer = 15;
        }
        return super.doHurtTarget(target);
    }

    // --- calves -------------------------------------------------------------------------------------------------------

    /**
     * A cow's breeding (no courting walk: the herd lives together): every {@link #BREED_LOOK} ticks a grown cow ready to
     * breed (her life kit's wait; room for gemsbok round her, the calves on the way counted) with a grown bull within
     * {@link #BULL_NEAR} has bred and carries {@link #GESTATION}; once due, her calf is born at the midday rest.
     */
    private void breed() {
        if (!(level() instanceof ServerLevel level) || life.isMale() || !grown()) {
            return;
        }
        if (carrying > 0) {
            carrying--;
            return;
        }
        if (carrying == 0) {
            long t = dayClock() % 24000;
            if (t >= MIDDAY_FROM && t < MIDDAY_TO && calm() && onGround() && !isInWater()) {
                carrying = -1;
                giveBirth(level);
            }
            return;
        }
        if ((tickCount + getId()) % BREED_LOOK != 0 || !life.readyToBreed() || !roomToBreed(level)) {
            return;
        }
        for (GemsbokEntity m : herd()) {
            if (m.life.isMale() && m.grown() && distanceTo(m) <= BULL_NEAR) {
                life.bred();
                carrying = GESTATION;
                return;
            }
        }
    }

    /** Room for a calf: fewer gemsbok within 48 blocks, the calves on the way counted, than its life file's local limit. */
    private boolean roomToBreed(ServerLevel level) {
        int count = 0;
        for (GemsbokEntity g : level.getEntitiesOfClass(GemsbokEntity.class,
                getBoundingBox().inflate(com.antcolonies.animal.RoomToBreed.REACH), GemsbokEntity::isAlive)) {
            count += g.carrying >= 0 ? 2 : 1;
        }
        return count < life.numbers().localLimit();
    }

    /** Her calf is born at her side: newborn, knowing her, lying hidden for {@link #HIDE_TICKS} while she keeps near. */
    @Nullable
    public GemsbokEntity giveBirth(ServerLevel level) {
        GemsbokEntity born = com.antcolonies.savanna.registry.SavannaEntities.GEMSBOK.get().create(level);
        if (born == null) {
            return null;
        }
        born.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
        born.life.setUp(true, level.getRandom());
        born.life.setAge(0);
        born.grew();
        born.setHealth(born.getMaxHealth());
        HomeGroup.bornBeside(this, born, 1.2);
        born.mother = getUUID();
        born.hidden = HIDE_TICKS;
        if (isPersistenceRequired()) {
            born.setPersistenceRequired();       // kept as she is (a player's cow), as a tilapia's young are
        }
        level.addFreshEntity(born);
        calf = born.getUUID();
        return born;
    }

    /**
     * Once a morning its leader sees whether the deadwood flats take one of the herd ({@link #TOLL_ONE_IN}): never of a herd
     * under {@link #TOLL_HERD} grown ones, so the herd lives on (births and the world's own spawning fill it up again).
     */
    private void toll() {
        if ((tickCount + getId()) % 100 != 0) {
            return;
        }
        long clock = dayClock(), day = Math.floorDiv(clock, 24000L), t = Math.floorMod(clock, 24000L);
        if (day == tollDay || t < TOLL_FROM || t >= TOLL_TO || leader() != this) {
            return;
        }
        tollDay = day;
        for (GemsbokEntity m : herd()) {
            m.tollDay = day;
        }
        if (random.nextInt(TOLL_ONE_IN) == 0 && level().getBiome(blockPosition()).is(com.antcolonies.savanna.worldgen.Drylands.DEADWOOD_FLATS)) {
            GemsbokEntity one = weakest();
            if (one != null) {
                com.antcolonies.savanna.SavannaMod.LOGGER.debug("[gemsbok] {} dies of age and thirst at {}", one.getId(), one.blockPosition().toShortString());
                one.hurt(one.damageSources().starve(), Float.MAX_VALUE);
            }
        }
    }

    /**
     * Which of its herd would die: the oldest grown one that is not its leader, a cow carrying only if there is no other;
     * never one with a hidden calf, one a player keeps (named, or once on a lead: marked never to be removed, as their
     * calves are), or one under a tree or in water (its body lies where a vulture sees it).
     */
    @Nullable
    private GemsbokEntity weakest() {
        if (herd().stream().filter(GemsbokEntity::grown).count() + 1 < TOLL_HERD) {
            return null;
        }
        return herd().stream().filter(m -> m.isAlive() && m.grown() && m.calf == null && !m.hasCustomName() && !m.isPersistenceRequired()
                        && m.calm() && !m.isInWater()
                        && level().canSeeSky(m.blockPosition()))
                .max(java.util.Comparator.comparing((GemsbokEntity m) -> m.carrying < 0).thenComparing(m -> m.life.age())).orElse(null);
    }

    /** Ticks left of her carrying (0: due, under 0: none). */
    public int carryingLeft() {
        return carrying;
    }

    public void setCarrying(int ticks) {
        carrying = ticks;
    }

    /** Ticks a newborn still lies hidden. */
    public int hiddenLeft() {
        return hidden;
    }

    // --- the world ----------------------------------------------------------------------------------------------------

    /** Its death clip (20 ticks) played to its end, its body stays as a carcass, lying just so ({@link RemainsEntity.Kind#GEMSBOK}); one in deep water sinks away. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= 20 + BLEND && !level().isClientSide() && !isRemoved()) {
            if (level() instanceof ServerLevel level && getFluidHeight(FluidTags.WATER) < getBbHeight() * 0.5) {
                RemainsEntity.leave(level, RemainsEntity.Kind.GEMSBOK, position(), yBodyRot, getScale(), look().ordinal());
            } else {
                level().broadcastEntityEvent(this, (byte) 60);
            }
            remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    @Override
    public boolean isPushable() {
        return !isResting() && !placement.placed() && doing() < MOMENT && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!placement.placed()) {
            super.doPush(other);
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        // A calf only comes beside a grown gemsbok: the first of a group is always grown, so no calf stands alone.
        boolean grownNear = !level.getEntitiesOfClass(GemsbokEntity.class, getBoundingBox().inflate(16.0),
                other -> other != this && !other.isCalf()).isEmpty();
        life.setUp(grownNear && random.nextFloat() < 0.20F, random);
        grew();
        setHealth(getMaxHealth());
        return out;
    }

    /**
     * Where the world may spawn one: on solid dry ground at the ground's top (Minecraft's spawner draws one height in a
     * column; a land animal passes only where that height is the ground's top), never in or over water. Which land is the
     * spawn list's business: only the deadwood flats' list holds it.
     */
    public static boolean canSpawn(EntityType<GemsbokEntity> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) {
            return true;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.isSolidRender(level, pos.below())
                && level.getFluidState(pos).isEmpty()
                && pos.getY() == com.antcolonies.colony.GroundTop.y(level, pos.getX(), pos.getZ());
    }

    /** Kept near a player (as the tortoise), else removed far away (Minecraft's own rule past 128). */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (carrying >= 0) {
            tag.putInt("Carrying", carrying);
        }
        if (tollDay != Long.MIN_VALUE) {
            tag.putLong("TollDay", tollDay);
        }
        if (hidden > 0) {
            tag.putInt("Hidden", hidden);
        }
        if (mother != null) {
            tag.putUUID("Mother", mother);
        }
        if (calf != null) {
            tag.putUUID("Calf", calf);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        if (!tag.contains("Life") && tag.contains("Variant")) {
            become(Look.byIndex(tag.getByte("Variant")));    // saved before the life kit: bull, cow or calf
        }
        grew();
        carrying = tag.contains("Carrying") ? tag.getInt("Carrying") : -1;
        tollDay = tag.contains("TollDay") ? tag.getLong("TollDay") : Long.MIN_VALUE;
        hidden = tag.getInt("Hidden");
        mother = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
        calf = tag.hasUUID("Calf") ? tag.getUUID("Calf") : null;
    }

    // --- sounds -------------------------------------------------------------------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return isCalf() && !isResting() ? SoundEvents.GOAT_AMBIENT : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GOAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GOAT_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.7F;
    }

    @Override
    public float getVoicePitch() {
        return (isCalf() ? 1.4F : 0.85F) + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.GOAT_STEP, 0.12F, 0.9F);
    }

    // --- GeckoLib animations ------------------------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate).clock((g, clip, tick) -> g.duet.clock(clip, tick)));
    }

    private double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.93 + 0.14 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<GemsbokEntity> state) {
        AnimationController<GemsbokEntity> controller = state.getController();
        controller.setAnimationSpeed(1.0);

        Component customName = getCustomName();
        if (customName != null && customName.getString().startsWith("film:")) {
            String clip = customName.getString().substring(5);
            String fullName = clip.startsWith("animation.") ? clip : "animation.gemsbok." + clip;
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(fullName, c -> RawAnimation.begin().thenLoop(c)));
        }

        if (isDeadOrDying()) {
            return state.setAndContinue(isCalf() ? DEATH_ANIM : DEATH_GROWN_ANIM);
        }

        String part = duet.clip();
        if (part != null) {
            return state.setAndContinue(MOMENT_ANIMS.computeIfAbsent(part, n -> RawAnimation.begin().thenPlayAndHold(n)));
        }

        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d != CALM) {
                controller.forceAnimationReset();
            }
        }

        if (d >= MOMENT && d < MOMENT + MOMENT_CLIPS.size()) {
            return state.setAndContinue(MOMENT_ANIMS.computeIfAbsent("animation.gemsbok." + MOMENT_CLIPS.get(d - MOMENT), n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        if (d == HORN_GORE) {
            return state.setAndContinue(HORN_GORE_ANIM);
        }
        if (d == HORN_THREAT && !walking()) {
            return state.setAndContinue(HORN_THREAT_ANIM);
        }
        if (d == REST_START) {
            return state.setAndContinue(REST_START_ANIM);
        }
        if (d == REST_LOOP) {
            controller.setAnimationSpeed(loopRate());
            return state.setAndContinue(REST_LOOP_ANIM);
        }
        if (d == SLEEP_LOOP) {
            controller.setAnimationSpeed(loopRate());
            return state.setAndContinue(SLEEP_LOOP_ANIM);
        }
        if (d == REST_END) {
            return state.setAndContinue(REST_END_ANIM);
        }

        if (walking()) {
            // its paces are measured in its own size: a calf's short legs gallop at a lower speed. Each number is the
            // speed its clip's planted feet move at (measured from the clips: walk 0.036 blocks a tick, trot 0.15,
            // gallop 0.30, charge 0.28), so its feet hold the ground
            double pace = stride / Math.max(0.4, getScale());
            if (d == HORN_THREAT && !isCalf() && pace > 0.18) {
                controller.setAnimationSpeed(Mth.clamp(pace / 0.28, 0.85, 1.5));
                return state.setAndContinue(HORN_CHARGE_ANIM);
            }
            if (pace > 0.24) {
                controller.setAnimationSpeed(Mth.clamp(pace / 0.30, 0.85, 1.6));
                return state.setAndContinue(GALLOP);
            }
            if (pace > 0.11) {
                controller.setAnimationSpeed(Mth.clamp(pace / 0.15, 0.7, 1.4));
                return state.setAndContinue(TROT);
            }
            controller.setAnimationSpeed(Mth.clamp(pace / 0.036, 0.7, 2.6));
            return state.setAndContinue(WALK);
        }

        if (d == GRAZE) {
            controller.setAnimationSpeed(loopRate());
            return state.setAndContinue(GRAZE_ANIM);
        }
        if (d == DRINK) {
            controller.setAnimationSpeed(loopRate());
            return state.setAndContinue(DRINK_ANIM);
        }

        controller.setAnimationSpeed(loopRate());
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
