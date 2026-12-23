package com.antcolonies.savanna.sandbox;

import java.util.function.Consumer;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Positive control for first-tick health initialization after a genuine rescue veto. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase85GuardVetoTests {
    @GameTest(template = "arena", batch = "phase85guardveto", timeoutTicks = 180, skyAccess = true)
    public static void phase85GuardVetoKeepsFirstTickHealth(GameTestHelper h) {
        var level = h.getLevel();
        var s = TermiteSandboxSession.get(level);
        s.startLineage(level, h.absolutePos(new BlockPos(32, 30, 24)), TermiteSandboxSession.Kind.LINEAGE_FLIGHT);
        var c = s.lineageColony(level, false);
        var ranks = c.part(SavannaParts.SOLDIERS).orElseThrow();
        var saved = ranks.getSoldiers(level).stream().filter(a -> a.getRank() == Rank.MINOR).findFirst().orElseThrow();
        var control = ranks.getSoldiers(level).stream().filter(a -> a.getRank() == Rank.MAJOR).findFirst().orElseThrow();
        h.assertTrue(saved.tickCount == 0 && control.tickCount == 0 && saved.isAlive() && control.isAlive(), "missing new guards");
        int[] vetoes = {0};
        Consumer<LivingDeathEvent> rescue = event -> {
            if (event.getEntity() != saved) return;
            vetoes[0]++;
            saved.setHealth(1);
            event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(rescue);
        try {
            saved.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        } finally {
            NeoForge.EVENT_BUS.unregister(rescue);
        }
        h.assertTrue(vetoes[0] == 1 && saved.isAlive() && saved.getHealth() == 1
                && ranks.count(Rank.MINOR) == 1, "canceled first-tick loss changed ownership");
        h.runAfterDelay(25, () -> {
            SavannaMod.LOGGER.info("[p85-veto] saved={} vetoes={} hp={}/{} control={} hp={}/{} count={}/{}",
                    saved.getUUID(), vetoes[0], saved.getHealth(), saved.getMaxHealth(), control.getUUID(),
                    control.getHealth(), control.getMaxHealth(), ranks.count(Rank.MINOR), ranks.count(Rank.MAJOR));
            h.assertTrue(saved.isAlive() && control.isAlive() && saved.tickCount > 0 && control.tickCount > 0
                    && saved.getHealth() == saved.getMaxHealth() && control.getHealth() == control.getMaxHealth()
                    && level.getEntity(saved.getUUID()) == saved && level.getEntity(control.getUUID()) == control
                    && ranks.count(Rank.MINOR) == 1 && ranks.count(Rank.MAJOR) == 1
                    && ranks.getSoldiers(level).size() == 2, "first-tick profile or enrolled guards changed");
            saved.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            saved.die(level.damageSources().genericKill());
            h.assertTrue(!saved.isAlive() && ranks.count(Rank.MINOR) == 0 && ranks.count(Rank.MAJOR) == 1,
                    "accepted death not counted exactly once");
            h.succeed();
        });
    }
}
