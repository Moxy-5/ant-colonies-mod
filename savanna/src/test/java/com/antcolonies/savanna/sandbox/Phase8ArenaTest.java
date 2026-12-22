package com.antcolonies.savanna.sandbox;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class Phase8ArenaTest {
    private static final BlockPos SITE = new BlockPos(56, 80, -66);

    @Test
    void lineageFormatOwnsBothParentsButDistinguishesDaughterReservationAndCommit() {
        var fresh = new TermiteSandboxSession();
        var save = fresh.save(new CompoundTag(), null);
        UUID first = fresh.nextId(), second = fresh.nextId(), daughter = fresh.nextId(), reserved = fresh.nextId();
        UUID unused = fresh.nextId();
        save.putInt("format", 6);
        save.putString("kind", "lineage-pair");
        save.putUUID("colony", first);
        save.putLong("origin", SITE.asLong());
        save.putLong("min", Phase8Arena.min(SITE).asLong());
        save.putLong("max", Phase8Arena.max(SITE).asLong());
        var claims = new ListTag();
        claims.add(claim(1, daughter, true));
        claims.add(claim(2, reserved, false));
        var lineage = new CompoundTag();
        lineage.putUUID("secondParent", second);
        lineage.put("claims", claims);
        save.put("lineage", lineage);

        var loaded = TermiteSandboxSession.load(save, null);
        assertEquals(List.of(first, second), loaded.lineageParents());
        assertTrue(loaded.owns(first) && loaded.owns(second) && loaded.owns(daughter));
        assertFalse(loaded.owns(reserved));
        assertTrue(loaded.lineageReserved(reserved));
        assertFalse(loaded.lineageReserved(unused));
        assertTrue(loaded.isRetired(reserved)); // stale or premature bodies must not register
        assertTrue(loaded.isRetired(unused));
        assertFalse(loaded.isRetired(second));
        assertEquals(save, loaded.save(new CompoundTag(), null));

        var duplicatePlot = save.copy();
        duplicatePlot.getCompound("lineage").getList("claims", 10).getCompound(1).putInt("plot", 1);
        var duplicateDaughter = save.copy();
        duplicateDaughter.getCompound("lineage").getList("claims", 10).getCompound(1).putUUID("daughter", daughter);
        var invalidCommit = save.copy();
        invalidCommit.getCompound("lineage").getList("claims", 10).getCompound(1).putByte("committed", (byte) 2);
        var foreign = save.copy();
        foreign.getCompound("lineage").putUUID("secondParent", UUID.randomUUID());
        var earlierFormat = save.copy();
        earlierFormat.putInt("format", 5);
        var changedExtent = save.copy();
        changedExtent.putLong("max", Phase8Arena.max(SITE).east().asLong());
        var futureEnvelope = save.copy();
        futureEnvelope.putString("futureArena", "preserve-full-blob");
        var futureOwnership = save.copy();
        futureOwnership.getCompound("lineage").putString("futureOwnership", "preserve-full-blob");
        var futureClaim = save.copy();
        futureClaim.getCompound("lineage").getList("claims", 10).getCompound(0)
                .putString("futureClaim", "preserve-full-blob");
        var futureFormat = save.copy();
        futureFormat.putInt("format", 7);
        for (var invalid : List.of(duplicatePlot, duplicateDaughter, invalidCommit, foreign, earlierFormat, changedExtent,
                futureEnvelope, futureOwnership, futureClaim, futureFormat)) {
            var unread = TermiteSandboxSession.load(invalid, null);
            assertNull(unread.scene());
            assertFalse(unread.owns(second));
            assertFalse(unread.isRetired(second));
            assertThrows(IllegalStateException.class, () -> unread.clearForReset(null));
            assertThrows(IllegalStateException.class, () -> unread.build(null, SITE, TermiteSandboxSession.Kind.LINEAGE));
            assertEquals(invalid, unread.save(new CompoundTag(), null));
        }
    }

    private static CompoundTag claim(int plot, UUID daughter, boolean committed) {
        var tag = new CompoundTag();
        tag.putInt("plot", plot);
        tag.putUUID("pair", UUID.randomUUID());
        tag.putUUID("daughter", daughter);
        tag.putBoolean("committed", committed);
        return tag;
    }
}
