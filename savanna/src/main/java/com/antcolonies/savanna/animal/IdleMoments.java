package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An animal's idle moments (2026-12-24, {@code docs/plans/idle-moments.md}): the small things it does by chance while nothing
 * is the matter, alone or with another of its kind. Its day asks at the start of a calm pause ({@link #roll}); what comes is
 * drawn by weight from its table, never the same twice in a row, and only where there is room for it. Whatever presses (a
 * fright, a hurt, food, a hunt) breaks it off at once ({@link Idler#atEase}, and every goal above {@link #goal}), for both of
 * a pair. Nothing of it is saved.
 * <p>
 * A pair is a duet ({@link Duets}): the one that must not move for it stays (a resting one lies on), the other, or both, walk
 * up; no way there leads through the one that stays. Seen on demand: an animal with the tag {@code idle.<moment>} does that
 * one each time.
 *
 * @param <T> the animal
 */
final class IdleMoments<T extends PathfinderMob & IdleMoments.Idler<T>> {
    /** An animal that has idle moments. */
    interface Idler<T extends PathfinderMob & Idler<T>> extends Duets.Dancer {
        IdleMoments<T> idles();

        /** Whether nothing is the matter: free, unhurt, not after or away from anything. It may lie. */
        boolean atEase();

        /** Asks it to stand; true once it does. */
        boolean toFeet();

        /** Starts the moment's clip; whether it still plays; and stops it where it is. */
        void act(String clip);

        boolean acts(String clip);

        void stopActing();

        /** The speed setting it walks up with. */
        double stroll(boolean far);

        /** What comes before the clip, once a tick while it stands ({@code ticks} counts from 0). */
        default Before before(String moment, int ticks) {
            return Before.READY;
        }

        /** What comes after a moment that played out, once a tick; true when done. */
        default boolean after(String moment, int ticks) {
            return true;
        }
    }

    /** Not yet, now, or not at all. */
    enum Before {
        WAIT, READY, NO
    }

    /** Which of a pair does not move for it. */
    enum Stays {
        NEITHER, A, B
    }

    /**
     * One moment of the table.
     *
     * @param name    its clip, or its duet
     * @param weight  how often it comes, beside the others
     * @param who     who may do it now (of a pair: the one that begins it), room for it counted
     * @param stays   for a pair, which one stays; null alone
     * @param beginsB whether the one that begins it is the duet's B
     * @param partner who the other may be
     */
    record Moment<T>(String name, int weight, Predicate<T> who, @Nullable Stays stays, boolean beginsB, Predicate<T> partner) {
        static <T> Moment<T> alone(String name, int weight, Predicate<T> who) {
            return new Moment<>(name, weight, who, null, false, t -> false);
        }
    }

    static final String TAG = "idle.";
    /** A partner is looked for this near (blocks), and they have this long to come together (ticks). */
    private static final double PARTNER_NEAR = 9.0;
    private static final int COMES = 260;
    /** How far two may be from the sizes their duet was made for: drawn at just those while it plays ({@link Duets.Player#fit}). A cub is outgrown at two days. */
    private static final double SIZE_SPREAD = 0.25;
    /** Left alone by its goal this long, a moment is over (ticks); a way past another keeps this clear of it, and one of their kind that lies by must be this far off (blocks). */
    private static final int LOST = 20;
    private static final double PASS_CLEAR = 0.1, MATE_CLEAR = 1.4;

    private static final int BEFORE = 0, GATHER = 1, PLAY = 2, AFTER = 3;

    private final T mob;
    private final List<Moment<T>> table;
    /** From one moment to the next that may come (ticks). */
    private final int rest;
    @Nullable
    private Moment<T> now, last;
    @Nullable
    private Pair<T> pair;
    private int phase, clock, heard, notBefore;

    IdleMoments(T mob, int rest, List<Moment<T>> table) {
        this.mob = mob;
        this.rest = rest;
        this.table = table;
    }

    /** Whether it is in one, from the first step of it on. */
    boolean on() {
        return now != null;
    }

    /** Whether it was the one that began this. */
    boolean begunByIt() {
        return now != null && (pair == null || mob == (now.beginsB() ? pair.b : pair.a));
    }

    /** The moment it is in, or "". */
    String name() {
        return now == null ? "" : now.name();
    }

    /** The one its tag asks for, or null. */
    @Nullable
    String asked() {
        for (String tag : mob.getTags()) {
            if (tag.startsWith(TAG)) {
                return tag.substring(TAG.length());
            }
        }
        return null;
    }

    /** A calm pause begins: by this chance a moment fills it. Whether one does. */
    boolean roll(float chance) {
        String asked = asked();
        if (asked == null && (mob.tickCount < notBefore || mob.getRandom().nextFloat() >= chance)) {
            return false;
        }
        List<Moment<T>> may = new ArrayList<>(table);
        may.removeIf(m -> asked != null ? !m.name().equals(asked) : m == last);
        return draw(may);
    }

    /** Begins this one, if it may now. */
    boolean begin(String name) {
        List<Moment<T>> may = new ArrayList<>(table);
        may.removeIf(m -> !m.name().equals(name));
        return draw(may);
    }

    /** Draws by weight; one there is no room or partner for is put aside, and another drawn. */
    private boolean draw(List<Moment<T>> may) {
        if (now != null || !mob.atEase()) {
            return false;
        }
        while (!may.isEmpty()) {
            int dice = mob.getRandom().nextInt(may.stream().mapToInt(Moment::weight).sum()), at = 0;
            while ((dice -= may.get(at).weight()) >= 0) {
                at++;
            }
            Moment<T> m = may.remove(at);
            if (m.who().test(mob) && (m.stays() == null || pairUp(m))) {
                enter(m);
                return true;
            }
        }
        return false;
    }

    private void enter(Moment<T> m) {
        now = m;
        phase = BEFORE;
        clock = 0;
        heard = mob.tickCount;
    }

    /** Whether the ground round it is flat and open this far out (blocks at its full size), with no other animal there. */
    static boolean room(LivingEntity e, double reach) {
        double r = reach * e.getScale();
        int floor = Mth.floor(e.getY() + 0.01);
        if (!e.onGround() || e.isInWater() || Math.abs(e.getY() - floor) > 0.07) {
            return false;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(e.getX() - r); x <= Mth.floor(e.getX() + r); x++) {
            for (int z = Mth.floor(e.getZ() - r); z <= Mth.floor(e.getZ() + r); z++) {
                if (!LandReady.at(e.level(), p.set(x, floor, z)) || !e.level().getBlockState(p).getCollisionShape(e.level(), p).isEmpty()
                        || !e.level().getFluidState(p).isEmpty() || !e.level().getBlockState(p.set(x, floor + 1, z)).getCollisionShape(e.level(), p).isEmpty()
                        || !e.level().getBlockState(p.set(x, floor - 1, z)).isFaceSturdy(e.level(), p, Direction.UP)) {
                    return false;
                }
            }
        }
        AABB ring = new AABB(e.getX() - r, e.getY(), e.getZ() - r, e.getX() + r, e.getY() + 1.5, e.getZ() + r);
        return e.level().getEntitiesOfClass(LivingEntity.class, ring, o -> o != e && o.isAlive() && !o.isSpectator() && o.getBbWidth() >= 0.3F).isEmpty();
    }

    // --- its course ---------------------------------------------------------------------------------------------------

    /** Once a tick of the animal's (server): broken off when something is the matter, or its goal has no turn. */
    void check() {
        if (now != null && (!mob.atEase() || mob.tickCount - heard > LOST)) {
            drop();
        }
    }

    /** Broken off, for both. */
    void drop() {
        if (pair != null) {
            pair.end(false);
        } else {
            clear();
        }
    }

    private void clear() {
        if (now == null) {
            return;
        }
        now = null;
        pair = null;
        notBefore = mob.tickCount + rest;
        mob.duet().cut();
        mob.stopActing();
    }

    private void tick() {
        heard = mob.tickCount;
        switch (phase) {
            case BEFORE -> {
                boolean lies = pair != null && pair.stays(mob);
                if (!lies && clock == 0 && !mob.toFeet()) {
                    return;
                }
                Before is = lies ? Before.READY : mob.before(now.name(), clock++);
                if (is == Before.NO) {
                    drop();
                } else if (is == Before.READY) {
                    last = now;
                    phase = pair == null ? PLAY : GATHER;
                    if (pair == null) {
                        mob.getNavigation().stop();
                        mob.act(now.name());
                    }
                }
            }
            case GATHER -> pair.tick(mob);
            case PLAY -> {
                face(mob, mob.yBodyRot, 0.0F);              // (Minecraft would turn its body after its head)
                if (!mob.acts(now.name())) {
                    phase = AFTER;
                    clock = 0;
                }
            }
            default -> {
                if (mob.after(now.name(), clock++)) {
                    clear();
                }
            }
        }
    }

    /** Turned this much toward a heading. */
    static void face(LivingEntity e, float yaw, float most) {
        float to = Mth.approachDegrees(e.yBodyRot, yaw, most);
        e.setYRot(to);
        e.yBodyRot = to;
        e.yHeadRot = to;
    }

    /** The goal that holds an animal in its moment; below what presses, above its following and its day. (Made with the animal: it has no moments yet then.) */
    static <T extends PathfinderMob & Idler<T>> Goal goal(T mob) {
        return new Goal() {
            {
                setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                return mob.idles().on();
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }

            @Override
            public void start() {
                mob.getNavigation().stop();
            }

            @Override
            public void tick() {
                if (mob.idles().on()) {
                    mob.idles().tick();
                }
            }

            @Override
            public void stop() {
                mob.idles().drop();
                mob.getNavigation().stop();
            }
        };
    }

    // --- a pair -------------------------------------------------------------------------------------------------------

    /** Finds a partner near by and ground to play on, the nearest first. */
    @SuppressWarnings("unchecked")
    private boolean pairUp(Moment<T> m) {
        Duets.Duet d = mob.duet().table().duet(m.name());
        if (d == null) {
            return false;
        }
        List<T> near = mob.level().getEntitiesOfClass((Class<T>) mob.getClass(), mob.getBoundingBox().inflate(PARTNER_NEAR, 1.0, PARTNER_NEAR),
                o -> o != mob && !o.idles().on() && o.atEase() && m.partner().test(o)
                        && d.sizeMiss((m.beginsB() ? o : mob).getScale(), (m.beginsB() ? mob : o).getScale()) <= SIZE_SPREAD);
        near.sort(Comparator.comparingDouble(mob::distanceToSqr));
        for (T o : near) {
            T a = m.beginsB() ? o : mob, b = m.beginsB() ? mob : o;
            Duets.Stage st = stage(d, m.stays(), a, b);
            if (st != null) {
                Pair<T> p = new Pair<>(a, b, d, st, m.stays());
                pair = p;
                o.idles().enter(m);
                o.idles().pair = p;
                SavannaMod.LOGGER.debug("[idle] {} and {}: {}", a.getId(), b.getId(), m.name());
                return true;
            }
        }
        return false;
    }

    /** Where it is played: on the one that stays, as it stands or lies, else between the two or a step or two off; null: no room. */
    @Nullable
    private static <T extends PathfinderMob> Duets.Stage stage(Duets.Duet d, Stays stays, T a, T b) {
        double size = d.stageSize(a.getScale(), b.getScale());
        Duets.Stage st = switch (stays) {
            case A -> Duets.Stage.onA(d, a.position(), a.yBodyRot, size);
            case B -> Duets.Stage.onB(d, b.position(), b.yBodyRot, size);
            case NEITHER -> Duets.Stage.between(d, a.position(), b.position(), size);
        };
        // (a resting clan lies close: one of them that lies clear of the two and of the way up is not in the way)
        Vec3 up = st.spot(d, true);
        if (Duets.fits(d, st, a, b, e -> stays == Stays.A && e.getClass() == a.getClass()
                && HomeGroup.flat(e.position(), a.getX(), a.getZ()) >= MATE_CLEAR && HomeGroup.flat(e.position(), up.x, up.z) >= MATE_CLEAR)) {
            return st;
        }
        for (int k = 0; stays == Stays.NEITHER && k < 8; k++) {
            Duets.Stage by = st.moved(2.0 * Math.cos(k * Math.PI / 4.0), 2.0 * Math.sin(k * Math.PI / 4.0));
            if (Duets.fits(d, by, a, b)) {
                return by;
            }
        }
        return null;
    }

    /** Two of them at one moment, from the walk to their places to its end; both hold the same one. */
    private static final class Pair<T extends PathfinderMob & Idler<T>> {
        private final T a, b;
        private final Duets.Duet duet;
        private final Duets.Stage stage;
        private final Stays stays;
        private final long since;
        private boolean readyA, readyB, playing;
        private long start;

        Pair(T a, T b, Duets.Duet duet, Duets.Stage stage, Stays stays) {
            this.a = a;
            this.b = b;
            this.duet = duet;
            this.stage = stage;
            this.stays = stays;
            since = a.level().getGameTime();
        }

        boolean stays(T e) {
            return stays == (e == a ? Stays.A : Stays.B);
        }

        /** One of the two, each tick from when it is on its way. */
        void tick(T e) {
            T o = e == a ? b : a;
            if (!o.isAlive() || o.isRemoved() || o.idles().pair != this) {
                end(false);
            } else if (playing) {
                if (!e.duet().on()) {
                    end(e.level().getGameTime() - start > duet.length());   // (else one was cut: the other lets go at once)
                }
            } else {
                if (e == a) {
                    readyA = gather(e, false);
                } else {
                    readyB = gather(e, true);
                }
                if (readyA && readyB) {
                    Duets.begin(duet, stage, a, b);
                    start = a.level().getGameTime();
                    playing = true;
                } else if (e.level().getGameTime() - since > COMES) {
                    end(false);
                }
            }
        }

        /** To its first spot, the last of it straight, round the one that stays, and turned its first way; true once it stands there. */
        private boolean gather(T e, boolean asB) {
            if (stays(e)) {
                face(e, stage.firstFacing(duet, asB), 4.0F);
                return stage.ready(duet, asB, e);
            }
            if (!e.toFeet()) {
                return false;
            }
            Vec3 at = stage.spot(duet, asB);
            double off = HomeGroup.flat(e.position(), at.x, at.z);
            if (off > Duets.READY * 0.8 * stage.size()) {
                T o = e == a ? b : a;
                Vec3 to = stays == Stays.NEITHER ? at : round(e.position(), at, o.position(), 0.5 * (e.getBbWidth() + o.getBbWidth()) + PASS_CLEAR);
                if (to == at && off > 2.5) {
                    if (e.getNavigation().isDone() || e.tickCount % 20 == 0) {
                        e.getNavigation().moveTo(at.x, at.y, at.z, e.stroll(off > 5.0));
                    }
                } else {
                    e.getNavigation().stop();
                    e.getMoveControl().setWantedPosition(to.x, to.y, to.z, e.stroll(false));
                }
                return false;
            }
            e.getNavigation().stop();
            e.setDeltaMovement(e.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            face(e, stage.firstFacing(duet, asB), 14.0F);
            return stage.ready(duet, asB, e);
        }

        /** Over for both: played out (then what comes after), or broken off where they stand. */
        void end(boolean played) {
            boolean both = played && a.idles().pair == this && b.idles().pair == this;
            for (T e : List.of(a, b)) {
                IdleMoments<T> i = e.idles();
                if (i.pair != this) {
                    continue;
                }
                i.pair = null;
                if (both) {
                    e.duet().cut();
                    i.phase = AFTER;
                    i.clock = 0;
                } else {
                    i.clear();
                }
            }
        }
    }

    /** The next point to walk to from p to q without coming within r of c: q itself, or a step round it, the shorter way. */
    static Vec3 round(Vec3 p, Vec3 q, Vec3 c, double r) {
        double keep = Math.min(r, HomeGroup.flat(q, c.x, c.z) - 0.05);
        if (!LionGoals.CubDuet.passesNear(p, q, c, keep)) {
            return q;
        }
        double from = Math.atan2(p.z - c.z, p.x - c.x), to = Math.atan2(q.z - c.z, q.x - c.x);
        double turn = Mth.clamp(Math.IEEEremainder(to - from, 2.0 * Math.PI), -0.9, 0.9);
        return new Vec3(c.x + (keep + 0.5) * Math.cos(from + turn), q.y, c.z + (keep + 0.5) * Math.sin(from + turn));
    }
}
