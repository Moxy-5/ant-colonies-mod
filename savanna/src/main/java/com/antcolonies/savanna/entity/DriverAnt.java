package com.antcolonies.savanna.entity;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.body.BodySizes;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.goal.AntWanderGoal;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.entity.goal.ScurryOffGoal;
import com.antcolonies.savanna.species.InsectSizes;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * What every driver ant shares, worker or queen: her species, a length of her own kept for life, and dying by her own
 * clip. She belongs to no colony yet, fights nobody and is nobody's foe (the shared rule: an insect of another species
 * is a foe only when it is listed as one or has a colony, {@code Fights.isFoe}).
 */
public abstract class DriverAnt extends AbstractAntEntity {
    private static final String LENGTH_TAG = "BodyLength";
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    /** After the death clip she lies this much longer (ticks), then she is gone. My pick. */
    private static final int LIES_DEAD = 40;

    /** Her length in mm; 0 until her first tick (no initializer: the attributes are set up before the fields). */
    private float lengthMm;
    /** Ticks since she died. */
    private int dying;

    /** Runs from what hurt her; set as her goals are signed up, before the fields (no initializer). */
    private ScurryOffGoal scurry;

    protected DriverAnt(EntityType<? extends DriverAnt> type, Level level) {
        super(type, level);
    }

    /** Her goals while she has no colony: she runs off hurt this many times faster, and strolls ({@code every} and {@code far}: {@link AntWanderGoal}). */
    protected void walkAbout(double runs, int every, int far) {
        scurry = new ScurryOffGoal(this, runs);
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, scurry);
        this.goalSelector.addGoal(6, new AntWanderGoal(this, 1.0, every, far, () -> true));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && scurry != null) {
            scurry.hurt(source);
        }
        return hurt;
    }

    /** Health, jaws, and the pace on flat ground in blocks a second ({@link #speedFor}). */
    public static AttributeSupplier.Builder createAttributes(double health, double damage, double blocksASecond) {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.MOVEMENT_SPEED, speedFor(blocksASecond))
                .add(Attributes.ATTACK_DAMAGE, damage);
    }

    /**
     * The speed attribute that walks this fast on flat ground. The game pushes a walking mob by the attribute times
     * itself times 0.98 each tick and keeps 0.546 of its motion, so the pace goes with the square: half the attribute is
     * a quarter of the pace. Under about 0.075 it is worse still, as the game drops any motion under 0.003 a tick, and
     * the walker then takes the ant for stuck (a queen at 0.032 made 0.02 blocks a second, 2026-12-23).
     */
    static double speedFor(double blocksASecond) {
        return Math.sqrt(blocksASecond / 20.0 * (1.0 - 0.546) / 0.98);
    }

    /** A new ant's length (mm). */
    protected abstract float rollLength();

    /** The most her body turns in a tick (degrees): the heavier, the slower. */
    protected abstract float quickestTurn();

    /**
     * Walking, an insect's body faces the way it goes from one tick to the next, so at a corner a soldier snapped round 58
     * degrees in two ticks. Hers comes round after her feet have set off, so she goes a little sideways for that moment.
     * Only how she is drawn: her way and her legs' route are the same.
     */
    @Override
    protected BodyRotationControl createBodyControl() {
        BodyRotationControl turn = super.createBodyControl();
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                float was = yBodyRot;
                turn.clientTick();
                yBodyRot = was + Mth.clamp(Mth.wrapDegrees(yBodyRot - was), -quickestTurn(), quickestTurn());
            }
        };
    }

    @Override
    public ResourceLocation species() {
        return SavannaSpecies.DORYLUS;
    }

    /** No body to carry off yet: the dead of a species come with its colony. */
    @Override
    protected boolean leavesBody() {
        return false;
    }

    public float getLengthMm() {
        return lengthMm;
    }

    /** Sets her length (mm), and with it her drawn size, her box and her stride. */
    public void setLengthMm(float length) {
        lengthMm = length;
        applyBodySize();
    }

    @Override
    protected float ownSize() {
        return lengthMm <= 0.0F ? 1.0F
                : lengthMm * InsectSizes.BLOCKS_PER_MM / (BodySizes.modelLength(getType()) * BodySizes.of(getType()));
    }

    @Override
    public void tick() {
        super.tick();
        if (lengthMm <= 0.0F && !level().isClientSide && !isRemoved()) {
            setLengthMm(rollLength());
        }
    }

    /**
     * Her death clip lays her down by itself, so Minecraft's own count of dead ticks stays at 0: from it the drawing
     * would tip her over a second time.
     */
    @Override
    protected void tickDeath() {
        dying++;
        if (level() instanceof ServerLevel server && !isRemoved() && dying >= deathTicks() + LIES_DEAD) {
            if (getBbWidth() > 0.3F) { // (one puff for a queen: the game's own cloud of twenty, or any puff at all, hides a worker)
                server.sendParticles(ParticleTypes.POOF, getX(), getY() + getBbHeight() / 2.0, getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            }
            remove(Entity.RemovalReason.KILLED);
        }
    }

    private int deathTicks() {
        return Clips.of(SavannaMod.class, SavannaMod.MODID, BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath()).ticks("death");
    }

    @Override
    @Nullable
    protected RawAnimation specialAnimation() {
        return isDeadOrDying() ? DEATH : null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat(LENGTH_TAG, lengthMm);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(LENGTH_TAG)) {
            setLengthMm(tag.getFloat(LENGTH_TAG));
        }
    }
}
