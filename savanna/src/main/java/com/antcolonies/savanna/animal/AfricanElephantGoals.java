package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.animal.AfricanElephantEntity.Does;
import com.antcolonies.savanna.block.HangingFruit;
import com.antcolonies.savanna.block.WaterberryLeavesBlock;
import com.antcolonies.savanna.registry.SavannaItems;
import com.antcolonies.savanna.registry.SavannaSounds;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.tree.Forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The elephant's goals ({@code docs/plans/african-elephant.md}; every number my pick): on its guard, and its day with the herd.
 */
final class AfricanElephantGoals {
    /** It wades in water up to this deep, and makes for the shore from deeper (blocks). */
    static final double WADES = 1.2;
    /** Farther than this from the grown one it goes to (blocks), a calf hurries, and frightened it calls out for her. */
    static final double CALF_FAR = 10.0;

    private AfricanElephantGoals() {
    }

    /** What counts as mud to throw (my pick): the savanna's own while it is soft, and Minecraft's. */
    static boolean mud(BlockState s) {
        return s.is(net.minecraft.world.level.block.Blocks.MUD) || s.getBlock() instanceof com.antcolonies.savanna.block.SavannaMudBlock
                && com.antcolonies.savanna.block.SavannaMudBlock.soft(s);
    }

    static void register(AfricanElephantEntity e, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(e) {
            /** It swims only where the water is over its back; shallower it walks (Minecraft's own hops from 0.4 blocks on). */
            @Override
            public boolean canUse() {
                return e.getFluidHeight(FluidTags.WATER) > e.getBbHeight() * 0.7 || e.isInLava();
            }
        });
        goals.addGoal(0, new SwimOutGoal(e, e.speedFor(AfricanElephantEntity.WALK_PACE), WADES));
        goals.addGoal(1, new GuardGoal(e));
        goals.addGoal(2, new HandGoal(e));
        goals.addGoal(2, new PushGoal(e));
        goals.addGoal(2, new FruitGoal(e));
        goals.addGoal(2, new NutGoal(e));
        goals.addGoal(2, new SniffGoal(e));
        goals.addGoal(3, new DayGoal(e));
    }

    private abstract static class ElephantGoal extends Goal {
        final AfricanElephantEntity e;

        ElephantGoal(AfricanElephantEntity e) {
            this.e = e;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            e.getNavigation().stop();
        }

        boolean go(Vec3 to, double pace) {
            return e.getNavigation().moveTo(to.x, to.y, to.z, e.speedFor(pace));
        }

        private int nextRoute;

        /** Whether it may look for a new route after something that moves (a whole search each time: never every tick). */
        boolean routeDue(int every) {
            if (e.tickCount < nextRoute) {
                return false;
            }
            nextRoute = e.tickCount + every;
            return true;
        }

        /** After a look: a route that does not get there is not looked for again so soon. */
        void ifNoWay(int wait) {
            var path = e.getNavigation().getPath();
            if (path == null || !path.canReach()) {
                nextRoute = e.tickCount + wait;
            }
        }

        /** Set by {@link #walkTo}: there is no way there. */
        boolean noWay;

        /** Walks to this very spot (its route counts as walked some three blocks early: the last steps straight); true once it stands there. */
        boolean walkTo(Vec3 to) {
            double d = HomeGroup.flat(e.position(), to.x, to.z);
            if (d <= 0.35) {
                e.getNavigation().stop();
                return true;
            }
            if (d > 4.0 && routeDue(20)) {
                go(to, AfricanElephantEntity.WALK_PACE);
                ifNoWay(60);
                var path = e.getNavigation().getPath();
                noWay = path == null || !path.canReach();
            }
            if (d <= 4.0 && e.getNavigation().isDone()) {
                e.getMoveControl().setWantedPosition(to.x, to.y, to.z, e.speedFor(AfricanElephantEntity.WALK_PACE));
            }
            return false;
        }

        /** Turns on the spot to face a place; true once it does (within 15 degrees). */
        boolean face(double x, double z) {
            float off = Mth.wrapDegrees((float) (Mth.atan2(z - e.getZ(), x - e.getX()) * Mth.RAD_TO_DEG) - 90.0F - e.yBodyRot);
            float yaw = e.yBodyRot + Mth.clamp(off, -AfricanElephantEntity.FACE_TURN, AfricanElephantEntity.FACE_TURN);
            e.setYRot(yaw);
            e.yBodyRot = yaw;
            e.yHeadRot = yaw;
            return Math.abs(off) < 15.0F;
        }
    }

    /**
     * On its guard. Something noticed far off: it stands, faces it with its ears out, and after eight seconds lets it be (from a
     * player who comes on the herd walks off first: {@link AfricanElephantEntity#makeRoom}). Near, or a player who comes after them:
     * the calves go to one place and the cows stand round them on the threat's side, facing it, while the herd's nearest grown
     * one deals with it: ears slapped and a stomp, a rush that stops short, a trumpet; it holds its ground, and whoever comes
     * on still is charged in earnest and tossed. A player who stops or backs off then is let be after three seconds, one who
     * holds out fruit sooner. Whoever has hurt one of them is charged at once. A creative player gets the warnings, never the charge.
     */
    static final class GuardGoal extends ElephantGoal {
        private enum Part {
            NONE, FLARE, RUSH, TRUMPET, HOLD, CHARGE, GORE
        }

        private static final int WATCH_TICKS = 160, HOLD_TICKS = 200, RUSH_TICKS = 70, CHARGE_TICKS = 120;
        /** The rush stops this near (blocks), or having run this far; the ring stands this far out from its middle. */
        private static final double RUSH_STOP = 5.0, RUSH_FAR = 12.0, RING = 4.2;
        /** A warned player who comes no nearer for so long (ticks) is let be, with fruit held out sooner; a step nearer is this much (blocks). */
        private static final int CALMS = 60, CALMS_FRUIT = 30;
        private static final double STEP_ON = 1.0;
        /** Steps on count from this long into the trumpet (ticks): time to stop. */
        private static final int TAKES_NOTICE = 20;
        /** How far off it was as this part began; a warned player's place since they last came nearer, and for how long they have not. */
        private double offAtFirst;
        @Nullable
        private Vec3 mark;
        private int quiet;
        private Part part = Part.NONE;
        private int ticks;
        private boolean started;
        /** Its one cry of this alarm is over (a calf's fright, a grown one's charge). */
        private boolean cried;
        private Vec3 from = Vec3.ZERO;

        GuardGoal(AfricanElephantEntity e) {
            super(e);
        }

        private boolean threat(@Nullable LivingEntity a) {
            return a != null && a.isAlive() && !a.isRemoved() && a.level() == e.level() && !a.isSpectator() && e.distanceTo(a) < 40.0F;
        }

        @Override
        public boolean canUse() {
            return e.free() && threat(e.alarm) && e.tickCount <= e.alarmUntil;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            part(Part.NONE);
            e.getNavigation().stop();
        }

        @Override
        public void stop() {
            super.stop();
            e.alarm = null;
            e.alarmHigh = false;
            e.defending = false;
            e.charging = false;
            e.revengeOn = null;
            cried = false;
            if (e.doing() == AfricanElephantEntity.ALERT) {
                e.setDoing(AfricanElephantEntity.CALM);
            }
        }

        private void part(Part next) {
            part = next;
            ticks = 0;
            started = false;
            mark = null;
            quiet = 0;
            offAtFirst = e.alarm == null ? 0.0 : e.distanceTo(e.alarm);
            from = e.position();
            e.charging = next == Part.RUSH || next == Part.CHARGE;
        }

        /** Stands facing the threat, ears out. */
        private void stare(LivingEntity a) {
            e.getNavigation().stop();
            if (e.busy() && !e.down()) {
                return;
            }
            if ((e.down() || e.doing() != AfricanElephantEntity.ALERT) && !e.onFeet()) {
                return;
            }
            if (face(a.getX(), a.getZ())) {
                e.setDoing(AfricanElephantEntity.ALERT);
            }
        }

        @Override
        public void tick() {
            LivingEntity a = e.alarm;
            if (!threat(a)) {
                return;
            }
            if (e.isCalf() && e.alarmHigh && !cried) {
                cried = true;
                e.cryOut();
            }
            boolean wronged = e.revengeOn == a && e.tickCount < e.revengeUntil;
            if (part == Part.NONE && e.alarmHigh && !e.isCalf() && (wronged || !anotherDefends() && HomeGroup.nearestTo(e, grownMates(), a))) {
                e.defending = true;
                part(wronged ? Part.CHARGE : a instanceof Player p && e.warned.warnedLately(e, p) ? Part.HOLD : Part.FLARE);
            } else if (part != Part.NONE && wronged && part != Part.CHARGE && part != Part.GORE) {
                part(Part.CHARGE);
            }
            if (part != Part.NONE) {
                e.alarmUntil = Math.max(e.alarmUntil, e.tickCount + 20);
                defend(a, wronged);
            } else if (!e.alarmHigh) {
                if (a instanceof Player p && e.welcomes(p)) {
                    e.alarmUntil = 0;                        // fruit: it comes to them (HandGoal)
                    return;
                }
                stare(a);
                if (e.tickCount - e.alarmSince > WATCH_TICKS) {
                    e.letBe(a);
                    e.alarmUntil = 0;
                }
            } else if (e.ringAt != null && (e.isCalf() || !e.life().isMale())) {
                ring(a);
            } else {
                stare(a);
            }
        }

        private List<AfricanElephantEntity> grownMates() {
            return e.herd().stream().filter(m -> !m.isCalf()).toList();
        }

        private boolean anotherDefends() {
            return e.herd().stream().anyMatch(m -> m.isAlive() && m.defending);
        }

        /** The calves in the middle, the cows on an arc round them toward the threat, 45 degrees apart. */
        private void ring(LivingEntity a) {
            Vec3 middle = e.ringAt, spot = middle;
            if (!e.isCalf()) {
                List<AfricanElephantEntity> cows = e.herd().stream().filter(m -> m.isAlive() && !m.isCalf() && !m.life().isMale() && !m.defending).toList();
                int i = HomeGroup.rank(e, cows, HomeGroup::byId);
                double way = Math.atan2(a.getZ() - middle.z, a.getX() - middle.x) + Math.toRadians(45.0) * (i - cows.size() / 2.0);
                spot = middle.add(Math.cos(way) * RING, 0.0, Math.sin(way) * RING);
            }
            if (HomeGroup.flat(e.position(), spot.x, spot.z) > (e.isCalf() ? 2.6 : 2.0) && e.tickCount - e.alarmSince < 200) {
                if (e.onFeet() && routeDue(10)) {
                    go(spot, AfricanElephantEntity.HURRY_PACE);
                    ifNoWay(40);
                }
                return;
            }
            stare(a);
        }

        private void defend(LivingEntity a, boolean wronged) {
            ticks++;
            double d = e.distanceTo(a);
            switch (part) {
                case FLARE -> {
                    if (once(a, AfricanElephantEntity.FLARE)) {
                        boolean backsOff = a instanceof Player && d > offAtFirst + 2.0;
                        if (backsOff) {
                            warn(a);
                        }
                        part(backsOff ? Part.HOLD : Part.RUSH);
                    }
                }
                case RUSH -> {
                    if (d < RUSH_STOP || ticks > RUSH_TICKS || e.position().distanceTo(from) > RUSH_FAR) {
                        e.getNavigation().stop();
                        warn(a);
                        part(Part.TRUMPET);
                    } else {
                        runAt(a);
                    }
                }
                case TRUMPET -> {
                    if (mark == null && ticks >= TAKES_NOTICE) {
                        mark = a.position();
                    }
                    if (once(a, AfricanElephantEntity.TRUMPET)) {
                        Vec3 stood = mark;
                        part(Part.HOLD);
                        mark = stood;
                    }
                }
                case HOLD -> {
                    stare(a);
                    if (mark == null) {
                        mark = a.position();
                    }
                    if (a instanceof Player p && (ticks <= 15 || !comesStill(p))) {
                        if (++quiet > (e.offers(p) ? CALMS_FRUIT : CALMS)) {
                            e.letBe(a);
                            e.alarmUntil = 0;
                            return;
                        }
                    } else if (ticks > 15 && d < e.chargeReach(a) && Anger.canBeFoe(a)) {
                        part(Part.CHARGE);
                        return;
                    }
                    if (ticks > HOLD_TICKS || d > AfricanElephantEntity.noticeReach(a) + 2.0) {
                        e.letBe(a);
                        e.alarmUntil = 0;
                    }
                }
                case CHARGE -> {
                    if (!Anger.canBeFoe(a)) {
                        part(Part.HOLD);
                    } else if (ticks > CHARGE_TICKS && !wronged) {
                        e.letBe(a);                          // it cannot get at this one
                        e.alarmUntil = 0;
                    } else if (reaches(a, 0.9)) {
                        e.getNavigation().stop();
                        part(Part.GORE);
                    } else {
                        runAt(a);
                        if (!cried && e.getNavigation().isInProgress()) {
                            cried = true;
                            e.chargeCry();
                        }
                    }
                }
                case GORE -> {
                    if (e.doing() == AfricanElephantEntity.GORE && e.clipTick() == AfricanElephantEntity.GORE_AT && reaches(a, 1.8) && e.doHurtTarget(a)) {
                        a.push(0.0, 0.45, 0.0);
                        a.hurtMarked = true;
                    }
                    if (once(a, AfricanElephantEntity.GORE)) {
                        part(wronged ? Part.CHARGE : Part.HOLD);
                    }
                }
                default -> {
                }
            }
        }

        private void warn(LivingEntity a) {
            if (a instanceof Player p) {
                e.warned.warn(e, p);
                e.herd().forEach(m -> m.warned.warn(m, p));
            }
        }

        /** Whether a warned player takes one more step toward it; each such step is counted from where it left them, and one back moves that place back. */
        private boolean comesStill(Player p) {
            double d = HomeGroup.flat(e.position(), p.getX(), p.getZ()), was = HomeGroup.flat(e.position(), mark.x, mark.z);
            boolean on = d < was - STEP_ON;
            if (on || d > was) {
                mark = p.position();
            }
            if (on) {
                quiet = 0;
            }
            return on;
        }

        /** Faces it and plays a one-shot; true once that has played. */
        private boolean once(LivingEntity a, byte doing) {
            e.getNavigation().stop();
            if (!started) {
                if (e.onFeet() && (face(a.getX(), a.getZ()) || doing == AfricanElephantEntity.GORE)) {
                    e.setDoing(doing);
                    started = true;
                }
                return false;
            }
            if (e.doing() == doing && e.busy()) {
                face(a.getX(), a.getZ());
                return false;
            }
            return true;
        }

        private void runAt(LivingEntity a) {
            if (e.onFeet() && routeDue(5)) {
                e.getNavigation().moveTo(a, e.speedFor(AfricanElephantEntity.CHARGE_PACE));
                ifNoWay(20);
            }
        }

        /** Whether its tusks reach this one: their boxes less than this far apart. */
        private boolean reaches(LivingEntity a, double gap) {
            return e.getBoundingBox().inflate(gap, 0.5, gap).intersects(a.getBoundingBox());
        }
    }

    /**
     * Fruit held out to it: a calm grown one comes, takes it with its trunk's tip and eats it, one item each time, and trusts
     * that player a little more ({@link AfricanElephantEntity#trust}). One of a herd comes at a time. Whoever runs, walks off or
     * puts the fruit away before it has it is left standing; an angry one does not come at all (every number my pick).
     */
    static final class HandGoal extends ElephantGoal {
        /** It sees fruit this far off, farther with trust (blocks each gift), and walks so long at most (ticks). */
        private static final double SEES = 12.0, TRUST_SEES = 0.8;
        private static final int GIVE_UP = 400;
        private Player p;
        private int look, ticks;
        private boolean over, taken, eaten;

        HandGoal(AfricanElephantEntity e) {
            super(e);
        }

        /** How far from its middle to theirs its trunk takes it best (blocks). */
        private double reach() {
            return e.look().trunk * 1.44 * e.drawnSize() + 0.5;
        }

        @Override
        public boolean canUse() {
            if (e.tickCount < look || e.isCalf()) {
                return false;
            }
            look = e.tickCount + 10;
            if (!e.free() || e.alarm != null || e.down() || e.busy() || !e.onGround() || e.tickCount < e.noGuestUntil) {
                return false;
            }
            p = null;
            for (Player o : e.level().players()) {
                double d = e.distanceTo(o);
                if (o.isAlive() && !o.isSpectator() && d < SEES + TRUST_SEES * e.trust(o) && (p == null || d < e.distanceTo(p)) && e.welcomes(o) && e.hasLineOfSight(o)
                        && e.herd().stream().noneMatch(m -> m.guest == o)) {
                    p = o;
                }
            }
            return p != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !over && e.free() && e.alarm == null && p.isAlive() && !p.isRemoved() && p.level() == e.level();
        }

        @Override
        public void start() {
            e.guest = p;
            ticks = 0;
            over = false;
            taken = false;
            eaten = false;
            e.getNavigation().stop();
        }

        @Override
        public void stop() {
            super.stop();
            e.guest = null;
            e.noGuestUntil = e.tickCount + (eaten ? 20 : 60);
            if (!e.carried().isEmpty()) {
                e.spawnAtLocation(e.carried(), 1.5F);        // frightened off it in the middle: it drops it
                e.carry(ItemStack.EMPTY);
            }
            e.aimAtNothing();
            if (e.doing() == AfricanElephantEntity.TAKE_FRUIT && !eaten) {
                e.setDoing(AfricanElephantEntity.CALM);
            }
        }

        @Override
        public void tick() {
            double d = HomeGroup.flat(e.position(), p.getX(), p.getZ()), best = reach();
            if (e.doing() == AfricanElephantEntity.TAKE_FRUIT) {
                eat(d < best + 1.2 && Math.abs(p.getY() - e.getY()) < 2.6);
                return;
            }
            if (++ticks > GIVE_UP || !e.welcomes(p)) {
                over = true;
                return;
            }
            if (!e.onFeet()) {
                return;
            }
            if (d > best + 0.5) {
                Vec3 to = p.position().add(e.position().subtract(p.position()).multiply(1.0, 0.0, 1.0).normalize().scale(best));
                double pace = e.trust(p) >= AfricanElephantEntity.FULL_TRUST / 2 ? 1.8 : AfricanElephantEntity.WALK_PACE;
                if (routeDue(10)) {
                    go(to, pace);
                    ifNoWay(40);
                }
                // so wide an animal's route counts as walked some three blocks before its end: the last steps go straight there
                var path = e.getNavigation().getPath();
                if (e.getNavigation().isDone() && d < best + 4.5 && (path == null || path.canReach())) {
                    e.getMoveControl().setWantedPosition(to.x, to.y, to.z, e.speedFor(pace));
                }
                return;
            }
            e.getNavigation().stop();
            if (d < best - 2.0) {
                e.getMoveControl().strafe(-0.4F, 0.0F);      // too close to reach round to: it steps back
                face(p.getX(), p.getZ());
            } else if (face(p.getX(), p.getZ()) && e.onGround()) {
                e.aimAt(p);
                e.setDoing(AfricanElephantEntity.TAKE_FRUIT);
            }
        }

        private void eat(boolean near) {
            int t = e.clipTick();
            if (!taken) {
                ItemStack fruit = AfricanElephantEntity.fruitOf(p);
                if (!near || !e.welcomes(p)) {
                    over = true;                             // gone from under its trunk
                    return;
                }
                face(p.getX(), p.getZ());
                if (t >= AfricanElephantEntity.TAKE_AT) {
                    taken = true;
                    e.carry(fruit.copyWithCount(1));
                    fruit.consume(1, p);
                    e.gift(p);
                    e.letBe(p);                              // (its hand empty now, the player is not a stranger at once)
                    e.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 0.7F);
                }
                return;
            }
            if (!eaten && t >= AfricanElephantEntity.EAT_AT) {
                eaten = true;
                e.carry(ItemStack.EMPTY);
                e.heal(1.0F);
            }
            if (t >= AfricanElephantEntity.CHEW_AT && t < AfricanElephantEntity.CHEWED && t % 11 == 0) {
                e.playSound(SoundEvents.GENERIC_EAT, 0.7F, 0.6F);
            }
            over = !e.busy();
        }
    }

    /**
     * A player who has stood quite still for ten seconds near a calm herd: one grown one comes to see who that is, smells their
     * face and hands, huffs, and goes back to its life. Whoever walks off is let go; whoever jumps or runs while it is close
     * gives it a fright, and it walks back; whoever crouches while its trunk is out to them is patted on the head. It comes to one player about every four minutes (every number my pick).
     */
    static final class SniffGoal extends ElephantGoal {
        private static final int GIVE_UP = 500, AGAIN = 4800;
        private static final double SEES = 16.0;
        private Player p;
        private Vec3 spot;
        private int look, ticks;
        private boolean over, patted;

        SniffGoal(AfricanElephantEntity e) {
            super(e);
        }

        /** How far from its middle to theirs its trunk smells them best (blocks). */
        private double reach() {
            return e.look().trunk * 1.44 * e.drawnSize() + 0.15;
        }

        @Override
        public boolean canUse() {
            if (e.tickCount < look || e.isCalf()) {
                return false;
            }
            look = e.tickCount + 20;
            Does does = e.leader().does;
            if (!e.free() || e.alarm != null || e.down() || e.busy() || !e.onGround() || does == Does.SLEEP || does == Does.WATER) {
                return false;
            }
            p = null;
            for (Player o : e.level().players()) {
                double d = e.distanceTo(o);
                if (o.isAlive() && !o.isSpectator() && !o.isPassenger() && d < SEES && Math.abs(o.getY() - e.getY()) < 2.6 && (p == null || d < e.distanceTo(p)) && e.still(o)
                        && !e.warned.warnedLately(e, o) && e.revengeOn != o && e.hasLineOfSight(o)
                        && e.herd().stream().noneMatch(m -> m.guest == o || m.tickCount < m.noSniffUntil)) {
                    p = o;
                }
            }
            return p != null && e.tickCount >= e.noSniffUntil;
        }

        @Override
        public boolean canContinueToUse() {
            return !over && e.free() && e.alarm == null && p.isAlive() && !p.isRemoved() && p.level() == e.level();
        }

        @Override
        public void start() {
            e.guest = p;
            e.letBe(p);                                      // (it goes right up to them: no stranger, till it has done)
            spot = p.position();
            ticks = 0;
            over = false;
            patted = false;
            e.getNavigation().stop();
        }

        @Override
        public void stop() {
            super.stop();
            e.guest = null;
            boolean met = e.doing() >= AfricanElephantEntity.SNIFF;
            e.noSniffUntil = e.tickCount + (met ? AGAIN : AGAIN / 4);
            if (p.isAlive() && e.alarm == null) {
                e.letBe(p);
            }
            if (met && e.busy()) {
                e.setDoing(AfricanElephantEntity.CALM);
            }
            e.aimAtNothing();
        }

        @Override
        public void tick() {
            double d = HomeGroup.flat(e.position(), p.getX(), p.getZ()), best = reach();
            if (e.doing() == AfricanElephantEntity.FLINCH) {
                flinch();
                return;
            }
            if (p.isSprinting() || !p.onGround() && p.getY() > spot.y + 0.2) {
                if (d < best + 2.0 && e.onGround() && room("flinch")) {
                    e.getNavigation().stop();
                    e.aimAt(p);
                    e.setDoing(AfricanElephantEntity.FLINCH);
                } else {
                    over = true;
                    if (d < best + 2.0) {
                        e.playSound(SoundEvents.HORSE_BREATHE, 1.6F, 0.5F);      // (no room behind it to walk back)
                    }
                }
                return;
            }
            if (p.position().distanceToSqr(spot) > 0.7 * 0.7) {
                over = true;
                return;
            }
            if (e.doing() == AfricanElephantEntity.PAT) {
                pat();
                return;
            }
            if (e.doing() == AfricanElephantEntity.SNIFF) {
                int t = e.clipTick();
                face(p.getX(), p.getZ());
                if (!patted && t >= AfricanElephantEntity.SNIFFS_FROM - 15 && p.isCrouching() && room("pat")) {
                    patted = true;
                    e.setDoing(AfricanElephantEntity.PAT);
                    return;
                }
                if (t >= AfricanElephantEntity.SNIFFS_FROM && t < AfricanElephantEntity.SNIFFS_FROM + 50 && (t - AfricanElephantEntity.SNIFFS_FROM) % 22 == 0) {
                    e.playSound(SoundEvents.SNIFFER_SNIFFING, 0.6F, 0.6F);
                } else if (t == AfricanElephantEntity.HUFF_AT) {
                    e.playSound(SoundEvents.HORSE_BREATHE, 1.4F, 0.5F);
                    if (e.level() instanceof ServerLevel level) {
                        Vec3 to = p.getEyePosition().add(e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(1.1));      // (nearer, one puff fills their whole view)
                        level.sendParticles(ParticleTypes.POOF, to.x, to.y - 0.25, to.z, 3, 0.08, 0.04, 0.08, 0.005);
                    }
                }
                over = !e.busy();
                return;
            }
            if (++ticks > GIVE_UP) {
                over = true;
                return;
            }
            if (!e.onFeet()) {
                return;
            }
            if (d > best + 0.4) {
                Vec3 to = p.position().add(e.position().subtract(p.position()).multiply(1.0, 0.0, 1.0).normalize().scale(best));
                if (routeDue(20)) {
                    go(to, AfricanElephantEntity.WALK_PACE);
                    ifNoWay(60);
                }
                var path = e.getNavigation().getPath();
                if (e.getNavigation().isDone() && d < best + 4.5 && (path == null || path.canReach())) {      // (the last steps: HandGoal)
                    e.getMoveControl().setWantedPosition(to.x, to.y, to.z, e.speedFor(AfricanElephantEntity.WALK_PACE));
                }
                return;
            }
            e.getNavigation().stop();
            if (d < best - 1.5) {
                e.getMoveControl().strafe(-0.4F, 0.0F);
                face(p.getX(), p.getZ());
            } else if (face(p.getX(), p.getZ()) && e.onGround()) {
                e.aimAt(p);
                e.setDoing(AfricanElephantEntity.SNIFF);
            }
        }

        private void flinch() {
            int t = e.clipTick();
            walk("flinch", t);
            if (t == AfricanElephantEntity.SNORT_AT) {
                e.playSound(SoundEvents.HORSE_BREATHE, 1.8F, 0.55F);
            } else if (t == AfricanElephantEntity.SHAKE_AT) {
                e.playSound(SavannaSounds.ELEPHANT_EAR_FAN.get(), 1.0F, 1.1F);
            } else if (t == AfricanElephantEntity.BREATH_AT) {
                e.playSound(SoundEvents.HORSE_BREATHE, 0.9F, 0.45F);
            } else if (t >= AfricanElephantEntity.ASK_AT && t <= AfricanElephantEntity.ASK_AT + 12 && (t - AfricanElephantEntity.ASK_AT) % 6 == 0) {
                e.playSound(SoundEvents.SNIFFER_SNIFFING, 0.4F, 0.8F);
            }
            over = !e.busy();
        }

        private void pat() {
            int t = e.clipTick(), at = t - AfricanElephantEntity.PAT_AT;
            face(p.getX(), p.getZ());
            walk("pat", t);
            if (at >= 0 && at <= 2 * AfricanElephantEntity.PATS_APART && at % AfricanElephantEntity.PATS_APART == 0) {
                e.playSound(SoundEvents.WOOL_HIT, 0.7F, 0.7F);
            } else if (t == AfricanElephantEntity.HUM_AT) {
                e.playSound(SavannaSounds.ELEPHANT_RUMBLE.get(), 0.7F, 1.0F);
            } else if (t == AfricanElephantEntity.GLAD_AT) {
                e.playSound(SavannaSounds.ELEPHANT_EAR_FAN.get(), 1.0F, 1.0F);
            }
            over = !e.busy();
        }

        /** Straight ahead (pixels of the bull, below 0: back) as a shift in the world: its steps are as long as its legs. */
        private Vec3 ahead(double px) {
            double r = e.yBodyRot * Mth.DEG_TO_RAD, legs = switch (e.look()) {
                case COW -> 0.89;
                case TUSKER -> 1.04;
                default -> 1.0;
            }, by = px / 16 * legs * e.drawnSize();
            return new Vec3(-Math.sin(r) * by, 0, Math.cos(r) * by);
        }

        /** The body goes with the clip's feet. */
        private void walk(String clip, int t) {
            double back = StageWalk.step(clip, t);
            if (back != 0) {
                e.move(MoverType.SELF, ahead(-back));
            }
        }

        /** Whether there is room and ground (a step up or down at most) where the clip takes it. */
        private boolean room(String clip) {
            AABB there = e.getBoundingBox().move(ahead(-StageWalk.farthest(clip)));
            return e.level().noCollision(e, there.move(0, 1.0, 0)) && !e.level().noCollision(e, there.move(0, -1.1, 0));
        }
    }

    /**
     * Ripe fruit on a tree over it, while the herd feeds: a grown one goes to stand where its trunk just reaches it, picks one
     * bunch of figs or one leaf block's waterberries and eats it; the tree bears again as it does for a player. (Doum nuts hang
     * too high for any trunk: {@link NutGoal}.) Not with the game rule {@code mobGriefing} off. Every number my pick.
     */
    static final class FruitGoal extends ElephantGoal {
        /** It looks this far round (blocks) this often (ticks, and up to as much again), rests from it so long after one, walks so long at most. */
        private static final int REACH = 10, LOOK_EVERY = 200, FULL = 2400, GIVE_UP = 500;
        /** Where its trunk begins (blocks up, blocks ahead of its middle) and how long that is, bent as it picks; it picks nothing lower than this many times that height. */
        private static final double LEAST = 1.3;
        private double up, ahead, trunk;
        private BlockPos fruit;
        private Vec3 stand;
        private int look, ticks;
        private boolean over, eaten;

        FruitGoal(AfricanElephantEntity e) {
            super(e);
            look = e.getRandom().nextInt(LOOK_EVERY);
        }

        private void measure() {
            double[] face = switch (e.look()) {              // (its trunk_1's place in the model file, pixels)
                case COW -> new double[] {48.5, 45.3, 50.5};
                case TUSKER -> new double[] {56.1, 55.1, 62.5};
                default -> new double[] {54.2, 52.2, 59.5};
            };
            up = face[0] / 16;
            ahead = face[1] / 16;
            trunk = face[2] / 16;
        }

        private static boolean ripe(BlockState s) {
            var kind = HangingFruit.of(s);
            return kind == HangingFruit.Fruit.FIG && s.getValue(HangingFruit.STAGE) == HangingFruit.RIPE
                    || s.getBlock() instanceof WaterberryLeavesBlock && WaterberryLeavesBlock.fruiting(s);
        }

        /** Where its tip closes on the fruit: at a hanging bunch's low end, at the under side of leaves. */
        private static Vec3 at(BlockPos p, BlockState s) {
            return new Vec3(p.getX() + 0.5, p.getY() + (s.getBlock() instanceof WaterberryLeavesBlock ? 0.05 : 0.35), p.getZ() + 0.5);
        }

        @Override
        public boolean canUse() {
            if (e.tickCount < look || e.isCalf()) {
                return false;
            }
            look = e.tickCount + LOOK_EVERY + e.getRandom().nextInt(LOOK_EVERY);
            AfricanElephantEntity lead = e.leader();
            if (!e.free() || e.alarm != null || e.down() || e.busy() || !e.onGround() || lead.place == null || lead.does != Does.FEED
                    || !e.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !LandReady.round(e.level(), e.blockPosition(), REACH + 6)) {
                return false;
            }
            measure();
            fruit = null;
            double s = e.drawnSize(), best = Double.MAX_VALUE;
            BlockPos here = e.blockPosition();
            int from = Mth.floor(up * s * LEAST), to = Mth.ceil((up + trunk) * s);
            for (BlockPos p : BlockPos.betweenClosed(here.offset(-REACH, from, -REACH), here.offset(REACH, to, REACH))) {
                double d = p.distToCenterSqr(e.position());
                if (d < best && ripe(e.level().getBlockState(p)) && place(p)) {
                    best = d;
                    fruit = p.immutable();
                }
            }
            return fruit != null && place(fruit);
        }

        /** Finds where to stand for this fruit, on this one's side of it first: its trunk just long enough, no wood in its way. */
        private boolean place(BlockPos p) {
            Vec3 f = at(p, e.level().getBlockState(p));
            double s = e.drawnSize(), side = Math.atan2(e.getZ() - f.z, e.getX() - f.x);
            for (int i = 0; i < 6; i++) {
                double way = side + (i + 1) / 2 * (i % 2 == 0 ? -0.7 : 0.7);
                double far = far(f.y - e.getY(), s);
                if (far < 0) {
                    return false;
                }
                BlockPos cell = Grazing.grassStand(e.level(), Mth.floor(f.x + Math.cos(way) * far), Mth.floor(f.z + Math.sin(way) * far), e.getBlockY(), 2);
                if (cell == null) {
                    continue;
                }
                far = far(f.y - cell.getY(), s);
                if (far < 0) {
                    continue;
                }
                Vec3 to = new Vec3(f.x + Math.cos(way) * far, cell.getY(), f.z + Math.sin(way) * far);
                if (e.level().getBlockStates(e.getDimensions(e.getPose()).makeBoundingBox(to).inflate(0.6, 0, 0.6)).noneMatch(b -> b.is(BlockTags.LOGS))) {
                    stand = to;
                    return true;
                }
            }
            return false;
        }

        /** How far from under a fruit this high over its feet its middle must be, or below 0: it cannot pick it. */
        private double far(double high, double s) {
            double rise = high / s - up;
            return high / s < up * LEAST || rise > trunk * 0.96 ? -1 : (ahead + Math.sqrt(trunk * trunk - rise * rise)) * s;
        }

        @Override
        public void start() {
            ticks = 0;
            over = false;
            eaten = false;
            noWay = false;
            e.getNavigation().stop();
        }

        @Override
        public boolean canContinueToUse() {
            return !over && e.free() && e.alarm == null;
        }

        @Override
        public void stop() {
            super.stop();
            look = e.tickCount + (eaten ? FULL : LOOK_EVERY) + e.getRandom().nextInt(LOOK_EVERY);
            if (!e.carried().isEmpty()) {
                e.spawnAtLocation(e.carried(), 1.5F);
                e.carry(ItemStack.EMPTY);
            }
            if (e.doing() == AfricanElephantEntity.PICK_FRUIT && !eaten) {
                e.setDoing(AfricanElephantEntity.CALM);
            }
        }

        @Override
        public void tick() {
            Vec3 f = at(fruit, e.level().getBlockState(fruit));
            if (e.doing() == AfricanElephantEntity.PICK_FRUIT) {
                pick(f);
                return;
            }
            if (++ticks > GIVE_UP || !ripe(e.level().getBlockState(fruit))) {
                over = true;
                return;
            }
            if (!e.onFeet()) {
                return;
            }
            if (!walkTo(stand)) {
                over = noWay;
                return;
            }
            if (face(f.x, f.z) && e.onGround()) {
                double off = Math.abs(far(f.y - e.getY(), e.drawnSize()) - HomeGroup.flat(e.position(), f.x, f.z));
                if (off > 1.0) {
                    over = true;                             // the ground there is not as it looked: out of reach
                    return;
                }
                e.aimAt(f);
                e.setDoing(AfricanElephantEntity.PICK_FRUIT);
            }
        }

        private void pick(Vec3 f) {
            int t = e.clipTick();
            BlockState s = e.level().getBlockState(fruit);
            if (t < AfricanElephantEntity.SNAP_AT) {
                face(f.x, f.z);
                over = !ripe(s);                             // somebody else had it
                if (t == AfricanElephantEntity.CLOSE_AT) {
                    e.playSound(SoundEvents.AZALEA_LEAVES_HIT, 1.0F, 0.7F);
                }
            } else if (!eaten && e.carried().isEmpty() && e.level() instanceof ServerLevel level) {
                ItemStack got;
                if (s.getBlock() instanceof WaterberryLeavesBlock && WaterberryLeavesBlock.fruiting(s)) {
                    level.setBlock(fruit, s.setValue(WaterberryLeavesBlock.PICKED, true), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                    got = new ItemStack(SavannaItems.WATERBERRY.get());
                } else {
                    got = HangingFruit.torn(level, fruit, s);
                }
                if (got.isEmpty()) {
                    over = true;
                    return;
                }
                e.carry(got);
                BlockState leaf = level.getBlockState(fruit.above()).is(BlockTags.LEAVES) ? level.getBlockState(fruit.above()) : s;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaf), f.x, f.y + 0.3, f.z, 16, 0.4, 0.2, 0.4, 0.02);
                e.playSound(SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, 1.0F, 0.7F);
                e.playSound(SoundEvents.AZALEA_LEAVES_BREAK, 1.0F, 0.8F);
            } else if (!eaten && t >= AfricanElephantEntity.PICK_EAT_AT) {
                eaten = true;
                e.carry(ItemStack.EMPTY);
                e.heal(2.0F);
            }
            if (t >= AfricanElephantEntity.PICK_CHEW_AT && t < AfricanElephantEntity.PICK_CHEWED && t % 11 == 0) {
                e.playSound(SoundEvents.GENERIC_EAT, 0.7F, 0.6F);
            }
            over |= !e.busy();
        }
    }

    /**
     * A doum palm near, while the herd feeds: its nuts hang too high for any trunk, so a grown one sets its forehead to the stem
     * and shoves till the ripe ones rain down, then eats them off the ground, heap by heap; heaps that lie there already it
     * eats without a shove. The palm bears again as it does for a player. Not with {@code mobGriefing} off. Every number my pick.
     */
    static final class NutGoal extends ElephantGoal {
        /** It looks this far round for a stem (blocks) this often (ticks, and up to as much again), rests from it so long, walks so long at most, eats so many heaps. */
        private static final int REACH = 14, LOOK_EVERY = 300, FULL = 2400, GIVE_UP = 500, HEAPS = 4;
        /** Its middle from the stem's when its forehead is on it (a bull; the push's own), how far round the stem its nuts hang and lie, and how high. */
        private static final double AT = 3.4;
        private static final int ROUND = 11, HIGH = 20;             // (a clump's stems lean well apart, and all of it shakes)
        private final Map<BlockPos, Integer> falling = new HashMap<>();
        private BlockPos stem;
        @Nullable
        private BlockPos heap;
        @Nullable
        private Vec3 stand;
        private int look, ticks, eaten;
        private boolean over, shoved;

        NutGoal(AfricanElephantEntity e) {
            super(e);
            look = e.getRandom().nextInt(LOOK_EVERY);
        }

        @Override
        public boolean canUse() {
            if (e.tickCount < look || e.isCalf()) {
                return false;
            }
            look = e.tickCount + LOOK_EVERY + e.getRandom().nextInt(LOOK_EVERY);
            AfricanElephantEntity lead = e.leader();
            if (!e.free() || e.alarm != null || e.down() || e.busy() || !e.onGround() || lead.place == null || lead.does != Does.FEED
                    || !e.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !LandReady.round(e.level(), e.blockPosition(), REACH + ROUND)) {
                return false;
            }
            stem = null;
            double best = Double.MAX_VALUE;
            BlockPos here = e.blockPosition().above(2);
            for (BlockPos p : BlockPos.betweenClosed(here.offset(-REACH, 0, -REACH), here.offset(REACH, 0, REACH))) {
                double d = p.distToCenterSqr(e.position());
                if (d < best && e.level().getBlockState(p).is(TreeBlocks.DOUM_WOOD.get())) {
                    best = d;
                    stem = p.immutable();
                }
            }
            if (stem == null || e.herd().stream().anyMatch(m -> m != e && m.doing() == AfricanElephantEntity.SHOVE)) {
                return false;
            }
            shoved = false;
            nextHeap();
            if (heap == null) {
                boolean bare = ripe().isEmpty();
                look = bare ? e.tickCount + FULL : look;     // (nothing on it for days: no search of its crowns every time)
                stand = bare ? null : by(Vec3.atCenterOf(stem), AT * e.look().trunk / AfricanElephantEntity.Look.BULL.trunk * e.drawnSize());
            }
            return stand != null;
        }

        /** The ripe bunches over the stem. */
        private List<BlockPos> ripe() {
            List<BlockPos> out = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(stem.offset(-ROUND, 2, -ROUND), stem.offset(ROUND, HIGH, ROUND))) {
                BlockState s = e.level().getBlockState(p);
                if (HangingFruit.of(s) == HangingFruit.Fruit.DOUM && s.getValue(HangingFruit.STAGE) == HangingFruit.RIPE) {
                    out.add(p.immutable());
                }
            }
            return out;
        }

        /** The nearest heap of nuts under the palm it can stand before, and where. */
        private void nextHeap() {
            heap = null;
            stand = null;
            List<BlockPos> heaps = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(stem.offset(-ROUND, -5, -ROUND), stem.offset(ROUND, 1, ROUND))) {
                if (nuts(p)) {
                    heaps.add(p.immutable());
                }
            }
            heaps.sort(java.util.Comparator.comparingDouble(p -> p.distToCenterSqr(e.position())));
            for (BlockPos p : heaps) {
                stand = by(Vec3.atBottomCenterOf(p), e.look().trunk * e.drawnSize());
                if (stand != null) {
                    heap = p;
                    return;
                }
            }
        }

        private boolean nuts(BlockPos p) {
            return e.level().getBlockState(p).is(TreeBlocks.FALLEN_DOUM_NUTS.get());
        }

        /** A place to stand so far from this one, on its own side of it first, with room for it; or null. */
        @Nullable
        private Vec3 by(Vec3 at, double far) {
            double side = Math.atan2(e.getZ() - at.z, e.getX() - at.x);
            for (int i = 0; i < 9; i++) {
                double way = side + (i + 1) / 2 * (i % 2 == 0 ? -0.7 : 0.7);
                double x = at.x + Math.cos(way) * far, z = at.z + Math.sin(way) * far;
                BlockPos cell = Grazing.grassStand(e.level(), Mth.floor(x), Mth.floor(z), e.getBlockY(), 2);
                if (cell != null) {
                    Vec3 to = new Vec3(x, cell.getY(), z);
                    if (e.level().noBlockCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(to).deflate(0.05).move(0, 0.1, 0))) {
                        return to;
                    }
                }
            }
            return null;
        }

        @Override
        public void start() {
            ticks = 0;
            eaten = 0;
            over = false;
            noWay = false;
            e.getNavigation().stop();
        }

        @Override
        public boolean canContinueToUse() {
            return !over && e.free() && e.alarm == null;
        }

        @Override
        public void stop() {
            super.stop();
            look = e.tickCount + (eaten > 0 || shoved ? FULL : LOOK_EVERY) + e.getRandom().nextInt(LOOK_EVERY);
            land(true);
        }

        @Override
        public void tick() {
            land(false);
            int t = e.clipTick();
            if (e.busy() && e.doing() == AfricanElephantEntity.SHOVE) {
                if (!shoved && t >= AfricanElephantEntity.PUSH_AT) {
                    shoved = true;
                    shake();
                }
                return;
            }
            if (e.busy() && e.doing() == AfricanElephantEntity.FEED) {
                if (t == AfricanElephantEntity.PLUCK_AT && heap != null && nuts(heap)) {
                    e.level().removeBlock(heap, false);
                    e.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 0.6F);
                    e.heal(2.0F);
                    eaten++;
                } else if (t > AfricanElephantEntity.PLUCK_AT + 20 && t % 11 == 0) {
                    e.playSound(SoundEvents.GENERIC_EAT, 0.7F, 0.6F);
                }
                return;
            }
            if (!falling.isEmpty()) {
                return;                                      // it watches them come down
            }
            if (shoved && heap == null || heap != null && !nuts(heap)) {
                ticks = 0;
                noWay = false;
                nextHeap();
                over = heap == null || eaten >= HEAPS;
                return;
            }
            if (++ticks > GIVE_UP) {
                over = true;
                return;
            }
            if (!e.onFeet()) {
                return;
            }
            if (!walkTo(stand)) {
                over = noWay;
                return;
            }
            BlockPos to = heap != null ? heap : stem;
            if (face(to.getX() + 0.5, to.getZ() + 0.5) && e.onGround()) {
                e.setDoing(heap != null ? AfricanElephantEntity.FEED : AfricanElephantEntity.SHOVE);
            }
        }

        /** The palm shakes: every ripe bunch lets go. The nuts seen falling are only for show; the heaps come to lie when they land. */
        private void shake() {
            if (!(e.level() instanceof ServerLevel level)) {
                return;
            }
            e.playSound(SoundEvents.WOOD_HIT, 1.6F, 0.5F);
            e.playSound(SoundEvents.AZALEA_LEAVES_BREAK, 1.6F, 0.6F);
            for (BlockPos p : ripe()) {
                if (!HangingFruit.shaken(level, p, level.getBlockState(p))) {
                    continue;
                }
                double down = p.getY() - GroundTop.cell(level, p).getY();
                int time = 4 + (int) Math.sqrt(Math.max(0, down) * 50);              // (an item falls 0.04 a tick faster each tick)
                falling.put(p, e.tickCount + time);
                for (int i = 0; i < 2; i++) {
                    ItemEntity nut = new ItemEntity(level, p.getX() + 0.35 + 0.3 * i, p.getY() + 0.2, p.getZ() + 0.5, new ItemStack(SavannaItems.DOUM_NUT.get()), 0, 0, 0);
                    nut.setNeverPickUp();
                    nut.lifespan = time;
                    level.addFreshEntity(nut);
                }
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, TreeBlocks.DOUM_FRONDS.get().defaultBlockState()), p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 6, 0.5, 0.3, 0.5, 0.02);
            }
        }

        /** Nuts that have reached the ground lie there. */
        private void land(boolean all) {
            if (!falling.isEmpty() && e.level() instanceof ServerLevel level) {
                falling.entrySet().removeIf(f -> {
                    boolean now = all || e.tickCount >= f.getValue();
                    if (now) {
                        HangingFruit.fall(HangingFruit.Fruit.DOUM, level, f.getKey(), 1 + e.getRandom().nextInt(3));
                        level.playSound(null, f.getKey().getX(), e.getY(), f.getKey().getZ(), SoundEvents.WOOD_FALL, SoundSource.BLOCKS, 0.8F, 1.3F);
                    }
                    return now;
                });
            }
        }
    }

    /**
     * A grown bull pushes a small acacia over, one in 8 days at most ({@code Forest.mayBePushed}: never where trees are few):
     * he walks up to it, sets his forehead to its trunk and leans in, and it creaks and falls as any tree does. Not while
     * a player it could fall on stands by, and not with the game rule {@code mobGriefing} off.
     */
    static final class PushGoal extends ElephantGoal {
        /** He looks for a tree this far round (blocks), stops this far from its foot (his head's reach) or, his way done, this near, and gives up after so long (ticks). */
        private static final int REACH = 24, GIVE_UP = 900;
        private static final double AT = 3.4, NEAR = 4.8, PLAYER_CLEAR = 16.0;
        /** Not a tree he already stands against (blocks to its foot): his head would be inside its trunk. */
        private static final double OFF = 5.0;
        private final Trip trip = new Trip();
        @Nullable
        private Forest.Tree tree;
        private int look, ticks;
        private boolean there, pushed, over;

        PushGoal(AfricanElephantEntity e) {
            super(e);
        }

        @Override
        public boolean canUse() {
            if (e.tickCount < look) {
                return false;
            }
            look = e.tickCount + 100 + e.getRandom().nextInt(40);
            if (!e.free() || !e.onGround() || !e.wantsToPush() || e.busy() || !(e.level() instanceof ServerLevel level)) {
                return false;
            }
            Forest forest = Forest.get(level);
            tree = forest.near(e.blockPosition(), REACH).stream().filter(t -> Math.abs(t.foot.getY() - e.getY()) < 5
                            && HomeGroup.flat(e.position(), t.foot) > OFF && forest.mayBePushed(t))
                    .min(java.util.Comparator.comparingDouble(t -> t.foot.distToCenterSqr(e.position()))).orElse(null);
            return tree != null && playerClear();
        }

        private boolean playerClear() {
            return e.level().getNearestPlayer(tree.foot.getX() + 0.5, tree.foot.getY(), tree.foot.getZ() + 0.5, PLAYER_CLEAR, p -> Anger.canBeFoe((Player) p)) == null;
        }

        @Override
        public void start() {
            ticks = 0;
            there = false;
            pushed = false;
            over = false;
            Forest.get((ServerLevel) e.level()).readyToPush(tree);
            trip.to(tree.foot);
        }

        @Override
        public boolean canContinueToUse() {
            return e.free() && e.alarm == null && !over;
        }

        @Override
        public void stop() {
            super.stop();
            e.pushNext(pushed ? AfricanElephantEntity.PUSH_EVERY : 6000);
            tree = null;
        }

        @Override
        public void tick() {
            ServerLevel level = (ServerLevel) e.level();
            Forest forest = Forest.get(level);
            if (e.doing() == AfricanElephantEntity.SHOVE) {
                if (!pushed && e.clipTick() >= AfricanElephantEntity.PUSH_AT) {
                    pushed = playerClear() && forest.pushOver(level, tree);
                    over = !pushed;
                }
                over |= !e.busy();
                return;
            }
            if (pushed || ++ticks > GIVE_UP || !forest.mayBePushed(tree)) {
                over = true;
                return;
            }
            if (!there) {
                if (e.onFeet()) {
                    switch (trip.step(e, e.speedFor(AfricanElephantEntity.WALK_PACE), AT, NEAR)) {
                        case ARRIVED -> there = true;
                        case CANNOT_REACH, UNLOADED -> over = true;
                        default -> {
                        }
                    }
                }
                return;
            }
            if (face(tree.foot.getX() + 0.5, tree.foot.getZ() + 0.5) && forest.readyToPush(tree)) {
                e.setDoing(AfricanElephantEntity.SHOVE);
            }
        }
    }

    /**
     * Its day with the herd. The leader's place and what is done there are hers ({@link AfricanElephantEntity#lead}); each goes
     * to a spot of its own round it (a bull 18 blocks off, a calf wherever its mother is), a little after the one before, and
     * there does its part: feeding, drinking, showering and dust bathing, standing in the shade fanning its ears, or lying asleep while
     * one of the grown ones stands watch.
     */
    static final class DayGoal extends ElephantGoal {
        private final Trip trip = new Trip();
        private int seen = -1, wait, tries, pause, acts;
        @Nullable
        private AfricanElephantEntity seenLeader;
        private boolean there = true;
        /** The water it drinks at (at the water place), and what its trunk is after. */
        @Nullable
        private BlockPos drinkAt, plant;

        DayGoal(AfricanElephantEntity e) {
            super(e);
        }

        @Override
        public boolean canUse() {
            return e.free();
        }

        @Override
        public void start() {
            trip.drop();
            pause = 40;
            there |= e.tickCount - e.deepAt < 60;            // it swam ashore on its way: it makes do with this side
        }

        @Override
        public void tick() {
            AfricanElephantEntity lead = e.leader();
            if (lead.place == null) {
                return;
            }
            if (e.isCalf()) {
                calf(lead);
                return;
            }
            if (lead != seenLeader || seen != lead.placeNumber) {
                seenLeader = lead;
                seen = lead.placeNumber;
                acts = 0;
                tries = 0;
                wait = lead == e ? 0 : lead.makesRoom ? e.rank() * 6 : 20 + e.rank() * 25 + e.getRandom().nextInt(20);
                there = false;
                leaveMud();
                trip.to(spot(lead));
            }
            if (!there) {
                walk();
                return;
            }
            if (mudAt == null && lead != e && e.tickCount % 200 == 0 && e.distanceTo(lead) > (e.life().isMale() ? 34.0F : 18.0F) && !e.down()) {
                there = false;                               // strayed: back to the herd
                tries = 0;
                trip.to(spot(lead));
                return;
            }
            if (lead.does == Does.SHADE && muds(lead)) {
                return;
            }
            act(lead.does, lead);
        }

        private void walk() {
            if (wait > 0) {
                wait--;
                return;
            }
            if (!e.onFeet()) {
                return;
            }
            switch (trip.step(e, e.speedFor(AfricanElephantEntity.WALK_PACE), 1.2, 3.5)) {
                case ARRIVED -> there = true;
                case CANNOT_REACH -> {
                    if (++tries >= 3) {
                        there = true;                        // it makes do with where it got to
                    } else {
                        wait = 60;
                        trip.drop();
                    }
                }
                case UNLOADED -> {
                    e.getNavigation().stop();
                    there = true;
                }
                default -> {
                }
            }
        }

        /** Its own spot round the herd's place: at the water a stand back from the bank its trunk reaches the water from. */
        private BlockPos spot(AfricanElephantEntity lead) {
            BlockPos at = lead.place;
            int rank = e.rank();
            Vec3 off = rank == 0 ? Vec3.ZERO : HomeGroup.offset(rank, e.life().isMale() && e.grown() ? 18.0 : 5.0 + rank % 3);
            int x = Mth.floor(at.getX() + 0.5 + off.x), z = Mth.floor(at.getZ() + 0.5 + off.z);
            drinkAt = null;
            if (lead.does == Does.WATER) {
                BlockPos near = new BlockPos(x, at.getY(), z);
                BlockPos[] bank = LandReady.at(e.level(), near) ? WarthogGoals.bank(e.level(), near, 12) : null;
                if (bank != null) {
                    drinkAt = bank[1];
                    double dx = bank[0].getX() - bank[1].getX(), dz = bank[0].getZ() - bank[1].getZ();
                    double back = e.look().trunk * e.drawnSize() - 0.4;
                    BlockPos stand = Grazing.grassStand(e.level(), Mth.floor(bank[1].getX() + 0.5 + dx * back), Mth.floor(bank[1].getZ() + 0.5 + dz * back), bank[0].getY(), 1);
                    return stand != null ? stand : bank[0];
                }
            }
            BlockPos stand = Grazing.grassStand(e.level(), x, z, at.getY(), 5);
            return stand != null ? stand : at;
        }

        /** What it does at its place; between two doings it stands a while. */
        private void act(Does does, AfricanElephantEntity lead) {
            if (does == Does.SLEEP) {
                sleep(lead);
                return;
            }
            if (e.down()) {
                e.onFeet();
                return;
            }
            if (e.busy()) {
                during();
                return;
            }
            if (!e.getNavigation().isDone()) {
                return;                                      // a few steps on
            }
            if (--pause > 0) {
                return;
            }
            pause = 40 + e.getRandom().nextInt(120);
            int dice = e.getRandom().nextInt(100);
            if (does == Does.WATER && drinkAt != null && acts < 5) {
                if (!face(drinkAt.getX() + 0.5, drinkAt.getZ() + 0.5)) {
                    pause = 1;
                    return;
                }
                e.setDoing(acts < 3 ? AfricanElephantEntity.DRINK : acts < 4 ? AfricanElephantEntity.SHOWER : AfricanElephantEntity.DUST);   // (wet, the dust sticks)
                acts++;
                pause = 30 + e.getRandom().nextInt(60);
            } else if (does == Does.FEED) {
                feed(dice, lead);
            } else {
                e.setDoing(dice < 80 ? AfricanElephantEntity.EAR_FAN : dice < 92 ? AfricanElephantEntity.DUST : AfricanElephantEntity.CALM);
            }
        }

        /** Feeding: mostly grass, crown leaves when there are any over its head, a few steps on, its ears; now and then a call. */
        private void feed(int dice, AfricanElephantEntity lead) {
            Vec3 tip = e.trunkTip();
            if (dice < 35 && leavesAt(tip)) {
                e.setDoing(AfricanElephantEntity.BROWSE);
                return;
            }
            if (dice < 70) {
                BlockPos at = BlockPos.containing(tip.x, e.getY(), tip.z);
                plant = LandReady.at(e.level(), at) ? Grazing.plantNear(e.level(), at, 1) : null;
                if (plant != null || grassAt(at)) {
                    e.setDoing(AfricanElephantEntity.FEED);
                    return;
                }
            }
            if (dice < 88) {
                Vec3 to = trip.stand() == null ? e.position() : Vec3.atBottomCenterOf(trip.stand());
                double way = e.getRandom().nextDouble() * Math.PI * 2.0, far = 2.0 + e.getRandom().nextDouble() * 4.0;
                BlockPos stand = Grazing.grassStand(e.level(), Mth.floor(to.x + Math.cos(way) * far), Mth.floor(to.z + Math.sin(way) * far), e.getBlockY(), 2);
                if (stand != null) {
                    go(Vec3.atBottomCenterOf(stand), AfricanElephantEntity.WALK_PACE);
                }
                pause = 20;
            } else {
                e.setDoing(lead == e && !e.isCalf() && dice == 99 ? AfricanElephantEntity.TRUMPET : AfricanElephantEntity.EAR_FAN);
            }
        }

        private boolean grassAt(BlockPos at) {
            return LandReady.at(e.level(), at) && e.level().getBlockState(GroundTop.cell(e.level(), at).below()).is(BlockTags.DIRT);
        }

        /** Whether leaves hang where its raised trunk reaches: 3 to 7 blocks up, a little past where it comes down. */
        private boolean leavesAt(Vec3 tip) {
            return leaf(tip) != null;
        }

        @Nullable
        private BlockState leaf(Vec3 tip) {
            BlockPos at = BlockPos.containing(tip.x, e.getY(), tip.z);
            if (!LandReady.at(e.level(), at)) {
                return null;
            }
            int from = Math.round(e.getBbHeight() * 0.8F), to = Math.round(e.getBbHeight() * 1.6F);
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, from, -1), at.offset(1, to, 1))) {
                BlockState s = e.level().getBlockState(p);
                if (s.is(BlockTags.LEAVES)) {
                    return s;
                }
            }
            return null;
        }

        /** What happens while its clip plays: the grass cropped (a tall one to a short one, never the ground bared), leaves torn. */
        private void during() {
            if (e.clipTick() != AfricanElephantEntity.PLUCK_AT || !(e.level() instanceof ServerLevel level)) {
                return;
            }
            Vec3 tip = e.trunkTip();
            if (e.doing() == AfricanElephantEntity.FEED) {
                Grazing.crop(e, plant, false);
                e.playSound(SoundEvents.GRASS_BREAK, 0.8F, 0.7F);
                e.heal(1.0F);
            } else if (e.doing() == AfricanElephantEntity.BROWSE) {
                BlockState leaf = leaf(tip);
                if (leaf != null) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaf), tip.x, e.getY() + e.getBbHeight(), tip.z, 25, 0.5, 0.4, 0.5, 0.02);
                    e.playSound(SoundEvents.AZALEA_LEAVES_BREAK, 1.2F, 0.7F);
                }
                e.heal(1.0F);
            }
        }

        /** Asleep, a grown one on its feet at a time, two minutes each. */
        private void sleep(AfricanElephantEntity lead) {
            if (e.herd().stream().anyMatch(m -> !m.isCalf()) && !e.isCalf()) {
                List<AfricanElephantEntity> grown = e.herd().stream().filter(m -> m.isAlive() && !m.isCalf()).toList();
                if (Math.floorMod(e.clock() / 2400, grown.size() + 1) == HomeGroup.rank(e, grown, HomeGroup::byId)) {
                    if (e.down()) {
                        e.onFeet();
                    } else if (!e.busy() && --pause <= 0) {
                        pause = 200 + e.getRandom().nextInt(200);
                        e.setDoing(AfricanElephantEntity.EAR_FAN);
                    }
                    return;
                }
            }
            if (e.down() || !e.busy() && --pause <= 0) {
                e.want(AfricanElephantEntity.REST);
            }
        }

        // --- the mud bath, the baby drink and the puzzling trunk (every number my pick) ---------------------------------

        /** Mud is looked for this far round (blocks), once a day; the walk to it, or to the water's edge, is given up after so long (ticks). */
        private static final int MUD_REACH = 16, MUD_WALK = 700, LAP_WALK = 600;
        /** Where it stands for its mud or its drink, the mud or the water itself, since when it walks there, and the day it last bathed. */
        @Nullable
        private Vec3 mudStand, lapStand;
        @Nullable
        private BlockPos mudAt, lapAt;
        private int walkSince, lapped = -1;
        private long mudDay = Long.MIN_VALUE;
        /** A calf's next bout with its own trunk (its own ticks; 0: not chosen yet). */
        private int puzzleAt;

        /** In the midday heat, in the dry, with mud near by and no fresh coat of it on: it goes and throws mud over itself, once a day. */
        private boolean muds(AfricanElephantEntity lead) {
            if (e.doing() == AfricanElephantEntity.MUD_BATH && e.busy()) {
                return true;
            }
            if (mudAt == null) {
                if (mudDay == e.day() || e.isCalf() || e.busy() || e.down() || e.level().isRaining() || com.antcolonies.coat.MudCoat.coverage(e) > 3) {
                    return false;
                }
                mudDay = e.day();
                findMud();
                walkSince = e.tickCount;
                return mudAt != null;
            }
            if (e.doing() == AfricanElephantEntity.MUD_BATH || e.tickCount - walkSince > MUD_WALK || !mud(e.level().getBlockState(mudAt))) {
                leaveMud();                                  // done, or it cannot get there
                return false;
            }
            if (steps(mudStand, 1.0) && facing(mudAt.getX() + 0.5, mudAt.getZ() + 0.5, 6.0F)) {
                e.setDoing(AfricanElephantEntity.MUD_BATH);
            }
            return true;
        }

        private void leaveMud() {
            mudAt = null;
            e.bathes = null;
        }

        /** The nearest mud, a trunk's reach from level ground to stand on, that none of its herd has picked. */
        private void findMud() {
            BlockPos from = e.blockPosition();
            double reach = e.look().trunk * e.drawnSize();
            for (int r = 0; r <= MUD_REACH; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        BlockPos column = from.offset(dx, 0, dz);
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r || !LandReady.at(e.level(), column)) {
                            continue;
                        }
                        BlockPos cell = GroundTop.cell(e.level(), column), at = cell.below();
                        if (Math.abs(cell.getY() - from.getY()) > 4 || !mud(e.level().getBlockState(at)) || !e.level().getFluidState(cell).isEmpty()
                                || e.herd().stream().anyMatch(m -> m.bathes != null && m.bathes.distSqr(at) < 25)) {
                            continue;
                        }
                        double way = Math.atan2(e.getZ() - at.getZ() - 0.5, e.getX() - at.getX() - 0.5);
                        for (int i = 0; i < 4; i++, way += Math.PI / 2) {
                            Vec3 to = Vec3.atBottomCenterOf(cell).add(Math.cos(way) * reach, 0, Math.sin(way) * reach);
                            BlockPos stand = BlockPos.containing(to);
                            if (LandReady.at(e.level(), stand) && GroundTop.cell(e.level(), stand).getY() == cell.getY() && e.level().getFluidState(stand.below()).isEmpty()) {
                                mudAt = at;
                                mudStand = to;
                                e.bathes = at;
                                return;
                            }
                        }
                    }
                }
            }
        }

        /** A calf with its herd at the water, its mother near: it cannot use its trunk for water yet, so it kneels at the edge and drinks with its mouth. */
        private boolean laps(AfricanElephantEntity lead, AfricanElephantEntity by, double d) {
            if (e.doing() == AfricanElephantEntity.KNEEL && e.busy()) {
                return true;
            }
            if (lead.does != Does.WATER || lapped == lead.placeNumber || d > 14.0) {
                lapAt = null;
                return false;
            }
            if (lapAt == null) {
                if (d > 6.0 || by.walking() || e.busy() || e.down() || !routeDue(40)) {
                    return false;
                }
                findEdge();
                walkSince = e.tickCount;
                return lapAt != null;
            }
            if (e.doing() == AfricanElephantEntity.KNEEL || e.tickCount - walkSince > LAP_WALK) {
                if (e.doing() == AfricanElephantEntity.KNEEL) {
                    e.heal(1.0F);
                }
                lapped = lead.placeNumber;
                lapAt = null;
                return false;
            }
            if (steps(lapStand, 0.3) && facing(lapAt.getX() + 0.5, lapAt.getZ() + 0.5, 3.0F)) {
                e.setDoing(AfricanElephantEntity.KNEEL);
            }
            return true;
        }

        /** The nearest straight edge whose water lies level with the bank: elsewhere its mouth would not meet it. */
        private void findEdge() {
            BlockPos from = e.blockPosition();
            for (int r = 0; r <= 9; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        BlockPos column = from.offset(dx, 0, dz);
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r || !LandReady.at(e.level(), column) ) {
                            continue;
                        }
                        int y = GroundTop.cell(e.level(), column).getY();
                        if (Math.abs(y - from.getY()) > 3 || !wet(column, y)) {
                            continue;
                        }
                        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                            if (wet(column.relative(side.getOpposite()), y) && dry(column.relative(side), y) && dry(column.relative(side, 2), y)) {
                                lapAt = new BlockPos(column.getX(), y - 1, column.getZ());
                                double back = 0.5 + 0.78 * e.drawnSize();       // (the film's bank is so far ahead of its middle)
                                lapStand = Vec3.atBottomCenterOf(lapAt.above()).add(side.getStepX() * back, 0, side.getStepZ() * back);
                                return;
                            }
                        }
                    }
                }
            }
        }

        /** Open water, its top block just under this height. */
        private boolean wet(BlockPos column, int y) {
            if (!LandReady.at(e.level(), column)) {
                return false;
            }
            BlockPos cell = GroundTop.cell(e.level(), column);
            return cell.getY() == y && e.level().getFluidState(cell.below()).is(FluidTags.WATER) && e.level().getFluidState(cell).isEmpty();
        }

        private boolean dry(BlockPos column, int y) {
            if (!LandReady.at(e.level(), column)) {
                return false;
            }
            BlockPos cell = GroundTop.cell(e.level(), column);
            return cell.getY() == y && e.level().getFluidState(cell.below()).isEmpty() && e.level().getBlockState(cell).getCollisionShape(e.level(), cell).isEmpty();
        }

        /** A calf at ease beside its mother, who stands still: every few minutes it finds that thing on its face again. */
        private boolean puzzled(AfricanElephantEntity by) {
            if (puzzleAt == 0) {
                puzzleAt = e.tickCount + 200 + e.getRandom().nextInt(1200);
            }
            if (e.tickCount < puzzleAt || e.busy() || e.down() || by.walking() || by.down() || !e.onGround() || e.isInWater()) {
                return false;
            }
            puzzleAt = e.tickCount + 2400 + e.getRandom().nextInt(2400);
            e.setDoing(AfricanElephantEntity.PUZZLE);
            return true;
        }

        /** Walks to a place and stops within so far of it; the last steps go straight there (a route counts as walked before its end). */
        private boolean steps(Vec3 to, double near) {
            double d = HomeGroup.flat(e.position(), to.x, to.z);
            if (d < near) {
                e.getNavigation().stop();
                return e.onFeet();
            }
            if (!e.onFeet()) {
                return false;
            }
            if (d < 4.0 && e.getNavigation().isDone()) {
                if (face(to.x, to.z)) {                      // (turning as it walks, it would circle a spot this small for ever)
                    e.getMoveControl().setWantedPosition(to.x, to.y, to.z, e.speedFor(AfricanElephantEntity.WALK_PACE));
                }
            } else if (routeDue(20)) {
                go(to, AfricanElephantEntity.WALK_PACE);
                ifNoWay(60);
            }
            return false;
        }

        /** Turns on the spot till it faces a place to within so many degrees. */
        private boolean facing(double x, double z, float within) {
            face(x, z);
            return Math.abs(Mth.wrapDegrees((float) (Mth.atan2(z - e.getZ(), x - e.getX()) * Mth.RAD_TO_DEG) - 90.0F - e.yBodyRot)) < within;
        }

        /** Whether, a calf, it has fallen behind the one it goes to and not caught up yet. */
        private boolean behind;

        /** A calf by its mother: after her when she is more than 5 blocks off, else feeding, dusting, fanning; asleep when she is. */
        private void calf(AfricanElephantEntity lead) {
            AfricanElephantEntity by = e.guardian();
            if (by == e) {
                act(lead.does == Does.WATER ? Does.FEED : lead.does, lead);
                return;
            }
            double d = e.distanceTo(by);
            if (laps(lead, by, d)) {
                return;
            }
            behind |= d > 5.0;
            if (d > 5.0 || !e.getNavigation().isDone() && d > 3.2) {
                if (e.onFeet() && routeDue(10)) {
                    e.getNavigation().moveTo(by, e.speedFor(d > CALF_FAR ? AfricanElephantEntity.HURRY_PACE : 1.6));
                    ifNoWay(60);
                }
                return;
            }
            if (!e.getNavigation().isDone()) {
                e.getNavigation().stop();
            }
            if (behind) {
                behind = false;
                e.nuzzle();
            }
            if (lead.does == Does.SLEEP) {
                sleep(lead);
            } else {
                trip.to(e.blockPosition());
                if (lead.does != Does.WATER && puzzled(by)) {
                    return;
                }
                act(lead.does == Does.WATER ? Does.SHADE : lead.does, lead);
            }
        }
    }
}
