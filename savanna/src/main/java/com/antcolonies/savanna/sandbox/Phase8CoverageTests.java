package com.antcolonies.savanna.sandbox;

import java.util.HashSet;
import java.util.Set;

import com.antcolonies.colony.LineageBrood.Sex;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase8FlightProgress.Stage;
import com.antcolonies.savanna.entity.TermiteAlateEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** F08. Deliberately aligned heading residues. Native descent, shedding and loose search, not proof
 * of a paid launch. No held AI, posed contact, inserted link, prescribed partner or required pairing. */
@GameTestHolder(SavannaMod.MODID)
@PrefixGameTestTemplate(false)
public final class Phase8CoverageTests {
    @GameTest(template = "arena", skyAccess = true, timeoutTicks = 31_000, batch = "p8_descent_coverage")
    public static void phase8DescentCoverageBothLanes(GameTestHelper h) {
        var level = h.getLevel();
        var session = TermiteSandboxSession.get(level);
        var o = h.absolutePos(new BlockPos(32, 30, 24));
        session.startLineage(level, o, TermiteSandboxSession.Kind.LINEAGE_FLIGHT_PAIR);
        var t = new Phase8EncounterFixture(level, level.getGameTime());
        new Phase8EncounterFixture.BeforeHost(h) {
            long began = -1;
            Lane clear, rough;
            @Override public void run() {
                long now = level.getGameTime();
                if (began < 0) {
                    if (now < t.spell + 400 || now % 160 != 0) return;
                    began = now;
                    clear = new Lane("open-same", t.descend(true, Sex.FEMALE, 10, o.offset(-13, 0, -8)),
                            t.descend(true, Sex.MALE, 11, o.offset(-9, 0, -8)));
                    rough = new Lane("rough-mixed", t.descend(false, Sex.FEMALE, 12, o.offset(0, 0, -8)),
                            t.descend(true, Sex.MALE, 13, o.offset(4, 0, -8)));
                    for (int x : new int[] {1, 6}) for (int y = 0; y <= 1; y++) for (int z = -9; z <= -7; z++)
                        level.setBlockAndUpdate(o.offset(x, y, z), Blocks.STONE.defaultBlockState());
                    for (int x : new int[] {-1, 0, 3})
                        level.setBlockAndUpdate(o.offset(x, 0, -6), Blocks.MUD_BRICK_SLAB.defaultBlockState());
                    t.install();
                }
                clear.observe(h, t, now);
                rough.observe(h, t, now);
                if (now - began != 3_300) return;
                clear.report(h);
                rough.report(h);
                h.assertTrue(clear.max - clear.min > .01,
                        "The aligned open pair repeated a parallel 4-block separation through the entire observation");
                done();
            }
        };
    }

    private static final class Track {
        final TermiteAlateEntity body;
        final Set<Long> cells = new HashSet<>();
        BlockPos last;
        Vec3 position;
        double length;
        long shed = -1;
        int revisits;

        Track(TermiteAlateEntity body) { this.body = body; }

        void sample() {
            var cell = body.blockPosition();
            if (!cell.equals(last) && !cells.add(cell.asLong())) revisits++;
            if (position != null) length += position.distanceTo(body.position());
            last = cell;
            position = body.position();
        }
        void report(String lane) {
            SavannaMod.LOGGER.info("[p8-coverage] lane={} id={} natal={} shed={} distinct={} reentries={} length={}",
                    lane, body.getUUID(), body.natal(), shed, cells.size(), revisits, length);
        }
    }

    private static final class Lane {
        final String lane;
        final Track f, m;
        double min = Double.POSITIVE_INFINITY, max;
        int frames, near, within, eligible, slots;
        long linked = -1;

        Lane(String lane, TermiteAlateEntity female, TermiteAlateEntity male) {
            this.lane = lane;
            f = new Track(female);
            m = new Track(male);
        }

        void observe(GameTestHelper h, Phase8EncounterFixture t, long now) {
            if (linked >= 0 || frames >= 3_200) return;
            var pairF = t.pair(f.body);
            var pairM = t.pair(m.body);
            if (pairF != null || pairM != null) {
                linked = now - 1;
                SavannaMod.LOGGER.info("[p8-coverage] lane={} firstLinkF={} firstLinkM={}", lane, pairF, pairM);
                return;
            }
            for (var track : new Track[] {f, m}) {
                var body = track.body;
                var row = t.row(body);
                h.assertTrue(row.activeBody() && t.level.getEntity(body.getUUID()) == body && body.isAlive()
                        && !body.isNoAi() && t.host.bounds().test(body.getBoundingBox()), "Unaccounted explorer");
                if (row.progress().stage() == Stage.DESCEND) continue;
                h.assertTrue(row.grounded() && row.progress().shedAt() > t.spell + 400
                        && (track.shed < 0 || track.shed == row.progress().shedAt()), "No live single shed");
                track.shed = row.progress().shedAt();
            }
            if (f.shed < 0 || m.shed < 0) return;
            f.sample();
            m.sample();
            frames++;
            double gap = f.body.position().distanceTo(m.body.position());
            min = Math.min(min, gap);
            max = Math.max(max, gap);
            if (gap <= 1) near++;
            if (gap <= .65) {
                within++;
                if (t.touch(f.body, m.body)) {
                    eligible++;
                    if (now % 5 == 0) slots++;
                }
            }
        }

        void report(GameTestHelper h) {
            f.report(lane);
            m.report(lane);
            SavannaMod.LOGGER.info("[p8-coverage] lane={} loose={} min={} max={} near1={} within065={} eligible={} matchingSlots={} link={}",
                    lane, frames, min, max, near, within, eligible, slots, linked);
            h.assertTrue(f.shed > 0 && m.shed > 0 && frames > 0 && (frames == 3_200 || linked > 0),
                    "Missing dual native descent, loose observation or terminal observation");
        }
    }
}
