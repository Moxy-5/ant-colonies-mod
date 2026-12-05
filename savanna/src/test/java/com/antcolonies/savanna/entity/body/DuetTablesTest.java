package com.antcolonies.savanna.entity.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.entity.body.Duets;
import com.antcolonies.savanna.SavannaMod;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The game reads the savanna's duet tables (Neon's play-duets plan, step 4, 2026-11-28; written by tools/duets.py, which
 * the build's checkDuetTables keeps up to date): the cubs' three and the otters' two, their gaps as the offline checker
 * measured them, and the otters' and the cubs' code naming duets the tables have. Neon's v6 (2026-11-29) added the cubs'
 * third, {@code cub_tail_stalk}.
 */
class DuetTablesTest {
    private static final Duets OTTER = Duets.of(SavannaMod.class, SavannaMod.MODID, "otter");
    private static final Duets CUB = Duets.of(SavannaMod.class, SavannaMod.MODID, "lion_cub");

    @Test
    void theOttersAndTheCubsDuetsAreRead() {
        assertEquals(List.of("otter_rear_spar", "otter_roll_tangle"), OTTER.all().stream().map(Duets.Duet::name).sorted().toList());
        assertEquals(List.of("cub_box_flip", "cub_pounce_tumble", "cub_tail_stalk"), CUB.all().stream().map(Duets.Duet::name).sorted().toList());
        assertNotNull(OTTER.duet("otter_rear_spar"), "the otters' bout opens with it (OtterEntity.SPAR)");
        assertTrue(OTTER.duet("otter_rear_spar").waterOk(), "the spar may be played in the shallows");
        assertTrue(!OTTER.duet("otter_roll_tangle").waterOk(), "the roll and tangle only on dry ground");
    }

    /** Each duet's two start and end its gaps apart, and its beats lie in its clips. */
    @Test
    void eachDuetStartsAndEndsItsGapsApart() {
        for (Duets table : new Duets[] {OTTER, CUB}) {
            for (Duets.Duet d : table.all()) {
                Duets.Stage st = new Duets.Stage(0.0, 64.0, 0.0, 0.0F, 1.0);
                Vec3 a = st.spot(d, false), b = st.spot(d, true);
                assertEquals(d.startGap() / 16.0, a.distanceTo(b), 0.01, d.name() + ": the start gap");
                assertTrue(d.ticks() > 0 && d.lead() > 0, d.name());
                for (Duets.Beat beat : d.beats()) {
                    assertTrue(beat.tick() >= 0 && beat.tick() <= d.ticks(), d.name() + ": " + beat.name() + " in its clips");
                }
            }
        }
    }
}
