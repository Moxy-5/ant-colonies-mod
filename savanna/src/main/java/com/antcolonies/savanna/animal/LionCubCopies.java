package com.antcolonies.savanna.animal;

import javax.annotation.Nullable;

import com.antcolonies.entity.body.Duets;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The cub that copies her (2026-12-24, the user: "that is so cute"; the film first, {@code tools/lion_cub_copies_duet.py}):
 * while the family watches a mate hunt ({@code LionHunt.watchHunt}), now and then a cub walks over to a lioness lying there and
 * sits down by her left paw. When the hunter creeps in her crouch, so does the cub; the paw comes down on its back.
 *
 * <p>Dice choose the hunts and the cub ({@link #CHANCE}), the hunter's own crouch the moment. All of it ends at once when she
 * springs, nobody hunts any more, or either of the two does something else.
 */
final class LionCubCopies {
    static final String SCENE = "cub_copies_her";
    /** One cub's chance at each hunt it watches (three cubs: about every second hunt; my pick), and how long it has watched by then (ticks). */
    private static final float CHANCE = 0.2F;
    private static final int WATCHED = 60, WATCHED_MORE = 140;
    /** It goes to a lioness this near (blocks), and has this long till the hunter crouches (ticks). */
    private static final double NEAR = 14.0;
    private static final int WAITS = 1200;
    /** The hunter is this near where the lioness looks (degrees): the scene looks straight ahead. */
    private static final float AHEAD = 50.0F;
    /** Others of the pride lie this far from the cub's place or farther (blocks). */
    private static final double ROOM = 1.4;
    /** Round her, when its straight way goes over her: before her or behind her (px on the stage). */
    private static final double[][] ROUND = {{0.0, -62.0}, {4.0, 62.0}};
    /** One whose hunt no longer runs this for so many ticks is out of it. */
    private static final int GONE = 5;

    private final LionEntity cub, she;
    private final Duets.Duet scene;
    private final Duets.Stage stage;
    @Nullable
    private Vec3 round;
    private int left = WAITS;
    private long cubAt, sheAt;
    private boolean playing;

    private LionCubCopies(LionEntity cub, LionEntity she, Duets.Duet scene, Duets.Stage stage, @Nullable Vec3 round) {
        this.cub = cub;
        this.she = she;
        this.scene = scene;
        this.stage = stage;
        this.round = round;
        cubAt = sheAt = cub.level().getGameTime();
        cub.copies = this;
        she.copies = this;
    }

    /** When a cub that begins to watch a hunt will go and copy her (its own ticks), or never. */
    static int when(LionEntity l) {
        if (!l.isCub() || !l.getTags().contains("play.copies") && l.getRandom().nextFloat() >= CHANCE) {
            return Integer.MAX_VALUE;
        }
        return l.tickCount + WATCHED + l.getRandom().nextInt(WATCHED_MORE);
    }

    /** The cub goes to a lioness that watches the same hunt, where the scene has room; whether there is one. */
    static boolean begin(LionEntity cub, LionEntity hunter) {
        Duets.Duet d = LionEntity.CUB_DUETS.duet(SCENE);
        if (d == null || cub.copies != null || cub.duet().on()) {
            return false;
        }
        for (LionEntity m : cub.mates()) {
            if (m.form() != LionEntity.Form.LIONESS || m.copies != null || m.duet().on() || m.watched() != hunter || m.doing() != LionEntity.REST
                    || m.distanceTo(cub) > NEAR || !d.fitsSizes(cub.getScale(), m.getScale()) || !ahead(m, hunter)) {
                continue;
            }
            Duets.Stage st = Duets.Stage.onB(d, m.position(), m.yBodyRot, d.stageSize(cub.getScale(), m.getScale()));
            Vec3 to = st.spot(d, false);
            double clear = 0.5 * (cub.getBbWidth() + m.getBbWidth()) + LionGoals.CubDuet.PASS_CLEAR;
            Vec3 round = null;
            if (LionGoals.CubDuet.passesNear(cub.position(), to, m.position(), clear)) {
                for (double[] r : ROUND) {
                    Vec3 at = st.at(r[0], r[1]);
                    if (round == null && !LionGoals.CubDuet.passesNear(cub.position(), at, m.position(), clear)
                            && !LionGoals.CubDuet.passesNear(at, to, m.position(), clear)) {
                        round = at;
                    }
                }
                if (round == null) {
                    continue;
                }
            }
            if (Duets.fits(d, st, cub, m, e -> e instanceof LionEntity && HomeGroup.flat(e.position(), to.x, to.z) >= ROOM)) {
                new LionCubCopies(cub, m, d, st, round);
                return true;
            }
        }
        return false;
    }

    private static boolean ahead(LionEntity l, LionEntity hunter) {
        float to = (float) (Mth.atan2(hunter.getZ() - l.getZ(), hunter.getX() - l.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        return Math.abs(Mth.wrapDegrees(to - l.yBodyRot)) <= AHEAD;
    }

    /** One of the two, each tick it watches the hunt: whether this has its legs now. */
    boolean tick(LionEntity l, LionEntity hunter) {
        long time = l.level().getGameTime();
        if (l == she) {
            sheAt = time;
            return true;
        }
        cubAt = time;
        if (playing) {
            if (!cub.duet().on() || !she.duet().on()) {
                end();                                          // played out, or cut: both lie as it left them
            }
            return true;
        }
        if (--left <= 0 || she.doing() != LionEntity.REST || !stage.ready(scene, true, she) || !ahead(she, hunter)) {
            end();
            return false;
        }
        if (cub.doing() == LionEntity.SIT && stage.ready(scene, false, cub)) {
            if (hunter.crouching()) {
                cub.setDoing(LionEntity.REST);                  // (the scene plays over it; it lies there after)
                Duets.begin(scene, stage, cub, she);
                playing = true;
            }
            return true;
        }
        Vec3 at = round != null ? round : stage.spot(scene, false);
        double near = round != null ? 0.6 : Duets.READY * 0.8 * stage.size();
        if (HomeGroup.flat(cub.position(), at.x, at.z) > near) {
            if (cub.upright()) {
                cub.getNavigation().stop();
                cub.getMoveControl().setWantedPosition(at.x, cub.getY(), at.z, LionEntity.WALK);
            }
            return true;
        }
        if (round != null) {
            round = null;
            return true;
        }
        cub.getMoveControl().setWantedPosition(cub.getX(), cub.getY(), cub.getZ(), 0.0);
        if (cub.faceYaw(stage.firstFacing(scene, false), LionEntity.MAX_TURN) && stage.ready(scene, false, cub)) {
            cub.toward(LionEntity.SIT);
        }
        return true;
    }

    /** Whether both still watch, called by either's own tick: one hurt, scared off, called away or gone leaves the other free. */
    void check() {
        long time = cub.level().getGameTime();
        if (!cub.isAlive() || !she.isAlive() || cub.isRemoved() || she.isRemoved() || time - cubAt > GONE || time - sheAt > GONE) {
            end();
        }
    }

    void end() {
        for (LionEntity l : new LionEntity[] {cub, she}) {
            if (l.copies == this) {
                l.copies = null;
                l.duet().cut();
                l.getNavigation().stop();
            }
        }
    }

    @Override
    public String toString() {
        return playing ? "copies her at " + cub.duet().clipTick() : "goes to copy her";
    }
}
