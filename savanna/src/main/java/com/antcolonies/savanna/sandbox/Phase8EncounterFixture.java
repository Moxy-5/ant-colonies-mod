package com.antcolonies.savanna.sandbox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8DepartureAuthority;
import com.antcolonies.savanna.colony.Phase8DepartureLedger;
import com.antcolonies.savanna.colony.Phase8Development;
import com.antcolonies.savanna.colony.Phase8FlightClock;
import com.antcolonies.savanna.colony.Phase8FlightProgress;
import com.antcolonies.savanna.colony.Phase8Tandem;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * GameTest-only isolation of the ground controller. The actors, supports and later movement are real;
 * the prepared historical departure, male receipt and shed are NOT evidence of earning or flying.
 * Install only once on fresh parents and before any encounter. No pair/claim is injected.
 */
final class Phase8EncounterFixture {
    final ServerLevel level;
    final TermiteSandboxSession session;
    final Phase8FlightScene host;
    final BlockPos origin;
    final long spell;
    private final Map<TermiteAlateEntity, CompoundTag> rows = new LinkedHashMap<>();

    Phase8EncounterFixture(ServerLevel level, long beganAt) {
        this.level = level;
        session = TermiteSandboxSession.get(level);
        host = Objects.requireNonNull(session.activeFlight());
        origin = session.scene().origin();
        spell = beganAt + Phase8SceneWeather.CLEAR_AFTER;
    }

    /** Observe exact pre-controller boundaries without altering the tick or moving the simulation ahead. */
    abstract static class BeforeHost implements Consumer<LevelTickEvent.Post> {
        private final GameTestHelper test;
        private RuntimeException failure;
        private boolean complete;

        BeforeHost(GameTestHelper test) {
            this.test = test;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LevelTickEvent.Post.class, this);
            test.onEachTick(() -> {
                if (failure != null) throw failure;
                if (complete) test.succeed();
            });
        }

        @Override public final void accept(LevelTickEvent.Post event) {
            if (event.getLevel() != test.getLevel()) return;
            try { run(); }
            catch (RuntimeException ex) { failure = ex; }
            if (complete || failure != null) NeoForge.EVENT_BUS.unregister(this);
        }

        final void stop() { NeoForge.EVENT_BUS.unregister(this); }
        final void done() { complete = true; }
        abstract void run();
    }

    static UUID id(int slot) {
        return new UUID(0x007708b000004000L + slot * 16L, 0x8000000000000001L + slot * 16L);
    }

    TermiteAlateEntity add(boolean second, Sex sex, int slot, BlockPos at, double dx, double dz, boolean hold) {
        return stage(second, sex, slot, at, dx, dz, hold, false);
    }

    TermiteAlateEntity descend(boolean second, Sex sex, int slot, BlockPos at) {
        return stage(second, sex, slot, at, 0, 0, false, true);
    }

    private TermiteAlateEntity stage(boolean second, Sex sex, int slot, BlockPos at, double dx, double dz,
            boolean hold, boolean descent) {
        var colony = session.lineageColony(level, second);
        var body = Objects.requireNonNull(SavannaEntities.TERMITE_ALATE.get().create(level));
        body.bind(id(slot), colony.getId(), sex);
        body.moveTo(at.getX() + .5 + dx, at.getY() + (descent ? 15 : .01), at.getZ() + .5 + dz, 0, 0);
        body.setDeltaMovement(Vec3.ZERO);
        if (descent) body.setNoGravity(true);
        else body.move(MoverType.SELF, new Vec3(0, -.03, 0));
        body.setNoAi(hold);
        if ((!descent && !body.onGround()) || !level.addFreshEntity(body))
            throw new IllegalStateException("Unregistered or unsupported staged encounter " + body.getUUID());
        var mound = colony.getCenter();
        var outlet = at.getX() > mound.getX() ? mound.east(8) : mound.west(8);
        var course = new Phase8FlightProgress.Course(mound, outlet, at, mound.getY() + 15);
        var member = new Phase8DepartureAuthority.Member(colony.getId(), body.getUUID(), sex);
        UUID token = sex == Sex.MALE ? Phase8DepartureAuthority.starterToken(member) : null;
        long changed = spell + 260;
        var p = new Phase8FlightProgress(body.getUUID(), colony.getId(), sex, 1, spell, spell, course,
                descent ? Phase8FlightProgress.Stage.DESCEND : Phase8FlightProgress.Stage.GROUNDED,
                changed, descent ? -1 : changed, token);
        var row = new CompoundTag();
        row.put("progress", p.save());
        if (token != null) {
            var key = new Phase8DepartureAuthority.DepartureKey(member, 1, spell);
            var source = colony.nest().getGardenCells(level).getFirst();
            row.put("starter", new Phase8DepartureAuthority.StarterReceipt(token, key, source, spell - 100).save());
        }
        rows.put(body, row);
        SavannaMod.LOGGER.info("[p8-contact-fixture] staged={} natal={} sex={} AIheld={} pos={} syntheticLaunch={} syntheticShed={}",
                body.getUUID(), colony.getId(), sex, hold, body.position(), spell, p.shedAt());
        return body;
    }

    void install() {
        long now = level.getGameTime();
        for (var parent : host.parents(level)) {
            var staged = new ListTag();
            rows.forEach((body, row) -> { if (parent.getId().equals(body.natal())) staged.add(row); });
            if (staged.isEmpty()) continue;
            var clock = new Phase8FlightClock();
            long skyNow = host.weather(level, parent).skyTime();
            for (long tick = spell - 25_200; tick <= now; tick++) {
                clock.observe(tick, skyNow - (now - tick), tick >= spell - 1_200 && tick < spell);
                if (tick == spell && !clock.recordDeparture(tick, new Phase8FlightClock.LaunchGates(true, true, true, false)))
                    throw new IllegalStateException("Staged spell outside actual scene dusk");
            }
            var snapshot = parent.save();
            var data = snapshot.getCompound("foodCycleTrial").getCompound("lineageDevelopment");
            data.putInt("format", 3);
            data.putLong("clock", now);
            var dep = new CompoundTag();
            dep.putInt("format", 1);
            dep.putUUID("natal", parent.getId());
            dep.putUUID("arena", host.id());
            dep.putLong("mound", parent.getCenter().asLong());
            dep.put("clock", clock.save());
            dep.put("departed", staged);
            data.put("departures", dep);
            var colonies = new ListTag();
            colonies.add(snapshot);
            var manager = new CompoundTag();
            manager.put("colonies", colonies);
            var checked = ColonyManager.loadForTests(manager, now).getColony(parent.getId());
            ColonyManager.get(level).replaceForTests(Objects.requireNonNull(checked, "Rejected staged history"));
        }
        for (var body : rows.keySet()) {
            if (Phase8Development.departedBody(level, body) == null)
                throw new IllegalStateException("Missing staged identity " + body.getUUID());
        }
    }

    Phase8DepartureLedger.Entry row(TermiteAlateEntity body) {
        return Objects.requireNonNull(Phase8Development.departureFor(level, body.natal(), body.getUUID()));
    }

    boolean touch(TermiteAlateEntity f, TermiteAlateEntity m) {
        return Phase8Tandem.tryPair(level, id(4_242), f, row(f).progress(), m, row(m).progress(), host.bounds()).isPresent();
    }

    @Nullable Phase8Tandem.Pair pair(TermiteAlateEntity body) {
        return host.pairs().stream().filter(p -> p.female().id().equals(body.getUUID())
                || p.male().id().equals(body.getUUID())).findFirst().orElse(null);
    }
}
