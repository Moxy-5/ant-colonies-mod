package com.antcolonies.savanna.sandbox;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.sandbox.Phase8Settlement.Authority;
import com.antcolonies.savanna.sandbox.Phase8Settlement.Founder;
import com.antcolonies.savanna.sandbox.Phase8Settlement.Pair;
import com.antcolonies.savanna.sandbox.Phase8Settlement.Starter;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled detached fixture: actual positioned bodies and block writes, no 8B activation or autonomous outcome claim. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8SettlementTests {
    @GameTest(template = "arena", batch = "p8_stalled_plot", skyAccess = true, timeoutTicks = 2600)
    public static void phase8ObservedDigStallReleasesWithoutEditing(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        var session = TermiteSandboxSession.get(level);
        var scene = session.build(level, origin, TermiteSandboxSession.Kind.LINEAGE_PAIR);
        Set<UUID> parents = Set.copyOf(session.lineageParents());
        var ledger = new Phase8Settlement(scene.colonyId(), origin, parents);
        var authority = new FixtureAuthority(session, scene);
        var plot = ledger.geometry(0);
        plot.ribs().forEach(p -> level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState()));
        var f = adult(level, scene.colonyId(), Sex.FEMALE, plot.mouth().east());
        var m = adult(level, session.lineageParents().getLast(), Sex.MALE, plot.mouth().west());
        var pair = authority.admit(level, f, m, origin);
        var child = ledger.reserve(level, authority, pair.id(), 0);
        h.assertTrue(child != null, "Expected the initial physical arrival to reserve one plot");
        var peg = plot.mouth().east(5);
        place(m, peg);
        long start = level.getGameTime();
        h.assertTrue(!ledger.release(level, authority, pair.id()), "A temporary visible displacement invalidated the full lease");
        var original = plot.digCells().stream().map(level::getBlockState).toList();
        h.onEachTick(() -> {
            long elapsed = level.getGameTime() - start;
            boolean released = ledger.release(level, authority, pair.id());
            h.assertTrue(!released || elapsed >= 2400, "The interrupted lease released before the full stall");
            if (!released && elapsed < 2421) return;
            h.assertTrue(f.isAlive() && m.isAlive() && level.getEntity(f.getUUID()) == f
                    && level.getEntity(m.getUUID()) == m && m.blockPosition().equals(peg)
                    && released && !ledger.release(level, authority, pair.id())
                    && !ledger.ownsPair(pair.id()) && ColonyManager.get(level).getColony(child) == null
                    && original.equals(plot.digCells().stream().map(level::getBlockState).toList()),
                    "Known stalled bodies did not release exactly once, or untouched ground/owner changed");
            SavannaMod.LOGGER.info("[p8-stalled-plot] t={} pair={} both native bodies loaded; one five blocks away; exact lease expired without edit or daughter",
                    level.getGameTime(), pair.id());
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "p8_dormant_plot", skyAccess = true, timeoutTicks = 800)
    public static void phase8DetachedPlotClaimsAndKingSeal(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(32, 30, 24));
        var session = TermiteSandboxSession.get(level);
        var scene = session.build(level, origin, TermiteSandboxSession.Kind.LINEAGE_PAIR);
        Set<UUID> parents = Set.copyOf(session.lineageParents());
        var ledger = new Phase8Settlement(scene.colonyId(), origin, parents);
        var authority = new FixtureAuthority(session, scene);
        var plot = ledger.geometry(0);
        var other = ledger.geometry(2);
        for (var site : java.util.List.of(plot, other))
            site.ribs().forEach(p -> level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState()));
        var female = adult(level, scene.colonyId(), Sex.FEMALE, plot.mouth().east());
        var male = adult(level, session.lineageParents().getLast(), Sex.MALE, plot.mouth().west());
        var pair = authority.admit(level, female, male, origin);
        var secondF = adult(level, female.natal(), Sex.FEMALE, other.mouth().east());
        var secondM = adult(level, male.natal(), Sex.MALE, other.mouth().west());
        var second = authority.admit(level, secondF, secondM, origin);

        // Foreign ground is a refusal, not an opportunity to overwrite the expected soil.
        var substituted = plot.mouth().below();
        level.setBlockAndUpdate(substituted, Blocks.EMERALD_BLOCK.defaultBlockState());
        h.assertTrue(!ledger.available(level, authority, pair.id(), 0)
                && ledger.reserve(level, authority, pair.id(), 0) == null && authority.dirty == 0,
                "An unauthorized floor admitted a claim");
        level.setBlockAndUpdate(substituted, Blocks.GRASS_BLOCK.defaultBlockState());
        var child = ledger.reserve(level, authority, pair.id(), 0);
        h.assertTrue(child != null && authority.dirty == 1 && ColonyManager.get(level).getColony(child) == null,
                "No exact reserved child or child was prematurely created");
        place(secondF, plot.mouth().north(2));
        place(secondM, plot.mouth().south());
        h.assertTrue(ledger.reserve(level, authority, second.id(), 0) == null && authority.dirty == 1,
                "A second pair acquired the same plot");
        place(secondF, other.mouth().east());
        place(secondM, other.mouth().west());
        var otherId = ledger.reserve(level, authority, second.id(), 2);
        h.assertTrue(otherId != null && !otherId.equals(child), "An independent marked plot should have a distinct reservation");
        secondF.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.assertTrue(!ledger.release(level, authority, second.id()), "An absent peer falsely released a valid lease");
        h.assertTrue(secondM.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !secondM.isAlive(),
                "Fixture did not produce a real second-plot loss");
        authority.confirmed.add(secondM.getUUID());
        h.assertTrue(ledger.release(level, authority, second.id()) && !ledger.release(level, authority, second.id())
                && ColonyManager.get(level).getColony(otherId) == null, "Death did not release a claim exactly once");
        h.assertTrue(ledger.seal(level, authority, pair.id(), male) == null, "Partial chamber was marked sealed");

        var dug = new HashSet<BlockPos>();
        var nextAt = new long[]{level.getGameTime() + 8};
        h.onEachTick(() -> {
            if (level.getGameTime() < nextAt[0]) return;
            nextAt[0] += 8;
            if (dug.size() < plot.digCells().size()) {
                // Test-controlled physical approach; the real owner's exact dig method must do each block edit.
                var stands = new HashSet<>(dug);
                stands.add(plot.mouth());
                BlockPos target = plot.digCells().stream().filter(p -> !dug.contains(p))
                        .filter(p -> stands.stream().anyMatch(s -> s.distManhattan(p) == 1)).findFirst().orElseThrow();
                BlockPos from = stands.stream().filter(p -> p.distManhattan(target) == 1).findFirst().orElseThrow();
                TermiteAlateEntity digger = dug.size() % 2 == 0 ? female : male;
                place(digger, from);
                h.assertTrue(ledger.dig(level, authority, pair.id(), digger, target) && level.isEmptyBlock(target),
                        "A real female/male controlled dig failed at " + target.toShortString());
                dug.add(target);
                return;
            }
            place(female, plot.room().getFirst());
            place(male, plot.mouth().below());
            var floor = plot.room().getFirst().below();
            var old = level.getBlockState(floor);
            level.setBlockAndUpdate(floor, Blocks.EMERALD_BLOCK.defaultBlockState());
            h.assertTrue(ledger.seal(level, authority, pair.id(), male) == null && level.isEmptyBlock(plot.mouth()),
                    "Altered support allowed the male to seal");
            level.setBlockAndUpdate(floor, old);
            h.assertTrue(ledger.seal(level, authority, pair.id(), female) == null && level.isEmptyBlock(plot.mouth()),
                    "The female closed the entrance as if she were the recorded male");
            var seal = ledger.seal(level, authority, pair.id(), male);
            h.assertTrue(seal != null && seal.daughter().equals(child) && seal.starter().equals(pair.starter())
                    && !level.isEmptyBlock(plot.mouth()) && ColonyManager.get(level).getColony(child) == null,
                    "No exact physical plug, exact starter receipt or dormant-only daughter disposition");
            var exactFemale = new Phase8Tandem.Member(female.getUUID(), female.natal(), Sex.FEMALE);
            var exactMale = new Phase8Tandem.Member(male.getUUID(), male.natal(), Sex.MALE);
            var saved = ledger.save();
            var rebooted = Phase8Settlement.read(saved, scene.colonyId(), origin, parents, level.getGameTime());
            h.assertTrue(saved.equals(rebooted.save()) && seal.equals(rebooted.initialSeal(level, authority, pair.id()))
                    && rebooted.ownsMember(exactFemale) && rebooted.ownsMember(exactMale)
                    && rebooted.seal(level, authority, pair.id(), male) == null && !rebooted.release(level, authority, pair.id()),
                    "The actual seal was not authenticated or could be replayed/released");
            h.assertTrue(!rebooted.acknowledgeBound(level, authority, seal) && !rebooted.rejectUnboundDeath(level, authority, pair.id()),
                    "Unpublished seal was bound or cancelled without positive evidence");
            // Codec/reconciliation control only: independent fixture authority describes a positive publication.
            // The real native C1 binding and C2 retirement are not claimed by this detached test.
            var acknowledged = Phase8Settlement.read(saved, scene.colonyId(), origin, parents, level.getGameTime());
            authority.published.add(child);
            h.assertTrue(acknowledged.acknowledgeBound(level, authority, seal) && acknowledged.bound(pair.id()),
                    "A positive publication did not become a durable terminal acknowledgement");
            var newer = acknowledged.save();
            var afterTear = Phase8Settlement.read(newer, scene.colonyId(), origin, parents, level.getGameTime());
            authority.published.clear(); // Newer saved plot with older/unavailable child state.
            h.assertTrue(afterTear.bound(pair.id()) && afterTear.ownsMember(exactFemale) && afterTear.ownsMember(exactMale)
                    && afterTear.initialSeal(level, authority, pair.id()) == null
                    && seal.equals(afterTear.recordedSeal(pair.id())), "Torn acknowledgement allowed another initial bind");

            h.assertTrue(male.hurt(level.damageSources().genericKill(), Float.MAX_VALUE) && !male.isAlive(),
                    "Fixture did not produce real male death after physical closure");
            authority.confirmed.add(male.getUUID());
            h.assertTrue(!afterTear.rejectUnboundDeath(level, authority, pair.id())
                    && rebooted.rejectUnboundDeath(level, authority, pair.id())
                    && !rebooted.ownsMember(exactFemale) && !rebooted.ownsMember(exactMale)
                    && rebooted.recordedSeal(pair.id()) == null && rebooted.initialSeal(level, authority, pair.id()) == null
                    && !level.isEmptyBlock(plot.mouth()) && ColonyManager.get(level).getColony(child) == null,
                    "Failed unbound seal minted, rewrote terrain, or rolled back a positive older/unknown published child");
            SavannaMod.LOGGER.info("[p8-plot-controlled] prepared pair={} child={} digs={} sealedTick={} exactStarter={} noDaughterBeforeBinding; death-before-bind rejected; simulated acknowledged tear held",
                    pair.id(), child, dug.size(), seal.sealedAt(), seal.starter().token());
            h.succeed();
        });
    }

    private static TermiteAlateEntity adult(ServerLevel level, UUID natal, Sex sex, BlockPos at) {
        var body = java.util.Objects.requireNonNull(SavannaEntities.TERMITE_ALATE.get().create(level));
        body.bind(UUID.randomUUID(), natal, sex);
        body.setNoAi(true);
        place(body, at);
        if (!level.addFreshEntity(body)) throw new IllegalStateException("Fixture adult insertion failed.");
        return body;
    }

    private static void place(TermiteAlateEntity body, BlockPos at) {
        body.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        body.setOnGround(true);
    }

    private static final class FixtureAuthority implements Authority {
        private final TermiteSandboxSession session;
        private final TermiteSandboxSession.Scene scene;
        private final Map<UUID, Pair> pairs = new HashMap<>();
        private final Set<UUID> confirmed = new HashSet<>();
        private final Set<UUID> published = new HashSet<>();
        int dirty;

        FixtureAuthority(TermiteSandboxSession session, TermiteSandboxSession.Scene scene) {
            this.session = session;
            this.scene = scene;
        }

        Pair admit(ServerLevel level, TermiteAlateEntity f, TermiteAlateEntity m, BlockPos base) {
            var token = Phase8DepartureAuthority.starterToken(new Phase8DepartureAuthority.Member(m.natal(), m.getUUID(), Sex.MALE));
            var pair = new Pair(UUID.randomUUID(), new Founder(f.natal(), f.getUUID()), new Founder(m.natal(), m.getUUID()),
                    new Starter(token, m.natal(), m.getUUID(), base, 1, level.getGameTime()), level.getGameTime());
            pairs.put(pair.id(), pair);
            return pair;
        }

        @Override public boolean arenaReady(ServerLevel level, UUID id, BlockPos origin) {
            return session.scene() == scene && scene.colonyId().equals(id) && scene.origin().equals(origin);
        }
        @Override public Pair currentPair(ServerLevel level, UUID id) { return pairs.get(id); }
        @Override public boolean confirmedDeath(ServerLevel level, Founder member) { return confirmed.contains(member.member()); }
        @Override public boolean publishedBirth(ServerLevel level, Phase8Settlement.Seal seal) { return published.contains(seal.daughter()); }
        @Override public void dirty() { dirty++; }
    }
}
