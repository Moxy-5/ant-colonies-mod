package com.antcolonies.savanna.colony;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * The opt-in trial's local weather record. Consume one sample per server tick, not one per AI goal update.
 * The sky clock selects dusk; only monotonic game time measures weather and a running burst.
 * Nothing in this class discovers a colony, changes weather, starts movement, or marks an alate departed.
 */
public final class Phase8FlightClock {
    public static final int DAY_TICKS = 24000;
    public static final int MIN_RAIN_TICKS = 1200;
    public static final int DUSK_START = 12000;
    public static final int DUSK_END = 13800; // exclusive
    public static final int BURST_TICKS = 600;
    public static final int MAX_WINDOWS = 2;
    public static final int DAWN_START = 23000;
    public static final int CONTACT_TIMEOUT_TICKS = 200;

    private static final int VERSION = 1;
    private static final long UNSET = -1;

    private long lastTick = UNSET;
    private long skyHigh = UNSET;
    private boolean raining;
    private int weatherTicks;
    private boolean rainAfterDry;
    /** ID of the current flight spell: the first observed clear game tick after qualifying rain. */
    private long spell = UNSET;
    private boolean interrupted;
    private int windows;
    /** Once a burst has begun, this remains its dusk and never advances until a new spell. */
    private long duskDay = UNSET;
    private long firstDeparture = UNSET;
    /** Only fresh observations may enable a departure, never the saved weather alone. */
    private boolean openDusk;
    private boolean sampleObserved;

    /** Local checks supplied freshly by the eventual caller at the actual exit, not persisted guesses. */
    public record LaunchGates(boolean bothRoyals, boolean adequatelyFed, boolean reachableExit, boolean alarm) {
        public boolean open() {
            return bothRoyals && adequatelyFed && reachableExit && !alarm;
        }
    }

    /** A fixture can feed local rain/sky samples here without changing the real level or its daylight cycle. */
    public void observe(long gameTick, long dayTime, boolean rain) {
        if (gameTick < 0 || dayTime < 0 || gameTick < lastTick) {
            return;
        }
        if (gameTick == lastTick) {
            // Rechecking at the actual exit may see a same-tick change. Never award a second sample,
            // but a contradictory observation revokes permission for the rest of this tick.
            if (rain != raining || dayTime != skyHigh) {
                openDusk = false;
                sampleObserved = false;
            }
            return;
        }
        boolean consecutive = lastTick >= 0 && gameTick - lastTick == 1;
        if (!consecutive) {
            // Do not award unobserved weather, or turn a missed clear dusk into a later extra opportunity.
            weatherTicks = 0;
            rainAfterDry = false;
            interrupted |= spell != UNSET;
        }
        if (rain == raining) {
            weatherTicks = Math.min(weatherTicks + 1, DAY_TICKS);
        } else {
            if (rain) {
                rainAfterDry = consecutive && weatherTicks >= DAY_TICKS;
            } else {
                if (consecutive && rainAfterDry && weatherTicks >= MIN_RAIN_TICKS) {
                    spell = gameTick;
                    windows = 0;
                    duskDay = UNSET;
                    firstDeparture = UNSET;
                    interrupted = false;
                }
                rainAfterDry = false;
            }
            raining = rain;
            weatherTicks = 1;
        }
        lastTick = gameTick;
        sampleObserved = true;
        boolean jumpedSky = skyHigh != UNSET && (dayTime < skyHigh || dayTime - skyHigh > 1);
        // A sky jump can skip entire candidate dusks despite consecutive game ticks. Keep any spend
        // receipt, but don't reinterpret the surviving spell as having fresh opportunities.
        interrupted |= jumpedSky && spell != UNSET;
        skyHigh = Math.max(skyHigh, dayTime);
        openDusk = false;
        int phase = (int) (dayTime % DAY_TICKS);
        if (jumpedSky || raining || spell == UNSET || interrupted || phase < DUSK_START || phase >= DUSK_END) {
            return;
        }
        long day = dayTime / DAY_TICKS;
        if (day > duskDay && firstDeparture == UNSET && windows < MAX_WINDOWS) {
            duskDay = day;
            windows++;
        }
        openDusk = day == duskDay;
    }

    /** Workers may plan the reversible flank openings during a genuinely observed soaking spell. */
    public boolean soakingRain(long now) {
        return sampleObserved && now == lastTick && raining && rainAfterDry && weatherTicks >= MIN_RAIN_TICKS;
    }

    /** Flank preparation can continue into the first clear lull, but never after the last dusk or spent burst. */
    public boolean mayPrepare(long now) {
        if (!sampleObserved || now != lastTick || interrupted) return false;
        if (raining) return rainAfterDry;
        if (spell == UNSET) return false;
        return firstDeparture == UNSET ? windows < MAX_WINDOWS || openDusk
                : openDusk && now - firstDeparture < BURST_TICKS;
    }

    public long spell() {
        return spell;
    }

    public int windowsUsed() {
        return windows;
    }

    public long firstDeparture() {
        return firstDeparture;
    }

    /** Ask at the commit tick, after observing local weather and checking actual exit and colony conditions. */
    public boolean permitsDeparture(long now, LaunchGates gates) {
        return now == lastTick && openDusk && gates.open()
                && (firstDeparture == UNSET || now - firstDeparture < BURST_TICKS);
    }

    /**
     * Stamp the first actual departure inside the same server-thread transaction as the retained-member claim
     * and (for a male) starter transfer. Failed readiness/claim checks must not call this. Later departures in
     * the same burst do not renew its deadline. No gameplay code calls this at the 8A checkpoint.
     */
    public boolean recordDeparture(long now, LaunchGates gates) {
        if (!permitsDeparture(now, gates)) {
            return false;
        }
        if (firstDeparture == UNSET) {
            firstDeparture = now;
        }
        return true;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("v", VERSION);
        tag.putLong("last", lastTick);
        tag.putLong("skyHigh", skyHigh);
        tag.putBoolean("rain", raining);
        tag.putInt("weatherTicks", weatherTicks);
        tag.putBoolean("rainAfterDry", rainAfterDry);
        tag.putLong("spell", spell);
        tag.putBoolean("interrupted", interrupted);
        tag.putInt("windows", windows);
        tag.putLong("duskDay", duskDay);
        tag.putLong("firstDeparture", firstDeparture);
        return tag;
    }

    /** Empty is invalid/unsupported, not permission to silently replace saved state with a fresh clock. */
    public static Optional<Phase8FlightClock> read(CompoundTag tag, long currentGameTick) {
        if (tag.getAllKeys().size() != 11) return Optional.empty();
        for (String key : new String[] {"v", "weatherTicks", "windows"}) {
            if (!tag.contains(key, Tag.TAG_INT)) return Optional.empty();
        }
        for (String key : new String[] {"last", "skyHigh", "spell", "duskDay", "firstDeparture"}) {
            if (!tag.contains(key, Tag.TAG_LONG)) return Optional.empty();
        }
        for (String key : new String[] {"rain", "rainAfterDry", "interrupted"}) {
            if (!tag.contains(key, Tag.TAG_BYTE) || tag.getByte(key) < 0 || tag.getByte(key) > 1) return Optional.empty();
        }
        if (tag.getInt("v") != VERSION || currentGameTick < 0) return Optional.empty();
        Phase8FlightClock clock = new Phase8FlightClock();
        clock.lastTick = tag.getLong("last");
        clock.skyHigh = tag.getLong("skyHigh");
        clock.raining = tag.getBoolean("rain");
        clock.weatherTicks = tag.getInt("weatherTicks");
        clock.rainAfterDry = tag.getBoolean("rainAfterDry");
        clock.spell = tag.getLong("spell");
        clock.interrupted = tag.getBoolean("interrupted");
        clock.windows = tag.getInt("windows");
        clock.duskDay = tag.getLong("duskDay");
        clock.firstDeparture = tag.getLong("firstDeparture");
        return clock.valid(currentGameTick) ? Optional.of(clock) : Optional.empty();
    }

    private boolean valid(long now) {
        if (lastTick < UNSET || lastTick > now || skyHigh < UNSET || spell < UNSET || spell > lastTick
                || weatherTicks < 0 || weatherTicks > DAY_TICKS || windows < 0 || windows > MAX_WINDOWS
                || duskDay < UNSET || firstDeparture < UNSET || firstDeparture > lastTick) {
            return false;
        }
        if (lastTick == UNSET) {
            return skyHigh == UNSET && !raining && weatherTicks == 0 && !rainAfterDry && spell == UNSET
                    && !interrupted && windows == 0 && duskDay == UNSET && firstDeparture == UNSET;
        }
        if (skyHigh < 0 || weatherTicks == 0 || weatherTicks - 1L > lastTick
                || (rainAfterDry && (!raining || lastTick - weatherTicks < DAY_TICKS - 1L))) {
            return false;
        }
        if (spell == UNSET) {
            return !interrupted && windows == 0 && duskDay == UNSET && firstDeparture == UNSET;
        }
        if (spell < DAY_TICKS + MIN_RAIN_TICKS || (windows == 0) != (duskDay == UNSET)
                || (duskDay >= 0 && (skyHigh < DUSK_START || duskDay > (skyHigh - DUSK_START) / DAY_TICKS))) {
            return false;
        }
        // The spell began on the first clear tick after qualifying rain. The current measured run
        // cannot predate that boundary, and a rainy run cannot include a clear departure or requalify
        // without another full observed dry day. Saturation only makes this start a conservative bound.
        long observedRunStart = lastTick - (weatherTicks - 1L);
        if (observedRunStart < spell || raining && (observedRunStart == spell
                || rainAfterDry && observedRunStart - spell < DAY_TICKS
                || firstDeparture >= observedRunStart)) {
            return false;
        }
        return firstDeparture == UNSET || (windows > 0 && firstDeparture >= spell);
    }
}
