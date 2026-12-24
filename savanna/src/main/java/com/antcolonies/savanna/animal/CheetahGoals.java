package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.body.Placement;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The cheetah's goals ({@code docs/plans/cheetah.md}; every number my pick), the most pressing first: out of the water, away
 * from what it fears, its hunt ({@link CheetahHunt}), its meal, the way to prey out of its sight, its day (cooling down after a chase, lying up through the
 * midday heat and the night, a drink, wandering, and sitting on high ground looking out over the plain).
 */
final class CheetahGoals {
    private CheetahGoals() {
    }

    static void register(CheetahEntity c, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(c));                  // (no goal here takes its JUMP: fleeing it swims on, R14-2, R20-2)
        goals.addGoal(0, new SwimOutGoal(c, c.speedFor(CheetahEntity.WALK_PACE)));
        goals.addGoal(1, new FleeGoal(c));
        goals.addGoal(2, new CheetahHunt(c));
        goals.addGoal(3, new FeedGoal(c));
        goals.addGoal(4, new LiveLand.Back(c, () -> c.free() && !c.frightened() && c.tickCount >= c.restUntil && !c.panting() && !c.duet().on(),
                c::onFeet, () -> c.speedFor(CheetahEntity.TROT_PACE)));
        goals.addGoal(5, new SearchGoal(c));
        goals.addGoal(6, new DayGoal(c));
    }

    /**
     * Hungry and with no prey in its sight, it sets out at a trot for the nearest it may take ({@link PreySearch}), at any
     * hour; its hunt takes over as soon as it sees it.
     */
    static final class SearchGoal extends Goal {
        /** It comes this near by itself, should its hunt not have begun (blocks); frightened on its way, it waits this long (ticks). */
        private static final double NEAR = 24.0;
        private static final int WAIT = 600;
        private final CheetahEntity c;
        private final PreySearch<ImpalaEntity> search;
        private int from;
        private boolean over;

        SearchGoal(CheetahEntity c) {
            this.c = c;
            search = new PreySearch<>(c, ImpalaEntity.class, i -> CheetahHunt.wants(c, i));
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean may() {
            return c.free() && c.searches() && !c.frightened() && c.tickCount >= c.restUntil && !c.panting() && !c.duet().on();
        }

        @Override
        public boolean canUse() {
            return may() && c.tickCount >= from && c.onGround() && !c.isInWater() && search.look();
        }

        @Override
        public boolean canContinueToUse() {
            return !over && may() && search.prey() != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            over = false;
            c.searching = true;
            com.antcolonies.savanna.watch.WildTally.note(c, "sets out for prey");
        }

        @Override
        public void tick() {
            if (!over && c.onFeet()) {
                over = search.walk(c.speedFor(CheetahEntity.TROT_PACE), NEAR) || search.prey() == null;
            }
        }

        @Override
        public void stop() {
            c.searching = false;
            search.drop();
            c.getNavigation().stop();
            if (c.frightened()) {
                from = c.tickCount + WAIT;
            }
        }
    }

    /** Away from what frightened it, till it is 24 blocks off or its ten seconds are up. */
    static final class FleeGoal extends Goal {
        private final CheetahEntity c;
        private int repath;

        FleeGoal(CheetahEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return c.free() && c.frightened() && !c.duet().on();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            repath = 0;
            if (c.eating()) {
                c.setDoing(CheetahEntity.CALM);              // off from where it lies: its clips go into the gallop from any moment
            }
        }

        @Override
        public void tick() {
            if (!c.onFeet() || c.fright == null) {
                return;
            }
            if (c.distanceTo(c.fright) > 24.0F) {
                c.fright = null;
                return;
            }
            if (--repath <= 0 || c.getNavigation().isDone()) {
                repath = 20;
                Vec3 to = DefaultRandomPos.getPosAway(c, 16, 6, c.fright.position());
                if (to != null) {
                    c.getNavigation().moveTo(to.x, to.y, to.z, c.speedFor(CheetahEntity.FLEE_PACE));
                }
            }
        }

        @Override
        public void stop() {
            c.getNavigation().stop();
        }
    }

    /**
     * Its meal: its breath back after the kill, it lies down at its impala's carcass (or any impala carcass within 24 blocks)
     * and eats, each bite off the body as its clip's teeth close ({@link #BITES}). Full, or with no meat left, it chews to a
     * moment it can rise from and goes to lie down. Where it lies: {@link #places}.
     */
    static final class FeedGoal extends Goal {
        /** When a mouthful comes off in its {@code eat} loop (seconds; {@code tools/cheetah_meal.py}'s {@code BITES}). */
        private static final double[] BITES = {1.55, 2.85, 5.55, 12.9, 14.5};
        /** On a whole body nothing comes off before this one: the hide holds till it hauls, and the haunch gives way under its head. */
        private static final double GIVES = 5.55;
        /** It gets up here (it has gulped, its head is over the meat as {@code eat_up} begins), or as the loop ends. */
        private static final double GULPED = 11.42;
        /** So near its place it is eased onto it (blocks), a step at its walk and a turn at most so big a tick (degrees). */
        private static final double EASED = 0.6, EASE_TURN = 8.0;
        /** Not at the body after so many ticks it leaves it; near it, not at a place after so many it tries another, three at most. */
        private static final int WAY_TICKS = 1200, PLACE_TICKS = 300, TRIES = 3;
        private final CheetahEntity c;
        @Nullable
        private RemainsEntity carcass;
        @Nullable
        private Place place;
        private int since, tries, passed, taken;
        /** It has come near the body; it lies at its place (or is on its way down); it is through. */
        private boolean near, lying, over;
        /** The second of its eating it gets up at (below 0: it eats on). */
        private double leave;

        FeedGoal(CheetahEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!c.free() || c.meal <= 0 || c.frightened() || c.tickCount < c.restUntil || c.panting() || (c.tickCount + c.getId()) % 20 != 0) {
                return false;
            }
            carcass = null;
            double best = Double.MAX_VALUE;
            for (RemainsEntity r : c.level().getEntitiesOfClass(RemainsEntity.class, c.getBoundingBox().inflate(24.0, 6.0, 24.0),
                    r -> r.kind() == RemainsEntity.Kind.IMPALA && r.bitesLeft() > 0)) {
                if (c.distanceToSqr(r) < best) {
                    best = c.distanceToSqr(r);
                    carcass = r;
                }
            }
            if (carcass == null) {
                c.meal = 0;                                  // gone: another has eaten it
            }
            return carcass != null;
        }

        @Override
        public boolean canContinueToUse() {
            return c.free() && !over && carcass != null && carcass.isAlive() && !c.frightened() && (lying || carcass.bitesLeft() > 0);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            since = c.tickCount;
            place = null;
            tries = passed = 0;
            near = lying = over = false;
        }

        @Override
        public void stop() {
            c.getNavigation().stop();
            if (c.eating() && c.isInWater()) {
                c.setDoing(CheetahEntity.CALM);
            }
            if (c.meal <= 0 || carcass == null || carcass.bitesLeft() <= 0) {
                c.meal = 0;
                c.restUntil = c.tickCount + 1200;            // full: a minute's rest
            }
        }

        @Override
        public void tick() {
            if (!canContinueToUse()) {
                return;                                      // (the game asks whether a goal goes on only every other tick)
            }
            if (!lying) {
                if (!c.onFeet()) {
                    return;
                }
                if (place == null || c.tickCount % 20 == 0) {
                    place = choose();
                }
                if (place == null) {
                    leaveIt();
                    return;
                }
                if (!there()) {
                    return;
                }
                lying = true;
                taken = 0;
                leave = -1.0;
            }
            c.placement.place(place.x(), place.z(), place.yaw());
            if (c.want(CheetahEntity.EAT)) {
                eat();
            }
        }

        /** No way to it: left. */
        private void leaveIt() {
            c.meal = 0;
            over = true;
        }

        /** The nearest place to its own with level, open ground and nobody on it, of those not given up; with none, one with ground under its middle; or null. */
        @Nullable
        private Place choose() {
            List<Place> all = places(carcass);
            for (int strict = 1; strict >= 0; strict--) {
                for (int i = passed; i < all.size(); i++) {
                    Place p = all.get(i);
                    if ((strict == 1 ? roomToLie(c, p.x(), p.y(), p.z(), p.yaw()) : footing(c, p.x(), p.y(), p.z())) && !occupied(p)) {
                        return p;
                    }
                }
            }
            return null;
        }

        /** Whether another animal is on a place. */
        private boolean occupied(Place p) {
            AABB box = c.getDimensions(c.getPose()).makeBoundingBox(p.x(), p.y(), p.z());
            return !c.level().getEntitiesOfClass(LivingEntity.class, box, e -> e != c && e.isAlive() && !e.isSpectator() && e.getBbWidth() >= 0.4F).isEmpty();
        }

        /** Walks to its place and is eased onto it, turning as it steps: true once on it, facing its way. */
        private boolean there() {
            double dx = place.x() - c.getX(), dz = place.z() - c.getZ(), d = Math.sqrt(dx * dx + dz * dz);
            if (!near && d < 5.0) {
                near = true;
                since = c.tickCount;
            }
            if (d > EASED || Math.abs(place.y() - c.getY()) > 1.1) {
                if (c.tickCount - since > (near ? PLACE_TICKS : WAY_TICKS)) {
                    if (!near || ++tries >= TRIES) {
                        leaveIt();
                    }
                    since = c.tickCount;
                    passed = places(carcass).indexOf(place) + 1;
                    place = null;
                } else if (d < 1.5) {
                    c.getNavigation().stop();
                    c.getMoveControl().setWantedPosition(place.x(), place.y(), place.z(), c.speedFor(CheetahEntity.WALK_PACE));
                } else if (c.getNavigation().isDone() || c.tickCount % 20 == 0) {
                    c.getNavigation().moveTo(place.x(), place.y(), place.z(), c.speedFor(CheetahEntity.WALK_PACE));
                }
                return false;
            }
            c.getNavigation().stop();
            float off = Mth.wrapDegrees(place.yaw() - c.yBodyRot);
            double steps = Math.max(1.0, Math.ceil(Math.max(d / (CheetahEntity.WALK_PACE / 20.0), Math.abs(off) / EASE_TURN)));
            c.placement.place(c.getX() + dx / steps, c.getZ() + dz / steps, c.yBodyRot + (float) (off / steps));
            return steps <= 1.0;
        }

        /** Lying in its loop: the bites its clip has come to, and once it is full, up at the next moment it can rise from. */
        private void eat() {
            double loop = CheetahEntity.clips().ticks("eat") / 20.0, now = c.clipTick() * c.loopRate() / 20.0;
            if (now < 0.0) {
                return;
            }
            int round = (int) (now / loop);
            double at = now - round * loop;
            int due = round * BITES.length;
            for (double bite : BITES) {
                due += bite <= at ? 1 : 0;
            }
            for (; taken < due; taken++) {
                bite(BITES[taken % BITES.length]);
            }
            if (leave < 0.0 && (c.meal <= 0 || carcass.bitesLeft() <= 0)) {
                leave = round * loop + (at < GULPED ? GULPED : loop);
            }
            over = leave >= 0.0 && now >= leave;
        }

        private void bite(double at) {
            if (c.meal <= 0) {
                return;                                      // (full: it only chews)
            }
            c.playSound(SoundEvents.FOX_EAT, 0.8F, 0.7F);
            if (carcass.eaten() == 0 && at < GIVES) {
                return;
            }
            if (carcass.bite(c)) {
                c.meal--;
                c.hunger.ate(c.level().getGameTime(), CheetahEntity.A_BITE);
                c.heal(1.0F);
            }
        }
    }

    /** Where it lies at a body, and its heading. */
    record Place(double x, double y, double z, float yaw) {
    }

    /** Its own place at a body of size 1, from the body's middle: backward, to the body's left (blocks), its heading right of the body's (degrees). */
    private static final double BACK = 1.24, LEFT = 0.67, HEADING = 22.0;
    /** The least size a body counts as: at a fawn's its own size would have it lie on it. */
    private static final double SMALLEST = 0.8;
    /** The other places: so far round the body from its own (degrees), the nearest first, those round its back before those at its legs. */
    private static final int[] TURNS = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};

    /**
     * Its places at an impala's body: its own, where the meal's clips were made ({@code tools/cheetah_table.py}), then the
     * others round the body, where its mouth reaches as far over the meat. All grow with the body.
     */
    static List<Place> places(RemainsEntity body) {
        double size = Math.max(SMALLEST, body.size()), h = body.getYRot() * Mth.DEG_TO_RAD;
        double fx = -Math.sin(h), fz = Math.cos(h), lx = Math.cos(h), lz = Math.sin(h);
        double own = Math.toDegrees(Math.atan2(LEFT, BACK));
        List<Place> all = new ArrayList<>();
        for (int turn : TURNS) {
            double a = Math.toRadians(own + turn), back = Math.cos(a), left = Math.sin(a);
            // (half the body's length, its depth on the back's side and on the legs' side)
            double out = size * (turn == 0 ? Math.hypot(BACK, LEFT) : 0.79 + 1.0 / Math.hypot(back / 0.8, left / (left > 0.0 ? 0.4 : 0.65)));
            all.add(new Place(body.getX() + (lx * left - fx * back) * out, body.getY(), body.getZ() + (lz * left - fz * back) * out,
                    Mth.wrapDegrees(body.getYRot() + (float) HEADING + turn)));
        }
        return all;
    }

    /** Whether the ground there is level and open enough to lie on, heading that way: under its chest, middle and rump, and open to its nose and along its tail. */
    static boolean roomToLie(CheetahEntity c, double x, double y, double z, float yaw) {
        double r = yaw * Mth.DEG_TO_RAD, fx = -Math.sin(r), fz = Math.cos(r);
        for (double ahead : new double[] {0.6, 0.0, -0.7}) {
            for (double side : new double[] {-0.25, 0.25}) {
                if (!footing(c, x + fx * ahead + fz * side, y, z + fz * ahead - fx * side)) {
                    return false;
                }
            }
        }
        return open(c, x + fx, y, z + fz) && open(c, x - fx * 1.3, y, z - fz * 1.3);
    }

    /** Whether a spot has ground at this height, and is dry and open over it. */
    private static boolean footing(CheetahEntity c, double x, double y, double z) {
        return open(c, x, y, z) && !c.level().noBlockCollision(c, new AABB(x - 0.1, y - 0.12, z - 0.1, x + 0.1, y - 0.02, z + 0.1));
    }

    private static boolean open(CheetahEntity c, double x, double y, double z) {
        BlockPos at = BlockPos.containing(x, y + 0.1, z);
        return LandReady.at(c.level(), at) && c.level().getFluidState(at).isEmpty()
                && c.level().noBlockCollision(c, new AABB(x - 0.1, y + 0.1, z - 0.1, x + 0.1, y + 0.9, z + 0.1));
    }

    /** Turns on the spot to face a place; true once it does (within 20 degrees). */
    static boolean face(CheetahEntity c, double x, double z) {
        float to = (float) (Mth.atan2(z - c.getZ(), x - c.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float off = Mth.wrapDegrees(to - c.yBodyRot);
        float yaw = c.yBodyRot + Mth.clamp(off, -CheetahEntity.FACE_TURN, CheetahEntity.FACE_TURN);
        c.setYRot(yaw);
        c.yBodyRot = yaw;
        c.yHeadRot = yaw;
        return Math.abs(off) < 20.0F;
    }

    /**
     * Its day when nothing presses: it lies while it cools down; at midday it walks to shade within 20 blocks and lies up; at
     * night it lies where it is; once a day it drinks at water within 16; else it wanders (a new way every few seconds), and
     * now and then climbs the highest ground within 14 blocks and sits there 30 to 45 seconds looking out, its {@code lookout}
     * once in each stay. Full, it mostly lies in the shade near by or sits there, and seldom walks.
     */
    static final class DayGoal extends Goal {
        private static final int PAUSE = 0, GO = 1, TO_LOOKOUT = 2, LOOKOUT = 3, TO_WATER = 4, SIP = 5, TO_SHADE = 6;
        private final CheetahEntity c;
        private int step, timer;
        private boolean shadeTried, lookedOut;
        @Nullable
        private BlockPos water;

        DayGoal(CheetahEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return c.free() && !c.duet().on();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            pause();
        }

        @Override
        public void stop() {
            c.getNavigation().stop();
        }

        private void pause() {
            step = PAUSE;
            timer = 40 + c.getRandom().nextInt(100);
        }

        private boolean goTo(double x, double y, double z) {
            return c.getNavigation().moveTo(x, y, z, c.speedFor(CheetahEntity.WALK_PACE));
        }

        @Override
        public void tick() {
            if (c.doing() == CheetahEntity.BRAKE && !c.playedOut()) {
                return;                                      // out of its sprint first
            }
            if (c.isInWater() && step != TO_WATER && step != SIP) {
                ashore();
                return;
            }
            if (c.panting()) {
                pant();
                return;
            }
            if (c.tickCount < c.restUntil) {
                c.want(CheetahEntity.REST);
                return;
            }
            if (c.lyingUp()) {
                lieUp();
                return;
            }
            shadeTried = false;
            if (step != LOOKOUT && step != SIP && !c.onFeet()) {
                return;
            }
            RandomSource random = c.getRandom();
            switch (step) {
                case PAUSE -> {
                    if (--timer > 0) {
                        return;
                    }
                    if (c.drankDay != c.day()) {
                        c.drankDay = c.day();                // (looked for once a day; with none near, tomorrow again)
                        water = waterNear(16);
                        if (water != null && goTo(water.getX() + 0.5, water.getY() + 1.0, water.getZ() + 0.5)) {
                            step = TO_WATER;
                            timer = 600;
                            return;
                        }
                    }
                    boolean full = c.mood() == Hunger.Mood.FULL;
                    if (full && random.nextInt(3) > 0) {
                        BlockPos shade = WarthogGoals.shade(c.level(), c.blockPosition(), 20);
                        if (shade != null) {
                            goTo(shade.getX() + 0.5, shade.getY(), shade.getZ() + 0.5);
                        }
                        step = TO_SHADE;
                        timer = 500;
                        return;
                    }
                    if (random.nextInt(full ? 2 : 4) == 0) {
                        BlockPos high = lookout(14);
                        if (high != null && goTo(high.getX() + 0.5, high.getY(), high.getZ() + 0.5)) {
                            step = TO_LOOKOUT;
                            timer = 500;
                            return;
                        }
                    }
                    Vec3 on = LandRandomPos.getPos(c, 16, 5);
                    if (on != null && goTo(on.x, on.y, on.z)) {
                        step = GO;
                        timer = 500;
                    } else {
                        pause();
                    }
                }
                case GO -> {
                    if (c.getNavigation().isDone() || --timer <= 0) {
                        c.getNavigation().stop();
                        pause();
                    }
                }
                case TO_LOOKOUT -> {
                    if (c.getNavigation().isDone() || --timer <= 0) {
                        c.getNavigation().stop();
                        step = LOOKOUT;
                        timer = 600 + random.nextInt(300);
                        lookedOut = false;
                    }
                }
                case LOOKOUT -> {
                    if (--timer > 0) {
                        if (!lookedOut && c.doing() == CheetahEntity.SIT && timer >= CheetahEntity.doingTicks(CheetahEntity.LOOKOUT)
                                && c.clipTick() * c.loopRate() >= CheetahEntity.clips().ticks("sit")) {
                            lookedOut = c.want(CheetahEntity.LOOKOUT);   // (as its sitting comes round to its first pose)
                        }
                        if (c.doing() != CheetahEntity.LOOKOUT) {
                            c.want(CheetahEntity.SIT);
                        }
                    } else if (c.onFeet()) {
                        pause();
                    }
                }
                case TO_SHADE -> {
                    if (c.getNavigation().isDone() || --timer <= 0) {
                        c.getNavigation().stop();
                        c.restUntil = c.tickCount + 1200 + random.nextInt(1200);
                        pause();
                    }
                }
                case TO_WATER -> {
                    boolean there = water != null && HomeGroup.flat(c.position(), water.getX() + 0.5, water.getZ() + 0.5) < 1.6;
                    if (there || c.getNavigation().isDone()) {
                        c.getNavigation().stop();
                        step = there ? SIP : PAUSE;
                        timer = 200;
                    } else if (--timer <= 0) {
                        pause();
                    }
                }
                case SIP -> {
                    if (--timer <= 0 || water == null) {
                        if (c.doing() != CheetahEntity.DRINK || c.playedOut()) {
                            c.setDoing(CheetahEntity.CALM);
                            pause();
                        }
                    } else if (face(c, water.getX() + 0.5, water.getZ() + 0.5)) {
                        c.setDoing(CheetahEntity.DRINK);
                    }
                }
                default -> pause();
            }
        }

        /** Out of breath: it lies down and pants, once; where the ground is no place to lie it pants standing, and is rested then. */
        private void pant() {
            if (!c.pantDue || !Placement.onFloor(c)) {
                return;                                      // (at it: the clip plays out; or still coming down)
            }
            if (c.down() || roomToLie(c, c.getX(), c.getY(), c.getZ(), c.yBodyRot)) {
                c.pantDue = !c.want(CheetahEntity.PANT);
            } else if (c.want(CheetahEntity.PANT_STAND)) {
                c.pantDue = false;
                c.restUntil = 0;
            }
        }

        /** Wet, it goes on across to where it was going, or else to dry ground near by; it rests and looks about on land (R20-2). */
        private void ashore() {
            if (c.onFeet() && c.getNavigation().isDone() && c.tickCount % 10 == 0) {
                Vec3 dry = LandRandomPos.getPos(c, 10, 5);
                if (dry != null) {
                    goTo(dry.x, dry.y, dry.z);
                }
            }
        }

        /** Lying up: at midday it looks for shade once and walks there first. */
        private void lieUp() {
            step = PAUSE;
            timer = 40;
            if (!c.down() && !shadeTried) {
                shadeTried = true;
                BlockPos shade = c.dayTime() < CheetahEntity.NIGHT_FROM ? WarthogGoals.shade(c.level(), c.blockPosition(), 20) : null;
                if (shade != null && c.onFeet()) {
                    goTo(shade.getX() + 0.5, shade.getY(), shade.getZ() + 0.5);
                }
            }
            if (c.down() || c.getNavigation().isDone()) {
                c.want(CheetahEntity.REST);
            }
        }

        /** The highest dry ground of 16 columns tried within this many blocks, if it is higher than where it stands. */
        @Nullable
        private BlockPos lookout(int reach) {
            RandomSource random = c.getRandom();
            BlockPos at = c.blockPosition(), best = null;
            for (int i = 0; i < 16; i++) {
                int x = at.getX() + random.nextInt(reach * 2 + 1) - reach, z = at.getZ() + random.nextInt(reach * 2 + 1) - reach;
                if (!LandReady.at(c.level(), x, z)) {
                    continue;
                }
                BlockPos top = GroundTop.cell(c.level(), x, z);
                if (top.getY() >= (best == null ? at.getY() + 1 : best.getY() + 1) && top.getY() <= at.getY() + 8
                        && c.level().getFluidState(top).isEmpty() && c.level().getFluidState(top.below()).isEmpty()) {
                    best = top;
                }
            }
            return best;
        }

        /** The nearest open water within this many blocks, at most two below its feet, or null. */
        @Nullable
        private BlockPos waterNear(int reach) {
            BlockPos at = c.blockPosition(), best = null;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-reach, -2, -reach), at.offset(reach, 0, reach))) {
                if ((best == null || p.distSqr(at) < best.distSqr(at)) && LandReady.at(c.level(), p)
                        && c.level().getFluidState(p).is(FluidTags.WATER) && c.level().getFluidState(p.above()).isEmpty()) {
                    best = p.immutable();
                }
            }
            return best;
        }
    }
}
