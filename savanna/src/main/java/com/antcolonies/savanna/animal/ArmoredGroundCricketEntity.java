package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import org.joml.Vector3f;

import com.antcolonies.entity.body.BlockMoves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The armored ground cricket (<i>Acanthoplus discoidalis</i>, 2026-12-03, {@code docs/plans/tarantula-and-prey-game.md};
 * Neon's model and 8 clips, {@code docs/handoff/prey_batch1.md}). Fun first, inspired by the real flightless, spiky-backed
 * katydid; every number my pick.
 * <p>
 * Out at dusk and night (17:00 to 7:00), still in cover by day: climbed up into a grown bush within 16 blocks with room,
 * hidden in its leaves (two to a bush, {@link com.antcolonies.savanna.block.bush.BushHides}; the user, 2026-12-09), else in
 * grass near it. It eats grass, green or dry, and dead bushes, and better
 * remains at a kill when there are any within its reach (real armored crickets crowd onto anything dead): {@code
 * graze_chomp} until full (8 bites of 2 s), a rest, then on. Anything coming within 2 blocks (a crouching player 1, a
 * moving big animal 1.5) makes it hunker in its spiked saddle snapping its mandibles ({@code threat_hunker}); touched or
 * hit it squirts yellow blood from its sides (the real one bleeds on purpose, a bitter defence) and nips a survival player
 * (half a heart), then scuttles off ({@code walk_fast}); kept near 4 s, it scuttles off too.
 */
public class ArmoredGroundCricketEntity extends PreyInsect implements SingingInsect {
    public static final byte GRAZE = 1, HUNKER = 2;
    static final String[] CLIPS = {"idle", "graze_chomp", "threat_hunker"};
    /** Neon's drawn scale (0.30 blocks long). */
    public static final float MODEL_SCALE = 0.160F;
    public static final BlockMoves MOVES = BlockMoves.of(ArmoredGroundCricketEntity.class, com.antcolonies.savanna.SavannaMod.MODID,
            "armored_ground_cricket");
    /** Out from 17:00 to 7:00. */
    static final long OUT_FROM = 11000L, OUT_TO = 1000L;
    /** A meal: 8 bites of 2 s; a rest of 30 s after. */
    static final int FEED_TICKS = 160, FULL_TICKS = 600;
    /** Its nip on a survival player (half a heart), and the yellow of its blood. */
    static final float NIP = 1.0F;
    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.86F, 0.78F, 0.22F), 0.45F);

    /** A male trills in bouts through the night when calm (2026-12-15: one of the thornveld's recorded voices, given to its insect), with rests between (ticks). */
    static final int BOUT_SHORTEST = 200, BOUT_LONGEST = 600, REST_SHORTEST = 300, REST_LONGEST = 900;
    private static final EntityDataAccessor<Boolean> DATA_TRILLS = SynchedEntityData.defineId(ArmoredGroundCricketEntity.class, EntityDataSerializers.BOOLEAN);
    /** Till when it trills or rests (its tick). */
    private int trillTurn;

    public ArmoredGroundCricketEntity(EntityType<? extends ArmoredGroundCricketEntity> type, Level level) {
        super(type, level);
        trillTurn = random.nextInt(REST_LONGEST);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRILLS, false);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean trills = singing();
        boolean may = life().isMale() && doing() == CALM && !onTheWay() && danger == null && free() && SongHours.crickets(dayTime()) > 0.02
                && !level().isRainingAt(blockPosition().above());
        if (trills ? !may || tickCount >= trillTurn : may && tickCount >= trillTurn) {
            entityData.set(DATA_TRILLS, !trills);
            trillTurn = tickCount + (trills ? Mth.nextInt(random, REST_SHORTEST, REST_LONGEST) : Mth.nextInt(random, BOUT_SHORTEST, BOUT_LONGEST));
        }
    }

    @Override
    public boolean singing() {
        return entityData.get(DATA_TRILLS) && isAlive();
    }

    @Override
    public SoundEvent song() {
        return com.antcolonies.savanna.registry.SavannaSounds.ARMORED_TRILL.get();
    }

    @Override
    public float songLoud() {
        return 0.35F;
    }

    @Override
    public double songHour(long dayTime) {
        return SongHours.crickets(dayTime);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 3.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, NIP).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    public String model() {
        return "armored_ground_cricket";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    protected BlockMoves moves() {
        return MOVES;
    }

    /** Its legs stand about 11 px out from its middle line (0.24 blocks across its legs). */
    @Override
    protected double feetOutPx() {
        return 11.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 24.0;
    }

    @Override
    protected boolean outNow() {
        return between(OUT_FROM, OUT_TO);
    }

    @Override
    protected boolean hidesInBushes() {
        return true;
    }

    /** Grass, green or dry, and dead bushes. */
    @Override
    protected boolean foodAt(BlockPos p, BlockState s) {
        return Grazing.edible(s) || s.is(Blocks.DEAD_BUSH) || s.getBlock() instanceof com.antcolonies.savanna.block.DryGrassBlock
                || s.getBlock() instanceof com.antcolonies.savanna.block.TallDryGrassBlock;
    }

    @Override
    protected int foodReach() {
        return 6;
    }

    /** Remains with something left on them within 8 blocks (a kill, a spider's bolus; none in water), nearest first. */
    @Override
    @Nullable
    protected Entity foodEntity() {
        RemainsEntity best = null;
        double bestD = 64.0;
        for (RemainsEntity r : level().getEntitiesOfClass(RemainsEntity.class, getBoundingBox().inflate(8.0, 2.0, 8.0), r -> r.bitesLeft() > 0 && !r.isInWater())) {
            double d = distanceToSqr(r);
            if (d < bestD) {
                bestD = d;
                best = r;
            }
        }
        return best;
    }

    @Override
    protected byte feedDoing() {
        return GRAZE;
    }

    @Override
    protected int feedTicks() {
        return FEED_TICKS;
    }

    @Override
    protected int fullTicks() {
        return FULL_TICKS;
    }

    /** A player 2 blocks (crouching 1), the spider 2, a big animal on the move 1.5. */
    @Override
    protected double dangerReach(Entity e) {
        if (e instanceof Player p) {
            return p.isCrouching() ? 1.0 : 2.0;
        }
        return e instanceof KingBaboonSpiderEntity ? 2.0 : 1.5;
    }

    @Override
    protected double touchReach() {
        return 0.8;
    }

    @Override
    protected byte hunkerDoing() {
        return HUNKER;
    }

    @Override
    protected int keptNearTicks() {
        return 80;
    }

    @Override
    protected int fleeFar() {
        return 5;
    }

    /** Its blood squirted from its sides, and a nip on a survival player within reach. */
    @Override
    protected void touched(@Nullable Entity by) {
        if (level() instanceof ServerLevel server) {
            double up = getBbHeight() * 0.6;
            for (int side = -1; side <= 1; side += 2) {
                float yaw = getYRot() * Mth.DEG_TO_RAD;
                double sx = Mth.cos(yaw) * side * 0.6, sz = Mth.sin(yaw) * side * 0.6;
                server.sendParticles(BLOOD, getX(), getY() + up, getZ(), 0, sx, 0.35, sz, 0.25);
                server.sendParticles(BLOOD, getX() + sx * 0.1, getY() + up, getZ() + sz * 0.1, 3, 0.03, 0.03, 0.03, 0.0);
            }
        }
        if (by instanceof Player p && !p.isCreative() && !p.isSpectator() && distanceTo(p) - p.getBbWidth() / 2 <= touchReach() + 0.4) {
            p.hurt(damageSources().mobAttack(this), NIP);
        }
    }

    // --- driver ants (my picks): its bitter blood ----------------------------------------------------------------------

    /** It has blood for so many squirts, one every so often (ticks), and all of it again after so long. */
    private static final int SQUIRTS = 3, SQUIRTS_EVERY = 70, BLED = 6000;
    /** Its hind legs, which its blood does not reach. */
    private static final int HIND = 4;
    private int squirted, nextSquirt, lastSquirt;

    @Override
    public com.antcolonies.savanna.driver.hunt.PreyBug preyBug() {
        return com.antcolonies.savanna.driver.hunt.PreyBug.ARMORED_GROUND_CRICKET;
    }

    /** Low in its spiked saddle, snapping. */
    @Override
    protected byte struggleDoing() {
        return HUNKER;
    }

    @Override
    protected void gripStarts() {
        super.gripStarts();
        nextSquirt = tickCount + 30;                     // (first they get hold of it)
        if (tickCount - lastSquirt > BLED) {
            squirted = 0;
        }
    }

    /** It squirts, and whoever has it by a front or middle leg lets go and wipes herself. */
    @Override
    public void inJaws(com.antcolonies.savanna.driver.hunt.Jaws jaws) {
        if (squirted >= SQUIRTS || tickCount < nextSquirt) {
            return;
        }
        boolean any = false;
        for (int leg = 0; leg < HIND; leg++) {
            any |= jaws.has(leg);
        }
        if (!any) {
            return;
        }
        squirted++;
        lastSquirt = tickCount;
        nextSquirt = tickCount + SQUIRTS_EVERY;
        touched(null);
        for (int leg = 0; leg < HIND; leg++) {
            if (jaws.has(leg)) {
                jaws.throwOff(leg, random.nextBoolean() ? "clean_l" : "clean_r");
            }
        }
    }

    public int squirtsForTests() {
        return squirted;
    }

    /** Bitten in the spider's catch: its yellow blood squirted from its sides at the clips' beat (its real defence). */
    @Override
    protected void duetBeat(String beat) {
        super.duetBeat(beat);
        if (beat.equals("squirt")) {
            touched(null);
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
        return 0.3F;
    }

    @Override
    public float getVoicePitch() {
        return 1.5F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
