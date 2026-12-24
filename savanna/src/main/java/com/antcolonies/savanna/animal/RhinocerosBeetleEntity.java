package com.antcolonies.savanna.animal;

import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The savanna rhinoceros beetle (<i>Oryctes</i>, a dynastine scarab; 2026-12-08, {@code docs/plans/prey-batch-2-game.md}
 * step 2; Neon's model, a horned male and a hornless female, two coats each, 8 clips, {@code
 * docs/handoff/rhinoceros_beetle.md}). Fun first, inspired by the real night-flying beetles of rotting wood; every number my
 * pick.
 * <p>
 * Out at night (18:30 to 5:30, dry): to rotting wood ({@link #WOOD}: fallen branches, dead trunks, bleached logs, rotten
 * wood), where it digs at the wood's foot facing it ({@code dig_push}, {@link #FEED_TICKS}), then rests, then the next spot;
 * wood more than {@link #WALK_UP_TO} blocks off it flies to (its heavy takeoff, flight and landing, the shared
 * {@link PreyFlier}). By day and in rain it digs itself in at the foot of dead wood (or under a plant) on soft ground and
 * lies there, drawn sunk into the soil ({@link #drawnSink}), noticing only a touch. Two males digging at one piece of wood
 * face off with their horns ({@code horn_threat}, {@link #ROUNDS} tosses each) and the smaller gives way and flies off.
 * Something near, it freezes facing it; kept near {@link #KEPT_NEAR} ticks, it leaves; touched or hit, it tosses its horn
 * at it with a squeak, then leaves (flying off when it may). It has no block moves: over a step it flies. Half are
 * females; one in {@link #OBSIDIAN_ONE_IN} wears the obsidian coat.
 */
public class RhinocerosBeetleEntity extends PreyFlier {
    public static final byte DIG = 1, HORN = 2, TAKEOFF = 3, FLY = 4, LAND = 5, TUCK_IN = 6, TUCK_HOLD = 7, TUCK_OUT = 8;
    static final String[] CLIPS = {"idle", "dig_push", "horn_threat", "takeoff", "fly", "land", "tuck_in", "tuck_hold", "tuck_out"};
    /** Neon's drawn scale (the male 0.40 blocks long with his horn, the female 0.35). */
    public static final float MODEL_SCALE = 0.160F;
    /** The two coats' last names (mahogany, obsidian), after the male's or the female's model. */
    public static final String[] COATS = {"", "_obsidian"};
    public static final int MAHOGANY = 0, OBSIDIAN = 1;
    /** One in this many wears the obsidian coat (Neon's card: about 15 to 20 in 100). */
    static final int OBSIDIAN_ONE_IN = 6;
    /** Out from 18:30 to 5:30 (and not in rain). */
    static final long OUT_FROM = 12500L, OUT_TO = 23500L;
    /** A spell of digging at the wood (40 s), then a rest (30 s). */
    static final int FEED_TICKS = 800, FULL_TICKS = 600;
    /** Its heavy flight's speed (blocks a second), and the farthest it walks to wood (blocks; its walk is 0.16 a second). */
    static final double FLY_SPEED = 2.0, WALK_UP_TO = 3.0;
    /** Leaving a danger by air, it lands this far away (blocks). */
    static final int AWAY_NEAR = 6, AWAY_FAR = 10;
    /** How far it looks for wood, at night to dig at and by day to dig in beside (blocks; past a flight from a danger). */
    static final int WOOD_REACH = 12;
    /** Digging itself in takes this long (ticks). */
    static final int DIG_IN_TICKS = 100;
    /** Dug in, its drawing is this far down (blocks at size 1: about half its height), eased in and out over these ticks. */
    static final double SINK = 0.1;
    static final int SINK_IN_TICKS = 40, SINK_OUT_TICKS = 12;
    /** Kept near this long (ticks), frozen facing it, it leaves. */
    static final int KEPT_NEAR = 200;
    /** The horn toss's top, where the horn flips up (its clip's tick; Neon's card: 0.62 s). */
    static final int TOSS_TOP = 12;
    /**
     * Two males within this many blocks of each other at wood face off; each tosses this many times; a contest ends after
     * this long at most; then peace this long (ticks); the one that gave way keeps off spots within {@link #KEEP_OFF}
     * blocks of the winner (a short branch whole, a long log's far end still free) for {@link #BEATEN_TICKS} (2 minutes),
     * even with no other wood near (its film, 2026-12-08: as a mere cost it flew back to the only branch in 7 seconds).
     */
    static final double RIVAL_NEAR = 1.3;
    public static final double KEEP_OFF = 4.0;
    static final int ROUNDS = 2, CONTEST_MOST = 300, PEACE_TICKS = 600, BEATEN_TICKS = 2400;
    /** The world puts one only where rotting wood is within this many blocks. */
    static final int SPAWN_NEAR = 3;
    /** Rotting wood: what it digs at and digs in beside. */
    public static final TagKey<Block> WOOD = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "rhinoceros_beetle_wood"));

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(RhinocerosBeetleEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_DUG = SynchedEntityData.defineId(RhinocerosBeetleEntity.class, EntityDataSerializers.BOOLEAN);

    /** Drawing only: how far dug in it is drawn (0 to 1), last tick and now. */
    private float sinkO, sink;
    /** What its horn toss is aimed at (server; null: nothing). */
    @Nullable
    private Entity tossAt;
    /** Where it leaves from once its toss or its contest is over (server; null: it stays). */
    @Nullable
    private Vec3 fleeAfter;
    /** The male it is facing off with (server; null: none), its tosses left, when the contest began and its peace after. */
    @Nullable
    private RhinocerosBeetleEntity rival;
    private int roundsLeft, contestSince, peaceUntil;
    /** How many horn tosses it has begun (for tests: two back to back show as one long one). */
    private int tosses;
    /** The male it last gave way to, and until when (its tick) it keeps off the wood round him. */
    @Nullable
    private Entity beatenBy;
    private int beatenUntil;

    public RhinocerosBeetleEntity(EntityType<? extends RhinocerosBeetleEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) MAHOGANY);
        builder.define(DATA_DUG, false);
    }

    @Override
    public String model() {
        return "rhinoceros_beetle";
    }

    /** The male's model with his horn, the female's hornless one. */
    @Override
    public String look() {
        return life().isMale() ? "rhinoceros_beetle" : "rhinoceros_beetle_female";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    /** Its coat (both sides): {@link #MAHOGANY} or {@link #OBSIDIAN}. */
    @Override
    public int coat() {
        return Mth.clamp(entityData.get(DATA_COAT), 0, COATS.length - 1);
    }

    public void setCoat(int coat) {
        entityData.set(DATA_COAT, (byte) Mth.clamp(coat, 0, COATS.length - 1));
    }

    public boolean male() {
        return life().isMale();
    }

    /** Whether it is dug in (both sides). */
    public boolean dug() {
        return entityData.get(DATA_DUG);
    }

    private void setDug(boolean dug) {
        if (dug != dug()) {
            entityData.set(DATA_DUG, dug);
        }
    }

    /** Dug in: drawn about half its height down, eased (smoothly) in over 2 s and out over 0.6 s. */
    @Override
    public double drawnSink(float partialTick) {
        float s = Mth.lerp(partialTick, sinkO, sink);
        return s <= 0.0F ? 0.0 : SINK * getScale() * s * s * (3.0F - 2.0F * s);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        setCoat(level.getRandom().nextInt(OBSIDIAN_ONE_IN) == 0 ? OBSIDIAN : MAHOGANY);
        return out;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Coat", (byte) coat());
    }

    /** (A summon may name its coat: {@code {Coat:1b}} the obsidian one.) */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat"));
        }
    }

    /** None (its card): it flies over a step. */
    @Override
    @Nullable
    protected BlockMoves moves() {
        return null;
    }

    /** Its feet stand about 16 px out from its middle line (0.33 blocks across its legs). */
    @Override
    protected double feetOutPx() {
        return 16.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 32.0;
    }

    /** After the takeoff its flight; after anything else, calm. */
    @Override
    protected byte after(byte doing) {
        return doing == TAKEOFF ? FLY : doing == TUCK_IN ? TUCK_HOLD : CALM;
    }

    @Override
    protected boolean outNow() {
        return between(OUT_FROM, OUT_TO) && !level().isRainingAt(blockPosition().above());
    }

    /** It flies at any hour but not in rain (over a step, to far wood or its place to dig in, away from a danger). */
    @Override
    protected boolean mayFly() {
        return !level().isRainingAt(blockPosition().above());
    }

    @Override
    protected byte takeoffDoing() {
        return TAKEOFF;
    }

    @Override
    protected boolean carried(byte doing) {
        return doing == FLY;
    }

    @Override
    protected byte landDoing() {
        return LAND;
    }

    @Override
    protected double flySpeed() {
        return FLY_SPEED;
    }

    @Override
    protected double walkUpTo() {
        return WALK_UP_TO;
    }

    @Override
    protected int awayNear() {
        return AWAY_NEAR;
    }

    @Override
    protected int awayFar() {
        return AWAY_FAR;
    }

    // --- rotting wood -------------------------------------------------------------------------------------------------

    /** A piece of rotting wood beside this spot (north, south, east or west), or null. */
    @Nullable
    private BlockPos woodBeside(BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos w = p.relative(d);
            if (level().getBlockState(w).is(WOOD)) {
                return w;
            }
        }
        return null;
    }

    /** A spot at the foot of rotting wood: free to stand in (air or a plant), the wood beside it, not kept off it. */
    @Override
    protected boolean foodAt(BlockPos p, BlockState s) {
        return (s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty()) && !s.is(WOOD) && woodBeside(p) != null
                && !keptOff(p);
    }

    /** At the wood it faces it. */
    @Override
    @Nullable
    protected Vec3 faceAt(BlockPos spot) {
        BlockPos w = woodBeside(spot);
        return w == null ? null : Vec3.atCenterOf(w);
    }

    @Override
    protected int foodReach() {
        return WOOD_REACH;
    }

    @Override
    protected byte feedDoing() {
        return DIG;
    }

    @Override
    protected int feedTicks() {
        return FEED_TICKS;
    }

    @Override
    protected int fullTicks() {
        return FULL_TICKS;
    }

    // --- dug in by day ------------------------------------------------------------------------------------------------

    /** Soil it can dig into (dirt, grass, mud, sand). */
    static boolean soft(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND);
    }

    /**
     * Where it digs in: the nearest spot at the foot of rotting wood within {@link #WOOD_REACH} blocks on firm ground (not
     * one it was scared off or dug at lately), else under a plant near it, else where it is.
     */
    @Override
    @Nullable
    protected BlockPos hideSpot() {
        BlockPos at = blockPosition(), best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-WOOD_REACH, -2, -WOOD_REACH), at.offset(WOOD_REACH, 2, WOOD_REACH))) {
            double d = p.distSqr(at);
            if (d < bestD && freshFood(p)) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best != null ? best : coverNear(6);
    }

    /** At its place: facing the wood, it digs itself in on soft ground ({@code dig_push} {@link #DIG_IN_TICKS}), then lies still dug in. */
    @Override
    protected void atCover(BlockPos spot) {
        if (dug() || !soft(level().getBlockState(spot.below()))) {
            if (doing() != CALM) {
                setDoing(CALM);
            }
            return;
        }
        if (doing() != DIG) {
            Vec3 face = faceAt(spot);
            if (face != null && !facing(face.x, face.z, 10.0)) {
                face(face.x, face.z);
                return;
            }
            setDoing(DIG);
        } else if (doingFor() >= DIG_IN_TICKS) {
            setDoing(CALM);
            setDug(true);
        }
    }

    // --- dangers ------------------------------------------------------------------------------------------------------

    /** A player 1.5 blocks (crouching 0.75), the spider 2, a big animal on the move 1.5; dug in, only a touch. */
    @Override
    protected double dangerReach(Entity e) {
        if (dug()) {
            return touchReach() + e.getBbWidth() / 2.0 + 0.05;
        }
        if (e instanceof Player p) {
            return p.isCrouching() ? 0.75 : 1.5;
        }
        return e instanceof KingBaboonSpiderEntity ? 2.0 : 1.5;
    }

    @Override
    protected double touchReach() {
        return 0.5;
    }

    /** Its "hunker": it freezes where it is, facing what came near (its idle). */
    @Override
    protected byte hunkerDoing() {
        return CALM;
    }

    @Override
    protected int keptNearTicks() {
        return KEPT_NEAR;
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

    /** Touched or hit, standing, it tosses its horn at what did it (and squeaks). */
    @Override
    protected void touched(@Nullable Entity by) {
        if (by != null && standing() && !flying() && rival == null) {
            toss(by);
            playSound(SoundEvents.SILVERFISH_AMBIENT, 0.35F, 0.7F + random.nextFloat() * 0.1F);
        }
    }

    /** Starts its horn toss at this (turning to it as it braces). */
    private void toss(Entity at) {
        halt();
        rider().cut();
        setDug(false);
        tossAt = at;
        setDoing(HORN);
        tosses++;
    }

    /**
     * It leaves (flying when it may, else on foot): once its toss or contest is over, when one is on. It gives up the spot
     * at once.
     */
    @Override
    void flee(Vec3 from) {
        if (doing() == HORN || rival != null) {
            fleeAfter = from;
            leaveSpot();
            return;
        }
        if (!flyAwayFrom(from)) {
            super.flee(from);
        }
    }

    /** Busy with its own flight, a toss, or a contest: its mind waits. */
    @Override
    protected boolean busy() {
        return super.busy() || doing() == HORN || rival != null || tucked();
    }

    // --- driver ants: it sits down, its legs under it, and nothing gives them hold (my picks) --------------------------

    /** Left in peace so long, it looks out and gets up (ticks). */
    private static final int WAITS = 100;
    private int bittenAt;

    @Override
    public com.antcolonies.savanna.driver.hunt.PreyBug preyBug() {
        return com.antcolonies.savanna.driver.hunt.PreyBug.RHINOCEROS_BEETLE;
    }

    @Override
    public boolean mayBeCaught() {
        return super.mayBeCaught() && !dug();
    }

    @Override
    public boolean onItsFeet() {
        return !flying();
    }

    /** Sat down, its legs under it, or on its way there or up again. */
    public boolean tucked() {
        return doing() >= TUCK_IN && doing() <= TUCK_OUT;
    }

    @Override
    protected void gripStarts() {
        super.gripStarts();
        if (rival != null) {
            endContest(rival);
        }
        fleeAfter = null;
        fleeUntil = 0;
    }

    @Override
    protected void struggle() {
        bittenAt = tickCount;
        if (doing() != TUCK_IN && doing() != TUCK_HOLD) {
            setDoing(TUCK_IN);
        }
    }

    // --- horn contests ------------------------------------------------------------------------------------------------

    /** Whether it would face off with this male now: both out, at wood, neither busy, nor at peace after a contest. */
    private boolean mayContest() {
        return male() && isAlive() && outNow() && free() && rival == null && !flying() && !tucked() && !fleeing() && doing() != HORN
                && tickCount >= peaceUntil;
    }

    /** A male digging at wood looks for another male within {@link #RIVAL_NEAR} blocks; found, they face off. */
    private void lookForRival() {
        if (doing() != DIG || (tickCount + getId()) % 10 != 0 || !mayContest()) {
            return;
        }
        List<RhinocerosBeetleEntity> near = level().getEntitiesOfClass(RhinocerosBeetleEntity.class, getBoundingBox().inflate(RIVAL_NEAR),
                o -> o != this && o.mayContest() && distanceTo(o) <= RIVAL_NEAR);
        if (!near.isEmpty()) {
            RhinocerosBeetleEntity o = near.get(0);
            startContest(o);
            o.startContest(this);
        }
    }

    private void startContest(RhinocerosBeetleEntity other) {
        halt();
        rider().cut();
        setDug(false);
        rival = other;
        roundsLeft = ROUNDS;
        contestSince = tickCount;
        setDoing(CALM);
    }

    /** Its contest this tick: turned to its rival, its tosses one by one; both done, the smaller gives way and leaves. */
    private void contest() {
        RhinocerosBeetleEntity r = rival;
        if (!r.isAlive() || r.rival != this || distanceTo(r) > RIVAL_NEAR * 2.0 || tickCount - contestSince > CONTEST_MOST
                || r.flying() || flying()) {
            endContest(r);
            return;
        }
        if (doing() == HORN) {
            return;                                      // its toss plays (turned to its rival as it braces)
        }
        if (roundsLeft > 0) {
            if (!facing(r.getX(), r.getZ(), 15.0)) {
                turnTo(yawTo(r), 12.0F);
                return;
            }
            roundsLeft--;
            tossAt = r;
            setDoing(HORN);
            tosses++;
            return;
        }
        if (r.roundsLeft > 0 || r.doing() == HORN) {
            return;                                      // its rival's last toss still to come
        }
        boolean smaller = getScale() < r.getScale() || getScale() == r.getScale() && getId() < r.getId();
        if (smaller) {
            endContest(r);
            beatenBy = r;
            beatenUntil = tickCount + BEATEN_TICKS;
            flee(r.position());                          // it gives way: off, by air when it may
        }
    }

    /** Beaten lately, it keeps off spots near the male that beat it. */
    private boolean keptOff(BlockPos p) {
        if (beatenBy == null) {
            return false;
        }
        if (tickCount >= beatenUntil || !beatenBy.isAlive()) {
            beatenBy = null;
            return false;
        }
        return beatenBy.position().distanceToSqr(Vec3.atBottomCenterOf(p)) < KEEP_OFF * KEEP_OFF;
    }

    /** The contest over for both; each left in peace a while. */
    private void endContest(RhinocerosBeetleEntity r) {
        rival = null;
        peaceUntil = tickCount + PEACE_TICKS;
        if (r.rival == this) {
            r.rival = null;
            r.peaceUntil = r.tickCount + PEACE_TICKS;
        }
    }

    /** For tests: how many horn tosses it has begun. */
    public int tossesForTests() {
        return tosses;
    }

    /** For tests: the male it is facing off with (null: none). */
    @Nullable
    public RhinocerosBeetleEntity rivalForTests() {
        return rival;
    }

    /** Minecraft's yaw that faces this. */
    private float yawTo(Entity e) {
        return (float) (Mth.atan2(e.getZ() - getZ(), e.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            sinkO = sink;
            sink = dug() ? Math.min(1.0F, sink + 1.0F / SINK_IN_TICKS) : Math.max(0.0F, sink - 1.0F / SINK_OUT_TICKS);
            return;
        }
        if (!isAlive()) {
            return;
        }
        byte d = doing();
        if (d == TUCK_HOLD && tickCount - bittenAt > WAITS) {
            setDoing(TUCK_OUT);
        }
        if (d == HORN) {
            int t = clipTick();
            if (tossAt != null && tossAt.isAlive() && t < TOSS_TOP) {
                turnTo(yawTo(tossAt), 15.0F);            // bracing, it turns to what it tosses at
            }
            if (t == TOSS_TOP) {
                playSound(SoundEvents.ARMOR_EQUIP_TURTLE.value(), 0.3F, 1.5F + random.nextFloat() * 0.2F);
            }
        } else {
            tossAt = null;
        }
        if (d == FLY && (tickCount + getId()) % 20 == 0) {
            playSound(SoundEvents.BEE_LOOP, 0.3F, 0.55F);   // its heavy hum
        }
        if (dug() && (d != CALM || hide == null || onTheWay() || flying() || !at(hide))) {
            setDug(false);
        }
        if (rival != null) {
            contest();
        } else {
            lookForRival();
        }
        if (fleeAfter != null && doing() != HORN && rival == null) {
            Vec3 from = fleeAfter;
            fleeAfter = null;
            flee(from);
        }
    }

    /** Whether it stands at this spot (as its rest finds it there). */
    private boolean at(BlockPos spot) {
        double dx = spot.getX() + 0.5 - getX(), dz = spot.getZ() + 0.5 - getZ();
        return dx * dx + dz * dz <= 0.3 * 0.3 && Math.abs(spot.getY() - getY()) < 1.0;
    }

    @Override
    protected void hurtBy(DamageSource source) {
        if (rival != null) {
            endContest(rival);
        }
        super.hurtBy(source);
    }

    // --- in the world (the spawning check list, CLAUDE.md) ------------------------------------------------------------

    /**
     * Where the world's spawner may put one (with the quiet-savanna gate round it, {@code SavannaEvents}): standing free
     * (air or a plant) on firm ground at the ground's top, never in water, with rotting wood within {@link #SPAWN_NEAR}
     * blocks (its level or one off). So it comes where it lives. Eggs and commands are not asked.
     */
    public static boolean canSpawnByWood(EntityType<RhinocerosBeetleEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos,
            RandomSource random) {
        BlockPos below = pos.below();
        BlockState here = level.getBlockState(pos);
        if (!(here.isAir() || here.canBeReplaced()) || here.is(WOOD) || !level.getFluidState(pos).isEmpty()
                || !level.getFluidState(below).isEmpty() || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-SPAWN_NEAR, -1, -SPAWN_NEAR), pos.offset(SPAWN_NEAR, 1, SPAWN_NEAR))) {
            if (level.getBlockState(p).is(WOOD)) {
                return true;
            }
        }
        return false;
    }

    // --- sounds -------------------------------------------------------------------------------------------------------

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return null;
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
        return 0.2F;
    }

    @Override
    public float getVoicePitch() {
        return 1.1F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    @Override
    protected String aboutMore() {
        return super.aboutMore() + ", " + (male() ? "male" : "female") + (coat() == OBSIDIAN ? " obsidian" : "") + ", dug " + dug()
                + ", rival " + (rival == null ? "-" : rival.getId() + " (" + roundsLeft + " tosses left)");
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("dug", dug());
        out.put("rival", rival == null ? -1 : rival.getId());
    }
}
