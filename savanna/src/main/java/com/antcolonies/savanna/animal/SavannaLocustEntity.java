package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
 * The savanna locust (<i>Locusta</i> / <i>Schistocerca</i>, its green solitary kind; 2026-12-08, {@code
 * docs/plans/prey-batch-2-game.md} step 1; Neon's model and 9 clips, {@code docs/handoff/savanna_locust.md}). Fun first,
 * inspired by the real grasshoppers of the open grass; every number my pick.
 * <p>
 * Out by day (7:00 to 18:00, dry) grazing green grass ({@code graze_chomp} 10 s at a plant, then a rest), still in the grass
 * at night and in rain. Its escape, the leap, at any hour: anything within its reach (a player 3 blocks, crouching 1.5; the
 * spider or a big animal on the move 2.5), a hit, and it crouches ({@code jump_charge}), kicks off ({@code jump_launch},
 * carried along its flight from its first tick), flies ({@code flutter_fly}, {@link #FLY_SPEED} blocks a second), glides the
 * descent ({@code swarm_glide}) and lands ({@code jump_land}) {@link #AWAY_NEAR} to {@link #AWAY_FAR} blocks off; followed, it
 * leaps again. Food more than {@link #WALK_UP_TO} blocks off it flies to. It has no block moves: over a step it leaps (the
 * shared {@link PreyFlier}).
 */
public class SavannaLocustEntity extends PreyFlier {
    public static final byte GRAZE = 1, CHARGE = 2, LAUNCH = 3, FLY = 4, GLIDE = 5, LAND = 6, STRUGGLE = 7, KICK = 8;
    static final String[] CLIPS = {"idle", "graze_chomp", "jump_charge", "jump_launch", "flutter_fly", "swarm_glide", "jump_land", "struggle", "kick"};
    /** Neon's drawn scale (0.30 blocks long). */
    public static final float MODEL_SCALE = 0.145F;
    /** Out from 7:00 to 18:00 (and not in rain). */
    static final long OUT_FROM = 1000L, OUT_TO = 12000L;
    /** A meal: 5 chews of 2 s at a plant; a rest of 20 s after. */
    static final int FEED_TICKS = 200, FULL_TICKS = 400;
    /** Its flight's speed (blocks a second), and the farthest it walks to food (blocks; its walk is slow, 0.08 a second). */
    static final double FLY_SPEED = 3.5, WALK_UP_TO = 2.0;
    /** Startled, it leaps this far away (blocks). */
    static final int AWAY_NEAR = 6, AWAY_FAR = 12;

    public SavannaLocustEntity(EntityType<? extends SavannaLocustEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    public String model() {
        return "savanna_locust";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    /** None (its card): it leaps over a step. */
    @Override
    @Nullable
    protected BlockMoves moves() {
        return null;
    }

    /** Its feet stand about 7 px out from its middle line (its long hind legs further). */
    @Override
    protected double feetOutPx() {
        return 7.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 28.0;
    }

    /** The crouch leads into the kick-off, the kick-off into its flight; after the landing, calm. */
    @Override
    protected byte after(byte doing) {
        return doing == CHARGE ? LAUNCH : doing == LAUNCH ? FLY : doing == KICK && gripped() ? STRUGGLE : CALM;
    }

    @Override
    protected boolean outNow() {
        return between(OUT_FROM, OUT_TO) && !level().isRainingAt(blockPosition().above());
    }

    /** It leaps at any hour, rain or dry (real grasshoppers jump in the dark too); it flies to food only in its hours. */
    @Override
    protected boolean mayFly() {
        return true;
    }

    @Override
    protected byte takeoffDoing() {
        return CHARGE;
    }

    @Override
    protected boolean carried(byte doing) {
        return doing == LAUNCH || doing == FLY || doing == GLIDE;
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
        return torn ? TORN_NEAR : AWAY_NEAR;
    }

    @Override
    protected int awayFar() {
        return torn ? TORN_FAR : AWAY_FAR;
    }

    // --- driver ants (my picks): its hind legs are its defence ---------------------------------------------------------

    /** Out of their jaws it gets this far (blocks): tired, and the smell of the bite goes with it. */
    private static final int TORN_NEAR = 4, TORN_FAR = 7;
    /** So long after they have it, every other time, it kicks (ticks); the kick lands at this tick of its clip. */
    private static final int KICKS_AFTER = 10, KICK_LANDS = 3;
    private static final int HIND = 4;
    /** Two alone cannot keep it down for longer (ticks). */
    private static final int TOO_FEW = 160;
    private boolean torn;
    private int kicked, weak;

    @Override
    public com.antcolonies.savanna.driver.hunt.PreyBug preyBug() {
        return com.antcolonies.savanna.driver.hunt.PreyBug.SAVANNA_LOCUST;
    }

    @Override
    protected byte struggleDoing() {
        return STRUGGLE;
    }

    @Override
    public boolean onItsFeet() {
        return !flying();
    }

    @Override
    protected void struggle() {
        if (doing() != KICK) {
            super.struggle();
        }
    }

    /** With a hind leg free it kicks the one behind it away. */
    @Override
    public void inJaws(com.antcolonies.savanna.driver.hunt.Jaws jaws) {
        if (doing() == KICK) {
            if (clipTick() == KICK_LANDS) {
                for (int leg = HIND + 1; leg >= 0; leg--) {
                    if (jaws.has(leg)) {
                        kicked++;
                        jaws.throwOff(leg, leg % 2 == 0 ? "flinch_l" : "flinch_r");
                        return;
                    }
                }
            }
        } else if (jaws.looseFor() == KICKS_AFTER && jaws.tears() % 2 == 0) {
            setDoing(KICK);
        }
    }

    /** Held by both hind legs it cannot leap, however few they are, for a good while; with one of them free nothing holds it. */
    @Override
    public boolean breaksFree(com.antcolonies.savanna.driver.hunt.Jaws jaws, boolean enough) {
        boolean pinned = jaws.has(HIND) && jaws.has(HIND + 1);
        weak = pinned && !enough ? weak + 1 : 0;
        return !pinned || weak > TOO_FEW;
    }

    @Override
    protected void tornLoose(Vec3 from) {
        torn = true;
        super.tornLoose(from);
        torn = false;
    }

    public int kicksForTests() {
        return kicked;
    }

    /** Flapping, it glides once its line goes down to its landing (real locusts glide the last of a flight). */
    @Override
    protected void inFlight(BeetleFlight f) {
        if (doing() == FLY && f.descending()) {
            setDoing(GLIDE);
        }
    }

    /** Green grass (and fresh tufts). */
    @Override
    protected boolean foodAt(BlockPos p, BlockState s) {
        return Grazing.edible(s);
    }

    @Override
    protected int foodReach() {
        return 6;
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

    /** A player 3 blocks (crouching 1.5), the spider 2.5, a big animal on the move 2.5. */
    @Override
    protected double dangerReach(Entity e) {
        if (e instanceof Player p) {
            return p.isCrouching() ? 1.5 : 3.0;
        }
        return 2.5;
    }

    @Override
    protected double touchReach() {
        return 0.5;
    }

    /** It has no hunker: it leaps. */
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

    /** Its only gait. */
    @Override
    protected String fleeGait() {
        return "walk";
    }

    /** Anything near: it leaps. */
    @Override
    protected boolean startled(Entity danger) {
        flee(danger.position());
        return true;
    }

    /** Its running is a leap away; with no room for one (under a block, hemmed in) it walks off. */
    @Override
    void flee(Vec3 from) {
        if (!flyAwayFrom(from)) {
            super.flee(from);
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
        return 0.15F;
    }

    @Override
    public float getVoicePitch() {
        return 1.7F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
