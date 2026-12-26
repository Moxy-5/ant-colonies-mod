package com.antcolonies.savanna.driver;

import com.antcolonies.entity.body.Clips;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.entity.DriverAnt;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Which clip a driver ant plays, and the tick at which something happens in it. The moments are marks in the clip files
 * themselves, written by {@code tools/driver_ant_clips.py} ({@code MARKS} there), so a clip that is made anew takes its
 * moment along and no seconds are typed here. What each clip is for: {@code docs/plans/driver-ants-game/clips.md}.
 */
public final class DriverClips {
    /** The ticks {@link DriverAnt#act} blends into a clip before it runs. */
    private static final int BLEND = 3;

    /** Something that happens in a clip: the clip, the one that stands in for it, and the mark both carry. */
    public enum Moment {
        /** The cubes break out of the wall. */
        DIG_BREAK("dig", null, "break"),
        /** The cubes break out of the ground in front of her. */
        DIG_DOWN_BREAK("dig_down", "dig", "break"),
        /** She has reared up and waves: from now on others come. */
        CALL_HEARD("call", "look", "heard"),
        /** The load of loose soil leaves the ground. */
        LOAD_UP("load", null, "up"),
        /** Her jaws let the load go. */
        DROP_GO("drop", null, "go"),
        /** Her jaws have the crumb. */
        PICK_UP("pick_up", "pull", "up"),
        /** The crumb lies by the grubs. */
        LAY_DOWN("lay_down", "drop", "go"),
        /** Her feelers strike the one who sleeps: now that one plays {@code wake_up}. */
        WAKE_TOUCH("wake_other", null, "touch"),
        /** Her jaws have the egg, to turn it. */
        EGG_UP("egg_turn", null, "up"),
        /** The egg lies again, turned over. */
        EGG_DOWN("egg_turn", null, "go"),
        /** The nurse lets go of the crumb: the grub has it. */
        FEED_GIVE("feed", null, "give"),
        /** The egg lies on the ground behind the queen. */
        EGG_OUT("lay", null, "out");

        private final String clip;
        @Nullable
        private final String standIn;
        private final String mark;

        Moment(String clip, @Nullable String standIn, String mark) {
            this.clip = clip;
            this.standIn = standIn;
            this.mark = mark;
        }
    }

    private DriverClips() {
    }

    private static Clips of(DriverAnt ant) {
        return Clips.of(SavannaMod.class, SavannaMod.MODID, BuiltInRegistries.ENTITY_TYPE.getKey(ant.getType()).getPath());
    }

    /** The clip if this ant has it, else the stand-in. */
    public static String or(DriverAnt ant, String wanted, String standIn) {
        return of(ant).has(wanted) ? wanted : standIn;
    }

    /**
     * Ticks from {@link DriverAnt#act} to the moment, the blend counted; the stand-in's if the clip is missing. An ant
     * that has neither (a soldier loads no soil) gets the blend alone, so whoever waits for it never waits for ever.
     */
    public static int at(DriverAnt ant, Moment moment) {
        return at(ant, moment.standIn == null ? moment.clip : or(ant, moment.clip, moment.standIn), moment.mark);
    }

    /** The same for any clip and any mark in it (the marks of each clip are in {@code clips.md}). */
    public static int at(DriverAnt ant, String clip, String mark) {
        Clips.Mark m = of(ant).mark(clip, mark);
        return BLEND + (m == null ? 0 : m.tick());
    }
}
