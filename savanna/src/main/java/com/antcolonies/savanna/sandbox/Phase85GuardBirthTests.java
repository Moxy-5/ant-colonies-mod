package com.antcolonies.savanna.sandbox;

import com.antcolonies.colony.Colony;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Regression: an accepted death after enrollment, but before the very first tick, must stay accepted. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase85GuardBirthTests {
    @GameTest(template = "arena", batch = "phase85guardbirth", timeoutTicks = 160, skyAccess = true)
    public static void phase85NoGuardResurrection(GameTestHelper h) {
        var level = h.getLevel();
        var s = TermiteSandboxSession.get(level);
        s.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var c = s.lineageColony(level, false);
        var ranks = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var old = ranks.getSoldiers(level).stream().filter(a -> a.getRank() == Rank.MAJOR).findFirst().orElseThrow();
        h.assertTrue(old.tickCount == 0 && old.isAlive() && ranks.count(Rank.MAJOR) == 1, "missing fresh major");
        snapshot(h, c, old, -1);
        old.hurt(old.damageSources().starve(), 1000);
        h.assertTrue(!old.isAlive() && ranks.count(Rank.MAJOR) == 0, "not an accepted death");
        boolean[] drift = {snapshot(h, c, old, 0)};
        for (int tick : new int[] {1, 2, 25, 70}) {
            h.runAfterDelay(tick, () -> {
                drift[0] |= snapshot(h, c, old, tick);
                if (tick == 70) {
                    h.assertTrue(!drift[0] && level.getEntity(old.getUUID()) == null, "lost guard resurrected or left an uncounted body");
                    h.succeed();
                }
            });
        }
    }

    private static boolean snapshot(GameTestHelper h, Colony c, TermiteSoldierEntity old, int dt) {
        var level = h.getLevel();
        var ranks = c.part(SavannaParts.SOLDIERS).orElseThrow();
        int counted = ranks.count(Rank.MAJOR);
        int inside = c.population().inside(Rank.MAJOR.caste());
        long physical = ranks.getSoldiers(level).stream().filter(a -> a.getRank() == Rank.MAJOR).count();
        SavannaMod.LOGGER.info("[p85-birth] dt={} clock={} body={} ticks={} alive={} hp={} present={} removed={} physical={} inside={} count={}",
                dt, level.getGameTime(), old.getUUID(), old.tickCount, old.isAlive(), old.getHealth(),
                level.getEntity(old.getUUID()) == old, old.isRemoved(), physical, inside, counted);
        return old.isAlive() || counted != 0 || physical + inside != counted;
    }
}
