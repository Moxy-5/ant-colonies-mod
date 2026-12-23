package com.antcolonies.savanna.colony;

import com.antcolonies.entity.AntLarvaEntity;
import com.antcolonies.savanna.entity.TermiteSoldierEntity.Rank;
import com.antcolonies.savanna.registry.SavannaEntities;

/** Visible molts derived from the existing meal. No client-side growth clock. */
public final class LarvalStage {
    public static final int MAJOR_SOFT_PRECURSOR = 6;
    public static final int MAJOR_PRESOLDIER = 7;
    public static final int MAJOR_HARDENING = 8;

    private LarvalStage() {}

    /** Zero retains the old renderer. A trial minor soldier adds a pale stage and then hardening. */
    public static int of(AntLarvaEntity larva) {
        if (larva.getType() != SavannaEntities.TERMITE_NYMPH.get()) return 0;
        if (larva.trialSoldier()) {
            return Rank.byId(larva.getGrowsIntoNumber()) == Rank.MAJOR
                    ? majorSoldierStep(larva.getFed(), larva.getMeal()) : soldierStep(larva.getFed(), larva.getMeal());
        }
        return larva.committedWorkerVersion() == SavannaParts.TERMITE_TRIAL
                && larva.getGrowsIntoNumber() == 0 ? step(larva.getFed(), larva.getMeal()) : 0;
    }

    /** At six portions: L1 0–1, L2 2, L3 3, pale presoldier 4–5, hardening 6. */
    public static int soldierStep(int fed, int meal) {
        return fed >= meal ? 5 : 1 + (int) Math.min(3L, 4L * Math.max(0, fed) / Math.max(1, meal - 1));
    }

    /** At ten portions: three early stages, soft precursor 6–7, pale major 8–9, hardening 10. */
    static int majorSoldierStep(int fed, int meal) {
        if (fed >= meal) return MAJOR_HARDENING;
        int step = (int) Math.min(4L, 5L * Math.max(0, fed) / Math.max(1, meal));
        return step < 3 ? step + 1 : MAJOR_SOFT_PRECURSOR + step - 3;
    }

    /** At five portions: 0–1, 2–3, 4–5. A full worker awaiting space stays on step three. */
    public static int step(int fed, int meal) {
        return 1 + (int) Math.min(2L, 3L * Math.max(0, fed) / Math.max(1, meal));
    }
}
