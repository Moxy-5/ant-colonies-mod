package com.antcolonies.savanna.colony;

/**
 * One observation of the opt-in Phase 7 soldier trial. Population demand does not reserve a young
 * or spawn a body. Body usage is sampled separately from the demographic army.
 */
public record Phase7SoldierDemand(int workers, Ranks living, Ranks committed, Ranks target,
                                 int remainingTotal, Ranks deficit, Ranks eligible,
                                 boolean bothWorkerForms, boolean harvestFedBrood, int availableTips,
                                 BodyUsage bodies) {
    // Trial thresholds, not species-profile or world-wide balance settings.
    private static final int FOUNDING_WORKERS = 5;
    private static final int MAJOR_WORKERS = 12;
    private static final int MINOR_RESERVE = 1;
    private static final int MAJOR_RESERVE = 3;

    public record Ranks(int minor, int major) {
        public long total() {
            return (long) minor + major;
        }
    }

    /** Matches the population director's near-body area and hidden travellers still owning slots. */
    public record BodyUsage(int visibleWorkers, Ranks visibleSoldiers,
                            int travellingWorkers, Ranks travellingSoldiers) {
        static final BodyUsage NOT_SAMPLED = new BodyUsage(0, new Ranks(0, 0), 0, new Ranks(0, 0));

        public long visibleTotal() {
            return visibleWorkers + visibleSoldiers.total();
        }

        public long totalSlots() {
            return visibleTotal() + travellingWorkers + travellingSoldiers.total();
        }
    }

    static Phase7SoldierDemand evaluate(int workers, Ranks living, Ranks committed,
                                         boolean bothWorkerForms, boolean harvestFedBrood, int availableTips,
                                         BodyUsage bodies) {
        Ranks target = targets(workers);
        int remaining = (int) Math.max(0L, target.total() - living.total() - committed.total());
        int minorDeficit = boundedDeficit(target.minor(), living.minor(), committed.minor(), remaining);
        int majorDeficit = boundedDeficit(target.major(), living.major(), committed.major(), remaining - minorDeficit);
        Ranks deficit = new Ranks(minorDeficit, majorDeficit);
        boolean canRaiseMinor = bothWorkerForms && harvestFedBrood && availableTips >= MINOR_RESERVE;
        // A committed or soft minor is not a guard. At least one minor must already be an adult.
        // More food in stock reduces competition for a major's longer path; it is not a prepaid meal.
        boolean canRaiseMajor = canRaiseMinor && living.minor() > 0
                && workers >= MAJOR_WORKERS && availableTips >= MAJOR_RESERVE;
        Ranks eligible = new Ranks(canRaiseMinor ? minorDeficit : 0, canRaiseMajor ? majorDeficit : 0);
        return new Phase7SoldierDemand(workers, living, committed, target, remaining, deficit, eligible,
                bothWorkerForms, harvestFedBrood, availableTips, bodies);
    }

    static Ranks targets(int workers) {
        // S / (W + S) = .20 -> S = W / 4. Round down once, then split 3:1
        // with exact half ties to the minor. This gives 38+12, not 38+13.
        int total = workers < FOUNDING_WORKERS ? 0 : workers / 4;
        int minor = (int) ((3L * total + 2) / 4);
        return new Ranks(minor, total - minor);
    }

    private static int boundedDeficit(int target, int living, int committed, int remaining) {
        return (int) Math.min(remaining, Math.max(0L, (long) target - living - committed));
    }
}
