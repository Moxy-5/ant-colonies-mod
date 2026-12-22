package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

import com.antcolonies.animal.LifeStage;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.SavannaMod;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The rams (the impala's step 3, 2026-12-06, {@code docs/plans/impala-game.md}, "Step 3, the rams"; every number my pick,
 * fun first, inspired by the real impala, whose herd rams keep their ewes together and see off the bachelors that hang
 * round the edge of their ground, and whose young rams spar in play).
 * <ul>
 * <li><b>The herd ram</b> ({@link #herdRam}): a breeding herd's grown ram who has been grown longest (his sons are always
 * younger). By day he herds a ewe straying more than {@link #STRAY} blocks from the lead ewe (round to her far side, a
 * prod of his horns, no hurt; she trots back to her spot), and sees off a grown ram not of his herd within
 * {@link #RIVAL_REACH} of him or his ewes, and his own grown sons: a smaller one trots off, one as big or bigger stands and
 * they spar ({@code impala_spar_lose_n}, the rival always losing and galloping off). A son seen off sets up alone
 * {@link #SON_NEAR} to {@link #SON_FAR} blocks away. A breeding herd with no grown ram calls the biggest ram of the nearest
 * bachelor herd within {@link #CALL_REACH} ({@link #callRam}).</li>
 * <li><b>The bachelors</b>: once a day in the afternoon a bachelor herd grazes over to the nearest breeding herd within
 * {@link #VISIT_REACH} ({@link #visitSpot}): homes lie about 160 blocks apart and a herd keeps within 48 of its own, so
 * without the visit the two would hardly ever meet. Two rams of one herd (a bachelor herd's, or a breeding herd's young
 * rams) grazing within {@link #PLAY_NEAR} of each other after the midday rest spar in play once that afternoon.</li>
 * <li>Every spar is a duet ({@link Spar}): both walk to their spots and the duet plays them; the clash and each shove are
 * a goat's ram knock (Minecraft's own sound).</li>
 * </ul>
 * Left for the rut (with the seasons): a bachelor beating the herd ram and taking his herd, the roar, the proud posture.
 */
final class ImpalaRams {
    private ImpalaRams() {
    }

    /** A ewe this far from the lead ewe is herded back, at most one every {@link #HERD_EVERY} ticks (30 s). */
    static final double STRAY = 12.0;
    static final int HERD_EVERY = 600;
    /** A ram not of his herd this near him or one of his ewes is seen off: walked at, trotted at from {@link #TROT_FROM}. */
    static final double RIVAL_REACH = 16.0, TROT_FROM = 8.0;
    /** Near enough to settle it (blocks): it gives way or stands to spar. */
    static final double FACE_OFF = 5.0;
    /** One seen off goes this far (blocks), looks back this long (ticks), and keeps away the rest of the day. */
    static final double OFF_FAR = 24.0;
    static final int LOOK_BACK = 50;
    /** A son seen off sets up alone this far from his herd's home (blocks; the herd's own mates count within 64). */
    static final double SON_NEAR = 64.0, SON_FAR = 96.0;
    /** A breeding herd with no grown ram calls one from a bachelor herd this near (blocks). */
    static final double CALL_REACH = 160.0;
    /** A bachelor herd visits the nearest breeding herd this near (blocks), from 15:00, and stops this far from its nearest ewe. */
    static final double VISIT_REACH = 200.0, VISIT_SHORT = 14.0;
    static final long VISIT_FROM = 9000L;
    /** Two rams this near each other spar in play (blocks). */
    static final double PLAY_NEAR = 3.0;
    /** How often a herd ram looks round for a straying ewe or a rival, and a ram for a playmate (ticks). */
    static final int SCAN_EVERY = 10, PLAY_EVERY = 40;
    /** The longest the two walk to their spars' spots (ticks). */
    static final int GATHER_MOST = 120;

    static void register(ImpalaEntity i, GoalSelector goals) {
        goals.addGoal(2, new SparGoal(i));
        goals.addGoal(2, new GiveWayGoal(i));
        goals.addGoal(2, new HerdedGoal(i));
        goals.addGoal(3, new RamGoal(i));
        goals.addGoal(6, new PlaySparGoal(i));
    }

    // --- who is who -------------------------------------------------------------------------------------------------

    static boolean ram(ImpalaEntity i) {
        return i.life().isMale() && !i.fawn();
    }

    static boolean grownRam(ImpalaEntity i) {
        return i.life().isMale() && i.grownUp();
    }

    static boolean grownEwe(ImpalaEntity i) {
        return !i.life().isMale() && i.grownUp();
    }

    /** Whether its herd (it and its mates) has a grown ewe: a breeding herd. */
    static boolean breeding(ImpalaEntity i) {
        if (grownEwe(i)) {
            return true;
        }
        for (ImpalaEntity m : i.herd()) {
            if (grownEwe(m)) {
                return true;
            }
        }
        return false;
    }

    /** Whether it is a bachelor: a ram of a herd of rams only (its fawns aside). */
    static boolean bachelor(ImpalaEntity i) {
        if (!ram(i)) {
            return false;
        }
        for (ImpalaEntity m : i.herd()) {
            if (!m.fawn() && !m.life().isMale()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Its breeding herd's ram: the biggest grown ram (ties by id; a herd holder is a prime big male, and an age stops
     * counting once grown); null in a herd of rams or with none grown.
     */
    @Nullable
    static ImpalaEntity herdRam(ImpalaEntity i) {
        if (!breeding(i)) {
            return null;
        }
        ImpalaEntity best = grownRam(i) ? i : null;
        for (ImpalaEntity m : i.herd()) {
            if (grownRam(m) && (best == null || m.life().ownSize() > best.life().ownSize()
                    || m.life().ownSize() == best.life().ownSize() && m.getUUID().compareTo(best.getUUID()) < 0)) {
                best = m;
            }
        }
        return best;
    }

    static boolean isHerdRam(ImpalaEntity i) {
        return grownRam(i) && herdRam(i) == i;
    }

    /** What it is among the rams (film recordings): herd_ram, son (a grown ram of a breeding herd not its ram), bachelor, or -. */
    static String role(ImpalaEntity i) {
        if (!ram(i)) {
            return "-";
        }
        if (bachelor(i)) {
            return "bachelor";
        }
        return isHerdRam(i) ? "herd_ram" : grownRam(i) ? "son" : "young";
    }

    /** Drawn size (its model's own size times its own), as the duets measure it. */
    static double drawn(ImpalaEntity i) {
        return i.getScale() * ImpalaEntity.MODEL_SCALE / i.look().share;
    }

    // --- the herd ram -------------------------------------------------------------------------------------------------

    /**
     * The herd ram's day: seeing off a rival (or a grown son), else herding a straying ewe. By day only, never while he
     * runs, watches danger or spars.
     */
    static final class RamGoal extends Goal {
        private static final int CHASE = 0, ROUND = 1, PROD = 2, FOLLOW = 3;
        private final ImpalaEntity i;
        @Nullable
        private ImpalaEntity target;
        private int stage, left, repath;

        RamGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        private boolean able() {
            return i.free() && !i.fleeing() && i.spar == null && i.seenOffBy == null && !i.nightTime() && i.wary == null && isHerdRam(i);
        }

        @Override
        public boolean canUse() {
            if ((i.tickCount + i.getId()) % SCAN_EVERY != 0 || !able()) {
                return false;
            }
            ImpalaEntity r = rival(i);
            if (r != null) {
                target = r;
                stage = CHASE;
                return true;
            }
            ImpalaEntity e = i.tickCount - i.herdedAt >= HERD_EVERY ? stray(i) : null;
            if (e != null) {
                target = e;
                stage = ROUND;
                return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return able() && target != null && target.isAlive() && !target.isRemoved() && left > 0;
        }

        @Override
        public void start() {
            left = stage == CHASE ? 600 : 400;
            repath = 0;
            i.rival = stage == CHASE ? target : null;
            i.herding = stage == CHASE ? null : target;
            if (stage == CHASE) {
                SavannaMod.LOGGER.info("[impala] herd ram {} goes to see off {} {} ({} blocks)", i.getId(), role(target), target.getId(),
                        String.format("%.1f", i.distanceTo(target)));
            } else {
                SavannaMod.LOGGER.info("[impala] herd ram {} goes round ewe {} ({} blocks from the lead ewe)", i.getId(), target.getId(),
                        String.format("%.1f", target.distanceTo(target.leader())));
            }
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            i.rival = null;
            i.herding = null;
            target = null;
            if (i.doing() == ImpalaEntity.HORN_BUTT && i.playedOut()) {
                i.setDoing(ImpalaEntity.CALM);
            }
        }

        @Override
        public void tick() {
            left--;
            switch (stage) {
                case CHASE -> chase();
                case ROUND -> round();
                case PROD -> prod();
                default -> follow();
            }
        }

        /** Walks at the rival, trots from {@link #TROT_FROM}; near, it gives way or stands to spar. */
        private void chase() {
            ImpalaEntity r = target;
            boolean mine = i.home != null && i.home.equals(r.home);
            if (r.fleeing() || r.seenOffBy != null && (r.seenOffBy != i || r.offMode != GiveWayGoal.STAND) || r.spar != null
                    || r.keepAwayDay == i.day() && !mine) {
                left = 0;                                    // (it goes already, is busy, or was seen off)
                return;
            }
            double d = i.distanceTo(r);
            if (d > 40.0) {
                left = 0;
                return;
            }
            if (!i.onFeet()) {
                return;
            }
            boolean bigger = drawn(r) >= drawn(i) - 0.005;
            if (d <= TROT_FROM && r.seenOffBy == null) {
                r.seenOffBy = i;                             // it notices him coming: a smaller one goes, a bigger one stands
                r.offMode = bigger ? GiveWayGoal.STAND : GiveWayGoal.TROT;
                r.offSince = r.tickCount;
                SavannaMod.LOGGER.info("[impala] {} {} {} the herd ram {}", role(r), r.getId(), bigger ? "stands up to" : "gives way to", i.getId());
            }
            if (d <= FACE_OFF && bigger && r.offMode == GiveWayGoal.STAND) {
                i.getNavigation().stop();
                if (!Spar.fight(i, r)) {
                    // no flat open ground for it here: a horn toss at him, and he goes
                    i.setDoing(ImpalaEntity.HORN_BUTT);
                    r.offMode = GiveWayGoal.TROT;
                    r.offSince = r.tickCount;
                }
                left = 0;
                return;
            }
            if (--repath <= 0) {
                repath = 10;
                i.getNavigation().moveTo(r, i.speedFor(d > TROT_FROM ? ImpalaEntity.WALK_PACE : ImpalaEntity.TROT_PACE));
            }
            i.getLookControl().setLookAt(r, 30.0F, 30.0F);
        }

        /** Round to the stray's far side from the lead ewe. */
        private void round() {
            ImpalaEntity e = target;
            ImpalaEntity lead = e.leader();
            if (!e.free() || e.fleeing() || e.herdedUntil >= e.tickCount || e.distanceTo(lead) < STRAY * 0.5) {
                left = 0;                                    // (on her way back by herself he drives her on till halfway in)
                return;
            }
            if (!i.onFeet()) {
                return;
            }
            Vec3 behind = behind(e, lead);
            if (HomeGroup.flat(behind, i.getX(), i.getZ()) < 1.5) {
                i.getNavigation().stop();
                e.herdedUntil = e.tickCount + 240;           // he is on her far side: she sets off back at a trot
                i.herdedAt = i.tickCount;
                SavannaMod.LOGGER.info("[impala] herd ram {} herds ewe {} back ({} blocks from the lead ewe)", i.getId(), e.getId(),
                        String.format("%.1f", e.distanceTo(lead)));
                stage = PROD;
                return;
            }
            if (--repath <= 0) {
                repath = 10;
                Vec3 to = roundBy(i, e, lead, behind);
                i.getNavigation().moveTo(to.x, to.y, to.z, i.speedFor(ImpalaEntity.TROT_PACE));
            }
        }

        /** On her near side with her in his way: first abreast of her, 3 blocks out on his side (he goes round her, not through). */
        private static Vec3 roundBy(ImpalaEntity i, ImpalaEntity e, ImpalaEntity lead, Vec3 behind) {
            Vec3 away = new Vec3(e.getX() - lead.getX(), 0.0, e.getZ() - lead.getZ());
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            Vec3 perp = new Vec3(-away.z, 0.0, away.x);
            double dx = i.getX() - e.getX(), dz = i.getZ() - e.getZ();
            double along = dx * away.x + dz * away.z, lateral = dx * perp.x + dz * perp.z;
            if (along > 1.0 || Math.abs(lateral) >= 2.5) {
                return behind;
            }
            double side = lateral < 0.0 ? -3.0 : 3.0;
            return new Vec3(e.getX() + perp.x * side + away.x, e.getY(), e.getZ() + perp.z * side + away.z);
        }

        /** A horn toss after her rump as she goes (no hurt; the toss sends her nowhere: she is on her way already). */
        private void prod() {
            ImpalaEntity e = target;
            if (i.doing() != ImpalaEntity.HORN_BUTT && i.distanceTo(e) > 5.0) {
                stage = FOLLOW;                              // (she is off already: no toss, he follows)
                return;
            }
            ImpalaGoals.face(i, e.position());
            if (i.doing() != ImpalaEntity.HORN_BUTT) {
                float to = (float) (Mth.atan2(e.getZ() - i.getZ(), e.getX() - i.getX()) * Mth.RAD_TO_DEG) - 90.0F;
                if (Math.abs(Mth.wrapDegrees(to - i.getYRot())) < 30.0F && i.standStill()) {
                    i.setDoing(ImpalaEntity.HORN_BUTT);
                }
                return;
            }
            if (i.playedOut()) {
                i.setDoing(ImpalaEntity.CALM);
                stage = FOLLOW;
                left = Math.min(left, 200);
            }
        }

        /** Follows her in at a trot, a few blocks behind, till she is back. */
        private void follow() {
            ImpalaEntity e = target;
            ImpalaEntity lead = e.leader();
            if (e.herdedUntil < e.tickCount || e.distanceTo(lead) < STRAY * 0.5) {
                left = 0;
                return;
            }
            if (!i.onFeet()) {
                return;
            }
            if (--repath <= 0) {
                repath = 10;
                if (i.distanceTo(e) > 3.5) {
                    i.getNavigation().moveTo(e, i.speedFor(ImpalaEntity.TROT_PACE));
                } else {
                    i.getNavigation().stop();
                }
            }
        }
    }

    /** A rival to see off: a grown ram not of his herd (or a grown son of it) within reach of him or his ewes, not kept away today. */
    @Nullable
    static ImpalaEntity rival(ImpalaEntity ram) {
        List<ImpalaEntity> ewes = new ArrayList<>();
        for (ImpalaEntity m : ram.herd()) {
            if (grownEwe(m) && !m.fleeing()) {
                ewes.add(m);
            }
        }
        long today = ram.day();
        ImpalaEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ImpalaEntity o : ram.level().getEntitiesOfClass(ImpalaEntity.class, ram.getBoundingBox().inflate(RIVAL_REACH + 24.0, 12.0, RIVAL_REACH + 24.0),
                o -> o != ram && o.isAlive() && grownRam(o) && !o.fleeing() && o.spar == null && o.free())) {
            boolean mine = ram.home != null && ram.home.equals(o.home);
            if (o.keepAwayDay == today && !mine || o.seenOffBy != null) {   // (kept away today, or going already)
                continue;
            }
            double d = ram.distanceTo(o);
            for (ImpalaEntity e : ewes) {
                d = Math.min(d, e.distanceTo(o));
            }
            if (d <= RIVAL_REACH && d < bestD) {
                bestD = d;
                best = o;
            }
        }
        return best;
    }

    /** A ewe of his herd straying (farthest first), not by a hidden fawn, at the water, lying, running or herded already. */
    @Nullable
    static ImpalaEntity stray(ImpalaEntity ram) {
        ImpalaEntity best = null;
        double far = 0.0;
        for (ImpalaEntity e : ram.herd()) {
            if (!grownEwe(e)) {
                continue;
            }
            ImpalaEntity lead = e.leader();
            if (strays(e, lead)) {
                double d = e.distanceTo(lead);
                if (d > far) {
                    far = d;
                    best = e;
                }
            }
        }
        return best;
    }

    /**
     * Whether a grown ewe far from her spot walks back rather than trotting: she does in a herd with a ram (my pick: a
     * ewe drifts back at her leisure; his prod is what sends her trotting, {@link HerdedGoal}).
     */
    static boolean walksBack(ImpalaEntity e) {
        return grownEwe(e) && e.herdedUntil < e.tickCount && herdRam(e) != null;
    }

    /** Whether she strays from the lead ewe and may be herded. */
    static boolean strays(ImpalaEntity e, ImpalaEntity lead) {
        long t = e.dayTime();
        return lead != e && e.isAlive() && e.free() && !e.fleeing() && !e.atWater && e.hiddenFawn() == null && !e.nursing()
                && e.herdedUntil < e.tickCount && !(t >= ImpalaEntity.DRINK_FROM && t < ImpalaEntity.SHADE_FROM)
                && e.doing() != ImpalaEntity.REST && e.doing() != ImpalaEntity.REST_DOWN && e.distanceTo(lead) > STRAY;
    }

    /** The spot 2.5 blocks past her on the side away from the lead ewe. */
    static Vec3 behind(ImpalaEntity e, ImpalaEntity lead) {
        Vec3 away = new Vec3(e.getX() - lead.getX(), 0.0, e.getZ() - lead.getZ());
        away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        return new Vec3(e.getX() + away.x * 2.5, e.getY(), e.getZ() + away.z * 2.5);
    }

    /** A ewe herded: she trots back to her spot round the lead ewe. */
    static final class HerdedGoal extends Goal {
        private final ImpalaEntity i;
        private int repath;

        HerdedGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return i.free() && !i.fleeing() && i.herdedUntil > i.tickCount;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            i.herdedUntil = -1;
        }

        @Override
        public void tick() {
            ImpalaEntity lead = i.leader();
            int r = i.place();
            Vec3 spot = lead.position().add(HomeGroup.offset(r, ImpalaGoals.GRAZE_APART * Math.sqrt(r)));
            if (HomeGroup.flat(spot, i.getX(), i.getZ()) < 3.0 || lead == i) {
                i.herdedUntil = -1;                          // back
                return;
            }
            if (!i.onFeet()) {
                return;
            }
            if (--repath <= 0) {
                repath = 10;
                i.getNavigation().moveTo(spot.x, spot.y, spot.z, i.speedFor(ImpalaEntity.TROT_PACE));
            }
        }
    }

    // --- one seen off -------------------------------------------------------------------------------------------------

    /**
     * A ram seen off by a herd ram: standing up to him (it waits, facing him, for the spar), or going: a trot (a smaller
     * one) or a gallop (after a spar) {@link #OFF_FAR} blocks away from him, then a look back ({@code mood_alert}) and it
     * keeps away the rest of the day. A son of his herd sets up alone ({@link #setUpAlone}).
     */
    static final class GiveWayGoal extends Goal {
        static final byte STAND = 0, TROT = 1, GALLOP = 2;
        private final ImpalaEntity i;
        @Nullable
        private Vec3 to;
        private int lookUntil, repath;

        GiveWayGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return i.free() && !i.fleeing() && i.seenOffBy != null && i.spar == null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            to = null;
            lookUntil = -1;
            repath = 0;
        }

        @Override
        public void stop() {
            i.getNavigation().stop();
            if (i.doing() == ImpalaEntity.MOOD_ALERT) {
                i.setDoing(ImpalaEntity.CALM);
            }
        }

        @Override
        public void tick() {
            ImpalaEntity ram = i.seenOffBy;
            if (ram == null || !ram.isAlive() || ram.isRemoved()) {
                i.seenOffBy = null;
                return;
            }
            if (i.offMode == STAND) {
                i.getNavigation().stop();
                if (i.standStill()) {
                    ImpalaGoals.face(i, ram.position());
                }
                if (i.tickCount - i.offSince > 200 || ram.rival != i) {
                    i.offMode = TROT;                        // he never came on: it goes all the same
                    i.offSince = i.tickCount;
                }
                return;
            }
            if (lookUntil >= 0) {
                i.getNavigation().stop();
                if (i.standStill()) {
                    i.getLookControl().setLookAt(ram, 30.0F, 30.0F);
                    i.want(ImpalaEntity.MOOD_ALERT);
                }
                if (i.tickCount >= lookUntil) {
                    done(i, ram);
                }
                return;
            }
            if (to == null) {
                Vec3 away = new Vec3(i.getX() - ram.getX(), 0.0, i.getZ() - ram.getZ());
                float yaw = away.lengthSqr() < 1.0E-4 ? i.getYRot() : (float) (Mth.atan2(away.z, away.x) * Mth.RAD_TO_DEG) - 90.0F;
                to = ImpalaGoals.clearAhead(i, yaw, OFF_FAR);
            }
            if (!i.onFeet()) {
                return;
            }
            boolean there = HomeGroup.flat(to, i.getX(), i.getZ()) < 2.5;
            if (there || i.tickCount - i.offSince > 300) {
                lookUntil = i.tickCount + LOOK_BACK;
                return;
            }
            if (--repath <= 0) {
                repath = 10;
                i.getNavigation().moveTo(to.x, to.y, to.z, i.speedFor(i.offMode == GALLOP ? ImpalaEntity.GALLOP_PACE : ImpalaEntity.TROT_PACE));
            }
        }

        /** Seen off: it keeps away today; a son of the herd sets up alone. */
        private static void done(ImpalaEntity i, ImpalaEntity ram) {
            i.seenOffBy = null;
            i.keepAwayDay = i.day();
            if (i.home != null && i.home.equals(ram.home)) {
                setUpAlone(i, ram);
            }
        }
    }

    /**
     * A grown son seen off sets up alone, his home {@link #SON_NEAR} to {@link #SON_FAR} blocks from his herd's, the way he
     * went (dry land, first try 80 straight on, then turned 30, 60, 90 degrees either way, nearer and farther); from there
     * he still looks for a bachelor herd to join ({@link ImpalaEntity#leaveForBachelors}).
     */
    static void setUpAlone(ImpalaEntity son, ImpalaEntity ram) {
        BlockPos home = ram.home != null ? ram.home : ram.blockPosition();
        double a = Math.atan2(son.getZ() - (home.getZ() + 0.5), son.getX() - (home.getX() + 0.5));
        Level level = son.level();
        BlockPos pick = null;
        outer:
        for (double far : new double[] {80.0, 72.0, 88.0, SON_NEAR, SON_FAR}) {
            for (int turn : new int[] {0, 30, -30, 60, -60, 90, -90}) {
                double t = a + Math.toRadians(turn);
                int x = Mth.floor(home.getX() + 0.5 + Math.cos(t) * far), z = Mth.floor(home.getZ() + 0.5 + Math.sin(t) * far);
                BlockPos col = new BlockPos(x, son.getBlockY(), z);
                if (!level.hasChunkAt(col)) {
                    if (pick == null) {
                        pick = col;                          // (far land not loaded: the first try, at his own height)
                    }
                    continue;
                }
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
                if (!level.getFluidState(top).is(FluidTags.WATER) && !level.getFluidState(top.below()).is(FluidTags.WATER)) {
                    pick = top;
                    break outer;
                }
            }
        }
        if (pick == null) {
            return;
        }
        SavannaMod.LOGGER.info("[impala] son {} seen off by herd ram {} sets up alone at {} ({} blocks from home)", son.getId(),
                ram.getId(), pick.toShortString(), Math.round(Math.sqrt(pick.distSqr(home))));
        son.setHome(pick);
        son.refreshHerd();
    }

    /**
     * A breeding herd with no grown ram (the lead ewe asks, every few seconds): the biggest grown ram of the nearest bachelor
     * herd within {@link #CALL_REACH} comes over and makes its home his. With none near, it waits (a son grows up and
     * becomes its ram).
     */
    static void callRam(ImpalaEntity i) {
        if (!grownEwe(i) || !i.leads() || i.home == null || herdRam(i) != null) {
            return;
        }
        Map<BlockPos, ImpalaEntity> biggest = new HashMap<>();
        Map<BlockPos, Boolean> rams = new HashMap<>();
        for (ImpalaEntity o : i.level().getEntitiesOfClass(ImpalaEntity.class, i.getBoundingBox().inflate(CALL_REACH, 32.0, CALL_REACH),
                o -> o.isAlive() && o.home != null && !o.home.equals(i.home) && !o.fawn())) {
            rams.merge(o.home, o.life().isMale(), Boolean::logicalAnd);
            if (grownRam(o)) {
                ImpalaEntity b = biggest.get(o.home);
                if (b == null || o.getScale() > b.getScale() || o.getScale() == b.getScale() && o.getUUID().compareTo(b.getUUID()) < 0) {
                    biggest.put(o.home, o);
                }
            }
        }
        ImpalaEntity pick = null;
        double near = Double.MAX_VALUE;
        for (var e : biggest.entrySet()) {
            double d = HomeGroup.flat(i.position(), e.getKey());
            if (rams.getOrDefault(e.getKey(), false) && d <= CALL_REACH && d < near) {
                near = d;
                pick = e.getValue();
            }
        }
        if (pick != null) {
            SavannaMod.LOGGER.info("[impala] the herd at {} has no ram: bachelor {} from {} takes it ({} blocks)", i.home.toShortString(),
                    pick.getId(), pick.home.toShortString(), Math.round(near));
            pick.setHome(i.home);
            pick.refreshHerd();
        }
    }

    // --- the bachelors ------------------------------------------------------------------------------------------------

    /**
     * Where a bachelor herd's leader grazes toward this afternoon (null: no visit now): from 15:00 to the night, once a day
     * (over once one of its herd is seen off), the nearest grown ewe of another herd within {@link #VISIT_REACH}, stopping
     * {@link #VISIT_SHORT} blocks short of her.
     */
    @Nullable
    static Vec3 visitSpot(ImpalaEntity i) {
        if (i.tickCount - i.visitAt < 40 && i.visitAt <= i.tickCount) {
            return i.visit;                                  // (looked for at most every 2 s: a 200-block look round)
        }
        i.visitAt = i.tickCount;
        i.visit = findVisit(i);
        return i.visit;
    }

    @Nullable
    private static Vec3 findVisit(ImpalaEntity i) {
        long t = i.dayTime();
        if (t < VISIT_FROM || t >= ImpalaEntity.NIGHT_FROM || !bachelor(i) || !i.grownUp() || !i.leads()) {
            return null;
        }
        long today = i.day();
        if (i.keepAwayDay == today) {
            return null;
        }
        for (ImpalaEntity m : i.herd()) {
            if (m.keepAwayDay == today) {
                return null;                                 // one of them was seen off: home now
            }
        }
        ImpalaEntity ewe = null;
        double best = Double.MAX_VALUE;
        for (ImpalaEntity o : i.level().getEntitiesOfClass(ImpalaEntity.class, i.getBoundingBox().inflate(VISIT_REACH, 32.0, VISIT_REACH),
                o -> o.isAlive() && grownEwe(o) && o.home != null && !o.home.equals(i.home))) {
            double d = i.distanceToSqr(o);
            if (d < best) {
                best = d;
                ewe = o;
            }
        }
        if (ewe == null || Math.sqrt(best) > VISIT_REACH) {
            return null;
        }
        Vec3 back = new Vec3(i.getX() - ewe.getX(), 0.0, i.getZ() - ewe.getZ());
        back = back.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : back.normalize();
        return new Vec3(ewe.getX() + back.x * VISIT_SHORT, ewe.getY(), ewe.getZ() + back.z * VISIT_SHORT);
    }

    /**
     * A visit (or home, from beyond the home range) farther than this (blocks) is travelled at a trot, 16 blocks a leg, with no stop to graze (a bachelor herd
     * grazing its way over at about 0.3 blocks a second would cover some 55 blocks before dusk, and homes lie about 160
     * apart): the leader and its mates, who keep to their spots round it. The last 8 blocks it grazes in, creeping into the
     * herd ram's reach.
     */
    static final double TRAVEL_FAR = 8.0;

    static boolean travelling(ImpalaEntity i) {
        ImpalaEntity lead = i.leader();
        Vec3 v = headFor(lead);
        return v != null && HomeGroup.flat(v, lead.getX(), lead.getZ()) > TRAVEL_FAR;
    }

    /**
     * Where a leader is bound (null: nowhere, it grazes about): this afternoon's visit, else home when it is farther than
     * its home range from it (after a visit the bachelors lie down where dusk finds them and go home the next morning;
     * a herd that ran far does the same).
     */
    @Nullable
    static Vec3 headFor(ImpalaEntity lead) {
        Vec3 v = visitSpot(lead);
        if (v != null) {
            return v;
        }
        if (lead.home != null && HomeGroup.flat(lead.position(), lead.home) > ImpalaGoals.HOME_RANGE) {
            return Vec3.atBottomCenterOf(lead.home);
        }
        return null;
    }

    /** Two rams of one herd grazing near each other after the midday rest spar in play, once each that afternoon. */
    static final class PlaySparGoal extends Goal {
        private final ImpalaEntity i;
        @Nullable
        private ImpalaEntity mate;

        PlaySparGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if ((i.tickCount + i.getId()) % PLAY_EVERY != 0 || !player(i)) {
                return false;
            }
            for (ImpalaEntity m : i.herd()) {
                if (m.getUUID().compareTo(i.getUUID()) > 0 && player(m) && m.distanceTo(i) <= PLAY_NEAR * Math.max(i.getScale(), 1.0F)) {
                    mate = m;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            if (mate != null) {
                Spar.play(i, mate);
            }
            mate = null;
        }
    }

    /** Whether it would spar in play now: a ram (not a herd's ram), free, calm, after the midday rest, not sparred today. */
    static boolean player(ImpalaEntity i) {
        long t = i.dayTime();
        return ram(i) && !isHerdRam(i) && i.free() && !i.fleeing() && i.wary == null && i.spar == null && i.seenOffBy == null
                && i.herdedUntil < i.tickCount && i.sparDay != i.day() && t >= ImpalaEntity.MIDDAY_TO && t < ImpalaEntity.NIGHT_FROM
                && i.onGround() && !i.isInWater() && i.doing() != ImpalaEntity.REST && i.doing() != ImpalaEntity.REST_DOWN
                && i.rider().play() == null;
    }

    // --- a spar -------------------------------------------------------------------------------------------------------

    /**
     * Two rams sparring (both hold it): each walks to its first spot on the duet's stage and turns to its first heading,
     * then the duet plays them both. A fight's rival (B) gallops off after it; a play spar ends with both standing. Over
     * if either runs, is hurt or the two are pulled apart.
     */
    static final class Spar {
        private static final int GATHER = 0, PLAY = 1;
        final ImpalaEntity a, b;
        final Duets.Duet duet;
        final Duets.Stage stage;
        final boolean fight;
        private int phase = GATHER, left = GATHER_MOST;
        private long start;

        private Spar(ImpalaEntity a, ImpalaEntity b, Duets.Duet duet, Duets.Stage stage, boolean fight) {
            this.a = a;
            this.b = b;
            this.duet = duet;
            this.stage = stage;
            this.fight = fight;
        }

        /**
         * The herd ram (A) and a rival as big or bigger (B): a spar he wins, longer the bigger the rival (1 push within
         * 0.02 of his size, 2 within 0.05, else 3). Whether it started (false: the ground does not fit it here).
         */
        static boolean fight(ImpalaEntity ram, ImpalaEntity rival) {
            double more = drawn(rival) / drawn(ram) - 1.0;   // (how much bigger, a share)
            int pushes = more < 0.02 ? 1 : more < 0.05 ? 2 : 3;
            return begin(ram, rival, "impala_spar_lose_" + pushes, true);
        }

        /** Two rams at play: 2 pushes for two grown rams, 1 for the young. */
        static boolean play(ImpalaEntity a, ImpalaEntity b) {
            int pushes = a.grownUp() && b.grownUp() ? 2 : 1;
            boolean on = begin(a, b, "impala_spar_" + pushes, false);
            if (on) {
                a.sparDay = a.day();
                b.sparDay = b.day();
            }
            return on;
        }

        private static boolean begin(ImpalaEntity a, ImpalaEntity b, String name, boolean fight) {
            for (String tag : a.getTags()) {
                if (tag.startsWith("spar.duet.")) {
                    name = tag.substring("spar.duet.".length());   // (films and tests)
                }
            }
            Duets.Duet d = ImpalaEntity.DUETS.duet(name);
            double sa = drawn(a), sb = drawn(b);
            if (d == null || !d.fitsSizes(sa, sb)) {
                return false;
            }
            Duets.Stage st = Duets.Stage.between(d, a.position(), b.position(), d.stageSize(sa, sb));
            if (!Duets.fits(d, st, a, b)) {
                SavannaMod.LOGGER.info("[impala] no room for {} between {} and {}", name, a.getId(), b.getId());
                return false;
            }
            Spar s = new Spar(a, b, d, st, fight);
            a.spar = s;
            b.spar = s;
            a.getNavigation().stop();
            b.getNavigation().stop();
            SavannaMod.LOGGER.info("[impala] {} {} and {} {} spar: {}", role(a), a.getId(), role(b), b.getId(), name);
            return true;
        }

        boolean on() {
            for (ImpalaEntity o : new ImpalaEntity[] {a, b}) {
                if (!o.isAlive() || o.isRemoved() || o.spar != this || o.fleeing() || !o.free()) {
                    return false;
                }
            }
            return a.distanceToSqr(b) < 12.0 * 12.0;
        }

        void tick() {
            if (!on()) {
                end(false);
                return;
            }
            left--;
            if (phase == GATHER) {
                boolean ra = gather(a, false), rb = gather(b, true);
                if (ra && rb) {
                    Duets.begin(duet, stage, a, b);
                    start = a.level().getGameTime();
                    phase = PLAY;
                    left = duet.length() + 20;
                } else if (left <= 0) {
                    end(false);
                }
                return;
            }
            if (a.duet().on() || b.duet().on()) {
                if (left <= 0) {
                    end(false);
                }
                return;
            }
            end(a.level().getGameTime() - start > duet.length());
        }

        /** Walks straight to its first spot and turns to its first heading; true once there (near enough to be eased on). */
        private boolean gather(ImpalaEntity o, boolean asB) {
            if (!o.onFeet()) {
                return false;
            }
            Vec3 at = stage.spot(duet, asB);
            double dx = at.x - o.getX(), dz = at.z - o.getZ(), near = Duets.READY * stage.size();
            if (dx * dx + dz * dz > near * near) {
                o.getNavigation().stop();
                o.getMoveControl().setWantedPosition(at.x, o.getY(), at.z, o.speedFor(ImpalaEntity.WALK_PACE));
                return false;
            }
            o.getNavigation().stop();
            o.setDeltaMovement(o.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            float yaw = Mth.approachDegrees(o.getYRot(), stage.firstFacing(duet, asB), 20.0F);
            o.setYRot(yaw);
            o.yBodyRot = yaw;
            o.yHeadRot = yaw;
            return stage.ready(duet, asB, o);
        }

        /** Over: both free again; a fight's rival goes (galloping after a whole spar, else trotting). */
        void end(boolean played) {
            a.duet().cut();
            b.duet().cut();
            if (a.spar == this) {
                a.spar = null;
            }
            if (b.spar == this) {
                b.spar = null;
            }
            if (fight && b.isAlive() && !b.fleeing()) {
                b.seenOffBy = a;
                b.offMode = played ? GiveWayGoal.GALLOP : GiveWayGoal.TROT;
                b.offSince = b.tickCount;
            }
            SavannaMod.LOGGER.info("[impala] spar {} of {} and {} {}", duet.name(), a.getId(), b.getId(), played ? "played out" : "cut short");
        }
    }

    /** Its spar is over (it runs): the spar ends for both. */
    static void endSpar(ImpalaEntity i) {
        if (i.spar != null) {
            i.spar.end(false);
        }
    }

    /** A spar's beats (the server, A's half, so each is heard once): the clash and each shove, a goat's ram knock. */
    static void beat(ImpalaEntity i) {
        Duets.Beat beat = i.duet().beat();
        Duets.Show show = i.duet().show();
        if (beat == null || show == null || show.asB()) {
            return;
        }
        if (beat.name().equals("clash")) {
            i.playSound(SoundEvents.GOAT_RAM_IMPACT, 1.0F, 1.05F);
        } else if (beat.name().equals("shove")) {
            i.playSound(SoundEvents.GOAT_RAM_IMPACT, 0.45F, 1.25F);
        }
    }

    /** A spar between two rams (both hold it), for the goal that keeps them in it. */
    static final class SparGoal extends Goal {
        private final ImpalaEntity i;

        SparGoal(ImpalaEntity i) {
            this.i = i;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return i.spar != null;
        }

        @Override
        public boolean canContinueToUse() {
            return i.spar != null;
        }

        @Override
        public void start() {
            i.getNavigation().stop();
        }

        @Override
        public void tick() {
            Spar s = i.spar;
            if (s != null && s.a == i) {
                s.tick();
            }
        }
    }
}
