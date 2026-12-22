package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import org.joml.Vector3f;

import com.antcolonies.entity.body.BlockMoves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Picasso shield bug (<i>Sphaerocoris annulus</i>, 2026-12-03, {@code docs/plans/tarantula-and-prey-game.md}; Neon's
 * model, 8 clips and 8 coats, {@code docs/handoff/prey_batch1.md}). Fun first, inspired by the real painted sap-sucker;
 * every number my pick.
 * <p>
 * Out by day (7:00 to 18:00), at night still under a plant. It drinks sap from living plants ({@code sap_sip} 20 s), then
 * walks to another plant within 5 blocks, one by others of its kind first (real shield bugs gather on the same plants).
 * Anything within 1.5 blocks (a crouching player 0.8) makes it flatten its dome ({@code stink_hunker}) with a puff of stink
 * when it starts and each second after; touched, hit or kept near 5 s, it scuttles off. Each wears one of Neon's eight coats
 * ({@link #COATS}), picked when it is made by the coats' rarity.
 * <p>
 * Taken by the king baboon spider (its catch {@code spider_spit_bug}, the hunt plan's part D) it stinks at the beat
 * {@code stink}, is flung off onto its back, rights itself ({@code right_itself}) and scuttles off.
 */
public class PicassoShieldBugEntity extends PreyInsect {
    public static final byte SIP = 1, HUNKER = 2, RIGHT = 3;
    static final String[] CLIPS = {"idle", "sap_sip", "stink_hunker", "right_itself"};
    /** Neon's drawn scale (0.17 blocks long). */
    public static final float MODEL_SCALE = 0.125F;
    public static final BlockMoves MOVES = BlockMoves.of(PicassoShieldBugEntity.class, com.antcolonies.savanna.SavannaMod.MODID,
            "picasso_shield_bug");
    /**
     * Neon's eight coats (their texture names after {@code picasso_shield_bug}) and how many in 100 wear each (the card's
     * rarities: the four common 18 each, the two uncommon 10, the two rare 4).
     */
    public static final String[] COATS = {"", "_saffron", "_ivory", "_mint", "_turquoise", "_crimson", "_orchid", "_obsidian"};
    static final int[] COAT_WEIGHTS = {18, 18, 18, 18, 10, 10, 4, 4};
    /** Out from 7:00 to 18:00. */
    static final long OUT_FROM = 1000L, OUT_TO = 12000L;
    /** A sip of 20 s at a plant; a rest of 30 s after. */
    static final int FEED_TICKS = 400, FULL_TICKS = 600;
    /** A stink puff this often while hunkered (ticks), and its colour. */
    static final int PUFF_EVERY = 20;
    static final DustParticleOptions STINK = new DustParticleOptions(new Vector3f(0.70F, 0.76F, 0.30F), 0.5F);

    private static final EntityDataAccessor<Byte> DATA_COAT = SynchedEntityData.defineId(PicassoShieldBugEntity.class, EntityDataSerializers.BYTE);

    public PicassoShieldBugEntity(EntityType<? extends PicassoShieldBugEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COAT, (byte) 0);
    }

    /** Its coat (both sides): its place in {@link #COATS}. */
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
        int roll = level.getRandom().nextInt(100);
        for (int c = 0; c < COAT_WEIGHTS.length; c++) {
            roll -= COAT_WEIGHTS[c];
            if (roll < 0) {
                setCoat(c);
                break;
            }
        }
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
        setCoat(tag.getByte("Coat"));
    }

    @Override
    public String model() {
        return "picasso_shield_bug";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    protected BlockMoves moves() {
        return MOVES;
    }

    /** Its legs stand about 12 px out from its middle line (0.20 blocks across its legs). */
    @Override
    protected double feetOutPx() {
        return 12.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 20.0;
    }

    @Override
    protected boolean outNow() {
        return between(OUT_FROM, OUT_TO);
    }

    /** Living plants: green grass and ferns, flowers, saplings. */
    @Override
    protected boolean foodAt(BlockPos p, BlockState s) {
        return Grazing.edible(s) || s.is(BlockTags.SMALL_FLOWERS) || s.is(BlockTags.SAPLINGS);
    }

    @Override
    protected int foodReach() {
        return 5;
    }

    /** Others of its kind near enough to matter while it looks for a plant (looked up once a look). */
    private java.util.List<PicassoShieldBugEntity> mates = java.util.List.of();

    @Override
    @Nullable
    BlockPos foodNear() {
        mates = level().getEntitiesOfClass(PicassoShieldBugEntity.class, getBoundingBox().inflate(foodReach() + 2.0, 3.0, foodReach() + 2.0),
                b -> b != this && b.isAlive());
        try {
            return super.foodNear();
        } finally {
            mates = java.util.List.of();
        }
    }

    /** A plant with another of its kind within 2 blocks costs as if 3 blocks nearer (they gather). */
    @Override
    protected double spotCost(BlockPos p) {
        for (PicassoShieldBugEntity b : mates) {
            if (b.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) <= 4.0) {
                return -9.0;
            }
        }
        return 0.0;
    }

    @Override
    protected byte feedDoing() {
        return SIP;
    }

    @Override
    protected int feedTicks() {
        return FEED_TICKS;
    }

    @Override
    protected int fullTicks() {
        return FULL_TICKS;
    }

    /** A player 1.5 blocks (crouching 0.8), the spider 2, a big animal on the move 1.2. */
    @Override
    protected double dangerReach(Entity e) {
        if (e instanceof Player p) {
            return p.isCrouching() ? 0.8 : 1.5;
        }
        return e instanceof KingBaboonSpiderEntity ? 2.0 : 1.2;
    }

    @Override
    protected double touchReach() {
        return 0.6;
    }

    @Override
    protected byte hunkerDoing() {
        return HUNKER;
    }

    @Override
    protected int keptNearTicks() {
        return 100;
    }

    @Override
    protected int fleeFar() {
        return 4;
    }

    @Override
    protected void hunkerStarted(Entity danger) {
        puff();
    }

    @Override
    protected void hunkering(Entity danger) {
        if (doingFor() > 0 && doingFor() % PUFF_EVERY == 0) {
            puff();
        }
    }

    /** Touched or hit: one more puff as it goes. */
    @Override
    protected void touched(@Nullable Entity by) {
        puff();
    }

    /** Where it was spat out from (its hunter), so it runs from there once on its feet. */
    @Nullable
    private net.minecraft.world.phys.Vec3 spatFrom;

    /** Spat out alive, on its back: it rights itself first ({@code right_itself}), then runs. */
    @Override
    protected void letGo(net.minecraft.world.phys.Vec3 from) {
        spatFrom = from;
        halt();
        setDoing(RIGHT);
    }

    /** While it rights itself its mind waits. */
    @Override
    protected boolean busy() {
        return doing() == RIGHT;
    }

    /** On its feet again: it runs from its hunter. */
    @Override
    protected byte after(byte doing) {
        if (doing == RIGHT) {
            flee(spatFrom != null ? spatFrom : position());
            spatFrom = null;
        }
        return CALM;
    }

    /** In the spider's jaws: its stink at the beat (a puff, and its hiss). */
    @Override
    protected void duetBeat(String beat) {
        super.duetBeat(beat);
        if (beat.equals("stink")) {
            puff();
            puff();
            playSound(SoundEvents.SILVERFISH_AMBIENT, 0.4F, 1.6F);
        }
    }

    /** A puff of stink off its back. */
    private void puff() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(STINK, getX(), getY() + getBbHeight() * 0.8, getZ(), 4, 0.08, 0.04, 0.08, 0.0);
        }
    }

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
        return 1.9F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
