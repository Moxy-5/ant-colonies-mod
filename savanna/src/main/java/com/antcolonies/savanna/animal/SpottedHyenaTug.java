package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.colony.GroundTop;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.registry.SavannaSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The tug of war over a leg bone ({@code docs/plans/hyena-hunting-clips.md}, the duet {@code feed_tug}; every number here my
 * pick). It has one reason: two grown hyenas of nearly one size eat at the same body, and one of them cracks the loose leg
 * bone off it, which happens once a body. That one takes the leg in its jaws, the two go to the nearest flat open ground
 * beside the carcass, and pull. The bigger one (of two as big, the older, or else the one that did not crack it) wins and eats it.
 * <p>
 * No room, no such partner or a lion near: the bone is simply crunched. Both hold the same tug; a fright, a hurt or a rival
 * for either ends it for both, where they stand. The leg is drawn, never an entity ({@code client/SpottedHyenaRenderer}), so
 * nothing is left lying or hanging. Nothing of it is saved: after a load both are free and the bone is gone.
 */
final class SpottedHyenaTug {
    private static final String NAME = "feed_tug";
    /** The other eats this near the body's edge; no grown lion is this near the body; the ring keeps this clear of a player and of those at the body. */
    private static final double PARTNER_NEAR = 3.0, LION_FREE = 20.0, PLAYER_FREE = 3.7, EATERS = 2.0;
    /** How much farther than the nearest it may be they look for ground, and how long they may take to get there (ticks). */
    private static final double FARTHER = 6.0;
    private static final int WALK_MOST = 400;
    /** The clips' sound notes (clip ticks): A's laugh, B's last crunch and its burp; the leg swallowed, a meal of three bites. */
    private static final int LAUGH = 111, CRUNCH = 125, BURP = 159, SWALLOWED = 142, WORTH = 3;

    /** The one that loses, and the one that wins. */
    final SpottedHyenaEntity a, b;
    private final Duets.Duet duet;
    private final Duets.Stage stage;
    private int left = WALK_MOST;
    private long start = -1;

    private SpottedHyenaTug(SpottedHyenaEntity a, SpottedHyenaEntity b, Duets.Duet duet, Duets.Stage stage) {
        this.a = a;
        this.b = b;
        this.duet = duet;
        this.stage = stage;
    }

    /** The leg bone has come off this body in {@code h}'s jaws: whether another wants it too and they go off to pull (false: it is crunched). */
    static boolean over(RemainsEntity r, SpottedHyenaEntity h) {
        Duets.Duet d = SpottedHyenaEntity.DUETS.duet(NAME);
        SpottedHyenaEntity o = d == null || !may(h) ? null : partner(d, r, h);
        if (o == null || !h.level().getEntitiesOfClass(LionEntity.class, r.getBoundingBox().inflate(LION_FREE, 8.0, LION_FREE),
                l -> l.isAlive() && !l.isCub()).isEmpty()) {
            return false;
        }
        double more = h.getScale() - o.getScale();
        boolean wins = Math.abs(more) > 0.005 ? more > 0 : h.life().age() > o.life().age();
        SpottedHyenaEntity a = wins ? o : h, b = wins ? h : o;
        Duets.Stage st = ground(d, r, a, b);
        if (st == null) {
            SavannaMod.LOGGER.info("[hyena] no flat ground by {} to pull on a leg", r.blockPosition().toShortString());
            return false;
        }
        SpottedHyenaTug tug = new SpottedHyenaTug(a, b, d, st);
        for (SpottedHyenaEntity e : new SpottedHyenaEntity[] {a, b}) {
            e.tug = tug;
            e.getNavigation().stop();
        }
        h.holdLeg(true);
        SavannaMod.LOGGER.info("[hyena] {} and {} want one leg: a tug of war at {}", a.getId(), b.getId(), BlockPos.containing(st.x(), st.y(), st.z()).toShortString());
        return true;
    }

    private static boolean may(SpottedHyenaEntity e) {
        return e.isAlive() && !e.isRemoved() && !e.isCub() && e.free() && e.tug == null && !e.frightened() && e.rival == null && e.foe == null && e.hurtTime == 0;
    }

    /** The nearest other that eats at this body and is of a size to pull with, or null. */
    @Nullable
    private static SpottedHyenaEntity partner(Duets.Duet d, RemainsEntity r, SpottedHyenaEntity h) {
        SpottedHyenaEntity best = null;
        for (SpottedHyenaEntity o : h.clan()) {
            if (may(o) && o.food == r && HomeGroup.flat(SpottedHyenaGoals.FeedGoal.middle(r), o.getX(), o.getZ()) < r.bodyReach() + PARTNER_NEAR
                    && d.fitsSizes(h.getScale(), o.getScale()) && (best == null || h.distanceToSqr(o) < h.distanceToSqr(best))) {
                best = o;
            }
        }
        return best;
    }

    /** The nearest flat open ring beside this body that holds the duet, the two's way to it as they stand to each other, or null. */
    @Nullable
    private static Duets.Stage ground(Duets.Duet d, RemainsEntity r, SpottedHyenaEntity a, SpottedHyenaEntity b) {
        Duets.Stage here = Duets.Stage.between(d, a.position(), b.position(), d.stageSize(a.getScale(), b.getScale()));
        Vec3 body = SpottedHyenaGoals.FeedGoal.middle(r);
        double reach = here.reach(d), nearest = reach + r.bodyReach() + EATERS;
        double toward = Mth.atan2(a.getZ() + b.getZ() - 2.0 * body.z, a.getX() + b.getX() - 2.0 * body.x);
        for (double out = nearest; out <= nearest + FARTHER; out += 1.5) {
            for (int k = 0; k < 16; k++) {
                // on their own side of the body first, then round it by turns
                double way = toward + (k % 2 == 0 ? k / 2 : -(k + 1) / 2) * Math.PI / 8.0;
                double x = body.x + Math.cos(way) * out, z = body.z + Math.sin(way) * out;
                if (!LandReady.at(a.level(), Mth.floor(x), Mth.floor(z))) {
                    continue;
                }
                int y = GroundTop.y(a.level(), Mth.floor(x), Mth.floor(z));
                Duets.Stage st = new Duets.Stage(x, y, z, here.yaw(), here.size());
                if (Math.abs(y - r.getY()) <= 2.5 && clear(st, reach, a) && Duets.fits(d, st, a, b)) {
                    return st;
                }
            }
        }
        return null;
    }

    /** No other body lies in the ring, and no player stands so near it that they would shy off in the middle. */
    private static boolean clear(Duets.Stage st, double reach, SpottedHyenaEntity a) {
        AABB ring = new AABB(st.x() - reach, st.y() - 1.0, st.z() - reach, st.x() + reach, st.y() + 2.0, st.z() + reach);
        if (!a.level().getEntitiesOfClass(RemainsEntity.class, ring).isEmpty()) {
            return false;
        }
        for (Player p : a.level().players()) {
            if (!p.isSpectator() && Math.abs(p.getY() - st.y()) < 6.0 && HomeGroup.flat(p.position(), st.x(), st.z()) < reach + PLAYER_FREE) {
                return false;
            }
        }
        return true;
    }

    /** Once a tick, by A (by B if A is gone). */
    private void tick() {
        for (SpottedHyenaEntity e : new SpottedHyenaEntity[] {a, b}) {
            if (!e.isAlive() || e.isRemoved() || e.tug != this || !e.free() || e.frightened()) {
                end(false);
                return;
            }
        }
        if (start < 0) {
            boolean ra = gather(a, false), rb = gather(b, true);
            if (ra && rb) {
                Duets.begin(duet, stage, a, b);
                start = a.level().getGameTime();
            } else if (--left <= 0) {
                end(false);
            }
        } else if (!a.duet().on() || !b.duet().on()) {       // (played out, or one was cut: the other lets go at once)
            end(a.level().getGameTime() - start > duet.length());
        }
    }

    /** To its first spot, the last of it straight, and turned its first way; true once it stands there. */
    private boolean gather(SpottedHyenaEntity e, boolean asB) {
        if (!e.onFeet()) {
            return false;
        }
        Vec3 at = stage.spot(duet, asB);
        double off = HomeGroup.flat(e.position(), at.x, at.z);
        if (off > 2.5) {
            if (e.getNavigation().isDone() || e.tickCount % 20 == 0) {
                e.getNavigation().moveTo(at.x, at.y, at.z, e.speedFor(SpottedHyenaEntity.TROT_PACE));
            }
            return false;
        }
        e.getNavigation().stop();
        if (off > Duets.READY * stage.size()) {
            e.getMoveControl().setWantedPosition(at.x, at.y, at.z, e.speedFor(SpottedHyenaEntity.WALK_PACE));
            return false;
        }
        e.setDeltaMovement(e.getDeltaMovement().multiply(0.0, 1.0, 0.0));
        float yaw = Mth.approachDegrees(e.getYRot(), stage.firstFacing(duet, asB), SpottedHyenaEntity.FACE_TURN);
        e.setYRot(yaw);
        e.yBodyRot = yaw;
        e.yHeadRot = yaw;
        return e.rider().play() == null && stage.ready(duet, asB, e);
    }

    /** Over, played to its end or not: both are free, and the leg is in nobody's jaws; one not yet swallowed goes to splinters. */
    void end(boolean played) {
        boolean gone = start >= 0 && a.level().getGameTime() - start >= duet.lead() + SWALLOWED;
        if (!gone) {
            SpottedHyenaEntity holder = b.holdsLeg() ? b : a;
            SpottedHyenaGoals.splinters(holder, start < 0 ? holder.position() : new Vec3(stage.x(), stage.y(), stage.z()), 12);
            holder.playSound(SavannaSounds.HYENA_BONE_CRUNCH.get(), 1.0F, holder.getVoicePitch());
        }
        for (SpottedHyenaEntity e : new SpottedHyenaEntity[] {a, b}) {
            e.duet().cut();
            e.holdLeg(false);
            if (e.tug == this) {
                e.tug = null;
            }
        }
        SavannaMod.LOGGER.info("[hyena] the tug of war of {} and {} {}", a.getId(), b.getId(), played ? "played out" : "broke off");
    }

    /** What is heard of it, at the clips' notes, each from the one it comes from; and the winner's mouthful. */
    static void sounds(SpottedHyenaEntity h) {
        Duets.Show show = h.duet().show();
        if (show == null) {
            return;
        }
        int t = h.duet().clipTick();
        Duets.Beat beat = h.duet().beat();
        if (!show.asB()) {
            if (t == LAUGH) {
                h.playSound(SavannaSounds.HYENA_LAUGH.get(), 2.0F, h.getVoicePitch());
            } else if (beat != null && beat.name().equals("heave")) {
                h.playSound(SavannaSounds.HYENA_GROWL.get(), 1.0F, h.getVoicePitch());
            }
        } else if (beat != null && beat.name().equals("yank")) {
            h.playSound(SavannaSounds.HYENA_GROWL.get(), 1.0F, h.getVoicePitch() * 0.9F);
        } else if (t == CRUNCH) {
            h.playSound(SavannaSounds.HYENA_BONE_CRUNCH.get(), 1.0F, h.getVoicePitch());
        } else if (t == SWALLOWED) {
            for (int i = 0; i < WORTH; i++) {
                h.ateABite();
            }
        } else if (t == BURP) {
            h.playSound(SoundEvents.PLAYER_BURP, 0.9F, 0.65F);
        }
    }

    /** Holds it in its tug of war. */
    static final class TugGoal extends SpottedHyenaGoals.HyenaGoal {
        TugGoal(SpottedHyenaEntity h) {
            super(h);
        }

        @Override
        public boolean canUse() {
            return h.tug != null;
        }

        @Override
        public void tick() {
            SpottedHyenaTug t = h.tug;
            if (t != null && (t.a == h || !t.a.isAlive() || t.a.isRemoved())) {
                t.tick();
            }
        }
    }
}
