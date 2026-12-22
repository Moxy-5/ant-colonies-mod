package com.antcolonies.savanna.sandbox;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import org.junit.jupiter.api.Test;

class TermiteSandboxSessionTest {
    @Test
    void trialFoundingSceneReloadAndUnsafeRecords() {
        var data = new TermiteSandboxSession();
        var tag = data.save(new CompoundTag(), null);
        tag.putString("kind", "founding");
        var id = data.nextId();
        tag.putUUID("colony", id);
        tag.putLong("origin", HOME.asLong());
        tag.putLong("min", TermiteForkScene.min(HOME).asLong());
        tag.putLong("max", TermiteForkScene.max(HOME).asLong());
        var restored = TermiteSandboxSession.load(tag, null);
        assertEquals(new TermiteSandboxSession.Scene(id, HOME, TermiteSandboxSession.Kind.FOUNDING), restored.scene());
        assertEquals(tag, restored.save(new CompoundTag(), null));
        var wrongFamily = tag.copy();
        wrongFamily.putLong("family", tag.getLong("family") + 1);
        var unknown = tag.copy();
        unknown.putString("kind", "unknown");
        var legacy = tag.copy();
        legacy.putInt("format", 1);
        legacy.remove("family");
        for (var invalid : java.util.List.of(wrongFamily, unknown, legacy)) {
            var unread = TermiteSandboxSession.load(invalid, null);
            assertNull(unread.scene());
            assertEquals(invalid, unread.save(new CompoundTag(), null));
            assertThrows(IllegalStateException.class, () -> unread.build(null, HOME, TermiteSandboxSession.Kind.FOUNDING));
            assertThrows(IllegalStateException.class, () -> unread.clearForReset(null));
        }
    }

    @Test
    void shortageNeedsAnOwnedModernRecord() {
        var data = new TermiteSandboxSession();
        var tag = data.save(new CompoundTag(), null);
        var id = data.nextId();
        tag.putString("kind", "shortage");
        tag.putUUID("colony", id);
        tag.putLong("origin", HOME.asLong());
        tag.putLong("min", TermiteForkScene.min(HOME).asLong());
        tag.putLong("max", TermiteForkScene.max(HOME).asLong());
        var session = TermiteSandboxSession.load(tag, null);
        assertEquals(new TermiteSandboxSession.Scene(id, HOME, TermiteSandboxSession.Kind.SHORTAGE), session.scene());
        assertEquals(tag, session.save(new CompoundTag(), null));
        tag.putInt("format", 1);
        tag.remove("family");
        var legacy = TermiteSandboxSession.load(tag, null);
        assertNull(legacy.scene());
        assertThrows(IllegalStateException.class, () -> legacy.clearForReset(null));
        assertEquals(tag, legacy.save(new CompoundTag(), null));
    }

    @Test
    void growthUsesItsOwnSavedFootprintAndSeed() {
        var fresh = new TermiteSandboxSession();
        var tag = fresh.save(new CompoundTag(), null);
        tag.putInt("format", 3);
        tag.putString("kind", "growth-cathedral");
        var id = fresh.nextId();
        tag.putUUID("colony", id);
        tag.putLong("origin", HOME.asLong());
        tag.putLong("min", TermiteGrowthScene.min(HOME).asLong());
        tag.putLong("max", TermiteGrowthScene.max(HOME).asLong());
        tag.putLong("growthSeed", 42);
        var restored = TermiteSandboxSession.load(tag, null);
        assertEquals(new TermiteSandboxSession.Scene(id, HOME, TermiteSandboxSession.Kind.GROWTH_CATHEDRAL), restored.scene());
        assertEquals(tag, restored.save(new CompoundTag(), null));
        assertTrue(restored.scene().bounds().contains(HOME.above(12).getCenter()));
        assertFalse(new TermiteSandboxSession.Scene(id, HOME).bounds().contains(HOME.above(12).getCenter()));
        var older = tag.copy();
        older.putInt("format", 2);
        var wrongSeed = tag.copy();
        wrongSeed.putLong("growthSeed", 43);
        var noSeed = tag.copy();
        noSeed.remove("growthSeed");
        var oldBounds = tag.copy();
        oldBounds.putLong("max", TermiteForkScene.max(HOME).asLong());
        var oldKind = tag.copy();
        oldKind.putString("kind", "founding");
        for (var invalid : java.util.List.of(older, wrongSeed, noSeed, oldBounds, oldKind)) {
            var unread = TermiteSandboxSession.load(invalid, null);
            assertNull(unread.scene());
            assertEquals(invalid, unread.save(new CompoundTag(), null));
            assertThrows(IllegalStateException.class, () -> unread.clearForReset(null));
        }
    }

    private static final UUID ID = new UUID(6, 12);
    private static final BlockPos HOME = new BlockPos(-195, -45, 21);

    private static CompoundTag fork() {
        var tag = new TermiteSandboxSession().save(new CompoundTag(), null);
        tag.putString("kind", "fork");
        tag.putUUID("colony", ID);
        tag.putLong("origin", HOME.asLong());
        tag.putLong("min", TermiteForkScene.min(HOME).asLong());
        tag.putLong("max", TermiteForkScene.max(HOME).asLong());
        return tag;
    }

    @Test
    void saveRestoresOnlyTheExperimentReferenceAndRetiredIds() {
        var tag = fork();
        ListTag retired = new ListTag();
        retired.add(NbtUtils.createUUID(new UUID(0, 1)));
        tag.put("retired", retired);
        var session = TermiteSandboxSession.load(tag, null);
        assertEquals(new TermiteSandboxSession.Scene(ID, HOME), session.scene());
        assertEquals(tag, session.save(new CompoundTag(), null));
        var restored = TermiteSandboxSession.load(session.save(new CompoundTag(), null), null);
        assertEquals(session.scene(), restored.scene());
        assertNotEquals(restored.scene().patch(true), restored.scene().patch(false));
        for (boolean left : new boolean[] {true, false}) {
            assertTrue(restored.scene().bounds().contains(restored.scene().patch(left).getCenter()));
            assertTrue(restored.scene().bounds().contains(restored.scene().route(left).getCenter()));
        }
    }

    @Test
    void aDifferentLayoutOrMissingIdCannotAuthorizeReset() {
        var moved = fork();
        moved.putLong("max", HOME.asLong());
        var missing = fork();
        missing.remove("colony");
        var future = fork();
        future.putInt("format", 999);
        var retired = fork();
        var ids = new ListTag();
        ids.add(NbtUtils.createUUID(ID));
        retired.put("retired", ids);
        for (var tag : java.util.List.of(moved, missing, future, retired)) {
            var session = TermiteSandboxSession.load(tag, null);
            assertNull(session.scene());
            assertEquals(tag, session.save(new CompoundTag(), null), "invalid record was rewritten");
            assertThrows(IllegalStateException.class, () -> session.build(null, HOME));
            assertThrows(IllegalStateException.class, () -> session.clearForReset(null));
        }
    }

    @Test
    void oldSavesKeepTombstonesAndNewResetsNeedNoHistory() {
        var tag = fork();
        tag.putInt("format", 1);
        tag.remove("family");
        var old = UUID.randomUUID();
        var ids = new ListTag();
        ids.add(NbtUtils.createUUID(old));
        tag.put("retired", ids);
        var data = TermiteSandboxSession.load(tag, null);
        assertTrue(data.isRetired(old));
        assertFalse(data.isRetired(ID));
        var first = data.nextId();
        var upgraded = data.save(new CompoundTag(), null);
        var current = data.nextId();
        upgraded.putUUID("colony", current);
        var restored = TermiteSandboxSession.load(upgraded, null);
        assertTrue(restored.isRetired(first));
        assertTrue(restored.isRetired(old));
        assertFalse(restored.isRetired(current));
        assertFalse(restored.isRetired(new TermiteSandboxSession().nextId()));
        assertEquals(1, restored.save(new CompoundTag(), null).getList("retired", 11).size());
    }

    @Test
    void mutablePositionsCannotMoveTheReservedVolume() {
        var cursor = HOME.mutable();
        var scene = new TermiteSandboxSession.Scene(ID, cursor);
        cursor.set(BlockPos.ZERO);
        assertEquals(HOME, scene.origin());
        assertEquals(HOME.offset(-12, -12, -12), scene.min());
        assertEquals(HOME.offset(12, 4, 12), scene.max());
    }
}
