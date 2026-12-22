package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.animal.AnimalLife;
import com.antcolonies.animal.HasLife;
import com.antcolonies.animal.LifeStage;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.body.SteadyController;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.EagleEggBlock;
import com.antcolonies.savanna.block.EagleNestBlock;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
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
 * A martial eagle's chick in its nest (2026-11-30, {@code docs/plans/eagle-nest.md}; Neon's two looks and clips, approved
 * by the user). Hatched from an {@link EagleEggBlock} playing its hatching (its own egg breaking), it lives in the nest:
 * its first days a white downy hatchling ({@link LifeStage#YOUNG}, Neon's hatchling model), then a brancher with its
 * first grey feathers ({@link LifeStage#TEEN}, the brancher model); grown, it fledges: it becomes a martial eagle that
 * takes off and flies far away for a range of its own ({@link MartialEagleEntity#fledge}). Its sizes and days are its
 * life file's (the kit's young and teen; the hatchling drawn {@link #HATCHLING_DRAWN} as big so the two looks meet).
 *
 * <p>Each clip for its reason (the rule for every animal): {@code hatch} once, coming out; {@code sleep} while the eagles
 * roost and in the midday heat; {@code beg} when a parent lands at the nest and all the while one feeds it (2026-12-01:
 * bites torn off a hare its father brought, passed beak to beak by its mother); a brancher's {@code flap} in bouts by day
 * (its wings' exercise before its first flight); else {@code idle}. It never walks: it stays in its cup.
 */
public class MartialEagleChickEntity extends PathfinderMob implements GeoEntity, HasLife {
    public static final byte IDLE = 0, BEG = 1, SLEEP = 2, FLAP = 3, HATCH = 4;
    static final String[] DOING_CLIPS = {"idle", "beg", "sleep", "flap", "hatch"};
    /** Drawn at half its model's size, as the grown eagle. */
    public static final float MODEL_SCALE = 0.5F;
    /** The hatchling model drawn this many times bigger than the kit's size, so it meets the brancher at the swap (0.78 / 0.45 blocks tall). */
    public static final float HATCHLING_DRAWN = 0.78F / 0.45F;
    /** Its clips' blend (ticks). */
    public static final int BLEND = 6;
    /**
     * Which way it faces when it hatches (degrees): its own egg's lean then lies as the block egg's did (checked in the
     * film {@code tools/film/eagle_nest.film}).
     */
    public static final float HATCH_YAW = 0.0F;
    /** It begs this long when a parent lands (ticks), a parent nearer than this to it counting as landed (blocks). */
    static final int BEG_TICKS = 160;
    static final double PARENT_NEAR = 2.0;
    /** A brancher's wing exercise: a bout this long, and between bouts this long and up to as long again (ticks). */
    static final int FLAP_TICKS = 70, FLAP_REST = 600;
    /** It sleeps in the midday heat from 11:00 to 14:00 (time of day, 0 = 6:00), and while the eagles roost. */
    static final long NAP_FROM = 5000L, NAP_TO = 8000L;

    private static final EntityDataAccessor<Byte> DATA_DOING = SynchedEntityData.defineId(MartialEagleChickEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_DOING_ID = SynchedEntityData.defineId(MartialEagleChickEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_LIFE = AnimalLife.dataFor(MartialEagleChickEntity.class);

    private final AnimalLife life;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int doingSince, shownDoingId = -1;
    /** Where it hatched (the egg's cell, over its nest), for the shells it leaves; null once left or for a summoned one. */
    @Nullable
    private BlockPos hatchedAt;
    /** Its nest (the block under it when it hatched or was set down). */
    @Nullable
    BlockPos nest;
    private int begUntil, flapUntil, nextFlap = -1, parentsNear;

    public MartialEagleChickEntity(EntityType<? extends MartialEagleChickEntity> type, Level level) {
        super(type, level);
        life = new AnimalLife(this, DATA_LIFE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void registerGoals() {
        // (none: it stays in its cup; what it does is chosen in its tick)
    }

    @Override
    public AnimalLife life() {
        return life;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        AnimalLife.define(builder, DATA_LIFE);
        builder.define(DATA_DOING, IDLE);
        builder.define(DATA_DOING_ID, 0);
    }

    // --- what it does -------------------------------------------------------------------------------------------------

    public byte doing() {
        return entityData.get(DATA_DOING);
    }

    void setDoing(byte doing) {
        if (doing == doing() && doing != HATCH) {
            return;
        }
        doingSince = tickCount;
        entityData.set(DATA_DOING, doing);
        entityData.set(DATA_DOING_ID, entityData.get(DATA_DOING_ID) + 1);
    }

    /** Whether it is a brancher (its teen days: the brancher model and clips). */
    public boolean brancher() {
        return life.stage() != LifeStage.YOUNG;
    }

    /** It has just come out of its egg here ({@code egg}: the egg's cell): it plays its hatching first. */
    public void hatchHere(BlockPos egg) {
        hatchedAt = egg;
        nest = egg.below();
        setDoing(HATCH);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        if (nest == null) {
            BlockPos under = BlockPos.containing(getX(), getY() - 0.3, getZ());
            if (level().getBlockState(under).getBlock() instanceof EagleNestBlock) {
                nest = under;
            }
        }
        byte d = doing();
        int doingFor = tickCount - doingSince;
        if (d == HATCH) {
            if (doingFor < clips().ticks("hatch") + BLEND) {
                return;                                     // its hatching plays out
            }
            if (hatchedAt != null && level() instanceof ServerLevel server) {
                EagleEggBlock.leaveShells(server, hatchedAt);   // the shells it broke out of stay in the straw
                offShells(server);
            }
            hatchedAt = null;
            setDoing(IDLE);
            return;
        }
        if (hatchedAt != null && level() instanceof ServerLevel server) {
            EagleEggBlock.leaveShells(server, hatchedAt);       // (loaded after it was saved mid-hatching)
            offShells(server);
            hatchedAt = null;
        }
        if ((tickCount + getId()) % 10 == 0) {
            int parents = parentsNear();
            if (parents > parentsNear) {
                begUntil = tickCount + BEG_TICKS;           // a parent has landed: it begs
            }
            parentsNear = parents;
            if (beingFed()) {
                begUntil = Math.max(begUntil, tickCount + 20);   // fed: it begs for every bite
            }
        }
        long t = com.antcolonies.colony.Colony.dayTimeAt(level(), blockPosition()) % 24000L;
        boolean night = t >= EagleMind.ROOST_FROM || t < EagleMind.ROOST_TO;
        if (tickCount < begUntil) {
            setDoing(BEG);
        } else if (night || t >= NAP_FROM && t < NAP_TO) {
            setDoing(SLEEP);
        } else if (brancher() && exercising()) {
            setDoing(FLAP);
        } else {
            setDoing(IDLE);
        }
    }

    /**
     * Out of its shells' way (they lie across the cup's middle, on its west and east sides): over to the cup's free north
     * or south side, the one away from where its mother stands (her side of the middle, on her way in).
     */
    private void offShells(ServerLevel level) {
        if (nest == null) {
            return;
        }
        NestLane.Lane lane = EagleMind.lane(level, nest);
        double side = lane != null && lane.wayZ() > 0.1 ? -1.0 : 1.0;
        moveTo(nest.getX() + 0.5, getY(), nest.getZ() + 0.5 + side * SHELLS_ASIDE, getYRot(), getXRot());
    }

    /** How far to the side of the cup's middle it sits once its shells are down (blocks). */
    static final double SHELLS_ASIDE = 0.3;

    /** A brancher's bout of wing exercise: now and then by day, a few beats at a time. */
    private boolean exercising() {
        if (nextFlap < 0) {
            nextFlap = tickCount + random.nextInt(FLAP_REST);
        }
        if (tickCount >= nextFlap) {
            flapUntil = tickCount + FLAP_TICKS;
            nextFlap = flapUntil + FLAP_REST + random.nextInt(FLAP_REST);
        }
        return tickCount < flapUntil;
    }

    /** A parent beside it feeding it now. */
    private boolean beingFed() {
        AABB box = getBoundingBox().inflate(PARENT_NEAR, 1.5, PARENT_NEAR);
        return !level().getEntitiesOfClass(MartialEagleEntity.class, box, eagle -> eagle.isAlive()
                && eagle.doing() == MartialEagleEntity.FEED_CHICK && (nest == null || nest.equals(eagle.nest))).isEmpty();
    }

    /** Bites it has been fed (tests). */
    private int bites;

    public int bitesForTests() {
        return bites;
    }

    /** A bite passed to it from its parent's beak: swallowed. */
    void morsel() {
        bites++;
        playSound(SoundEvents.GENERIC_EAT, 0.35F, 1.6F);
    }

    /** Grown eagles of its nest standing beside it (its parents, landed). */
    private int parentsNear() {
        AABB box = getBoundingBox().inflate(PARENT_NEAR, 1.5, PARENT_NEAR);
        return level().getEntitiesOfClass(MartialEagleEntity.class, box, eagle -> eagle.isAlive() && !eagle.airborne()
                && (nest == null || nest.equals(eagle.nest))).size();
    }

    /** Grown: it fledges (the kit's clock, {@link AnimalLife#tick}, says when). */
    @Override
    public void grew() {
        if (life.stage().grown() && level() instanceof ServerLevel server) {
            MartialEagleEntity.fledge(server, this);
        }
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        life.setUp(true, level.getRandom());
        setPersistenceRequired();
        return out;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return doing() == BEG ? SoundEvents.PARROT_AMBIENT : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 40;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PARROT_DEATH;
    }

    /** A thin high cheep, higher still while small. */
    @Override
    public float getVoicePitch() {
        return (brancher() ? 1.5F : 1.8F) + (random.nextFloat() - 0.5F) * 0.1F;
    }

    // --- saving -------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        life.save(tag);
        if (nest != null) {
            tag.put("Nest", NbtUtils.writeBlockPos(nest));
        }
        if (hatchedAt != null) {
            tag.put("HatchedAt", NbtUtils.writeBlockPos(hatchedAt));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life.load(tag);
        nest = NbtUtils.readBlockPos(tag, "Nest").orElse(null);
        hatchedAt = NbtUtils.readBlockPos(tag, "HatchedAt").orElse(null);   // (saved mid-hatching: its shells on its next tick)
        life.apply();
    }

    /** What it is about, for tests' messages. */
    public String about() {
        return "chick " + getId() + " " + life.stage() + " age " + life.age() + ", doing " + DOING_CLIPS[Mth.clamp(doing(), 0, DOING_CLIPS.length - 1)]
                + ", at " + String.format("%.2f %.2f %.2f", getX(), getY(), getZ()) + ", nest " + nest;
    }

    // --- clips --------------------------------------------------------------------------------------------------------

    /** Its clips as its clip file says them (the hatchling's: the brancher's are the same less {@code hatch}). */
    static Clips clips() {
        return Clips.of(MartialEagleChickEntity.class, SavannaMod.MODID, "martial_eagle_hatchling");
    }

    private static final java.util.Map<String, RawAnimation> FILM_CLIPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final RawAnimation HATCH_CLIP = RawAnimation.begin().thenPlayAndHold("hatch");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new SteadyController<>(this, "body", BLEND, this::animate));
    }

    private PlayState animate(AnimationState<MartialEagleChickEntity> state) {
        AnimationController<MartialEagleChickEntity> player = state.getController();
        Component film = getCustomName();
        if (film != null && film.getString().startsWith("film:")) {
            return state.setAndContinue(FILM_CLIPS.computeIfAbsent(film.getString().substring(5), c -> RawAnimation.begin().thenLoop(c)));
        }
        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d == HATCH) {
                player.forceAnimationReset();
            }
        }
        if (d == HATCH && !brancher()) {
            return state.setAndContinue(HATCH_CLIP);
        }
        if (d < 0 || d >= DOING_CLIPS.length || d == HATCH) {
            d = IDLE;
        }
        return state.setAndContinue(clips().anim(DOING_CLIPS[d]));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Where it stands: the middle of its cup (its nest's floor). */
    static Vec3 cup(BlockPos nest, net.minecraft.world.level.block.state.BlockState state) {
        return new Vec3(nest.getX() + 0.5, nest.getY() + EagleNestBlock.floor(state), nest.getZ() + 0.5);
    }

    /** Sets a chick down in this nest at this age (ticks since it hatched): new land's nests, tests. */
    public static MartialEagleChickEntity setDown(ServerLevelAccessor level, BlockPos nest, int age, net.minecraft.util.RandomSource random) {
        MartialEagleChickEntity chick = SavannaEntities.MARTIAL_EAGLE_CHICK.get().create(level.getLevel());
        if (chick == null) {
            return null;
        }
        Vec3 at = cup(nest, level.getBlockState(nest));
        chick.moveTo(at.x, at.y, at.z, random.nextFloat() * 360.0F, 0.0F);
        chick.finalizeSpawn(level, level.getCurrentDifficultyAt(nest), MobSpawnType.CHUNK_GENERATION, null);
        chick.life.setAge(age);
        chick.nest = nest;
        level.addFreshEntity(chick);
        return chick;
    }
}
