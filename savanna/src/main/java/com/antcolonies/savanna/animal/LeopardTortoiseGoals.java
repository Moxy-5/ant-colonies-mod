package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The leopard tortoise's day (2026-12-10, {@code docs/plans/leopard-tortoise-game.md}; every number my pick, fun first,
 * inspired by the real tortoise). It watches for what it fears every few ticks ({@link #look}); highest first: swimming,
 * its shell, the night in cover, the morning sun, the midday shade, its drink, grazing. Every clip plays for its reason
 * (the user's rule): it grazes at grass at its beak, walks on to grass it sees, lies down for the sun or the shade, pulls
 * in at what it fears and to sleep.
 */
final class LeopardTortoiseGoals {
    private LeopardTortoiseGoals() {
    }

    /** How far from where it first came it grazes before it heads back (blocks). */
    static final double HOME_RANGE = 16.0;
    /** How far it looks for cover for the night, sun to bask in, shade at midday, water to drink and grass (blocks). */
    static final int BED_REACH = 12, SUN_REACH = 8, SHADE_REACH = 24, WATER_REACH = 24, GRASS_REACH = 6;
    /** Grazing: a bite this often (ticks), 3 bites a tall plant, 2 a short one, then on to the next. */
    static final int BITE_EVERY = 160;
    /** How far off it smells ripe melons (blocks), and how many bites they are. */
    static final int MELON_REACH = 12, MELON_BITES = 4;
    /**
     * The last bit straight onto a plant takes at most this long (ticks, about 3 blocks), else something stands between; it
     * looks for another plant at most this often (ticks), and leaves alone at most so many it could not get to.
     */
    static final int STRAIGHT_ON = 300, SEEK_EVERY = 20, MISSED_MOST = 24;
    /** Whether it has gone straight on at a spot for its rest or drink too long ({@link #STRAIGHT_ON} at size 1): it cannot get there. */
    private static boolean stuck(LeopardTortoiseEntity t, int ticks) {
        return ticks > STRAIGHT_ON / Math.max(0.2F, t.getScale());
    }

    /** A drink lasts this long, and up to this much more (ticks). */
    static final int DRINK_TICKS = 160, DRINK_MORE = 120;
    /** Its watch is looked at this often (ticks). */
    static final int LOOK_EVERY = 4;

    /**
     * Its goals. None takes the jump: Minecraft's swim goal holds it in water over 0.4 deep, and a goal asking for it too
     * would be stopped there the tick it began (BUGS 646, the warthog's lesson), so the swim goal runs beside them.
     */
    static void register(LeopardTortoiseEntity t, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(t));
        goals.addGoal(1, new ShellGoal(t));
        goals.addGoal(2, new RestGoal(t, Rest.NIGHT));
        goals.addGoal(3, new RestGoal(t, Rest.SUN));
        goals.addGoal(4, new RestGoal(t, Rest.SHADE));
        goals.addGoal(5, new DrinkGoal(t));
        goals.addGoal(6, new GrazeGoal(t));
    }

    /**
     * Its watch (the server, every {@link #LOOK_EVERY} ticks): the nearest thing it fears within its reach
     * ({@link LeopardTortoiseEntity#fearReach}; in its shell anything of them within {@link LeopardTortoiseEntity#SHELL_KEEP})
     * keeps it in its shell {@link LeopardTortoiseEntity#SHELL_AFTER} ticks more. Distances are flat, to the other's side
     * nearest its middle, within 3 blocks up or down.
     */
    static void look(LeopardTortoiseEntity t) {
        if (!t.free() || (t.tickCount + t.getId()) % LOOK_EVERY != 0) {
            return;
        }
        boolean in = t.inShell();
        Entity nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity e : t.level().getEntities(t, t.getBoundingBox().inflate(7.0, 3.0, 7.0), e -> LeopardTortoiseEntity.fearReach(e) > 0)) {
            double d = HomeGroup.flat(e.position(), t.getX(), t.getZ()) - e.getBbWidth() * 0.5;
            double reach = LeopardTortoiseEntity.fearReach(e);
            if (in) {
                reach = Math.max(reach, LeopardTortoiseEntity.SHELL_KEEP);
            }
            if (d < reach && d < best) {
                best = d;
                nearest = e;
            }
        }
        t.feared = nearest;
        if (nearest != null) {
            t.shellUntil = Math.max(t.shellUntil, t.tickCount + LeopardTortoiseEntity.SHELL_AFTER);
        }
    }

    /** Its shell: while it is afraid it keeps in (its snap at a face that struck it plays out first). */
    static final class ShellGoal extends Goal {
        private final LeopardTortoiseEntity t;

        ShellGoal(LeopardTortoiseEntity t) {
            this.t = t;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return t.free() && t.afraid();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            t.getNavigation().stop();
            if (!t.inShell() && t.doing() != LeopardTortoiseEntity.BITE) {
                t.hiss();                                    // (its snap came with its own hiss)
            }
        }

        @Override
        public void tick() {
            t.getNavigation().stop();
            if (t.doing() == LeopardTortoiseEntity.BITE && !t.playedOut()) {
                return;
            }
            t.want(LeopardTortoiseEntity.RETRACT_HOLD);
        }
    }

    /** The three rests of its day: asleep in cover by night, basking in the morning sun, lying in the midday shade. */
    enum Rest {
        NIGHT, SUN, SHADE
    }

    /**
     * Goes to its spot for the rest and rests there: the night in its shell in cover (the hare's cover rule, within
     * {@link #BED_REACH}), the morning sun lying on open ground (within {@link #SUN_REACH}, not while the sky is overcast),
     * the midday heat lying in the shade under a tree (within {@link #SHADE_REACH}). With no such spot near, or no way
     * there, it rests where it is.
     */
    static final class RestGoal extends Goal {
        private final LeopardTortoiseEntity t;
        private final Rest rest;
        private int tries, straight;

        RestGoal(LeopardTortoiseEntity t, Rest rest) {
            this.t = t;
            this.rest = rest;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean now() {
            return switch (rest) {
                case NIGHT -> t.nightTime();
                case SUN -> t.warmingTime() && !t.overcast();
                case SHADE -> t.middayTime();
            };
        }

        @Override
        public boolean canUse() {
            return t.free() && !t.afraid() && now();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            tries = 0;
            straight = 0;
            Level level = t.level();
            BlockPos here = t.blockPosition();
            t.spot = switch (rest) {
                case NIGHT -> ScrubHareGoals.findCover(level, here, BED_REACH);
                case SUN -> sunny(level, here, SUN_REACH);
                case SHADE -> WarthogGoals.shade(level, here, SHADE_REACH);
            };
        }

        @Override
        public void tick() {
            byte posture = rest == Rest.NIGHT ? LeopardTortoiseEntity.RETRACT_HOLD : LeopardTortoiseEntity.BASK;
            if (t.spot == null || within(t, t.spot, 0.4)) {
                t.getNavigation().stop();
                t.want(posture);
                return;
            }
            if (t.doing() == posture) {
                return;                                      // resting already where it got to (its spot out of reach)
            }
            if (!t.onFeet()) {
                return;                                      // out of its shell, or up, first
            }
            if (t.getNavigation().isDone()) {
                if (within(t, t.spot, 2.0)) {
                    // a route ends within about half a block of its end: the last bit straight onto the spot
                    if (stuck(t, straight += 2)) {           // (a goal's turn comes every second tick)
                        t.spot = null;                       // a fence between: it rests where it is
                        return;
                    }
                    t.getMoveControl().setWantedPosition(t.spot.getX() + 0.5, t.spot.getY(), t.spot.getZ() + 0.5, t.walkSpeed());
                } else if (++tries > 3) {
                    t.spot = null;                           // no way there: it rests where it is
                } else {
                    t.getNavigation().moveTo(t.getNavigation().createPath(t.spot, 0), t.walkSpeed());
                }
            }
        }

        @Override
        public void stop() {
            t.getNavigation().stop();
            t.spot = null;
        }
    }

    /**
     * By day, once (from 15:00, out of the midday heat): to the nearest bank within {@link #WATER_REACH} and a drink there,
     * facing the water. No water near today, it goes without.
     */
    static final class DrinkGoal extends Goal {
        private final LeopardTortoiseEntity t;
        @Nullable
        private BlockPos stand, water;
        private int until, tries, straight;
        private boolean drinking;

        DrinkGoal(LeopardTortoiseEntity t) {
            this.t = t;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return t.free() && !t.afraid() && !t.nightTime() && t.dayTime() >= LeopardTortoiseEntity.MIDDAY_TO && t.drankDay != t.day();
        }

        @Override
        public boolean canContinueToUse() {
            return t.free() && !t.afraid() && !t.nightTime() && t.drankDay != t.day();
        }

        @Override
        public void start() {
            tries = 0;
            straight = 0;
            drinking = false;
            BlockPos[] found = WarthogGoals.bank(t.level(), t.blockPosition(), WATER_REACH);
            if (found == null) {
                t.drankDay = t.day();                        // no water near today
                stand = water = null;
                return;
            }
            stand = found[0];
            water = found[1];
        }

        @Override
        public void tick() {
            if (stand == null || water == null) {
                return;
            }
            if (drinking) {
                face(t, Vec3.atCenterOf(water));
                if (t.want(LeopardTortoiseEntity.DRINK) && t.tickCount >= until) {
                    t.drankDay = t.day();
                }
                return;
            }
            if (within(t, stand, 0.5)) {
                t.getNavigation().stop();
                drinking = true;
                until = t.tickCount + DRINK_TICKS + t.getRandom().nextInt(DRINK_MORE + 1);
                return;
            }
            if (!t.onFeet()) {
                return;
            }
            if (t.getNavigation().isDone()) {
                if (within(t, stand, 2.0)) {
                    if (stuck(t, straight += 2)) {
                        t.drankDay = t.day();                // a fence between: it goes without today
                        return;
                    }
                    t.getMoveControl().setWantedPosition(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, t.walkSpeed());
                } else if (++tries > 4) {
                    t.drankDay = t.day();                    // it cannot get there today
                } else {
                    t.getNavigation().moveTo(t.getNavigation().createPath(stand, 0), t.walkSpeed());
                }
            }
        }

        @Override
        public void stop() {
            t.getNavigation().stop();
            if (t.doing() == LeopardTortoiseEntity.DRINK) {
                t.setDoing(LeopardTortoiseEntity.CALM);
            }
        }
    }

    /**
     * By day: grass within its beak's reach it grazes, a bite every {@link #BITE_EVERY} ticks (3 at a tall plant, cropped
     * short; 2 at a short one, which is left: Minecraft's grass never grows back), then it plods on to the nearest grass it
     * sees 2 to {@link #GRASS_REACH} blocks off (toward home when it is past {@link #HOME_RANGE}); seeing none, it walks on
     * a few blocks to look. Ripe melons within {@link #MELON_REACH} blocks it goes to before any grass, and eats both up in
     * {@link #MELON_BITES} bites.
     */
    static final class GrazeGoal extends Goal {
        private final LeopardTortoiseEntity t;
        private static final int WALKING = 0, GRAZING = 1;
        private int on, until, bites, lastBite;
        /** The grass it is going to or grazing (null: walking to look), and the last one it grazed. */
        @Nullable
        private BlockPos plant, grazed;
        /** Plants it could not get to (behind a fence, up a ledge), left alone till it next starts grazing; and when it last looked for one. */
        private final List<BlockPos> missed = new ArrayList<>();
        private int soughtAt;

        GrazeGoal(LeopardTortoiseEntity t) {
            this.t = t;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return t.free() && !t.afraid() && !t.nightTime();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            grazed = plant = null;
            missed.clear();
            on = WALKING;
            until = t.tickCount;                             // it looks for its first plant on its first turn standing
        }

        @Override
        public void tick() {
            if (!t.onGround() && !t.isInLiquid()) {
                return;                                      // in the air (just come, or dropped): Minecraft plans no way there, and it would take its plant for out of reach
            }
            if (on == GRAZING) {
                if (plant == null || !Grazing.edible(t.level().getBlockState(plant))) {
                    seek();
                    return;
                }
                face(t, Vec3.atBottomCenterOf(plant));
                if (!t.want(LeopardTortoiseEntity.GRAZE)) {
                    lastBite = t.tickCount;                  // still coming out or getting up: its first bite once grazing
                    return;
                }
                if (t.tickCount - lastBite >= BITE_EVERY) {
                    lastBite = t.tickCount;
                    if (--bites <= 0 || !Grazing.fruit(t.level().getBlockState(plant))) { // (its melons go with the last bite)
                        Grazing.crop(t, plant, false);
                    }
                    if (bites <= 0) {
                        grazed = plant;
                        seek();
                    }
                }
                return;
            }
            if (!t.onFeet()) {
                return;
            }
            if (plant != null && reaches(t, plant)) {
                t.getNavigation().stop();
                graze();
                return;
            }
            if (t.tickCount >= until) {
                miss();
                return;
            }
            if (t.getNavigation().isDone()) {
                if (plant != null && HomeGroup.flat(t.position(), plant) < 2.5) {
                    until = Math.min(until, t.tickCount + STRAIGHT_ON);
                    // the route ends beside it: the last bit straight on till its beak reaches it
                    Vec3 at = Vec3.atBottomCenterOf(plant), dir = at.subtract(t.position()).multiply(1, 0, 1);
                    dir = dir.lengthSqr() < 1.0E-4 ? Vec3.ZERO : dir.normalize();
                    Vec3 to = at.subtract(dir.scale(beak(t)));
                    t.getMoveControl().setWantedPosition(to.x, t.getY(), to.z, t.walkSpeed());
                } else if (t.tickCount - soughtAt >= SEEK_EVERY) {
                    miss();                                  // its way ended short of it (or it was only walking to look)
                }
            }
        }

        /** It cannot get to its plant: it leaves that one alone and looks for another. */
        private void miss() {
            if (plant != null) {
                missed.add(plant);
                if (missed.size() > MISSED_MOST) {
                    missed.remove(0);
                }
            }
            seek();
        }

        @Override
        public void stop() {
            t.getNavigation().stop();
            if (t.doing() == LeopardTortoiseEntity.GRAZE) {
                t.setDoing(LeopardTortoiseEntity.CALM);
            }
        }

        private void graze() {
            on = GRAZING;
            var s = t.level().getBlockState(plant);
            bites = Grazing.fruit(s) ? MELON_BITES : Grazing.tall(s) ? 3 : 2;
            lastBite = t.tickCount;
        }

        /** The next grass to go to (or straight to grazing one at its beak), else a few blocks on to look. */
        private void seek() {
            on = WALKING;
            soughtAt = t.tickCount;
            BlockPos melons = t.home != null && HomeGroup.flat(t.position(), t.home) > HOME_RANGE ? null : Grazing.fruitNear(t.level(), t.blockPosition(), MELON_REACH);
            plant = melons != null && !melons.equals(grazed) && !missed.contains(melons) ? melons : nextPlant(t, grazed, missed);
            if (plant != null && reaches(t, plant)) {
                graze();
                return;
            }
            if (plant != null) {
                t.getNavigation().moveTo(t.getNavigation().createPath(plant, 1), t.walkSpeed());
                until = t.tickCount + 900;                   // 45 s: 6 blocks and round a bush at its plod
                return;
            }
            Vec3 to = null;
            if (t.home != null && HomeGroup.flat(t.position(), t.home) > HOME_RANGE) {
                to = LandRandomPos.getPosTowards(t, 6, 2, Vec3.atBottomCenterOf(t.home));
            }
            if (to == null) {
                to = LandRandomPos.getPos(t, 5, 2);
            }
            if (to != null) {
                t.getNavigation().moveTo(to.x, to.y, to.z, t.walkSpeed());
            }
            until = t.tickCount + 600;
        }
    }

    // --- shared pieces ------------------------------------------------------------------------------------------------

    /** How far ahead of its middle its beak is at its size (blocks). */
    static double beak(LeopardTortoiseEntity t) {
        return LeopardTortoiseEntity.BEAK_AHEAD * t.getScale();
    }

    /** Whether grass at {@code plant} is within its beak's reach (its neck stretches: a little over half a block past it). */
    static boolean reaches(LeopardTortoiseEntity t, BlockPos plant) {
        return Math.abs(plant.getY() - t.getBlockY()) <= 1 && HomeGroup.flat(t.position(), plant) <= beak(t) + 0.6;
    }

    /**
     * The nearest grass on the ground within {@link #GRASS_REACH} columns (at its level or one off), at least 2 blocks from
     * the one it last grazed and those it could not get to; past its home range, only grass on the way home. Null: none.
     */
    @Nullable
    static BlockPos nextPlant(LeopardTortoiseEntity t, @Nullable BlockPos grazed, List<BlockPos> missed) {
        Level level = t.level();
        BlockPos here = t.blockPosition();
        boolean homeward = t.home != null && HomeGroup.flat(t.position(), t.home) > HOME_RANGE;
        double homeNow = homeward ? HomeGroup.flat(t.position(), t.home) : 0.0;
        for (int r = 0; r <= GRASS_REACH; r++) {
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = here.getX() + dx, z = here.getZ() + dz;
                    if (!LandReady.at(level, new BlockPos(x, here.getY(), z))) {
                        continue;
                    }
                    BlockPos cell = GroundTop.cell(level, x, z);
                    if (Math.abs(cell.getY() - here.getY()) > 1 || !Grazing.edible(level.getBlockState(cell))) {
                        continue;
                    }
                    Vec3 middle = Vec3.atBottomCenterOf(cell);
                    if (grazed != null && HomeGroup.flat(middle, grazed) < 2.0 || missed.stream().anyMatch(m -> HomeGroup.flat(middle, m) < 2.0)) {
                        continue;
                    }
                    if (homeward && HomeGroup.flat(Vec3.atBottomCenterOf(cell), t.home) >= homeNow) {
                        continue;
                    }
                    double d = dx * dx + dz * dz;
                    if (d < bestD) {
                        bestD = d;
                        best = cell;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /**
     * The nearest sunny ground within {@code reach} columns: soil open to the sky (nothing over it that blocks a fall, so
     * no leaves), dry, its feet's cell and the one over it clear, within 3 up or down; or null.
     */
    @Nullable
    static BlockPos sunny(Level level, BlockPos from, int reach) {
        for (int r = 0; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = from.getX() + dx, z = from.getZ() + dz;
                    if (!LandReady.at(level, new BlockPos(x, from.getY(), z))) {
                        continue;
                    }
                    BlockPos cell = GroundTop.cell(level, x, z);
                    if (Math.abs(cell.getY() - from.getY()) > 3 || !level.getFluidState(cell).isEmpty()
                            || !level.getBlockState(cell.below()).is(BlockTags.DIRT)
                            || !level.getBlockState(cell).getCollisionShape(level, cell).isEmpty()
                            || !level.getBlockState(cell.above()).getCollisionShape(level, cell.above()).isEmpty()) {
                        continue;
                    }
                    if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= cell.getY()) {
                        return cell;
                    }
                }
            }
        }
        return null;
    }

    /** Whether its middle is within {@code r} of the spot's middle (flat), at its level. */
    static boolean within(LeopardTortoiseEntity t, BlockPos spot, double r) {
        return Math.abs(t.getX() - (spot.getX() + 0.5)) < r && Math.abs(t.getZ() - (spot.getZ() + 0.5)) < r
                && Math.abs(t.getY() - spot.getY()) < 1.0;
    }

    /** Turns it toward a place, at most its turn a tick (a slow, heavy turn). */
    static void face(LeopardTortoiseEntity t, Vec3 at) {
        if (HomeGroup.flat(t.position(), at.x, at.z) < 0.2) {
            return;
        }
        float yaw = (float) (Mth.atan2(at.z - t.getZ(), at.x - t.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        yaw = Mth.approachDegrees(t.getYRot(), yaw, LeopardTortoiseEntity.MAX_TURN);
        t.setYRot(yaw);
        t.setYBodyRot(yaw);
        t.setYHeadRot(yaw);
    }
}
