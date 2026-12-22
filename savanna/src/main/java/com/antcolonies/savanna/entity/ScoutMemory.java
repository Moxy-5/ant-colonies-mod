package com.antcolonies.savanna.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * What one Matabele scout remembers of its own searching (raid scouts search like real ants, 2026-11-04; the colony
 * keeps no map of searched land): its favourite direction out of the nest, which it goes back to trip after trip (route
 * and site fidelity in ponerine ants, Fresneau 1985), how far out it searches now (its reach), how many trips in a row it
 * came home empty, and how far out its last find was. Saved on the ant. A trip under way is not saved, with a find or
 * without (review R11-15, left so on purpose: quit while a scout runs home with a find and that find is lost; its
 * memory was bent toward the spot when it chose it, so its next trip goes that way again). The rules that change it are in
 * {@code colony.Scouts} ({@code cameHomeEmpty}, {@code foundBy}); the walk that uses it is {@code MatabeleScoutGoal}.
 */
public final class ScoutMemory {
    private static final String TAG = "matabeleScout";

    /** Its favourite direction (radians, Minecraft's flat angle: 0 east, a quarter turn south); NaN before its first trip. */
    private double heading = Double.NaN;
    /** How far from the nest it searches now (blocks); 0 before its first trip. */
    private int reach;
    /** Trips in a row it searched and came home empty. */
    private int emptyTrips;
    private static final int HISTORY = 3;
    private final List<Double> emptyWays = new ArrayList<>(HISTORY);

    public void searchedEmpty(double bearing) {
        if (emptyWays.size() == HISTORY) emptyWays.removeFirst();
        emptyWays.add(wrap(bearing));
        emptyTrips++;
    }

    public List<Double> emptyWays() {
        return List.copyOf(emptyWays);
    }

    public boolean hasHeading() {
        return !Double.isNaN(heading);
    }

    public double heading() {
        return heading;
    }

    public void setHeading(double heading) {
        this.heading = wrap(heading);
    }

    /** Its reach, or {@code first} (the species' first range) before its first trip. */
    public int reach(int first) {
        return reach > 0 ? reach : first;
    }

    public void setReach(int reach) {
        this.reach = reach;
    }

    public int emptyTrips() {
        return emptyTrips;
    }

    public void setEmptyTrips(int emptyTrips) {
        this.emptyTrips = emptyTrips;
        if (emptyTrips == 0) emptyWays.clear();
    }

    /** An angle brought into 0 to a full turn. */
    public static double wrap(double angle) {
        double full = Math.PI * 2;
        double wrapped = angle % full;
        return wrapped < 0 ? wrapped + full : wrapped;
    }

    void save(CompoundTag tag) {
        if (!hasHeading() && reach <= 0) {
            return;
        }
        CompoundTag mine = new CompoundTag();
        if (hasHeading()) {
            mine.putDouble("heading", heading);
        }
        mine.putInt("reach", reach);
        mine.putInt("emptyTrips", emptyTrips);
        for (int i = 0; i < emptyWays.size(); i++) mine.putDouble("miss" + i, emptyWays.get(i));
        tag.put(TAG, mine);
    }

    void load(CompoundTag tag) {
        if (!tag.contains(TAG)) {
            return;
        }
        CompoundTag mine = tag.getCompound(TAG);
        heading = mine.contains("heading") ? wrap(mine.getDouble("heading")) : Double.NaN;
        reach = mine.getInt("reach");
        emptyTrips = mine.getInt("emptyTrips");
        emptyWays.clear();
        for (int i = 0; i < Math.min(HISTORY, emptyTrips) && mine.contains("miss" + i); i++) {
            double bearing = mine.getDouble("miss" + i);
            if (Double.isFinite(bearing)) emptyWays.add(wrap(bearing));
        }
    }
}
