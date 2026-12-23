package com.antcolonies.savanna.sandbox;

import com.antcolonies.ModEvents;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.SavannaMod;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8TornDaughterTests {
    private Phase8TornDaughterTests() {}

    @GameTest(template = "arena", batch = "p8_older_arena_child", timeoutTicks = 27000, skyAccess = true)
    public static void phase8OlderArenaPreservesTheExactDaughterWithoutActivatingIt(GameTestHelper h) {
        Phase8LiveBindingFixture.startWithPublished(h, proof -> {
            var level = h.getLevel();
            var storage = level.getDataStorage();
            var newestSession = TermiteSandboxSession.get(level);
            var newestManager = ColonyManager.get(level);
            var child = proof.child();
            var id = child.getId();
            var realQueen = child.getQueen(level);
            var realKing = child.getKing(level);
            h.assertTrue(realQueen != null && realKing != null && child.lineageBirthAllowed(level),
                    "Expected verified genuine newer native royals before the controlled SavedData splice");
            var earlier = proof.preclaimSession().copy();
            var torn = TermiteSandboxSession.load(earlier, level.registryAccess());
            h.assertTrue(torn.isRetired(id) && !torn.owns(id), "The older arena did not lack this later birth");
            try {
                storage.set("antcolonies_termite_sandbox", torn);
                h.assertTrue(!child.lineageBirthAllowed(level) && !torn.rejectsRetiredEntity(realQueen)
                                && !torn.rejectsRetiredEntity(realKing) && !torn.owns(id),
                        "A real registered daughter was deleted by family inference or accidentally activated");
                var pre = new EntityTickEvent.Pre(realQueen);
                ModEvents.beforeColonyMemberTick(pre);
                h.assertTrue(pre.isCanceled(), "Existing native child clock/AI was not held behind absent arena authority");

                var emptied = new CompoundTag();
                emptied.putInt("format", 2);
                emptied.putLong("family", earlier.getLong("family"));
                emptied.putString("kind", "empty");
                emptied.put("retired", new ListTag());
                var beforeArena = TermiteSandboxSession.load(emptied, level.registryAccess());
                storage.set("antcolonies_termite_sandbox", beforeArena);
                h.assertTrue(beforeArena.isRetired(id) && !beforeArena.rejectsRetiredEntity(realQueen)
                        && !beforeArena.owns(id) && !child.lineageBirthAllowed(level),
                        "Older empty arena deleted or activated a separately saved exact birth");
                storage.set("antcolonies_termite_sandbox", torn);

                var retired = earlier.copy();
                var ids = new ListTag();
                ids.add(NbtUtils.createUUID(id));
                retired.put("retired", ids);
                h.assertTrue(TermiteSandboxSession.load(retired, level.registryAccess()).rejectsRetiredEntity(realQueen),
                        "Preservation overrode an actual explicit retirement");

                var raw = child.save();
                raw.getCompound(RoyalLineage.KEY).putInt("format", Integer.MAX_VALUE);
                var children = new ListTag();
                children.add(raw);
                var managerTag = new CompoundTag();
                managerTag.put("colonies", children);
                var unread = ColonyManager.loadForTests(managerTag, level.getGameTime());
                storage.set("antcolonies_colonies", unread);
                h.assertTrue(unread.hasUnreadDaughterAt(com.antcolonies.savanna.SavannaSpecies.MACROTERMES,
                                com.antcolonies.savanna.colony.SavannaParts.TERMITE_TRIAL, child.getCenter(), null)
                                && !unread.hasUnreadDaughterAt(com.antcolonies.savanna.SavannaSpecies.MACROTERMES,
                                com.antcolonies.savanna.colony.SavannaParts.TERMITE_TRIAL, child.getCenter(), id),
                        "Preserved unread birth failed its precise site-reservation rule");
                h.assertTrue(unread.getColony(id) == null && unread.inactiveVersion(id) && !torn.rejectsRetiredEntity(realQueen)
                                && !torn.owns(id) && unread.save(new CompoundTag(), level.registryAccess())
                                    .getList("colonies", Tag.TAG_COMPOUND).getCompound(0).equals(raw),
                        "Unread exact birth was not preserved inert, byte-for-byte");

                raw.getCompound(RoyalLineage.KEY).getCompound("birth").putUUID("kingNatal", java.util.UUID.randomUUID());
                var wrongNatal = ColonyManager.loadForTests(managerTag, level.getGameTime());
                storage.set("antcolonies_colonies", wrongNatal);
                h.assertTrue(torn.rejectsRetiredEntity(realQueen),
                        "A borrowed family with the wrong natal owner bypassed real retirement");
                SavannaMod.LOGGER.info("[phase8-torn-daughter] retained registered and unread {} in genuine older preclaim arena; inert, no new ownership",
                        id);
            } finally {
                storage.set("antcolonies_colonies", newestManager);
                storage.set("antcolonies_termite_sandbox", newestSession);
            }
            h.succeed();
            return null;
        });
    }
}
