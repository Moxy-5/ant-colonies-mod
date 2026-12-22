package com.antcolonies.savanna.animal;

import com.antcolonies.savanna.block.ground.Turf;
import java.util.EnumSet;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The honey badger's day (2026-12-12, {@code docs/plans/honey-badger-game.md}; every number my pick, fun first, inspired by
 * the real one). Highest first: swimming, a fight with who hurt him, honey on the ground, standing up to who comes near,
 * shaking himself, his sleep through the heat, his drink, his rounds for food. Every clip plays for its reason (the user's
 * rule): he sniffs to find what is there to smell, digs where he smelled it, chews what he caught.
 */
final class HoneyBadgerGoals {
    private HoneyBadgerGoals() {
    }

    /** His rounds keep within this many blocks of where he first came. */
    static final double HOME_RANGE = 56.0;
    /** How far he looks for shade, else cover, to sleep in, and for water (blocks). */
    static final int SHADE_REACH = 24, COVER_REACH = 16, WATER_REACH = 24;
    /** How far he smells grubs in the ground, an insect, and honey (asleep: the last). */
    static final int GRUB_REACH = 9;
    static final double INSECT_REACH = 7.0, HONEY_REACH = 12.0, HONEY_ASLEEP = 6.0;
    /** One open grass block in this many hides grubs on a day. */
    static final int GRUB_ONE_IN = 60;
    /** How long he sniffs, digs for a grub, digs out a dug-in beetle, scrapes his bed and chews a catch (ticks). */
    static final int SNIFF_TICKS = 50, DIG_TICKS = 90, DIG_OUT_TICKS = 50, BED_TICKS = 100, CHEW_TICKS = 45;
    /** A meal keeps him full this long (ticks). */
    static final int FULL_TICKS = 600;
    /** Honey: one every this many ticks, this many at most, then enough for this long; fed, easy with players this long. */
    static final int HONEY_EVERY = 40, HONEY_MOST = 6, HONEY_FULL_TICKS = 2400, EASY_TICKS = 1200;
    /** A player this near makes him look up, and this near he snarls (crouching: half of each); a big animal on the move. */
    static final double LOOK_REACH = 7.0, SNARL_REACH = 3.0, BIG_LOOK = 3.5, BIG_SNARL = 2.0;
    /** He looks at someone this long before he minds his own business again, for this long. */
    static final int LOOK_TICKS = 60, USED_TO_TICKS = 600;
    /** He snarls this long at a player who stays before he snaps, then again every so many ticks. */
    static final int SNAP_AFTER = 50, SNAP_EVERY = 30;

    /**
     * His goals. None takes the jump: Minecraft's swim goal holds it in water over 0.4 deep, and a goal asking for it too
     * would be stopped there the tick it began (BUGS 646, the warthog's lesson), so the swim goal runs beside them.
     */
    static void register(HoneyBadgerEntity b, GoalSelector goals) {
        goals.addGoal(0, new FloatGoal(b));
        goals.addGoal(1, new FightGoal(b));
        goals.addGoal(2, new HoneyGoal(b));
        goals.addGoal(3, new StandUpToGoal(b));
        goals.addGoal(4, new ShakeGoal(b));
        goals.addGoal(5, new RestGoal(b));
        goals.addGoal(6, new DrinkGoal(b));
        goals.addGoal(7, new ForageGoal(b));
    }

    // --- his watch ----------------------------------------------------------------------------------------------------

    /** Whether this can make him look up at all: a player (no spectator, none he is easy with), a big animal on the move. */
    private static boolean heeds(HoneyBadgerEntity b, Entity e) {
        if (!e.isAlive() || e.isInvisible()) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator() && b.tickCount >= b.easyUntil;
        }
        return e instanceof LivingEntity && !(e instanceof HoneyBadgerEntity) && !(e instanceof SmallCreature) && e.getBbWidth() >= 0.8F
                && (e == b.wary || PreyInsect.moving(e));
    }

    /** How near this one must be to be snarled at, and to be looked at. */
    private static double snarlReach(Entity e) {
        return e instanceof Player ? (e.isCrouching() ? 0.5 : 1.0) * SNARL_REACH : BIG_SNARL;
    }

    private static double lookReach(Entity e) {
        return e instanceof Player ? (e.isCrouching() ? 0.5 : 1.0) * LOOK_REACH : BIG_LOOK;
    }

    /**
     * His watch (the server, every 4 ticks): the nearest one to heed within his reach (asleep, only one near enough to
     * snarl at), not one he has looked at long enough; a player that close he never gets used to.
     */
    static void look(HoneyBadgerEntity b) {
        if (!b.free() || (b.tickCount + b.getId()) % 4 != 0) {
            return;
        }
        b.usedTo.values().removeIf(until -> b.tickCount >= until);
        boolean asleep = b.lying();
        Entity nearest = null;
        double best = Double.MAX_VALUE;
        for (Entity e : b.level().getEntities(b, b.getBoundingBox().inflate(LOOK_REACH + 2.0, 3.0, LOOK_REACH + 2.0), e -> heeds(b, e))) {
            double d = b.near(e), snarl = snarlReach(e), reach = asleep ? snarl : lookReach(e);
            if (e == b.wary) {
                reach += 1.0;
            }
            if (d >= reach || d >= best || b.usedTo.containsKey(e.getId()) && !(e instanceof Player && d < snarl)) {
                continue;
            }
            best = d;
            nearest = e;
        }
        b.wary = nearest;
        if (b.foe != null && (!b.foe.isAlive() || b.foe.isRemoved() || b.tickCount >= b.foeUntil || !Anger.canBeFoe(b.foe)
                || b.distanceTo(b.foe) > HoneyBadgerEntity.FOE_REACH)) {
            b.foe = null;
        }
    }

    // --- his temper ---------------------------------------------------------------------------------------------------

    /**
     * Who hurt him: he runs them down and bites, again and again, till they are gone or his anger is over; one in the
     * water he snarls at from the bank. Then he shakes himself.
     */
    static final class FightGoal extends Goal {
        private final HoneyBadgerEntity b;
        private int nextBite, routeIn;

        FightGoal(HoneyBadgerEntity b) {
            this.b = b;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return b.free() && b.foe != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            b.getNavigation().stop();
            nextBite = 0;
            routeIn = 0;
        }

        @Override
        public void tick() {
            LivingEntity foe = b.foe;
            if (foe == null) {
                return;
            }
            if (b.doing() == HoneyBadgerEntity.BITE && !b.playedOut()) {
                b.getNavigation().stop();
                face(b, foe.position());
                return;
            }
            if (b.near(foe) <= HoneyBadgerEntity.BITE_REACH - 0.35 && Math.abs(foe.getY() - b.getY()) < 1.5) {
                b.getNavigation().stop();
                face(b, foe.position());
                if (b.tickCount >= nextBite) {
                    if (b.want(HoneyBadgerEntity.BITE)) {
                        b.biteAt = foe;
                        nextBite = b.tickCount + 28;         // the bite's 20 ticks, then a breath
                    }
                } else {
                    b.want(HoneyBadgerEntity.SNARL);
                }
                return;
            }
            if (foe.isInWater() && !b.isInWater() || foe.getVehicle() != null && b.getNavigation().isStuck()) {
                b.getNavigation().stop();
                face(b, foe.position());
                b.want(HoneyBadgerEntity.SNARL);             // he does not swim after anyone
                return;
            }
            if (b.onFeet() && --routeIn <= 0) {
                routeIn = 6;
                b.getNavigation().moveTo(foe, b.speedFor(HoneyBadgerEntity.RUN_PACE));
            }
        }

        @Override
        public void stop() {
            b.getNavigation().stop();
            b.shakeSoon = true;
            calm(b);
        }
    }

    /**
     * Someone near: he stops and looks at them, head and tail up; too near, he snarls, and at a player who stays he snaps.
     * Nobody makes him run.
     */
    static final class StandUpToGoal extends Goal {
        private final HoneyBadgerEntity b;
        @Nullable
        private Entity at;
        private int lookedFor, snarledFor;
        private boolean snarling;

        StandUpToGoal(HoneyBadgerEntity b) {
            this.b = b;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return b.free() && b.wary != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() || b.free() && b.doing() == HoneyBadgerEntity.BITE && !b.playedOut();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            b.getNavigation().stop();
            at = null;
        }

        @Override
        public void tick() {
            b.getNavigation().stop();
            Entity e = b.wary;
            if (e == null) {
                return;
            }
            if (e != at) {
                at = e;
                lookedFor = snarledFor = 0;
                snarling = false;
            }
            if (!b.lying()) {
                face(b, e.position());
            }
            double d = b.near(e), reach = snarlReach(e);
            if (d < reach || snarling && d < reach + 1.0) {
                if (!snarling) {
                    snarling = true;
                    b.growl();
                }
                if (b.want(HoneyBadgerEntity.SNARL)) {
                    snarledFor++;
                    if (snarledFor % 40 == 39) {
                        b.growl();
                    }
                }
                if (e instanceof Player p) {
                    if (snarledFor >= SNAP_AFTER && d < HoneyBadgerEntity.BITE_REACH + 0.6 && b.want(HoneyBadgerEntity.BITE)) {
                        b.biteAt = p;
                        snarledFor = SNAP_AFTER - SNAP_EVERY;
                    }
                } else if (snarledFor >= LOOK_TICKS) {
                    b.usedTo.put(e.getId(), b.tickCount + USED_TO_TICKS);
                }
                return;
            }
            snarling = false;
            snarledFor = 0;
            if (b.want(HoneyBadgerEntity.ALERT) && ++lookedFor >= LOOK_TICKS) {
                b.usedTo.put(e.getId(), b.tickCount + USED_TO_TICKS);
            }
        }

        @Override
        public void stop() {
            calm(b);
        }
    }

    /** Wet, stung or after a fight he shakes himself once, head to tail. */
    static final class ShakeGoal extends Goal {
        private final HoneyBadgerEntity b;
        private boolean begun;

        ShakeGoal(HoneyBadgerEntity b) {
            this.b = b;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return b.free() && b.shakeSoon && b.onGround() && !b.isInWater();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            b.getNavigation().stop();
            begun = false;
        }

        @Override
        public void tick() {
            b.getNavigation().stop();
            if (begun && b.doing() != HoneyBadgerEntity.SHAKE) {
                b.shakeSoon = false;                         // shaken (his tick put him back to standing)
                return;
            }
            if (!begun && b.want(HoneyBadgerEntity.SHAKE)) {
                begun = true;
                b.playSound(SoundEvents.WOLF_SHAKE, 0.5F, 1.1F);
            }
        }
    }

    // --- honey --------------------------------------------------------------------------------------------------------

    /** Honeycomb or a honey bottle lying on the ground: he smells it, trots to it and eats it, whoever stands by. */
    static final class HoneyGoal extends Goal {
        private final HoneyBadgerEntity b;
        private final Trip trip;
        @Nullable
        private ItemEntity honey;
        private int eaten, chewed;

        HoneyGoal(HoneyBadgerEntity b) {
            this.b = b;
            trip = new Trip(b);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private static boolean isHoney(ItemEntity i) {
            return i.isAlive() && (i.getItem().is(Items.HONEYCOMB) || i.getItem().is(Items.HONEY_BOTTLE)) && !i.isInWater();
        }

        @Nullable
        private ItemEntity smell() {
            double reach = b.lying() ? HONEY_ASLEEP : HONEY_REACH;
            ItemEntity best = null;
            double bestD = reach;
            for (ItemEntity i : b.level().getEntitiesOfClass(ItemEntity.class, b.getBoundingBox().inflate(reach, 3.0, reach), HoneyGoal::isHoney)) {
                double d = HomeGroup.flat(b.position(), i.getX(), i.getZ());
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            return best;
        }

        @Override
        public boolean canUse() {
            if (!b.free() || b.tickCount < b.honeyFullUntil || (b.tickCount / 2 + b.getId()) % 5 != 0
                    || !net.neoforged.neoforge.event.EventHooks.canEntityGrief(b.level(), b)) {
                return false;
            }
            honey = smell();
            return honey != null;
        }

        @Override
        public boolean canContinueToUse() {
            return b.free() && honey != null && b.tickCount >= b.honeyFullUntil;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            eaten = chewed = 0;
            trip.to(honey.position(), 0.8, 400);
        }

        @Override
        public void tick() {
            if (honey == null || !isHoney(honey)) {
                honey = smell();                             // the next bit of it, or none
                chewed = 0;
                if (honey != null) {
                    trip.to(honey.position(), 0.8, 400);
                }
                return;
            }
            if (b.doing() != HoneyBadgerEntity.EAT || HomeGroup.flat(b.position(), honey.getX(), honey.getZ()) > 1.1) {
                trip.follow(honey.position());
                switch (trip.go(HoneyBadgerEntity.TROT_PACE)) {
                    case ON -> {
                        return;
                    }
                    case LOST -> {
                        b.honeyFullUntil = b.tickCount + 400;    // he cannot get at it: he leaves it for now
                        return;
                    }
                    default -> {
                    }
                }
            }
            b.getNavigation().stop();
            face(b, honey.position());
            if (!b.want(HoneyBadgerEntity.EAT)) {
                return;
            }
            b.easyUntil = b.tickCount + EASY_TICKS;
            ItemStack stack = honey.getItem();
            if (++chewed % 10 == 0 && b.level() instanceof ServerLevel server) {
                b.playSound(SoundEvents.GENERIC_EAT, 0.4F, 0.9F);
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)), honey.getX(), honey.getY() + 0.15,
                        honey.getZ(), 4, 0.08, 0.05, 0.08, 0.04);
            }
            if (chewed < HONEY_EVERY) {
                return;
            }
            chewed = 0;
            if (stack.is(Items.HONEY_BOTTLE)) {
                b.spawnAtLocation(Items.GLASS_BOTTLE);
            }
            ItemStack left = stack.copy();
            left.shrink(1);
            if (left.isEmpty()) {
                honey.discard();
            } else {
                honey.setItem(left);
            }
            b.heal(2.0F);
            b.fullUntil = b.tickCount + FULL_TICKS;
            if (++eaten >= HONEY_MOST) {
                b.honeyFullUntil = b.tickCount + HONEY_FULL_TICKS;
            }
        }

        @Override
        public void stop() {
            b.getNavigation().stop();
            honey = null;
            calm(b);
        }
    }

    // --- his sleep and his drink --------------------------------------------------------------------------------------

    /**
     * Through the heat (10:00 to 16:00): to the nearest shade, else cover, where he scrapes himself a bed and sleeps curled
     * up. Woken, he lies down again where he is, his bed made.
     */
    static final class RestGoal extends Goal {
        private final HoneyBadgerEntity b;
        private final Trip trip;
        private boolean there;

        RestGoal(HoneyBadgerEntity b) {
            this.b = b;
            trip = new Trip(b);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return b.free() && b.bedTime();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            there = b.lying() || b.bedDay == b.day();
            if (there) {
                return;
            }
            Level level = b.level();
            BlockPos here = b.blockPosition(), bed = WarthogGoals.shade(level, here, SHADE_REACH);
            if (bed == null) {
                bed = ScrubHareGoals.findCover(level, here, COVER_REACH);
            }
            trip.to(Vec3.atBottomCenterOf(bed), 0.5, 1200);
        }

        @Override
        public void tick() {
            if (!there) {
                if (trip.go(HoneyBadgerEntity.WALK_PACE) == Trip.Now.ON) {
                    return;
                }
                there = true;                                // there, or as near as he got
            }
            b.getNavigation().stop();
            if (b.bedDay == b.day() || !b.level().getBlockState(b.blockPosition().below()).is(BlockTags.DIRT)) {
                b.want(HoneyBadgerEntity.REST);
                return;
            }
            if (b.want(HoneyBadgerEntity.DIG_BED)) {
                b.throwSoil();
                if (b.doingFor() >= BED_TICKS) {
                    b.bedDay = b.day();
                }
            }
        }

        @Override
        public void stop() {
            b.getNavigation().stop();
        }
    }

    /** Once a day after waking (from 16:00): to the nearest bank within {@link #WATER_REACH} and a drink there. */
    static final class DrinkGoal extends Goal {
        private final HoneyBadgerEntity b;
        private final Trip trip;
        @Nullable
        private BlockPos water;
        private int drunk;

        DrinkGoal(HoneyBadgerEntity b) {
            this.b = b;
            trip = new Trip(b);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return b.free() && b.dayTime() >= HoneyBadgerEntity.WAKE && b.drankDay != b.day();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            drunk = 0;
            BlockPos[] found = WarthogGoals.bank(b.level(), b.blockPosition(), WATER_REACH);
            if (found == null) {
                water = null;
                b.drankDay = b.day();                        // no water near today
                return;
            }
            water = found[1];
            trip.to(Vec3.atBottomCenterOf(found[0]), 0.4, 1200);
        }

        @Override
        public void tick() {
            if (water == null) {
                return;
            }
            if (b.doing() != HoneyBadgerEntity.DRINK) {
                Trip.Now now = trip.go(HoneyBadgerEntity.TROT_PACE);
                if (now == Trip.Now.LOST) {
                    b.drankDay = b.day();
                }
                if (now != Trip.Now.THERE) {
                    return;
                }
            }
            if (!face(b, Vec3.atCenterOf(water))) {
                return;
            }
            if (b.want(HoneyBadgerEntity.DRINK) && ++drunk >= 140) {
                b.drankDay = b.day();
            }
        }

        @Override
        public void stop() {
            b.getNavigation().stop();
            calm(b);
        }
    }

    // --- his food -----------------------------------------------------------------------------------------------------

    /**
     * His rounds: hungry, a short walk, a sniff, and what he smells there (an insect, else grubs in the ground) is hunted or
     * dug up and eaten; full, long trotting legs, a look round at each end. An insect met on the way is gone after at once.
     */
    static final class ForageGoal extends Goal {
        private enum Stage {
            GOING, LOOKING, SNIFFING, TO_GRUB, DIGGING, HUNTING, DIGGING_OUT, CHEWING
        }

        private final HoneyBadgerEntity b;
        private final Trip trip;
        private Stage stage = Stage.GOING;
        /** Ticks on this stage. */
        private int at;
        /** The way he goes round (degrees), so his legs lead on and do not turn back on themselves. */
        private float heading;
        @Nullable
        private BlockPos grub;
        @Nullable
        private PreyInsect prey;
        /** An insect that got away, and his tick till when he leaves it be. */
        private int lost = -1, lostUntil;
        /** The last places he dug (with mob griefing off the ground does not change, and he must not dig there again). */
        private final java.util.ArrayDeque<BlockPos> dug = new java.util.ArrayDeque<>();

        ForageGoal(HoneyBadgerEntity b) {
            this.b = b;
            trip = new Trip(b);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return b.free();
        }

        @Override
        public boolean canContinueToUse() {
            return b.free();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            heading = b.getYRot();
            grub = null;
            prey = null;
            if (b.swallowed) {
                to(Stage.CHEWING);
            } else {
                to(b.full() ? Stage.LOOKING : Stage.SNIFFING);
            }
        }

        private void to(Stage next) {
            stage = next;
            at = 0;
        }

        @Override
        public void tick() {
            at++;
            switch (stage) {
                case GOING -> {
                    if (!b.full() && at % 10 == 0 && hunt(INSECT_REACH - 2.0)) {
                        return;
                    }
                    if (trip.go(b.full() ? HoneyBadgerEntity.TROT_PACE : HoneyBadgerEntity.WALK_PACE) != Trip.Now.ON) {
                        to(b.full() ? Stage.LOOKING : Stage.SNIFFING);
                    }
                }
                case LOOKING -> {                            // the end of a leg: he stands and looks round
                    b.getNavigation().stop();
                    if (!b.onFeet()) {
                        at = 0;
                    } else if (at >= 40) {
                        onward();
                    }
                }
                case SNIFFING -> {
                    b.getNavigation().stop();
                    if (!b.want(HoneyBadgerEntity.SNIFF)) {
                        at = 0;
                        return;
                    }
                    if (at == 8 || at == 28) {
                        b.playSound(SoundEvents.FOX_SNIFF, 0.6F, 0.8F);
                    }
                    if (at < SNIFF_TICKS) {
                        return;
                    }
                    if (hunt(INSECT_REACH)) {
                        return;
                    }
                    grub = smellGrub();
                    if (grub != null) {
                        trip.to(Vec3.atBottomCenterOf(grub.above()), DIG_AHEAD + 0.1, 300);
                        to(Stage.TO_GRUB);
                    } else {
                        onward();
                    }
                }
                case TO_GRUB -> {
                    if (grub == null || !grubs(b.level(), grub, b.day())) {
                        onward();
                        return;
                    }
                    switch (trip.go(HoneyBadgerEntity.WALK_PACE)) {
                        case THERE -> to(Stage.DIGGING);
                        case LOST -> {
                            remember(grub);
                            onward();
                        }
                        default -> {
                        }
                    }
                }
                case DIGGING -> {
                    b.getNavigation().stop();
                    if (grub == null || !grubs(b.level(), grub, b.day())) {
                        onward();                            // someone took the ground away
                        return;
                    }
                    if (!face(b, Vec3.atCenterOf(grub)) && b.doing() != HoneyBadgerEntity.DIG || !b.want(HoneyBadgerEntity.DIG)) {
                        at = 0;
                        return;
                    }
                    b.throwSoil();
                    if (at >= DIG_TICKS) {
                        remember(grub);
                        if (net.neoforged.neoforge.event.EventHooks.canEntityGrief(b.level(), b)) {
                            b.level().setBlockAndUpdate(grub, Blocks.DIRT.defaultBlockState());
                        }
                        to(Stage.CHEWING);
                    }
                }
                case HUNTING -> hunting();
                case DIGGING_OUT -> {
                    b.getNavigation().stop();
                    if (prey == null || !edible(prey)) {
                        onward();
                        return;
                    }
                    face(b, prey.position());
                    if (!b.want(HoneyBadgerEntity.DIG)) {
                        at = 0;
                        return;
                    }
                    b.throwSoil();
                    if (at >= DIG_OUT_TICKS && b.want(HoneyBadgerEntity.BITE)) {
                        b.biteAt = prey;
                        to(Stage.HUNTING);
                    }
                }
                case CHEWING -> {
                    b.getNavigation().stop();
                    if (!b.want(HoneyBadgerEntity.EAT)) {
                        at = 0;
                        return;
                    }
                    if (at % 12 == 4) {
                        b.playSound(SoundEvents.FOX_EAT, 0.6F, 0.8F);
                    }
                    if (at >= CHEW_TICKS) {
                        b.swallowed = false;
                        b.fullUntil = b.tickCount + FULL_TICKS;
                        b.heal(1.0F);
                        to(Stage.LOOKING);
                    }
                }
            }
        }

        /** After an insect: a trot after it, a snap at it in reach, again if it missed; let go after 8 s. */
        private void hunting() {
            if (b.doing() == HoneyBadgerEntity.BITE && !b.playedOut()) {
                b.getNavigation().stop();
                if (prey != null && prey.isAlive()) {
                    face(b, prey.position());
                }
                return;
            }
            if (b.swallowed) {
                to(Stage.CHEWING);
                return;
            }
            if (prey == null || !edible(prey) || at > 160) {
                if (prey != null) {
                    lost = prey.getId();
                    lostUntil = b.tickCount + 600;
                }
                to(Stage.SNIFFING);
                return;
            }
            trip.follow(prey.position());
            Trip.Now now = trip.go(prey.fleeing() ? HoneyBadgerEntity.RUN_PACE * 0.8 : HoneyBadgerEntity.TROT_PACE);
            if (now == Trip.Now.LOST) {
                at = 1000;
                return;
            }
            if (now != Trip.Now.THERE) {
                return;
            }
            if (prey instanceof RhinocerosBeetleEntity r && r.dug()) {
                to(Stage.DIGGING_OUT);
                return;
            }
            if (face(b, prey.position()) && b.want(HoneyBadgerEntity.BITE)) {
                b.biteAt = prey;
            }
        }

        /** Goes after the nearest insect within reach he can eat, if there is one. */
        private boolean hunt(double reach) {
            PreyInsect best = null;
            double bestD = reach;
            for (PreyInsect p : b.level().getEntitiesOfClass(PreyInsect.class, b.getBoundingBox().inflate(reach, 1.5, reach), HoneyBadgerGoals::edible)) {
                double d = HomeGroup.flat(b.position(), p.getX(), p.getZ());
                if (d < bestD && !(p.getId() == lost && b.tickCount < lostUntil)) {
                    bestD = d;
                    best = p;
                }
            }
            if (best == null) {
                return false;
            }
            prey = best;
            trip.to(best.position(), 0.95, 200);
            to(Stage.HUNTING);
            return true;
        }

        /** The nearest ground with grubs in it within {@link #GRUB_REACH}, not dug by him lately, or null. */
        @Nullable
        private BlockPos smellGrub() {
            Level level = b.level();
            BlockPos here = b.blockPosition();
            long day = b.day();
            for (int r = 1; r <= GRUB_REACH; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        int x = here.getX() + dx, z = here.getZ() + dz;
                        if (!level.hasChunkAt(new BlockPos(x, here.getY(), z))) {
                            continue;
                        }
                        BlockPos ground = GroundTop.cell(level, x, z).below();
                        if (Math.abs(ground.getY() + 1 - here.getY()) <= 2 && grubs(level, ground, day) && !dug.contains(ground)
                                && !intoSomeone(Vec3.atBottomCenterOf(ground))) {
                            return ground;
                        }
                    }
                }
            }
            return null;
        }

        /**
         * Whether the straight way there leads close by a player he heeds: he goes round, so one who only stands still is
         * never snarled at for being where he wants to walk.
         */
        private boolean intoSomeone(Vec3 to) {
            for (Player p : b.level().getEntitiesOfClass(Player.class, b.getBoundingBox().inflate(28.0, 4.0, 28.0), p -> heeds(b, p))) {
                double wx = to.x - b.getX(), wz = to.z - b.getZ(), px = p.getX() - b.getX(), pz = p.getZ() - b.getZ();
                double t = Mth.clamp((px * wx + pz * wz) / Math.max(1.0E-6, wx * wx + wz * wz), 0.0, 1.0);
                if (Math.hypot(px - wx * t, pz - wz * t) < SNARL_REACH + 1.0 && t > 0.0) {
                    return true;
                }
            }
            return false;
        }

        private void remember(BlockPos ground) {
            dug.addFirst(ground.immutable());
            while (dug.size() > 24) {
                dug.removeLast();
            }
        }

        /** The next leg: on the way he was going, give or take, short when hungry and long when full; past his range, toward home. */
        private void onward() {
            Level level = b.level();
            boolean homeward = b.home != null && HomeGroup.flat(b.position(), b.home) > HOME_RANGE;
            for (int i = 0; i < 10; i++) {
                if (homeward) {
                    heading = (float) (Mth.atan2(b.home.getZ() + 0.5 - b.getZ(), b.home.getX() + 0.5 - b.getX()) * Mth.RAD_TO_DEG) - 90.0F;
                }
                float way = heading + (b.getRandom().nextFloat() - 0.5F) * (90.0F + i * 30.0F);
                double far = (b.full() ? 16.0 : 7.0) + b.getRandom().nextDouble() * (b.full() ? 8.0 : 5.0);
                int x = Mth.floor(b.getX() - Mth.sin(way * Mth.DEG_TO_RAD) * far), z = Mth.floor(b.getZ() + Mth.cos(way * Mth.DEG_TO_RAD) * far);
                if (!level.hasChunkAt(new BlockPos(x, b.getBlockY(), z))) {
                    continue;
                }
                BlockPos cell = GroundTop.cell(level, x, z);
                if (Math.abs(cell.getY() - b.getY()) > 6 || !level.getFluidState(cell).isEmpty() || !level.getFluidState(cell.below()).isEmpty()
                        || !level.getBlockState(cell).getCollisionShape(level, cell).isEmpty() || intoSomeone(Vec3.atBottomCenterOf(cell))) {
                    continue;
                }
                heading = way;
                trip.to(Vec3.atBottomCenterOf(cell), 0.8, 600);
                to(Stage.GOING);
                return;
            }
            heading += 120.0F;
            to(b.full() ? Stage.LOOKING : Stage.SNIFFING);    // nowhere to go that way: another way next
        }

        @Override
        public void stop() {
            b.getNavigation().stop();
            calm(b);
        }
    }

    // --- shared pieces ------------------------------------------------------------------------------------------------

    /** How far from a place's middle he stands to dig there: his paws come down this far ahead of him (blocks). */
    static final double DIG_AHEAD = 0.75;

    /**
     * Whether this ground hides grubs on this day: open turf (a grass block with nothing on it), one place in
     * {@link #GRUB_ONE_IN}, worked out from where it is and the day, so it is there for his nose to find, not rolled.
     */
    static boolean grubs(Level level, BlockPos ground, long day) {
        int h = Mth.murmurHash3Mixer(ground.getX() * 73428767 ^ ground.getZ() * 912931 ^ (int) day * 438289);
        return Math.floorMod(h, GRUB_ONE_IN) == 0 && Turf.is(level.getBlockState(ground)) && level.getBlockState(ground.above()).isAir();
    }

    /** Whether he would eat this insect now: alive on the ground, no one else's catch, not up in a bush, not led or named. */
    static boolean edible(PreyInsect p) {
        return p.isAlive() && !p.isRemoved() && !p.held() && !p.duet().on() && !p.led && !p.inBush() && !p.hasCustomName()
                && !(p instanceof PreyFlier f && f.flying());
    }

    /** A standing clip of his own stopped as a goal ends (a bite, his lying down and getting up play on). */
    static void calm(HoneyBadgerEntity b) {
        if (!b.lying() && b.doing() != HoneyBadgerEntity.BITE) {
            b.setDoing(HoneyBadgerEntity.CALM);
        }
    }

    /** Turns him toward a place, at most his turn a tick. True once he faces it. */
    static boolean face(HoneyBadgerEntity b, Vec3 at) {
        if (HomeGroup.flat(b.position(), at.x, at.z) < 0.2) {
            return true;
        }
        float want = (float) (Mth.atan2(at.z - b.getZ(), at.x - b.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(b.getYRot(), want, HoneyBadgerEntity.FACE_TURN);
        b.setYRot(yaw);
        b.setYBodyRot(yaw);
        b.setYHeadRot(yaw);
        return Math.abs(Mth.wrapDegrees(want - yaw)) < 10.0F;
    }

    /** One way he goes: to a place and as near it as asked, on his feet first; given up after a while or with no route. */
    static final class Trip {
        enum Now {
            ON, THERE, LOST
        }

        private final HoneyBadgerEntity b;
        private Vec3 to = Vec3.ZERO;
        private double stopAt;
        private int until, tries;

        Trip(HoneyBadgerEntity b) {
            this.b = b;
        }

        void to(Vec3 place, double stopAt, int ticks) {
            to = place;
            this.stopAt = stopAt;
            until = b.tickCount + ticks;
            tries = 0;
            b.getNavigation().stop();
        }

        /** The place moved (an insect, a thrown comb): a fresh route once it is a block off the old one. */
        void follow(Vec3 place) {
            if (place.distanceToSqr(to) > 1.0) {
                b.getNavigation().stop();
                tries = 0;
            }
            to = place;
        }

        Now go(double pace) {
            double d = HomeGroup.flat(b.position(), to.x, to.z);
            if (d <= stopAt && Math.abs(b.getY() - to.y) < 1.5 && b.rider().play() == null) {
                b.getNavigation().stop();
                return Now.THERE;
            }
            if (b.tickCount >= until) {
                b.getNavigation().stop();
                return Now.LOST;
            }
            if (!b.onFeet()) {
                return Now.ON;
            }
            double speed = b.speedFor(pace);
            b.getNavigation().setSpeedModifier(speed);
            if (b.getNavigation().isDone()) {
                if (d < 2.0 && Math.abs(b.getY() - to.y) < 1.5) {
                    // a route ends within about half a block of its end: the last bit straight on
                    b.getMoveControl().setWantedPosition(to.x, to.y, to.z, speed);
                } else if (++tries > 4 || !b.getNavigation().moveTo(b.getNavigation().createPath(BlockPos.containing(to.x, to.y + 0.1, to.z), 0), speed)) {
                    if (tries > 4) {
                        return Now.LOST;
                    }
                }
            }
            return Now.ON;
        }
    }
}
