package com.antcolonies.savanna.curtain;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.curtain.CurtainPlan.Slot;

/**
 * Where each ant of a living curtain is at any moment, from its plan and its {@link CurtainState} alone: hanging in her place,
 * climbing out to a hole at dusk and back in the morning (hand over hand along the ants that hold her, then upside down
 * along the roof), falling when the curtain is frightened, running about on the floor, climbing back up a wall. The same sums on
 * the server (the real ants among them) and in every player's game, so a real ant and a drawn one move alike.
 *
 * <p>All in the room's own blocks (origin the middle of its floor). Paces and times are Claude's picks.
 */
public final class CurtainMotion {
    public enum Gait { GONE, HANG, WALK, LET_GO, FALL, LAND, STAND }

    /** Where an ant is: her feet's middle and turn, how she moves, how far she has walked (blocks), and whether she is on the mass. */
    public static final class Spot {
        public final Vector3f at = new Vector3f();
        public final Quaternionf turn = new Quaternionf();
        public Gait gait = Gait.GONE;
        public float walked;
        /** Seconds into letting go or landing. */
        public float since;
        /** 1 on the hanging mass, which sways; 0 on roof, wall and floor. */
        public float onMass;
        /** Of those who climb about: 1 on the outside of the mass, 0 still among the ants in it. */
        public float out;
    }

    /** Where the ways out are ({@link CurtainRoom}'s two burrows): in the side walls, towards the back, just under the roof. */
    static final float HOLE_Z = -0.9F;
    /** What counts as on the roof (blocks). */
    private static final float UNDER = CurtainPlan.ROOF - 0.005F;
    /** The let-go and landing poses' own times (seconds). */
    private static final float LETS_GO = 0.6F, LANDS = 1.1F;
    /** How far off the ants' middles a climber's feet go (blocks). */
    private static final float OVER = 0.045F;
    /** The last bit of her way she turns into her hanging pose (blocks). */
    private static final float SETTLE = 0.14F;
    /** Up and down the curtain she goes this much quicker than she strolls; frightened, this much. */
    private static final float BRISK = 1.15F, FRIGHT = 1.7F;
    private static final float GRAVITY = 8.0F, FASTEST = 3.2F;
    /** From the fright (seconds): the first go back up, and the last set off this much later. */
    static final float CALM = 12.0F, CALM_SPREAD = 12.0F;
    /** After this everybody is home again (seconds). */
    public static final float DROP_OVER = CALM + CALM_SPREAD + 16.0F;
    /** The floor in the middle is the queen's: half her place's length and width (blocks). */
    static final float QUEEN_X = 0.95F, QUEEN_Z = 0.42F;

    /** A way over a surface: points, the surface's side at each, and how far along each lies. */
    static final class Way {
        final float[] p, n, d;
        /** Distance along at which she steps onto the mass. */
        float mass;
        /** The most she sways to a side of the straight way (blocks). */
        float weaves = 0.09F;

        Way(List<float[]> points) {
            int count = points.size();
            p = new float[count * 3];
            n = new float[count * 3];
            d = new float[count];
            for (int i = 0; i < count; i++) {
                float[] f = points.get(i);
                System.arraycopy(f, 0, p, i * 3, 3);
                System.arraycopy(f, 3, n, i * 3, 3);
                if (i > 0) {
                    d[i] = d[i - 1] + (float) Math.sqrt(sq(p[i * 3] - p[i * 3 - 3]) + sq(p[i * 3 + 1] - p[i * 3 - 2]) + sq(p[i * 3 + 2] - p[i * 3 - 1]));
                }
            }
        }

        float length() {
            return d[d.length - 1];
        }

        /** On a long stretch she does not go dead straight: a slow bow to one side and the other, none at its ends. */
        private void weave(int a, float span, float t, Vector3f place) {
            if (span < 0.25F) {
                return;
            }
            float off = Math.min(weaves, span * 0.12F) * (float) (Math.sin(Math.PI * t) * Math.sin(5.0F * span * t + p[0] * 40.0F + p[2] * 90.0F));
            int b = a + 3;
            float dx = (p[b] - p[a]) / span, dy = (p[b + 1] - p[a + 1]) / span, dz = (p[b + 2] - p[a + 2]) / span;
            place.add((dy * n[a + 2] - dz * n[a + 1]) * off, (dz * n[a] - dx * n[a + 2]) * off, (dx * n[a + 1] - dy * n[a]) * off);
        }

        void at(float s, Vector3f place, Vector3f normal) {
            int i = 1;
            while (i < d.length - 1 && d[i] < s) {
                i++;
            }
            float span = d[i] - d[i - 1], t = span < 1.0E-6F ? 1.0F : Math.clamp((s - d[i - 1]) / span, 0.0F, 1.0F);
            int a = i * 3 - 3, b = i * 3;
            place.set(p[a] + (p[b] - p[a]) * t, p[a + 1] + (p[b + 1] - p[a + 1]) * t, p[a + 2] + (p[b + 2] - p[a + 2]) * t);
            weave(a, span, t, place);
            if (normal != null) {
                normal.set(n[a] + (n[b] - n[a]) * t, n[a + 1] + (n[b + 1] - n[a + 1]) * t, n[a + 2] + (n[b + 2] - n[a + 2]) * t);
            }
        }
    }

    /** No way leads there. */
    private static final Way NONE = new Way(List.of(new float[6], new float[6]));

    private final CurtainPlan plan;
    public final CurtainState state;
    public final CurtainSpace space;
    /** A nest's soil as it really is, over which its ants go; null in {@link CurtainRoom} (a plain box), and as long as it is not looked at yet. */
    @org.jetbrains.annotations.Nullable
    public final CurtainSoil soil;
    /** The longest way in or out (seconds): with one hole shut the ants of its side have the whole roof to cross. */
    private final float longest;
    /** Each ant's way home from a hole, made when first asked for: past the roof's missing blocks, so by which are missing. */
    private final Map<Integer, Way[]> fromHole = new HashMap<>();
    private final Way[] fromFloor;
    private final BitSet buried;
    /** The ways of those who were only passing when a fright came, out of the room; and of those who visit the queen. */
    private final Map<Integer, Way> out = new HashMap<>();
    private final Map<Long, Way> visits;
    /** Seconds after the fright at which each lets go. */
    private float[] lets;
    private final Vector3f a = new Vector3f(), b = new Vector3f(), up = new Vector3f(), ahead = new Vector3f();
    private final Quaternionf q = new Quaternionf();
    private final Matrix3f basis = new Matrix3f();

    public CurtainMotion(CurtainPlan plan, CurtainState state) {
        this(plan, state, null, CurtainSpace.USUAL);
    }

    /** {@code before}: this curtain's motion until now, whose ways are kept. */
    public CurtainMotion(CurtainPlan plan, CurtainState state, CurtainMotion before, CurtainSpace space) {
        this(plan, state, before, space, null, false);
    }

    /**
     * {@code soil}: what the room is dug out of. {@code under}: somebody is on her way just now, so the ways of the soil before are kept
     * (who only passes through keeps hers to its end anyway).
     */
    public CurtainMotion(CurtainPlan plan, CurtainState state, CurtainMotion before, CurtainSpace space, @org.jetbrains.annotations.Nullable CurtainSoil soil, boolean under) {
        this.plan = plan;
        this.state = state;
        this.space = space;
        this.soil = space.own() ? null : soil;
        longest = (space.leftHole() && space.rightHole() ? 6.5F : 9.5F) + (space.own() ? 0.0F : 2.0F);
        boolean room = before != null && before.plan == plan && before.space.equals(space), same = room && (before.soil == this.soil || under && before.soil != null);
        for (int gaps : new int[] {state.missing(), state.before()}) {
            Way[] known = same ? before.fromHole.get(gaps) : null;
            fromHole.put(gaps, known != null ? known : new Way[plan.slots.size()]);
        }
        visits = same || room && before.soil != null ? before.visits : new HashMap<>();
        fromFloor = new Way[state.dropping() ? plan.slots.size() : 0];
        buried = this.soil == null ? new BitSet() : before != null && before.plan == plan && before.soil == this.soil ? before.buried : buried(plan, this.soil);
    }

    /** The places that are still in soil, with all that hang under them, and those that whoever climbs there would go through soil to. */
    private static BitSet buried(CurtainPlan plan, CurtainSoil soil) {
        BitSet in = new BitSet();
        for (Slot slot : plan.slots) {
            Vector3f back = slot.back(), out = slot.out(), at = new Vector3f(slot.at()).fma(slot.size().middle, back);
            float off = slot.size().middle + OVER * 0.5F;
            if (slot.up() >= 0 && in.get(slot.up()) || soil.isSoil(at.x, at.y, at.z) || soil.isSoil(at.x + out.x * off, at.y, at.z + out.z * off)
                    || soil.isSoil(at.x + out.x * 2.0F * off, at.y, at.z + out.z * 2.0F * off)) {
                in.set(slot.index());           // (each hangs on an earlier one)
            }
        }
        return in;
    }

    /** How many places have anybody to work out at all. */
    public int most(double now) {
        return Math.min(plan.slots.size(), settled(now) ? state.to() : Math.max(state.from(), state.to()));
    }

    /** When the last of a change was in or out (game time). */
    private double done() {
        return state.from() == state.to() ? Double.NEGATIVE_INFINITY : state.changeAt() + (spread(state.to() - state.from()) + longest) * 20.0;
    }

    /** How many are there for good at {@code then}, for somebody who sets off over them. */
    private int steady(double then) {
        int there = then >= done() ? state.to() : then >= state.changeAt() ? Math.min(state.from(), state.to())
                : state.wasAt() == CurtainState.NEVER || then >= state.wasAt() + (spread(state.from() - state.wasFrom()) + longest) * 20.0 ? state.from()
                : then >= state.wasAt() ? Math.min(state.wasFrom(), state.from()) : state.wasFrom();
        return Math.min(plan.slots.size(), there);
    }

    /** How long a change of so many ants takes until the last has set off (seconds). */
    static float spread(int change) {
        return Math.clamp(Math.abs(change) * 0.05F, 1.0F, 14.0F);
    }

    /** After this all are back up under a mended roof block (seconds). */
    private float mending() {
        return longest + 6.5F;
    }

    /** Whether the last change is done, everybody hanging or gone and who climbs about on the mass too. */
    public boolean settled(double now) {
        for (long mended : state.mendedAt()) {
            if (mended != CurtainState.NEVER && now < mended + mending() * 20.0) {
                return false;
            }
        }
        return !state.dropping() && (now - state.changeAt()) / 20.0 > spread(state.to() - state.from()) + longest + 5.5;
    }

    /** Where ant {@code k} is at game time {@code now} (ticks, with the part of the tick). */
    public void place(int k, double now, Spot spot) {
        placed(k, now, spot);
        onGround(spot);
        inSoil(plan.slots.get(k).size(), spot);
    }

    /** Whose body would be in the soil is not there: her place is not dug yet. */
    private void inSoil(CurtainPlan.Size size, Spot spot) {
        if (soil != null && spot.gait != Gait.GONE) {
            spot.turn.transform(ahead.set(0.0F, size.middle, 0.0F)).add(spot.at);
            if (soil.isSoil(ahead.x, ahead.y, ahead.z)) {
                spot.gait = Gait.GONE;
            }
        }
    }

    private void placed(int k, double now, Spot spot) {
        if (buried.get(k)) {
            spot.gait = Gait.GONE;
            return;
        }
        if (state.dropping() && now >= state.dropAt()) {
            dropped(k, (float) ((now - state.dropAt()) / 20.0), spot);
        } else {
            filling(k, now, state.dropping() ? state.before() : state.missing(), spot);
        }
    }

    /** Whether a passer who set off then finds no curtain there. */
    private boolean rooflessAt(Slot slot, double setOff, boolean fled) {
        int cell = rootCell(slot);
        return ((fled ? state.before() : state.missing()) >> cell & 1) != 0 || state.mendedAt()[cell] != CurtainState.NEVER && setOff < state.mendedAt()[cell] + mending() * 20.0F;
    }

    private boolean roofless(Slot slot) {
        return (state.missing() >> rootCell(slot) & 1) != 0;
    }

    /** The roof block the ant at the top of her chain hangs from. */
    private int rootCell(Slot slot) {
        Slot top = slot;
        while (top.up() >= 0) {
            top = plan.slots.get(top.up());
        }
        return CurtainState.roofCell(top.at().x, top.at().z);
    }

    private void filling(int k, double now, int missing, Spot spot) {
        Slot slot = plan.slots.get(k);
        int from = Math.min(state.from(), plan.slots.size()), to = Math.min(state.to(), plan.slots.size());
        if (k >= Math.max(from, to) || (missing >> rootCell(slot) & 1) != 0) {
            spot.gait = Gait.GONE;
            return;
        }
        long mended = state.mendedAt()[rootCell(slot)];
        float again = mended == CurtainState.NEVER ? Float.MAX_VALUE : (float) ((now - mended) / 20.0) - 6.0F * hash(k, 3);
        if (k < Math.min(from, to)) {
            if (mended != CurtainState.NEVER) {
                coming(slot, again, missing, spot);
            } else {
                hang(slot, spot);
            }
            return;
        }
        float since = (float) ((now - state.changeAt()) / 20.0), spread = spread(to - from);
        if (to > from) {
            coming(slot, Math.min(again, since - spread * (k - from) / (to - from)), missing, spot);
        } else if (mended != CurtainState.NEVER && mended >= state.changeAt()) {
            spot.gait = Gait.GONE;              // her roof is whole again, but she is one of those who go out
        } else {
            leaving(slot, since - spread * (from - 1 - k) / (from - to), missing, spot);
        }
    }

    /** {@code gaps}: the roof's missing blocks. */
    private void coming(Slot slot, float s, int gaps, Spot spot) {
        if (s < 0) {
            spot.gait = Gait.GONE;
            return;
        }
        Way way = wayFromHole(slot, gaps);
        follow(way, slot, way == NONE ? 1.0F : s * slot.size().pace * BRISK, true, spot);
    }

    private void leaving(Slot slot, float s, int gaps, Spot spot) {
        if (s <= 0) {
            hang(slot, spot);
            return;
        }
        Way way = wayFromHole(slot, gaps);
        float d = way.length() - s * slot.size().pace * BRISK;
        if (d <= 0) {
            spot.gait = Gait.GONE;
        } else {
            follow(way, slot, d, false, spot);
        }
    }

    private void hang(Slot slot, Spot spot) {
        spot.at.set(slot.at());
        spot.turn.set(slot.turn());
        spot.gait = Gait.HANG;
        spot.onMass = 1.0F;
        spot.walked = 0.0F;
    }

    /** On her way at {@code d}, going home or away from it; at its end she turns into her place. */
    private void follow(Way way, Slot slot, float d, boolean home, Spot spot) {
        float length = way.length();
        if (d >= length) {
            hang(slot, spot);
            return;
        }
        along(way, d, home, spot);
        float left = length - d;
        if (left < SETTLE) {
            float t = 1.0F - left / SETTLE;
            t = t * t * (3.0F - 2.0F * t);
            spot.turn.slerp(slot.turn(), t);
            spot.at.lerp(slot.at(), t);
        }
    }

    private void along(Way way, float d, boolean home, Spot spot) {
        float length = way.length();
        way.at(d, spot.at, up);
        way.at(Math.min(length, d + 0.05F), b, null);
        way.at(Math.max(0.0F, d - 0.05F), a, null);
        ahead.set(b).sub(a);
        if (!home) {
            ahead.negate();
        }
        facing(ahead, up, spot.turn);
        spot.gait = Gait.WALK;
        spot.walked = home ? d : length - d;
        spot.onMass = Math.clamp((d - way.mass) / 0.15F, 0.0F, 1.0F);
    }

    /** Head along {@code forward}, back along {@code back} (both any length, bent square to each other). */
    private void facing(Vector3f forward, Vector3f back, Quaternionf out) {
        if (forward.lengthSquared() < 1.0E-10F) {
            forward.set(0, 0, -1);
        }
        forward.normalize();
        back.sub(new Vector3f(forward).mul(back.dot(forward)));
        if (back.lengthSquared() < 1.0E-6F) {
            back.set(Math.abs(forward.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0));
            back.sub(new Vector3f(forward).mul(back.dot(forward)));
        }
        back.normalize();
        Vector3f z = new Vector3f(forward).negate(), x = new Vector3f(back).cross(z);
        basis.set(x, back, z);
        out.setFromNormalized(basis);
    }

    // ---------------------------------------------------------------- the ways

    private static float[] point(float x, float y, float z, float nx, float ny, float nz) {
        return new float[] {x, y, z, nx, ny, nz};
    }

    /** Of every so many ants one more is on her way through: out of a hole, over the curtain and off again (Claude's pick). */
    public static final int PASSING = 18;
    /** One in so many of them does not go to the curtain but down a wall to the queen and back. */
    private static final int VISITS = 3;

    /** The {@code i}th of those who come and go all the time; places her at {@code now}. Returns whose size she has. */
    public Slot passing(int i, double now, Spot spot) {
        Slot her = passes(i, now, spot);
        if (her != null) {
            onGround(spot);
            inSoil(her.size(), spot);
        }
        return her;
    }

    private Slot passes(int i, double now, Spot spot) {
        spot.gait = Gait.GONE;
        boolean fled = state.dropping() && now >= state.dropAt();
        double then = fled ? state.dropAt() : now;
        if (this.visits.size() > 400) {         // (those of now are found again, over the soil of now)
            this.visits.clear();
        }
        boolean visits = i % VISITS == 0;
        float round = visits ? 40.0F + 16.0F * hash(i, 101) : 17.0F + 9.0F * hash(i, 101);
        double t = then / 20.0 + round * hash(i, 102);
        long turn = (long) Math.floor(t / round);
        double setOff = then - (t - turn * round) * 20.0;
        int hanging = steady(setOff);           // (who set off before a change goes on among the ants of then, so nobody blinks out)
        if (i >= hanging / PASSING || setOff < state.passingFrom()) {
            return null;
        }
        Slot slot = plan.slots.get((int) (hash((int) turn * 31 + i, 103) * hanging));
        if (slot.size() == CurtainPlan.Size.GRUB && visits || !visits && (slot.layer() == CurtainPlan.Layer.CORE || buried.get(slot.index()) || rooflessAt(slot, setOff, fled))) {
            return slot;
        }
        Way way = visits ? visit(i, turn) : soil != null ? this.visits.computeIfAbsent(turn * 1000 + i, key -> overSoil(slot, (int) turn * 31 + i))
                : wayFromHole(slot, state.dropping() ? state.before() : state.missing());
        if (way == NONE) {
            return slot;
        }
        passing(way, slot, i, visits ? 3.0F + 5.0F * hash((int) turn, i) : 0.0F, t - turn * round, spot);
        if (fled && spot.gait != Gait.GONE) {
            flees(slot.size(), i, (float) ((now - state.dropAt()) / 20.0), spot);
        }
        return slot;
    }

    /**
     * The {@code i}th of those who climb about over the mass ({@link CurtainPlan#climbers}); null when there are fewer. When the
     * number of ants changes, those of then go in among the hanging ants, and the new ones come out from among them.
     */
    public CurtainPlan.Climber climber(int i, double now, Spot spot) {
        spot.gait = Gait.GONE;
        boolean fled = state.dropping() && now >= state.dropAt();
        double then = fled ? state.dropAt() : now;
        var was = plan.climbers.floorEntry(state.from());
        var will = plan.climbers.floorEntry(state.to());
        boolean same = was == null ? will == null : will != null && was.getKey().equals(will.getKey());
        boolean old = !same && then < state.changeAt() + 80;
        var some = old ? was : will;
        if (some == null || i >= 2 * some.getValue().size()) {
            return null;
        }
        CurtainPlan.Climber her = some.getValue().get(i % some.getValue().size());        // (two on each way, half a round apart)
        float out = old ? 1.0F - (float) ((then - state.changeAt()) / 20.0) + 3.0F * hash(i, 401) : 1.0F;
        double from = same || old ? Double.NEGATIVE_INFINITY : done();
        for (long mended : state.mendedAt()) {
            from = Math.max(from, mended == CurtainState.NEVER ? Double.NEGATIVE_INFINITY : mended + mending() * 20.0);
        }
        from = Math.max(from, state.passingFrom() == CurtainState.NEVER ? Double.NEGATIVE_INFINITY : state.passingFrom());
        out = Math.min(out, (float) ((then - from) / 20.0) - 4.5F * hash(i, 402));
        if (out <= 0 || (fled ? state.before() : state.missing()) != 0) {
            return her;                             // (under a hole in the roof a part of the mass she climbs on may not be there)
        }
        int ways = some.getValue().size();
        double round = climbed(her, i % ways, then) + (i >= ways ? 0.5 : 0.0);
        her.at(round, spot.at, spot.turn);
        spot.out = Math.min(1.0F, out);
        if (spot.out < 1.0F) {
            float middle = Math.max(0.16F, (float) Math.sqrt(sq(spot.at.x) + sq(spot.at.z))), in = 0.16F * (1.0F - spot.out) / middle;
            spot.at.mul(1.0F - in, 1.0F, 1.0F - in);        // towards the middle of the mass
        }
        spot.gait = Gait.WALK;
        spot.onMass = 1.0F;
        spot.walked = (float) (Math.floor(round) % 64.0) * her.steps() + her.step(round);
        if (fled) {
            flees(her.size(), 1000 + i, (float) ((now - state.dropAt()) / 20.0), spot);
            onGround(spot);
        }
        inSoil(her.size(), spot);
        return her;
    }

    private static double climbed(CurtainPlan.Climber her, int i, double now) {
        return now / 20.0 / her.seconds() + i * 0.37;
    }

    /** One who was only passing when the fright came: she drops where she is, runs to a wall, up it and out. */
    private void flees(CurtainPlan.Size size, int i, float t, Spot spot) {
        t -= 0.05F + 0.5F * hash(i, 105);
        if (t < 0) {
            return;
        }
        float fall = fallTime(spot.at.y), side = spot.at.x < 0 ? -1.0F : 1.0F, y = spot.at.y;
        if (soil != null && spot.onMass == 0) { // on the soil she does not let go: she runs over it to the hole
            Way way = out.get(i);
            if (way == null) {
                List<float[]> over = soil.out(space.holeSide(spot.at.x) > 0, spot.at, spot.turn.transform(new Vector3f(0, 1, 0)), i);
                out.put(i, way = over == null ? NONE : onSoil(over));
            }
            float ran = t * size.pace * FRIGHT;
            if (way == NONE || ran >= way.length()) {
                spot.gait = Gait.GONE;
                return;
            }
            q.set(spot.turn);
            along(way, ran, true, spot);
            spot.turn.set(q.slerp(spot.turn, Math.min(1.0F, t / 0.25F)));
            return;
        }
        spot.onMass = 0.0F;
        if (Math.abs(spot.at.x) > space.wall(side) - 0.04F && y > 1.5F) {   // in the mouth of a burrow: off through it
            spot.at.x += side * t * size.pace * FRIGHT;
            spot.turn.slerp(q.rotationZ((float) Math.PI).rotateY(side * (float) Math.PI / 2), Math.min(1.0F, t / 0.2F));
            spot.gait = Math.abs(spot.at.x) > space.wall(side) + 0.30F ? Gait.GONE : Gait.WALK;
            return;
        }
        if (t < fall) {
            spot.at.y = y - fallen(t);
            spot.turn.slerp(q.rotationY(-side * (float) Math.PI / 2), t / fall);
            spot.gait = Gait.FALL;
            return;
        }
        Way way = out.get(i);
        if (way == null) {
            out.put(i, way = wayOut(space.insideX(spot.at.x), space.insideZ(spot.at.z), i));
        }
        float ran = (t - fall) * size.pace * FRIGHT;
        spot.gait = Gait.GONE;
        if (ran < way.length()) {
            float turns = Math.min(1.0F, (t - fall) / 0.25F);
            along(way, ran, true, spot);
            q.rotationY(-side * (float) Math.PI / 2).slerp(spot.turn, turns);
            spot.turn.set(q);
        }
    }

    /** Along {@code way} to its end or, over the curtain, to the last ant before {@code slot}; there a while, and back. */
    private void passing(Way way, Slot slot, int i, float stays, double since, Spot spot) {
        float pace = slot.size().pace * BRISK, d = (float) since * pace, end = stays > 0 ? way.length() : way.d[way.d.length - 2];
        float rest = 0.35F + 0.5F * hash(i, 104) + stays * pace;
        if (d < end) {
            along(way, d, true, spot);
        } else if (d < end + rest) {            // she looks round and turns about
            along(way, end, true, spot);
            float u = Math.clamp((d - end - rest) / 0.3F + 1.1F, 0.0F, 1.0F);
            spot.turn.rotateY((float) Math.PI * u * u * (3.0F - 2.0F * u));
            spot.gait = Gait.STAND;
        } else if (d < 2 * end + rest) {
            along(way, 2 * end + rest - d, false, spot);
        }
    }

    /** From a hole over the roof, down a wall and over the floor to the queen's side; another place each time. */
    private Way visit(int i, long turn) {
        return visits.computeIfAbsent(turn * 1000 + i, key -> {
            int dice = (int) turn * 31 + i;
            if (soil != null) {
                return visitOverSoil(dice);
            }
            float side = space.holeSide(hash(dice, 110) - 0.5F);
            // (from her side's wall she comes to the queen's front or end without crossing her)
            float angle = (float) Math.toRadians(-15.0F + 80.0F * hash(dice, 111));
            Vector3f goal = new Vector3f();
            ring(angle, 0.10F + 0.10F * hash(dice, 112), goal);
            if (!space.own()) {
                goal.z = space.insideZ(-Math.max(0.45F, Math.abs(goal.z)));       // (by the back wall)
            }
            List<float[]> up = new ArrayList<>();
            climb(up, space.insideX(side * goal.x), goal.z, side, dice);
            List<float[]> points = new ArrayList<>();
            points.add(point(side * (space.wall(side) + 0.30F), UNDER, holeZ(dice), 0, -1, 0));
            points.add(point(side * space.wall(side), UNDER, holeZ(dice), 0, -1, 0));
            for (int n = up.size() - 1; n >= 0; n--) {
                points.add(up.get(n));
            }
            Way way = new Way(points);
            way.mass = Float.MAX_VALUE;
            return way;
        });
    }

    /** One who tends the queen: her place on the floor and the point she looks at (blocks). */
    public record Nurse(CurtainPlan.Size size, float x, float z, float toX, float toZ) {
    }

    /** The queen lies along x, her head to -x; places clear of the brood ({@code client/curtain/BroodHeap}). Claude's picks. */
    public static final Nurse[] COURT = {
            new Nurse(CurtainPlan.Size.SMALL, -0.87F, 0.05F, -0.60F, 0.0F), new Nurse(CurtainPlan.Size.SMALL, -0.20F, 0.33F, -0.18F, 0.0F),
            new Nurse(CurtainPlan.Size.MEDIUM, 0.02F, 0.37F, 0.05F, 0.0F), new Nurse(CurtainPlan.Size.SMALL, 0.86F, -0.04F, 0.6F, 0.0F),
            new Nurse(CurtainPlan.Size.MEDIUM, -0.10F, -0.38F, -0.12F, 0.0F), new Nurse(CurtainPlan.Size.SMALL, 0.14F, -0.34F, 0.16F, 0.0F),
            new Nurse(CurtainPlan.Size.SMALL, -0.45F, 0.34F, -0.42F, 0.0F), new Nurse(CurtainPlan.Size.SOLDIER, -1.18F, 0.42F, -2.5F, 1.2F),
            new Nurse(CurtainPlan.Size.SMALL, -0.80F, -0.22F, -0.62F, -0.42F), new Nurse(CurtainPlan.Size.MEDIUM, 0.98F, 0.30F, 0.72F, 0.42F),
            new Nurse(CurtainPlan.Size.SMALL, -0.80F, 0.22F, -0.58F, 0.04F), new Nurse(CurtainPlan.Size.SOLDIER, 1.30F, -0.15F, 2.6F, 0.6F),
            new Nurse(CurtainPlan.Size.SMALL, 0.62F, 0.72F, 0.62F, 0.5F), new Nurse(CurtainPlan.Size.MEDIUM, 0.30F, 0.86F, 0.32F, 0.5F)};

    /** The {@code i}th of the queen's court: she tends her, turns, goes a few steps off to the brood or to look about, and comes back. A fright does not move them. */
    public void court(int i, double now, Spot spot) {
        Nurse nurse = COURT[i];
        if (!space.has(nurse.x(), nurse.z()) || soil != null && soil.floorAt(nurse.x(), nurse.z()) > CurtainSoil.LUMP) {
            spot.gait = Gait.GONE;              // there is still soil where she would stand
            return;
        }
        float round = 8.0F + 5.0F * hash(i, 301);
        double all = now / 20.0 + round * hash(i, 302);
        int turn = (int) (long) Math.floor(all / round);
        float t = (float) (all - Math.floor(all / round) * round);
        float qx = nurse.toX() - nurse.x(), qz = nurse.toZ() - nurse.z(), len = (float) Math.sqrt(qx * qx + qz * qz);
        qx /= len;
        qz /= len;
        // the other place: away from the queen, to one side or the other
        float off = 0.12F + 0.14F * hash(i * 53 + turn, 303), aside = (hash(i * 53 + turn, 304) - 0.5F) * 0.5F;
        float dx = -qx * off - qz * aside, dz = -qz * off + qx * aside;
        for (int n = 0; soil != null && n < 4 && !free(nurse.x(), nurse.z(), dx, dz); n++) {      // (soil there: not so far)
            dx *= n < 3 ? 0.6F : 0.02F;
            dz *= n < 3 ? 0.6F : 0.02F;
        }
        float way = (float) Math.sqrt(dx * dx + dz * dz), takes = Math.max(0.8F, way / (nurse.size().pace * 0.75F));
        float here = round * (0.30F + 0.20F * hash(i, 305)), there = Math.max(1.0F, round - here - 2.0F * takes);
        float toQueen = (float) Math.atan2(-qx, -qz), out = (float) Math.atan2(-dx, -dz), back = out + (float) Math.PI;
        float look = out + (hash(i * 53 + turn, 306) - 0.5F) * 2.0F;
        float far, was, is, since;
        spot.walked = 0.0F;
        spot.onMass = 0.0F;
        if (t < here) {
            far = 0.0F;
            is = toQueen;
            since = t;
            was = homeward(i, turn - 1, qx, qz);
            spot.gait = Gait.HANG;                  // busy with the queen
        } else if (t < here + takes) {
            since = t - here;
            far = since / takes;
            was = toQueen;
            is = out;
            spot.gait = Gait.WALK;
            spot.walked = far * way;
        } else if (t < here + takes + there) {
            since = t - here - takes;
            far = 1.0F;
            was = out;
            is = look;
            spot.gait = i % 2 == 0 ? Gait.HANG : Gait.STAND;
        } else {
            since = t - here - takes - there;
            far = Math.max(0.0F, 1.0F - since / takes);
            was = look;
            is = back;
            spot.gait = Gait.WALK;
            spot.walked = (1.0F - far) * way;
        }
        float u = Math.min(1.0F, since / 0.7F);
        spot.at.set(space.insideX(nurse.x() + dx * far), 0.0F, space.insideZ(nurse.z() + dz * far));
        spot.turn.rotationY(was + (float) Math.IEEEremainder(is - was, Math.PI * 2) * u * u * (3.0F - 2.0F * u));
        onGround(spot);
        inSoil(nurse.size(), spot);
    }

    /** Whether no soil stands in her way over the floor, nor close beside its end. */
    private boolean free(float x, float z, float dx, float dz) {
        for (float u = 0.25F; u < 1.3F; u += 0.25F) {
            if (soil.top(space.insideX(x + dx * u), space.insideZ(z + dz * u)) > 0.0F) {
                return false;
            }
        }
        return true;
    }

    /** Which way one of the court walked when she came back to the queen in her round {@code turn}. */
    private static float homeward(int i, int turn, float qx, float qz) {
        float off = 0.12F + 0.14F * hash(i * 53 + turn, 303), aside = (hash(i * 53 + turn, 304) - 0.5F) * 0.5F;
        return (float) (Math.atan2(qx * off + qz * aside, qz * off - qx * aside) + Math.PI);
    }

    /** A way over the soil as {@link CurtainSoil} found it. */
    private static Way onSoil(List<float[]> points) {
        Way way = new Way(points);
        way.weaves = 0.03F;                     // (so far to both sides there is soil under her)
        way.mass = Float.MAX_VALUE;
        return way;
    }

    /** From a hole over the soil to the ants that hold her, and down them. */
    private Way overSoil(Slot slot, int dice) {
        Slot top = top(slot);
        Vector3f out = top.out();
        float near = space.holeSide(top.at().x);
        for (float side = near;; side = -near) {
            for (float beside = 0.08F; beside >= 0.0F; beside -= 0.08F) {   // (she steps on from outside, or right where the topmost hangs)
                List<float[]> points = soil.fromHole(side > 0, top.at().x + out.x * beside, top.at().z + out.z * beside, true, dice);
                if (points != null) {
                    int onMass = points.size() - 1;
                    chain(points, slot);
                    Way way = onSoil(points);
                    way.mass = way.d[onMass];
                    return way;
                }
            }
            if (side != near || !(near > 0 ? space.leftHole() : space.rightHole())) {
                return NONE;
            }
        }
    }

    /** From a hole over the soil to a free place on the floor at the queen's side. */
    private Way visitOverSoil(int dice) {
        for (int n = 0; n < 5; n++) {
            int cast = dice + n * 7919;
            float side = space.holeSide(hash(cast, 110) - 0.5F);
            Vector3f goal = new Vector3f();
            ring((float) Math.toRadians(-15.0F + 80.0F * hash(cast, 111)), 0.10F + 0.10F * hash(cast, 112), goal);
            List<float[]> points = soil.fromHole(side > 0, space.insideX(side * goal.x), space.insideZ(-Math.max(0.45F, Math.abs(goal.z))), false, cast);
            if (points != null) {
                return onSoil(points);
            }
        }
        return NONE;
    }

    private Way wayFromHole(Slot slot, int gaps) {
        Way[] ways = fromHole.computeIfAbsent(gaps, m -> new Way[plan.slots.size()]);
        Way way = ways[slot.index()];
        if (way == null && soil != null) {
            way = ways[slot.index()] = overSoil(slot, slot.index());
        }
        if (way == null) {
            List<float[]> points = new ArrayList<>();
            Slot top = top(slot);
            float side = space.holeSide(top.at().x);
            float z = holeZ(slot.index());
            points.add(point(side * (space.wall(side) + 0.30F), UNDER, z, 0, -1, 0));
            points.add(point(side * space.wall(side), UNDER, z, 0, -1, 0));
            float behind = Math.max(space.back() + 0.25F, -0.95F + 0.2F * hash(slot.index(), 7));
            if (side * top.at().x < -0.2F && (gaps >> CurtainState.roofCell(top.at().x, behind) & 1) == 0) {
                round(points, top.at().x, behind, gaps);        // from the far side: along behind the mass, not through it
                points.add(point(top.at().x, UNDER, behind, 0, -1, 0));
            }
            way = ways[slot.index()] = down(points, slot, top, gaps);
        }
        return way;
    }

    /** From where she stands on the floor to the nearest wall on her side, up it, and home. */
    private Way wayFromFloor(Slot slot, Vector3f floor, boolean stays) {
        Way way = fromFloor[slot.index()];
        if (way == null && !stays) {
            way = fromFloor[slot.index()] = wayOut(floor.x, floor.z, slot.index());
        } else if (way == null) {
            if (soil != null) {
                Slot top = top(slot);
                Vector3f out = top.out();
                List<float[]> over = soil.up(space.holeSide(floor.x) > 0, floor.x, floor.z, top.at().x + out.x * 0.08F, top.at().z + out.z * 0.08F, slot.index());
                if (over == null) {
                    over = soil.up(space.holeSide(floor.x) > 0, floor.x, floor.z, top.at().x, top.at().z, slot.index());
                }
                if (over == null) {
                    return fromFloor[slot.index()] = NONE;
                }
                int onMass = over.size() - 1;
                chain(over, slot);
                way = fromFloor[slot.index()] = onSoil(over);
                way.mass = way.d[onMass];
                return way;
            }
            List<float[]> points = new ArrayList<>();
            climb(points, floor.x, floor.z, floor.x < 0 ? -1.0F : 1.0F, slot.index());
            way = fromFloor[slot.index()] = down(points, slot, top(slot), state.missing());
        }
        return way;
    }

    /** Where the burrows open: the walls are open there, up to the roof. */
    private float holeZ(int dice) {
        return space.holeZ() + 2.0F * space.holeWide() * (hash(dice, 1) - 0.5F);
    }

    /** From a place on the floor to a wall that goes up whole to the roof ({@link CurtainRoom}'s: the back's middle, the left's front, the right's front), and up it. */
    private void climb(List<float[]> points, float x, float z, float side, int dice) {
        points.add(point(x, 0, z, 0, 1, 0));
        float spread = hash(dice, 5);
        if (!space.own() || z < -0.40F && Math.abs(x) < 1.0F) {
            float low = space.own() ? -0.88F : Math.max(space.left() + 0.15F, -1.4F), high = space.own() ? 0.88F : Math.min(space.right() - 0.15F, 1.4F);
            if (z > -0.40F && Math.abs(x) < 1.12F) {        // round the queen's end
                float end = space.insideX((x < 0 ? -1.0F : 1.0F) * (1.05F + 0.25F * hash(dice, 8)));
                points.add(point(end, 0, space.insideZ(z), 0, 1, 0));
                points.add(point(end, 0, -0.35F, 0, 1, 0));
                x = end;
            }
            float to = Math.clamp(x + spread - 0.5F, low, high), wall = space.back() + 0.01F, top = Math.clamp(to + 0.4F * (hash(dice, 6) - 0.5F), low, high);
            points.add(point(to, 0, wall + 0.08F, 0, 1, 0));
            points.add(point(to, 0.06F, wall, 0, 0, 1));
            points.add(point(top, UNDER - 0.06F, wall, 0, 0, 1));
            points.add(point(top, UNDER, wall + 0.08F, 0, -1, 0));
        } else {
            float middle = side < 0 ? 0.0F : 1.0F, wide = 0.38F;
            float to = Math.clamp(0.4F * z + 0.6F * (middle + (2.0F * spread - 1.0F) * wide), middle - wide, middle + wide);
            float top = Math.clamp(to + 0.4F * (hash(dice, 6) - 0.5F), middle - wide, middle + wide);
            points.add(point(side * (space.wall(side) - 0.08F), 0, to, 0, 1, 0));
            points.add(point(side * space.wall(side), 0.06F, to, -side, 0, 0));
            points.add(point(side * space.wall(side), UNDER - 0.06F, top, -side, 0, 0));
            points.add(point(side * (space.wall(side) - 0.08F), UNDER, top, 0, -1, 0));
        }
    }

    /** From the floor up a wall and out by the nearer hole. */
    private Way wayOut(float x, float z, int dice) {
        if (soil != null) {
            List<float[]> over = soil.out(space.holeSide(x) > 0, x, z, dice);
            return over == null ? NONE : onSoil(over);
        }
        List<float[]> points = new ArrayList<>();
        float side = x < 0 ? -1.0F : 1.0F;
        climb(points, x, z, side, dice);
        side = space.holeSide(x);
        points.add(point(side * (space.wall(side) - 0.02F), UNDER, holeZ(dice), 0, -1, 0));
        points.add(point(side * (space.wall(side) + 0.30F), UNDER, holeZ(dice), 0, -1, 0));
        Way way = new Way(points);
        way.mass = Float.MAX_VALUE;
        return way;
    }

    private Slot top(Slot slot) {
        while (slot.up() >= 0) {
            slot = plan.slots.get(slot.up());
        }
        return slot;
    }

    /** From the roof down the ants that hold her to her own place, over their backs. */
    private Way down(List<float[]> points, Slot slot, Slot top, int gaps) {
        Vector3f out = top.out();
        // (she steps on from outside, or right where the topmost hangs if the roof is gone beside her)
        float beside = (gaps >> CurtainState.roofCell(top.at().x + out.x * 0.08F, top.at().z + out.z * 0.08F) & 1) != 0 ? 0.0F : 0.08F;
        round(points, top.at().x + out.x * beside, top.at().z + out.z * beside, gaps);
        points.add(point(top.at().x + out.x * beside, CurtainPlan.ROOF - 0.005F, top.at().z + out.z * beside, 0, -1, 0));
        int onMass = points.size() - 1;
        chain(points, slot);
        Way way = new Way(points);
        way.mass = way.d[onMass];
        return way;
    }

    /** Down the backs of the ants that hold her, to her own place. */
    private void chain(List<float[]> points, Slot slot) {
        List<Slot> chain = new ArrayList<>();
        for (Slot s = slot; s.up() >= 0; s = plan.slots.get(s.up())) {
            chain.add(plan.slots.get(s.up()));
        }
        for (int i = chain.size() - 1; i >= 0; i--) {
            Slot s = chain.get(i);
            Vector3f back = s.back(), o = s.out();
            float off = 2.0F * s.size().middle + OVER;
            points.add(point(s.at().x + back.x * s.size().middle + o.x * off * 0.5F, s.at().y + back.y * s.size().middle,
                    s.at().z + back.z * s.size().middle + o.z * off * 0.5F, o.x, o.y, o.z));
        }
        Vector3f back = slot.back();
        points.add(point(slot.at().x, slot.at().y, slot.at().z, back.x, back.y, back.z));
    }

    /** Along the roof from the last of {@code points} towards {@code x z}: round the blocks that are missing, where there is a way round. */
    private void round(List<float[]> points, float x, float z, int gaps) {
        float[] last = points.get(points.size() - 1);
        if (gaps == 0 || whole(last[0], last[2], x, z, gaps)) {
            return;
        }
        float[] best = null;
        float least = Float.MAX_VALUE;
        for (float bx = -2.2F; bx < 2.3F; bx += 0.55F) {
            for (float bz = -1.35F; bz < 1.4F; bz += 0.45F) {
                if (!space.has(bx, bz)) {
                    continue;
                }
                float way = (float) (Math.sqrt(sq(bx - last[0]) + sq(bz - last[2])) + Math.sqrt(sq(bx - x) + sq(bz - z)));
                if (way < least && whole(last[0], last[2], bx, bz, gaps) && whole(bx, bz, x, z, gaps)) {
                    least = way;
                    best = point(bx, UNDER, bz, 0, -1, 0);
                }
            }
        }
        if (best != null) {
            points.add(best);
        }
    }

    /** Whether the roof is whole over a straight way along it. */
    private static boolean whole(float ax, float az, float bx, float bz, int gaps) {
        int steps = 1 + (int) (Math.sqrt(sq(bx - ax) + sq(bz - az)) / 0.08F);
        for (int i = 0; i <= steps; i++) {
            float x = ax + (bx - ax) * i / steps, z = az + (bz - az) * i / steps;
            if (Math.abs(x) < CurtainPlan.HALF_WIDTH && (gaps >> CurtainState.roofCell(x, z) & 1) != 0) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- the fright

    private float letsGo(int k) {
        if (lets == null) {
            int n = plan.slots.size();
            float[] at = new float[n];
            List<Slot> order = new ArrayList<>(plan.slots);
            order.sort(java.util.Comparator.comparingInt(Slot::depth));
            for (Slot s : order) {
                int i = s.index();
                at[i] = 0.05F + 0.24F * s.at().distance(state.dropPoint()) + 0.20F * hash(i, 11) + 0.35F * hash(top(s).index(), 22);   // (strand by strand)
                if (s.up() >= 0) {              // she cannot hang on to one who has let go
                    at[i] = Math.min(at[i], at[s.up()] + 0.03F + 0.05F * hash(i, 12));
                }
            }
            lets = at;
        }
        return lets[k];
    }

    /** {@code t} seconds after the fright. */
    private void dropped(int k, float t, Spot spot) {
        Slot slot = plan.slots.get(k);
        int n = Math.min(plan.slots.size(), Math.max(state.from(), state.to()));
        boolean stays = k < Math.min(state.to(), plan.slots.size()) && !roofless(slot);
        float homeward = CALM + CALM_SPREAD * k / Math.max(1, n) + hash(k, 13);
        filling0(k, spot);
        if (spot.gait == Gait.GONE) {           // she was not in the room: she comes in when it is quiet again
            if (stays) {
                coming(slot, t - homeward, state.missing(), spot);
            }
            return;
        }
        float go = letsGo(k);
        if (t < go) {                           // in the first moment she hangs or walks where the fright met her
            if (spot.gait == Gait.HANG && t > go - LETS_GO) {
                spot.gait = Gait.LET_GO;
                spot.since = t - go + LETS_GO;
            }
            return;
        }
        float y0 = Math.max(0.0F, spot.at.y);
        Vector3f floor = b.set(spot.at.x + slot.out().x * (0.10F + 0.35F * hash(k, 14)), 0, spot.at.z + slot.out().z * (0.10F + 0.35F * hash(k, 14)));
        float in = (float) Math.sqrt(sq(floor.x / QUEEN_X) + sq(floor.z / QUEEN_Z));
        if (in < 1.0F) {
            float grow = (1.0F + 0.5F * sq(hash(k, 21))) / Math.max(in, 0.05F);
            floor.mul(Math.min(grow, 24.0F));
        }
        floor.x = space.insideX(floor.x);
        floor.z = space.insideZ(floor.z);
        inside(floor);
        // (who stood on the queen or the floor scrambles off)
        float fall = Math.max(fallTime(y0), (float) Math.sqrt(sq(floor.x - spot.at.x) + sq(floor.z - spot.at.z)) / 1.8F), since = t - go;
        float yaw = (float) (Math.PI * 2 * hash(k, 15));
        if (since < fall) {
            float u = since / fall;
            float aside = u * (1.5F - 0.5F * u);     // (outwards first, so nobody falls through the queen)
            spot.at.set(spot.at.x + (floor.x - spot.at.x) * aside, Math.max(0.0F, y0 - fallen(since)), spot.at.z + (floor.z - spot.at.z) * aside);
            q.rotationY(yaw);
            spot.turn.slerp(q, u);
            q.rotationAxis((float) Math.sin(Math.PI * u) * 0.9F, hash(k, 16) - 0.5F, 0.2F, hash(k, 17) - 0.5F);
            spot.turn.mul(q);
            spot.gait = Gait.FALL;
            spot.onMass = 0.0F;
            return;
        }
        since -= fall;
        float speed = slot.size().pace * FRIGHT;
        spot.onMass = 0.0F;
        // she runs round the queen's place from spot to spot; a spot is an angle and how far out
        float angle = (float) Math.atan2(floor.z / RING_Z, floor.x / RING_X), far = 0.4F * hash(k, 19);
        ring(angle, far, a);
        float x = floor.x, z = floor.z, walked = 0.0F, busy = LANDS * (0.55F + 0.45F * hash(k, 18));
        float end = homeward - go - fall;
        if (since < busy) {
            spot.at.set(x, 0, z);
            spot.turn.rotationY(yaw);
            spot.gait = Gait.LAND;
            spot.since = since;
            spot.walked = 0.0F;
            return;
        }
        float heading = yaw;
        for (int hop = 0; hop < HOPS; hop++) {
            // (more often towards the queen's two ends, where the hollow has most floor)
            float ends = Math.sin(2.0F * angle) > 0 ? -1.0F : 1.0F, turnTo = angle + (hash(k, 500 + hop) < 0.36F ? -ends : ends) * (0.05F + 0.6F * hash(k, 540 + hop)), out = evenly(hash(k, 580 + hop));
            ring(turnTo, out, a);
            float way = Math.max(0.05F, 1.08F * (float) Math.sqrt(sq(a.x - x) + sq(a.z - z)));
            float takes = way / speed, rests = hash(k, 660 + hop) < (hop < 4 ? 0.75F : 0.4F) ? 0.15F * hash(k, 620 + hop) : 1.5F * hash(k, 620 + hop);
            boolean last = busy + takes + rests > end || hop == HOPS - 1;
            if (since < busy + takes) {
                float u = (since - busy) / takes;
                between(x, z, angle, far, turnTo, out, hop, u, spot.at);
                between(x, z, angle, far, turnTo, out, hop, Math.min(1.0F, u + 0.06F), a);
                between(x, z, angle, far, turnTo, out, hop, Math.max(0.0F, u - 0.06F), ahead);
                a.sub(ahead);
                facing(ahead.set(a), up.set(0, 1, 0), spot.turn);
                inside(spot.at);
                spot.gait = Gait.WALK;
                spot.walked = walked + u * way;
                return;
            }
            between(x, z, angle, far, turnTo, out, hop, 0.94F, ahead);
            heading = (float) Math.atan2(-(a.x - ahead.x), -(a.z - ahead.z));
            busy += takes;
            walked += way;
            x = a.x;
            z = a.z;
            angle = turnTo;
            far = out;
            if (last || since < busy + rests) {
                float stand = last ? Math.max(end, busy) : busy + rests;
                if (since < stand) {
                    spot.at.set(x, 0, z);
                    inside(spot.at);
                    spot.turn.rotationY(heading);
                    spot.gait = Gait.STAND;
                    spot.walked = walked;
                    return;
                }
                break;
            }
            busy += rests;
        }
        float d = (since - Math.max(end, busy)) * slot.size().pace * BRISK * 1.25F;
        inside(a.set(x, 0, z));
        Way way = wayFromFloor(slot, a, stays);
        if (stays) {
            follow(way, slot, d, true, spot);
        } else if (d < way.length()) {          // her roof is gone: up the wall and out
            along(way, d, true, spot);
        } else {
            spot.gait = Gait.GONE;
        }
    }

    private void inside(Vector3f at) {
        if (soil != null) {
            soil.inside(at);
        }
    }

    /** Where she was when the fright came. */
    private void filling0(int k, Spot spot) {
        filling(k, state.dropAt(), state.before(), spot);
    }

    /** From spot to spot so many times at most. */
    private static final int HOPS = 24;
    /** The innermost round about the queen (blocks); the outermost goes to the hollow's corners. */
    private static final float RING_X = 0.80F, RING_Z = 0.42F;

    /** Rounds bulge towards the corners, so the running ants fill a hollow with corners and not an egg. */
    private static float bulge(float angle) {
        float s = (float) Math.sin(2.0F * angle);
        return 1.0F + 0.16F * s * s;
    }

    /** The outer edge is ragged, not a line (0 to 1 of the way out). */
    private static float edge(float angle) {
        return 0.76F + 0.13F * (float) Math.sin(3.0F * angle + 1.0F) + 0.11F * (float) Math.sin(7.0F * angle);
    }

    /** How far out, so that the floor round the queen is covered evenly and not only its rim. */
    private static float evenly(float dice) {
        return ((float) Math.sqrt(0.10F + 0.90F * dice) - 0.316F) / 0.684F;
    }

    private void ring(float angle, float far, Vector3f out) {
        out.set(ringX(angle, far), 0, ringZ(angle, far));
    }

    private void between(float x, float z, float angle, float far, float turnTo, float out, int hop, float u, Vector3f to) {
        ring(angle + (turnTo - angle) * u, far + (out - far) * u, to);
        if (hop == 0) {                         // from where she landed onto the ring
            to.x += (x - ringX(angle, far)) * (1.0F - u);
            to.z += (z - ringZ(angle, far)) * (1.0F - u);
        }
    }

    private float ringX(float angle, float far) {
        float cos = (float) Math.cos(angle), way = Math.max(0.0F, space.wall(cos) - 1.04F);
        return space.insideX((RING_X + way * far * edge(angle)) * bulge(angle) * cos);
    }

    private float ringZ(float angle, float far) {
        float sin = (float) Math.sin(angle), way = Math.max(0.0F, (sin < 0 ? -space.back() : space.front()) - 0.55F);
        return space.insideZ((RING_Z + way * far * edge(angle)) * bulge(angle) * sin);
    }

    /** {@link CurtainRoom}'s drifts of loose earth before its side walls: how high the floor lies there. */
    private static float ground(float x, float z) {
        float in = Math.min(Math.abs(x) - 2.0F, 0.5F - Math.abs(z)) + 0.12F;
        return in <= 0 ? 0.0F : (x < 0 ? 0.25F : 0.125F) * Math.min(1.0F, in / 0.24F);
    }

    private void onGround(Spot spot) {
        if (soil != null && spot.at.y < 0.25F && spot.gait != Gait.GONE) {
            float high = soil.floorAt(spot.at.x, spot.at.z);
            if (high <= CurtainSoil.LUMP) {
                spot.at.y = Math.max(spot.at.y, high);
            }
        }
        if (space.own() && spot.at.y < 0.25F && spot.gait != Gait.GONE) {
            spot.at.y = Math.max(spot.at.y, ground(spot.at.x, spot.at.z));
        }
    }

    private static float fallen(float t) {
        float reach = FASTEST / GRAVITY;
        return t < reach ? 0.5F * GRAVITY * t * t : 0.5F * FASTEST * reach + FASTEST * (t - reach);
    }

    private static float fallTime(float height) {
        float reach = FASTEST / GRAVITY, first = 0.5F * FASTEST * reach;
        return Math.max(0.05F, height < first ? (float) Math.sqrt(2.0F * height / GRAVITY) : reach + (height - first) / FASTEST);
    }

    private static float sq(float v) {
        return v * v;
    }

    /** A steady dice throw (0 to 1) for ant {@code k}, a different one for each {@code salt}. */
    public static float hash(int k, int salt) {
        int h = k * 0x9E3779B1 ^ salt * 0x85EBCA77;
        h ^= h >>> 15;
        h *= 0xC2B2AE3D;
        h ^= h >>> 13;
        h *= 0x27D4EB2F;
        h ^= h >>> 16;
        return (h >>> 8) / (float) (1 << 24);
    }
}
