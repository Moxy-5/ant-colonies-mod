package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.Attention;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.TrueFloors;
import com.antcolonies.entity.body.BodyPlans;
import com.antcolonies.entity.body.ClipMap;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.Gaits;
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
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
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
 * The African leopard tortoise (M9 savanna land animals, 2026-12-10, {@code docs/plans/leopard-tortoise-game.md}; Neon's
 * model and 12 clips, approved by the user 2026-11-22, {@code docs/handoff/leopard_tortoise.md}). Animals are fun first:
 * inspired by the real leopard tortoise (<i>Stigmochelys pardalis</i>), every number my pick.
 * <p>
 * Its day ({@link LeopardTortoiseGoals}): asleep in its shell in cover by night, basking in the morning sun, grazing late
 * morning and afternoon, lying in the shade through the midday heat, a drink once a day.
 * Its shell is its only defence: it pulls in with a hiss at what it fears coming near and stays in till it has gone; in
 * its shell it takes a quarter of any damage and no knockback. Struck in the face by a player close in front, it snaps
 * back once before it pulls in.
 * <p>
 * Its body: its clips by name from its clip file ({@link Clips}); its postures (standing, in its shell, lying) and the
 * clips between them from its body plan ({@link ClipMap}), so a goal asks only for the clip it wants; its one gait, the
 * walk, played at the speed its stride needs ({@link Gaits}); what it is doing synced as one byte.
 */
public class LeopardTortoiseEntity extends PathfinderMob implements GeoEntity, HasLife, com.antcolonies.debug.FilmFacts {
    /** What it is doing (synced). Calm is standing, or walking. */
    public static final byte CALM = 0, GRAZE = 1, DRINK = 2, BITE = 3, RETRACT_IN = 4, RETRACT_HOLD = 5, RETRACT_OUT = 6,
            BASK_DOWN = 7, BASK = 8, BASK_UP = 9;
    /** Each doing's clip, by its number (calm: standing, {@code idle}). */
    static final String[] DOING_CLIPS = {"idle", "graze", "drink", "bite", "retract_in", "retract_hold", "retract_out",
            "bask_down", "bask", "bask_up"};

    /** The doing whose clip this is (calm: a clip that is none of them). */
    static byte doingOf(String clip) {
        for (byte d = 0; d < DOING_CLIPS.length; d++) {
            if (DOING_CLIPS[d].equals(clip)) {
                return d;
            }
        }
        return CALM;
    }

    /**
     * The model is made at 16 px a block (38 px long); a tortoise of size 1 is drawn at this share of it (Neon's card: 1.48
     * blocks long outstretched, its shell 1.00 long, 0.80 wide, 0.77 tall).
     */
    public static final float MODEL_SCALE = 0.62F;
    /**
     * The clips' blend (ticks): GeckoLib eases from one clip into the next this long, then plays the new one from its start.
     * Read by {@code tools/clip_check.py} (its plan's {@code checks.controller}); Neon checked all 24 switches at 5.
     */
    public static final int BLEND = 5;
    /** Within this many blocks of a player it is never removed (as the hare and the river's small life). */
    static final double KEEP_NEAR = 96.0;
    /**
     * Its walk on level land (blocks a second at size 1; a small one walks its size's share of it): Neon's clip is made for
     * 0.16 at the drawn size, played about one and a half times as fast (my pick: a real one covers about a fifth of its
     * length a second).
     */
    static final double WALK_PACE = 0.24;
    /** Its paddle afloat (blocks a second at size 1; my pick): Minecraft's water leaves next to nothing of so slow a walk's push. */
    static final double SWIM_PACE = 0.4;
    /** It moved within this many ticks: it is drawn walking. */
    static final int WALK_HOLD = 4;
    /** It turns at most this much a tick (degrees) when it turns on the spot to face something. */
    static final float MAX_TURN = 4.0F;
    /** How far ahead of its middle its beak reaches (blocks at size 1: the carry socket in its beak, 14.85 px ahead). */
    static final double BEAK_AHEAD = 14.85 / 16.0 * MODEL_SCALE;
    /** Its snap: the damage, the clip's tick it lands on (Neon's card: tick 10), and how near in front it must be (blocks). */
    static final float BITE_DAMAGE = 1.0F;
    static final int BITE_TICK = 10;
    static final double BITE_REACH = 2.2;
    /** In its shell it takes this share of any damage. */
    static final float SHELL_SHARE = 0.25F;
    /**
     * Its shell's timing (ticks): it stays in this long after the last thing it fears has gone from {@link #SHELL_KEEP}
     * blocks, and at least this long after a hit.
     */
    static final int SHELL_AFTER = 100, SHELL_AFTER_HIT = 200;
    static final double SHELL_KEEP = 4.0;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(LeopardTortoiseEntity.class, EntityDataSerializers.BYTE);
    /** Counted up at every doing started, so the same one-shot started again plays from its start. */
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(LeopardTortoiseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(LeopardTortoiseEntity.class);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final AnimalLife life;
    /** Its one gait (the walk) from its body plan, and its postures and the clips between them. */
    final Gaits gaits = BodyPlans.gaitsOf("leopard_tortoise");
    final ClipMap clipMap = BodyPlans.clipMapOf("leopard_tortoise");

    /** The game tick its doing started. */
    int doingSince;
    /** The last tick it moved, and how far a tick, eased (for the clips). */
    private int movedTick = -100;
    private double stride;
    /** Drawing only: the doing whose clip was last started. */
    private int shownDoingId = -1;

    /** Where it first came (it grazes round it). */
    @Nullable
    BlockPos home;
    /** Where it means to sleep, bask or lie now (null: nowhere picked). */
    @Nullable
    BlockPos spot;
    /** Until when it keeps in its shell (its tick), and the nearest thing it fears in reach now (null: none). */
    int shellUntil;
    @Nullable
    Entity feared;
    /** Who struck it in the face, for its snap (null: no one). */
    @Nullable
    private Player snapAt;
    /** The day it last drank. */
    long drankDay = -1;
    /**
     * Led by a game test or the film camera ("Led:1b"): its own goals are off, so only where it is sent moves it.
     */
    public boolean led;

    /**
     * Where its eyes go (drawn only, {@code client/LeopardTortoiseModel}): a player within 8 blocks (4 crouching), else
     * anything moving within 5. My picks.
     */
    public final Attention attention = new Attention(8.0, LeopardTortoiseEntity::catchesEye);
    /** Its plod's speed kept from tick to tick (see {@link SlowWalk}: without it Minecraft held it to 0.10 blocks a second). */
    private final SlowWalk slowWalk = new SlowWalk();

    public LeopardTortoiseEntity(EntityType<? extends LeopardTortoiseEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ARMOR, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    /** Minecraft's ground route finder reading a square's floor truly: no route onto a root step on a block (BUGS 567). */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return TrueFloors.ground(this, level);
    }

    @Override
    protected void registerGoals() {
        LeopardTortoiseGoals.register(this, goalSelector);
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
    }

    /** Whether its own mind runs: not led. */
    boolean free() {
        return !led;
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

    /** A doing whose clip plays once (its clip file says so: the snap, the ways in and out of its shell, down and up). */
    static boolean oneShot(byte doing) {
        return doing > CALM && doing < DOING_CLIPS.length && !clips().loops(DOING_CLIPS[doing]);
    }

    /** How long a one-shot doing lasts (ticks: its clip and its blend in); 0 for the loops. */
    static int doingTicks(byte doing) {
        return oneShot(doing) ? clips().ticks(DOING_CLIPS[doing]) + BLEND : 0;
    }

    /** Whether its doing is a one-shot that has played out. */
    boolean playedOut() {
        byte d = doing();
        return oneShot(d) && doingFor() >= doingTicks(d);
    }

    /** Asks for a doing: its clip map walks the way there (out or up first, then in or down, then the clip). True once on it. */
    boolean want(byte doing) {
        if (doing() == BITE && !playedOut()) {
            return doing == BITE;                            // its snap plays out first, whatever is asked
        }
        String next = clipMap.toward(DOING_CLIPS[doing()], playedOut(), DOING_CLIPS[doing]);
        setDoing(doingOf(next));
        return doing() == doing;
    }

    /** Asks to stand: out of its shell or up from lying first (each way played out). True once it stands. */
    boolean standUp() {
        String way = clipMap.way(DOING_CLIPS[doing()], playedOut(), ClipMap.STANDING);
        if (way != null) {
            setDoing(doingOf(way));
            return false;
        }
        return true;
    }

    /** Asks to be on its feet to walk off: standing, a standing clip of its own stopped (a snap plays out). True once it may. */
    boolean onFeet() {
        if (!standUp()) {
            return false;
        }
        byte d = doing();
        if (d == BITE) {
            return playedOut();
        }
        if (d != CALM) {
            setDoing(CALM);
        }
        return true;
    }

    /** Whether it is in its shell (going in, in, or coming out). */
    public boolean inShell() {
        byte d = doing();
        return d == RETRACT_IN || d == RETRACT_HOLD || d == RETRACT_OUT;
    }

    /** Whether it lies on its plastron (going down, lying, or getting up). */
    public boolean lying() {
        byte d = doing();
        return d == BASK_DOWN || d == BASK || d == BASK_UP;
    }

    /** Whether it keeps to its shell now for fear (a hit, or something it fears near). */
    public boolean afraid() {
        return tickCount < shellUntil;
    }

    // --- its day (the one shared day clock) ---------------------------------------------------------------------------

    /** The time of day (Level#getDayTime's scale: 0 is 6:00, 1000 an hour) where it is. */
    long dayTime() {
        return Math.floorMod(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    /** The day count where it is. */
    long day() {
        return Math.floorDiv(com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()), 24000L);
    }

    /** Its day's hours: up at 6:30, basking till 9:00, the midday heat 11:30 to 15:00, to bed at 18:30. */
    static final long WAKE = 500L, WARM_UNTIL = 3000L, MIDDAY_FROM = 5500L, MIDDAY_TO = 9000L, BED = 12500L;

    /** Whether it is its night (18:30 to 6:30): asleep in its shell in cover. */
    public boolean nightTime() {
        long t = dayTime();
        return t < WAKE || t >= BED;
    }

    /** Whether it is its morning sun (6:30 to 9:00): basking to warm up. */
    public boolean warmingTime() {
        long t = dayTime();
        return t >= WAKE && t < WARM_UNTIL;
    }

    /** Whether it is the midday heat (11:30 to 15:00): lying in the shade. */
    public boolean middayTime() {
        long t = dayTime();
        return t >= MIDDAY_FROM && t < MIDDAY_TO;
    }

    /** Whether the sky is overcast with the world's rain (no sun to bask in; a savanna itself shows no rain falling). */
    public boolean overcast() {
        return level().isRaining();
    }

    /** Its walk's speed setting at its own size (a share of its speed attribute, as routes take). */
    double walkSpeed() {
        return speedFor(WALK_PACE * getScale());
    }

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
     * How near it lets this come before it pulls into its shell (blocks; 0: never): a player 3 (1.5 crouching; never a
     * spectator or an invisible one), a lion, python, crocodile or monitor 5, big hooves (a buffalo, hippo, warthog or
     * impala) 2. In its shell, anything of these within {@link #SHELL_KEEP} keeps it in.
     */
    static double fearReach(Entity e) {
        if (!e.isAlive() || e.isInvisible()) {
            return 0.0;
        }
        if (e instanceof Player p) {
            return p.isSpectator() ? 0.0 : p.isCrouching() ? 1.5 : 3.0;
        }
        if (e instanceof LionEntity || e instanceof RockPythonEntity || e instanceof CrocodileEntity || e instanceof MonitorEntity) {
            return 5.0;
        }
        if (e instanceof BuffaloEntity || e instanceof HippoEntity || e instanceof WarthogEntity || e instanceof ImpalaEntity) {
            return 2.0;
        }
        return 0.0;
    }

    private static double catchesEye(Entity seen, double distance, boolean moving) {
        if (seen instanceof Player p) {
            return Attention.playerInReach(p, distance, 8.0, 4.0) && !p.isSpectator() ? 0.5 : 0;
        }
        return moving && !(seen instanceof LeopardTortoiseEntity) && distance < 5.0 ? 1.0 : 0;
    }

    /** Whether this player stands in front of its head within its snap's reach (within 60 degrees of straight ahead). */
    boolean inFront(Entity e, double reach) {
        double dx = e.getX() - getX(), dz = e.getZ() - getZ(), d = Math.sqrt(dx * dx + dz * dz);
        if (d > reach * Math.max(0.6, getScale()) + e.getBbWidth() * 0.5) {
            return false;
        }
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double ax = -Mth.sin(yaw), az = Mth.cos(yaw);
        return d < 1.0E-3 || (dx * ax + dz * az) / d > 0.5;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (inShell()) {
            amount *= SHELL_SHARE;                           // its shell takes the rest
        }
        boolean wasOut = !inShell() && !lying() && doing() != BITE;
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && free()) {
            shellUntil = Math.max(shellUntil, tickCount + SHELL_AFTER_HIT);
            Entity by = source.getEntity();
            if (wasOut && !life.isYoung() && by instanceof Player p
                    && !p.isSpectator() && inFront(p, BITE_REACH)) {
                snapAt = p;                                  // struck in the face: it snaps back once, then pulls in
                getNavigation().stop();
                setDoing(BITE);
                playSound(SoundEvents.CAT_HISS, 0.6F, 0.55F);
            }
        }
        return hit;
    }

    /** In its shell no blow moves it; out, its weight takes half (its knockback resistance). */
    @Override
    public void knockback(double strength, double x, double z) {
        if (!inShell()) {
            super.knockback(strength, x, z);
        }
    }

    /** Its hiss as it pulls in (a hiss of breath as its head goes in; my pick of Minecraft's sounds, pitched low). */
    void hiss() {
        playSound(SoundEvents.CAT_HISS, 0.5F, 0.5F + random.nextFloat() * 0.1F);
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 0.002) {
            stride = tickCount - movedTick > WALK_HOLD ? moved : stride + (moved - stride) * 0.3;
            movedTick = tickCount;
        }
        if (level().isClientSide) {
            attention.tick(this);
            return;
        }
        if (home == null) {
            home = blockPosition();
        }
        if (led) {
            return;
        }
        if (!isAlive()) {
            return;                                          // dead: it fears nothing and snaps at nobody
        }
        LeopardTortoiseGoals.look(this);
        byte d = doing();
        // its snap lands on the clip's tick, on whoever struck it if they are still close in front
        if (d == BITE && clipTick() == BITE_TICK && snapAt != null) {
            if (snapAt.isAlive() && !snapAt.isSpectator() && !snapAt.isCreative() && inFront(snapAt, BITE_REACH)) {
                snapAt.hurt(damageSources().mobAttack(this), BITE_DAMAGE);
            }
            snapAt = null;
        }
        // a one-shot played out: what its clip map says it leads into (into its shell, down onto its plastron; the
        // rest back to standing)
        if (oneShot(d) && playedOut()) {
            setDoing(doingOf(clipMap.after(DOING_CLIPS[d])));
            d = doing();
        }
        // walking: a standing clip of its own gives way to its walk (in its shell or lying, its own goals never move it)
        if (moved > 0.004 && d != CALM && d != BITE && !inShell() && !lying()) {
            setDoing(CALM);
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

    /** Its drawn size (its life's size times its model's scale): its stride's yardstick. */
    double drawnSize() {
        return getScale() * MODEL_SCALE;
    }

    /** The death clip is played to its end, and it lies a second more before the body goes. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= clips().ticks("death") + BLEND + 20 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(Entity.RemovalReason.KILLED);
        }
    }

    /** It walks as any animal, its plod's speed kept from tick to tick ({@link SlowWalk}); afloat it paddles at {@link #SWIM_PACE}. */
    @Override
    public void travel(Vec3 travelVector) {
        slowWalk.keep(this, zza != 0.0F);
        if (isInWater() && !onGround() && zza > 0.0F) {
            double yaw = Math.toRadians(getYRot()), x = -Math.sin(yaw), z = Math.cos(yaw);
            Vec3 d = getDeltaMovement();
            double more = SWIM_PACE * getScale() / 20.0 - (d.x * x + d.z * z);
            if (more > 0.0) {
                setDeltaMovement(d.add(x * more, 0.0, z * more));
            }
        }
        super.travel(travelVector);
        slowWalk.carried(this);
    }

    /** Kept near a player (as the hare), else removed far away (Minecraft's own rule past 128). */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > KEEP_NEAR * KEEP_NEAR && !hasCustomName() && !led;
    }

    /** Nothing pushes it while it is in its shell or lying: a heavy shell on the ground. */
    @Override
    public boolean isPushable() {
        return !inShell() && !lying() && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!inShell() && !lying()) {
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

    /** One at a spot: Minecraft's spawner makes three groups at each spot it tries, and it lives alone (the dragonfly's rule, R20-4). */
    @Override
    public int getMaxSpawnClusterSize() {
        return 1;
    }

    /**
     * Where it may spawn by itself: on grass, coarse dirt or dirt (never mud), out of water, at the ground's top in its
     * column with nothing over it but leaves (Minecraft's spawner draws one height in a column; a land animal passes only
     * where that height is the ground's top). Its group spawns one at a time (a solitary animal). The hare's rule.
     */
    public static boolean canSpawn(EntityType<LeopardTortoiseEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        if (!ground.is(BlockTags.DIRT) || ground.is(Blocks.MUD) || !level.getFluidState(pos).isEmpty()
                || level.getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        return pos.getY() == com.antcolonies.colony.GroundTop.y(level, pos.getX(), pos.getZ());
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
        tag.putLong("DrankDay", drankDay);
        if (led) {
            tag.putBoolean("Led", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        drankDay = tag.contains("DrankDay") ? tag.getLong("DrankDay") : -1;
        led = tag.getBoolean("Led");
        life.apply();
    }

    /** For the in-game camera's recordings: its doing, what it fears, its spot. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("doing", DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]);
        out.put("doing_for", doingFor());
        out.put("feared", feared == null ? "" : feared.getType().toShortString() + " " + feared.getId());
        out.put("afraid", afraid());
        out.put("spot", spot == null ? "" : spot.toShortString());
    }

    /** For game tests: where it came, its spot, ticks on its doing, the day it last drank. */
    @Nullable
    public BlockPos homeForTests() {
        return home;
    }

    @Nullable
    public BlockPos spotForTests() {
        return spot;
    }

    public int doingForTests() {
        return doingFor();
    }

    public long drankDayForTests() {
        return drankDay;
    }

    /** What it is about, for tests' messages. */
    public String about() {
        var p = getNavigation().getPath();
        return "doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)] + " for " + doingFor()
                + ", feared " + (feared == null ? "-" : feared.getName().getString() + " at " + String.format("%.1f", distanceTo(feared)))
                + ", afraid " + afraid() + ", spot " + spot + ", home " + home + ", at " + blockPosition()
                + ", route " + (p == null ? "none" : p.getNextNodeIndex() + "/" + p.getNodeCount() + " to " + p.getTarget())
                + ", day " + dayTime() + ", size " + String.format("%.2f", getScale());
    }

    // --- sounds (vanilla ones: a tortoise is quiet; it hisses as it pulls in) -----------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.TURTLE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.TURTLE_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.TURTLE_SHAMBLE, 0.15F, 0.8F);
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (each one's length and whether it loops). */
    static Clips clips() {
        return Clips.of(LeopardTortoiseEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "leopard_tortoise");
    }

    /** Clips named by the film camera ({@code film:<clip>}, played looped). */
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate));
    }

    /** How fast its looping clips play: 0.92 to 1.08 of their speed, fixed for each tortoise, so no two breathe in step. */
    public double loopRate() {
        long bits = getUUID().getLeastSignificantBits() ^ getUUID().getMostSignificantBits();
        return 0.92 + 0.16 * (Math.floorMod(bits, 1000L) / 999.0);
    }

    private PlayState animate(AnimationState<LeopardTortoiseEntity> state) {
        AnimationController<LeopardTortoiseEntity> player = state.getController();
        player.setAnimationSpeed(1.0);
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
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
            // its walk at the pace its stride needs, so its feet never slide
            Gaits.Gait walk = gaits.of("walk");
            player.setAnimationSpeed(walk.rate(stride / Math.max(0.05, drawnSize())));
            return state.setAndContinue(walk.loop());
        }
        player.setAnimationSpeed(loopRate());
        return state.setAndContinue(IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
