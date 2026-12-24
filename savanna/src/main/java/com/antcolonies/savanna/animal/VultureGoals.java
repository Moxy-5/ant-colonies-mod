package com.antcolonies.savanna.animal;

import java.util.EnumSet;

import javax.annotation.Nullable;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.phys.Vec3;

/**
 * The vulture on its feet ({@code docs/plans/vulture.md}; every number my pick): its meal at a carcass, with its squabbles;
 * else sitting till it goes up again (the night's roost, the morning's sun, a rest between its bouts in the air).
 */
final class VultureGoals {
    private VultureGoals() {
    }

    static void register(VultureEntity v, GoalSelector goals) {
        goals.addGoal(1, new FeedGoal(v));
        goals.addGoal(2, new SitGoal(v));
    }

    /**
     * Its meal: it hops up to the near side of its flock's carcass and tears at it, a bite each time its beak is in the
     * meat, till it is full or only bones are left. One that comes too close is threatened with spread wings: another
     * vulture steps back for five seconds, a smaller animal is only hissed at.
     */
    static final class FeedGoal extends Goal {
        /** It walks to a carcass at most this far off (blocks), a starving one farther; beyond, it flies. */
        static final double WALK_REACH = 14.0, WALK_REACH_STARVING = 20.0;
        /** Its beak tears this far before its middle (blocks), and at this tick of its clip (Neon's card: 14 to 24). */
        private static final double BEAK = 0.3;
        private static final int BITE_AT = 24;
        private final VultureEntity v;
        @Nullable
        private RemainsEntity carcass;
        /** Whom it threatens, till when, and its next squabble's earliest tick; its last bite (its ticks). */
        @Nullable
        private LivingEntity rival;
        private int threatFor, nextSquabble, lastBite;
        private boolean bitten;
        /** The bites eaten of its carcass when it came: more later, others get at it (its rotting is no eater, R21-45). */
        private int takenThen;

        FeedGoal(VultureEntity v) {
            this.v = v;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        static boolean walksTo(VultureEntity v, RemainsEntity r) {
            return HomeGroup.flat(v.position(), r.getX(), r.getZ()) < (v.starving() ? WALK_REACH_STARVING : WALK_REACH) && Math.abs(r.getY() - v.getY()) < 2.0;
        }

        @Override
        public boolean canUse() {
            if (!v.onItsFeet() || !v.wantsFood() || v.roosting() || v.tickCount < v.waryUntil || !v.onGround() || v.isInWater()) {
                return false;
            }
            carcass = v.flight.carcass();
            return carcass != null && walksTo(v, carcass) && !v.flight.kept(carcass);
        }

        @Override
        public boolean canContinueToUse() {
            byte d = v.doing();
            if (v.onItsFeet() && (d == VultureEntity.THREATEN_IN || d == VultureEntity.THREATEN || d == VultureEntity.THREATEN_OUT)) {
                return true;                                 // (its wings folded first)
            }
            return v.onItsFeet() && !v.stuffed() && !v.roosting() && v.tickCount >= v.waryUntil && carcass != null && carcass.isAlive() && carcass.bitesLeft() > 0
                    && v.tickCount - lastBite < 700;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            lastBite = v.tickCount;
            takenThen = carcass == null ? 0 : carcass.bitesTaken();
            nextSquabble = v.tickCount + 40;
        }

        @Override
        public void stop() {
            v.getNavigation().stop();
            rival = null;
            v.yieldTo = null;
            if (v.onItsFeet()) {
                v.setDoing(VultureEntity.CALM);
                v.spellUntil = v.tickCount + 60 + v.getRandom().nextInt(100);
                if (v.tickCount - lastBite >= 700) {
                    v.waryUntil = v.tickCount + 1200;        // no way to it: left for a minute
                    if (carcass != null && carcass.isAlive() && carcass.bitesTaken() == takenThen) {
                        v.flight.leave(carcass);             // (nor has another eaten of it: the flock looks for another, R20-83)
                    }
                }
            }
        }

        @Override
        public void tick() {
            if (!v.onItsFeet()) {
                return;                                      // (off since the last look whether it goes on)
            }
            byte d = v.doing();
            if (d == VultureEntity.THREATEN_IN || d == VultureEntity.THREATEN || d == VultureEntity.THREATEN_OUT) {
                threaten(d);
                return;
            }
            if (d == VultureEntity.PECK) {
                int t = v.clipTick();
                if (t < BITE_AT) {
                    bitten = false;
                } else if (!bitten) {
                    bitten = true;
                    bite();
                }
                return;                                      // (played out, its body stands it up again)
            }
            if (d != VultureEntity.CALM) {
                v.setDoing(VultureEntity.CALM);
                return;
            }
            if (v.yieldTo != null && v.tickCount < v.yieldUntil) {
                Vec3 away = v.position().subtract(v.yieldTo.position());
                if (away.horizontalDistance() < 2.5) {
                    Vec3 to = v.position().add(new Vec3(away.x, 0.0, away.z).normalize().scale(1.5));
                    v.getNavigation().stop();
                    v.getMoveControl().setWantedPosition(to.x, to.y, to.z, v.speedFor(VultureEntity.HOP_PACE));
                }
                return;
            }
            if (v.tickCount >= nextSquabble && v.tickCount % 5 == 0 && crowded()) {
                return;
            }
            Vec3 stand = stand();
            double off = HomeGroup.flat(v.position(), stand.x, stand.z);
            if (off > 0.3) {
                double pace = v.speedFor(off > 1.5 ? VultureEntity.HOP_PACE : VultureEntity.WALK_PACE);
                if (off < 3.0) {
                    v.getNavigation().stop();
                    v.getMoveControl().setWantedPosition(stand.x, stand.y, stand.z, pace);
                } else if (v.getNavigation().isDone() || v.tickCount % 20 == 0) {
                    v.getNavigation().moveTo(stand.x, stand.y, stand.z, pace);
                }
                return;
            }
            v.getNavigation().stop();
            Vec3 middle = middle();
            if (v.faceTo(middle.x, middle.z)) {
                v.setDoing(VultureEntity.PECK);
            }
        }

        private void bite() {
            if (carcass == null || !carcass.bite(v)) {
                return;
            }
            lastBite = v.tickCount;
            v.heal(1.0F);
            v.playSound(SoundEvents.PARROT_EAT, 0.5F, 0.5F);
            v.hunger.ate(v.level().getGameTime(), VultureEntity.BITE);
            if (v.stuffed()) {
                com.antcolonies.savanna.watch.WildTally.note(v, "has eaten its fill");
            }
        }

        /** Starts a squabble with whoever crowds it: another vulture on its feet, or a smaller animal. */
        private boolean crowded() {
            rival = null;
            for (LivingEntity e : v.level().getEntitiesOfClass(LivingEntity.class, v.getBoundingBox().inflate(1.0, 0.5, 1.0),
                    e -> e != v && e.isAlive())) {
                if (e instanceof VultureEntity o ? o.onItsFeet() && o.doing() != VultureEntity.THREATEN && o.doing() != VultureEntity.THREATEN_IN
                        : e.getBbHeight() < 0.9F && e.getBbHeight() > 0.25F) {
                    rival = e;
                    break;
                }
            }
            if (rival == null) {
                return false;
            }
            v.getNavigation().stop();
            v.setDoing(VultureEntity.THREATEN_IN);
            threatFor = 40 + v.getRandom().nextInt(30);
            nextSquabble = v.tickCount + 300 + v.getRandom().nextInt(300);
            if (rival instanceof VultureEntity o) {
                o.yieldTo = v;
                o.yieldUntil = o.tickCount + 100;
            }
            return true;
        }

        private void threaten(byte d) {
            if (rival != null) {
                v.faceTo(rival.getX(), rival.getZ());
            }
            if (d == VultureEntity.THREATEN) {
                if (v.clipTick() % 40 == 12) {
                    v.hiss();
                }
                if (v.doingFor() >= threatFor) {
                    v.setDoing(VultureEntity.THREATEN_OUT);
                }
            }
        }

        /** The middle of the carcass's drawn body (a buffalo's is drawn ahead of its box). */
        private Vec3 middle() {
            double ahead = carcass.kind() == RemainsEntity.Kind.BUFFALO ? 0.6 * carcass.size() : 0.0, r = Math.toRadians(carcass.getYRot());
            return carcass.position().add(-Math.sin(r) * ahead, 0.0, Math.cos(r) * ahead);
        }

        /** Where it stands to eat: at the body's edge on its own side, the body taken as an oval lying along its heading. */
        private Vec3 stand() {
            double along = carcass.bodyReach(), across = along * 0.5;
            Vec3 middle = middle(), rel = v.position().subtract(middle);
            double r = Math.toRadians(carcass.getYRot()), f = -rel.x * Math.sin(r) + rel.z * Math.cos(r), s = rel.x * Math.cos(r) + rel.z * Math.sin(r);
            double d = Math.hypot(f, s);
            if (d < 0.05) {
                return middle.add(Math.cos(r) * (across + BEAK), 0.0, Math.sin(r) * (across + BEAK));
            }
            double edge = d / Math.hypot(f / along, s / across) + BEAK;
            return new Vec3(middle.x + rel.x / d * edge, carcass.getY(), middle.z + rel.z / d * edge);
        }
    }

    /**
     * Sitting: through the night, and in the rain; in the morning it spreads its wings to the sun every several seconds,
     * till its own time to go up; by day it rests a minute or so (a full one twice as long), or till its flock has a carcass
     * and it wants food. A starving one that has come down beside a hunter's meal waits there till the hunter is gone.
     */
    static final class SitGoal extends Goal {
        private final VultureEntity v;

        SitGoal(VultureEntity v) {
            this.v = v;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return v.onItsFeet();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (!v.onItsFeet()) {
                return;
            }
            if (v.isInWater()) {
                v.up(null);
                return;
            }
            byte d = v.doing();
            if (d == VultureEntity.BASK || !v.getNavigation().isDone()) {
                return;                                      // (its wings folded first; or walking out from under a roof)
            }
            v.setDoing(VultureEntity.PERCH);
            if (v.roosting() || v.level().isRainingAt(v.blockPosition().above())) {
                return;
            }
            if (v.morning()) {
                if (v.doingFor() > 100 + Mth.abs(v.getId() * 31) % 120 && v.level().canSeeSky(v.blockPosition().above())) {
                    v.setDoing(VultureEntity.BASK);
                }
                return;
            }
            RemainsEntity r = v.flight.carcass();
            if (r != null && v.starving() && v.tickCount >= v.waryUntil && FeedGoal.walksTo(v, r)) {
                v.faceTo(r.getX(), r.getZ());
                v.spellUntil = v.tickCount + 100;            // (its own meal begins as soon as nobody keeps it: FeedGoal)
                return;
            }
            boolean called = r != null && v.wantsFood() && v.tickCount >= v.waryUntil && v.doingFor() > 60 && !FeedGoal.walksTo(v, r);
            if (called || v.tickCount >= v.spellUntil) {
                v.up(null);
                v.spellUntil = v.tickCount + 120 + v.getRandom().nextInt(120);   // (still down, under a roof: a rest before the next try, R21-47)
            }
        }
    }
}
