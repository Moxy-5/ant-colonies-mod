package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.savanna.driver.hunt.BugInPieces;
import com.antcolonies.savanna.driver.hunt.JawHeld;
import com.antcolonies.savanna.driver.hunt.PreyBug;
import com.antcolonies.savanna.registry.SavannaSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The African field cricket (2026-12-15, {@code docs/plans/singing-insects.md} step 1; Neon's model and 16 clips, {@code
 * docs/handoff/field_cricket.md}): the calm one, beside the armored ground cricket. Fun first, inspired by the real
 * <i>Gryllus bimaculatus</i>; every number my pick.
 * <p>
 * By day it sits hidden in a plant. From 17:45 to sunrise, dry, a male goes to the edge of his cover and calls in bouts,
 * his wings up ({@code call_in}, {@code call}, {@code call_out}; his voice comes from him, {@link SingingInsect}); a female
 * who hears one walks up to him. Between, they nibble ({@code eat}) and clean a foot after a meal, a feeler after hiding.
 * A player within 4 blocks (crouching 1.5), the spider or a big animal on the move: silent at once, flat ({@code hush}),
 * and head first into the plant ({@code slip_in}); 10 to 20 seconds after they are gone or have kept still
 * ({@link Wariness}) it looks out ({@code peek}) and goes on. Touched or hit it hops away, one to three hops of a block
 * ({@code hop}); it has no block moves, and hops over a step too. It never nips.
 */
public class FieldCricketEntity extends PreyInsect implements SingingInsect, JawHeld {
    public static final byte EAT = 1, HOP = 2, CALL_IN = 3, CALL = 4, CALL_OUT = 5, HUSH = 6, SLIP_IN = 7, PEEK = 8, GROOM = 9,
            GROOM_RIGHT = 10, GROOM_ANTENNA = 11, GROOM_ANTENNA_RIGHT = 12, STRUGGLE = 13;
    static final String[] CLIPS = {"idle", "eat", "hop", "call_in", "call", "call_out", "hush", "slip_in", "peek", "groom", "groom_right",
            "groom_antenna", "groom_antenna_right", "struggle"};
    /** Neon's drawn scale (0.21 blocks long). */
    public static final float MODEL_SCALE = 0.132F;
    /** Its two coats, worn by both sexes: Savanna Walnut and the Two-Spotted Ebony, one in this many. */
    public static final String[] COATS = {"", "_ebony"};
    static final int EBONY_ONE_IN = 3;
    /** Out from 17:45 to 5:18 ({@link SongHours#crickets}), never in rain. */
    static final long OUT_FROM = 11750L, OUT_TO = 23300L;
    /** A meal: 5 nibbles of 1.8 s; a rest of 30 s after. */
    static final int FEED_TICKS = 180, FULL_TICKS = 600;
    /** It hushes at a player walking this near, crouching this near, and at the spider or a big animal on the move. */
    public static final double SHY = 4.0, SHY_CROUCHING = 1.5, SHY_OF_BEASTS = 2.5;
    /** A bout of calling, and the rest before the next (ticks; longer rests in its kind's quiet hours). */
    static final int BOUT_SHORTEST = 300, BOUT_LONGEST = 1000, REST_SHORTEST = 100, REST_LONGEST = 400;
    /** It stays hidden this long after the danger (ticks: 10 to 20 s); flat in the open, with no plant to slip into, a little. */
    static final int HIDDEN_SHORTEST = 200, HIDDEN_LONGEST = 400, FLAT = 60;
    /** Calling it sits this far from its plant's middle, at an open side (blocks). */
    static final double EDGE = 0.4;
    /** A hop's length (blocks), the clip's ticks it leaves the ground and lands at, and the most hops one after another. */
    static final double HOP_FAR = 1.0;
    static final int KICK_OFF = 4, DOWN = 12, HOPS_MOST = 3;
    /** A female hears a caller this far off (blocks), comes this near him, and stays by him this long (ticks). */
    static final double HEARS = 12.0, BESIDE = 0.45;
    static final int STAYS = 600, CONTENT = 2400;
    /** Going somewhere it walks at this many times its clip's own pace. */
    static final double BRISK = 1.4;

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(FieldCricketEntity.class, EntityDataSerializers.BYTE);
    /** Killed by driver ants: it lies as their prey. */
    private static final EntityDataAccessor<Boolean> DATA_CAUGHT = SynchedEntityData.defineId(FieldCricketEntity.class, EntityDataSerializers.BOOLEAN);

    /** Which ants have it by which leg, left front, right front, and so to the right hind one (their numbers in the game, 0: nobody). */
    private static final List<EntityDataAccessor<Integer>> DATA_PULLED_BY = java.util.stream.IntStream.range(0, 6)
            .mapToObj(leg -> SynchedEntityData.defineId(FieldCricketEntity.class, EntityDataSerializers.INT)).toList();

    private final Wariness wary = new Wariness();
    /** One of those kept round a player ({@link InsectStock}): never saved with the world. */
    private boolean stocked;
    /** Its hop: from, to (null: none), its heading, how many more after it, and from what. */
    private Vec3 hopFrom = Vec3.ZERO;
    @Nullable
    private Vec3 hopTo, hopAway;
    private float hopYaw;
    private int hopsLeft;
    /** Its slip into its plant: from, to (null: it has no plant beside it). */
    private Vec3 slipFrom = Vec3.ZERO;
    @Nullable
    private Vec3 slipTo;
    /** When its next bout of calling may begin, and the next look a female takes round for a caller (its ticks). */
    private int nextBout, nextListen;
    /** What it has to clean (a foot after a meal, a feeler after hiding), which side next, and the meal last seen. */
    private boolean footDirty, feelerDirty, otherSide;
    private int lastFull;
    /** Driver ants have it by the legs till then (its ticks; they say so anew every tick). */
    private int grippedUntil, pulledUntil;
    /** How long it has struggled in their jaws (ticks, both sides). */
    private int struggles;
    /** Drawing only: how its held legs are drawn now ({@code client/HeldLegs}). */
    private final PulledLegs pulledLegs = new PulledLegs(6, false);

    public FieldCricketEntity(EntityType<? extends FieldCricketEntity> type, Level level) {
        super(type, level);
        nextBout = random.nextInt(REST_LONGEST);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) 0);
        builder.define(DATA_CAUGHT, false);
        DATA_PULLED_BY.forEach(leg -> builder.define(leg, 0));
    }

    // --- its looks ----------------------------------------------------------------------------------------------------

    @Override
    public String model() {
        return "field_cricket";
    }

    /** The male's ridged wings, the female's smooth ones and her long needle. */
    @Override
    public String look() {
        return male() ? "field_cricket" : "field_cricket_female";
    }

    @Override
    public String coatLook() {
        return "field_cricket";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    public boolean male() {
        return life().isMale();
    }

    @Override
    public int coat() {
        return Mth.clamp(entityData.get(DATA_COAT), 0, COATS.length - 1);
    }

    public void setCoat(int coat) {
        entityData.set(DATA_COAT, (byte) Mth.clamp(coat, 0, COATS.length - 1));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        setCoat(level.getRandom().nextInt(EBONY_ONE_IN) == 0 ? 1 : 0);
        return out;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Coat", (byte) coat());
        if (liesCaught()) {
            tag.putBoolean("Caught", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat"));
        }
        entityData.set(DATA_CAUGHT, tag.getBoolean("Caught"));
    }

    /** One of those kept round a player: not saved with the world, unless somebody named it. */
    public void setStocked() {
        stocked = true;
    }

    @Override
    public boolean shouldBeSaved() {
        return (!stocked || hasCustomName()) && super.shouldBeSaved();
    }

    /** None (its card): it hops over a step. */
    @Override
    @Nullable
    protected BlockMoves moves() {
        return null;
    }

    @Override
    protected double feetOutPx() {
        return 8.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 24.0;
    }

    // --- its song -----------------------------------------------------------------------------------------------------

    @Override
    public boolean singing() {
        return doing() == CALL && isAlive() && !duet().on() && !held();   // (its song stops short as the spider lands on it)
    }

    /** Singing it minds nothing that creeps: the king baboon spider takes a calling male where he sits (2026-12-18). */
    @Override
    protected boolean absorbed() {
        return doing() == CALL;
    }

    @Override
    public SoundEvent song() {
        return SavannaSounds.CRICKET.get();
    }

    @Override
    public float songLoud() {
        return 0.55F;
    }

    @Override
    public double songHour(long dayTime) {
        return SongHours.crickets(dayTime);
    }

    // --- its day ------------------------------------------------------------------------------------------------------

    @Override
    protected boolean outNow() {
        return between(OUT_FROM, OUT_TO) && !level().isRainingAt(blockPosition().above());
    }

    /** Any plant it can sit in: it nibbles the grass and the seeds under it. */
    @Override
    protected boolean foodAt(BlockPos p, BlockState s) {
        return cover(s);
    }

    @Override
    protected int foodReach() {
        return 4;
    }

    @Override
    protected byte feedDoing() {
        return EAT;
    }

    @Override
    protected int feedTicks() {
        return FEED_TICKS;
    }

    @Override
    protected int fullTicks() {
        return FULL_TICKS;
    }

    @Override
    protected boolean goTo(BlockPos spot) {
        return go(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, pace("walk") * BRISK);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AlarmGoal(this));
        goalSelector.addGoal(2, new HideGoal(this));
        goalSelector.addGoal(3, new RestGoal(this));
        goalSelector.addGoal(4, new CleanGoal(this));
        goalSelector.addGoal(5, new CallGoal(this));
        goalSelector.addGoal(5, new ListenGoal(this));
        goalSelector.addGoal(6, new FeedGoal(this));
    }

    @Override
    protected byte after(byte doing) {
        return switch (doing) {
            case CALL_IN -> danger != null ? CALL_OUT : CALL;
            case CALL_OUT -> danger != null ? HUSH : CALM;
            case HOP -> hopsLeft > 0 && hopAway != null && hopFrom(hopAway, hopsLeft - 1) ? HOP : CALM;
            default -> CALM;
        };
    }

    /** Flat or hidden it stays as it is (its clip held at its end) till its mind says: these two never play out by themselves. */
    @Override
    int doingTicks(byte doing) {
        return doing == HUSH || doing == SLIP_IN ? Integer.MAX_VALUE : super.doingTicks(doing);
    }

    // --- danger -------------------------------------------------------------------------------------------------------

    @Override
    protected double dangerReach(Entity e) {
        if (e instanceof Player p) {
            return !wary.minds(p, tickCount) ? 0.0 : p.isCrouching() ? SHY_CROUCHING : SHY;
        }
        return SHY_OF_BEASTS;
    }

    @Override
    protected double touchReach() {
        return 0.5;
    }

    /** It has no hunker: it hushes and slips in ({@link #startled}). */
    @Override
    protected byte hunkerDoing() {
        return CALM;
    }

    @Override
    protected int keptNearTicks() {
        return Integer.MAX_VALUE;
    }

    @Override
    protected int fleeFar() {
        return 4;
    }

    /** Its only gait. */
    @Override
    protected String fleeGait() {
        return "walk";
    }

    /** Silent, flat, and head first into its plant; touched, it hops away. */
    @Override
    protected boolean startled(Entity danger) {
        if (touches(danger)) {
            flee(danger.position());
            return true;
        }
        halt();
        switch (doing()) {
            case CALL -> setDoing(CALL_OUT);
            case CALL_IN, CALL_OUT, PEEK, SLIP_IN -> {
                // (each leads on by itself: CALL_IN and CALL_OUT into the hush, PEEK to calm and then the hush)
            }
            case HUSH -> {
                if (doingFor() >= super.doingTicks(HUSH)) {
                    slipIn();
                }
            }
            default -> setDoing(HUSH);
        }
        return true;
    }

    /** Head first into the middle of the plant it is at (none within a block: it stays flat where it is). */
    private void slipIn() {
        BlockPos plant = coverNear(1);
        if (plant == null || plant.getY() != blockPosition().getY()) {
            return;
        }
        slipFrom = position();
        slipTo = Vec3.atBottomCenterOf(plant);
        setDoing(SLIP_IN);
    }

    /** Its hop away: from a danger, or a hit. With no room to hop it walks off. */
    @Override
    void flee(Vec3 from) {
        if (hopTo != null) {
            return;
        }
        leaveSpot();
        halt();
        slipTo = null;                                   // (touched on its way into its plant: left set, it later froze, R16-17)
        if (!hopFrom(from, random.nextInt(HOPS_MOST))) {
            super.flee(from);
            return;
        }
        setDoing(HOP);
    }

    // --- caught by driver ants (driver/hunt/Catch) ---------------------------------------------------------------------

    /** Their dead cricket lies this long before it goes (ticks; my pick: it is a body in pieces long before, {@link #tickDeath}). */
    private static final int CAUGHT_LIES = 1200;

    /** Said every tick, also when it is dead: who has it by which leg (null: nobody). Nobody has to take it back. */
    public void pulledBy(net.minecraft.world.entity.LivingEntity[] ants) {
        pulledUntil = tickCount + 3;
        for (int leg = 0; leg < ants.length; leg++) {
            entityData.set(DATA_PULLED_BY.get(leg), ants[leg] == null ? 0 : ants[leg].getId());
        }
    }

    @Override
    public int pulledBy(int leg) {
        return entityData.get(DATA_PULLED_BY.get(leg));
    }

    @Override
    public PreyBug preyBug() {
        return PreyBug.FIELD_CRICKET;
    }

    @Override
    public PulledLegs pulledLegs() {
        return pulledLegs;
    }

    @Override
    public double drawnSize() {
        return Math.max(0.05, getScale());
    }

    @Override
    public Vec3 drawnAt(float partialTick) {
        return getPosition(partialTick);
    }

    @Override
    public float drawnYaw(float partialTick) {
        return Mth.rotLerp(partialTick, yBodyRotO, yBodyRot);
    }

    @Override
    public int ticks() {
        return tickCount;
    }

    /** Its death played out in their jaws, it becomes a body in pieces, and whoever holds a leg goes on holding that. */
    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (!level().isClientSide && liesCaught() && !isRemoved() && deathTime == clips().ticks("death") + blend()) {
            BugInPieces.open(this, preyBug(), coat());
        }
    }

    /** In their jaws it tires: it struggles slower and slower. */
    @Override
    public double loopRate() {
        return super.loopRate() * (doing() == STRUGGLE ? Math.max(0.45, 1.0 - struggles / 360.0) : 1.0);
    }

    /** Said every tick while they bite at it or have it by the legs: it stands, or it can only struggle. Nobody has to set it free. */
    public void grip(boolean struggle) {
        hopTo = null;                                    // (every tick: a player's blow sends it off, and it cannot go)
        hopsLeft = 0;
        slipTo = null;
        if (!gripped()) {
            leaveSpot();
            halt();
        }
        grippedUntil = tickCount + 3;
        setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        if (struggle && doing() != STRUGGLE) {
            setDoing(STRUGGLE);
        }
    }

    public boolean gripped() {
        return tickCount < grippedUntil;
    }

    /** Too few held it: it is loose, and hops away from them. */
    public void tearLoose(Vec3 from) {
        grippedUntil = 0;
        hopTo = null;
        setDoing(CALM);
        flee(from);
    }

    /** They have it: it dies where they hold it, and stays lying. (Never by a blow: a blow knocks its victim up and away.) */
    public void caughtBy(net.minecraft.world.entity.LivingEntity ant) {
        entityData.set(DATA_CAUGHT, true);
        setDeltaMovement(Vec3.ZERO);
        setHealth(0.0F);
        die(damageSources().mobAttack(ant));
    }

    @Override
    protected int liesDead() {
        return liesCaught() ? CAUGHT_LIES : super.liesDead();
    }

    @Override
    public boolean liesCaught() {
        return entityData.get(DATA_CAUGHT);
    }

    @Override
    boolean free() {
        return super.free() && !gripped();
    }

    /** On its way by a hop, or down from one with the next to come (its last ticks count: its alarm cut the rest off, R16-16). */
    @Override
    protected boolean busy() {
        return hopTo != null || doing() == HOP && hopsLeft > 0;
    }

    public boolean hopping() {
        return hopTo != null;
    }

    /** Picks a hop away from this place, straight or up to a right angle aside; false when there is no room for one. */
    private boolean hopFrom(Vec3 from, int more) {
        double dx = getX() - from.x, dz = getZ() - from.z;
        double way = dx * dx + dz * dz < 1.0E-6 ? random.nextDouble() * Math.PI * 2 : Math.atan2(dz, dx);
        way += (random.nextDouble() - 0.5) * 0.6;
        for (int n = 0; n < 7; n++) {
            double a = way + (n % 2 == 0 ? 1 : -1) * ((n + 1) / 2) * Math.PI / 6;
            Vec3 to = landingAt(getX() + Math.cos(a) * HOP_FAR, getZ() + Math.sin(a) * HOP_FAR);
            if (to != null) {
                hop(to);
                hopAway = from;
                hopsLeft = more;
                return true;
            }
        }
        return false;
    }

    private void hop(Vec3 to) {
        hopFrom = position();
        hopTo = to;
        hopYaw = (float) (Mth.atan2(to.z - getZ(), to.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        hopsLeft = 0;
        hopAway = null;
    }

    /** Its feet's place on firm ground there, at its level or a block up or down, with a clear way for its hop; or null. */
    @Nullable
    private Vec3 landingAt(double x, double z) {
        int y = Mth.floor(getY() + 1.0E-3);
        for (int up : new int[] {0, 1, -1}) {
            BlockPos p = BlockPos.containing(x, y + up, z), under = p.below();
            if (!LandReady.at(level(), p) || !level().getFluidState(p).isEmpty() || !level().getBlockState(under).isFaceSturdy(level(), under, Direction.UP)) {
                continue;
            }
            Vec3 to = new Vec3(x, p.getY(), z);
            if (clearHop(position(), to)) {
                return to;
            }
        }
        return null;
    }

    private boolean clearHop(Vec3 from, Vec3 to) {
        for (int i = 1; i <= 8; i++) {
            Vec3 at = hopAt(from, to, i / 8.0);
            if (!level().noCollision(this, getBoundingBox().move(at.subtract(position())).deflate(0.02))) {
                return false;
            }
        }
        return true;
    }

    /** Where its box is at this share of its way through the air: up before it crosses a step up, down after it crosses one down. */
    private static Vec3 hopAt(Vec3 from, Vec3 to, double t) {
        double dy = to.y - from.y;
        double s = Mth.clamp(dy > 0 ? t / 0.35 : (t - 0.65) / 0.35, 0.0, 1.0);
        double y = from.y + dy * s * s * (3 - 2 * s) + (Math.abs(dy) > 0.1 ? 0.15 : 0.0) * 4 * t * (1 - t);
        return new Vec3(Mth.lerp(t, from.x, to.x), y, Mth.lerp(t, from.z, to.z));
    }

    @Override
    protected void hurtBy(DamageSource source) {
        hopTo = null;
        super.hurtBy(source);
    }

    /** No fall hurts it. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // --- its body, placed while it hops or slips in -------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isDeadOrDying() || duet().on() || held()) {
            hopTo = null;
            return;
        }
        if (doing() == STRUGGLE) {
            if (!gripped()) {
                setDoing(CALM);
            }
            return;
        }
        if (hopTo != null) {
            hopping(hopTo);
            return;
        }
        if (doing() == SLIP_IN) {
            slipping();
            return;
        }
        if (doing() == CALM && !led && onTheWay() && onGround()) {
            Vec3 past = pastStep(1.2, false);            // a step on its route: over it in a hop
            if (past != null && clearHop(position(), past)) {
                halt();
                hop(past);
                setDoing(HOP);
            }
        }
    }

    private void hopping(Vec3 to) {
        if (doing() != HOP) {
            hopTo = null;                                // (led, hurt, caught: its hop is over where it is)
            return;
        }
        int at = clipTick();
        float yaw = getYRot() + Mth.clamp(Mth.wrapDegrees(hopYaw - getYRot()), -maxTurn(), maxTurn());
        Vec3 p = hopAt(hopFrom, to, Mth.clamp((at - KICK_OFF) / (double) (DOWN - KICK_OFF), 0.0, 1.0));
        resetFallDistance();
        placement.place(p.x, p.y, p.z, yaw);
        if (at >= super.doingTicks(HOP) - blend() - 1) {
            hopTo = null;                                // down: its clip plays out, then its next hop or calm
        }
    }

    /** Turned about and in, over its clip. */
    private void slipping() {
        if (slipTo == null) {
            return;
        }
        double t = Mth.clamp(doingFor() / (double) super.doingTicks(SLIP_IN), 0.0, 1.0);
        double dx = slipTo.x - slipFrom.x, dz = slipTo.z - slipFrom.z;
        float yaw = getYRot();
        if (dx * dx + dz * dz > 0.01) {
            float in = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            yaw += Mth.clamp(Mth.wrapDegrees(in - yaw), -maxTurn(), maxTurn());
        }
        double s = Mth.clamp((t - 0.2) / 0.8, 0.0, 1.0);
        placement.place(Mth.lerp(s, slipFrom.x, slipTo.x), Mth.lerp(s, slipFrom.z, slipTo.z), yaw);
        if (t >= 1.0) {
            slipTo = null;
        }
    }

    @Override
    public void tick() {
        super.tick();
        struggles = doing() == STRUGGLE ? struggles + 1 : 0;
        if (level().isClientSide) {
            return;
        }
        if (tickCount == pulledUntil) {
            DATA_PULLED_BY.forEach(leg -> entityData.set(leg, 0));
        }
        if (fullUntil != lastFull) {
            lastFull = fullUntil;
            footDirty = true;                            // a meal done: a foot to clean
        }
    }

    @Override
    protected String aboutMore() {
        return super.aboutMore() + ", " + (male() ? "male" : "female") + ", next bout in " + (nextBout - tickCount) + ", hops left " + hopsLeft
                + (hopTo == null ? "" : ", hopping to " + hopTo);
    }

    /** For tests: its next bout of calling may begin now. */
    public void callNowForTests() {
        nextBout = 0;
    }

    // --- its mind -----------------------------------------------------------------------------------------------------

    /** Flat or hidden after a danger: it waits, turns to look out of its plant, and peeks. */
    private static final class HideGoal extends Goal {
        private final FieldCricketEntity c;
        private int wait;
        @Nullable
        private Vec3 out;

        HideGoal(FieldCricketEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            byte d = c.doing();
            return c.free() && !c.busy() && (d == HUSH || d == SLIP_IN || d == PEEK);
        }

        @Override
        public void start() {
            boolean hidden = c.doing() == SLIP_IN;
            wait = hidden ? HIDDEN_SHORTEST + c.random.nextInt(HIDDEN_LONGEST - HIDDEN_SHORTEST + 1) : FLAT + c.random.nextInt(FLAT);
            out = hidden ? c.openSide(c.blockPosition()) : null;
        }

        @Override
        public void tick() {
            if (c.doing() == PEEK || c.slipTo != null || --wait > 0) {
                return;
            }
            if (out != null) {
                double dx = out.x - c.getX(), dz = out.z - c.getZ();
                if (dx * dx + dz * dz > 0.01 && !c.facing(out.x, out.z, 10.0)) {
                    c.turnTo((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F, 4.0F);
                    return;
                }
            }
            c.feelerDirty = true;
            c.setDoing(PEEK);
        }
    }

    /** The place at the edge of this plant on a side that lies open, to call from; the plant's middle when none does. */
    private Vec3 openSide(BlockPos plant) {
        Vec3 mid = Vec3.atBottomCenterOf(plant);
        int first = random.nextInt(4);
        for (int i = 0; i < 4; i++) {
            Direction d = Direction.from2DDataValue((first + i) % 4);
            BlockPos p = plant.relative(d);
            BlockState s = level().getBlockState(p);
            if (!cover(s) && s.getCollisionShape(level(), p).isEmpty() && s.getFluidState().isEmpty()) {
                return mid.add(d.getStepX() * EDGE, 0, d.getStepZ() * EDGE);
            }
        }
        return mid;
    }

    /** After a meal a foot, after hiding a feeler, pulled through its jaws. */
    private static final class CleanGoal extends Goal {
        private final FieldCricketEntity c;

        CleanGoal(FieldCricketEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean cleaning() {
            return c.doing() >= GROOM && c.doing() <= GROOM_ANTENNA_RIGHT;
        }

        @Override
        public boolean canUse() {
            return c.free() && !c.busy() && (c.footDirty || c.feelerDirty) && c.doing() == CALM && !c.onTheWay() && c.onGround();
        }

        @Override
        public boolean canContinueToUse() {
            return c.free() && cleaning();
        }

        @Override
        public void start() {
            c.halt();
            byte left = c.feelerDirty ? GROOM_ANTENNA : GROOM;
            c.setDoing(c.otherSide ? (byte) (left + 1) : left);
            c.otherSide = !c.otherSide;
            if (c.feelerDirty) {
                c.feelerDirty = false;
            } else {
                c.footDirty = false;
            }
        }
    }

    /** A male's bout of calling, from the edge of a plant near him. */
    private static final class CallGoal extends Goal {
        private final FieldCricketEntity c;
        @Nullable
        private Vec3 at;
        private int left;
        private boolean over;

        CallGoal(FieldCricketEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return c.male() && c.free() && !c.busy() && c.tickCount >= c.nextBout && c.doing() == CALM && c.outNow() && hour() > 0.02;
        }

        private double hour() {
            return SongHours.crickets(c.dayTime());
        }

        @Override
        public boolean canContinueToUse() {
            return c.free() && !c.busy() && !over;
        }

        @Override
        public void start() {
            over = false;
            left = BOUT_SHORTEST + c.random.nextInt(BOUT_LONGEST - BOUT_SHORTEST + 1);
            BlockPos plant = c.coverNear(6);
            at = plant == null ? null : c.openSide(plant);
        }

        @Override
        public void tick() {
            byte d = c.doing();
            if (d == CALM && at != null) {
                double dx = at.x - c.getX(), dz = at.z - c.getZ();
                if (dx * dx + dz * dz > 0.1 * 0.1 || Math.abs(at.y - c.getY()) > 0.6) {
                    if (!c.onTheWay() && !c.go(at.x, at.y, at.z, c.pace("walk") * BRISK)) {
                        at = null;                       // no way there: from where he is
                    }
                    return;
                }
                at = null;
            }
            if (d == CALM) {
                c.halt();
                if (left <= 0) {
                    over = true;
                } else {
                    c.setDoing(CALL_IN);
                }
            } else if (d == CALL && (--left <= 0 || !c.outNow() || hour() <= 0.02)) {
                left = 0;
                c.setDoing(CALL_OUT);
            }
        }

        @Override
        public void stop() {
            if (c.doing() == CALL) {
                c.setDoing(CALL_OUT);
            }
            c.halt();
            c.nextBout = c.tickCount + (int) ((REST_SHORTEST + c.random.nextInt(REST_LONGEST - REST_SHORTEST + 1)) / Math.max(0.4, hour()));
        }
    }

    /** A female who hears a male call walks up to him and stays by him a while. */
    private static final class ListenGoal extends Goal {
        private final FieldCricketEntity c;
        @Nullable
        private FieldCricketEntity caller;
        private int stayed, lost, again;

        ListenGoal(FieldCricketEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            if (c.male() || !c.free() || c.busy() || c.doing() != CALM || c.tickCount < c.nextListen || !c.outNow()) {
                return false;
            }
            c.nextListen = c.tickCount + 40;
            caller = null;
            double best = HEARS * HEARS;
            for (FieldCricketEntity m : c.level().getEntitiesOfClass(FieldCricketEntity.class, c.getBoundingBox().inflate(HEARS, 3.0, HEARS),
                    m -> m.male() && m.singing())) {
                double d = m.distanceToSqr(c);
                if (d < best) {
                    best = d;
                    caller = m;
                }
            }
            return caller != null;
        }

        @Override
        public boolean canContinueToUse() {
            return c.free() && !c.busy() && c.outNow() && caller != null && caller.isAlive() && stayed < STAYS && lost < 300;
        }

        @Override
        public void start() {
            stayed = lost = again = 0;
        }

        @Override
        public void tick() {
            lost = caller.singing() ? 0 : lost + 1;      // (silent a while, she waits where she is; too long, she gives up)
            double d = Math.sqrt(c.distanceToSqr(caller.getX(), c.getY(), caller.getZ()));
            if (d <= BESIDE) {
                c.halt();
                if (!c.facing(caller.getX(), caller.getZ(), 15.0)) {
                    c.turnTo((float) (Mth.atan2(caller.getZ() - c.getZ(), caller.getX() - c.getX()) * Mth.RAD_TO_DEG) - 90.0F, 4.0F);
                }
                stayed++;
                return;
            }
            if (lost > 0) {
                c.halt();
                return;
            }
            if (!c.onTheWay() && --again <= 0) {
                again = 20;
                double near = (BESIDE - 0.1) / d;        // (beside him, never on him)
                if (!c.go(Mth.lerp(near, caller.getX(), c.getX()), caller.getY(), Mth.lerp(near, caller.getZ(), c.getZ()), c.pace("walk") * BRISK)) {
                    lost = 1000;
                }
            }
        }

        @Override
        public void stop() {
            c.halt();
            if (stayed >= STAYS) {
                c.nextListen = c.tickCount + CONTENT;
            }
            caller = null;
        }
    }

    // --- its small sounds ---------------------------------------------------------------------------------------------

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return null;                                     // (its song is its own, from where it sits: client/InsectVoices)
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.15F;
    }

    @Override
    public float getVoicePitch() {
        return 1.8F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
