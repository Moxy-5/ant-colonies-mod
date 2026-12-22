package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The African sun beetle (<i>Pachnoda marginata</i>, a flower chafer; 2026-12-03, {@code
 * docs/plans/tarantula-and-prey-game.md}; Neon's model and 10 clips, {@code docs/handoff/prey_batch1.md}). Fun first,
 * inspired by the real golden-edged chafer of sunny days; every number my pick.
 * <p>
 * Out on sunny days (8:00 to 17:00, not in rain), still under a plant at night and in rain. It eats at flowers and at the
 * sap at the foot of a living acacia's trunk ({@code fruit_nibble} 15 s, facing the trunk), and goes to the next by air
 * when it is more than {@link #WALK_UP_TO} blocks off: its open-elytra takeoff ({@code buzz_takeoff}) on the ground, its
 * flight ({@code buzz_fly}, {@link #FLY_SPEED} blocks a second, {@link BeetleFlight}), and its landing ({@code buzz_land})
 * on the ground; nearer, it walks. Anything within 2.5 blocks (a crouching player 1.2) and it flies 8 to 12 blocks away;
 * in rain or at night it scuttles off instead. Its flight is the shared {@link PreyFlier}'s (2026-12-08, moved out of here
 * so the locust shares it).
 */
public class SunBeetleEntity extends PreyFlier {
    public static final byte NIBBLE = 1, TAKEOFF = 2, FLY = 3, LAND = 4;
    static final String[] CLIPS = {"idle", "fruit_nibble", "buzz_takeoff", "buzz_fly", "buzz_land"};
    /** Neon's drawn scale (0.23 blocks long). */
    public static final float MODEL_SCALE = 0.145F;
    public static final BlockMoves MOVES = BlockMoves.of(SunBeetleEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "sun_beetle");
    /** Out from 8:00 to 17:00 (and not in rain). */
    static final long OUT_FROM = 2000L, OUT_TO = 11000L;
    /** A meal of 15 s; a rest of 20 s after. */
    static final int FEED_TICKS = 300, FULL_TICKS = 400;
    /** Its flight's speed (blocks a second), and the farthest it walks to food (blocks). */
    static final double FLY_SPEED = 2.5, WALK_UP_TO = 4.0;
    /** Startled, it flies this far away (blocks), a little more each time by its place. */
    static final int AWAY_NEAR = 8, AWAY_FAR = 12;

    public SunBeetleEntity(EntityType<? extends SunBeetleEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    public String model() {
        return "sun_beetle";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    protected BlockMoves moves() {
        return MOVES;
    }

    /** Its legs stand about 12 px out from its middle line (0.23 blocks across its legs). */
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
        return 28.0;
    }

    /** After the takeoff its flight; after the landing, calm. */
    @Override
    protected byte after(byte doing) {
        return doing == TAKEOFF ? FLY : CALM;
    }

    @Override
    protected boolean outNow() {
        return between(OUT_FROM, OUT_TO) && !level().isRainingAt(blockPosition().above());
    }

    /** Whether it may fly now: by day and dry. */
    @Override
    protected boolean mayFly() {
        return outNow();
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

    /** Flowers, and the ground beside a living acacia's trunk (its sap). */
    @Override
    protected boolean foodAt(BlockPos p, BlockState s) {
        if (s.is(BlockTags.SMALL_FLOWERS)) {
            return true;
        }
        if (!s.canBeReplaced() && !s.isAir()) {
            return false;
        }
        return trunkBeside(p) != null;
    }

    /** A living acacia trunk beside this spot (north, south, east or west), or null. */
    @Nullable
    private BlockPos trunkBeside(BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos t = p.relative(d);
            if (com.antcolonies.savanna.block.AcaciaTrunkBlock.weepsSap(level().getBlockState(t))) {
                return t;
            }
        }
        return null;
    }

    /** At the sap it faces the trunk. */
    @Override
    @Nullable
    protected Vec3 faceAt(BlockPos spot) {
        BlockPos t = trunkBeside(spot);
        return t == null ? null : Vec3.atCenterOf(t);
    }

    @Override
    protected int foodReach() {
        return 16;
    }

    @Override
    protected byte feedDoing() {
        return NIBBLE;
    }

    @Override
    protected int feedTicks() {
        return FEED_TICKS;
    }

    @Override
    protected int fullTicks() {
        return FULL_TICKS;
    }

    /** A player 2.5 blocks (crouching 1.2), the spider 2.5, a big animal on the move 2. */
    @Override
    protected double dangerReach(Entity e) {
        if (e instanceof Player p) {
            return p.isCrouching() ? 1.2 : 2.5;
        }
        return e instanceof KingBaboonSpiderEntity ? 2.5 : 2.0;
    }

    @Override
    protected double touchReach() {
        return 0.5;
    }

    /** It has no hunker: by day it flies off, else it scuttles (its idle, never played as a stand). */
    @Override
    protected byte hunkerDoing() {
        return CALM;
    }

    @Override
    protected int keptNearTicks() {
        return 1;
    }

    @Override
    protected int fleeFar() {
        return 4;
    }

    /** By day and dry it flies off from what came near ({@link PreyFlier#flyAwayFrom}); at night, in rain or with no flight, it scuttles off. */
    @Override
    protected boolean startled(Entity danger) {
        if (!flyAwayFrom(danger.position())) {
            flee(danger.position());
        }
        return true;
    }

    /** In the spider's jaws: its wing case popped at the beat {@code wings}, its hind wing buzzing (the hunt plan's part E). */
    @Override
    protected void duetBeat(String beat) {
        super.duetBeat(beat);
        if (beat.equals("wings")) {
            playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 0.5F, 1.4F);
        }
    }

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return doing() == FLY ? SoundEvents.BEE_LOOP : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 20;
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
        return 1.6F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
