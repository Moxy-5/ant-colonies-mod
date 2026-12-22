package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveDefence;
import com.antcolonies.savanna.bee.HiveSlots;
import com.antcolonies.savanna.block.hive.CavityHiveBlock;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveModels;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The queen of an opened hollow (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 5, part E; Neon's queen
 * model and the bee's clips, {@code docs/handoff/east_african_honey_bee.md}). Fun first, inspired by the real queen: she
 * lives on the brood comb among her nurses and walks it cell to cell, laying. Made only by her hive's sending
 * ({@code bee/HiveBees}) on an opened live hollow whose stage has Neon's {@code queen_perch}, within 32 blocks of a
 * player; never saved, no spawn egg, no spawning group, gone with her hive, its page or the players. She cannot be hurt:
 * a hit on her is a hit on her hive (stage 4's anger, unless it is smoked).
 *
 * <p>She clings on the perch, the middle comb's front edge, head up and belly to the comb as the slot file's nurses do;
 * she rests in {@code idle_crawl} for {@link #REST_MIN} to {@link #REST_MAX} ticks, walks {@link #STEP} blocks up the
 * comb on {@code walk} at the clip's own pace ({@link #PACE}, no slide), turns round on the spot on {@code walk}
 * ({@link #TURN} ticks), walks back down and turns again (every number my pick).
 */
public class HoneyBeeQueenEntity extends PathfinderMob implements GeoEntity, com.antcolonies.debug.FilmFacts {
    public static final byte IDLE = 0, WALK = 1;
    /** Neon's drawn scale (the card's, as the worker's: she is 0.34 blocks long). */
    public static final float MODEL_SCALE = HoneyBeeEntity.MODEL_SCALE;
    /** Neon's walk clip's own pace (blocks a second). */
    static final double PACE = 0.1065;
    /** Her walk up the comb (blocks), her turn round (ticks), her rest (ticks). */
    static final double STEP = 0.12;
    static final int TURN = 60, REST_MIN = 120, REST_MAX = 240;
    /** How far she sits out on the comb's edge (blocks). */
    static final double PROUD = 0.03;
    /** How often she looks that her hive still keeps her (ticks). */
    static final int CHECK = 20;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(HoneyBeeQueenEntity.class, EntityDataSerializers.BYTE);
    /** Her turn on the perch (spin 0: head up the comb). */
    private static final EntityDataAccessor<Quaternionf> DATA_BASE = SynchedEntityData.defineId(HoneyBeeQueenEntity.class, EntityDataSerializers.QUATERNION);
    /** Her spin about the way out of the comb (radians; 0 head up, pi head down). */
    private static final EntityDataAccessor<Float> DATA_SPIN = SynchedEntityData.defineId(HoneyBeeQueenEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** The client's spin a tick ago (eased between). */
    public float spinO;

    // ---- the server's
    @Nullable
    private BlockPos hive;
    private Vec3 perch = Vec3.ZERO, up = new Vec3(0, 1, 0), out = new Vec3(0, 0, 1);
    /** Where she is in her round (ticks into it) and the round's rest, picked anew each round. */
    private int roundTick, rest = REST_MIN;

    public HoneyBeeQueenEntity(EntityType<? extends HoneyBeeQueenEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.05);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DOING, IDLE);
        builder.define(DATA_BASE, new Quaternionf());
        builder.define(DATA_SPIN, 0.0F);
    }

    /** Her queen made for the opened hollow whose upper block is at {@code upper}, on its perch; null if it has none. */
    @Nullable
    public static HoneyBeeQueenEntity on(ServerLevel level, EntityType<HoneyBeeQueenEntity> type, BlockPos upper) {
        HoneyBeeQueenEntity q = type.create(level);
        if (q == null || !q.seat(upper)) {
            return null;
        }
        q.roundTick = q.random.nextInt(REST_MIN);
        q.rest = REST_MIN + q.random.nextInt(REST_MAX - REST_MIN + 1);
        q.moveTo(q.perch.x, q.perch.y, q.perch.z, 0.0F, 0.0F);
        return q;
    }

    /** Whether the hive at {@code upper} keeps a queen now: an opened live hollow whose stage has her perch. */
    @Nullable
    public static float[] perchOf(Level level, BlockPos upper) {
        BlockState s = level.getBlockState(upper);
        if (!(s.getBlock() instanceof CavityHiveBlock hive) || !HiveBlock.upper(s) || !s.getValue(CavityHiveBlock.OPENED)) {
            return null;
        }
        return HiveSlots.queenPerch(hive.stage(s).getSerializedName());
    }

    /** Sits her on the perch of the hive at {@code upper}; false when it keeps none. */
    private boolean seat(BlockPos upper) {
        float[] p = perchOf(level(), upper);
        if (p == null) {
            return false;
        }
        hive = upper.immutable();
        int turns = HiveModels.quarterTurns(level().getBlockState(upper));
        Matrix4f m = HiveSlots.cling(new float[] {p[0], p[1], p[2], 0, 0, 1, 0}, turns);
        Vector3f at = m.getTranslation(new Vector3f());
        Vector3f n = m.getColumn(1, new Vector3f()).normalize(), head = m.getColumn(2, new Vector3f()).negate().normalize();
        out = new Vec3(n.x, n.y, n.z);
        up = new Vec3(head.x, head.y, head.z);
        perch = new Vec3(upper.getX() + (double) at.x, upper.getY() + (double) at.y, upper.getZ() + (double) at.z).add(out.scale(PROUD));   // (in double: BUGS 611)
        entityData.set(DATA_BASE, new Quaternionf().setFromNormalized(new Matrix3f(m)));
        return true;
    }

    // ---------------------------------------------------------------- what others read

    @Nullable
    public BlockPos hive() {
        return hive;
    }

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    public Quaternionf base() {
        return entityData.get(DATA_BASE);
    }

    public float spin() {
        return entityData.get(DATA_SPIN);
    }

    // ---------------------------------------------------------------- her round

    /** Her walk up (or down) in ticks at the clip's pace. */
    static int walkTicks() {
        return (int) Math.round(STEP / PACE * 20);
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            spinO = spin();
        }
        super.tick();
        if (level().isClientSide || hive == null) {
            if (!level().isClientSide && hive == null) {
                discard();
            }
            return;
        }
        if (tickCount % CHECK == 0 && (perchOf(level(), hive) == null || HiveBook.get((ServerLevel) level()).at(hive) == null)) {
            discard();
            return;
        }
        int walk = walkTicks();
        int round = rest + 2 * walk + 2 * TURN;
        roundTick++;
        if (roundTick >= round) {
            roundTick = 0;
            rest = REST_MIN + random.nextInt(REST_MAX - REST_MIN + 1);
            round = rest + 2 * walk + 2 * TURN;
        }
        int t = roundTick;
        double along;
        float spin;
        byte doing;
        if (t < rest) {
            along = 0;
            spin = 0;
            doing = IDLE;
        } else if ((t -= rest) < walk) {
            along = STEP * t / walk;
            spin = 0;
            doing = WALK;
        } else if ((t -= walk) < TURN) {
            along = STEP;
            spin = (float) (Math.PI * t / TURN);
            doing = WALK;
        } else if ((t -= TURN) < walk) {
            along = STEP * (1 - (double) t / walk);
            spin = (float) Math.PI;
            doing = WALK;
        } else {
            t -= walk;
            along = 0;
            spin = (float) (Math.PI + Math.PI * t / TURN);
            doing = WALK;
        }
        if (spin >= 2 * Math.PI - 1.0E-4) {
            spin = 0;
        }
        entityData.set(DATA_SPIN, spin);
        if (doing() != doing) {
            entityData.set(DATA_DOING, doing);
        }
        Vec3 at = perch.add(up.scale(along));
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void travel(Vec3 travelVector) {
    }

    /** She cannot be hurt; a hit on her is a hit on her hive. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && hive != null && source.getEntity() instanceof LivingEntity by && !by.isSpectator()) {
            HiveDefence.provoke((ServerLevel) level(), hive, by, false);
        }
        return false;
    }

    // ---------------------------------------------------------------- a light, unsaved creature

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return null;
    }

    // ---------------------------------------------------------------- her clips

    private static final RawAnimation IDLE_CLIP = RawAnimation.begin().thenLoop("idle_crawl"), WALK_CLIP = RawAnimation.begin().thenLoop("walk");
    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", HoneyBeeEntity.BLEND, this::animate));
    }

    private PlayState animate(AnimationState<HoneyBeeQueenEntity> state) {
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        return state.setAndContinue(doing() == WALK ? WALK_CLIP : IDLE_CLIP);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** For the film camera: her clip, and whether she is walking up, turning or walking down. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        int walk = walkTicks(), t = roundTick - rest;
        String part = t < 0 ? "rest" : t < walk ? "up" : t < walk + TURN ? "turn" : t < 2 * walk + TURN ? "down" : "turn_back";
        out.put("doing", doing() == WALK ? "walk" : "idle_crawl");
        out.put("queen", part);
        out.put("take", "queen-" + part);
    }

    @Override
    public String toString() {
        return "honey bee queen at " + blockPosition() + (hive == null ? "" : " of the hive at " + hive.toShortString());
    }

    /** Her spin eased between ticks (client). */
    public float spin(float partial) {
        float a = spinO, b = spin();
        if (b < a - Math.PI) {
            b += (float) (2 * Math.PI);
        }
        return Mth.lerp(partial, a, b);
    }
}
