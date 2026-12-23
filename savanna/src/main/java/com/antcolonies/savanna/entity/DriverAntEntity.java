package com.antcolonies.savanna.entity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * A driver ant worker (Dorylus): small, medium or soldier ({@code docs/plans/driver-ants-game/README.md}, part 1). Real
 * driver ants have no true castes but one run of sizes, so each ant rolls its own length once and keeps it for life, and
 * the three models' lengths overlap. No colony yet: it walks about, stands, climbs, scurries off when hurt, and dies.
 */
public class DriverAntEntity extends DriverAnt {
    /**
     * The three builds: which lengths each model is drawn at (mm of real ant, jaws in, feelers out; shortest, commonest,
     * longest). My picks: the commonest is about the size of the films ({@code InsectSizes}); the
     * longest soldier is 11.6 so that she still fits a tunnel 8 pixels wide with her legs out.
     */
    public enum Build {
        SMALL(3.0F, 3.54F, 4.8F),
        MEDIUM(4.4F, 6.08F, 9.0F),
        SOLDIER(8.2F, 11.0F, 11.6F);

        public final float shortest;
        public final float commonest;
        public final float longest;

        Build(float shortest, float commonest, float longest) {
            this.shortest = shortest;
            this.commonest = commonest;
            this.longest = longest;
        }

        /** A new ant's length (mm): a triangle from the shortest through the commonest to the longest. */
        public float roll(RandomSource random) {
            float u = random.nextFloat();
            float rise = (commonest - shortest) / (longest - shortest);
            return u < rise ? shortest + (float) Math.sqrt(u * (longest - shortest) * (commonest - shortest))
                    : longest - (float) Math.sqrt((1.0F - u) * (longest - shortest) * (longest - commonest));
        }
    }

    private final Build build;

    private DriverAntEntity(EntityType<? extends DriverAntEntity> type, Level level, Build build) {
        super(type, level);
        this.build = build;
    }

    /** What the game makes a new ant of this build with. */
    public static EntityType.EntityFactory<DriverAntEntity> of(Build build) {
        return (type, level) -> new DriverAntEntity(type, level, build);
    }

    public Build build() {
        return build;
    }

    @Override
    protected float quickestTurn() {
        return switch (build) {
            case SMALL -> 30.0F;
            case MEDIUM -> 22.0F;
            case SOLDIER -> 14.0F;
        };
    }

    /** A player's aim is met a little round her (blocks): the small one's own box is 0.055 wide. Aim only, not her walking box. */
    @Override
    public float getPickRadius() {
        return 0.05F;
    }

    @Override
    protected float rollLength() {
        return build.roll(getRandom());
    }

    @Override
    protected void registerGoals() {
        walkAbout(1.6, 15, 5); // always in a hurry: she stands a second or two between strolls
    }
}
