package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.body.Clips;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The king baboon spider's life in its burrow (the hunt plan's parts A2 and A3, {@code docs/plans/spider-hunt.md}, "The
 * burrow life"; 2026-12-04): its places in it (the chamber, the sit in the mouth, the display on the rim, hiding a block
 * down) and its moves between them, each a clip made by {@code tools/spider_burrow_clips.py} (or Neon's warning) in the
 * burrow's own frame (the hole's middle at the ground, facing away from the chamber), the very clips the user approved on
 * the page "The Spider at Home".
 * <p>
 * In the burrow the clip alone places the spider: it is drawn with its root at the hole's middle, turned the burrow's way,
 * whatever its box does ({@link SmallCreature#pinnedRoot}), so one clip follows on from the last with no jump, as on the
 * page. Its slim box ({@link KingBaboonSpiderEntity#DEN_BOX}) rides the body's middle along the clip's own place note, so
 * a player hits what they see; no route planning, no pushing, no falling and no suffocation while in it (Minecraft's
 * {@code noPhysics}).
 * <p>
 * <b>Its heading in the mouth</b> (the clips plan's step 5, 2026-12-04): each clip's place note carries its own heading,
 * and a clip may be played turned about the hole's middle ({@link #rot}), worked out from where the last one left it
 * ({@link #set}): the sit made at 0, 30 and 60 degrees turned by quarters gives every heading in 30-degree steps, the
 * twists step between them, the dives from each heading end square to the shaft, the display turns 30 degrees at a time.
 * Some moves need a heading: the pop and the sink a quarter (the mouth repeats every quarter turn: my pick, the plan had
 * the burrow's own only), the way down, out and the push out the burrow's own, the dive from the display the burrow's or
 * its opposite (the shaft opens to the chamber); before one it twists there first.
 * <p>
 * Its day (all my picks; animals are fun first): down in its chamber by day; up its shaft at 18:00 to sit in the mouth;
 * from 19:00, hungry (nothing caught tonight), out over the rim to search ({@link KingBaboonSpiderEntity}'s burrow goal)
 * for {@link #SEARCH_FOR}, then home: down head first, round in the chamber, back up to sit; at 5:30 it backs down from
 * the sit. Home with prey in its jaws (the hunt plan's C2), it goes down with it held as its carry holds it
 * ({@code carry_down}), eats it on the chamber's floor for {@link KingBaboonSpiderEntity#EAT_TICKS} ({@code chamber_eat},
 * the prey drawn in its jaws till it is gone), turns round and comes up to sit in the mouth fed: it hunts no more that
 * night. What it could not eat, the hard bits chewed into a ball (the bolus, the hunt plan's C3), it holds in its jaws
 * till it is up, then pushes out over the rim onto the silk ({@code push_out}) before it sits: left at the clip's "drop"
 * mark as remains ({@link RemainsEntity.Kind#BOLUS}), which draw crickets. Made at its jaws' size (its own). A spider
 * unloaded in the middle of a move comes back where it was in it, and plays on.
 * <p>
 * <b>In the mouth</b> (the hunt plan's A3, the clips plan's step 5; first come first): hurt below half or by what it
 * cannot reach, or a buffalo or hippo beside the hole, and it dives a block down rear first ({@code mouth_bolt}), stays till
 * nothing has come within 5 blocks for 30 s and comes back up slowly ({@code mouth_peek}); a tap on the silk, anything
 * stepping on it, a survival player within its fangs' reach a second or a hit within it, and it lunges out at it
 * ({@code mouth_lunge}, a heart and 4 s of poison at its strike mark), at most once every 2 s; a player or an animal as big
 * as a warthog within 3 blocks (a crouching player 1.5) and it pops up into its display on the rim ({@code mouth_pop},
 * {@code mouth_threat_hold} with a rasp at each rasp mark), turning 30 degrees at a time to keep facing it, striking from
 * it ({@code mouth_threat_lunge}) or diving from it ({@code mouth_threat_bolt}), and sinks back ({@code mouth_sink}) once it
 * has gone; an insect moving within 3 blocks (never a still one) and it twists round to it and taps the silk toward it
 * ({@code mouth_feel}). Woken by day (a player or one as big as a warthog standing within 1.5 blocks of the mouth for 2 s)
 * it comes up its shaft at twice its pace to defend its burrow.
 * <p>
 * <b>Prey at its mouth</b> (2026-12-05, the user's pick "strike and drag down": a cricket put by its burrow was left
 * alone): sitting, fed or not, its prey ({@link SpiderHunt#isPrey}) within its fangs' reach of the mouth and it twists to
 * face it and strikes ({@code mouth_lunge}); at the strike mark it seizes it, dead in its jaws (a catch that lets its prey
 * go, the shield bug's stink: bitten, the bug runs, and that kind is left alone tonight), back in the sit it twists to the
 * burrow's way and drags it down rear first ({@code shaft_back_down}), eats it in its chamber lying as it rests
 * ({@code chamber_rest}, out of sight: no turn round and back) and comes up again at its hour, its bolus first. By day an
 * insect it would take walking on its silk wakes it at once (the threads carry its footsteps) and up it comes at the same
 * pace as for a player; up by day, it stays in the mouth till no such insect has moved within 3 blocks for 30 s.
 * <p>
 * <b>Digging its burrow</b> (the dig plan's step 4 part B, 2026-12-05): the dig's clips are played here too, as one more
 * kind ({@link #DIG}), each handed straight on to the next ({@link #join}); what it does at each is {@link SpiderDigging}'s.
 */
public final class SpiderDen {
    /** Its clips in the burrow by kind (the first of each kind's names; the sit's, the twists' and the others' turned names below). */
    static final String[] CLIPS = {"chamber_rest", "shaft_up", "mouth_sit", "mouth_climb_out", "shaft_down", "turn_round",
            "shaft_back_down", "carry_down", "chamber_eat", "push_out", "mouth_turn_left", "mouth_feel", "mouth_pop",
            "mouth_threat_hold", "mouth_threat_turn_left", "mouth_sink", "mouth_lunge", "mouth_threat_lunge", "mouth_bolt",
            "mouth_peek", "dig_down_0"};
    public static final byte OUT = -1, REST = 0, UP = 1, SIT = 2, CLIMB_OUT = 3, DOWN = 4, TURN = 5, BACK_DOWN = 6,
            CARRY_DOWN = 7, EAT = 8, PUSH_OUT = 9, TWIST = 10, FEEL = 11, POP = 12, HOLD = 13, THREAT_TURN = 14, SINK = 15,
            LUNGE = 16, THREAT_LUNGE = 17, BOLT = 18, PEEK = 19, DIG = 20;
    /** Each kind's plain name (the film's and the about line's: the clip's own name tells which of its turned ones). */
    static final String[] KINDS = {"rest", "up", "sit", "climb_out", "down", "turn", "back_down", "carry_down", "eat", "push_out",
            "twist", "feel", "pop", "hold", "threat_turn", "sink", "lunge", "threat_lunge", "bolt", "peek", "dig"};
    /** The sit, its tap, its strike and its twists made at 0, 30 and 60 degrees; its dives from 0 to 150 degrees. */
    static final String[] SITS = {"mouth_sit", "mouth_sit_30", "mouth_sit_60"},
            FEELS = {"mouth_feel", "mouth_feel_30", "mouth_feel_60"},
            LUNGES = {"mouth_lunge", "mouth_lunge_30", "mouth_lunge_60"},
            LEFTS = {"mouth_turn_left", "mouth_turn_left_30", "mouth_turn_left_60"},
            RIGHTS = {"mouth_turn_right", "mouth_turn_right_30", "mouth_turn_right_60"},
            BOLTS = {"mouth_bolt", "mouth_bolt_30", "mouth_bolt_60", "mouth_bolt_90", "mouth_bolt_120", "mouth_bolt_150"};
    /** The mark in {@code push_out} where its fangs let the bolus go; its strikes' mark; the display's rasps. */
    static final String DROP = "drop", STRIKE = "strike";
    static final String[] RASPS = {"rasp_1", "rasp_2", "rasp_3"};

    /** Up at 18:00, out hungry from 19:00, down at 5:30 (Minecraft's scale: 0 is 6:00, 1000 an hour). */
    static final long UP_AT = 12000L, OUT_AT = 13000L, DOWN_AT = 23500L;
    /** It searches this long (game ticks: 3 hours) before it goes home with nothing. */
    static final long SEARCH_FOR = 3000L;
    /** A model px of the clips, in blocks (the spider drawn at 0.35, a game px a sixteenth of a block). */
    static final double PX = KingBaboonSpiderEntity.MODEL_SCALE / 16.0;
    /** Where it starts its way down and ends its way out: on the silk this far from the hole's middle (model px, the clips' RIM_X). */
    static final double RIM_PX = 30.0;
    /** Its burrow is looked over this often (ticks): broken, it is out. */
    static final int CHECK_EVERY = 20;
    /** It faces a thing when within this of it (degrees: half a twist). */
    static final float FACING = 15.0F;
    /** Its fangs reach this far from the hole's middle out of the mouth (blocks at size 1: its strike mark, 0.45, and a little). */
    static final double LUNGE_REACH = 0.75;
    /**
     * Its strike lands on what is this near its strike mark (blocks; my pick): a player at the edge of its reach is hit
     * from the display too (its mark there 0.36 out, the sit's 0.45).
     */
    static final double STRIKE_REACH = 0.45;
    /** A survival player within its reach this long (ticks) gets the strike; a strike at most this often (ticks: 2 s). */
    static final int STRIKE_AFTER = 20, STRIKE_EVERY = 40;
    /** An insect moving within this many blocks of the hole is felt; it taps toward one at most this often (ticks). */
    static final double FEEL_REACH = 3.0;
    static final int FEEL_EVERY = 60;
    /** Hiding, it comes back up once nothing has come within this many blocks for this long (ticks: 30 s). */
    static final double QUIET_REACH = 5.0;
    public static final int QUIET_FOR = 600;
    /** Woken by day: one standing this near the mouth (blocks) this long (ticks), and up it comes at this pace. */
    public static final double WAKE_REACH = 1.5;
    public static final int WAKE_AFTER = 40;
    public static final float WAKE_RATE = 2.0F;
    /** Down by day it looks round its mouth only this often (ticks). */
    public static final int DAY_WATCH = 20;

    final KingBaboonSpiderEntity s;
    /** Its dig, while it digs its burrow ({@link #DIG}). */
    final SpiderDigging dig;
    /** Its burrow, or the one it digs (null: none). */
    @Nullable
    SpiderBurrow.Site site;
    /** What it plays in the burrow ({@link #OUT}: out of it): its kind and its clip's name (synced). */
    byte clip = OUT;
    String name = CLIPS[REST];
    /** Its clip turned this far about the hole's middle (degrees in the clips' frame: + to the spider's right; synced). */
    float rot;
    /** How fast its clip plays (1; up its shaft woken by day, {@link #WAKE_RATE}). */
    float rate = 1.0F;
    /** The game tick its clip started (its blend in, then the clip). */
    long start;
    /** The night it went out on and the night it was fed (nights counted from 18:00; none: {@link Long#MIN_VALUE}). */
    long searchedNight = Long.MIN_VALUE, fedNight = Long.MIN_VALUE;
    /** The shared day clock as it last saw it (Minecraft's day time, counted on past a day): {@link #watchClock}. */
    long clock = Long.MIN_VALUE;
    /** Out searching until this game tick. */
    long searchUntil;
    /** The bolus it holds in its jaws, at this size (0: none; synced, the players' side draws it). */
    float bolus;

    // its watch in the mouth (server only, not saved: a reload starts it afresh)
    /** Hurt badly or by what it cannot reach: it dives. */
    boolean hurtBad;
    /** What it strikes at next (a tap, a hit, one stepping on its silk), and what its strike now aims at. */
    @Nullable
    Entity strikeAt, aim;
    /** It may strike again, and tap again, from these game ticks. */
    long strikeReady, feelReady;
    /** The nearest prey within its fangs' reach of the mouth (its watch's, every 4 ticks; null: none). */
    @Nullable
    PreyInsect within;
    /** The game tick prey last moved within {@link #FEEL_REACH} of the mouth (up by day, it stays up for it a while). */
    long stirredAt = Long.MIN_VALUE;
    /** How long a survival player has been within its reach, nothing has come near its hiding place, one has stood at its mouth by day. */
    int inReachFor, quietFor, wokenFor;
    /** Players' side: whether its clip followed on from one played to its end (handed on with no blend). */
    boolean handedOn;
    /** Its clip began the very tick the last one ended, on from its last frame with no hold ({@link #join}; synced). */
    boolean joined;

    SpiderDen(KingBaboonSpiderEntity s) {
        this.s = s;
        this.dig = new SpiderDigging(this);
    }

    /** Its dig (digging its burrow, the ball of soil it carries). */
    public SpiderDigging dig() {
        return dig;
    }

    // --- asking (both sides: the client reads what the server synced) ------------------------------------------------

    /** Whether it is in its burrow (drawn and placed by its clip there). */
    public boolean inside() {
        return site != null && clip != OUT;
    }

    @Nullable
    public SpiderBurrow.Site site() {
        return site;
    }

    public byte clip() {
        return clip;
    }

    /** Its clip's name in the burrow (null: out). */
    @Nullable
    public String clipName() {
        return inside() ? name : null;
    }

    /** Its clip's kind by name ("twist", "feel", "pop", ...; "" out). */
    public String kindName() {
        return inside() && clip >= 0 && clip < KINDS.length ? KINDS[clip] : "";
    }

    /** The hole's middle at the ground: where its root is drawn in the burrow (blocks). */
    public Vec3 anchor() {
        BlockPos m = site.mouth();
        return new Vec3(m.getX() + 0.5, m.getY() + 1.0, m.getZ() + 0.5);
    }

    /** The burrow's heading: away from the chamber (Minecraft's yaw). */
    public float yaw() {
        return site.chamber().getOpposite().toYRot();
    }

    /**
     * A point of the burrow's frame (model px: x to the spider's left as its clips have it, y up, z back, the way it faces
     * being -z) in the world (blocks). GeckoLib draws a clip's root x to the model's left (its renderer, checked against
     * {@code SmallCreatureModel.pinned} 2026-12-04): the clips before the turned sits all had x 0, and this had it to the
     * right.
     */
    Vec3 world(double x, double y, double z) {
        Direction away = site.chamber().getOpposite();
        double fx = away.getStepX(), fz = away.getStepZ();
        double lx = fz, lz = -fx;                     // (its left, facing f)
        Vec3 a = anchor();
        return new Vec3(a.x + (-z * fx + x * lx) * PX, a.y + y * PX, a.z + (-z * fz + x * lz) * PX);
    }

    /** Where it stands on the silk to go down, and where it stands after coming out (blocks: the ground's top). */
    public Vec3 rim() {
        return world(0.0, 0.0, -RIM_PX);
    }

    /** How many ticks into its clip it is (below 0 while its clip is eased into; at its own pace). */
    public double ticks(double gameTime) {
        return (gameTime - start) * rate - SmallCreature.BLEND;
    }

    /** The night counted from 18:00 (each runs from one 18:00 to the next; at its burrow, or where it is with none). */
    long night() {
        return Math.floorDiv(Colony.dayTimeAt(s.level(), site != null ? site.mouth() : s.blockPosition()) - UP_AT, 24000L);
    }

    /**
     * The clock set back ({@code /time set} puts it back to the first day's hour): the nights are counted afresh, so the
     * one it searched, fed or spat on is forgotten, else the same number come again kept it in all night (R16-3).
     */
    private void watchClock() {
        long now = Colony.dayTimeAt(s.level(), site != null ? site.mouth() : s.blockPosition());
        if (now < clock) {
            forgetNights();
        }
        clock = now;
    }

    /** No night searched, fed or spat on. */
    void forgetNights() {
        searchedNight = fedNight = s.spatNight = Long.MIN_VALUE;
    }

    /** The time of day at its burrow, or where it is with none (Minecraft's scale). */
    long dayTime() {
        return Math.floorMod(Colony.dayTimeAt(s.level(), site != null ? site.mouth() : s.blockPosition()), 24000L);
    }

    /** Whether it is its time to be up (18:00 to 5:30). */
    boolean upTime() {
        long t = dayTime();
        return t >= UP_AT && t < DOWN_AT;
    }

    /** Whether it goes out now: hungry (nothing caught tonight), from 19:00, not yet out tonight. */
    boolean goesOut() {
        long t = dayTime(), n = night();
        return t >= OUT_AT && t < DOWN_AT && fedNight != n && searchedNight != n;
    }

    /**
     * Whether it holds its bolus in its jaws at this game time (both sides): from its meal's end till its fangs let it
     * go in {@code push_out}.
     */
    public boolean holdsBolus(double gameTime) {
        if (!inside() || bolus <= 0.0F) {
            return false;
        }
        Clips.Mark drop = clip == PUSH_OUT ? s.clips().mark(name, DROP) : null;
        return drop == null || ticks(gameTime) < drop.tick();
    }

    /** Its bolus's size (0: none). */
    public float bolus() {
        return bolus;
    }

    /** Its heading in the mouth now (degrees in the clips' frame: + to its right; the burrow's own way 0). */
    public float heading() {
        return headingAt(ticksNow());
    }

    /** Its heading this many ticks into its clip. */
    float headingAt(double t) {
        float[] p = at(name, t);
        return Mth.wrapDegrees((p == null ? 0.0F : p[3]) + rot);
    }

    /** Its heading in the world (Minecraft's yaw): the clips' frame turns as Minecraft's yaw does. */
    public float worldYaw() {
        return Mth.wrapDegrees(yaw() + heading());
    }

    /** The heading in the clips' frame that faces this thing from the hole's middle. */
    float headingTo(Entity e) {
        Vec3 a = anchor();
        float w = (float) (Mth.atan2(-(e.getX() - a.x), e.getZ() - a.z) * Mth.RAD_TO_DEG);
        return Mth.wrapDegrees(w - yaw());
    }

    /** Which of its 12 sit headings this heading is (0 the burrow's way, each one 30 degrees further to its left). */
    static int sitIndex(float heading) {
        return Math.floorMod(Math.round(-heading / 30.0F), 12);
    }

    /** How fast its clip plays (1; woken by day up its shaft, {@link #WAKE_RATE}). */
    public float rate() {
        return rate;
    }

    /** Out searching, it goes home this many ticks from now (the tests'). */
    public void searchFor(long ticks) {
        searchUntil = s.level().getGameTime() + ticks;
    }

    /** How many ticks into its clip it is now (server; below 0 while it is eased into). */
    public double ticksNow() {
        return ticks(s.level().getGameTime());
    }

    // --- doing (server) ------------------------------------------------------------------------------------------------

    /** Puts it in its burrow, playing this clip from its start, the burrow's own way. */
    void enter(SpiderBurrow.Site site, byte clip) {
        this.site = site;
        this.clip = OUT;
        set(clip, CLIPS[clip]);
        s.home = site.mouth().above();
    }

    /** Plays this kind of clip by its first name (or {@link #OUT}: out of it, where its box stands). */
    void set(byte clip) {
        set(clip, clip == OUT ? name : CLIPS[clip]);
    }

    /**
     * Plays this clip from its start, turned on from where the last one left it: its heading then, to the 30 degrees,
     * less the new clip's own first heading (out of the burrow before it: unturned).
     */
    void set(byte clip, String name) {
        long now = s.level().getGameTime();
        if (clip != OUT) {
            // (from outside the burrow every clip is played its own way: the way down starts on the rim facing the hole)
            float[] first = at(name, 0.0);
            rot = inside() ? Mth.wrapDegrees(Math.round(headingAt(ticks(now)) / 30.0F) * 30.0F - (first == null ? 0.0F : first[3])) : 0.0F;
            if (Math.abs(rot + 180.0F) < 0.01F) {
                rot = 180.0F;                            // (one way of writing half round, for the players' side alike)
            }
            this.name = name;
        }
        this.clip = clip;
        start = now;
        rate = 1.0F;
        joined = false;
        s.denChanged();
    }

    /**
     * Plays this clip on from the last one's end with no hold (a dig's clips: each one's first frame is the last one's
     * last), unturned (the dig's clips all share the burrow's frame), at this pace: started as far back as the hold every
     * new clip begins with ({@link SmallCreature#BLEND}), so it is at its first frame at once.
     */
    void join(byte clip, String name, float rate) {
        this.clip = clip;
        this.name = name;
        this.rate = rate;
        rot = 0.0F;
        start = s.level().getGameTime() - Math.round(SmallCreature.BLEND / Math.max(0.1F, rate));
        joined = true;
        s.denChanged();
    }

    /** Forgets its burrow (broken): out where it is, living as one with none. */
    void lose() {
        site = null;
        clip = OUT;
        s.denChanged();
    }

    /** Tapped on its silk by this one (a player hitting the threads): it strikes out at it. */
    public void tapped(Entity by) {
        if (inside() && (clip == SIT || clip == HOLD || clip == TWIST || clip == FEEL || clip == THREAT_TURN)) {
            strikeAt = by;
        }
    }

    /** Hurt in its burrow by this (null: nothing it knows): badly, or out of its reach, it dives; else it strikes back. */
    void hurt(@Nullable Entity by, boolean direct) {
        if (clip == DIG) {
            return;                                      // (digging: the dig's life, part D, says what it does)
        }
        if (clip == REST && !covered()) {
            set(UP);                                     // (found in its chamber, dug in to from the side: up at once, R20-61)
            rate = WAKE_RATE;
            s.denChanged();
        }
        boolean reachable = by != null && direct && near(by, LUNGE_REACH * size() + 0.5);
        if (s.getHealth() < s.getMaxHealth() * KingBaboonSpiderEntity.FLEE_BELOW || !reachable) {
            hurtBad = true;
        } else {
            strikeAt = by;
        }
    }

    /**
     * Its tick in the burrow (server): its box on the clip's place, the next clip when one ends, its day and its watch in
     * the mouth. False when it is not in its burrow (its own mind runs).
     */
    boolean tick() {
        watchClock();
        if (!inside()) {
            return false;
        }
        if (clip != DIG && s.tickCount % CHECK_EVERY == 0 && !SpiderBurrow.whole(s.level(), site)) {
            loseHere();
            return false;
        }
        double t = ticks(s.level().getGameTime());
        place(name, t);
        if (clip == DIG) {
            return dig.tick(t);                          // (its own blocks looked over there: the dig's, not a whole burrow)
        }
        int length = s.clips().ticks(name);
        boolean done = !s.clips().loops(name) && t >= length;
        switch (clip) {
            case REST -> {
                if (covered()) {
                    wokenFor = 0;                        // something stands over its hole: it waits down here
                } else if (upTime()) {
                    set(UP);                             // (fed tonight, it sits in the mouth and goes out no more)
                } else if (woken()) {
                    set(UP);
                    rate = WAKE_RATE;                    // woken by day: up fast to defend its burrow
                    s.denChanged();
                }
            }
            case SIT -> sit();
            case UP -> {
                if (done) {
                    if (bolus > 0.0F) {
                        set(PUSH_OUT);                   // (fed: first the bolus out)
                    } else {
                        sitDown();
                    }
                }
            }
            case PUSH_OUT -> {
                Clips.Mark drop = s.clips().mark(name, DROP);
                if (bolus > 0.0F && (drop == null || t >= drop.tick())) {
                    dropBolus(drop);
                }
                if (done) {
                    sitDown();
                }
            }
            case BACK_DOWN -> {
                if (done) {
                    if (s.carrying()) {
                        set(EAT, CLIPS[REST]);           // (dragged down from the mouth: it eats lying as it rests)
                    } else {
                        set(REST);
                    }
                }
            }
            case TURN -> {
                if (done) {
                    set(REST);
                }
            }
            case DOWN -> {
                if (done) {
                    set(TURN);
                }
            }
            case CARRY_DOWN -> {
                if (done) {
                    set(EAT);
                }
            }
            case EAT -> {
                if (t >= KingBaboonSpiderEntity.EAT_TICKS || !s.carrying()) {
                    s.eat();                             // (its prey gone, it is fed tonight)
                    // carried down head first it turns round to come up; dragged down rear first it faces up already
                    set(name.equals(CLIPS[REST]) ? REST : TURN);
                }
            }
            case CLIMB_OUT -> {
                if (done) {
                    searchedNight = night();
                    searchUntil = s.level().getGameTime() + SEARCH_FOR;
                    out();
                    set(OUT);
                    return false;
                }
            }
            case TWIST, FEEL, SINK, PEEK -> {
                if (done) {
                    sitDown();
                }
            }
            case LUNGE -> {
                strike(t);
                if (done) {
                    sitDown();
                }
            }
            case POP, THREAT_TURN -> {
                if (done) {
                    set(HOLD);
                }
            }
            case THREAT_LUNGE -> {
                strike(t);
                if (done) {
                    set(HOLD);
                }
            }
            case HOLD -> hold(t);
            case BOLT -> {
                if (done) {
                    hide();
                }
            }
            default -> {
            }
        }
        return true;
    }

    /**
     * Whether something stands over its hole ({@link SpiderBurrow#covered}) or on the one square it climbs out onto, or
     * that square's ground is gone (review R20-21: it came out into the block and could never go home again): it keeps to
     * its chamber till that is put right.
     */
    boolean covered() {
        if (SpiderBurrow.covered(s.level(), site)) {
            return true;
        }
        BlockPos rim = site.guardAt().relative(site.chamber().getOpposite());
        if (!com.antcolonies.colony.LandReady.at(s.level(), rim)) {
            return false;
        }
        VoxelShape on = s.level().getBlockState(rim).getCollisionShape(s.level(), rim);
        VoxelShape floor = s.level().getBlockState(rim.below()).getCollisionShape(s.level(), rim.below());
        return !on.isEmpty() && on.max(Direction.Axis.Y) >= 0.5 || floor.isEmpty() || floor.max(Direction.Axis.Y) < 0.5;
    }

    /** Sits in the mouth at the heading it is at now (its nearest of the 12). */
    private void sitDown() {
        int k = sitIndex(Math.round(heading() / 30.0F) * 30.0F);
        set(SIT, SITS[k % 3]);
    }

    /** Its turned sit's number (0, 1 or 2: made at 0, 30 or 60 degrees) at its heading now. */
    private int variant() {
        return sitIndex(heading()) % 3;
    }

    /**
     * In the mouth: dive, down with its prey, strike, warn, strike at prey in reach, its day's moves, then a tap toward
     * an insect on the move (first come first).
     */
    private void sit() {
        long now = s.level().getGameTime();
        watchMouth();
        if (hurtBad || heavyBeside()) {
            bolt();
            return;
        }
        if (s.carrying() || covered()) {
            if (!twistToward(0.0F, 1.0F)) {
                set(BACK_DOWN);                          // its prey in its jaws: down with it (only the burrow's way: the shaft);
                                                         // or its hole covered over: down out of the way
                rate = WAKE_RATE;                        // quickly, before anything takes it (my pick, BUGS 589)
                s.denChanged();
            }
            return;
        }
        Entity target = strikeTarget(now);
        if (target != null) {
            if (!twistToward(headingTo(target))) {
                aim = target;
                strikeAt = null;
                strikeReady = now + STRIKE_EVERY;
                set(LUNGE, LUNGES[variant()]);
            }
            return;
        }
        if (s.threat != null) {
            float h = heading();
            if (Math.abs(Mth.wrapDegrees(h - Math.round(h / 90.0F) * 90.0F)) > 1.0F) {
                // (the pop is made from the straight sit: to the quarter on the threat's side first)
                float off = Mth.wrapDegrees(headingTo(s.threat) - h);
                twist(off < 0.0F);
            } else {
                set(POP);
            }
            return;
        }
        PreyInsect prey = now >= strikeReady ? preyInReach() : null;
        if (prey != null) {
            if (!twistToward(headingTo(prey))) {
                aim = prey;
                strikeReady = now + STRIKE_EVERY;
                set(LUNGE, LUNGES[variant()]);
            }
            return;
        }
        // (up by day for prey on the move, it waits for it; else down again)
        if (!upTime() && stirredAt + QUIET_FOR <= now || goesOut()) {
            if (!twistToward(0.0F, 1.0F)) {
                set(upTime() ? CLIMB_OUT : BACK_DOWN);  // (both only the burrow's own way: the shaft, the rim)
            }
            return;
        }
        Entity insect = now >= feelReady ? movingInsect() : null;
        if (insect != null && !twistToward(headingTo(insect))) {
            feelReady = now + FEEL_EVERY;
            set(FEEL, FEELS[variant()]);
        }
    }

    /**
     * Its display on the rim: dive, strike, keep facing its threat, sink once it has gone (first come first); a rasp at
     * each of the clip's rasp marks.
     */
    private void hold(double t) {
        long now = s.level().getGameTime();
        int length = s.clips().ticks(name);
        int tick = length > 0 ? Math.floorMod((int) Math.floor(t), length) : -1;
        for (String rasp : RASPS) {
            Clips.Mark m = s.clips().mark(name, rasp);
            if (m != null && m.tick() == tick && t >= 0.0) {
                s.playSound(SoundEvents.SPIDER_AMBIENT, 0.35F, 1.7F + s.getRandom().nextFloat() * 0.2F);
            }
        }
        watchMouth();
        float h = heading();
        if (hurtBad || heavyBeside()) {
            // (the dive from the display is made at the burrow's way: its shaft opens to the chamber, so at it or its
            // opposite; else to the nearer of the two first)
            float to = Math.abs(Mth.wrapDegrees(h)) <= 90.0F ? 0.0F : 180.0F;
            if (!threatTurnToward(to, 1.0F)) {
                hurtBad = false;
                set(BOLT, "mouth_threat_bolt");
            }
            return;
        }
        boolean covered = covered();                     // (something put over the hole: down out of it)
        Entity target = covered ? null : strikeTarget(now);
        if (target != null) {
            if (!threatTurnToward(headingTo(target), FACING)) {
                aim = target;
                strikeAt = null;
                strikeReady = now + STRIKE_EVERY;
                set(THREAT_LUNGE);
            }
            return;
        }
        if (s.threat != null && !covered) {
            threatTurnToward(headingTo(s.threat), FACING);
            return;
        }
        // gone: back down into the sit, from a quarter (the sink ends in the straight sit)
        if (!threatTurnToward(Math.round(h / 90.0F) * 90.0F, 1.0F)) {
            set(SINK);
        }
    }

    /** Hiding a block down: up again slowly once nothing has come near for {@link #QUIET_FOR}. */
    private void hide() {
        if ((s.tickCount + s.getId()) % 4 == 0) {      // (heavyBeside's ticks)
            boolean near = hurtBad || heavyBeside() || covered();
            for (Entity e : s.level().getEntities(s, new AABB(anchor(), anchor()).inflate(QUIET_REACH, 3.0, QUIET_REACH))) {
                near |= s.threatReach(e) > 0.0 && near(e, QUIET_REACH);
            }
            hurtBad = false;
            quietFor = near ? 0 : quietFor + 4;
        }
        if (quietFor >= QUIET_FOR) {
            quietFor = 0;
            set(PEEK);
        }
    }

    /** Dives a block down rear first from its sit, square to the shaft (its dive made from its heading). */
    private void bolt() {
        hurtBad = false;
        strikeAt = null;
        quietFor = 0;
        int k = sitIndex(heading());
        set(BOLT, BOLTS[k % 6]);
    }

    /** A twist to its left (its heading going down) or right. */
    private void twist(boolean left) {
        int v = variant();
        set(TWIST, left ? LEFTS[v] : RIGHTS[v]);
    }

    /** Twists toward this heading if it is more than half a twist off it; true when it twists. */
    private boolean twistToward(float heading) {
        return twistToward(heading, FACING);
    }

    private boolean twistToward(float heading, float within) {
        float off = Mth.wrapDegrees(heading - heading());
        if (Math.abs(off) <= within) {
            return false;
        }
        twist(off < 0.0F);
        return true;
    }

    /** In its display, turns 30 degrees toward this heading if it is more than {@code within} off it; true when it turns. */
    private boolean threatTurnToward(float heading, float within) {
        float off = Mth.wrapDegrees(heading - heading());
        if (Math.abs(off) <= within) {
            return false;
        }
        set(THREAT_TURN, off < 0.0F ? "mouth_threat_turn_left" : "mouth_threat_turn_right");
        return true;
    }

    /** Its size (its jaws' reach and its clips' marks scale with it). */
    private double size() {
        return Mth.clamp(s.getScale(), 0.5, 1.2);
    }

    /** Whether this thing's box comes within this many blocks of the hole's middle (over the ground). */
    private boolean near(Entity e, double reach) {
        Vec3 a = anchor();
        AABB box = e.getBoundingBox();
        double nx = Mth.clamp(a.x, box.minX, box.maxX) - a.x, nz = Mth.clamp(a.z, box.minZ, box.maxZ) - a.z;
        return nx * nx + nz * nz <= reach * reach && box.maxY > a.y - 1.0 && box.minY < a.y + 2.0;
    }

    /** Its watch round the mouth (every 4 ticks): one stepping on its silk is struck at; a survival player kept in reach too. */
    private void watchMouth() {
        if ((s.tickCount + s.getId()) % 4 != 0) {
            return;
        }
        boolean inReach = false;
        BlockPos ring = site.guardAt();
        for (Entity e : s.level().getEntities(s, new AABB(ring).inflate(1.5, 1.0, 1.5))) {
            if (!(e instanceof LivingEntity) || e instanceof SmallCreature || !e.isAlive() || e instanceof Player p && p.isSpectator()) {
                continue;
            }
            BlockPos feet = e.blockPosition();
            if (strikeAt == null && e.onGround() && feet.getY() == ring.getY() && !feet.equals(ring)
                    && Math.abs(feet.getX() - ring.getX()) <= 1 && Math.abs(feet.getZ() - ring.getZ()) <= 1
                    && s.level().getBlockState(feet).is(com.antcolonies.savanna.registry.SpiderBurrowBlocks.SPIDER_SILK.get())) {
                strikeAt = e;                            // a foot on its silk
            }
            if (e instanceof Player p && !p.isCreative() && near(p, LUNGE_REACH * size())) {
                inReach = true;
                if (inReachFor + 4 >= STRIKE_AFTER && strikeAt == null) {
                    strikeAt = p;
                }
            }
        }
        inReachFor = inReach ? inReachFor + 4 : 0;
        // the prey round its mouth: the nearest within its fangs' reach, and whether any moves within its feel
        within = null;
        double best = Double.MAX_VALUE;
        Vec3 a = anchor();
        for (PreyInsect p : s.level().getEntitiesOfClass(PreyInsect.class, new AABB(a, a).inflate(FEEL_REACH, 2.0, FEEL_REACH))) {
            if (!SpiderHunt.isPrey(s, p)) {
                continue;
            }
            if (stirring(p) && near(p, FEEL_REACH)) {
                stirredAt = s.level().getGameTime();
            }
            double d = p.distanceToSqr(a);
            if (d < best && near(p, LUNGE_REACH * size())) {
                best = d;
                within = p;
            }
        }
    }

    /** What it strikes at now, if it may (alive, still near, its last strike 2 s ago); null: nothing. */
    @Nullable
    private Entity strikeTarget(long now) {
        Entity t = strikeAt;
        if (t == null) {
            return null;
        }
        if (!t.isAlive() || t.isRemoved() || !near(t, FEEL_REACH)) {
            strikeAt = null;
            return null;
        }
        return now >= strikeReady ? t : null;
    }

    /** Its strike lands at its clip's strike mark on what it aims at, if that is there: a heart, and poison on a player. */
    private void strike(double t) {
        Clips.Mark m = s.clips().mark(name, STRIKE);
        Entity target = aim;
        if (m == null || target == null || Math.floor(t) != m.tick()) {
            return;
        }
        aim = null;
        s.playSound(SoundEvents.SPIDER_STEP, 0.5F, 1.4F);
        if (!(target instanceof LivingEntity victim) || !victim.isAlive()) {
            return;
        }
        float[] root = at(name, m.tick());
        double k = size();
        double rx = root == null ? 0.0 : root[0], ry = root == null ? 0.0 : root[1], rz = root == null ? 0.0 : root[2];
        double[] p = turned(rx + k * (m.x() - rx), ry + k * (m.y() - ry), rz + k * (m.z() - rz));
        Vec3 tip = world(p[0], p[1], p[2]);
        if (victim.getBoundingBox().inflate(STRIKE_REACH).contains(tip)) {
            if (victim instanceof PreyInsect prey && SpiderHunt.isPrey(s, prey)) {
                seize(prey);
                return;
            }
            if (victim instanceof SmallCreature bug && bug.gripped()) {
                return;                                  // (driver ants have just bitten it: a blow would knock it out of their jaws)
            }
            float damage = (float) (KingBaboonSpiderEntity.BITE_DAMAGE * k);
            if (victim.hurt(s.damageSources().mobAttack(s), damage) && victim instanceof Player) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, KingBaboonSpiderEntity.POISON_TICKS, 0), s);
            }
        }
    }

    /**
     * Its strike lands on prey: seized, dead in its jaws (drawn there; it drags it down from its sit); or, a catch that lets
     * its prey go (the shield bug's stink, its catch with no {@code dead} beat), bitten: the bug stinks and runs, and the
     * spider leaves its kind alone tonight.
     */
    private void seize(PreyInsect p) {
        if (SpiderHunt.kills(SpiderHunt.duetFor(s, p))) {
            p.killedBy(s);
            s.carry(p);
            return;
        }
        p.touched(s);
        p.flee(s.position());
        s.spat = p.model();
        s.spatNight = night();
    }

    /** The prey its watch found within its fangs' reach of the mouth, if it is still its prey and still there; or null. */
    @Nullable
    private PreyInsect preyInReach() {
        PreyInsect p = within;
        return p != null && SpiderHunt.isPrey(s, p) && near(p, LUNGE_REACH * size()) ? p : null;
    }

    /** Whether this insect is prey on the move (its footsteps on the silk). */
    private boolean stirring(Entity e) {
        return e instanceof SmallCreature c && SpiderHunt.isPrey(s, c) && (PreyInsect.moving(c) || c.walking());
    }

    /**
     * Whether a buffalo or a hippo ({@code SavannaTags.HEAVY_TREAD}; a lion's soft pads not) comes as near as it would rear
     * at one (its display's reach): the ground shakes, and it dives instead (2026-12-05, the film: a buffalo 1.9 blocks
     * off got the display; my pick, one reach for both).
     */
    private boolean heavyBeside() {
        if ((s.tickCount + s.getId()) % 4 != 0) {
            return false;
        }
        double most = KingBaboonSpiderEntity.THREAT_REACH;
        for (LivingEntity e : s.level().getEntitiesOfClass(LivingEntity.class, s.getBoundingBox().inflate(most, 2.0, most))) {
            if (e.isAlive() && e.getType().is(com.antcolonies.savanna.registry.SavannaTags.HEAVY_TREAD) && s.distanceTo(e) < s.threatReach(e)) {
                return true;
            }
        }
        return false;
    }

    /** The nearest small creature moving within {@link #FEEL_REACH} of the hole (a still one is not felt), or null. */
    @Nullable
    private Entity movingInsect() {
        if ((s.tickCount + s.getId()) % 4 != 0) {
            return null;
        }
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        Vec3 a = anchor();
        for (SmallCreature c : s.level().getEntitiesOfClass(SmallCreature.class, new AABB(a, a).inflate(FEEL_REACH, 2.0, FEEL_REACH))) {
            if (c == s || !c.isAlive() || c.held() || !(PreyInsect.moving(c) || c.walking())) {
                continue;
            }
            double d = c.distanceToSqr(a);
            if (d < FEEL_REACH * FEEL_REACH && d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    /** Whether one has stood at its mouth long enough by day to wake it (looked at every {@link #DAY_WATCH} ticks). */
    private boolean woken() {
        if ((s.tickCount + s.getId()) % DAY_WATCH != 0) {
            return false;
        }
        boolean there = false;
        for (Entity e : s.level().getEntities(s, new AABB(anchor(), anchor()).inflate(WAKE_REACH + 1.0, 2.0, WAKE_REACH + 1.0))) {
            if (stirring(e) && near(e, WAKE_REACH)) {
                wokenFor = 0;                            // prey walking on its silk: its footsteps wake it at once
                stirredAt = s.level().getGameTime();
                return true;
            }
            there |= (e instanceof Player p ? !p.isSpectator() : s.threatReach(e) > 0.0) && e.isAlive() && near(e, WAKE_REACH);
        }
        wokenFor = there ? wokenFor + DAY_WATCH : 0;
        if (wokenFor >= WAKE_AFTER) {
            wokenFor = 0;
            return true;
        }
        return false;
    }

    /** Its box on the body's middle at this many ticks into the clip (its note's place, turned; held at its ends). */
    private void place(String name, double t) {
        float[] p = at(name, t);
        if (p == null) {
            return;
        }
        double[] b = turned(p[4], p[5], p[6]);
        Vec3 at = world(b[0], b[1], b[2]);
        double half = s.getBbHeight() / 2.0;
        s.setPos(at.x, at.y - half, at.z);
        s.setDeltaMovement(Vec3.ZERO);
        float yaw = worldYaw();
        s.setYRot(yaw);
        s.yBodyRot = yaw;
        s.yHeadRot = yaw;
    }

    /** A point of the clips' frame turned by {@link #rot} about the hole's middle (as the clips turn their own). */
    double[] turned(double x, double y, double z) {
        if (rot == 0.0F) {
            return new double[] {x, y, z};
        }
        double r = rot * Mth.DEG_TO_RAD, c = Math.cos(r), sn = Math.sin(r);
        return new double[] {x * c + z * sn, y, -x * sn + z * c};
    }

    /**
     * A clip's own place at this many ticks into it (its note's row, straight from one tick to the next; held at its
     * ends; a loop's round and round): its root's x, y, z and y turn, its body's middle's x, y, z. Null: no note. Its
     * own, not turned by {@link #rot}.
     */
    @Nullable
    float[] at(String name, double t) {
        float[][] rows = s.clips().place(name);
        if (rows == null || rows.length == 0) {
            return null;
        }
        int last = rows.length - 1;
        if (s.clips().loops(name) && last > 0) {
            t = Math.floorMod((long) Math.floor(t), (long) last) + (t - Math.floor(t));
        }
        if (t <= 0) {
            return rows[0];
        }
        if (t >= last) {
            return rows[last];
        }
        int i = (int) Math.floor(t);
        float f = (float) (t - i);
        float[] a = rows[i], b = rows[i + 1], out = new float[a.length];
        for (int j = 0; j < a.length; j++) {
            out[j] = a[j] + (b[j] - a[j]) * f;
        }
        return out;
    }

    /** Drawing: its root's place and turn as {@link #at} has it, turned by {@link #rot} (the pinned frame's). */
    @Nullable
    float[] drawn(double t) {
        float[] p = at(name, t);
        if (p == null || rot == 0.0F) {
            return p;
        }
        double[] r = turned(p[0], p[1], p[2]);
        float[] out = p.clone();
        out[0] = (float) r[0];
        out[1] = (float) r[1];
        out[2] = (float) r[2];
        out[3] = p[3] + rot;
        return out;
    }

    /**
     * Where a mark of its clip is in the world (blocks): the clip's point, turned as its clip is, with its body drawn at its
     * own size about its root ({@code sized}: a point of its body, as its jaws) or as it stands (a point of the world: where
     * a ball lands, a thread's block).
     */
    Vec3 markPoint(Clips.Mark m, boolean sized) {
        return markPoint(name, m, sized);
    }

    /** The same for a mark of another of its clips (as that clip would play here now). */
    Vec3 markPoint(String clipName, Clips.Mark m, boolean sized) {
        float[] root = at(clipName, m.tick());
        double k = sized ? s.getScale() : 1.0;
        double rx = root == null ? 0.0 : root[0], ry = root == null ? 0.0 : root[1], rz = root == null ? 0.0 : root[2];
        double[] p = turned(rx + k * (m.x() - rx), ry + k * (m.y() - ry), rz + k * (m.z() - rz));
        return world(p[0], p[1], p[2]);
    }

    /**
     * Leaves its bolus where push_out lets it go: on the ground under the mark (the clip's point at size 1, its body
     * drawn at its own size about its root), or with no mark at its fang tips.
     */
    private void dropBolus(@Nullable Clips.Mark drop) {
        float size = bolus;
        bolus = 0.0F;
        s.denChanged();
        if (drop == null) {
            s.leaveBolus(size);
            return;
        }
        float[] root = at(name, drop.tick());
        double k = s.getScale();
        double rx = root == null ? 0.0 : root[0], ry = root == null ? 0.0 : root[1], rz = root == null ? 0.0 : root[2];
        double[] p = turned(rx + k * (drop.x() - rx), ry + k * (drop.y() - ry), rz + k * (drop.z() - rz));
        Vec3 w = world(p[0], p[1], p[2]);
        s.leaveBolusAt(new Vec3(w.x, anchor().y, w.z), size);
    }

    /** Out of the burrow on the silk where its way out ends, facing away from the hole. */
    private void out() {
        Vec3 at = rim();
        s.setPos(at.x, at.y, at.z);
        float yaw = yaw();
        s.setYRot(yaw);
        s.yBodyRot = yaw;
        s.yHeadRot = yaw;
    }

    /**
     * Its burrow broken: living as one with none, out where its box is, or beside the hole when it was under the ground
     * (the blocks round its chamber still stand: it was shut in there for good, R16-2) or over the hole, lifted out of any
     * block it is in (its bolus dropped there). Its home is there from now on, no longer over the hole (review R20-20: it
     * went down into the pit each night, and one two deep it never left).
     */
    void loseHere() {
        BlockPos over = s.blockPosition();
        if (s.getY() < anchor().y - 0.1 || over.getX() == site.mouth().getX() && over.getZ() == site.mouth().getZ()) {
            out();
        }
        Vec3 at = s.position();
        float held = bolus;
        bolus = 0.0F;
        lose();
        for (int up = 0; up < 4; up++) {
            if (s.level().noCollision(s, s.getBoundingBox().move(0, up, 0))) {
                s.setPos(at.x, at.y + up, at.z);
                break;
            }
        }
        s.home = s.blockPosition();
        if (held > 0.0F) {
            s.leaveBolus(held);
        }
    }

    // --- saving --------------------------------------------------------------------------------------------------------

    /** For saving: its nights; its burrow, its clip and how far into it (so it comes back where it was). */
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Searched", searchedNight);
        tag.putLong("Fed", fedNight);
        tag.putLong("SearchLeft", Math.max(0L, searchUntil - s.level().getGameTime()));
        if (site == null) {
            return tag;
        }
        tag.put("Mouth", NbtUtils.writeBlockPos(site.mouth()));
        tag.putString("Chamber", site.chamber().getSerializedName());
        tag.putByte("Clip", clip);
        tag.putString("Name", name);
        tag.putFloat("Rot", rot);
        tag.putFloat("Rate", rate);
        tag.putLong("Into", s.level().getGameTime() - start);
        tag.putFloat("Bolus", bolus);
        return tag;
    }

    void load(CompoundTag tag) {
        searchedNight = tag.contains("Searched") ? tag.getLong("Searched") : Long.MIN_VALUE;
        fedNight = tag.contains("Fed") ? tag.getLong("Fed") : Long.MIN_VALUE;
        searchUntil = s.level().getGameTime() + tag.getLong("SearchLeft");
        BlockPos mouth = NbtUtils.readBlockPos(tag, "Mouth").orElse(null);
        Direction chamber = Direction.byName(tag.getString("Chamber"));
        if (mouth == null || chamber == null || chamber.getAxis().isVertical()) {
            site = null;
            clip = OUT;
            return;
        }
        site = new SpiderBurrow.Site(mouth, chamber);
        clip = (byte) Mth.clamp(tag.getByte("Clip"), OUT, CLIPS.length - 1);
        name = tag.contains("Name") ? tag.getString("Name") : CLIPS[Math.max(0, clip)];
        if (s.clips().place(name) == null) {
            name = CLIPS[Math.max(0, clip)];             // (a clip gone from the file: its kind's first)
        }
        rot = tag.getFloat("Rot");
        rate = tag.contains("Rate") ? Math.max(0.1F, tag.getFloat("Rate")) : 1.0F;
        start = s.level().getGameTime() - tag.getLong("Into");
        bolus = tag.getFloat("Bolus");
    }

    /** What the players' side needs: its burrow, its clip, its turn, its pace and when it began. */
    CompoundTag synced() {
        CompoundTag tag = new CompoundTag();
        if (site == null) {
            return tag;
        }
        tag.putLong("Mouth", site.mouth().asLong());
        tag.putByte("Chamber", (byte) site.chamber().get2DDataValue());
        tag.putByte("Clip", clip);
        tag.putString("Name", name);
        tag.putFloat("Rot", rot);
        tag.putFloat("Rate", rate);
        tag.putLong("Start", start);
        tag.putFloat("Bolus", bolus);
        tag.putBoolean("Joined", joined);
        return tag;
    }

    /** The players' side: what the server synced (and whether its new clip followed on from one played to its end). */
    void read(CompoundTag tag) {
        if (!tag.contains("Mouth")) {
            site = null;
            clip = OUT;
            return;
        }
        String was = inside() ? name : null;
        long wasStart = start;
        double wasRate = rate;
        site = new SpiderBurrow.Site(BlockPos.of(tag.getLong("Mouth")), Direction.from2DDataValue(tag.getByte("Chamber")));
        clip = tag.getByte("Clip");
        name = tag.getString("Name");
        rot = tag.getFloat("Rot");
        rate = tag.contains("Rate") ? tag.getFloat("Rate") : 1.0F;
        start = tag.getLong("Start");
        bolus = tag.getFloat("Bolus");
        joined = tag.getBoolean("Joined");
        if (was != null && !(was.equals(name) && wasStart == start)) {
            handedOn = joined || !s.clips().loops(was) && (start - wasStart) * wasRate - SmallCreature.BLEND >= s.clips().ticks(was) - 0.01;
        }
    }

    @Override
    public String toString() {
        return site == null ? "no burrow" : "burrow at " + site.mouth().toShortString() + " (chamber " + site.chamber().getSerializedName()
                + "), " + (inside() ? name + (rot != 0.0F ? " turned " + Math.round(rot) : "") + " for " + (s.level().getGameTime() - start)
                + (rate != 1.0F ? " at " + rate : "") : "out") + (bolus > 0.0F ? ", holding its bolus" : "");
    }
}
