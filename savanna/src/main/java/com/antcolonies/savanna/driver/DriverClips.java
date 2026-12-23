package com.antcolonies.savanna.driver;

import com.antcolonies.savanna.entity.DriverAnt;

/** Which clip an ant plays at her work, and when its moment comes. (Step 0; the animation session's.) */
public final class DriverClips {
    public enum Moment {
        DIG_BREAK("dig", 0.6F), DIG_DOWN_BREAK("dig_down", 0.45F), LOAD_UP("load", 0.8F), DROP_GO("drop", 0.43F), PICK_UP("pick_up", 0.5F),
        FEED_GIVE("feed", 0.57F), EGG_OUT("lay", 0.56F);

        private final String clip;
        /** How far through the clip it comes. (Step 0's guess.) */
        private final float share;

        Moment(String clip, float share) {
            this.clip = clip;
            this.share = share;
        }
    }

    private static final int BLEND = 3;

    private DriverClips() {
    }

    /** The clip if this ant has it, else the stand-in. */
    public static String or(DriverAnt ant, String wanted, String standIn) {
        return ant.clipTicks(wanted) > 0 ? wanted : standIn;
    }

    /** Ticks from act() to the moment, the 3 ticks of blend counted; about half a second if the clip is missing. */
    public static int at(DriverAnt ant, Moment moment) {
        int ticks = ant.clipTicks(moment.clip);
        return BLEND + (ticks > 0 ? Math.round(ticks * moment.share) : 10);
    }
}
