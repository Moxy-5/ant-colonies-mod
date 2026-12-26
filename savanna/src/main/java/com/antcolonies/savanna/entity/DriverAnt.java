package com.antcolonies.savanna.entity;

import com.antcolonies.debug.FilmFacts;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.body.BodySizes;
import com.antcolonies.entity.body.Clips;
import com.antcolonies.entity.goal.AntWanderGoal;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.entity.goal.FeelerGoal;
import com.antcolonies.savanna.entity.goal.ScurryOffGoal;
import com.antcolonies.savanna.species.InsectSizes;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * What every driver ant shares, worker or queen: her species, a length of her own kept for life, and dying by her own
 * clip. She fights nobody yet; with no nest she catches crickets ({@code driver/hunt/CatchGoal}). (The shared rule: an insect of another species is a foe only when it is listed as one or
 * has a colony, {@code Fights.isFoe}.)
 */
public abstract class DriverAnt extends AbstractAntEntity implements FilmFacts {
    private static final String LENGTH_TAG = "BodyLength";
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    /** After the death clip she lies this much longer (ticks), then she is gone. My pick. */
    private static final int LIES_DEAD = 40;

    /** The clip her whole body plays now, and one only her head and feelers play over her walk ("": none). */
    private static final EntityDataAccessor<String> DATA_CLIP = SynchedEntityData.defineId(DriverAnt.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_HEAD_CLIP = SynchedEntityData.defineId(DriverAnt.class, EntityDataSerializers.STRING);
    /** The blend into a clip (ticks), before it runs. */
    private static final int BLEND = 3;
    /** Two that meet in a tunnel with nobody else near stop this long for their feelers (ticks; my pick). */
    private static final int STOPS_TO_GREET = 10;
    /** Out in the open she feels for one that comes toward her this far (blocks between the two bodies). */
    private static final double FEELS = 0.12;
    private static final int KNOWN = 100;

    /** She shrinks from a blow so long at most, and not from another so soon after: from those she runs (ticks; my picks). */
    private static final int FLINCHES = 14, FLINCHES_AGAIN = 100;

    private int clipLeft, headClipLeft;
    private int flinchedAt = -FLINCHES_AGAIN;
    /** Whom she greeted last in the open, and when (her age in ticks). */
    private int knows = -1, knownAt;

    /** Her length in mm; 0 until her first tick (no initializer: the attributes are set up before the fields). */
    private float lengthMm;
    /** Ticks since she died. */
    private int dying;

    /** Runs from what hurt her; set as her goals are signed up, before the fields (no initializer). */
    private ScurryOffGoal scurry;
    private FeelerGoal feelers;

    protected DriverAnt(EntityType<? extends DriverAnt> type, Level level) {
        super(type, level);
    }

    /** The places of the last two goals; a colony ant's own come before them. */
    protected static final int FEELERS = 9, STROLL = 10;

    /** Her goals with or without a colony: she runs off hurt this many times faster, and strolls ({@code every} and {@code far}: {@link AntWanderGoal}). */
    protected void walkAbout(double runs, int every, int far) {
        scurry = new ScurryOffGoal(this, runs) {
            @Override
            public boolean canUse() {
                return !isActing() && runsWhenHurt() && super.canUse(); // (she flinches first)
            }
        };
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, scurry);
        feelers = new FeelerGoal(this);
        this.goalSelector.addGoal(FEELERS, feelers);
        this.goalSelector.addGoal(STROLL, new AntWanderGoal(this, 1.0, every, far, () -> !isActing() && strolls()));
    }

    /** Whether she strolls about when nothing else is to do. */
    protected boolean strolls() {
        return true;
    }

    /** Whether she runs off from what hurts her. */
    protected boolean runsWhenHurt() {
        return true;
    }

    /** How long this clip of hers is (ticks), 0 if she has none such. */
    public int clipTicks(String clip) {
        return clips().ticks(clip);
    }

    /** The clip her whole body plays now ("": none). */
    public String acts() {
        return entityData.get(DATA_CLIP);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && scurry != null) {
            scurry.hurt(source);
        }
        if (hurt && isAlive() && !level().isClientSide && tickCount - flinchedAt < FLINCHES_AGAIN) {
            if (tickCount - flinchedAt > FLINCHES) {
                stopActing(); // (blow upon blow, or fire: she runs)
            }
        } else if (hurt && isAlive() && !level().isClientSide && !isClimbing() && getNavigator().getTunnelPose() == null && !isInWater()) {
            Vec3 from = source.getSourcePosition();
            // (yaw 0 looks toward +z, and her left is then +x)
            double yaw = Math.toRadians(yBodyRot);
            boolean left = from != null && (from.x - getX()) * Math.cos(yaw) + (from.z - getZ()) * Math.sin(yaw) > 0;
            getNavigator().stop();
            flinchedAt = tickCount;
            act(left ? "flinch_l" : "flinch_r");
        }
        return hurt;
    }

    // --- clips she plays for a reason (docs/plans/driver-ants-game/clips.md) ---

    private Clips clips() {
        return Clips.of(SavannaMod.class, SavannaMod.MODID, BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath());
    }

    /** Server: plays a clip with her whole body, once. Whoever asks sees that she stands. How long it takes (ticks), 0 if she has none such. */
    public int act(String clip) {
        int ticks = clips().ticks(clip);
        if (ticks > 0) {
            clipLeft = ticks + BLEND;
            entityData.set(DATA_CLIP, clip);
        }
        return ticks > 0 ? clipLeft : 0;
    }

    public void stopActing() {
        clipLeft = 0;
        entityData.set(DATA_CLIP, "");
    }

    /** Whether her whole body plays such a clip now (both sides). */
    public boolean isActing() {
        return !entityData.get(DATA_CLIP).isEmpty();
    }

    /** What her head and feelers play over her walk now ("": nothing). */
    public String headActs() {
        return entityData.get(DATA_HEAD_CLIP);
    }

    /** For the camera's "until clip=groom_antenna_l" (never in a real game). */
    @Override
    public void filmFacts(Map<String, Object> out) {
        out.put("clip", entityData.get(DATA_CLIP));
        out.put("head", headActs());
    }

    private boolean greets(AbstractAntEntity other) {
        // (loaded, only a feeler goes out; who meets a loaded one smells after her food)
        String clip = hasFullMandibles() ? "pass_loaded" : other.hasFullMandibles() ? "pass_smell" : "greet_pass";
        int ticks = clips().ticks(clip);
        if (ticks == 0 || headClipLeft > 0) {
            return false;
        }
        headClipLeft = ticks + BLEND;
        entityData.set(DATA_HEAD_CLIP, clip);
        return true;
    }

    /** Her head high and feelers round what she carries, over the walk; an egg is held closer. */
    @Override
    @Nullable
    protected RawAnimation carryClip() {
        String clip = isCarryingEgg() && clips().has("egg_carry") ? "egg_carry" : "carry";
        return clips().has(clip) ? clips().anim(clip) : null;
    }

    /** In a tunnel: her left feeler touches the other one's as they pass. Another species' insect she only passes. */
    @Override
    public int greetInPassing(AbstractAntEntity other, boolean quiet) {
        return other instanceof DriverAnt && greets(other) && quiet ? STOPS_TO_GREET : 0;
    }

    /** In the open: one of her kind comes toward her, close by on her left, and neither stops. */
    private void feelForOthers() {
        if ((tickCount + getId()) % 3 != 0 || headClipLeft > 0 || !onGround() || getNavigator().isDone() || getNavigator().getTunnelPose() != null) {
            return;
        }
        double reach = FEELS + bodyLength();
        double yaw = Math.toRadians(yBodyRot);
        for (DriverAnt other : level().getEntitiesOfClass(DriverAnt.class, getBoundingBox().inflate(reach, 0.1, reach),
                o -> o != this && o.isAlive() && !o.getNavigator().isDone())) {
            double dx = other.getX() - getX(), dz = other.getZ() - getZ();
            double ahead = -dx * Math.sin(yaw) + dz * Math.cos(yaw), left = dx * Math.cos(yaw) + dz * Math.sin(yaw);
            double both = (bodyLength() + other.bodyLength()) / 2.0;
            if (ahead > 0.0 && ahead < both + FEELS && left > -0.05 && left < both + 0.05
                    && Mth.degreesDifferenceAbs(yBodyRot, other.yBodyRot) > 130.0F
                    && !(knows == other.getId() && tickCount - knownAt < KNOWN) && other.headClipLeft == 0) {
                if (greets(other)) { // (the other may be a queen, who has no such clip)
                    knows = other.getId();
                    knownAt = tickCount;
                    other.greets(this);
                    other.knows = getId();
                    other.knownAt = other.tickCount;
                }
                return;
            }
        }
    }

    @Override
    @Nullable
    protected RawAnimation headClip() {
        String clip = headActs();
        return clip.isEmpty() ? null : clips().anim(clip);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CLIP, "");
        builder.define(DATA_HEAD_CLIP, "");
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
        if (!level().isClientSide && isAlive()) {
            if (clipLeft > 0 && --clipLeft == 0) {
                stopActing();
            }
            if (headClipLeft > 0 && --headClipLeft == 0) {
                entityData.set(DATA_HEAD_CLIP, "");
            }
            if (feelers != null) {
                feelers.feel();
            }
            feelForOthers();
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
        return clips().ticks("death");
    }

    @Override
    @Nullable
    protected RawAnimation specialAnimation() {
        if (isDeadOrDying()) {
            return DEATH;
        }
        String clip = entityData.get(DATA_CLIP);
        return clip.isEmpty() ? null : clips().anim(clip);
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
