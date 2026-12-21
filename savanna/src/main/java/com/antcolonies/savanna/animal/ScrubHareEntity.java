package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.GaitShift;
import com.antcolonies.entity.body.Gaits;
import com.antcolonies.entity.body.Placement;
import com.antcolonies.entity.body.SteadyController;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The scrub hare (M9 savanna land animals, 2026-11-28, {@code docs/plans/scrub-hare-game.md}; the user's pick, its model
 * and clips made in the model workshop, {@code tools/scrub_hare_models.py}). Animals are fun first: inspired by the real
 * scrub hare (<i>Lepus saxatilis</i>), every number my pick.
 * <p>
 * Its day ({@link ScrubHareGoals}): by day it lies up in a form in cover, sitting tight, pressed flat when something comes
 * near, and bursting out only at the last moment; from dusk till dawn it grazes, hops on, sits up to look round and washes;
 * out in the open it sits up and watches what comes, and bolts in a zigzag run when it comes too near. It never fights.
 * <p>
 * Its body: its clips by name from its clip file ({@link Clips}); its gaits (the hop, then the run) from its body plan,
 * each played at the speed its stride needs ({@link Gaits}, {@link GaitShift}); what it is doing synced as one byte.
 * <p>
 * The martial eagle's prey (2026-11-29, {@code docs/plans/martial-eagle-game.md}): partner B of the eagle's swoop, the duet
 * {@code eagle_snatch} from the eagle's own table ({@link MartialEagleEntity#DUETS}), grazing when it starts; at its end the
 * hare is dead ("taken"): its {@code dead} clip held, no loot, its body left lying while its eagle feeds and gone when it is
 * eaten.
 */
public class ScrubHareEntity extends PathfinderMob implements GeoEntity, HasLife, Duets.Dancer, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced). Calm is sitting up, or moving in its gait. */
    public static final byte CALM = 0, GRAZE = 1, REST = 2, FLAT = 3, WASH = 4;
    /** Each doing's clip (calm: sitting up, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "graze", "rest", "flat", "wash"};

    /** The model is made at its real size (0.8 blocks nose to tail, 16 px a block); drawn at this share of it. */
    public static final float MODEL_SCALE = 1.0F;
    /**
     * The clips' blend (ticks): GeckoLib eases from one clip into the next this long, then plays the new one from its start.
     * Read by {@code tools/clip_check.py} (its plan's {@code checks.blend}).
     */
    public static final int BLEND = 4;
    /** Drawn this far off (blocks): Minecraft would draw a box this small only to about 30. */
    static final double DRAW_DISTANCE = 48.0;
    /** Within this many blocks of a player it is never removed (as the river's small life). */
    static final double KEEP_NEAR = 96.0;
    /** Its gait speeds on level land (blocks a second): the hop as it forages, the bolt (a sprinting player runs 5.6). */
    static final double HOP_SPEED = 1.6, RUN_SPEED = 6.5;
    /** It moved within this many ticks: it is drawn in its gait. */
    static final int WALK_HOLD = 3;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(ScrubHareEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(ScrubHareEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(ScrubHareEntity.class);
    private static final EntityDataAccessor<CompoundTag> DATA_DUET = SynchedEntityData.defineId(ScrubHareEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** Killed by an eagle in its duet (synced: drawn dead, not dying). */
    private static final EntityDataAccessor<Boolean> DATA_TAKEN = SynchedEntityData.defineId(ScrubHareEntity.class, EntityDataSerializers.BOOLEAN);
    /** A taken hare's body lies this long at most while its eagle feeds, and this long once it has gone (ticks). */
    static final int BODY_KEPT = 2400, BODY_LEFT = 600;
    /**
     * Food for an eagle's chick (2026-12-01): carried in a male eagle's talons (synced: drawn at his feet by his renderer,
     * not by its own), then lying on his nest till it is eaten, or this long at most (ticks, my pick: 5 minutes).
     */
    private static final EntityDataAccessor<Boolean> DATA_CARRIED = SynchedEntityData.defineId(ScrubHareEntity.class, EntityDataSerializers.BOOLEAN);
    static final int NEST_KEPT = 6000;
    /** Carried: the last tick its eagle held it, and the tick it was taken up. */
    private int heldTick, pickedTick;
    /** Carried but not held for this long (ticks): its eagle is gone, or did not load with it, and it falls. */
    static final int HOLD_LOST = 40;
    /**
     * Taken up, it is drawn going from where it lay up into its eagle's talons over this many ticks (filmed 2026-12-01: at
     * once it jumped 0.6 blocks in a tick); the server keeps it where it lay meanwhile, so both sides start from there.
     */
    public static final int LIFT_EASE = 10;
    /**
     * Dead, it lies on its right side (its clip {@code dead}), so its body lies to its right of where it stands: its middle
     * this far (blocks at size 1; its ears out to 0.86; measured in the film's recording, 2026-12-01). Laid on a nest, and
     * hung in talons, its body's middle is put where it should be, not its feet.
     */
    public static final double LYING_SIDE = 0.32;
    /** Both sides: the tick it was seen taken up (-1 while not carried). */
    private int carriedSince = -1;
    /** On a nest as food, and since when (its death's count). */
    private boolean nestFood;
    private int nestSince;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** Its gaits (hop, run) from its body plan. */
    final Gaits gaits = BodyPlans.gaitsOf("scrub_hare");
    /** The gait drawn (client): a change waits for the stride's matching moment. */
    private final GaitShift gaitShift = new GaitShift();
    /** Set on its place by its game code (the eagle's duet), not walking there: nothing pushes it. */
    final Placement placement = new Placement(this);
    private final Duets.Player duet = new Duets.Player(this, MartialEagleEntity.DUETS, DATA_DUET, placement);
    /** Its eagle (the entity's id) while in its duet and on its kill, and whether its body has been eaten. */
    private int takenBy = -1;
    private boolean eaten;
    /** Taken: the last tick (its death's count) its eagle was on it or held it; its body lies {@link #BODY_LEFT} from then. */
    private int leftAt;

    /** The game tick its doing started. */
    int doingSince;
    /** The last tick it moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;

    /** The middle of its home range (where it first came; it wanders back to it), and its form (where it lies up by day). */
    @Nullable
    BlockPos home;
    @Nullable
    BlockPos form;
    /** What it is wary of now (seen within its notice reach), and what it runs from (null: nothing). */
    @Nullable
    Entity wary;
    @Nullable
    Entity fright;
    /** Where it was frightened from when nothing can be named (a hit from nowhere), and until when it runs (its tick). */
    @Nullable
    net.minecraft.world.phys.Vec3 frightFrom;
    int boltUntil;
    /** The last tick it noticed a danger, and until when it sits up and looks back after a bolt (its ticks). */
    int waryLast = -1000, sitUntil;
    /** Until when it stays jumpy after a bolt (its tick): no sitting to watch, it runs again at the first sight. */
    int jumpyUntil;
    /**
     * Led by a game test or the film camera ("Led:1b"): its own goals are off, so only where it is sent moves it.
     */
    public boolean led;

    /**
     * Where its eyes go (drawn only, {@code client/ScrubHareModel}): what it is wary of, the same rules as its mind's
     * ({@link #noticeReach}), else anything stirring within 6 blocks. My picks.
     */
    public final Attention attention = new Attention(16.0, ScrubHareEntity::catchesEye);

    public ScrubHareEntity(EntityType<? extends ScrubHareEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 6.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        ScrubHareGoals.register(this, goalSelector);
    }

    @Override
    public AnimalLife life() {
        return life;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
        Duets.Player.define(builder, DATA_DUET);
        builder.define(DATA_TAKEN, false);
        builder.define(DATA_CARRIED, false);
    }

    @Override
    public Duets.Player duet() {
        return duet;
    }

    /** Whether an eagle took it (dead in its feet). */
    public boolean taken() {
        return entityData.get(DATA_TAKEN);
    }

    /** Whether its own mind runs: not led, not in a duet. */
    boolean free() {
        return !led && !duet.on();
    }

    /** Killed by this eagle as its swoop would (tests). */
    public void takenForTests(MartialEagleEntity eagle) {
        taken(eagle.getId());
    }

    /** Whether it is carried in an eagle's talons (both sides). */
    public boolean carried() {
        return entityData.get(DATA_CARRIED);
    }

    /** Taken up in an eagle's talons (its body from now drawn at his feet, kept over where it lay, under him). */
    void pickUp() {
        heldTick = tickCount;
        pickedTick = tickCount;
        setNoGravity(true);
        entityData.set(DATA_CARRIED, true);
    }

    /**
     * Its eagle holds it this tick: kept just under him, where it is drawn (so the game sends it to players with him, and
     * a drop moves it only a little: kept at the height it was taken from, it slid up from the ground onto the nest over
     * a few frames, filmed 2026-12-01); where it lay till its lift into the talons is drawn.
     */
    void followCarrier(MartialEagleEntity eagle) {
        heldTick = tickCount;
        setDeltaMovement(Vec3.ZERO);
        if (tickCount - pickedTick > LIFT_EASE + 2) {
            setPos(eagle.getX(), eagle.getY() - 0.2, eagle.getZ());
        }
    }

    /** How far into its lift into the talons it is drawn (0 where it lay, 1 in the talons; both sides). */
    public float liftDrawn(float partialTick) {
        if (carriedSince < 0) {
            return 0.0F;
        }
        float f = Mth.clamp((tickCount - carriedSince + partialTick) / LIFT_EASE, 0.0F, 1.0F);
        return f * f * (3.0F - 2.0F * f);
    }

    /** Let go in the air (its eagle killed or gone): it falls. */
    void letFall() {
        entityData.set(DATA_CARRIED, false);
        setNoGravity(false);
    }

    /** Dropped on its eagle's nest, its body's middle lying at {@code at}, along {@code yaw}: food for the chick till eaten. */
    void dropOnNest(Vec3 at, float yaw) {
        entityData.set(DATA_CARRIED, false);
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        // (its body lies to its right: its feet set that far to its left)
        float r = yaw * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(r), fz = Mth.cos(r), side = LYING_SIDE * getScale();
        moveTo(at.x + fz * side, at.y, at.z - fx * side, yaw, 0.0F);
        yBodyRot = yaw;
        yBodyRotO = yaw;
        yHeadRot = yaw;
        yHeadRotO = yaw;
        nestFood = true;
        nestSince = deathTime;
    }

    /** Whether it lies on a nest as food for a chick (not yet eaten). */
    public boolean nestFood() {
        return nestFood && !eaten && !isRemoved();
    }

    /** Whether an eagle's nest is still under it or by it (its box lies up to half a block off the nest's middle). */
    private boolean onNest() {
        BlockPos at = blockPosition();
        if (!LandReady.box(level(), at.getX() - 1, at.getZ() - 1, at.getX() + 1, at.getZ() + 1)) {
            return true;                                     // (not loaded: it cannot have changed)
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 0, 1))) {
            if (level().getBlockState(p).getBlock() instanceof com.antcolonies.savanna.block.EagleNestBlock) {
                return true;
            }
        }
        return false;
    }

    /** Its eagle has eaten it: its body goes. */
    void eaten() {
        eaten = true;
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    /**
     * Starts a doing and its clip. The doing it is on already goes on as it is, unless it is a one-shot that has played
     * out, which plays again from its start.
     */
    public void setDoing(byte doing) {
        byte now = doing();
        if (doing == now && !(oneShot(now) && doingFor() >= doingTicks(now))) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
    }

    /** Ticks since its doing started. */
    int doingFor() {
        return tickCount - doingSince;
    }

    /** How far into its doing's clip it is (clip ticks; below 0 while the clip is still being eased into). */
    public int clipTick() {
        return doingFor() - BLEND;
    }

    /** A doing whose clip plays once (its clip file says so: the wash). */
    static boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    /** How long a one-shot doing lasts (ticks: its clip and its blend in); 0 for the loops. */
    static int doingTicks(byte doing) {
        return oneShot(doing) ? clips().ticks(DOING_CLIPS[doing]) + BLEND : 0;
    }

    /** Whether it lies in its form now (resting or pressed flat). */
    public boolean lyingUp() {
        byte d = doing();
        return d == REST || d == FLAT;
    }

    /** Whether it is running from something now. */
    public boolean bolting() {
        return tickCount < boltUntil;
    }

    /** Whether it is the time it lies up (7:00 to 17:00: real scrub hares come out at dusk and go in at dawn). */
    public boolean lyingUpTime() {
        long t = com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;   // the one shared day clock
        return t >= LIE_UP_FROM && t < LIE_UP_TO;
    }

    static final long LIE_UP_FROM = 1000L, LIE_UP_TO = 11000L;

    /**
     * The speed setting (a share of its speed attribute, as routes take) that moves it this many blocks a second on level
     * land: Minecraft squares it on land, so it moves (attribute x setting)^2 / 0.454 blocks a tick (the otter's
     * {@code speedFor}, measured there).
     */
    double speedFor(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0 * 0.454) / getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    // --- what it fears ------------------------------------------------------------------------------------------------

    /**
     * How near it lets this come before it notices it (blocks; 0: never): lying up in its form, anything within 10 (a
     * crouching player 5); out, within 12 (crouching 6). Players in spectator are never seen, nor invisible ones; a lion
     * frozen flat is not seen. Its hunters and big biters only: players, lions, crocodiles, monitors.
     */
    double noticeReach(Entity e) {
        if (!danger(e)) {
            return 0.0;
        }
        boolean crouching = e instanceof Player p && p.isCrouching();
        double reach = lyingUp() ? 10.0 : 12.0;
        return crouching ? reach * 0.5 : reach;
    }

    /**
     * How near it lets this come before it runs (blocks): lying up it sits tight till 3 (a crouching player 2); out, 6
     * (crouching 3), a player sprinting 12, a lion on the move 16, a creeping one 6. Jumpy after a bolt: as soon as it
     * notices it.
     */
    double boltReach(Entity e) {
        if (!danger(e)) {
            return 0.0;
        }
        if (tickCount < jumpyUntil) {
            return noticeReach(e);
        }
        boolean crouching = e instanceof Player p && p.isCrouching();
        if (lyingUp()) {
            return crouching ? 2.0 : 3.0;
        }
        if (e instanceof Player p && p.isSprinting()) {
            return 12.0;
        }
        if (e instanceof LionEntity lion) {
            return lion.stalking() ? 6.0 : 16.0;
        }
        return crouching ? 3.0 : 6.0;
    }

    /** Whether it fears this at all (its hunters and big biters). */
    static boolean danger(Entity e) {
        if (!e.isAlive() || e.isInvisible()) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator();
        }
        if (e instanceof LionEntity lion) {
            return !lion.frozen();
        }
        return e instanceof CrocodileEntity || e instanceof MonitorEntity;
    }

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (danger(seen)) {
            boolean crouching = seen instanceof Player p && p.isCrouching();
            return distance < (crouching ? 6.0 : 12.0) ? 0.4 : 0;
        }
        return moving && !(seen instanceof ScrubHareEntity) && distance < 6.0 ? 1.0 : 0;
    }

    /** Runs from this (or from where it was hit, {@code from}, when nothing can be named): ticks of running at most. */
    void bolt(@Nullable Entity from, @Nullable net.minecraft.world.phys.Vec3 at) {
        fright = from;
        frightFrom = from != null ? from.position() : at;
        boltUntil = tickCount + BOLT_TICKS;
        jumpyUntil = tickCount + BOLT_TICKS + JUMPY_TICKS;
        form = null;                                         // found: it lies up somewhere else
        setDoing(CALM);
    }

    /** A bolt runs at most this long (ticks; 20 to 28 blocks at its run take about 4 s), and leaves it jumpy this long after. */
    static final int BOLT_TICKS = 120, JUMPY_TICKS = 200;

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) {
            Entity by = source.getEntity();
            bolt(by, by == null ? (source.getSourcePosition() != null ? source.getSourcePosition() : position()) : null);
        }
        return hit;
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (carried() != carriedSince >= 0) {
            carriedSince = carried() ? tickCount : -1;
        }
        Duets.Step played = duet.tick();                // (on its duet's spot this tick, both sides: before the placement)
        placement.afterTick();
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.004) {
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.5;
            movedTick = tickCount;
        }
        if (level().isClientSide) {
            attention.tick(this);
            return;
        }
        if (home == null) {
            home = blockPosition();
        }
        Duets.Show show = duet.show();
        if (show != null) {
            takenBy = show.partner();
            Duets.Duet d = duet.duet();
            Duets.Beat dead = null;
            for (Duets.Beat b : d == null ? java.util.List.<Duets.Beat>of() : d.beats()) {
                if (b.name().equals("hare_dead")) {
                    dead = b;
                }
            }
            if (show.asB() && dead != null && duet.clipTick() >= dead.tick() && !taken()) {
                entityData.set(DATA_TAKEN, true);           // still in its clip: from here it is drawn dead, and dies so
            }
        }
        if (played == Duets.Step.DONE || played == Duets.Step.CUT && taken()) {
            taken(takenBy);                                  // the eagle's duet played out: dead in its feet
            return;
        }
        if (played == Duets.Step.ON || played == Duets.Step.DONE) {
            return;
        }
        ScrubHareGoals.look(this);
        byte d = doing();
        if (oneShot(d) && doingFor() >= doingTicks(d)) {
            setDoing(CALM);                                  // a wash played out: it sits up again
        }
        if (moved > 0.02 && d != CALM) {
            setDoing(CALM);                                  // moving: drawn in its gait
        }
    }

    /** Whether it walks (drawing only): it moved within the last {@link #WALK_HOLD} ticks. */
    public boolean walking() {
        return tickCount - movedTick <= WALK_HOLD;
    }

    /** How fast it moved lately (blocks a tick, eased). */
    public double stride() {
        return stride;
    }

    /** Killed in the eagle's feet at its duet's end: dead at once (its clip ended dead), no loot, no cry (heard in the duet). */
    private void taken(int eagle) {
        entityData.set(DATA_TAKEN, true);
        takenBy = eagle;
        Entity by = level().getEntity(eagle);
        setHealth(0.0F);
        die(by instanceof net.minecraft.world.entity.LivingEntity l ? damageSources().mobAttack(l) : damageSources().generic());
    }

    @Override
    protected boolean shouldDropLoot() {
        return !taken() && super.shouldDropLoot();
    }

    /**
     * The death clip is played to its end, and it lies a second more before the body goes. Taken by an eagle, its body lies
     * while its eagle is on it (up to {@link #BODY_KEPT}), and goes when eaten, or {@link #BODY_LEFT} after its eagle left.
     */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (taken()) {
            if (level().isClientSide() || isRemoved()) {
                return;
            }
            if (carried()) {
                leftAt = deathTime;
                if (tickCount - heldTick > HOLD_LOST) {
                    letFall();                              // its eagle gone (unloaded, or the hare lost): it falls
                }
                return;
            }
            if (nestFood) {
                if (eaten || deathTime - nestSince >= NEST_KEPT) {
                    remove(Entity.RemovalReason.KILLED);    // eaten up, or left too long: gone
                } else if (deathTime % 20 == 0 && !onNest()) {
                    nestFood = false;                       // the nest gone from under it: it falls, and lies as any (R21-46)
                    leftAt = deathTime;
                    letFall();
                }
                return;
            }
            boolean fed = level().getEntity(takenBy) instanceof MartialEagleEntity m && m.isAlive() && m.onKill() && m.distanceTo(this) < 3.0;
            if (fed) {
                leftAt = deathTime;
            }
            if (eaten) {
                remove(Entity.RemovalReason.KILLED);
            } else if (fed ? deathTime >= BODY_KEPT : deathTime - leftAt >= BODY_LEFT) {
                level().broadcastEntityEvent(this, (byte) 60);
                remove(Entity.RemovalReason.KILLED);
            }
            return;
        }
        if (deathTime >= clips().ticks("death") + BLEND + 20 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /**
     * Kept near a player (as the river's small life), else removed far away (Minecraft's own rule past 128); taken by an
     * eagle, never for being far (it is a meal on its way or on the nest: its own times end it, {@link #tickDeath}).
     */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led && !taken();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }

    /** Never pushed along by others' boxes as a block of meat: it steps aside lightly (Minecraft's own push, kept). */
    @Override
    public boolean isPushable() {
        return !lyingUp() && !placement.placed() && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!placement.placed()) {
            super.doPush(other);
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        var follow = getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.removeModifiers();                        // Minecraft's random bonus off: its reaches are rules
        }
        life.setUp(life.spawnsYoung(level.getRandom()), level.getRandom());
        life.apply();
        home = blockPosition();
        return out;
    }

    // --- spawning by itself (the spawning check list, CLAUDE.md) ------------------------------------------------------

    /**
     * Where it may spawn by itself: on grass, coarse dirt or dirt (never mud), out of water, at the ground's top in its
     * column with nothing over it but leaves (Minecraft's spawner draws one height in a column; a land animal passes only
     * where that height is the ground's top, its box free). Its group spawns one hare at a time (a solitary animal).
     */
    public static boolean canSpawn(EntityType<ScrubHareEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        if (!ground.is(BlockTags.DIRT) || ground.is(Blocks.MUD) || !level.getFluidState(pos).isEmpty()
                || level.getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        // at the ground's top and open over it (leaves aside: under a tree's crown is fine), by the ground reader, which
        // reads the height map at once (the sky's light is worked out a little later: a roof just built still showed sky)
        return pos.getY() == surface(level, pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    /** The world's own rules (light, grass blocks only) do not apply: its spawn rule has said where it may be. */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        if (form != null) {
            tag.put("Form", NbtUtils.writeBlockPos(form));
        }
        if (led) {
            tag.putBoolean("Led", true);
        }
        if (taken()) {
            tag.putBoolean("Taken", true);
            tag.putBoolean("Eaten", eaten);
            tag.putInt("LeftAt", leftAt);
            tag.putBoolean("Carried", carried());
            tag.putBoolean("NestFood", nestFood);
            tag.putInt("NestSince", nestSince);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        form = NbtUtils.readBlockPos(tag, "Form").orElse(null);
        led = tag.getBoolean("Led");
        loadTaken(tag);
        life.apply();
    }

    /**
     * Taken by an eagle when it was saved: dead as it was, its times going on from where they were. Saved still in its duet,
     * after the bite, it is dead now (it was drawn dead). Its eagle's number is new and its eagle's mind starts anew without
     * its kill, so on the ground nobody comes back for it: it lies {@link #BODY_LEFT} and goes. Carried, it hangs where it
     * was till its eagle finds it again ({@code MartialEagleEntity.holdPrey}), or falls after {@link #HOLD_LOST}.
     */
    private void loadTaken(CompoundTag tag) {
        boolean taken = tag.getBoolean("Taken");
        entityData.set(DATA_TAKEN, taken);
        if (taken) {
            setHealth(0.0F);
        }
        eaten = taken && tag.getBoolean("Eaten");
        leftAt = tag.getInt("LeftAt");
        entityData.set(DATA_CARRIED, taken && tag.getBoolean("Carried"));
        heldTick = tickCount;
        pickedTick = tickCount - LIFT_EASE - 3;             // (its lift into the talons is long over)
        nestFood = taken && tag.getBoolean("NestFood");
        nestSince = tag.getInt("NestSince");
    }

    /** For the in-game camera's recordings: its doing, what it watches and runs from, its form. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("doing_for", doingFor());
        out.put("wary", wary == null ? "" : wary.getType().toShortString() + " " + wary.getId());
        out.put("bolting", bolting());
        out.put("form", form == null ? "" : form.toShortString());
    }

    /** For game tests: its home range's middle, its form, what it is wary of, ticks on its doing. */
    @Nullable
    public BlockPos homeForTests() {
        return home;
    }

    @Nullable
    public BlockPos formForTests() {
        return form;
    }

    @Nullable
    public Entity waryForTests() {
        return wary;
    }

    public int doingForTests() {
        return doingFor();
    }

    /** What it is about, for tests' messages. */
    public String about() {
        var p = getNavigation().getPath();
        return "doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)] + " for " + doingFor()
                + ", wary " + (wary == null ? "-" : wary.getName().getString() + " at " + String.format("%.1f", distanceTo(wary)))
                + ", bolting " + bolting() + ", form " + form + ", home " + home + ", at " + blockPosition()
                + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/" + p.getNodeCount() + " to " + p.getTarget())
                + ", day " + com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;
    }

    // --- sounds (vanilla ones: a hare is quiet; it squeals when hurt and caught) --------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RABBIT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return taken() ? null : SoundEvents.RABBIT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.85F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.RABBIT_JUMP, 0.12F, 0.9F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). */
    static Clips clips() {
        return Clips.of(ScrubHareEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "scrub_hare");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped). */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    /** Dead in the eagle's feet: the duet's last frame held (its exit, the death clip's own last frame). */
    private static final RawAnimation DEAD = RawAnimation.begin().thenPlayAndHold("dead");
    private static final java.util.Map<String, RawAnimation> DUET_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        SteadyController<ScrubHareEntity> body = new SteadyController<>(this, "body", BLEND, this::animate);
        body.clock((hare, clip, tick) -> hare.duet.clock(clip, tick));     // its duet's clip at the duet's moment
        body.setCustomInstructionKeyframeHandler(note -> {
        });         // (the duet clip's stage note is for the tools only)
        controllers.add(body);
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each hare, so no two breathe in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<ScrubHareEntity> state) {
        AnimationController<ScrubHareEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(taken() ? DEAD : DEATH);
        }
        String duetClip = duet.clip();
        if (duetClip != null) {                         // a duet wins over everything else it does
            return state.setAndContinue(DUET_CLIPS.computeIfAbsent(duetClip, n -> RawAnimation.begin().thenPlayAndHold(n)));
        }
        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d != CALM) {
                player.forceAnimationReset();                // a new doing: its clip from the start
            }
        }
        if (d > CALM && d < DOING_CLIPS.length) {
            if (!oneShot(d)) {
                player.setAnimationSpeed(loopRate());
            }
            return state.setAndContinue(clips().anim(DOING_CLIPS[d]));
        }
        if (walking()) {
            // its gait by how fast it goes, each clip's pace following its stride so its feet never slide
            double s = Gaits.perSize(stride, getScale());
            Gaits.Gait gait = gaitShift.shown(gaits.pick(s).at(getScale()), s, player);
            player.setAnimationSpeed(gait.rate(s));
            return state.setAndContinue(gait.loop());
        }
        player.setAnimationSpeed(loopRate());
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** The ground's top over a column (through any tree crown), as the bullfrog's. */
    static int surface(LevelReader level, double x, double z) {
        return com.antcolonies.colony.GroundTop.y(level, Mth.floor(x), Mth.floor(z));
    }
}
