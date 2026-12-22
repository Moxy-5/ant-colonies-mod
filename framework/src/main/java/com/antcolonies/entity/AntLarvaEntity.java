package com.antcolonies.entity;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.colony.Brood;
import com.antcolonies.colony.LineageBrood;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyHooks;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A larva of one colony: what an egg turns into. It lies in the nursery, cannot move, and is fed ant bread by the
 * nurses. After its meal (the species profile's larva_meal) it grows into a worker (as soon as the colony has room for one).
 * It may instead be growing into another of its species' castes ({@link #getGrowsInto}, a termite nymph into a soldier,
 * decided by the colony when it hatches through its castes hook, {@code ColonyHooks.Castes}): it then eats that caste's
 * meal and grows into one. Saved with the world; disappears when its colony is gone.
 */
public class AntLarvaEntity extends Entity implements FedByNurses {
    /** How many pieces of bread this larva has eaten (drawn bigger the more it has eaten). Synced to the client. */
    private static final EntityDataAccessor<Integer> DATA_FED =
            SynchedEntityData.defineId(AntLarvaEntity.class, EntityDataSerializers.INT);
    /** How many pieces of bread it needs to grow up (from its colony's species profile). Synced, so the client can draw its size. */
    private static final EntityDataAccessor<Integer> DATA_MEAL =
            SynchedEntityData.defineId(AntLarvaEntity.class, EntityDataSerializers.INT);
    /** The meal a larva wants until its colony tells it its own (once a second): 5, as before the split's clean-up. */
    private static final int MEAL_UNTIL_TOLD = 5;
    /**
     * What it grows into: 0 a worker, else its caste's number from the colony's castes hook ({@link Colony#casteNumber}).
     * Synced (the species' renderer draws by it: a nymph growing into a soldier gets a big head), saved.
     */
    private static final EntityDataAccessor<Byte> DATA_GROWS_INTO =
            SynchedEntityData.defineId(AntLarvaEntity.class, EntityDataSerializers.BYTE);

    // Render eligibility only. The server keeps the actual commitment, including
    // its UUID and path. Neither a second growth clock nor a new save field.
    private static final EntityDataAccessor<Integer> DATA_COMMITTED_WORKER_VERSION =
            SynchedEntityData.defineId(AntLarvaEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID colonyId;
    private static final EntityDataAccessor<Boolean> DATA_TRIAL_SOLDIER =
            SynchedEntityData.defineId(AntLarvaEntity.class, EntityDataSerializers.BOOLEAN);

    public boolean reproductiveWingPads() {
        return getMeal() == LineageBrood.MEAL && getFed() >= LineageBrood.WING_PAD_MEALS
                && entityData.get(DATA_LINEAGE_REPRODUCTIVE);
    }

    private static final EntityDataAccessor<Boolean> DATA_LINEAGE_REPRODUCTIVE =
            SynchedEntityData.defineId(AntLarvaEntity.class, EntityDataSerializers.BOOLEAN);

    public boolean trialSoldier() {
        return entityData.get(DATA_TRIAL_SOLDIER);
    }
    /** The nurse that is on its way with bread for this larva, and until when (game time). Not saved. */
    @Nullable
    private UUID feeder;
    private long feederUntil;
    /** Game time of the last piece of bread. A larva that goes the species profile's larva_starve_ticks without one starves. Saved. */
    private long lastFed = Colony.NOT_SET;

    public AntLarvaEntity(EntityType<? extends AntLarvaEntity> type, Level level) {
        super(type, level);
    }

    @Nullable
    public UUID getColonyId() {
        return colonyId;
    }

    public void setColonyId(@Nullable UUID colonyId) {
        this.colonyId = colonyId;
        entityData.set(DATA_COMMITTED_WORKER_VERSION, 0);
        entityData.set(DATA_TRIAL_SOLDIER, false);
    }

    public int getFed() {
        return entityData.get(DATA_FED);
    }

    public void setFed(int fed) {
        entityData.set(DATA_FED, fed);
    }

    /** How many pieces of bread it needs to grow up. */
    public int getMeal() {
        return entityData.get(DATA_MEAL);
    }

    public void setMeal(int meal) {
        entityData.set(DATA_MEAL, Math.max(1, meal));
    }

    /** One more piece of bread eaten. */
    public void feed() {
        setFed(getFed() + 1);
        lastFed = level().getGameTime();
    }

    /** The game time of the last meal (or of the last time it needed none); {@link Colony#NOT_SET} before the first second. */
    public long getLastFed() {
        return lastFed;
    }

    public void setLastFed(long time) {
        lastFed = time;
    }

    public boolean isFull() {
        return getFed() >= getMeal();
    }

    /** Step 10: the number of the caste it grows into (0: a worker; {@link Colony#casteNumber}). The client has only this. */
    public int getGrowsIntoNumber() {
        return entityData.get(DATA_GROWS_INTO);
    }

    /** The caste it grows into besides a worker (a soldier's caste name), or null: a worker. Asks its colony. */
    @Nullable
    public String getGrowsInto(Colony colony) {
        return colony.casteOfNumber(getGrowsIntoNumber());
    }

    /** It grows into this caste of its colony (a soldier's caste name; null: a worker). */
    public void setGrowsInto(Colony colony, @Nullable String caste) {
        entityData.set(DATA_GROWS_INTO, colony.casteNumber(caste));
        syncWorkerVersion(colony);
    }

    @Override
    public boolean wantsFood() {
        if (inertLineage()) return false;
        if (level() instanceof ServerLevel server && !hasExclusiveDaughterFeeding(server)) return false;
        if (LineageBrood.isProtected(commitment) && level() instanceof ServerLevel server) {
            var c = ColonyManager.get(server).getColony(colonyId);
            if (c == null || !c.brood().allowsTrialCommitment(commitment, getGrowsInto(c))
                    || !c.brood().uniqueLineageYoung(server, commitment)) return false;
            setMeal(c.brood().mealFor(getGrowsInto(c), commitment));
        }
        return !isFull();
    }

    @Override
    public void takeFood() {
        if (inertLineage()) return;
        if (level() instanceof ServerLevel server && !hasExclusiveDaughterFeeding(server)) return;
        if (LineageBrood.isProtected(commitment) && level() instanceof ServerLevel server) {
            var c = ColonyManager.get(server).getColony(colonyId);
            if (c == null || !c.brood().allowsTrialCommitment(commitment, getGrowsInto(c))
                    || !c.brood().uniqueLineageYoung(server, commitment)) return;
            c.brood().chooseAtFirstServing(server, this);
        }
        feed();
    }

    private boolean hasExclusiveDaughterFeeding(ServerLevel level) {
        var colony = ColonyManager.get(level).getColony(colonyId);
        return colony == null || colony.royalLineage().map(state -> state.birth()).isEmpty()
                || level.getEntity(getUUID()) == this && colony.nestArea().contains(position())
                    && colony.brood().uniqueLineageYoung(level, commitment);
    }

    @Override
    public void claimFeeder(UUID nurse, long until) {
        claim(nurse, until);
    }

    @Override
    public void releaseFeeder(UUID nurse) {
        release(nurse);
    }

    /** Whether a nurse is already on its way with bread for this larva. */
    @Override
    public boolean hasFeeder(long now) {
        return feeder != null && feederUntil > now;
    }

    public void claim(UUID nurse, long until) {
        feeder = nurse;
        feederUntil = until;
    }

    public void release(UUID nurse) {
        if (nurse.equals(feeder)) {
            feeder = null;
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FED, 0);
        builder.define(DATA_MEAL, MEAL_UNTIL_TOLD);
        builder.define(DATA_GROWS_INTO, (byte) 0);
        builder.define(DATA_COMMITTED_WORKER_VERSION, 0);
        builder.define(DATA_TRIAL_SOLDIER, false);
        builder.define(DATA_LINEAGE_REPRODUCTIVE, false);
    }

    private Brood.Commitment commitment;
    @Nullable private CompoundTag inertLineage;

    public boolean inertLineage() {
        return inertLineage != null;
    }

    /** Read-only collision detection from an opaque protected body, never a source of commitment or progress. */
    @Nullable
    public UUID opaqueLineageMember() {
        return inertLineage != null && inertLineage.hasUUID("broodId") ? inertLineage.getUUID("broodId") : null;
    }

    public boolean lineageClockCompatible(ServerLevel level) {
        return !LineageBrood.isProtected(commitment) || lastFed == Colony.NOT_SET
                || lastFed >= 0 && lastFed < Long.MAX_VALUE && lastFed <= level.getGameTime();
    }

    public Brood.Commitment commitment() {
        return commitment;
    }

    public void setCommitment(Brood.Commitment commitment) {
        this.commitment = commitment;
        entityData.set(DATA_LINEAGE_REPRODUCTIVE, LineageBrood.isReproductive(commitment));
        entityData.set(DATA_COMMITTED_WORKER_VERSION, 0);
        entityData.set(DATA_TRIAL_SOLDIER, false);
    }

    /** Zero for ordinary or undecided brood. Clients do not have the colony or its saved commitment. */
    public int committedWorkerVersion() {
        return entityData.get(DATA_COMMITTED_WORKER_VERSION);
    }

    private void syncWorkerVersion(Colony colony) {
        entityData.set(DATA_TRIAL_SOLDIER, Brood.trialSoldier(commitment) && getGrowsIntoNumber() != 0
                && colony.getId().equals(colonyId)
                && (!Brood.majorTrialSoldier(commitment) || colony.brood().allowsTrialCommitment(commitment, getGrowsInto(colony))));
        boolean worker = Brood.committedWorker(commitment)
                && getGrowsIntoNumber() == 0 && colony.getId().equals(colonyId);
        entityData.set(DATA_COMMITTED_WORKER_VERSION, worker ? colony.version() : 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        inertLineage = LineageBrood.inertBodyData(tag, true);
        setCommitment(inertLineage == null ? Brood.Commitment.load(tag) : null);
        colonyId = tag.hasUUID("colony") ? tag.getUUID("colony") : null;
        setFed(tag.getInt("fed"));
        lastFed = tag.contains("lastFed") ? tag.getLong("lastFed") : Colony.NOT_SET;
        entityData.set(DATA_GROWS_INTO, tag.getByte("soldier")); // (saved under its pre-step-10 word, so old worlds load)
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (inertLineage == null) Brood.Commitment.save(tag, commitment);
        if (inertLineage == null && colonyId != null) tag.putUUID("colony", colonyId);
        tag.putInt("fed", getFed());
        tag.putLong("lastFed", lastFed);
        tag.putByte("soldier", entityData.get(DATA_GROWS_INTO));
        if (inertLineage != null) LineageBrood.copyInertBodyData(tag, inertLineage, true);
    }

    /** The game time of this one's last server tick (not saved: after a load it has always just come back). */
    private long lastServerTick = Long.MIN_VALUE;

    @Override
    public void tick() {
        if (level() instanceof ServerLevel serverLevel) {
            if (inertLineage()) return;
            if (LineageBrood.isProtected(commitment)) {
                var c = ColonyManager.get(serverLevel).getColony(colonyId);
                if (c == null || !c.brood().allowsTrialCommitment(commitment, getGrowsInto(c)) || !lineageClockCompatible(serverLevel)) return;
            }
            if (Brood.majorTrialSoldier(commitment)) {
                var manager = ColonyManager.get(serverLevel);
                var current = manager.getColony(colonyId);
                // Preserve an intentionally unsupported or mismatched body on disk. It does not
                // age, eat or become an adult on a colony whose marker does not authorize it.
                if (current == null ? colonyId == null || manager.inactiveVersion(colonyId)
                        : !current.brood().allowsTrialCommitment(commitment, getGrowsInto(current))) {
                    entityData.set(DATA_TRIAL_SOLDIER, false);
                    return;
                }
            }
            // Back from being frozen in unloaded land while its colony was away: it is one of the colony's numbers now.
            long now = serverLevel.getGameTime();
            boolean gap = now != lastServerTick + 1;
            lastServerTick = now;
            if ((gap || tickCount % 20 == 0) && com.antcolonies.colony.AwayLife.backFromFrozen(serverLevel, this, colonyId)) {
                return;
            }
            // A restored body has no synchronized eligibility until it rejoins
            // its live colony. Do not look up colonies during deserialization.
            if (gap && commitment != null && colonyId != null) {
                Colony current = ColonyManager.get(serverLevel).getColony(colonyId);
                if (current != null) {
                    if (Brood.trialSoldier(commitment)) setMeal(current.brood().mealFor(getGrowsInto(current)));
                    syncWorkerVersion(current);
                }
            }
        }
        super.tick();
        Vec3 motion = getDeltaMovement();
        setDeltaMovement(0, onGround() ? 0 : (motion.y - 0.04) * 0.98, 0);
        move(MoverType.SELF, getDeltaMovement());
        // Once a second: is the colony still there, has the larva eaten enough?
        if (level().isClientSide || tickCount % 20 != 0 || colonyId == null || !(level() instanceof ServerLevel level)) {
            return;
        }
        ColonyManager manager = ColonyManager.get(level);
        Colony colony = manager.getColony(colonyId);
        if (colony == null) {
            discard(); // the queen died
            return;
        }
        setMeal(colony.brood().mealFor(getGrowsInto(colony), commitment));
        // The hunger clock only runs for a larva that still has to eat; a full one waiting to grow up has been fed.
        long now = level.getGameTime();
        if (isFull() && (Brood.trialSoldier(commitment) || LineageBrood.isReproductive(commitment))) {
            // Keep the final meal time through hardening and reload. Never starve a full young.
            if (lastFed == Colony.NOT_SET) lastFed = now;
        } else if (lastFed == Colony.NOT_SET || isFull() || !colony.isHungerOn()) {
            lastFed = now;
        } else if (now - lastFed >= colony.profile().brood().larvaStarveTicks()) {
            if (!colony.brood().uniqueLineageYoung(level, commitment)) return;
            colony.brood().starveLarva(level, this);
            manager.markChanged();
            return;
        }
        if (isFull() && colony.brood().hatchLarva(level, this)) {
            manager.markChanged();
        }
    }

    /** Real sizes (2026-11-05): drawn out to a set distance, not the game's 64 times its small box ({@link AbstractAntEntity#DRAW_DISTANCE}). */
    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSqr) {
        double reach = AbstractAntEntity.DRAW_DISTANCE * getViewScale();
        return distanceSqr < reach * reach;
    }
}
