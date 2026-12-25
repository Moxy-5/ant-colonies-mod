package com.antcolonies.savanna.driver.hunt;

import com.antcolonies.savanna.animal.SmallCreature;
import com.antcolonies.savanna.driver.life.DriverRaid;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * One bug the driver ants are catching (docs/plans/driver-ants-behaviour.md, steps 2 and 5): the alarm smell of those who bite
 * it, who comes, and who has it by which leg. One small ant is thrown off again and again; when enough weight hangs on it, it can
 * no longer get away, only struggle, and after a while it is dead. How hard each kind is stands in {@link PreyBug}, what it does about it in
 * its own {@link SmallCreature#inJaws}. Kept only while it lasts, never saved: after a load they find it anew. Every number is my pick.
 */
public final class Catch implements Jaws {
    /** The alarm smell reaches so far (blocks) and is gone so long after the last bite (ticks). */
    static final double SMELLS = 10.0;
    static final int SMELL_LASTS = 200;
    /** Every time it tore loose it needs so much longer for the next (ticks): it tires. */
    private static final int TIRES = 15;
    /** At a beetle's shell her jaws slip off so long after they closed (ticks), and after so many slips in all they have had enough of it. */
    private static final int SLIPS_AFTER = 8, SLIPS = 14;
    /** Whatever got the better of them is left alone so long (ticks), whoever comes upon it. */
    private static final int LEFT_ALONE = 6000;
    private static final Map<UUID, Long> LEFT = new HashMap<>();
    private static final List<Catch> ALL = new ArrayList<>();

    final SmallCreature prey;
    /** Found near the hole their raid came out of (DriverRaid.isNearHome). */
    private final boolean nearHome;
    final PreyBug bug;
    private final DriverAntEntity[] at;
    /** Whether she bites at it or has it, and whether her jaws have closed on it. */
    private final boolean[] holds, closed;
    /** So long her jaws have been shut there (ticks; only at a shell). */
    private final int[] shut;
    private final Set<DriverAntEntity> comers = new HashSet<>();
    private Vec3 smell;
    private long smellAt, ticked;
    private int heldFor, looseFor, tears, slips;
    /** Jaws have closed on it at least once. */
    private boolean bitten;
    /** Whose it is: the colony of the ant that found it; null: plain ants'. */
    @Nullable
    private final UUID colony;
    /** What it is since it died: from now on that is what they hold. */
    @Nullable
    private BugInPieces body;

    private Catch(SmallCreature prey, @Nullable UUID colony, boolean nearHome) {
        this.prey = prey;
        this.nearHome = nearHome;
        bug = prey.preyBug();
        at = new DriverAntEntity[bug.legs.size()];
        holds = new boolean[at.length];
        closed = new boolean[at.length];
        shut = new int[at.length];
        this.colony = colony;
        smell = prey.position();
        smellAt = prey.level().getGameTime();
    }

    /** The catch of this bug: a new one if nobody has found it yet. Null: it is another colony's, or hers has caught enough for now. */
    @Nullable
    static Catch of(SmallCreature prey, DriverAntEntity ant) {
        for (Catch one : ALL) {
            if (one.prey == prey) {
                return one.isHers(ant) ? one : null;
            }
        }
        DriverRaid raid = DriverRaid.of(ant.getColony()).orElse(null);
        boolean near = raid != null && raid.isNearHome((ServerLevel) prey.level(), prey.blockPosition());
        if (raid != null && !raid.mayCatch(near, running(ant, false), running(ant, true))) {
            return null;
        }
        Catch one = new Catch(prey, ant.getColonyId(), near);
        ALL.add(one);
        return one;
    }

    /** How many bugs her colony is at just now; {@code near}: only those that were found near its hole. */
    private static int running(DriverAntEntity ant, boolean near) {
        return (int) ALL.stream().filter(one -> one.isHers(ant) && !one.over() && (!near || one.nearHome)).count();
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
            if (!one.over() && one.isHers(ant) && one.prey.level() == ant.level() && one.bitten && one.wantsMore() && far < least) {
                least = far;
                nearest = one;
            }
        }
        return nearest;
    }

    /** Whether they may go after it: nobody else's, on the ground, and not left alone for a while. */
    static boolean fair(SmallCreature prey) {
        Long until = LEFT.get(prey.getUUID());
        return prey.mayBeCaught() && (until == null || prey.level().getGameTime() >= until);
    }

    private void leaveAlone() {
        long now = prey.level().getGameTime();
        LEFT.values().removeIf(until -> now >= until);
        LEFT.put(prey.getUUID(), now + LEFT_ALONE);
    }

    private boolean wantsMore() {
        return comers.size() < bug.come && slips < SLIPS / 2;
    }

    /** It is dead, gone or another's, or nobody has bitten it for long. */
    boolean over() {
        Level level = prey.level();
        return !fair(prey) || level.getGameTime() - smellAt > SMELL_LASTS || level.getServer() == null || !level.getServer().isRunning();
    }

    /** This one has become a body in pieces: whoever has a leg in her jaws has that body's now. */
    static void handOver(LivingEntity dead, BugInPieces body) {
        for (Catch one : ALL) {
            if (one.prey != dead) {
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
        return prey.isDeadOrDying() && prey.liesCaught() && !prey.isRemoved();
    }

    Vec3 smell() {
        return smell;
    }

    boolean join(DriverAntEntity ant) {
        forgetTheDead();
        return (comers.contains(ant) || wantsMore()) && comers.add(ant);
    }

    private void forgetTheDead() {
        comers.removeIf(one -> !one.isAlive() || one.isRemoved());
    }

    /** The world was closed. */
    public static void clear() {
        ALL.clear();
        LEFT.clear();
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
        if (comers.isEmpty() && (!bitten || slips > 0)) {
            if (slips > 0) {
                leaveAlone();
            }
            ALL.remove(this);
        }
    }

    private void free(int leg) {
        at[leg] = null;
        holds[leg] = false;
        closed[leg] = false;
        shut[leg] = 0;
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
            double far = stand.distanceToSqr(ant.position()) - (bug == PreyBug.SAVANNA_LOCUST && i >= at.length - 2 ? 100.0 : 0.0); // (the hind legs first)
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
        return bug.foot(leg, prey.position(), prey.yBodyRot, prey.getScale(), pulled);
    }

    /** Where she stands with that foot in her jaws, pulled out so far. */
    Vec3 stand(int leg, DriverAntEntity ant, double pulled) {
        return PreyBug.from(leg(leg, pulled), prey.yBodyRot, bug.legs.get(leg).side() * bug.legs.get(leg).from(), JawReach.jaws(ant), 0.0);
    }

    private int side(int leg) {
        return bug.legs.get(leg).side();
    }

    /** It is in the air or in a hop: nothing there to bite at. */
    boolean away() {
        return !prey.onItsFeet();
    }

    /** Once a tick, whoever of them asks first. */
    void tick() {
        long now = prey.level().getGameTime();
        if (now == ticked || over() && !caught()) {
            return;
        }
        ticked = now;
        if (bug == PreyBug.SAVANNA_LOCUST && tears > 0 && !away() && smell.distanceToSqr(prey.position()) > 1.0) {
            smell = prey.position();                    // (what they bit it with still clings to it: it smells from where it came down)
            smellAt = now;
        }
        int weight = 0, hold = 0, have = 0;
        DriverAntEntity one = null;
        DriverAntEntity[] pull = new DriverAntEntity[at.length];
        for (int i = 0; i < at.length; i++) {
            if (holds[i] && at[i].isAlive() && !at[i].isRemoved()) {
                hold++;
                if (has(i)) {
                    one = at[i];
                    pull[i] = one;
                    have++;
                    weight += one.strength();
                }
            }
        }
        if (hold == 0) {
            return;
        }
        boolean shell = bug == PreyBug.RHINOCEROS_BEETLE;
        if (!shell) {
            prey.jaws().pulledBy(pull);
        }
        if (caught()) {
            return;
        }
        prey.jaws().grip(have > 0 || shell);
        if (have == 0) {
            return;
        }
        bitten = true;
        smell = prey.position();
        smellAt = now;
        if (shell) {
            slip();
            return;
        }
        boolean enough = weight >= bug.holds, breaks = prey.breaksFree(this, enough);
        heldFor += enough && !breaks ? 1 : 0;
        looseFor = breaks ? looseFor + 1 : 0;
        if (heldFor >= bug.dies) {
            prey.jaws().caughtBy(one);
            DriverRaid.of(one.getColony()).ifPresent(raid -> raid.caught((ServerLevel) prey.level(), nearHome));
        } else if (looseFor >= bug.tears + TIRES * tears) {
            tearLoose(enough);
        } else {
            prey.inJaws(this);
        }
    }

    /** All of them are thrown off, and it is away. {@code enough}: though they were enough to hold it down. */
    private void tearLoose(boolean enough) {
        Vec3 from = middle();
        looseFor = 0;
        tears++;
        for (int i = 0; i < at.length; i++) {
            if (holds[i]) {
                at[i].act(side(i) > 0 ? "flinch_l" : "flinch_r");
            }
            free(i);
        }
        prey.jaws().tearLoose(from);
        if (enough && bug == PreyBug.KING_BABOON_SPIDER) { // (home to its burrow: they do not wait for it there)
            leaveAlone();
        }
    }

    /** There is nothing to hold on to at a shell: her jaws slip off, one after the other. */
    private void slip() {
        for (int i = 0; i < at.length; i++) {
            if (has(i) && ++shut[i] >= SLIPS_AFTER) {
                at[i].act(side(i) > 0 ? "flinch_l" : "flinch_r");
                free(i);
                if (++slips >= SLIPS) {
                    leaveAlone();
                }
            }
        }
    }

    // --- as it feels them ---

    @Override
    public boolean has(int leg) {
        return at[leg] != null && holds[leg] && closed[leg] && at[leg].isAlive() && !at[leg].isRemoved();
    }

    @Override
    public int heldFor() {
        return heldFor;
    }

    @Override
    public int looseFor() {
        return looseFor;
    }

    @Override
    public int tears() {
        return tears;
    }

    @Override
    public void throwOff(int leg, String act) {
        Vec3 from = middle();
        at[leg].act(act);
        free(leg);
        for (int i = 0; i < at.length; i++) {
            if (has(i)) {
                return;
            }
        }
        looseFor = 0;                                   // (that was the last of them)
        tears++;
        for (int i = 0; i < at.length; i++) {
            free(i);
        }
        prey.jaws().tearLoose(from);
    }

    @Override
    public Vec3 middle() {
        Vec3 sum = Vec3.ZERO;
        int have = 0;
        for (int i = 0; i < at.length; i++) {
            if (has(i)) {
                sum = sum.add(at[i].position());
                have++;
            }
        }
        return have == 0 ? prey.position() : sum.scale(1.0 / have);
    }

    // --- for the tests ---

    /** How many hold this bug now. */
    public static int holdersForTests(SmallCreature prey) {
        int n = 0;
        for (Catch one : ALL) {
            for (int i = 0; one.prey == prey && i < one.at.length; i++) {
                n += one.holds[i] ? 1 : 0;
            }
        }
        return n;
    }

    /** How often this bug tore loose. */
    public static int tearsForTests(SmallCreature prey) {
        return ALL.stream().filter(one -> one.prey == prey).mapToInt(one -> one.tears).sum();
    }

    /** How often jaws slipped off this one's shell. */
    public static int slipsForTests(SmallCreature prey) {
        return ALL.stream().filter(one -> one.prey == prey).mapToInt(one -> one.slips).sum();
    }

    /** Whether they leave this one alone now. */
    public static boolean leftForTests(SmallCreature prey) {
        return LEFT.containsKey(prey.getUUID());
    }
}
