package com.antcolonies.savanna.sandbox;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Colony;
import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.colony.Phase7Trial;
import com.antcolonies.savanna.entity.MatabeleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** One bounded, optional observation of a real Phase 7 prey. Neither this record nor its absence grants food. */
public final class Phase7PreyTrace {
    private Phase7PreyTrace() {}

    public record Capture(UUID prey, UUID termiteColony, UUID ant, UUID antColony, long tick, BlockPos at, int loss) {
        public CompoundTag save() {
            var tag = new CompoundTag();
            tag.putUUID("prey", prey);
            tag.putUUID("termiteColony", termiteColony);
            tag.putUUID("ant", ant);
            tag.putUUID("antColony", antColony);
            tag.putLong("tick", tick);
            tag.putLong("at", at.asLong());
            tag.putInt("loss", loss);
            return tag;
        }

        public static @Nullable Capture load(CompoundTag tag) {
            if (!tag.hasUUID("prey") || !tag.hasUUID("termiteColony") || !tag.hasUUID("ant") || !tag.hasUUID("antColony")
                    || !tag.contains("tick", Tag.TAG_LONG) || tag.getLong("tick") < 0
                    || !tag.contains("at", Tag.TAG_LONG) || !tag.contains("loss", Tag.TAG_INT) || tag.getInt("loss") != 1
                    || tag.getUUID("termiteColony").equals(tag.getUUID("antColony"))
                    || tag.getUUID("prey").equals(tag.getUUID("ant"))) return null;
            return new Capture(tag.getUUID("prey"), tag.getUUID("termiteColony"), tag.getUUID("ant"), tag.getUUID("antColony"),
                    tag.getLong("tick"), BlockPos.of(tag.getLong("at")), 1);
        }
    }

    public record Candidate(AbstractAntEntity body, Colony colony, String caste, int before, TermiteSandboxSession scene, Capture sample) {
        /** Confirm only after the native collection has taken an individual out of its colony. */
        public @Nullable Capture lostOne() {
            if (!body.isRemoved() || before - colony.getCount(caste) != 1 || !scene.noteCapture(sample)) return null;
            SavannaMod.LOGGER.info("[p7-prey] pickup prey={} ant={} colony={} t={} contact={} caste={} count {}->{}",
                    sample.prey(), sample.ant(), sample.termiteColony(), sample.tick(), sample.at(), caste, before, colony.getCount(caste));
            return sample;
        }
    }

    public record Receipt(Capture capture, long tick, BlockPos stand, BlockPos pile, int bundle,
            int looseBefore, int looseAfter, int edibleBefore, int edibleAfter, int termitesPerLayer) {
        public CompoundTag save() {
            var tag = new CompoundTag();
            tag.put("capture", capture.save());
            tag.putLong("tick", tick);
            tag.putLong("stand", stand.asLong());
            tag.putLong("pile", pile.asLong());
            tag.putInt("bundle", bundle);
            tag.putInt("looseBefore", looseBefore);
            tag.putInt("looseAfter", looseAfter);
            tag.putInt("edibleBefore", edibleBefore);
            tag.putInt("edibleAfter", edibleAfter);
            tag.putInt("termitesPerLayer", termitesPerLayer);
            return tag;
        }

        public boolean reconciles() {
            return tick >= capture.tick() && pile.distSqr(stand) <= 5 && bundle > 0 && bundle <= 64
                    && termitesPerLayer > 0 && termitesPerLayer <= 10_000
                    && looseBefore >= 0 && looseAfter >= 0 && looseAfter < termitesPerLayer
                    && (long) edibleAfter + looseAfter - edibleBefore - looseBefore == bundle;
        }

        public static @Nullable Receipt load(CompoundTag tag) {
            var capture = Capture.load(tag.getCompound("capture"));
            if (capture == null || !tag.contains("tick", Tag.TAG_LONG) || !tag.contains("stand", Tag.TAG_LONG)
                    || !tag.contains("pile", Tag.TAG_LONG)) return null;
            for (String key : new String[]{"bundle", "looseBefore", "looseAfter", "edibleBefore", "edibleAfter", "termitesPerLayer"})
                if (!tag.contains(key, Tag.TAG_INT) || tag.getInt(key) < 0) return null;
            var receipt = new Receipt(capture, tag.getLong("tick"), BlockPos.of(tag.getLong("stand")), BlockPos.of(tag.getLong("pile")),
                    tag.getInt("bundle"), tag.getInt("looseBefore"), tag.getInt("looseAfter"), tag.getInt("edibleBefore"),
                    tag.getInt("edibleAfter"), tag.getInt("termitesPerLayer"));
            return receipt.reconciles() ? receipt : null;
        }
    }

    /** No work on ordinary raids, unrelated prey, distant territory, or a completed observation. */
    public static @Nullable Candidate beforePickup(ServerLevel level, MatabeleEntity ant, AbstractAntEntity prey) {
        var colony = prey.getColony();
        var caste = prey.nestCaste();
        if (!Phase7Trial.active(colony) || caste == null || ant.getColonyId() == null) return null;
        var session = TermiteSandboxSession.get(level);
        if (!session.witnesses(level, colony.getId(), ant.getColonyId(), prey.blockPosition())
                || !session.mayObservePrey(level.getGameTime())) return null;
        int count = colony.getCount(caste);
        return count <= 0 ? null : new Candidate(prey, colony, caste, count, session, new Capture(prey.getUUID(), colony.getId(),
                ant.getUUID(), ant.getColonyId(), level.getGameTime(), prey.blockPosition().immutable(), 1));
    }

    /** No longer a physical witnessed journey; never change prey or colony stores. */
    public static void observationLost(ServerLevel level, @Nullable Capture capture) {
        if (capture != null) TermiteSandboxSession.get(level).abandonCapture(capture);
    }

    /** Called after the real reachable BringPreyGoal commit only, never the fallback or simulated receipt. */
    public static void atPile(ServerLevel level, MatabeleEntity ant, Capture capture, BlockPos pile, int bundle,
            int looseBefore, int looseAfter, int edibleBefore, int edibleAfter, int termitesPerLayer) {
        if (!ant.getUUID().equals(capture.ant()) || !capture.antColony().equals(ant.getColonyId())) return;
        var session = TermiteSandboxSession.get(level);
        if (!session.witnesses(level, capture.termiteColony(), capture.antColony(), pile)) return;
        var receipt = new Receipt(capture, level.getGameTime(), ant.blockPosition(), pile.immutable(), bundle,
                looseBefore, looseAfter, edibleBefore, edibleAfter, termitesPerLayer);
        if (receipt.reconciles() && session.notePrey(receipt)) {
            SavannaMod.LOGGER.info("[p7-prey] real home receipt prey={} ant={} t={} stand={} pile={} bundle={} loose {}->{} edibleTermites {}->{}",
                    capture.prey(), ant.getUUID(), receipt.tick(), receipt.stand(), receipt.pile(), bundle,
                    looseBefore, looseAfter, edibleBefore, edibleAfter);
        }
    }
}
