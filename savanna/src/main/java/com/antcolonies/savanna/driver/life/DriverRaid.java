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
    /** So long after they turn home the smell is ended (ticks): who is still out finds the nest as any strayed ant does. */
    private static final int FADES = 3600;
    /** Bugs a night, and one more from each of these sizes on. At once: one, and one more for every so many that are out. */
    private static final int MOST = 3, ONE_MORE = 60, TWO_MORE = 110, AT_ONCE = 25;
    /** So long before they turn home they bite nothing new (ticks): what is caught needs more than one trip. */
    private static final int LAST_BITE = 2200;
    /** At first light they still fetch what is left of a bug, for so long at most (ticks), and no farther from the hole than this (blocks). */
    private static final int FETCH = 2400, FETCH_FAR = 32;
    /** Another colony's middle is left at least this far away (blocks). */
    private static final int FOES = 24;
    /** The clock ran on by so much more than the time that was played (ticks): somebody slept, or set it. */
    private static final int JUMPS = 1000;
    /** While there is less food than this, one in so many who come home with nothing in their jaws has a cropful of what is too small to see. */
    private static final int POOR = 60, SIPS = 4;

    private final Colony colony;
    /** Saved: tonight's trail, the game time it began and they turned home (0: not yet), how many bugs, and how many raids there were. */
    @Nullable
    private UUID trail;
    private long begun, turned;
    private int caught, raids;
    private long nextOut, seenAt;
    private int seenTime, closed, out, sips;
    private boolean on, late;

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

    /** Whether she may bite something nobody has bitten yet. What is caught already is carried home in any case. */
    public boolean mayCatch(int now) {
        int members = colony.getCount(Caste.WORKER);
        return on && !late && caught + now < MOST + (members >= ONE_MORE ? 1 : 0) + (members >= TWO_MORE ? 1 : 0) && now < 1 + out / AT_ONCE;
    }

    /** Bugs caught this night. */
    public int caught() {
        return caught;
    }

    public void caught(ServerLevel level) {
        caught++;
        ColonyManager.get(level).markChanged();
    }

    /** She is home again with empty jaws. */
    public void cameHome(ServerLevel level) {
        DriverFood food = DriverFood.of(colony).orElse(null);
        if (food != null && food.count() < POOR && ++sips % SIPS == 0) {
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
        late = !hours || time >= HOME_FROM - LAST_BITE;
        out = (int) colony.population().realMembers(level).stream().filter(member -> member instanceof DriverAntEntity ant && isOut(ant)).count();
        if (trail != null && (hours && now - begun > HOME_FROM - OUT_FROM || now < begun || SmellTrails.get(level).trail(level, trail) == null)) {
            end(level); // (last night's: nobody was here to end it)
        }
        if (!hours || plan == null || !home.roomReady()) {
            on = false;
            if (trail != null) {
                turned = turned == 0 ? now : turned;
                on = plan != null && home.roomReady() && now - turned < FETCH && somethingLeft(level);
                if (now - turned > FADES || !on && out == 0 && now - turned > FADES / 6) {
                    end(level);
                }
            }
            return;
        }
        if (trail != null && turned != 0) {
            end(level); // (a new dusk while the last smell still fades: somebody set the clock)
        }
        if (trail != null) {
            BlockPos from = SmellTrails.get(level).trail(level, trail).home();
            boolean open = from.equals(plan.mouth(DriverPlan.LEFT)) && open(level, home, DriverPlan.LEFT) || from.equals(plan.mouth(DriverPlan.RIGHT)) && open(level, home, DriverPlan.RIGHT);
            closed = open ? 0 : closed + 1;
            if (closed > CLOSED && (open(level, home, DriverPlan.LEFT) || open(level, home, DriverPlan.RIGHT))) {
                int before = caught;
                end(level);
                begin(level, home, plan);
                caught = before;
            }
        } else {
            begin(level, home, plan);
        }
        on = trail != null && closed <= CLOSED; // (no hole open at all: they wait, and it stays the same night's raid)
    }

    /** Whether a part of a bug still lies out there, so that they go once more: they bite nothing new ({@link #mayCatch}). */
    private boolean somethingLeft(ServerLevel level) {
        BlockPos mouth = begins(level);
        return mouth != null && BugInPieces.free(level).stream().anyMatch(body -> body.blockPosition().closerThan(mouth, FETCH_FAR));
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
        trail = SmellTrails.get(level).begin(plan.mouth(hole)).id;
        begun = level.getGameTime();
        turned = 0;
        caught = 0;
        closed = 0;
        raids++;
        ColonyManager.get(level).markChanged();
        SavannaMod.LOGGER.debug("[driver-raid] raid {} begins at {}", raids, plan.mouth(hole).toShortString());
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
                caught = 0; // (the clock was set back into the night: the evening again, and nobody slept)
                begun = now;
                ColonyManager.get(level).markChanged();
                seenAt = now;
                seenTime = time;
                return;
            }
            int most = MOST + (colony.getCount(Caste.WORKER) >= ONE_MORE ? 1 : 0) + (colony.getCount(Caste.WORKER) >= TWO_MORE ? 1 : 0);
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

    /** The way out of that hole, away from the nest; null: no raid. */
    @Nullable
    public Direction outward(ServerLevel level) {
        BlockPos mouth = begins(level);
        DriverPlan plan = DriverHome.of(colony).map(DriverHome::plan).orElse(null);
        return mouth == null || plan == null ? null : plan.outward(mouth.equals(plan.mouth(DriverPlan.RIGHT)) ? DriverPlan.RIGHT : DriverPlan.LEFT);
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
        raid.putInt("raids", raids);
        tag.put("driver_raid", raid);
    }

    public void load(CompoundTag tag) {
        CompoundTag raid = tag.getCompound("driver_raid");
        trail = raid.hasUUID("trail") ? raid.getUUID("trail") : null;
        begun = raid.getLong("begun");
        turned = raid.getLong("turned");
        caught = raid.getInt("caught");
        raids = raid.getInt("raids");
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
        raids = 9;
    }
}
