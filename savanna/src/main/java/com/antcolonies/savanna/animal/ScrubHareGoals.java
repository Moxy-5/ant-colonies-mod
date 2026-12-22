package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The scrub hare's day (2026-11-28, {@code docs/plans/scrub-hare-game.md}; every number my pick, fun first, inspired by the
 * real hare): it watches (every few ticks, {@link #look}), bolts, sits up to watch, lies up in its form by day and forages
 * by night. Highest first: swimming, the bolt, watching, lying up, foraging.
 */
final class ScrubHareGoals {
    private ScrubHareGoals() {
    }

    /** How far from the middle of its home range it forages before it drifts back (blocks), and looks for a form (blocks). */
    static final double HOME_RANGE = 24.0;
    static final int FORM_REACH = 16;
    /** A bolt ends this far from what it ran from (blocks): 20, and up to 8 more. */
    static final double BOLT_FROM = 20.0, BOLT_MORE = 8.0;
    /** Each leg of a bolt reaches about this far (blocks), each turned a new way from the danger: its zigzag. */
    static final int LEG = 10;
    /** After a bolt it sits up and looks back this long (ticks: 3 s, and up to 3 more). */
    static final int LOOK_BACK = 60, LOOK_BACK_MORE = 60;
    /** Pressed flat in its form, it stays flat this long after the danger has gone from its notice (ticks). */
    static final int FLAT_AFTER = 100;
    /** Its watch is looked at this often (ticks). */
    static final int LOOK_EVERY = 4;

    static void register(ScrubHareEntity h, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(h));
        goals.addGoal(1, new BoltGoal(h));
        goals.addGoal(2, new WatchGoal(h));
        goals.addGoal(3, new LieUpGoal(h));
        goals.addGoal(4, new ForageGoal(h));
    }

    /**
     * Its watch (the server, every {@link #LOOK_EVERY} ticks): the danger nearest for its reach that it notices
     * ({@link ScrubHareEntity#noticeReach}) is what it is wary of; any danger inside its bolt reach sends it running.
     */
    static void look(ScrubHareEntity h) {
        if (!h.free() || (h.tickCount + h.getId()) % LOOK_EVERY != 0) {
            return;
        }
        Entity nearest = null;
        double best = Double.MAX_VALUE;
        Entity runFrom = null;
        double runBest = Double.MAX_VALUE;
        for (Entity e : h.level().getEntities(h, h.getBoundingBox().inflate(16.0), ScrubHareEntity::danger)) {
            double d = h.distanceTo(e);
            double notice = h.noticeReach(e);
            if (d < notice && d / notice < best) {
                best = d / notice;
                nearest = e;
            }
            double bolt = h.boltReach(e);
            if (d < bolt && d < runBest) {
                runBest = d;
                runFrom = e;
            }
        }
        if (nearest != null) {
            h.waryLast = h.tickCount;
        }
        h.wary = nearest;
        if (runFrom == null) {
            return;
        }
        if (!h.bolting()) {
            h.bolt(runFrom, null);
        } else {
            if (h.fright == null) {
                h.fright = runFrom;                          // ran from a hit: now from what it sees
            }
            h.boltUntil = Math.max(h.boltUntil, h.tickCount + LOOK_EVERY * 5);   // still on its heels: it keeps running
        }
    }

    /** The bolt: its run, leg after leg each turned a new way from the danger, till it is far enough off. */
    static final class BoltGoal extends Goal {
        private final ScrubHareEntity h;
        private double runTo;
        private int legs;

        BoltGoal(ScrubHareEntity h) {
            this.h = h;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return h.free() && h.bolting();
        }

        @Override
        public boolean canContinueToUse() {
            return h.free() && h.bolting();
        }

        @Override
        public void start() {
            runTo = BOLT_FROM + h.getRandom().nextDouble() * BOLT_MORE;
            legs = 0;
            nextLeg();
        }

        @Override
        public void tick() {
            Vec3 from = from();
            if (from == null) {
                h.boltUntil = h.tickCount;
                return;
            }
            if (h.getNavigation().isDone()) {
                if (h.position().distanceTo(from) >= runTo || legs >= 6) {
                    h.boltUntil = h.tickCount;               // far enough: it stops and looks back
                } else {
                    nextLeg();
                }
            }
        }

        @Override
        public void stop() {
            h.getNavigation().stop();
            h.sitUntil = h.tickCount + LOOK_BACK + h.getRandom().nextInt(LOOK_BACK_MORE + 1);
            h.boltUntil = Math.min(h.boltUntil, h.tickCount);
        }

        @Nullable
        private Vec3 from() {
            return h.fright != null && h.fright.isAlive() ? h.fright.position() : h.frightFrom;
        }

        private void nextLeg() {
            Vec3 from = from();
            if (from == null) {
                return;
            }
            legs++;
            Vec3 to = LandRandomPos.getPosAway(h, LEG, 4, from);
            if (to == null) {
                to = DefaultRandomPos.getPosAway(h, LEG, 4, from);
            }
            if (to == null) {
                Vec3 away = h.position().subtract(from).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
                to = h.position().add(away.scale(LEG));
            }
            h.getNavigation().moveTo(to.x, to.y, to.z, h.speedFor(ScrubHareEntity.RUN_SPEED));
        }
    }

    /**
     * Watching: something it has noticed, or the look back after a bolt. Out in the open it sits up and turns to watch;
     * lying up in its form it presses flat and keeps still.
     */
    static final class WatchGoal extends Goal {
        private final ScrubHareEntity h;

        WatchGoal(ScrubHareEntity h) {
            this.h = h;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return h.free() && !h.bolting() && (h.wary != null || h.tickCount < h.sitUntil);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            h.getNavigation().stop();
            h.setDoing(h.lyingUp() ? ScrubHareEntity.FLAT : ScrubHareEntity.CALM);
        }

        @Override
        public void tick() {
            Entity seen = h.wary != null ? h.wary : h.fright;
            if (h.doing() != ScrubHareEntity.FLAT && seen != null) {
                h.getLookControl().setLookAt(seen, 30.0F, 30.0F);   // its body turns to face it, a little at a time
            }
        }
    }

    /** By day: to its form in cover, and lying up there till dusk (pressed flat while a danger is near). */
    static final class LieUpGoal extends Goal {
        private final ScrubHareEntity h;
        private int tries;

        LieUpGoal(ScrubHareEntity h) {
            this.h = h;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return h.free() && !h.bolting() && h.wary == null && h.tickCount >= h.sitUntil && h.lyingUpTime();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            tries = 0;
            if (h.form == null || h.form.distSqr(h.blockPosition()) > FORM_REACH * FORM_REACH * 4) {
                h.form = findForm(h);
            }
            if (!atForm()) {
                go();
            }
        }

        @Override
        public void tick() {
            if (atForm()) {
                h.getNavigation().stop();
                boolean stillWary = h.tickCount - h.waryLast < FLAT_AFTER;
                h.setDoing(h.doing() == ScrubHareEntity.FLAT && stillWary ? ScrubHareEntity.FLAT : ScrubHareEntity.REST);
            } else if (h.getNavigation().isDone() && nearForm()) {
                // a route ends within about half a block of its end: the last bit straight onto the spot
                h.getMoveControl().setWantedPosition(h.form.getX() + 0.5, h.form.getY(), h.form.getZ() + 0.5,
                        h.speedFor(ScrubHareEntity.HOP_SPEED) * 0.6);
            } else if (h.getNavigation().isDone()) {
                if (++tries > 3) {
                    h.form = h.blockPosition();              // its form out of reach: it lies up where it is
                } else {
                    go();
                }
            }
        }

        @Override
        public void stop() {
            if (h.doing() == ScrubHareEntity.REST && !h.lyingUpTime()) {
                h.setDoing(ScrubHareEntity.CALM);            // dusk: up and out
            }
        }

        /** On its form: its middle within a quarter block of the spot's. */
        private boolean atForm() {
            return within(0.25);
        }

        private boolean nearForm() {
            return within(2.0);
        }

        private boolean within(double r) {
            return h.form != null && Math.abs(h.getX() - (h.form.getX() + 0.5)) < r && Math.abs(h.getZ() - (h.form.getZ() + 0.5)) < r
                    && Math.abs(h.getY() - h.form.getY()) < 1.0;
        }

        /** A route to the form's own cell (Minecraft's moveTo by a point is content to end a block short). */
        private void go() {
            h.getNavigation().moveTo(h.getNavigation().createPath(h.form, 0), h.speedFor(ScrubHareEntity.HOP_SPEED));
        }
    }

    /**
     * A form: the nearest ground spot within {@link #FORM_REACH} blocks in tall cover ({@link #coverAt} 2), looked for ring
     * by ring outward; else the nearest grass tuft (1); else where it stands. Asked once a day, at most 33 x 33 columns. My
     * pick: real scrub hares lie up in a scrape under a bush or in a grass tuft, often the same one day after day.
     */
    static BlockPos findForm(ScrubHareEntity h) {
        return findCover(h.level(), h.blockPosition(), FORM_REACH);
    }

    /**
     * The nearest ground spot within {@code reach} blocks of {@code here} in tall cover, else the nearest grass tuft, else
     * {@code here} (the hare's form, and the leopard tortoise's bed for the night, 2026-12-10).
     */
    static BlockPos findCover(Level level, BlockPos here, int reach) {
        BlockPos tuft = null;
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = here.getX() + dx, z = here.getZ() + dz;
                    BlockPos spot = new BlockPos(x, ScrubHareEntity.surface(level, x + 0.5, z + 0.5), z);
                    if (Math.abs(spot.getY() - here.getY()) > 4) {
                        continue;                            // up or down a cliff: not its patch
                    }
                    int cover = coverAt(level, spot);
                    if (cover == 2) {
                        return spot;
                    }
                    if (cover == 1 && tuft == null) {
                        tuft = spot;
                    }
                }
            }
        }
        return tuft != null ? tuft : here;
    }

    /**
     * How good a ground spot is for a form: 2 in tall cover ({@code #antcolonies:hare_cover}: tall grass, a big fern, tall dry
     * grass, a dead bush) or open beside a bush's leaves, a trunk or a raisin bush (at its foot under its sprays' tips; the
     * raisin bush plan's step 3); 1 in a short grass tuft or a fern; 0 not at all (no
     * dirt under it, water, or something solid in it).
     */
    static int coverAt(Level level, BlockPos spot) {
        BlockState ground = level.getBlockState(spot.below());
        if (!ground.is(BlockTags.DIRT) || !level.getFluidState(spot).isEmpty()) {
            return 0;
        }
        BlockState in = level.getBlockState(spot);
        if (in.is(com.antcolonies.savanna.registry.SavannaTags.HARE_COVER)) {
            return 2;
        }
        boolean tuft = in.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS) || in.is(net.minecraft.world.level.block.Blocks.FERN)
                || in.is(com.antcolonies.savanna.registry.SavannaBlocks.DRY_GRASS.get());
        if (!tuft && !in.isAir()) {
            return 0;
        }
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockState by = level.getBlockState(spot.relative(side));
            if (by.is(BlockTags.LEAVES) || by.is(BlockTags.LOGS)
                    || com.antcolonies.savanna.block.bush.RaisinBushGuardBlock.leafyAt(level, spot.relative(side), by)) {
                return 2;
            }
        }
        return tuft ? 1 : 0;
    }

    /**
     * By night: it grazes, hops on to the next patch, sits up to look round, washes its face and now and then rests, in
     * its home range.
     */
    static final class ForageGoal extends Goal {
        private final ScrubHareEntity h;
        /** What it is on: grazing, hopping on, sitting up, washing, resting; and until when (its tick). */
        private int on, until;
        static final int GRAZING = 0, HOPPING = 1, SITTING = 2, WASHING = 3, RESTING = 4;

        ForageGoal(ScrubHareEntity h) {
            this.h = h;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return h.free() && !h.bolting() && h.wary == null && h.tickCount >= h.sitUntil && !h.lyingUpTime();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            begin(h.lyingUp() ? SITTING : h.getRandom().nextFloat() < 0.6F ? GRAZING : HOPPING);
        }

        @Override
        public void tick() {
            boolean done = switch (on) {
                case HOPPING -> h.getNavigation().isDone() || h.tickCount >= until;
                case WASHING -> h.doing() != ScrubHareEntity.WASH;
                default -> h.tickCount >= until;
            };
            if (done) {
                float r = h.getRandom().nextFloat();
                begin(switch (on) {
                    case GRAZING -> r < 0.55F ? HOPPING : r < 0.8F ? SITTING : r < 0.9F ? WASHING : RESTING;
                    case HOPPING -> r < 0.8F ? GRAZING : SITTING;
                    default -> r < 0.6F ? GRAZING : HOPPING;
                });
            }
        }

        @Override
        public void stop() {
            h.getNavigation().stop();
        }

        private void begin(int what) {
            on = what;
            var rnd = h.getRandom();
            switch (what) {
                case GRAZING -> {
                    h.getNavigation().stop();
                    h.setDoing(ScrubHareEntity.GRAZE);
                    until = h.tickCount + 200 + rnd.nextInt(401);
                }
                case HOPPING -> {
                    Vec3 to = null;
                    if (h.home != null && h.home.distToCenterSqr(h.position()) > HOME_RANGE * HOME_RANGE) {
                        to = LandRandomPos.getPosTowards(h, 8, 3, Vec3.atBottomCenterOf(h.home));
                    }
                    if (to == null) {
                        to = LandRandomPos.getPos(h, 6, 2);
                    }
                    if (to == null || to.distanceToSqr(h.position()) < 4.0) {
                        begin(SITTING);
                        return;
                    }
                    h.setDoing(ScrubHareEntity.CALM);
                    h.getNavigation().moveTo(to.x, to.y, to.z, h.speedFor(ScrubHareEntity.HOP_SPEED));
                    until = h.tickCount + 160;
                }
                case SITTING -> {
                    h.getNavigation().stop();
                    h.setDoing(ScrubHareEntity.CALM);
                    until = h.tickCount + 60 + rnd.nextInt(101);
                }
                case WASHING -> {
                    h.getNavigation().stop();
                    h.setDoing(ScrubHareEntity.WASH);
                }
                default -> {
                    h.getNavigation().stop();
                    h.setDoing(ScrubHareEntity.REST);
                    until = h.tickCount + 600 + rnd.nextInt(1201);
                }
            }
        }
    }
}
