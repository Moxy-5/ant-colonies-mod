package com.antcolonies.savanna.entity;

import com.antcolonies.savanna.curtain.LivingCurtain;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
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

    /** The living curtain she hangs in (its number in the game, 0: none) and her place there ({@code curtain/LivingCurtain}). */
    private static final EntityDataAccessor<Integer> DATA_CURTAIN = SynchedEntityData.defineId(DriverAntEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PLACE = SynchedEntityData.defineId(DriverAntEntity.class, EntityDataSerializers.INT);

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

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CURTAIN, 0);
        builder.define(DATA_PLACE, 0);
    }

    // ---------------------------------------------------------------- hanging in a living curtain

    /**
     * Takes her place in a living curtain: from now the curtain moves her and draws her with its other ants, and she thinks
     * nothing, so she costs next to nothing. She is never saved: the curtain makes her anew.
     */
    public void hangIn(LivingCurtain curtain, int place) {
        entityData.set(DATA_CURTAIN, curtain.getId());
        entityData.set(DATA_PLACE, place);
        setNoGravity(true);
        setLengthMm(build.commonest);
        setPersistenceRequired();
    }

    /** The curtain she hangs in, 0 when she is an ant like any other. */
    public int curtain() {
        return entityData.get(DATA_CURTAIN);
    }

    /** Her place in it. */
    public int curtainPlace() {
        return entityData.get(DATA_PLACE);
    }

    /** She lets go for good: her place stays empty, and she falls, lands and runs off. */
    private void letGo() {
        int curtain = curtain();
        if (curtain == 0 || level().isClientSide) {
            return;
        }
        entityData.set(DATA_CURTAIN, 0);
        setNoGravity(false);
        if (level().getEntity(curtain) instanceof LivingCurtain of) {
            of.lost(entityData.get(DATA_PLACE));
        }
    }

    @Override
    public void tick() {
        if (curtain() == 0) {
            super.tick();
            return;
        }
        if (!level().isClientSide && !(level().getEntity(curtain()) instanceof LivingCurtain)) {
            discard();                          // her curtain's land was unloaded: it makes its ants anew when it comes back
            return;
        }
        if (level().isClientSide && lerpSteps > 0) {
            setPos(lerpX, lerpY, lerpZ);
            lerpSteps = 0;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (curtain() != 0) {
            if (source.is(DamageTypes.IN_WALL) || isInvulnerableTo(source)) {
                return false;
            }
            letGo();
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean shouldBeSaved() {
        return curtain() == 0 && super.shouldBeSaved();
    }

    @Override
    public boolean isPushable() {
        return curtain() == 0 && super.isPushable();
    }
}
