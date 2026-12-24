package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.BlockMoves;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.entity.body.Gaits;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The king baboon spider (<i>Pelinobius muticus</i>, 2026-12-03, {@code docs/plans/tarantula-and-prey-game.md}; Neon's v12
 * model and 13 clips, {@code docs/handoff/king_baboon_spider.md}). Animals are fun first: inspired by the real East African
 * tarantula, every number my pick.
 * <p>
 * A night hunter: from 19:00 to 5:30 it sits low at its home in ambush ({@code burrow_crouch}), by day still in cover near
 * it. Its display is the real one the "king baboon" is known for: a player or anything as big as a warthog coming within 3
 * blocks makes it rear up with its front legs and palps raised and its fangs out ({@code threat_in}, {@code threat_hold}),
 * rasping at the clip's ticks 4, 14 and 24; a survival player who stays within its reach a second, or who hits it, gets the
 * downward fang strike ({@code threat_bite}: a heart and 4 s of poison at its tick 5). It folds its fangs away
 * ({@code threat_out}) once the threat is past 5 blocks; badly hurt with the threat still near, it scuttles off.
 * <p>
 * <b>Its burrow</b> (the hunt plan's part A2, 2026-12-04; {@link SpiderDen}): one laid by {@code /antcolonies spider
 * burrow} comes with a spider in its chamber. It lies there by day, climbs its shaft at 18:00 to sit in the mouth, goes out
 * over the rim at 19:00 hungry to search the plant patches round its burrow ({@link Search}: a few seconds at each,
 * till {@link SpiderDen#SEARCH_FOR} is up), comes home and down head first, turns round and comes back up to sit, and
 * backs down at 5:30. In its mouth it warns, strikes, dives and feels for insects ({@link SpiderDen}, the hunt plan's
 * A3); out of it, it displays as ever. A spider with no burrow (a spawn egg's, a pet's) searches the same way round its
 * home from 19:00 hungry (the user, 2026-12-05: "Yes, night search"), then lies low at its home; by day in cover.
 * <p>
 * <b>Its hunt</b> (the hunt plan's part C, 2026-12-04; {@link SpiderHunt}): out hungry at night it stands at each plant
 * patch feeling for prey ({@code sense}); out of its burrow at any hour, fed or not (with no burrow too: a pet's; the
 * user, 2026-12-05), an armored ground cricket within 6 blocks and it pivots round to it, walks in,
 * creeps the last of the way frozen whenever the cricket moves, and takes it chewing or resting still (the duet
 * {@code spider_take_cricket}, in its table {@link #DUETS}). It carries it home in its jaws ({@code carry_walk},
 * {@code carry_hold}; drawn there by its renderer) and down its burrow, eats it in its chamber out of sight and stays down
 * the rest of the night; one with no burrow eats it standing at its home. A threat while it carries: it drops it.
 * <p>
 * A sun beetle asleep under its plant it takes as a cricket ({@code spider_take_beetle}); a Picasso shield bug it takes and
 * spits out at its stink ({@code spider_spit_bug}), wipes its fangs ({@code wipe_fangs}) and strikes at no shield bug
 * till the next dusk. At its burrow it strikes prey that comes within its fangs' reach of the mouth and drags it down to
 * eat ({@link SpiderDen}, 2026-12-05). Not yet: digging a burrow ({@code dig_bulldoze}), the burst from the mouth onto prey
 * further out on its silk.
 */
public class KingBaboonSpiderEntity extends SmallCreature {
    /** What it is doing (its clip by number, {@link #CLIPS}). */
    public static final byte CROUCH = 1, THREAT_IN = 2, THREAT_HOLD = 3, THREAT_BITE = 4, THREAT_OUT = 5, BITE_LUNGE = 6, DIG = 7,
            SENSE = 8, TURN_LEFT = 9, TURN_RIGHT = 10, WIPE = 11;
    static final String[] CLIPS = {"idle", "burrow_crouch", "threat_in", "threat_hold", "threat_bite", "threat_out",
            "bite_lunge", "dig_bulldoze", "sense", "sense_turn_left", "sense_turn_right", "wipe_fangs"};
    /** Its catches (the hunt plan's part C): every small creature plays its part from this one table. */
    public static final Duets DUETS = Duets.of(KingBaboonSpiderEntity.class, com.antcolonies.savanna.SavannaMod.MODID, "king_baboon_spider");
    /** The prey it carries in its jaws (its entity id; -1: none), and whether it creeps (synced: its gait). */
    private static final EntityDataAccessor<Integer> DATA_PREY = SynchedEntityData.defineId(KingBaboonSpiderEntity.class,
            EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CREEP = SynchedEntityData.defineId(KingBaboonSpiderEntity.class,
            EntityDataSerializers.BOOLEAN);
    /** Its heading when its pivot began (synced: each side turns it by the pivot clip's own arc from there, in step with
     * the clip its side plays; the server's heading reaches the players only every few ticks). */
    private static final EntityDataAccessor<Float> DATA_TURN_FROM = SynchedEntityData.defineId(KingBaboonSpiderEntity.class,
            EntityDataSerializers.FLOAT);
    /** It eats its prey this long (ticks: 50 s, a game hour; my pick): in its chamber, or with no burrow standing at its home. */
    public static final int EAT_TICKS = 1000;

    /** Its life in its burrow, synced (the players' side draws it from its burrow's frame). */
    private static final EntityDataAccessor<CompoundTag> DATA_DEN = SynchedEntityData.defineId(KingBaboonSpiderEntity.class,
            EntityDataSerializers.COMPOUND_TAG);
    /** Its box in its burrow: what shows of it in the sit (my pick), riding its body's middle. */
    static final EntityDimensions DEN_BOX = EntityDimensions.scalable(0.4F, 0.2F).withEyeHeight(0.1F);
    /** It searches the plant patches within this many blocks of its burrow, standing this long at each (ticks; my picks). */
    static final int SEARCH_REACH = 12, SEARCH_STAY = 80;
    /** The patches it searches are at least this far apart, and from its mouth (blocks; my pick). */
    static final double PATCHES_APART = 3.0;

    /** Neon's drawn scale (v12: a 0.70-block legspan). */
    public static final float MODEL_SCALE = 0.35F;
    public static final BlockMoves MOVES = BlockMoves.of(KingBaboonSpiderEntity.class, com.antcolonies.savanna.SavannaMod.MODID,
            "king_baboon_spider");

    /** Its display: what comes within this many blocks sets it off (a crouching player half that), and it holds while within this. */
    static final double THREAT_REACH = 3.0, HOLD_REACH = 5.0;
    /** Its fangs reach this far past the middle of its box to the near side of what it strikes (blocks, at size 1). */
    static final double BITE_REACH = 0.75;
    /** A survival player within its reach this long (ticks) gets the strike. */
    static final int BITE_AFTER = 20;
    /** The strike's tick in its clip (Neon's card: 5), its damage and its poison (ticks). */
    static final int BITE_TICK = 5, POISON_TICKS = 80;
    static final float BITE_DAMAGE = 2.0F;
    /** The rasps in {@code threat_hold} (its ticks; Neon's card: 4, 14 and 24 of its 28). */
    static final int[] RASP_TICKS = {4, 14, 24};
    /** The threat past {@link #HOLD_REACH} this long (ticks) and it folds its fangs away. */
    static final int CALM_AFTER = 20;
    /** Out at night from 19:00 to 5:30 (Minecraft's scale). */
    static final long NIGHT_FROM = 13000L, NIGHT_TO = 23500L;
    /** It hides by day in cover within this many blocks of its home. */
    static final int COVER_REACH = 8;
    /** Hurt below this share of its health with a threat near, it scuttles off this far (blocks). */
    static final float FLEE_BELOW = 0.5F;
    static final int FLEE_FAR = 6;

    /** What sets it off now (null: nothing), who hurt it (its foe, until its tick), and how long a survival player has been in reach. */
    @Nullable
    Entity threat;
    @Nullable
    LivingEntity foe;
    int foeUntil, inReachFor, threatGoneFor;
    /** Until when it scuttles off (its tick), from where. */
    int fleeUntil;
    @Nullable
    Vec3 fleeFrom;
    /** Where it hides by day (found once a day). */
    @Nullable
    BlockPos hide;
    /** Its life in its burrow (null only while Minecraft builds it). */
    final SpiderDen den;
    /** The prey it feels now (its hunt's). */
    @Nullable
    PreyInsect felt;
    /** Each prey it gave up on, and till when (its tick) it leaves it alone (review R20-60: with one only, two out of reach held it in turn). */
    final java.util.Map<java.util.UUID, Integer> leftPrey = new java.util.HashMap<>();
    /** Shut out of its burrow (its way home gives out), it lives as one with none until this tick ({@link BurrowGoal}). */
    int shutOutUntil;
    /** The prey it carries (kept across a save by its id), since when (its tick), and how long it has eaten at home. */
    @Nullable
    java.util.UUID preyId;
    int carrySince, eatenFor;
    /**
     * The kind of prey it spat out (its model's name; the shield bug's stink) and the night it did: it strikes at no more
     * of that kind till the next dusk (it learns, one night long; the hunt plan's part D). Whether its catch now ends
     * with its prey dead (its duet has a {@code dead} beat) or let go.
     */
    @Nullable
    String spat;
    long spatNight = Long.MIN_VALUE;
    boolean catchKills = true;
    public KingBaboonSpiderEntity(EntityType<? extends KingBaboonSpiderEntity> type, Level level) {
        super(type, level);
        den = new SpiderDen(this);
    }

    /**
     * A grown spider put in a burrow's chamber, lying there till its evening (the burrow command's, and the tests').
     */
    public static KingBaboonSpiderEntity inBurrow(ServerLevel level, SpiderBurrow.Site site) {
        return inBurrow(level, site, MobSpawnType.COMMAND);
    }

    /**
     * {@link #inBurrow(ServerLevel, SpiderBurrow.Site)} in any level a spider can be added to: also new land's, while the
     * world is made ({@code worldgen/SpiderBurrowFeature}). Grown (0.75 to 1.1 of its size, male or female by its life
     * file): a spiderling's legs would not reach the mouth's footholds.
     */
    public static KingBaboonSpiderEntity inBurrow(net.minecraft.world.level.ServerLevelAccessor level, SpiderBurrow.Site site, MobSpawnType why) {
        KingBaboonSpiderEntity s = com.antcolonies.savanna.registry.SavannaEntities.KING_BABOON_SPIDER.get().create(level.getLevel());
        BlockPos room = site.room();
        s.moveTo(room.getX() + 0.5, room.getY(), room.getZ() + 0.5, site.chamber().getOpposite().toYRot(), 0.0F);
        s.finalizeSpawn(level, level.getCurrentDifficultyAt(room), why, null);
        s.life().setUp(false, level.getRandom());
        s.life().apply();
        s.setHealth(s.getMaxHealth());
        s.den.enter(site, SpiderDen.REST);
        level.addFreshEntity(s);
        return s;
    }

    /**
     * A grown spider put to dig a burrow at this site from the stage its blocks show, on the rim where each trip starts
     * (the dig command's and the tests', the dig plan's step 4 part B; at any hour: the dig's life, part D, starts it at
     * dusk), its clips played at this pace (1; the tests' quicker). Null when the burrow there is finished.
     */
    @Nullable
    public static KingBaboonSpiderEntity digging(ServerLevel level, SpiderBurrow.Site site, float pace) {
        KingBaboonSpiderEntity s = com.antcolonies.savanna.registry.SavannaEntities.KING_BABOON_SPIDER.get().create(level);
        if (s == null) {
            return null;
        }
        BlockPos at = site.guardAt();
        s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, site.chamber().toYRot(), 0.0F);
        s.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.COMMAND, null);
        s.life().setUp(false, level.getRandom());
        s.life().apply();
        s.setHealth(s.getMaxHealth());
        s.den.dig.pace = Math.max(0.1F, pace);
        if (!s.den.dig.begin(site)) {
            s.discard();
            return null;
        }
        s.den.tick();                                    // (its box onto its clip's first place before it is seen)
        level.addFreshEntity(s);
        return s;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DEN, new CompoundTag());
        builder.define(DATA_PREY, -1);
        builder.define(DATA_CREEP, false);
        builder.define(DATA_TURN_FROM, 0.0F);
    }

    // --- its hunt -----------------------------------------------------------------------------------------------------

    /** The prey it carries in its jaws (both sides; null: none, or not known here). */
    @Nullable
    public SmallCreature carried() {
        int id = entityData.get(DATA_PREY);
        return id >= 0 && level().getEntity(id) instanceof SmallCreature c ? c : null;
    }

    /** Whether it carries prey (both sides). */
    public boolean carrying() {
        return entityData.get(DATA_PREY) >= 0;
    }

    /** Takes prey into its jaws, or lets it go (null: it falls where it is). */
    void carry(@Nullable SmallCreature prey) {
        SmallCreature was = carried();
        if (prey == null && was != null && was.heldBy() == this) {
            was.setHeldBy(null);
        }
        entityData.set(DATA_PREY, prey == null ? -1 : prey.getId());
        preyId = prey == null ? null : prey.getUUID();
        carrySince = tickCount;
        eatenFor = 0;
    }

    /**
     * Eats what it carries: gone, and it is fed tonight. Its hard bits are left as a bolus (the hunt plan's C3): in its
     * burrow held in its jaws till it pushes it out ({@link SpiderDen}), with none dropped at once where it ate.
     */
    void eat() {
        SmallCreature prey = carried();
        carry(null);
        if (prey != null) {
            prey.discard();
            if (den.inside()) {
                den.bolus = getScale();
                denChanged();
            } else {
                leaveBolus(getScale());
            }
        }
        den.fedNight = den.night();
    }

    /** How far ahead of its feet its fang tips are standing (blocks at size 1: 4.8 model px, {@code holds/}). */
    static final double TIPS_AHEAD = 4.8 * MODEL_SCALE / 16.0;

    /** Leaves a bolus of this size on the ground at its fang tips. */
    void leaveBolus(float size) {
        double yaw = Math.toRadians(den.inside() ? den.yaw() : yBodyRot);
        double ahead = TIPS_AHEAD * getScale();
        leaveBolusAt(new Vec3(getX() - Math.sin(yaw) * ahead, getY(), getZ() + Math.cos(yaw) * ahead), size);
    }

    /** Leaves a bolus of this size here (it settles onto the ground), lying the way it faces. */
    void leaveBolusAt(Vec3 at, float size) {
        if (level() instanceof ServerLevel server) {
            RemainsEntity.leave(server, RemainsEntity.Kind.BOLUS, at, den.inside() ? den.yaw() : yBodyRot, size);
        }
    }

    /** Its prey this tick (the server): found again after a save, kept with it; gone, it carries nothing. */
    private void holdPrey() {
        if (!carrying() && preyId == null) {
            return;
        }
        SmallCreature p = carried();
        if (p == null && preyId != null && level() instanceof ServerLevel server && server.getEntity(preyId) instanceof SmallCreature found
                && !found.isRemoved() && !found.isAlive()) {
            entityData.set(DATA_PREY, found.getId());
            found.setHeldBy(this);
            p = found;
        }
        if (p == null || p.isRemoved()) {
            carry(null);
            return;
        }
        if (p.isAlive()) {
            if (tickCount - carrySince > 2) {
                carry(null);                             // (it never died in its jaws: not its to carry)
            }
            return;
        }
        if (p.heldBy() != this) {
            p.setHeldBy(this);
        }
        p.followHolder(this);
    }

    /**
     * Whether it may hunt now: its own mind free, out of its burrow, nothing near, empty-jawed. At any hour, fed or not
     * (2026-12-05, the user: "anytime the spider sees prey"; it was hungry at night only, so a cricket put by one by day,
     * or after its meal, was left alone): hunger and the hour only send it out of its burrow to search
     * ({@link SpiderDen#goesOut}).
     */
    boolean mayHunt() {
        return free() && !inDen() && threat == null && !fleeing() && !displaying() && !carrying() && !wiping();
    }

    /** Why it hunts or not now, for its about line (server). */
    String huntNote() {
        if (level().isClientSide) {
            return "?";
        }
        if (!mayHunt()) {
            return "busy";
        }
        StringBuilder why = new StringBuilder("free");
        for (PreyInsect p : level().getEntitiesOfClass(PreyInsect.class, getBoundingBox().inflate(SpiderHunt.FEEL, 2.0, SpiderHunt.FEEL))) {
            if (!SpiderHunt.huntable(this, p)) {
                why.append("; ").append(p.getId()).append(SpiderHunt.duetFor(this, p) == null ? " no catch fits" : " not huntable");
            }
        }
        return why.toString();
    }

    /** Whether it is wiping its fangs on the ground (after spitting out a stinking prey). */
    public boolean wiping() {
        return doing() == WIPE;
    }

    /** Whether it leaves this kind of prey alone tonight (it spat one out). */
    boolean shuns(SmallCreature prey) {
        return prey.model().equals(spat) && spatNight == den.night();
    }

    /** Whether it creeps (both sides: its gait). */
    public boolean creeping() {
        return entityData.get(DATA_CREEP);
    }

    void setCreeping(boolean creep) {
        if (creeping() != creep) {
            entityData.set(DATA_CREEP, creep);
        }
    }

    /** Whether it is in one of its pivots. */
    public boolean pivoting() {
        byte d = doing();
        return d == TURN_LEFT || d == TURN_RIGHT;
    }

    /**
     * Setting off with its way well round: its stepping pivots, one after another, till its way is ahead (BUGS 566); not
     * running from a threat (it turns away as it runs).
     */
    @Override
    protected boolean turnOnTheSpot(float off) {
        if (fleeing()) {
            return false;
        }
        if (!pivoting()) {
            pivot(off < 0.0F);                          // (Minecraft's yaw down is a turn to the left)
        }
        return true;
    }

    /** A pivot, once begun, steps round to its end: calm waits for it (its goals ask for calm before they walk). */
    @Override
    public void setDoing(byte doing) {
        if (doing == CALM && pivoting() && !playedOut()) {
            return;
        }
        super.setDoing(doing);
    }

    /** A pivot round, about 30 degrees, to its left or right (its clip carries its heading). */
    void pivot(boolean left) {
        entityData.set(DATA_TURN_FROM, getYRot());
        setDoing(left ? TURN_LEFT : TURN_RIGHT);
    }

    /**
     * Its heading in a pivot (both sides): turned from where it began by its clip's own arc at its tick. On the players'
     * side the server's heading on its way (a few ticks behind) is set aside for it.
     */
    private void pivotTurn() {
        if (!pivoting()) {
            return;
        }
        float[] arc = clips().arc(doingClip());
        int t = clipTick();
        if (arc == null || t < 0 || arc.length == 0) {
            return;
        }
        float yaw = entityData.get(DATA_TURN_FROM) - arc[Math.min(t, arc.length - 1)];   // (+ to its left: Minecraft's yaw down)
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        if (level().isClientSide) {
            lerpYRot = yaw;
        }
    }

    /**
     * Its catch played out: the prey in its jaws (its prey dies in them the same tick); or, a catch that lets its prey go
     * (no {@code dead} beat: the shield bug's stink), its fangs wiped on the ground and that kind left alone tonight.
     */
    @Override
    protected void duetTick(Duets.Step step, @Nullable Duets.Beat beat) {
        if (step == Duets.Step.ON) {
            Duets.Duet d = duet().duet();
            catchKills = SpiderHunt.kills(d);
            return;
        }
        if (step == Duets.Step.DONE && level().getEntity(duetPartner) instanceof SmallCreature prey) {
            setCreeping(false);
            if (catchKills) {
                carry(prey);
                setDoing(CALM);
            } else {
                spat = prey.model();
                spatNight = den.night();
                setDoing(WIPE);
            }
        }
    }

    // --- driver ants (my picks): it rears and strikes at one after the other -------------------------------------------

    /** It strikes so often (ticks). */
    private static final int STRIKES_EVERY = 36;
    /** Its first two pairs of legs: those its fangs reach first. */
    private static final int FRONT = 4;
    private int strikes;

    @Override
    public com.antcolonies.savanna.driver.hunt.PreyBug preyBug() {
        return com.antcolonies.savanna.driver.hunt.PreyBug.KING_BABOON_SPIDER;
    }

    /** Only in the open: never in its burrow, nor while it digs one. */
    @Override
    public boolean mayBeCaught() {
        return super.mayBeCaught() && !inDen();
    }

    @Override
    protected void gripStarts() {
        super.gripStarts();
        carry(null);
        setCreeping(false);
        threat = null;
        fleeUntil = 0;
    }

    @Override
    protected void struggle() {
        if (!displaying() || doing() == THREAT_OUT) {
            setDoing(THREAT_IN);
        }
    }

    @Override
    protected void gripEnds() {
        if (displaying()) {
            setDoing(THREAT_OUT);
        }
    }

    /** A strike, and one of them is thrown off (none is hurt). */
    @Override
    public void inJaws(com.antcolonies.savanna.driver.hunt.Jaws jaws) {
        if (doing() == THREAT_HOLD && doingFor() >= STRIKES_EVERY) {
            setDoing(THREAT_BITE);
            playSound(SoundEvents.SPIDER_AMBIENT, 0.35F, 1.7F + random.nextFloat() * 0.2F);
        } else if (doing() == THREAT_BITE && clipTick() == BITE_TICK) {
            int legs = preyBug().legs.size(), first = random.nextInt(FRONT);
            for (int i = 0; i < legs; i++) {
                int leg = i < FRONT ? (first + i) % FRONT : i;
                if (jaws.has(leg)) {
                    strikes++;
                    jaws.throwOff(leg, leg % 2 == 0 ? "flinch_l" : "flinch_r");
                    return;
                }
            }
        }
    }

    /** One with a burrow always gets away in the end, whatever hangs on it: a burrow is laid with the land, and no spider comes to an empty one. */
    @Override
    public boolean breaksFree(com.antcolonies.savanna.driver.hunt.Jaws jaws, boolean enough) {
        return !enough || den.site() != null && jaws.heldFor() > preyBug().dies / 2;
    }

    /** Shaken off, and home. */
    @Override
    protected void tornLoose(Vec3 from) {
        fleeUntil = tickCount + 160;
        fleeFrom = from;
        den.searchUntil = level().getGameTime();
    }

    public int strikesForTests() {
        return strikes;
    }

    /** Its life in its burrow. */
    public SpiderDen den() {
        return den;
    }

    /** Whether it is in its burrow (its clip places it). */
    public boolean inDen() {
        return den != null && den.inside();
    }

    /** Its burrow life changed (server): synced, its box and its physics with it. */
    void denChanged() {
        if (!level().isClientSide) {
            entityData.set(DATA_DEN, den.synced());
        }
        noPhysics = den.inside();
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_DEN.equals(key) && den != null && level().isClientSide) {
            den.read(entityData.get(DATA_DEN));
            noPhysics = den.inside();
            refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return inDen() ? DEN_BOX : super.getDefaultDimensions(pose);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    public String model() {
        return "king_baboon_spider";
    }

    @Override
    public float modelScale() {
        return MODEL_SCALE;
    }

    @Override
    protected BlockMoves moves() {
        return MOVES;
    }

    /** Its legs reach about 14 px out from its middle line (half its 31.9 px span, less the bent tips). */
    @Override
    protected double feetOutPx() {
        return 14.0;
    }

    @Override
    protected String[] doingClips() {
        return CLIPS;
    }

    @Override
    protected double drawDistance() {
        return 40.0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FleeGoal(this));
        goalSelector.addGoal(2, new ThreatGoal(this));
        goalSelector.addGoal(3, new SpiderHunt.HuntGoal(this));
        goalSelector.addGoal(4, new BurrowGoal(this));
        goalSelector.addGoal(5, new DayGoal(this));
    }

    /** After the rearing up, the display; after the strike, the display again. */
    @Override
    protected byte after(byte doing) {
        return doing == THREAT_IN || doing == THREAT_BITE ? THREAT_HOLD : CALM;
    }

    /** No block move while it displays (its display stands it where it is), nor in its burrow. */
    @Override
    protected boolean mayStartMove() {
        return super.mayStartMove() && threat == null && !inDen();
    }

    /** In its burrow its clip places it: it never travels there. */
    @Override
    public void travel(Vec3 travelVector) {
        if (inDen()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.travel(travelVector);
    }

    @Override
    public boolean isPushable() {
        return !inDen() && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (!inDen()) {
            super.pushEntities();
        }
    }

    /** Whether it is out (night). */
    public boolean night() {
        return between(NIGHT_FROM, NIGHT_TO);
    }

    /** Whether it is in its display (rearing, holding, striking or folding). */
    public boolean displaying() {
        byte d = doing();
        return d >= THREAT_IN && d <= THREAT_OUT;
    }

    public boolean fleeing() {
        return tickCount < fleeUntil;
    }

    // --- what sets it off ---------------------------------------------------------------------------------------------

    /**
     * How near this may come before it rears (blocks; 0: never): a player 3 (crouching 1.5; spectators never), anything
     * as big as a warthog or bigger 3 (another small creature never).
     */
    double threatReach(Entity e) {
        if (!e.isAlive() || e.isInvisible() || e == this) {
            return 0.0;
        }
        if (e instanceof Player p) {
            return p.isSpectator() ? 0.0 : p.isCrouching() ? THREAT_REACH / 2 : THREAT_REACH;
        }
        if (e instanceof LivingEntity && !(e instanceof SmallCreature) && e.getBbWidth() >= 0.8F) {
            return THREAT_REACH;
        }
        return 0.0;
    }

    /** Its watch (every 4 ticks): the nearest thing within its reach, or its foe while it stays near. */
    void watch() {
        if (foe != null && (!foe.isAlive() || tickCount >= foeUntil || distanceTo(foe) > HOLD_REACH * 2)) {
            foe = null;
        }
        Entity nearest = foe != null && distanceTo(foe) < HOLD_REACH ? foe : null;
        double best = nearest != null ? 0.0 : Double.MAX_VALUE;
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(HOLD_REACH, 2.0, HOLD_REACH))) {
            double reach = threatReach(e);
            if (reach <= 0) {
                continue;
            }
            double d = distanceTo(e);
            // a threat already set off holds it while within its hold reach; a new one must come within its reach
            boolean counts = e == threat ? d < HOLD_REACH : d < reach;
            if (counts && d / reach < best) {
                best = d / reach;
                nearest = e;
            }
        }
        if (nearest != null) {
            threat = nearest;
            threatGoneFor = 0;
        } else if (threat != null) {
            threatGoneFor += 4;
            if (threatGoneFor >= CALM_AFTER) {
                threat = null;
            }
        }
    }

    /** How far its fangs reach to the near side of this (blocks, by its size). */
    double biteReach() {
        return BITE_REACH * Mth.clamp(getScale(), 0.5, 1.2);
    }

    /** Whether this is within its fangs' reach (centre to the near side of its box). */
    boolean inReach(Entity e) {
        return distanceTo(e) - e.getBbWidth() / 2 <= biteReach();
    }

    /** The strike lands at its clip's tick on its threat if still within its reach: a heart, and poison on a player. */
    void biteLands() {
        Entity t = threat;
        if (!(t instanceof LivingEntity target) || !target.isAlive() || !inReach(target)) {
            return;
        }
        float damage = (float) (BITE_DAMAGE * Mth.clamp(getScale(), 0.5, 1.2));
        if (target.hurt(damageSources().mobAttack(this), damage) && target instanceof Player) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 0), this);
        }
    }

    @Override
    protected void hurtBy(DamageSource source) {
        if (inDen()) {
            den.hurt(source.getEntity(), source.getDirectEntity() == source.getEntity());
        }
        if (source.getEntity() instanceof LivingEntity by && !(by instanceof Player p && p.isSpectator())) {
            foe = by;
            foeUntil = tickCount + 200;
            threat = by;
            threatGoneFor = 0;
            if (by instanceof Player p && !p.isCreative() && inReach(by) && doing() == THREAT_HOLD) {
                setDoing(THREAT_BITE);                   // hit within reach: it strikes back at once
            }
        }
        if (getHealth() < getMaxHealth() * FLEE_BELOW) {
            fleeUntil = tickCount + 120;
            fleeFrom = source.getEntity() != null ? source.getEntity().position()
                    : source.getSourcePosition() != null ? source.getSourcePosition() : position();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (free()) {
                pivotTurn();
            }
            return;
        }
        if (isDeadOrDying()) {
            return;                                      // (dead, it keeps its place: no turn, rasp or bite, review R20-19)
        }
        if (preyId != null && !carrying()) {
            holdPrey();                                  // (just loaded: its prey found again before its meal looks for it, R16-9)
        }
        den.tick();
        holdPrey();
        if (free() || gripped() && !led && !duet().on()) {
            pivotTurn();                                 // (bitten in a turn it ends it, as the player's side draws it)
        }
        if (!free()) {
            return;
        }
        if ((tickCount + getId()) % 4 == 0) {
            watch();
            felt = mayHunt() ? SpiderHunt.feel(this) : null;
        }
        if (carrying() && !inDen() && (threat != null || fleeing())) {
            carry(null);                                 // something comes at it: it drops its prey (in its burrow it keeps it)
        }
        byte d = doing();
        if (d == THREAT_BITE && clipTick() == BITE_TICK) {
            biteLands();
        }
        if (d == THREAT_HOLD) {
            int t = Math.floorMod(clipTick(), clips().ticks("threat_hold"));
            for (int rasp : RASP_TICKS) {
                if (t == rasp) {
                    playSound(SoundEvents.SPIDER_AMBIENT, 0.35F, 1.7F + random.nextFloat() * 0.2F);
                }
            }
        }
    }

    // --- its mind -----------------------------------------------------------------------------------------------------

    /** Badly hurt with a threat near: its fangs folded away, it scuttles off. */
    static final class FleeGoal extends Goal {
        private final KingBaboonSpiderEntity s;

        FleeGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.free() && s.fleeing() && s.fleeFrom != null && !s.inDen();
        }

        @Override
        public void start() {
            s.halt();
        }

        @Override
        public void tick() {
            byte d = s.doing();
            if (d == THREAT_HOLD || d == THREAT_IN) {
                s.setDoing(THREAT_OUT);                  // its fangs away first
                return;
            }
            if (d != CALM) {
                if (d != THREAT_OUT && d != THREAT_BITE) {
                    s.setDoing(CALM);
                }
                return;
            }
            if (!s.onTheWay()) {
                Vec3 away = LandRandomPos.getPosAway(s, FLEE_FAR, 2, s.fleeFrom);
                if (away == null) {
                    s.fleeUntil = s.tickCount;           // nowhere to go: it stands
                } else if (!s.go(away.x, away.y, away.z, s.pace("walk_fast"))) {
                    s.fleeUntil -= PreyInsect.FLEE_TRY;  // no way there (a fence): another place, a few tries
                }
            }
        }

        @Override
        public void stop() {
            s.halt();
            s.threat = null;
        }
    }

    /** The display: rearing up at a threat, rasping, striking a survival player who stays in reach or hits it. */
    static final class ThreatGoal extends Goal {
        private final KingBaboonSpiderEntity s;

        ThreatGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.free() && (s.threat != null || s.displaying()) && !s.inDen();
        }

        @Override
        public void start() {
            s.halt();
            s.inReachFor = 0;
        }

        @Override
        public void tick() {
            Entity t = s.threat;
            byte d = s.doing();
            if (t != null) {
                s.face(t.getX(), t.getZ());
                if (!s.displaying()) {
                    s.setDoing(d == CROUCH || d == DIG || d == BITE_LUNGE ? CALM : THREAT_IN);
                    return;
                }
                boolean bites = t instanceof Player p && !p.isCreative() && !p.isSpectator() || t == s.foe;
                s.inReachFor = bites && s.inReach(t) ? s.inReachFor + 1 : 0;
                if (d == THREAT_HOLD && s.inReachFor >= BITE_AFTER) {
                    s.setDoing(THREAT_BITE);
                    s.inReachFor = 0;
                } else if (d == THREAT_OUT) {
                    s.setDoing(THREAT_IN);               // back before its fangs were away
                }
            } else if (d == THREAT_HOLD || d == THREAT_IN) {
                s.setDoing(THREAT_OUT);                  // gone: its fangs folded away
            }
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !s.fleeing();
        }
    }

    /**
     * Its day and night with no burrow (a spawn egg's, a pet's): from 19:00, hungry, it searches the plant patches round
     * its home as one with a burrow does round its mouth ({@link Search}, for {@link SpiderDen#SEARCH_FOR}; the user,
     * 2026-12-05: "Yes, night search"), then at its home, low in ambush ({@code burrow_crouch}), as it is all night once
     * fed; by day still in cover within {@link #COVER_REACH} of its home (where it is when there is none).
     * One shut out of its burrow lives so for a while too ({@link BurrowGoal#SHUT_OUT_AFTER}).
     */
    static final class DayGoal extends Goal {
        private final KingBaboonSpiderEntity s;
        private final Search search;
        private long hideDay = -1;

        DayGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            this.search = new Search(s);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.free() && s.threat == null && !s.fleeing() && !s.displaying() && !s.wiping()
                    && (s.den.site() == null || s.tickCount < s.shutOutUntil);
        }

        @Override
        public void start() {
            search.reset();
        }

        @Override
        public void tick() {
            BlockPos home = s.home();
            if (home == null) {
                return;
            }
            BlockPos spot;
            if (s.night() && !s.carrying() && searching()) {
                if (s.doing() != CALM && s.doing() != SENSE) {
                    s.setDoing(CALM);                    // (up from its crouch first)
                    return;
                }
                if (!search.step(home, s.den.night())) {
                    s.den.searchUntil = s.level().getGameTime();   // nowhere left to search tonight: home
                }
                return;
            }
            if (s.night() || s.carrying()) {
                spot = home;
            } else {
                long day = com.antcolonies.colony.Colony.dayTimeAt(s.level(), home) / 24000L;
                if (s.hide == null || hideDay != day) {
                    hideDay = day;
                    BlockPos at = s.blockPosition();
                    s.hide = coverNear(s, home);
                    if (s.hide == null) {
                        s.hide = at.distSqr(home) <= COVER_REACH * COVER_REACH ? at : home;
                    }
                }
                spot = s.hide;
            }
            double dx = spot.getX() + 0.5 - s.getX(), dz = spot.getZ() + 0.5 - s.getZ();
            boolean there = dx * dx + dz * dz < 0.35 * 0.35 && Math.abs(spot.getY() - s.getY()) < 1.01;   // (a block down too: the ground there dug out)
            if (!there) {
                if (s.doing() != CALM) {
                    s.setDoing(CALM);
                    return;
                }
                if (!s.onTheWay() && !s.go(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, s.pace("walk"))) {
                    if (spot.equals(s.hide)) {
                        s.hide = s.blockPosition();      // no way to its cover: it stays where it is (off its feet,
                                                         // just put down or falling, go waits: BUGS 575, 590)
                    } else {
                        s.home = s.blockPosition();      // no way home: this is its home now (review R20-20)
                    }
                }
                return;
            }
            s.halt();
            if (s.carrying()) {
                s.setDoing(CALM);                        // home with its prey: it eats it standing, holding it
                if (++s.eatenFor >= EAT_TICKS) {
                    s.eat();
                }
                return;
            }
            s.setDoing(s.night() ? CROUCH : CALM);       // ambush by night, still by day
        }

        /**
         * Whether it searches now: from 19:00 (its night), not fed tonight, its search time not up; out first tonight, its
         * search time starts (one search a night, as one with a burrow: {@link SpiderDen#goesOut}).
         */
        private boolean searching() {
            SpiderDen den = s.den;
            long n = den.night(), now = s.level().getGameTime();
            if (den.goesOut()) {
                den.searchedNight = n;
                den.searchUntil = now + SpiderDen.SEARCH_FOR;
            }
            return den.searchedNight == n && now < den.searchUntil && den.fedNight != n;
        }

        /** The cover nearest its home within its reach. */
        @Nullable
        private static BlockPos coverNear(KingBaboonSpiderEntity s, BlockPos home) {
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.betweenClosed(home.offset(-COVER_REACH, -1, -COVER_REACH), home.offset(COVER_REACH, 1, COVER_REACH))) {
                if (!LandReady.at(s.level(), p)) {
                    continue;
                }
                BlockState st = s.level().getBlockState(p);
                if (!cover(st) || !s.level().getBlockState(p.below()).isFaceSturdy(s.level(), p.below(), net.minecraft.core.Direction.UP)) {
                    continue;
                }
                double dd = p.distSqr(home);
                if (dd < bestD) {
                    bestD = dd;
                    best = p.immutable();
                }
            }
            return best;
        }

        @Override
        public void stop() {
            s.halt();
        }
    }

    /**
     * Out of its burrow by night: the search (the plant patches round its burrow, nearest first, standing a few seconds
     * at each: {@code sense} is to come), then home: to the silk on the far side of the hole from its chamber, round to face
     * the hole, and down ({@link SpiderDen#DOWN}). Home by day, once its search time is up, fed, or with nowhere left to
     * search tonight.
     */
    static final class BurrowGoal extends Goal {
        /** It is at a place it walks to when this near (blocks). */
        static final double THERE = 0.1, AT_PATCH = 0.35;
        /** Home, it first walks to this far out past the silk spot (model px), then in to it, so it comes facing the hole. */
        static final double APPROACH_PX = 28.0;
        private final KingBaboonSpiderEntity s;
        private final Search search;
        /** No nearer home for this long (ticks), it lives as one with no burrow for this long, then tries again (my picks). */
        static final int SHUT_OUT_AFTER = 600, SHUT_OUT_FOR = 2400;
        private boolean approached;
        private int retryAt;
        /** On its way home: the nearest it has come to its rim (blocks), and when (its tick). */
        private double nearest = Double.MAX_VALUE;
        private int nearestAt;

        BurrowGoal(KingBaboonSpiderEntity s) {
            this.s = s;
            this.search = new Search(s);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Its counts are in ticks: it runs every tick (Minecraft runs a goal every other tick unless it asks). */
        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canUse() {
            return s.free() && s.den.site() != null && s.tickCount >= s.shutOutUntil && !s.inDen() && s.threat == null && !s.fleeing() && !s.displaying() && !s.wiping();
        }

        @Override
        public void start() {
            search.reset();
            approached = false;
            nearest = Double.MAX_VALUE;
        }

        @Override
        public void tick() {
            SpiderDen den = s.den;
            long n = den.night();
            long now = s.level().getGameTime();
            boolean home = !den.upTime() || now >= den.searchUntil || den.fedNight == n || s.carrying();
            if (s.doing() != CALM && !(s.doing() == SENSE && !home)) {
                s.setDoing(CALM);
                return;
            }
            if (home) {
                home(den);
            } else if (!search.step(den.site().mouth().above(), n)) {
                den.searchUntil = now;                   // nowhere left to search tonight: home
            }
        }

        /**
         * Home: out past the silk across the hole from the chamber, in to it facing the hole, round the last degrees, and
         * down head first.
         */
        private void home(SpiderDen den) {
            Vec3 rim = den.rim();
            double dx = rim.x - s.getX(), dz = rim.z - s.getZ();
            if (dx * dx + dz * dz > THERE * THERE || Math.abs(rim.y - s.getY()) > 0.5) {
                double left = Math.sqrt(dx * dx + dz * dz);
                if (left < nearest - 0.25) {
                    nearest = left;
                    nearestAt = s.tickCount;
                } else if (s.tickCount - nearestAt > SHUT_OUT_AFTER) {
                    s.shutOutUntil = s.tickCount + SHUT_OUT_FOR;   // (a fence, a floor laid over it: reviews R16-10, R20-21)
                    return;
                }
                Vec3 to = rim;
                if (!approached) {
                    Vec3 out = den.world(0.0, 0.0, -(SpiderDen.RIM_PX + APPROACH_PX));
                    double ox = out.x - s.getX(), oz = out.z - s.getZ();
                    if (ox * ox + oz * oz < AT_PATCH * AT_PATCH) {
                        approached = true;
                        s.halt();
                    } else {
                        to = out;
                    }
                }
                if (!s.onTheWay() && s.tickCount >= retryAt && !s.go(to.x, to.y, to.z, s.pace("walk"))) {
                    retryAt = s.tickCount + 40;          // no way there now: it tries again in 2 s
                    approached = true;                   // (straight to the silk next time)
                }
                return;
            }
            s.halt();
            Vec3 hole = den.anchor();
            if (!s.facing(hole.x, hole.z, 2.0)) {
                s.face(hole.x, hole.z);
                return;
            }
            if (den.covered()) {
                if (s.carrying() && ++s.eatenFor >= EAT_TICKS) {
                    s.eat();                             // something stands over its hole: it eats here
                }
                return;                                  // and waits beside it till that is gone
            }
            den.set(s.carrying() ? SpiderDen.CARRY_DOWN : SpiderDen.DOWN);
            approached = false;
        }

        @Override
        public void stop() {
            s.halt();
        }
    }

    /**
     * Its night search, round its burrow's mouth or, with none, its home (one rule for both): the plant patch nearest it
     * within {@link #SEARCH_REACH} of the middle, not within {@link #PATCHES_APART} of the middle nor of one searched
     * tonight, walked to and stood at {@link #SEARCH_STAY} feeling for prey ({@code sense}); then the next.
     */
    static final class Search {
        /** It is at a patch when this near (blocks). */
        static final double AT_PATCH = BurrowGoal.AT_PATCH;
        private final KingBaboonSpiderEntity s;
        private final List<BlockPos> visited = new ArrayList<>();
        private long night = Long.MIN_VALUE;
        @Nullable
        private BlockPos patch;
        private boolean arrived;
        private int stayUntil;

        Search(KingBaboonSpiderEntity s) {
            this.s = s;
        }

        /** Begun again (its goal started): stopped where it is, to its next patch from there. */
        void reset() {
            s.halt();
            patch = null;
            if (s.doing() == SENSE) {
                s.setDoing(CALM);
            }
        }

        /** Its search's tick round this middle on this night; false when there is no patch left to search tonight. */
        boolean step(BlockPos middle, long n) {
            if (n != night) {
                night = n;
                visited.clear();
                patch = null;
            }
            if (patch == null) {
                patch = nextPatch(middle);
                arrived = false;
                if (patch == null) {
                    return false;
                }
            }
            if (!arrived) {
                double dx = patch.getX() + 0.5 - s.getX(), dz = patch.getZ() + 0.5 - s.getZ();
                if (dx * dx + dz * dz < AT_PATCH * AT_PATCH && Math.abs(patch.getY() - s.getY()) < 1.0) {
                    arrived = true;
                    s.halt();
                    s.setDoing(SENSE);                   // feeling for prey: front up, palps tapping
                    stayUntil = s.tickCount + SEARCH_STAY;
                    visited.add(patch);
                } else if (!s.onTheWay() && !s.go(patch.getX() + 0.5, patch.getY(), patch.getZ() + 0.5, s.pace("walk"))) {
                    visited.add(patch);                  // no way there: the next (just out over the rim, off its
                                                         // feet, go waits: BUGS 590)
                    patch = null;
                }
                return true;
            }
            if (s.tickCount >= stayUntil) {
                patch = null;
                s.setDoing(CALM);
            }
            return true;
        }

        /** The plant patch nearest it within its reach of the middle, not near one searched tonight nor the middle. */
        @Nullable
        private BlockPos nextPatch(BlockPos middle) {
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(-SEARCH_REACH, -2, -SEARCH_REACH), middle.offset(SEARCH_REACH, 2, SEARCH_REACH))) {
                if (p.distSqr(middle) > SEARCH_REACH * SEARCH_REACH || p.distSqr(middle) < PATCHES_APART * PATCHES_APART
                        || !LandReady.at(s.level(), p) || !cover(s.level().getBlockState(p))
                        || !s.level().getBlockState(p.below()).isFaceSturdy(s.level(), p.below(), net.minecraft.core.Direction.UP)) {
                    continue;
                }
                boolean near = false;
                for (BlockPos v : visited) {
                    near |= v.distSqr(p) < PATCHES_APART * PATCHES_APART;
                }
                double d = p.distSqr(s.blockPosition());
                if (!near && d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
            return best;
        }
    }

    // --- its body -----------------------------------------------------------------------------------------------------

    /** In its burrow: drawn from the hole's middle, turned the burrow's way. */
    @Override
    @Nullable
    public Vec3 pinnedRoot() {
        return inDen() ? den.anchor() : null;
    }

    @Override
    public float pinnedYaw() {
        return inDen() ? den.yaw() : super.pinnedYaw();
    }

    @Override
    @Nullable
    public float[] drawnRoot(float partialTick) {
        return inDen() ? den.drawn(denTicks(partialTick)) : null;
    }

    /** A burrow clip that follows on from one played to its end is handed on at once (their joins are the same pose, some
     * of a thigh written another way, which a blend would swing round: the clips plan's step 2); a tick is GeckoLib's least. */
    @Override
    protected int ownBlend() {
        return den.handedOn ? 1 : BLEND;
    }

    /** Neon's clips never move its root; only its burrow's do, and those are pinned. */
    @Override
    public boolean rootStill() {
        return true;
    }

    @Override
    @Nullable
    protected RawAnimation ownClip() {
        return inDen() ? clips().anim(den.clipName()) : null;
    }

    /** Creeping, its creep; carrying, its carry walk; else by its speed. */
    @Override
    protected Gaits.Gait gaitFor(double speed) {
        return creeping() ? gaits.of("creep") : carrying() ? gaits.of("carry_walk") : super.gaitFor(speed);
    }

    /** Creeping, frozen mid-step (its creep held where it is); carrying, holding its prey; else its idle. */
    @Override
    protected RawAnimation stillClip(AnimationController<SmallCreature> player) {
        if (creeping()) {
            player.setAnimationSpeed(0.0);
            return gaits.of("creep").loop();
        }
        if (carrying()) {
            player.setAnimationSpeed(loopRate());
            return clipAnim("carry_hold");
        }
        return super.stillClip(player);
    }

    /** Its burrow clip on the burrow's own time (a loop at its own pace), so a player arriving mid-clip sees it where it is. */
    @Override
    protected double clipClock(String clip, double tick) {
        if (inDen() && clip.equals(den.clipName())) {
            double t = denTicks(tick - Math.floor(tick));
            int length = clips().ticks(clip);
            return clips().loops(clip) && length > 0 ? t % length : t;
        }
        return super.clipClock(clip, tick);
    }

    /** Drawing only: how far into its burrow clip it is (ticks; a loop's at its own pace, a one-shot held at its end). */
    double denTicks(double partial) {
        String name = den.clipName();
        double t = Math.max(0.0, den.ticks(level().getGameTime() + partial));
        if (clips().loops(name)) {
            return den.clip() == SpiderDen.DIG ? t : t * loopRate();   // (the dig's bites at the server's own count)
        }
        return Math.min(t, clips().ticks(name));
    }

    /** Dead, it lets its prey fall and its catch is cut. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) {
            carry(null);
            duet().cut();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (preyId != null) {
            tag.putUUID("Prey", preyId);
        }
        CompoundTag d = den.save();
        if (!d.isEmpty()) {
            tag.put("Den", d);
        }
        tag.putLong("NightClock", den.clock);
        if (spat != null) {
            tag.putString("Spat", spat);
            tag.putLong("SpatNight", spatNight);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        preyId = tag.hasUUID("Prey") ? tag.getUUID("Prey") : null;
        carrySince = tickCount;
        den.load(tag.getCompound("Den"));
        denChanged();
        spat = tag.contains("Spat") ? tag.getString("Spat") : null;
        spatNight = tag.contains("SpatNight") ? tag.getLong("SpatNight") : Long.MIN_VALUE;
        if (tag.contains("NightClock")) {
            den.clock = tag.getLong("NightClock");
        } else {
            den.forgetNights();                          // (saved before the clock was: its nights may be from before it was set back)
        }
    }

    @Override
    protected String aboutMore() {
        return ", threat " + (threat == null ? "-" : threat.getName().getString() + " at " + String.format("%.2f", distanceTo(threat)))
                + ", foe " + (foe == null ? "-" : foe.getName().getString()) + ", fleeing " + fleeing() + ", hide " + hide + ", " + den
                + ", felt " + (felt == null ? "-" : felt.getId()) + " (" + huntNote() + "), creeping " + creeping() + ", carrying " + carrying()
                + ", duet " + (duet().clip() == null ? "-" : duet().clip() + " at " + duet().clipTick());
    }

    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        super.filmFacts(out);
        out.put("threat", threat == null ? "" : threat.getType().toShortString() + " " + threat.getId());
        out.put("fleeing", fleeing());
        out.put("den", inDen() ? den.clipName() : den.site() == null ? "" : "out");
        out.put("mouth", inDen() ? den.kindName() : "");    // (the move's kind, whichever turned clip: twist, feel, pop, ...)
        out.put("creeping", creeping());
        out.put("carrying", carrying());
        out.put("felt", felt == null ? "" : felt.getType().toShortString() + " " + felt.getId());
    }

    @Override
    @Nullable
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    public float getVoicePitch() {
        return 1.6F + (random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }
}
