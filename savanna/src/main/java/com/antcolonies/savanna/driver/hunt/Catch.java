package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.animal.FieldCricketEntity;
import com.antcolonies.savanna.driver.life.DriverRaid;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * One cricket the driver ants are catching (docs/plans/driver-ants-behaviour.md, step 2): the alarm smell of those who bite
 * it, who comes, and who has it by which leg. One small ant is thrown off again and again; when enough weight hangs on it, it can
 * no longer hop, only struggle, and after a while it is dead. Kept only while it lasts, never saved: after a load they find it anew.
 * Every number is my pick.
 */
public final class Catch {
    /** The alarm smell reaches so far (blocks) and is gone so long after the last bite (ticks). */
    static final double SMELLS = 10.0;
    static final int SMELL_LASTS = 200;
    /** So many run to one cricket: one for each leg, and two who find no leg left. */
    static final int COME = 8;
    /** So much weight holds it down (a small one is 1, a medium 2, a soldier 4); with less it tears loose. */
    static final int HOLDS = 5;
    /** With too few on it, it tears loose after so long, and after so much longer each time, as it tires (ticks). */
    private static final int TEARS_AFTER = 30, TIRES = 15;
    /** Held down, it is dead after so long (ticks). */
    private static final int DIES_AFTER = 200;
    private static final List<Catch> ALL = new ArrayList<>();

    final FieldCricketEntity cricket;
    private final PreyBug bug = PreyBug.FIELD_CRICKET;
    private final DriverAntEntity[] at = new DriverAntEntity[bug.legs.size()];
    /** Whether she bites at it or has it, and whether her jaws have closed on it. */
    private final boolean[] holds = new boolean[at.length], closed = new boolean[at.length];
    private final Set<DriverAntEntity> comers = new HashSet<>();
    private Vec3 smell;
    private long smellAt, ticked;
    private int heldFor, looseFor, tears;
    /** Whose it is: the colony of the ant that found it; null: plain ants'. */
    @Nullable
    private final UUID colony;
    /** What it is since it died: from now on that is what they hold. */
    @Nullable
    private BugInPieces body;

    private Catch(FieldCricketEntity cricket, @Nullable UUID colony) {
        this.cricket = cricket;
        this.colony = colony;
        smell = cricket.position();
        smellAt = cricket.level().getGameTime();
    }

    /** The catch of this cricket: a new one if nobody has found it yet. Null: it is another colony's, or hers has caught enough for now. */
    @Nullable
    static Catch of(FieldCricketEntity cricket, DriverAntEntity ant) {
        for (Catch one : ALL) {
            if (one.cricket == cricket) {
                return one.isHers(ant) ? one : null;
            }
        }
        DriverRaid raid = DriverRaid.of(ant.getColony()).orElse(null);
        if (raid != null && !raid.mayCatch((int) ALL.stream().filter(one -> one.isHers(ant) && !one.over()).count())) {
            return null;
        }
        Catch one = new Catch(cricket, ant.getColonyId());
        ALL.add(one);
        return one;
    }

    private boolean isHers(DriverAntEntity ant) {
        return Objects.equals(colony, ant.getColonyId());
    }

    /** The nearest one whose alarm she smells and where another is wanted. */
    @Nullable
    static Catch smelt(DriverAntEntity ant) {
        ALL.removeIf(one -> one.over() && !one.caught()); // (one that dies in their jaws is still to be handed over)
        Catch nearest = null;
        double least = SMELLS * SMELLS;
        for (Catch one : ALL) {
            one.forgetTheDead();
            double far = one.smell.distanceToSqr(ant.position());
            if (!one.over() && one.isHers(ant) && one.cricket.level() == ant.level() && one.tears + one.heldFor + one.looseFor > 0 && one.comers.size() < COME && far < least) {
                least = far;
                nearest = one;
            }
        }
        return nearest;
    }

    /** Whether a cricket may be caught: alive, and in nobody's jaws. */
    static boolean fair(FieldCricketEntity cricket) {
        return cricket.isAlive() && !cricket.isRemoved() && !cricket.held() && !cricket.duet().on();
    }

    /** It is dead, gone or another's, or nobody has bitten it for long. */
    boolean over() {
        Level level = cricket.level();
        return !fair(cricket) || level.getGameTime() - smellAt > SMELL_LASTS || level.getServer() == null || !level.getServer().isRunning();
    }

    /** This one has become a body in pieces: whoever has a leg in her jaws has that body's now. */
    static void handOver(LivingEntity dead, BugInPieces body) {
        for (Catch one : ALL) {
            if (one.cricket != dead) {
                continue;
            }
            one.body = body;
            for (int leg = 0; leg < one.at.length; leg++) {
                if (one.at[leg] != null && one.closed[leg] && one.at[leg].isAlive() && !one.at[leg].isRemoved() && one.at[leg].carriesParts()) {
                    body.handOver(leg, one.at[leg]);
                }
            }
        }
    }

    /** Whether she holds on to the body it has become: then it is hers to take a part of ({@link CarryPartGoal}). */
    boolean goesOnWith(DriverAntEntity ant) {
        return body != null && body.takenPart(ant) != null;
    }

    /** It died in their jaws and lies there. */
    boolean caught() {
        return cricket.isDeadOrDying() && cricket.liesCaught() && !cricket.isRemoved();
    }

    Vec3 smell() {
        return smell;
    }

    boolean join(DriverAntEntity ant) {
        forgetTheDead();
        return comers.size() < COME && comers.add(ant);
    }

    private void forgetTheDead() {
        comers.removeIf(one -> !one.isAlive() || one.isRemoved());
    }

    /** The world was closed. */
    public static void clear() {
        ALL.clear();
    }

    void leave(DriverAntEntity ant) {
        comers.remove(ant);
        for (int i = 0; i < at.length; i++) {
            if (at[i] == ant) {
                free(i);
            }
        }
    }

    /** She has given it up: one that nobody is after and nobody has bitten is as if never found. */
    void forsake(DriverAntEntity ant) {
        leave(ant);
        if (comers.isEmpty() && tears + heldFor + looseFor == 0) {
            ALL.remove(this);
        }
    }

    private void free(int leg) {
        at[leg] = null;
        holds[leg] = false;
        closed[leg] = false;
    }

    /** The free leg nearest to her with room for her there, now hers; -1: none. */
    int takeLeg(DriverAntEntity ant) {
        int best = -1;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < at.length; i++) {
            if (at[i] != null && at[i].isAlive() && !at[i].isRemoved()) {
                continue;
            }
            Vec3 stand = stand(i, ant, 0.0);
            double far = stand.distanceToSqr(ant.position());
            if (far < least && ant.level().noCollision(ant, ant.getBoundingBox().move(stand.x - ant.getX(), 0.02, stand.z - ant.getZ()))) {
                least = far;
                best = i;
            }
        }
        if (best >= 0) {
            free(best);
            at[best] = ant;
        }
        return best;
    }

    boolean hasLeg(int leg, DriverAntEntity ant) {
        return leg >= 0 && at[leg] == ant;
    }

    /** She bites at that leg from now on, and it stands still for it. */
    void bite(int leg) {
        holds[leg] = true;
    }

    /** Her jaws have closed on it. */
    void close(int leg) {
        closed[leg] = true;
    }

    /** Where that foot is, pulled out so far (0: as it stands, 1: the leg straight). */
    Vec3 leg(int leg, double pulled) {
        return bug.foot(leg, cricket.position(), cricket.yBodyRot, cricket.getScale(), pulled);
    }

    /** Where she stands with that foot in her jaws, pulled out so far. */
    Vec3 stand(int leg, DriverAntEntity ant, double pulled) {
        return PreyBug.from(leg(leg, pulled), cricket.yBodyRot, bug.legs.get(leg).side() * bug.legs.get(leg).from(), JawReach.jaws(ant), 0.0);
    }

    private int side(int leg) {
        return bug.legs.get(leg).side();
    }

    /** Once a tick, whoever of them asks first. */
    void tick() {
        long now = cricket.level().getGameTime();
        if (now == ticked || over() && !caught()) {
            return;
        }
        ticked = now;
        int weight = 0;
        Vec3 middle = Vec3.ZERO;
        int hold = 0, have = 0;
        DriverAntEntity one = null;
        DriverAntEntity[] pull = new DriverAntEntity[at.length];
        for (int i = 0; i < at.length; i++) {
            if (holds[i] && at[i].isAlive() && !at[i].isRemoved()) {
                hold++;
                if (!closed[i]) {
                    continue;
                }
                one = at[i];
                pull[i] = one;
                have++;
                middle = middle.add(one.position());
                weight += one.strength();
            }
        }
        if (hold == 0) {
            return;
        }
        cricket.pulledBy(pull);
        if (caught()) {
            return;
        }
        cricket.grip(have > 0);
        if (have == 0) {
            return;
        }
        smell = cricket.position();
        smellAt = now;
        if (weight >= HOLDS) {
            looseFor = 0;
            if (++heldFor >= DIES_AFTER) {
                cricket.caughtBy(one);
                DriverRaid.of(one.getColony()).ifPresent(raid -> raid.caught((ServerLevel) cricket.level()));
            }
        } else if (++looseFor >= TEARS_AFTER + TIRES * tears) {
            looseFor = 0;
            tears++;
            for (int i = 0; i < at.length; i++) {
                if (holds[i]) {
                    at[i].act(side(i) > 0 ? "flinch_l" : "flinch_r");
                }
                free(i);
            }
            cricket.tearLoose(middle.scale(1.0 / have));
        }
    }

    // --- for the tests ---

    /** How many hold this cricket now. */
    public static int holdersForTests(FieldCricketEntity cricket) {
        int n = 0;
        for (Catch one : ALL) {
            for (int i = 0; one.cricket == cricket && i < one.at.length; i++) {
                n += one.holds[i] ? 1 : 0;
            }
        }
        return n;
    }

    /** How often this cricket tore loose. */
    public static int tearsForTests(FieldCricketEntity cricket) {
        return ALL.stream().filter(one -> one.cricket == cricket).mapToInt(one -> one.tears).sum();
    }
}
