package com.antcolonies.savanna.animal;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Gemsbok / Southern Oryx (<i>Oryx gazella</i>): three variants (Bull, Cow, Calf) sharing a 31-bone rig and
 * 14 GeckoLib clips. Adults graze, drink near water, rest or sleep during calm periods, and defend themselves
 * and nearby calves with horn charges and goring strikes when provoked; calves flee when hurt.
 */
public class GemsbokEntity extends PathfinderMob implements GeoEntity {
    public static final float MODEL_SCALE = 1.0F;
    public static final int BLEND = 5;
    private static final double DRAW_DISTANCE = 96.0;
    private static final int WALK_HOLD = 3;
    /** Kept while a player is within this many blocks; past it, it may be removed. */
    public static final double KEEP_NEAR = 96.0;
    /** Gemsbok within this many blocks of each other are one herd. */
    public static final double HERD_REACH = 24.0;
    /** The herd's leader: a bull before a cow, then the lower id, so every member picks the same one. */
    private static final java.util.Comparator<GemsbokEntity> LEADS = java.util.Comparator
            .comparing((GemsbokEntity g) -> g.look() != Look.BULL).thenComparing(Entity::getUUID);

    /** Synced activity states driving the non-locomotion GeckoLib clips. */
    public static final byte CALM = 0, GRAZE = 1, DRINK = 2, REST_START = 3, REST_LOOP = 4,
            SLEEP_LOOP = 5, REST_END = 6, HORN_THREAT = 7, HORN_GORE = 8;

    public enum Look {
        BULL("gemsbok", 1.15F, 1.95F, 1.82F, 28.0),
        COW("gemsbok_female", 1.08F, 1.88F, 1.75F, 24.0),
        CALF("gemsbok_baby", 0.72F, 1.22F, 1.15F, 14.0);

        public final String model;
        public final float width, height, eyeHeight;
        public final double maxHealth;

        Look(String model, float width, float height, float eyeHeight, double maxHealth) {
            this.model = model;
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

    private static final EntityDataAccessor<Byte> DATA_LOOK =
            SynchedEntityData.defineId(GemsbokEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_DOING =
            SynchedEntityData.defineId(GemsbokEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_DOING_ID =
            SynchedEntityData.defineId(GemsbokEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int movedTick = -100;
    private double stride;
    private int doingTicks;
    private int goreTimer;
    private int shownDoingId = -1;
    @Nullable
    private GemsbokEntity leader;
    private int leaderCheck;

    private static final Map<String, RawAnimation> FILM_CLIPS = new ConcurrentHashMap<>();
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

    public GemsbokEntity(EntityType<? extends GemsbokEntity> type, Level level) {
        super(type, level);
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

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, (byte) Look.BULL.ordinal());
        builder.define(DATA_DOING, CALM);
        builder.define(DATA_DOING_ID, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CalfPanicGoal(this, 1.6));
        goalSelector.addGoal(2, new HornAttackGoal(this, 1.55));
        goalSelector.addGoal(3, new FollowHerdGoal(this));
        goalSelector.addGoal(4, new CalmActivityGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85) {
            @Override
            public boolean canUse() {
                return !isResting() && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F) {
            @Override
            public boolean canUse() {
                return !isSleeping() && super.canUse();
            }
        });
        goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !isResting() && super.canUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !isCalf() && super.canUse();
            }
        }.setAlertOthers(GemsbokEntity.class));
    }

    public Look look() {
        return Look.byIndex(entityData.get(DATA_LOOK));
    }

    public void setLook(Look look) {
        entityData.set(DATA_LOOK, (byte) look.ordinal());
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(look.maxHealth);
            if (getHealth() > look.maxHealth) {
                setHealth((float) look.maxHealth);
            }
        }
        refreshDimensions();
    }

    /**
     * The herd's leader: the grown gemsbok that leads among those within {@link #HERD_REACH} (itself, if it is that
     * one), or none for a calf with no grown one near. Looked for again every two seconds. The others keep near it and
     * graze or lie down when it does.
     */
    @Nullable
    public GemsbokEntity leader() {
        if (level().isClientSide) {
            return null;
        }
        if (tickCount >= leaderCheck || leader != null && !leader.isAlive()) {
            leaderCheck = tickCount + 40;
            GemsbokEntity best = isCalf() ? null : this;
            for (GemsbokEntity other : level().getEntitiesOfClass(GemsbokEntity.class, getBoundingBox().inflate(HERD_REACH),
                    o -> o != this && o.isAlive() && !o.isCalf())) {
                if (best == null || LEADS.compare(other, best) < 0) {
                    best = other;
                }
            }
            leader = best;
        }
        return leader;
    }

    public boolean isCalf() {
        return look() == Look.CALF;
    }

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

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_LOOK.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        Look l = look();
        return EntityDimensions.scalable(l.width, l.height).withEyeHeight(l.eyeHeight);
    }

    @Override
    public void tick() {
        super.tick();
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
        if (goreTimer > 0) {
            goreTimer--;
            if (goreTimer == 0 && doing() == HORN_GORE) {
                setDoing(CALM);
            }
        }
        byte d = doing();
        if (d == REST_START && doingTicks >= 33) {
            setDoing(level().isNight() ? SLEEP_LOOP : REST_LOOP);
        } else if (d == REST_END && doingTicks >= 33) {
            setDoing(CALM);
        } else if (moved > 0.02 && !isResting() && d != CALM && d != HORN_GORE) {
            setDoing(CALM);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isResting()) {
            setDoing(CALM);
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

    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= 20 + BLEND + 20 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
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
        return !isResting() && super.isPushable();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        // A calf only comes beside a grown gemsbok: the first of a group is always grown, so no calf stands alone.
        boolean grownNear = !level.getEntitiesOfClass(GemsbokEntity.class, getBoundingBox().inflate(16.0),
                other -> other != this && !other.isCalf()).isEmpty();
        float roll = random.nextFloat();
        Look picked = grownNear && roll < 0.20F ? Look.CALF : (roll < 0.60F ? Look.COW : Look.BULL);
        setLook(picked);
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
        tag.putByte("Variant", (byte) look().ordinal());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Variant")) {
            setLook(Look.byIndex(tag.getByte("Variant")));
        }
    }

    // --- sounds -------------------------------------------------------------------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return isCalf() && !isSleeping() ? SoundEvents.GOAT_AMBIENT : null;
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
        controllers.add(new AnimationController<>(this, "body", BLEND, this::animate));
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
            return state.setAndContinue(DEATH_ANIM);
        }

        byte d = doing();
        int id = entityData.get(DATA_DOING_ID);
        if (id != shownDoingId) {
            shownDoingId = id;
            if (d != CALM) {
                controller.forceAnimationReset();
            }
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
            if (getTarget() != null && !isCalf() && stride > 0.18) {
                controller.setAnimationSpeed(Mth.clamp(stride / 0.28, 0.85, 1.5));
                return state.setAndContinue(HORN_CHARGE_ANIM);
            }
            if (stride > 0.24) {
                controller.setAnimationSpeed(Mth.clamp(stride / 0.30, 0.85, 1.6));
                return state.setAndContinue(GALLOP);
            }
            if (stride > 0.13) {
                controller.setAnimationSpeed(Mth.clamp(stride / 0.18, 0.85, 1.4));
                return state.setAndContinue(TROT);
            }
            controller.setAnimationSpeed(Mth.clamp(stride / 0.08, 0.7, 1.4));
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

    // --- AI goals -----------------------------------------------------------------------------------------------------

    private static final class CalfPanicGoal extends PanicGoal {
        private final GemsbokEntity gemsbok;

        CalfPanicGoal(GemsbokEntity gemsbok, double speed) {
            super(gemsbok, speed);
            this.gemsbok = gemsbok;
        }

        @Override
        public boolean canUse() {
            return gemsbok.isCalf() && super.canUse();
        }
    }

    private static final class HornAttackGoal extends MeleeAttackGoal {
        private final GemsbokEntity gemsbok;

        HornAttackGoal(GemsbokEntity gemsbok, double speed) {
            super(gemsbok, speed, true);
            this.gemsbok = gemsbok;
        }

        @Override
        public boolean canUse() {
            return !gemsbok.isCalf() && super.canUse();
        }

        @Override
        public void start() {
            if (gemsbok.isResting()) {
                gemsbok.setDoing(CALM);
            }
            super.start();
        }

        @Override
        public void tick() {
            LivingEntity target = gemsbok.getTarget();
            if (target != null && gemsbok.distanceToSqr(target) > 36.0 && !gemsbok.walking()) {
                gemsbok.setDoing(HORN_THREAT);
            }
            super.tick();
        }
    }

    /**
     * Keeping with the herd: a gemsbok that has strayed from its leader (10 blocks, a calf 5) walks back to it, trotting
     * when it is far behind, and stops once it is close again (5 blocks, a calf 3). Not while it lies or fights.
     */
    private static final class FollowHerdGoal extends Goal {
        private final GemsbokEntity gemsbok;
        private GemsbokEntity lead;
        private int repath;

        FollowHerdGoal(GemsbokEntity gemsbok) {
            this.gemsbok = gemsbok;
            setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (gemsbok.isResting() || gemsbok.getTarget() != null) {
                return false;
            }
            GemsbokEntity found = gemsbok.leader();
            double far = gemsbok.isCalf() ? 5.0 : 10.0;
            if (found == null || found == gemsbok || gemsbok.distanceToSqr(found) < far * far) {
                return false;
            }
            lead = found;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            double near = gemsbok.isCalf() ? 3.0 : 5.0;
            return lead != null && lead.isAlive() && gemsbok.getTarget() == null && !gemsbok.isResting()
                    && gemsbok.distanceToSqr(lead) > near * near && gemsbok.distanceToSqr(lead) < 64.0 * 64.0;
        }

        @Override
        public void start() {
            gemsbok.setDoing(CALM);
            repath = 0;
        }

        @Override
        public void tick() {
            if (--repath <= 0) {
                repath = 10;
                gemsbok.getNavigation().moveTo(lead, gemsbok.distanceToSqr(lead) > 18.0 * 18.0 ? 1.3 : 0.9);
            }
        }

        @Override
        public void stop() {
            gemsbok.getNavigation().stop();
            lead = null;
        }
    }

    private static final class CalmActivityGoal extends Goal {
        private final GemsbokEntity gemsbok;
        private int timer;
        private int cooldown = 100;

        CalmActivityGoal(GemsbokEntity gemsbok) {
            this.gemsbok = gemsbok;
        }

        @Override
        public boolean canUse() {
            if (gemsbok.getTarget() != null || gemsbok.getLastHurtByMob() != null || gemsbok.isInWater()) {
                return false;
            }
            if (cooldown > 0) {
                cooldown--;
                return false;
            }
            return gemsbok.getNavigation().isDone() && gemsbok.getRandom().nextInt(30) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return timer > 0 && gemsbok.getTarget() == null && gemsbok.getLastHurtByMob() == null && !gemsbok.isInWater();
        }

        @Override
        public void start() {
            gemsbok.getNavigation().stop();
            GemsbokEntity lead = gemsbok.leader();
            if (nearWater()) {
                gemsbok.setDoing(DRINK);
                timer = 70 + gemsbok.getRandom().nextInt(60);
            } else if (lead != null && lead != gemsbok && lead.isResting()) {
                gemsbok.setDoing(REST_START); // the herd lies down with its leader
                timer = 160 + gemsbok.getRandom().nextInt(160);
            } else if (lead != null && lead != gemsbok && lead.doing() == GRAZE) {
                gemsbok.setDoing(GRAZE); // and grazes when it grazes
                timer = 80 + gemsbok.getRandom().nextInt(100);
            } else if (gemsbok.level().isNight() || gemsbok.getRandom().nextFloat() < 0.25F) {
                gemsbok.setDoing(REST_START);
                timer = 160 + gemsbok.getRandom().nextInt(160);
            } else {
                gemsbok.setDoing(GRAZE);
                timer = 80 + gemsbok.getRandom().nextInt(100);
            }
        }

        @Override
        public void tick() {
            timer--;
        }

        @Override
        public void stop() {
            if (gemsbok.doing() == REST_LOOP || gemsbok.doing() == SLEEP_LOOP) {
                gemsbok.setDoing(REST_END);
            } else if (gemsbok.doing() == GRAZE || gemsbok.doing() == DRINK || gemsbok.doing() == REST_START) {
                gemsbok.setDoing(CALM);
            }
            cooldown = 160 + gemsbok.getRandom().nextInt(200);
        }

        private boolean nearWater() {
            BlockPos origin = gemsbok.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 0, 2))) {
                if (gemsbok.level().getFluidState(p).is(FluidTags.WATER)) {
                    return true;
                }
            }
            return false;
        }
    }
}
