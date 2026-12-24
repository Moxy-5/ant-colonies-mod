package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.animal.FieldCricketEntity;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
    private static final int TEARS_AFTER = 20, TIRES = 15;
    /** Held down, it is dead after so long (ticks). */
    private static final int DIES_AFTER = 200;
    /** Its legs, front to hind, where they are taken: ahead of its middle and out to the side (blocks), and which way she stands from there (degrees from its nose). */
    private static final double[][] LEGS = {{0.064, 0.030, 30.0}, {0.029, 0.030, 90.0}, {-0.032, 0.030, 150.0}};

    private static final List<Catch> ALL = new ArrayList<>();

    final FieldCricketEntity cricket;
    private final DriverAntEntity[] at = new DriverAntEntity[2 * LEGS.length];
    private final boolean[] holds = new boolean[at.length];
    private final Set<DriverAntEntity> comers = new HashSet<>();
    private Vec3 smell;
    private long smellAt, ticked;
    private int heldFor, looseFor, tears;

    private Catch(FieldCricketEntity cricket) {
        this.cricket = cricket;
        smell = cricket.position();
        smellAt = cricket.level().getGameTime();
    }

    /** The catch of this cricket: a new one if nobody has found it yet. */
    static Catch of(FieldCricketEntity cricket) {
        for (Catch one : ALL) {
            if (one.cricket == cricket) {
                return one;
            }
        }
        Catch one = new Catch(cricket);
        ALL.add(one);
        return one;
    }

    /** The nearest one whose alarm she smells and where another is wanted. */
    @Nullable
    static Catch smelt(DriverAntEntity ant) {
        ALL.removeIf(Catch::over);
        Catch nearest = null;
        double least = SMELLS * SMELLS;
        for (Catch one : ALL) {
            one.forgetTheDead();
            double far = one.smell.distanceToSqr(ant.position());
            if (one.cricket.level() == ant.level() && one.tears + one.heldFor + one.looseFor > 0 && one.comers.size() < COME && far < least) {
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
                at[i] = null;
                holds[i] = false;
            }
        }
    }

    /** The free leg nearest to her with room for her there, now hers; -1: none. */
    int takeLeg(DriverAntEntity ant) {
        int best = -1;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < at.length; i++) {
            if (at[i] != null && at[i].isAlive() && !at[i].isRemoved()) {
                continue;
            }
            Vec3 stand = stand(i, ant);
            double far = stand.distanceToSqr(ant.position());
            if (far < least && ant.level().noCollision(ant, ant.getBoundingBox().move(stand.x - ant.getX(), 0.02, stand.z - ant.getZ()))) {
                least = far;
                best = i;
            }
        }
        if (best >= 0) {
            at[best] = ant;
            holds[best] = false;
        }
        return best;
    }

    boolean hasLeg(int leg, DriverAntEntity ant) {
        return leg >= 0 && at[leg] == ant;
    }

    /** She has it by that leg from now on. */
    void hold(int leg) {
        holds[leg] = true;
    }

    /** Where that leg is taken. */
    Vec3 leg(int leg) {
        double size = cricket.getScale();
        return from(cricket.position(), 0.0, LEGS[leg / 2][0] * size, side(leg) * LEGS[leg / 2][1] * size);
    }

    /** From an ant's middle to where her jaws close as she hangs on ({@code clamp_hold}: she leans back), in her own lengths. */
    private static double jaws(DriverAntEntity ant) {
        return switch (ant.build()) {
            case SMALL -> 0.43;
            case MEDIUM -> 0.38;
            case SOLDIER -> 0.49;
        };
    }

    /** Where she stands with that leg in her jaws. */
    Vec3 stand(int leg, DriverAntEntity ant) {
        return from(leg(leg), side(leg) * LEGS[leg / 2][2], jaws(ant) * ant.bodyLength(), 0.0);
    }

    private static int side(int leg) {
        return leg % 2 == 0 ? 1 : -1;
    }

    /** So far ahead and to the left from there, for one who looks as the cricket does, turned so many degrees to its left. */
    private Vec3 from(Vec3 point, double left, double ahead, double aside) {
        double yaw = Math.toRadians(cricket.yBodyRot - left), sin = Math.sin(yaw), cos = Math.cos(yaw);
        return point.add(-sin * ahead + cos * aside, 0.0, cos * ahead + sin * aside);
    }

    /** Once a tick, whoever of them asks first. */
    void tick() {
        long now = cricket.level().getGameTime();
        if (now == ticked || over()) {
            return;
        }
        ticked = now;
        int weight = 0;
        Vec3 middle = Vec3.ZERO;
        int hold = 0;
        DriverAntEntity one = null;
        for (int i = 0; i < at.length; i++) {
            if (holds[i] && at[i].isAlive() && !at[i].isRemoved()) {
                one = at[i];
                hold++;
                middle = middle.add(one.position());
                weight += switch (one.build()) {
                    case SMALL -> 1;
                    case MEDIUM -> 2;
                    case SOLDIER -> 4;
                };
            }
        }
        if (hold == 0) {
            return;
        }
        smell = cricket.position();
        smellAt = now;
        cricket.grip();
        if (weight >= HOLDS) {
            looseFor = 0;
            if (++heldFor >= DIES_AFTER) {
                cricket.caughtBy(one);
            }
        } else if (++looseFor >= TEARS_AFTER + TIRES * tears) {
            looseFor = 0;
            tears++;
            for (int i = 0; i < at.length; i++) {
                if (holds[i]) {
                    at[i].act(side(i) > 0 ? "flinch_l" : "flinch_r");
                }
                at[i] = null;
                holds[i] = false;
            }
            cricket.tearLoose(middle.scale(1.0 / hold));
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
