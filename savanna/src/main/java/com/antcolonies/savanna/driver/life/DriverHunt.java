package com.antcolonies.savanna.driver.life;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.colony.SavannaParts;

import net.minecraft.server.level.ServerLevel;

/** The hunt at dusk: the colony part {@code driver_hunt}. (Step 0: nobody goes out.) */
public final class DriverHunt {
    private final Colony colony;
    private final Set<UUID> out = new HashSet<>();

    public DriverHunt(Colony colony) {
        this.colony = colony;
    }

    public static Optional<DriverHunt> of(Colony colony) {
        return colony.part(SavannaParts.DRIVER_HUNT);
    }

    public boolean isOut(UUID ant) {
        return out.contains(ant);
    }

    public boolean isOn() {
        return !out.isEmpty();
    }

    public void tick(ServerLevel level) {
    }

    public String describe() {
        return isOn() ? out.size() + " out hunting" : "nobody hunting";
    }
}
