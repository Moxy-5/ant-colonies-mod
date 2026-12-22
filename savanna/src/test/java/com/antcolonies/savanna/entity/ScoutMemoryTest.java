package com.antcolonies.savanna.entity;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoutMemoryTest {
    @Test
    void remembersOnlyThreeRecentMissesAcrossSavesAndAcceptsOlderSaves() {
        var scout = new ScoutMemory();
        scout.setHeading(1.0);
        for (int i = 0; i < 4; i++) scout.searchedEmpty(i);
        var tag = new CompoundTag();
        scout.save(tag);
        var loaded = new ScoutMemory();
        loaded.load(tag);
        assertEquals(List.of(1.0, 2.0, 3.0), loaded.emptyWays());
        assertEquals(4, loaded.emptyTrips());
        var old = tag.getCompound("matabeleScout");
        for (int i = 0; i < 3; i++) old.remove("miss" + i);
        loaded.load(tag);
        assertTrue(loaded.emptyWays().isEmpty());
        assertEquals(4, loaded.emptyTrips());
        assertEquals(1.0, loaded.heading());
    }
}
