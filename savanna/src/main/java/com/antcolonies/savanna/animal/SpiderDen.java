package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.body.Clips;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The king baboon spider's life in its burrow (the hunt plan's part A2, {@code docs/plans/spider-hunt.md}, "The burrow
 * life"; 2026-12-04): its places in it (the chamber, the sit in the mouth) and its moves between them, each a clip made by
 * {@code tools/spider_burrow_clips.py} in the burrow's own frame (the hole's middle at the ground, facing away from the
 * chamber), the very clips the user approved on the page "The Spider at Home".
 * <p>
 * In the burrow the clip alone places the spider: it is drawn with its root at the hole's middle, turned the burrow's way,
 * whatever its box does ({@link SmallCreature#pinnedRoot}), so one clip follows on from the last with no jump, as on the
 * page. Its slim box ({@link KingBaboonSpiderEntity#DEN_BOX}) rides the body's middle along the clip's own place note, so
 * a player hits what they see; no route planning, no pushing, no falling and no suffocation while in it (Minecraft's
 * {@code noPhysics}).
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
 */
public final class SpiderDen {
    /** Its clips in the burrow, by number (synced); {@link #OUT}: out on the ground, living as any spider. */
    static final String[] CLIPS = {"chamber_rest", "shaft_up", "mouth_sit", "mouth_climb_out", "shaft_down", "turn_round",
            "shaft_back_down", "carry_down", "chamber_eat", "push_out"};
    public static final byte OUT = -1, REST = 0, UP = 1, SIT = 2, CLIMB_OUT = 3, DOWN = 4, TURN = 5, BACK_DOWN = 6,
            CARRY_DOWN = 7, EAT = 8, PUSH_OUT = 9;
    /** The mark in {@code push_out} where its fangs let the bolus go. */
    static final String DROP = "drop";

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

    private final KingBaboonSpiderEntity s;
    /** Its burrow (null: none). */
    @Nullable
    SpiderBurrow.Site site;
    /** What it plays in the burrow ({@link #OUT}: out of it). */
    byte clip = OUT;
    /** The game tick its clip started (its blend in, then the clip). */
    long start;
    /** The night it went out on and the night it was fed (nights counted from 18:00; none: {@link Long#MIN_VALUE}). */
    long searchedNight = Long.MIN_VALUE, fedNight = Long.MIN_VALUE;
    /** Out searching until this game tick. */
    long searchUntil;
    /** The bolus it holds in its jaws, at this size (0: none; synced, the players' side draws it). */
    float bolus;

    SpiderDen(KingBaboonSpiderEntity s) {
        this.s = s;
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
        return inside() ? CLIPS[clip] : null;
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

    /** A point of the burrow's frame (model px: x across, y up, z back, the way it faces being -z) in the world (blocks). */
    Vec3 world(double x, double y, double z) {
        Direction away = site.chamber().getOpposite();
        double fx = away.getStepX(), fz = away.getStepZ();
        // the model's +x as the clip maker's frame has it (the facing turned a quarter to the right; every place the
        // clips carry has x 0)
        double lx = -fz, lz = fx;
        Vec3 a = anchor();
        return new Vec3(a.x + (-z * fx + x * lx) * PX, a.y + y * PX, a.z + (-z * fz + x * lz) * PX);
    }

    /** Where it stands on the silk to go down, and where it stands after coming out (blocks: the ground's top). */
    public Vec3 rim() {
        return world(0.0, 0.0, -RIM_PX);
    }

    /** How many ticks into its clip it is (below 0 while its clip is eased into). */
    public double ticks(double gameTime) {
        return gameTime - start - SmallCreature.BLEND;
    }

    /** The night counted from 18:00 (each runs from one 18:00 to the next; at its burrow, or where it is with none). */
    long night() {
        return Math.floorDiv(Colony.dayTimeAt(s.level(), site != null ? site.mouth() : s.blockPosition()) - UP_AT, 24000L);
    }

    /** The time of day at its burrow (Minecraft's scale). */
    long dayTime() {
        return Math.floorMod(Colony.dayTimeAt(s.level(), site.mouth()), 24000L);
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
        Clips.Mark drop = clip == PUSH_OUT ? s.clips().mark(CLIPS[PUSH_OUT], DROP) : null;
        return drop == null || ticks(gameTime) < drop.tick();
    }

    /** Its bolus's size (0: none). */
    public float bolus() {
        return bolus;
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

    /** Puts it in its burrow, playing this clip from its start. */
    void enter(SpiderBurrow.Site site, byte clip) {
        this.site = site;
        set(clip);
        s.home = site.mouth().above();
    }

    /** Plays this clip in the burrow from its start (or {@link #OUT}: out of it, where its box stands). */
    void set(byte clip) {
        this.clip = clip;
        start = s.level().getGameTime();
        s.denChanged();
    }

    /** Forgets its burrow (broken): out where it is, living as one with none. */
    void lose() {
        site = null;
        clip = OUT;
        s.denChanged();
    }

    /**
     * Its tick in the burrow (server): its box on the clip's place, the next clip when one ends, and its day. False when it
     * is not in its burrow (its own mind runs).
     */
    boolean tick() {
        if (!inside()) {
            return false;
        }
        if (s.tickCount % CHECK_EVERY == 0 && !SpiderBurrow.whole(s.level(), site)) {
            loseHere();
            return false;
        }
        double t = ticks(s.level().getGameTime());
        String name = CLIPS[clip];
        place(name, t);
        int length = s.clips().ticks(name);
        boolean done = !s.clips().loops(name) && t >= length;
        switch (clip) {
            case REST -> {
                if (upTime()) {
                    set(UP);                             // (fed tonight, it sits in the mouth and goes out no more)
                }
            }
            case SIT -> {
                if (!upTime()) {
                    set(BACK_DOWN);
                } else if (goesOut()) {
                    set(CLIMB_OUT);
                }
            }
            case UP -> {
                if (done) {
                    set(bolus > 0.0F ? PUSH_OUT : SIT);  // (fed: first the bolus out)
                }
            }
            case PUSH_OUT -> {
                Clips.Mark drop = s.clips().mark(name, DROP);
                if (bolus > 0.0F && (drop == null || t >= drop.tick())) {
                    dropBolus(drop);
                }
                if (done) {
                    set(SIT);
                }
            }
            case BACK_DOWN -> {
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
                    set(TURN);
                }
            }
            case TURN -> {
                if (done) {
                    set(REST);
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
            default -> {
            }
        }
        return true;
    }

    /** Its box on the body's middle at this many ticks into the clip (its note's place; held at its ends). */
    private void place(String name, double t) {
        float[] p = at(name, t);
        if (p == null) {
            return;
        }
        Vec3 at = world(p[4], p[5], p[6]);
        double half = s.getBbHeight() / 2.0;
        s.setPos(at.x, at.y - half, at.z);
        s.setDeltaMovement(Vec3.ZERO);
        float yaw = yaw();
        s.setYRot(yaw);
        s.yBodyRot = yaw;
        s.yHeadRot = yaw;
    }

    /**
     * A clip's own place at this many ticks into it (its note's row, straight from one tick to the next; held at its
     * ends; a loop's round and round): its root's x, y, z and y turn, its body's middle's x, y, z. Null: no note.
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
        float[] root = at(CLIPS[PUSH_OUT], drop.tick());
        double k = s.getScale();
        double rx = root == null ? 0.0 : root[0], ry = root == null ? 0.0 : root[1], rz = root == null ? 0.0 : root[2];
        Vec3 w = world(rx + k * (drop.x() - rx), ry + k * (drop.y() - ry), rz + k * (drop.z() - rz));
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

    /** Its burrow broken: out where its box is, living as one with none, lifted out of any block it is in (its bolus dropped there). */
    private void loseHere() {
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
        if (held > 0.0F) {
            s.leaveBolus(held);
        }
    }

    // --- saving --------------------------------------------------------------------------------------------------------

    /** For saving: its burrow, its clip and how far into it (so it comes back where it was), its nights. */
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (site == null) {
            return tag;
        }
        tag.put("Mouth", NbtUtils.writeBlockPos(site.mouth()));
        tag.putString("Chamber", site.chamber().getSerializedName());
        tag.putByte("Clip", clip);
        tag.putLong("Into", s.level().getGameTime() - start);
        tag.putLong("Searched", searchedNight);
        tag.putLong("Fed", fedNight);
        tag.putLong("SearchLeft", Math.max(0L, searchUntil - s.level().getGameTime()));
        tag.putFloat("Bolus", bolus);
        return tag;
    }

    void load(CompoundTag tag) {
        BlockPos mouth = NbtUtils.readBlockPos(tag, "Mouth").orElse(null);
        Direction chamber = Direction.byName(tag.getString("Chamber"));
        if (mouth == null || chamber == null || chamber.getAxis().isVertical()) {
            site = null;
            clip = OUT;
            return;
        }
        site = new SpiderBurrow.Site(mouth, chamber);
        clip = (byte) Mth.clamp(tag.getByte("Clip"), OUT, CLIPS.length - 1);
        start = s.level().getGameTime() - tag.getLong("Into");
        searchedNight = tag.contains("Searched") ? tag.getLong("Searched") : Long.MIN_VALUE;
        fedNight = tag.contains("Fed") ? tag.getLong("Fed") : Long.MIN_VALUE;
        searchUntil = s.level().getGameTime() + tag.getLong("SearchLeft");
        bolus = tag.getFloat("Bolus");
    }

    /** What the players' side needs: its burrow, its clip and when it began. */
    CompoundTag synced() {
        CompoundTag tag = new CompoundTag();
        if (site == null) {
            return tag;
        }
        tag.putLong("Mouth", site.mouth().asLong());
        tag.putByte("Chamber", (byte) site.chamber().get2DDataValue());
        tag.putByte("Clip", clip);
        tag.putLong("Start", start);
        tag.putFloat("Bolus", bolus);
        return tag;
    }

    /** The players' side: what the server synced. */
    void read(CompoundTag tag) {
        if (!tag.contains("Mouth")) {
            site = null;
            clip = OUT;
            return;
        }
        site = new SpiderBurrow.Site(BlockPos.of(tag.getLong("Mouth")), Direction.from2DDataValue(tag.getByte("Chamber")));
        clip = tag.getByte("Clip");
        start = tag.getLong("Start");
        bolus = tag.getFloat("Bolus");
    }

    @Override
    public String toString() {
        return site == null ? "no burrow" : "burrow at " + site.mouth().toShortString() + " (chamber " + site.chamber().getSerializedName()
                + "), " + (inside() ? CLIPS[clip] + " for " + (s.level().getGameTime() - start) : "out") + (bolus > 0.0F ? ", holding its bolus" : "");
    }
}
