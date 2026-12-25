package com.antcolonies.savanna.driver.life;

import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LandReady;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.nav.LevelCellMap;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.driver.DriverGround;
import com.antcolonies.savanna.driver.hunt.BugInPieces;
import com.antcolonies.savanna.driver.nest.DriverHome;
import com.antcolonies.savanna.driver.nest.DriverPlan;
import com.antcolonies.savanna.driver.trail.SmellTrail;
import com.antcolonies.savanna.driver.trail.SmellTrails;
import com.antcolonies.savanna.entity.DriverAntEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The raid at dusk (docs/plans/driver-ants-behaviour.md, step 4): the colony part {@code driver_raid}. At dusk a new trail of smell begins at
 * one of the nest's holes, the next night at the other. Nobody plans where it goes: whoever is given it ({@link DriverSetOutGoal}) walks it as any ant walks
 * a trail ({@code SmellTrailGoal}), and what they come upon they catch and carry home ({@code driver/hunt}). At first light they fetch what is left of their catch, and then nobody goes out any more.
 * An ant is out as long as she has this raid's trail, so a save in the middle changes nothing. Every number is my pick.
 */
public final class DriverRaid {
    /** Out from this time of day, home from that (Minecraft's day of 24,000 ticks; dusk to first light, still in light at the start). */
    static final int OUT_FROM = 11000, HOME_FROM = 22300;
    /** So many stay at home besides the diggers, in a colony of up to 25 fewer; and so many small ones among them, for the young. */
    private static final int STAY = 12, STAY_FEW = 8, STAY_SMALL = 4;
    /** An ant sets out every so many ticks. */
    private static final int EVERY = 5;
    /** The hole must be closed this many seconds on end before they take another. */
    private static final int CLOSED = 10;
    /** So far from the hole goes the raid of a colony of so many, and that of a full one ({@link #reaches}; blocks, as the crow flies). */
    private static final int REACHES = 40, OF = 30, REACHES_MOST = 64, OF_MOST = 150;
    /** At dusk they gather and search this near the hole (blocks), and from then on the front moves on by one block in so many ticks. */
    private static final int GATHERS = 10, MOVES_ON = 120;
    /** One block of the road takes a slow one so long (ticks): from it follow the three times below, as so many ways home. */
    private static final int A_BLOCK = 30;
    /**
     * So long before they turn home they bite nothing new: what is caught needs more than one trip. At first light they still fetch what is left of a
     * bug, for so long at most. So long after that the smell is ended: who is still out finds the nest as any strayed ant does.
     */
    private static final int LAST_BITE = 2, FETCH = 3, FADES = 3;
    /** Bugs a night, and one more from each of these sizes on. At once: one, and one more for every so many that are out. */
    private static final int MOST = 3, ONE_MORE = 60, TWO_MORE = 110, AT_ONCE = 25;
    /**
     * Of these only one is taken near the hole, two in a colony of {@link #ONE_MORE}: the others are for the front, else all is caught before there is a road to carry it
     * along. Near is what lies within this share of the raid's whole way; and in the last of so many parts of the time they hunt they take what they find, wherever it is.
     */
    private static final int NEAR_HOME = 1;
    private static final double NEAR = 0.6;
    private static final int LAST_PART = 4;
    /** They fetch it no farther out than the raid reaches and this much more (blocks: a bug is chased a little way). */
    private static final int FETCH_ON = 8;
    /** The holes lie no farther than this from the nest's middle (blocks). */
    private static final int BESIDE_NEST = 12;
    /** The raid heads straight out of the hole, but for so much to either side (degrees); where water or a cliff is in the way, by such steps more. */
    private static final double WOBBLES = 15.0;
    private static final int[] TURNS = {0, 25, -25, 50, -50, 75, -75};
    /** Another colony's middle is left at least this far away (blocks). */
    private static final int FOES = 24;
    /** All home so long after they turned (ticks): the raid is over. */
    private static final int SETTLES = 600;
    /** The clock ran on by so much more than the time that was played (ticks): somebody slept, or set it. */
    private static final int JUMPS = 1000;
    /** While there is less food than this, those who come home with nothing in their jaws have a cropful of what is too small to see, one for so many blocks they were out. */
    private static final int POOR = 60, A_CROPFUL = 80;

    private final Colony colony;
    /** Saved: tonight's trail, the game time it began and they turned home (0: not yet), how many bugs and how many of them near the hole, how many raids there were, and whether they go out now ({@link #on}). */
    @Nullable
    private UUID trail;
    private long begun, turned;
    private int caught, caughtNear, raids;
    private long nextOut, seenAt;
    private int seenTime, closed, out, walked;
    private boolean on, late, anywhere;

    public DriverRaid(Colony colony) {
        this.colony = colony;
    }

    public static Optional<DriverRaid> of(@Nullable Colony colony) {
        return colony == null ? Optional.empty() : colony.part(SavannaParts.DRIVER_RAID);
    }

    /** Whether this ant of the colony is out on the raid, or on her way. */
    public boolean isOut(DriverAntEntity ant) {
        return trail != null && trail.equals(ant.trail());
    }

    /** From the first ant out to the last one home. */
    public boolean isOn() {
        return on || out > 0;
    }

    /** Whether they still go out and search; else everybody heads home. */
    public boolean goesOut() {
        return on;
    }

    /**
     * Whether she may bite something nobody has bitten yet, near the hole or not ({@link #isNearHome}), while they are at so many bugs, so many of those near it.
     * What is caught already is carried home in any case.
     */
    public boolean mayCatch(boolean near, int now, int nowNear) {
        return on && !late && caught + now < most() && now < 1 + out / AT_ONCE
                && (!near || anywhere || caughtNear + nowNear < NEAR_HOME + (colony.getCount(Caste.WORKER) >= ONE_MORE ? 1 : 0));
    }

    /** Bugs a night. */
    private int most() {
        int members = colony.getCount(Caste.WORKER);
        return MOST + (members >= ONE_MORE ? 1 : 0) + (members >= TWO_MORE ? 1 : 0);
    }

    /** Whether that is near the hole tonight's raid came out of, for the length of its road. */
    public boolean isNearHome(ServerLevel level, BlockPos at) {
        BlockPos mouth = begins(level);
        return mouth != null && Math.hypot(at.getX() - mouth.getX(), at.getZ() - mouth.getZ()) < NEAR * reaches();
    }

    /** Bugs caught this night. */
    public int caught() {
        return caught;
    }

    public void caught(ServerLevel level, boolean near) {
        caught++;
        caughtNear += near ? 1 : 0;
        ColonyManager.get(level).markChanged();
    }

    /** How far from the hole they go (blocks, as the crow flies): a big colony farther. */
    public int reaches() {
        return Mth.clamp(REACHES + (colony.getCount(Caste.WORKER) - OF) * (REACHES_MOST - REACHES) / (OF_MOST - OF), 0, REACHES_MOST);
    }

    /** How far from the hole the front may be by now (blocks): it moves on slowly, and a thick road forms behind it. */
    public double reachesNow(long now) {
        return Math.min(reaches(), GATHERS + Math.max(0L, now - begun) / (double) MOVES_ON);
    }

    /** How far from the nest's middle its ants are to be looked for ({@code ColonyHooks.REACH}, blocks): else the colony takes those at the far end for lost, and brings out others. */
    public int looksFor() {
        return trail == null ? 0 : reaches() + FETCH_ON + BESIDE_NEST;
    }

    /** What a slow one takes from the farthest end home (ticks). */
    private int wayHome() {
        return reaches() * A_BLOCK;
    }

    /** She is home again with empty jaws, and was so far out (blocks). */
    public void cameHome(ServerLevel level, int far) {
        DriverFood food = DriverFood.of(colony).orElse(null);
        if (food != null && food.count() < POOR && (walked += far) >= A_CROPFUL) {
            walked -= A_CROPFUL;
            food.add(1);
            ColonyManager.get(level).markChanged();
        }
    }

    // --- the night (once a second) ---

    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        int time = (int) (colony.timeOfDay(level) % 24000L);
        DriverHome home = DriverHome.of(colony).orElse(null);
        DriverPlan plan = home == null ? null : home.plan();
        boolean hours = isNight(time);
        slept(level, now, time);
        int lastBite = HOME_FROM - LAST_BITE * wayHome();
        late = !hours || time >= lastBite;
        anywhere = time >= lastBite - (lastBite - OUT_FROM) / LAST_PART;
        out = (int) colony.population().realMembers(level).stream().filter(member -> member instanceof DriverAntEntity ant && isOut(ant)).count();
        if (trail != null && (hours && now - begun > HOME_FROM - OUT_FROM || now < begun || SmellTrails.get(level).trail(level, trail) == null)) {
            end(level); // (last night's: nobody was here to end it)
        }
        if (trail != null && plan != null) {
            SmellTrail smells = SmellTrails.get(level).trail(level, trail);
            if (smells != null && Double.isNaN(smells.heading())) {
                smells.setHeading(heads(level, smells.home(), plan)); // (it began before raids had a heading)
            }
        }
        if (!hours || plan == null || !home.roomReady()) {
            on = false;
            if (trail != null) {
                turned = turned == 0 ? now : turned;
                on = plan != null && home.roomReady() && now - turned < FETCH * wayHome() && somethingLeft(level);
                if (now - turned > (FETCH + FADES) * wayHome() || !on && out == 0 && now - turned > SETTLES) {
                    end(level);
                }
            }
            return;
        }
        if (trail != null && turned != 0) {
            end(level); // (a new dusk while the last smell still fades: somebody set the clock)
        }
        if (trail != null) {
            SmellTrail smells = SmellTrails.get(level).trail(level, trail);
            BlockPos from = smells.home();
            boolean open = from.equals(plan.mouth(DriverPlan.LEFT)) && open(level, home, DriverPlan.LEFT) || from.equals(plan.mouth(DriverPlan.RIGHT)) && open(level, home, DriverPlan.RIGHT);
            closed = open ? 0 : closed + 1;
            if (closed > CLOSED && (open(level, home, DriverPlan.LEFT) || open(level, home, DriverPlan.RIGHT))) {
                int before = caught, near = caughtNear;
                end(level);
                begin(level, home, plan);
                caught = before;
                caughtNear = near;
            }
        } else {
            begin(level, home, plan);
        }
        on = trail != null && closed <= CLOSED; // (no hole open at all: they wait, and it stays the same night's raid)
    }

    /** Whether a part of a bug still lies out there, so that they go once more: they bite nothing new ({@link #mayCatch}). */
    private boolean somethingLeft(ServerLevel level) {
        BlockPos mouth = begins(level);
        return mouth != null && BugInPieces.free(level).stream().anyMatch(body -> body.blockPosition().closerThan(mouth, reaches() + FETCH_ON));
    }

    private static boolean isNight(int time) {
        return time >= OUT_FROM && time < HOME_FROM;
    }

    /** Whether the slope is dug and nothing stands in its mouth. */
    private static boolean open(ServerLevel level, DriverHome home, int hole) {
        return home.holeOpen(hole) && (!LandReady.at(level, home.plan().mouth(hole)) || AntPathFinder.floorCell(new LevelCellMap(level), home.plan().mouth(hole)) != null);
    }

    private void begin(ServerLevel level, DriverHome home, DriverPlan plan) {
        boolean left = open(level, home, DriverPlan.LEFT), right = open(level, home, DriverPlan.RIGHT);
        if (!left && !right) {
            return;
        }
        int hole = left && right ? raids % 2 == 0 ? DriverPlan.LEFT : DriverPlan.RIGHT : left ? DriverPlan.LEFT : DriverPlan.RIGHT;
        SmellTrail smells = SmellTrails.get(level).begin(plan.mouth(hole));
        smells.setHeading(heads(level, plan.mouth(hole), plan));
        trail = smells.id;
        begun = level.getGameTime();
        turned = 0;
        caught = 0;
        caughtNear = 0;
        closed = 0;
        raids++;
        ColonyManager.get(level).markChanged();
        SavannaMod.LOGGER.debug("[driver-raid] raid {} begins at {}", raids, plan.mouth(hole).toShortString());
    }

    /** Which way tonight's raid goes from there as a whole ({@link SmellTrail#heading}): straight out of the hole if there is ground as far as it reaches, else as near to that as there is. */
    private double heads(ServerLevel level, BlockPos mouth, DriverPlan plan) {
        Direction out = plan.outward(mouth.equals(plan.mouth(DriverPlan.RIGHT)) ? DriverPlan.RIGHT : DriverPlan.LEFT);
        RandomSource random = colony.random();
        double straight = Math.atan2(out.getStepZ(), out.getStepX()) + Math.toRadians(Mth.nextDouble(random, -WOBBLES, WOBBLES)), best = straight;
        int side = random.nextBoolean() ? 1 : -1, longest = 0;
        for (int turn : TURNS) {
            double way = straight + Math.toRadians(turn * side);
            int runs = DriverGround.runs(level, mouth, way, reaches());
            if (runs > longest) {
                longest = runs;
                best = way;
            }
        }
        return best;
    }

    private void end(ServerLevel level) {
        if (trail != null) {
            SmellTrails.get(level).end(trail);
        }
        trail = null;
        turned = 0;
        closed = 0;
        ColonyManager.get(level).markChanged();
    }

    /** The players slept through some of the raid: what it would still have caught is in the nest. */
    private void slept(ServerLevel level, long now, int time) {
        long played = now - seenAt;
        int ran = Math.floorMod(time - seenTime, 24000);
        if (trail != null && turned == 0 && isNight(seenTime) && played >= 0 && played <= 100 && ran > played + JUMPS) {
            if (isNight(time) && time < seenTime) {
                caughtNear = 0;
                caught = 0; // (the clock was set back into the night: the evening again, and nobody slept)
                begun = now;
                ColonyManager.get(level).markChanged();
                seenAt = now;
                seenTime = time;
                return;
            }
            int most = most();
            float left = Math.min(ran, HOME_FROM - seenTime) / (float) (HOME_FROM - OUT_FROM);
            int bugs = Math.min(Math.max(0, most - caught), Math.round(most * left));
            DriverFood.of(colony).ifPresent(food -> food.add(bugs * A_CRICKET));
            caught += bugs;
            ColonyManager.get(level).markChanged();
        }
        seenAt = now;
        seenTime = time;
    }

    /** What a whole field cricket is worth. */
    private static final int A_CRICKET = 36;

    // --- who goes ---

    /** One ant in the nest asks to set out; true: the raid's trail is hers now. */
    boolean setOut(ServerLevel level, DriverAntEntity ant, DriverHome home) {
        long now = level.getGameTime();
        if (!on || trail == null || now < nextOut && nextOut - now <= EVERY) {
            return false;
        }
        List<AbstractAntEntity> members = colony.population().realMembers(level);
        int stay = 0, small = 0;
        for (AbstractAntEntity member : members) {
            if (member instanceof DriverAntEntity one && !isOut(one) && !home.isWorking(one.getUUID())) {
                stay++;
                small += one.build() == DriverAntEntity.Build.SMALL ? 1 : 0;
            }
        }
        if (stay <= (members.size() <= 25 ? STAY_FEW : STAY) || ant.build() == DriverAntEntity.Build.SMALL && small <= STAY_SMALL) {
            return false;
        }
        nextOut = now + EVERY;
        out++;
        ant.setTrail(trail);
        return true;
    }

    /** Whether new land there is too near another colony. */
    public boolean foeNear(ServerLevel level, BlockPos to) {
        return ColonyManager.get(level).getColonies().stream().anyMatch(other -> other != colony && other.getCenter().distSqr(to) < FOES * FOES);
    }

    /** The mouth of the hole tonight's trail begins at. */
    @Nullable
    BlockPos begins(ServerLevel level) {
        SmellTrail smells = trail == null ? null : SmellTrails.get(level).trail(level, trail);
        return smells == null ? null : smells.home();
    }

    public void colonyEnded(ServerLevel level) {
        end(level);
        on = false;
    }

    public String describe() {
        return (isOn() ? out + " out on the raid" + (on ? "" : ", heading home") : "nobody on a raid") + ", " + caught + " bugs caught";
    }

    // --- saving ---

    public void save(CompoundTag tag) {
        CompoundTag raid = new CompoundTag();
        if (trail != null) {
            raid.putUUID("trail", trail);
            raid.putLong("begun", begun);
            raid.putLong("turned", turned);
        }
        raid.putInt("caught", caught);
        raid.putInt("caught_near", caughtNear);
        raid.putInt("raids", raids);
        raid.putBoolean("on", on); // (till the first look after a load they would else all turn home)
        tag.put("driver_raid", raid);
    }

    public void load(CompoundTag tag) {
        CompoundTag raid = tag.getCompound("driver_raid");
        trail = raid.hasUUID("trail") ? raid.getUUID("trail") : null;
        begun = raid.getLong("begun");
        turned = raid.getLong("turned");
        caught = raid.getInt("caught");
        caughtNear = raid.getInt("caught_near");
        raids = raid.getInt("raids");
        on = raid.contains("on") ? raid.getBoolean("on") : trail != null && turned == 0;
    }

    /** As if tonight's raid had begun at dusk and the whole night had been played. */
    void wholeNightPlayedForTests() {
        begun -= HOME_FROM - OUT_FROM;
    }

    /** Something in every saved field (the save test of all parts). */
    public void fillForTests(ServerLevel level) {
        trail = new UUID(3L, 5L);
        begun = 40L;
        turned = 70L;
        caught = 2;
        caughtNear = 1;
        raids = 9;
        on = true;
    }
}
