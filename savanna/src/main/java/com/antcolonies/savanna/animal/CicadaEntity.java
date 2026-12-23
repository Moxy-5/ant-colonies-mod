package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import org.joml.Quaternionf;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.AcaciaLimbBlock;
import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.block.AcaciaTrunkBlock;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.antcolonies.savanna.tree.acacia.AcaciaTiles;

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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The African bark cicada (2026-12-15, {@code docs/plans/singing-insects.md} step 2; Neon's model and 13 clips, {@code
 * docs/handoff/cicada.md}). Fun first, inspired by the real ones; every number my pick.
 * <p>
 * It lives on the bark of living trees, head up, never on dead wood (no sap). From 9:00 to 17:30, dry, a male sings in bouts
 * ({@code sing}; his voice comes from him, {@link SingingInsect}); between them, and a female between her rests, it climbs to
 * fresh bark and drinks sap ({@code climb}, {@code feed}). A player within 4 blocks (crouching 1.5): silent. Nearer, within
 * 2.5 (1), it sidles round the trunk till the wood is between them. Nearer still, or hit: a squawk, and it bursts off and
 * flies to another tree 8 to 20 blocks off. Whoever keeps still is minded no more after a while ({@link Wariness}), and it
 * sings again. At night it sits still and silent.
 * <p>
 * It never walks on routes: each tick its doing places it (no game physics while it lives, as the hawk moth), in the air along
 * a {@link HoverFlight}. On the bark it is drawn turned as it clings there ({@link #surface}).
 */
public class CicadaEntity extends SmallCreature implements SingingInsect {
    public static final byte SING_IN = 1, SING = 2, SING_OUT = 3, CLIMB = 4, SIDLE_LEFT = 5, SIDLE_RIGHT = 6, FEED = 7, SQUAWK = 8,
            TAKEOFF = 9, FLY = 10, LAND = 11;
    static final String[] CLIPS = {"perch", "sing_in", "sing", "sing_out", "climb", "sidle_left", "sidle_right", "feed", "squawk", "takeoff",
            "fly", "land"};
    private static final RawAnimation PERCHED = RawAnimation.begin().thenLoop("perch");
    /** Neon's drawn scale (0.30 blocks long, 0.51 across its open wings). */
    public static final float MODEL_SCALE = 0.145F;
    /** Its two coats, worn by both sexes: the Savanna Bark Camo and the Sun-Amber Bushveld, one in this many. */
    public static final String[] COATS = {"", "_amber"};
    static final int AMBER_ONE_IN = 3;
    /** The living wood it sits on. */
    public static final TagKey<Block> WOOD = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "cicada_wood"));
    /** Its body in the air, and its flight (5 blocks a second). */
    static final HoverFlight.Wings WINGS = new HoverFlight.Wings(0.28, 0.2, 5.0 / 20.0);
    /** Its climb and its sidle along the bark (blocks a tick at its clips' own pace: Neon's 7.5 and 4.6 px a second). */
    static final double CLIMB_PACE = 7.5 / 16.0 * MODEL_SCALE / 20.0, SIDLE_PACE = 4.6 / 16.0 * MODEL_SCALE / 20.0;
    /** It sidles this many times its clip's own pace, its legs as much faster (at the clip's own it took 12 seconds to a trunk's corner). */
    static final double HURRY = 2.5;
    /** It hushes, sidles round, and bursts off at a player this near (walking, crouching; blocks). */
    public static final double SHY = 4.0, SHY_CROUCHING = 1.5, HIDES = 2.5, HIDES_CROUCHING = 1.0, OFF = 1.2, OFF_CROUCHING = 0.5;
    /** Silent this long after the danger is gone (ticks). */
    static final int HUSHED_SHORTEST = 80, HUSHED_LONGEST = 200;
    /** A bout of song, the rest after it, and a drink (ticks). */
    static final int BOUT_SHORTEST = 300, BOUT_LONGEST = 1000, REST_SHORTEST = 60, REST_LONGEST = 300, DRINK = 240;
    /** Disturbed, it flies to bark this far off (blocks). */
    static final double AWAY_NEAR = 8.0, AWAY_FAR = 20.0;
    /** It sits at most this high over the ground when there is bark that low (blocks): near enough to be found. */
    static final int LOW = 8;
    static final int WATCH_EVERY = 4, TURN_CORNER = 14, SIDLE_MOST = 200;
    /** Its feet off the bark (blocks), and how far off the bark it takes off to and lands from. */
    static final double CLING = 0.01, OFF_FACE = 0.4;
    /** How far from its middle its bark must be flat: aside and up and down (blocks). */
    private static final double FLAT_ASIDE = 0.09, FLAT_UP = 0.13;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(CicadaEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Quaternionf> DATA_SURFACE = SynchedEntityData.defineId(CicadaEntity.class, EntityDataSerializers.QUATERNION);

    /** A place on bark: its feet, the way out of the bark, the block. */
    public record Bark(Vec3 at, Direction out, BlockPos on) {
        /** Where it takes off to and lands from. */
        Vec3 off() {
            return at.add(way(out).scale(OFF_FACE)).add(0, -0.1, 0);
        }

        Quaternionf turn() {
            return HoneyBeeEntity.turnOf(UP, way(out));
        }
    }

    private final Wariness wary = new Wariness();
    /** One of those kept round a player ({@link InsectStock}): never saved with the world. */
    private boolean stocked;
    /** Where it sits (null: on the ground, or in the air), or where it is landing; and the bark it flies to. */
    @Nullable
    private Bark bark, target;
    @Nullable
    private HoverFlight flight;
    /** Put down or loaded: its first tick finds what it sits on. */
    private boolean settle = true;
    /** The player it minds (null: none), and until when it keeps silent (its tick). */
    @Nullable
    private Player danger;
    private int hushedUntil;
    /** Frightened with no other tree to fly to, it neither squawks nor looks again until this tick (review R20-67). */
    private int nowhereUntil;
    /** That long (ticks; my pick: 20 s). */
    static final int NOWHERE_FOR = 400;
    /** Its bout of song or of drinking left, when the next may begin (its tick), and whether it drinks next. */
    private int left, next;
    private boolean thirsty;
    /** How far it still climbs to fresh bark (blocks). */
    private double climbLeft;
    /** Sidling: which way round the trunk, how long yet, and its turn round a corner (from, to, ticks in; to null: none). */
    private boolean clockwise;
    private int sidleLeft, cornerFor;
    @Nullable
    private Bark cornerFrom, cornerTo;

    public CicadaEntity(EntityType<? extends CicadaEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        next = random.nextInt(REST_LONGEST);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) 0);
        builder.define(DATA_SURFACE, new Quaternionf(0, 0, 0, 0));   // none yet: drawn level along its heading
    }

    private static Vec3 way(Direction d) {
        return Vec3.atLowerCornerOf(d.getNormal());
    }

    // --- its looks ----------------------------------------------------------------------------------------------------

    @Override
    public String model() {
        return "cicada";
    }

    /** The male's sound plates, the female's needle. */
    @Override
    public String look() {
        return male() ? "cicada" : "cicada_female";
    }

    @Override
    public String coatLook() {
        return "cicada";
    }

    public boolean male() {
        return life().isMale();
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    public int coat() {
        return Mth.clamp(entityData.get(DATA_COAT), 0, COATS.length - 1);
    }

    public void setCoat(int coat) {
        entityData.set(DATA_COAT, (byte) Mth.clamp(coat, 0, COATS.length - 1));
    }

    @Override
    protected boolean walks() {
        return false;
    }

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
        return 32.0;
    }

    /** Its body's turn on what it sits on (the renderer's). */
    public Quaternionf surface() {
        return new Quaternionf(entityData.get(DATA_SURFACE));
    }

    /** Its clips at its own pace, but its sidle hurried ({@link #HURRY}) and its climb as it moves, so its feet hold. */
    @Override
    public double loopRate() {
        byte d = doing();
        return d == SIDLE_LEFT || d == SIDLE_RIGHT ? HURRY : d == CLIMB ? 1.0 : super.loopRate();
    }

    @Override
    protected RawAnimation stillClip(AnimationController<SmallCreature> player) {
        player.setAnimationSpeed(loopRate());
        return PERCHED;
    }

    @Override
    protected byte after(byte doing) {
        return switch (doing) {
            case SING_IN -> danger != null ? SING_OUT : SING;
            case SQUAWK -> flight != null ? TAKEOFF : CALM;
            case TAKEOFF -> flight != null ? FLY : CALM;
            default -> CALM;
        };
    }

    // --- its song -----------------------------------------------------------------------------------------------------

    @Override
    public boolean singing() {
        return doing() == SING && isAlive();
    }

    @Override
    public SoundEvent song() {
        return SavannaSounds.CICADA.get();
    }

    @Override
    public float songLoud() {
        return 0.5F;
    }

    @Override
    public double songHour(long dayTime) {
        return SongHours.cicadas(dayTime);
    }

    // --- its bark -----------------------------------------------------------------------------------------------------

    /** Whether it can drink here: a living tree's wood, not charred, no dead limb, nor one drawn inside leaves. */
    public static boolean sapWood(BlockGetter level, BlockPos pos, BlockState s) {
        if (!s.is(WOOD) || AcaciaTrunkBlock.isCharred(s)
                || s.hasProperty(AcaciaLimbBlock.LEAF) && s.getValue(AcaciaLimbBlock.LEAF) != AcaciaLimbBlock.Leaf.NONE) {
            return false;
        }
        return !(level.getBlockEntity(pos) instanceof AcaciaLimbBlockEntity be) || !be.cubes().hasTile(AcaciaTiles.DEAD_SILVER) && !be.cubes().hasTile(AcaciaTiles.DEAD_PEEL);
    }

    /** What a short line straight onto the bark meets, from {@code off} out of it to {@code in} into it, or null (air, another side, no living wood). */
    @Nullable
    private static BlockHitResult feel(Level level, Vec3 p, Direction out, double off, double in) {
        Vec3 o = way(out);
        BlockHitResult hit = level.clip(new ClipContext(p.add(o.scale(off)), p.subtract(o.scale(in)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY,
                CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS || hit.isInside() || hit.getDirection() != out
                || !sapWood(level, hit.getBlockPos(), level.getBlockState(hit.getBlockPos()))) {
            return null;
        }
        return hit;
    }

    /** The place on the bark at this point, facing this way: flat all under it and clear before it, or null. */
    @Nullable
    public static Bark barkAt(Level level, Vec3 near, Direction out) {
        BlockHitResult hit = feel(level, near, out, 0.45, 0.6);
        if (hit == null) {
            return null;
        }
        Vec3 c = hit.getLocation(), aside = way(out.getClockWise());
        for (int s = -1; s <= 1; s += 2) {
            for (int u = -1; u <= 1; u += 2) {
                if (feel(level, c.add(aside.scale(s * FLAT_ASIDE)).add(0, u * FLAT_UP, 0), out, 0.2, 0.03) == null) {
                    return null;
                }
            }
        }
        return new Bark(c.add(way(out).scale(CLING)), out, hit.getBlockPos().immutable());
    }

    /** A place on a free side of this block's bark, at one of its heights, or null. */
    @Nullable
    private static Bark onBlock(Level level, BlockPos on, RandomSource random) {
        int first = random.nextInt(4);
        for (int i = 0; i < 4; i++) {
            Direction out = Direction.from2DDataValue((first + i) % 4);
            BlockPos front = on.relative(out);
            if (!level.getBlockState(front).getCollisionShape(level, front).isEmpty()) {
                continue;
            }
            Vec3 face = Vec3.atCenterOf(on).add(way(out).scale(0.5)), aside = way(out.getClockWise());
            for (int n = 0; n < 3; n++) {
                Bark b = barkAt(level, face.add(aside.scale((random.nextDouble() - 0.5) * 0.7)).add(0, (random.nextDouble() - 0.5) * 0.7, 0), out);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    /**
     * Bark to sit on in this column: from the crown down through leaves and wood to the ground, one of its living blocks with
     * a free side, a low one when there is any ({@link #LOW}); null when there is none (most columns: one look each).
     */
    @Nullable
    public static Bark inColumn(Level level, int x, int z, RandomSource random) {
        if (!LandReady.chunk(level, x >> 4, z >> 4)) {
            return null;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, ground = top - 32;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
        List<BlockPos> wood = null;
        for (int y = top; y > top - 32; y--) {
            p.setY(y);
            BlockState s = level.getBlockState(p);
            if (sapWood(level, p, s)) {
                wood = wood == null ? new ArrayList<>() : wood;
                wood.add(p.immutable());
            } else if (!s.isAir() && !s.is(BlockTags.LEAVES) && !s.is(WOOD) && !s.getCollisionShape(level, p).isEmpty()) {
                ground = y;
                break;
            }
        }
        if (wood == null) {
            return null;
        }
        List<BlockPos> low = new ArrayList<>();
        for (BlockPos b : wood) {
            if (b.getY() - ground >= 2 && b.getY() - ground <= LOW) {
                low.add(b);
            }
        }
        List<BlockPos> from = low.isEmpty() ? wood : low;
        for (int n = 0; n < 4; n++) {
            Bark b = onBlock(level, from.get(random.nextInt(from.size())), random);
            if (b != null) {
                return b;
            }
        }
        return null;
    }

    /** Puts it on this bark at once. */
    public void sitOn(Bark b) {
        bark = b;
        target = null;
        flight = null;
        settle = false;
        moveTo(b.at.x, b.at.y, b.at.z, b.out.getOpposite().toYRot(), 0.0F);
        yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = getYRot();
        setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_SURFACE, b.turn());
    }

    // --- its body: placed by its doing ----------------------------------------------------------------------------------

    @Override
    public void travel(Vec3 travelVector) {
        if (isDeadOrDying()) {
            super.travel(travelVector);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (bark != null && !level().isClientSide) {     // (off the bark first: its box reaches into the trunk, R20-68)
            setPos(bark.off());
            setDeltaMovement(Vec3.ZERO);
        }
        noPhysics = false;
        setNoGravity(false);                             // it drops where it died
    }

    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
    }

    // --- its mind -------------------------------------------------------------------------------------------------------

    private boolean singsNow() {
        return SongHours.cicadas(dayTime()) > 0.02 && !level().isRaining();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (led || isDeadOrDying()) {
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        if (settle) {
            settle();
        }
        byte d = doing();
        if (d == FLY) {
            flying();
            return;
        }
        if (d == TAKEOFF || d == LAND) {
            offOrOn(d);
            return;
        }
        if (d == SQUAWK) {
            return;
        }
        if (bark != null && (tickCount + getId()) % 10 == 0 && !sound(bark)) {
            burstOff(null, false);                       // its bark gone, dead or burnt
            return;
        }
        if ((tickCount + getId()) % WATCH_EVERY == 0 && watch()) {
            return;
        }
        if (bark == null) {
            if (tickCount >= next) {                     // on the ground: up to a tree, when there is one
                next = tickCount + 100;
                burstOff(null, false);
            }
            return;
        }
        switch (d) {
            case SIDLE_LEFT, SIDLE_RIGHT -> sidling();
            case SING -> {
                if (danger != null || --left <= 0 || !singsNow()) {
                    setDoing(SING_OUT);
                    rest();
                }
            }
            case FEED -> {
                if (danger != null || --left <= 0) {
                    setDoing(CALM);
                    rest();
                }
            }
            case CLIMB -> climbing();
            case CALM -> idle();
            default -> {
            }
        }
    }

    /** Whether this bark is still a living tree's. */
    private boolean sound(Bark b) {
        return sapWood(level(), b.on, level().getBlockState(b.on));
    }

    private void rest() {
        double hour = Math.max(0.4, SongHours.cicadas(dayTime()));
        next = tickCount + (int) ((REST_SHORTEST + random.nextInt(REST_LONGEST - REST_SHORTEST + 1)) / hour);
    }

    /** Sitting calm, its rest over: by day it drinks and sings in turn, climbing to fresh bark for each drink; a female drinks. */
    private void idle() {
        if (danger != null || tickCount < next || tickCount < hushedUntil || !between(1000, 12000)) {
            return;
        }
        if (thirsty || !male()) {
            thirsty = false;
            climbLeft = 0.2 + random.nextDouble() * 0.3;
            setDoing(CLIMB);
        } else if (singsNow()) {
            thirsty = true;                              // (its next pause: a drink)
            left = BOUT_SHORTEST + random.nextInt(BOUT_LONGEST - BOUT_SHORTEST + 1);
            setDoing(SING_IN);
        }
    }

    private void climbing() {
        if (doingFor() < blend()) {
            return;
        }
        if (danger != null) {
            setDoing(CALM);
            return;
        }
        double step = CLIMB_PACE * getScale();
        Bark up = climbLeft <= 0 ? null : barkAt(level(), bark.at.add(0, step, 0), bark.out);
        if (up == null) {                                // at fresh bark, or where its bark ends
            left = DRINK;
            setDoing(FEED);
            return;
        }
        climbLeft -= step;
        along(up);
    }

    /** Along the bark to here. */
    private void along(Bark b) {
        bark = b;
        setPos(b.at);
    }

    /** Looks round for a player to mind, and answers one: silent, round the trunk, or off. True when it took off. */
    private boolean watch() {
        Player nearest = null;
        double best = SHY;
        for (Player p : level().players()) {
            if (p.isSpectator() || !p.isAlive() || p.distanceToSqr(this) > 10 * 10) {
                continue;
            }
            boolean minded = wary.minds(p, tickCount);
            double far = far(p) / (p.isCrouching() ? SHY_CROUCHING / SHY : 1.0);   // (in a walker's blocks)
            if (minded && far < best) {
                best = far;
                nearest = p;
            }
        }
        danger = nearest;
        if (nearest == null) {
            return false;
        }
        hushedUntil = tickCount + HUSHED_SHORTEST + random.nextInt(HUSHED_LONGEST - HUSHED_SHORTEST + 1);
        boolean low = nearest.isCrouching();
        double far = far(nearest);
        byte d = doing();
        if (far < (low ? OFF_CROUCHING : OFF) && tickCount >= nowhereUntil) {
            return burstOff(nearest.position(), true);
        }
        if (far < (low ? HIDES_CROUCHING : HIDES) && bark != null && (d == CALM || d == CLIMB || d == FEED) && !hiddenFrom(nearest)) {
            startSidle(nearest);
        }
        return false;
    }

    /** How far this player is from it (blocks, to the near side of their box). */
    private double far(Player p) {
        return Math.sqrt(p.getBoundingBox().distanceToSqr(position()));
    }

    /** Whether wood (or anything else) is between its back and this player's eyes. */
    public boolean hiddenFrom(Player p) {
        Vec3 back = bark == null ? position().add(0, 0.1, 0) : bark.at.add(way(bark.out).scale(0.08));
        return level().clip(new ClipContext(p.getEyePosition(), back, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
    }

    // --- round the trunk ------------------------------------------------------------------------------------------------

    /** Round the trunk, the way that leads from them. */
    private void startSidle(Player from) {
        clockwise = from.position().subtract(bark.at).dot(way(bark.out.getClockWise())) <= 0;
        if (nextAside() == null) {
            clockwise = !clockwise;                      // no way on there: the other way
            if (nextAside() == null) {
                return;
            }
        }
        sidleLeft = SIDLE_MOST;
        cornerTo = null;
        setDoing(clockwise ? SIDLE_LEFT : SIDLE_RIGHT);  // (head up on the bark, clockwise seen from above is to its left)
    }

    /** Its next step aside on this face, or round the corner onto the next; null when neither has bark for it. */
    @Nullable
    private Bark nextAside() {
        Direction side = clockwise ? bark.out.getClockWise() : bark.out.getCounterClockWise();
        Bark on = barkAt(level(), bark.at.add(way(side).scale(SIDLE_PACE * HURRY * getScale())), bark.out);
        if (on != null) {
            return on;
        }
        Bark round = barkAt(level(), bark.at.add(way(side).scale(0.1)).subtract(way(bark.out).scale(0.14)), side);
        return round != null && round.at.distanceTo(bark.at) < 0.5 ? round : null;
    }

    private void sidling() {
        if (cornerTo != null && cornerFrom != null) {
            double t = Mth.clamp(++cornerFor / (double) TURN_CORNER, 0.0, 1.0), s = t * t * (3 - 2 * t);
            Vec3 out = way(cornerFrom.out).add(way(cornerTo.out));
            setPos(cornerFrom.at.lerp(cornerTo.at, s).add(out.scale(0.24 * s * (1 - s))));   // (out round the edge, not through it)
            entityData.set(DATA_SURFACE, cornerFrom.turn().slerp(cornerTo.turn(), (float) s));
            if (t >= 1.0) {
                Bark there = cornerTo;
                cornerTo = null;
                along(there);
                turnTo(there.out.getOpposite().toYRot(), 180.0F);
            }
            return;
        }
        if (doingFor() < blend()) {
            return;
        }
        Bark to = --sidleLeft <= 0 || danger == null || hiddenFrom(danger) ? null : nextAside();
        if (to == null) {
            setDoing(CALM);
        } else if (to.out == bark.out) {
            along(to);
        } else {
            cornerFrom = bark;
            cornerTo = to;
            cornerFor = 0;
        }
    }

    // --- off to another tree --------------------------------------------------------------------------------------------

    @Override
    protected void hurtBy(DamageSource source) {
        if (doing() == FLY || doing() == TAKEOFF) {
            return;
        }
        Vec3 from = source.getSourcePosition();
        burstOff(from == null ? position() : from, true);
    }

    /** Off it goes, with a squawk when it was frightened, to other bark (away from {@code from}); false when it stays. */
    private boolean burstOff(@Nullable Vec3 from, boolean squawk) {
        cornerTo = null;
        Vec3 start = bark != null ? bark.off() : position().add(0, 0.2, 0);
        flyTo(start, from);
        if (squawk) {
            nowhereUntil = flight == null ? tickCount + NOWHERE_FOR : 0;
            playSound(SavannaSounds.CICADA_SQUAWK.get(), 0.7F, 0.95F + random.nextFloat() * 0.1F);
            setDoing(SQUAWK);                            // (with nowhere to go it squawks once and stays, going round the trunk)
            return true;
        }
        if (flight != null) {
            setDoing(TAKEOFF);
            return true;
        }
        if (bark != null && !sound(bark)) {
            fallOff();
        }
        return false;
    }

    /** The columns {@link #AWAY_NEAR} to {@link #AWAY_FAR} blocks off, as {x, z} from its own. */
    private static final int[][] AROUND = around();

    private static int[][] around() {
        List<int[]> ring = new ArrayList<>();
        int far = Mth.ceil(AWAY_FAR);
        for (int x = -far; x <= far; x++) {
            for (int z = -far; z <= far; z++) {
                if (x * x + z * z >= AWAY_NEAR * AWAY_NEAR && x * x + z * z <= AWAY_FAR * AWAY_FAR) {
                    ring.add(new int[] {x, z});
                }
            }
        }
        return ring.toArray(int[][]::new);
    }

    /**
     * Looks for other bark and a way there through the air ({@link #flight} and {@link #target}, or null): every column in
     * reach once, in a random order (240 random ones missed a lone slim tree 4 times in 10, 2026-12-15).
     */
    private void flyTo(Vec3 start, @Nullable Vec3 from) {
        flight = null;
        target = null;
        var order = net.minecraft.Util.toShuffledList(java.util.stream.IntStream.range(0, AROUND.length), random);
        for (int n = 0, found = 0; n < AROUND.length && found < 5; n++) {
            int[] to = AROUND[order.getInt(n)];
            double x = getX() + to[0], z = getZ() + to[1];
            if (from != null && (x - from.x) * (x - from.x) + (z - from.z) * (z - from.z) < AWAY_NEAR * AWAY_NEAR) {
                continue;
            }
            Bark b = inColumn(level(), Mth.floor(x), Mth.floor(z), random);
            if (b == null || !HoverFlight.fits(level(), WINGS.body(b.off()))) {
                continue;
            }
            found++;
            flight = HoverFlight.cruise(level(), WINGS, start, b.off(), Vec3.ZERO, WINGS.cruise(), 8.0, 2.0);
            if (flight != null) {
                target = b;
                return;
            }
        }
    }

    /** No bark under it and none to fly to: down to the ground, or to whatever is under it. */
    private void fallOff() {
        bark = null;
        setPos(getX(), restUnder(), getZ());
        entityData.set(DATA_SURFACE, HoneyBeeEntity.turnOf(HoneyBeeEntity.headAt(getYRot(), 0), UP));
        setDoing(CALM);
        next = tickCount + 200;
    }

    /**
     * The top of the first thing under it that would hold it (a block, the water), or where it is when there is none. Looked
     * for down from where it is, never from the sky: its tree's crown and limbs are over it.
     */
    private double restUnder() {
        BlockPos.MutableBlockPos p = blockPosition().mutable();
        for (; p.getY() >= level().getMinBuildHeight(); p.move(Direction.DOWN)) {
            BlockState s = level().getBlockState(p);
            double top = !s.getFluidState().isEmpty() ? 1.0 : s.getCollisionShape(level(), p).max(Direction.Axis.Y);   // (no shape: minus infinity)
            if (top > 0.0 && p.getY() + top <= getY() + 1.0E-3) {
                return p.getY() + top;
            }
        }
        return getY();
    }

    /** Off the bark over its takeoff (from its clip's lift on), and onto it over its landing. */
    private void offOrOn(byte doing) {
        int most = doingTicks(doing);
        if (bark == null) {
            return;
        }
        if (doing == TAKEOFF) {
            double t = Mth.clamp((doingFor() - blend() - 5) / (double) Math.max(1, most - blend() - 5), 0.0, 1.0);
            setPos(bark.at.lerp(bark.off(), t * t));
            return;
        }
        double t = Mth.clamp((doingFor() + 1) / (double) most, 0.0, 1.0);
        setPos(bark.off().lerp(bark.at, t * t * (3 - 2 * t)));
        turnTo(bark.out.getOpposite().toYRot(), 30.0F);
    }

    private void flying() {
        if (flight == null) {                            // (its flight lost: it finds what it is at)
            setDoing(CALM);
            settle = true;
            return;
        }
        bark = null;
        Vec3 at = flight.step(position()), v = flight.velocity();
        setPos(at);
        setDeltaMovement(v);
        resetFallDistance();
        if (v.x * v.x + v.z * v.z > 1.0E-4) {
            turnTo((float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0F, 30.0F);
        }
        boolean there = flight.there(at);
        if (!there && !flight.late()) {
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        if (!there || target == null || !sound(target)) {
            flyTo(position(), null);                     // its bark gone meanwhile: on to other bark
            if (flight == null) {
                fallOff();
            }
            return;
        }
        flight = null;
        bark = target;
        target = null;
        next = hushedUntil = tickCount + HUSHED_LONGEST;
        entityData.set(DATA_SURFACE, bark.turn());
        setDoing(LAND);
    }

    /** Where it was put down or loaded: on the bark beside it, else sitting on the ground (and soon off to a tree). */
    private void settle() {
        settle = false;
        Bark best = null;
        for (Direction out : Direction.Plane.HORIZONTAL) {
            for (double[] at : new double[][] {{0.0, 0.0}, {0.0, 0.5}, {0.3, 0.5}}) {
                // (felt for from where it is too: loaded on its bark, a line from half a block in began inside the wood, R16-14)
                Bark b = barkAt(level(), position().add(0, at[0], 0).subtract(way(out).scale(at[1])), out);
                if (b != null && (best == null || b.at.distanceToSqr(position()) < best.at.distanceToSqr(position()))) {
                    best = b;
                }
            }
        }
        if (best != null) {
            sitOn(best);
            return;
        }
        fallOff();
        next = tickCount + 40;
    }

    // --- coming and going ------------------------------------------------------------------------------------------------

    public void setStocked() {
        stocked = true;
    }

    /** One of those kept round a player is never saved with the world, unless somebody named it. */
    @Override
    public boolean shouldBeSaved() {
        return (!stocked || hasCustomName()) && super.shouldBeSaved();
    }

    /** Come from an egg and not named, it goes once nobody is near, as the other insects. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > PreyInsect.KEEP_NEAR * PreyInsect.KEEP_NEAR && !hasCustomName() && !led;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        setCoat(level.getRandom().nextInt(AMBER_ONE_IN) == 0 ? 1 : 0);
        return out;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Coat", (byte) coat());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Coat")) {
            setCoat(tag.getByte("Coat"));
        }
    }

    @Override
    protected String aboutMore() {
        return ", " + (male() ? "male" : "female") + " on " + (bark == null ? "nothing" : bark.on.toShortString() + " facing " + bark.out) + ", danger "
                + (danger == null ? "-" : String.format("%.2f", far(danger))) + ", next in " + (next - tickCount) + ", hushed for " + (hushedUntil - tickCount)
                + (flight == null ? "" : ", flying to " + flight.end());
    }

    /** For tests: where it sits. */
    @Nullable
    public Bark barkForTests() {
        return bark;
    }

    /** For tests: its rest is over now. */
    public void restedForTests() {
        next = hushedUntil = 0;
    }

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
        return 1.7F + (random.nextFloat() - 0.5F) * 0.1F;
    }
}
