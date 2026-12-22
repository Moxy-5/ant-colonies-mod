package com.antcolonies.savanna.entity;

import java.util.UUID;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.FedByNurses;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.RoyalLineage;
import com.antcolonies.savanna.colony.Phase8Trial;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.savanna.colony.KingCare;
import com.antcolonies.savanna.entity.goal.FoundingCareGoal;
import com.antcolonies.entity.goal.GroomGoal;
import com.antcolonies.entity.goal.AntWanderGoal;
import com.antcolonies.entity.goal.DigGoal;
import com.antcolonies.entity.goal.QueenToRoomGoal;
import com.antcolonies.entity.goal.SealEntranceGoal;
import com.antcolonies.entity.goal.StayWithQueenGoal;
import com.antcolonies.savanna.SavannaSpecies;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;

/**
 * The termite king: founds the colony together with the queen (a royal pair), helps her dig the royal chamber, closes
 * the entrance from inside, and then lives beside her for good. He joins the nearest termite queen that has no king yet.
 * Like the queen he is fed by the nurses, mouth to mouth (a nodule a day, the workers' meal interval; my pick, to
 * confirm); unfed he starves by the queen's rule. His hunger clock is kept by the brain ({@link KingCare}), so it runs on
 * while the colony is away.
 */
public class TermiteKingEntity extends AbstractAntEntity implements FedByNurses, RoyalLineage.Body {
    public static final String CASTE = "king";
    /** How close (in blocks) a queen without a king must be for him to join her. */
    private static final double JOIN_RADIUS = 32.0;

    /** The nurse on its way to feed him, and until when. Not saved. */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID feeder;
    private long feederUntil;

    public TermiteKingEntity(EntityType<? extends TermiteKingEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public net.minecraft.resources.ResourceLocation species() {
        return SavannaSpecies.MACROTERMES;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.12)
                .add(Attributes.ATTACK_DAMAGE, 1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SealEntranceGoal(this));
        this.goalSelector.addGoal(1, new FoundingCareGoal(this));
        this.goalSelector.addGoal(2, new StayWithQueenGoal(this));
        // He digs with her while they found the colony, until their chamber is finished.
        this.goalSelector.addGoal(3, new DigGoal(this, () -> QueenToRoomGoal.mayDig(this)));
        this.goalSelector.addGoal(4, new GroomGoal(this)); // M8 3Q: cleaning his antennae at rest (termites rest standing: no naps)
        this.goalSelector.addGoal(5, new AntWanderGoal(this, 0.8, 300, 3, () -> QueenToRoomGoal.findFinishedRoom(this) == null));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    // He digs, but leaves the soil where it falls (no mound yet: that is the workers' job).
    @Override
    public boolean canPlaceBlocks() {
        return false;
    }

    // --- food: the nurses bring it, mouth to mouth -------------------------------------------------------------

    @org.jetbrains.annotations.Nullable
    private Colony colony() {
        return getColony();
    }

    @Override
    public boolean servesRoyalHousehold(Colony colony, RoyalLineage.Role role) {
        return role == RoyalLineage.Role.KING && Phase8Trial.royalOwner(colony, this, role, lineageStamp) == colony;
    }

    @Override
    public Colony getColony() {
        return Phase8Trial.royalOwner(super.getColony(), this, RoyalLineage.Role.KING, lineageStamp);
    }

    /** Whether he wants a nodule: a day (the workers' meal interval) after the last, see {@link KingCare#wantsFood}. */
    @Override
    public boolean wantsFood() {
        Colony colony = colony();
        return colony != null && level() instanceof ServerLevel serverLevel && colony.part(SavannaParts.KING_CARE).map(care -> care.wantsFood(serverLevel)).orElse(false);
    }

    @Override
    public void takeFood() {
        Colony colony = colony();
        if (colony != null && level() instanceof ServerLevel serverLevel) {
            colony.part(SavannaParts.KING_CARE).ifPresent(care -> care.fed(serverLevel));
        }
    }

    /** The game time of his last meal (kept by his colony's brain; {@link Colony#NOT_SET} without a colony). */
    public long getLastFed() {
        Colony colony = colony();
        return colony == null ? Colony.NOT_SET : colony.part(SavannaParts.KING_CARE).map(KingCare::getLastFed).orElse(Colony.NOT_SET);
    }

    /** For the tests: pretend his last meal was at this game time. */
    public void setLastFed(long gameTime) {
        Colony colony = colony();
        if (colony != null) {
            colony.part(SavannaParts.KING_CARE).ifPresent(care -> care.setLastFed(gameTime));
        }
    }

    @Override
    public boolean hasFeeder(long now) {
        return feeder != null && feederUntil > now;
    }

    @Override
    public void claimFeeder(java.util.UUID nurse, long until) {
        feeder = nurse;
        feederUntil = until;
    }

    @Override
    public void releaseFeeder(java.util.UUID nurse) {
        if (nurse.equals(feeder)) {
            feeder = null;
        }
    }

    private @org.jetbrains.annotations.Nullable Tag lineageStamp;

    /** An unpublished native daughter founder must not take the legacy auto-found or partner path. */
    public void stageLineageBody(UUID daughter) {
        if (getColonyId() != null || lineageStamp != null) throw new IllegalStateException("Royal body already owned");
        setColonyId(daughter);
        lineageStamp = Phase8Trial.royalBodyStamp(daughter, 1);
    }

    public boolean availableForPromotion() {
        return !dead && isAlive() && getColonyId() == null && lineageStamp == null;
    }

    public void markLineageIncumbent(Colony colony) {
        if (lineageStamp == null && colony.isCurrentRoyal(RoyalLineage.Role.KING, getUUID())) {
            lineageStamp = Phase8Trial.royalBodyStamp(colony);
        }
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server
                && !Phase8Trial.beforeRoyalTick(server, this, RoyalLineage.Role.KING, lineageStamp,
                        stamp -> lineageStamp = stamp)) return;
        // After distant simulation the egg is in the nursery, even if his saved load flag predates it.
        if (isCarryingEgg() && level() instanceof ServerLevel) {
            Colony c = colony();
            if (c != null && c.version() == SavannaParts.TERMITE_TRIAL && !c.brood().holdsEgg(getUUID()))
                setCarryingEgg(false);
        }
        super.tick();
        if (tickCount % 20 == 0 && level() instanceof ServerLevel serverLevel) {
            Colony colony = colony();
            if (colony != null && colony.part(SavannaParts.KING_CARE).map(care -> care.starves(serverLevel)).orElse(false)) {
                hurt(damageSources().starve(), 1000.0F); // unfed for days (here, or while the colony was away): he dies
                return;
            }
            if (colony != null && tickCount % 1200 == 0) {
                ColonyManager.get(serverLevel).markChanged(); // his hunger clock changes all the time: make sure it gets saved
            }
        }
        // Every two seconds while he has no queen: look for a termite queen nearby that has no king yet.
        if (tickCount % 40 != 0 || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ColonyManager manager = ColonyManager.get(serverLevel);
        if (getColonyId() != null && manager.getColony(getColonyId()) != null) {
            return;
        }
        setColonyId(null); // his queen is gone
        Colony colony = null;
        double best = JOIN_RADIUS * JOIN_RADIUS;
        for (Colony candidate : manager.getColonies()) {
            double distance = candidate.getCenter().distSqr(blockPosition());
            if (!Phase8Trial.active(candidate) && candidate.getSpecies().equals(SavannaSpecies.MACROTERMES)
                    && candidate.getCount(CASTE) == 0 && distance <= best) {
                colony = candidate;
                best = distance;
            }
        }
        if (colony != null) {
            setColonyId(colony.getId());
            colony.setCount(CASTE, 1);
            colony.part(SavannaParts.KING_CARE).ifPresent(care -> care.joined(serverLevel));
            manager.markChanged();
        }
    }

    /** M8 step 1b: he is the king of a colony placed in new land (as when he joins a queen by himself). */
    public void becomeKingOf(ServerLevel level, Colony colony) {
        if (!colony.isCurrentRoyal(RoyalLineage.Role.KING, getUUID())) return;
        setColonyId(colony.getId());
        markLineageIncumbent(colony);
        colony.setCount(CASTE, 1);
        colony.part(SavannaParts.KING_CARE).ifPresent(care -> care.joined(level));
        ColonyManager.get(level).markChanged();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (lineageStamp != null) tag.put(Phase8Trial.ROYAL_BODY_KEY, lineageStamp.copy());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        var held = tag.get(Phase8Trial.ROYAL_BODY_KEY);
        lineageStamp = held == null ? null : held.copy();
    }

    // The colony loses its king (the queen lives on).
    @Override
    public void die(DamageSource source) {
        // NeoForge posts a cancellable event inside super.die. A lethal hit is not a loss.
        var owner = getColony();
        var prior = owner == null ? null : owner.royalLineage().orElse(null);
        super.die(source);
        if (!dead || isAlive() || owner == null || getColony() != owner) return;
        if (getColonyId() != null && level() instanceof ServerLevel serverLevel) {
            if (prior != null && (serverLevel.getEntity(getUUID()) != this
                    || owner.royalLineage().orElseThrow().generation() != prior.generation())) return;
            ColonyManager manager = ColonyManager.get(serverLevel);
            Colony colony = getColony();
            if (colony != null) {
                if (colony.version() == SavannaParts.TERMITE_TRIAL && (isCarryingEgg() || prior != null && colony.brood().holdsEgg(getUUID()))) {
                    if (isCarryingEgg() && colony.brood().holdsEgg(getUUID())) dropLoadOnDeath(serverLevel, colony);
                    if (prior != null && (serverLevel.getEntity(getUUID()) != this || getColony() != owner)) return;
                    if (prior != null && colony.brood().holdsEgg(getUUID())) colony.brood().foldCarriedEgg(getUUID());
                    colony.part(SavannaParts.KING_CARE).ifPresent(KingCare::putDown);
                }
                var pair = colony.royalLineage().orElse(null);
                if (pair != null) {
                    colony.confirmRoyalLoss(serverLevel, RoyalLineage.Role.KING, getUUID(), pair.generation());
                } else {
                    colony.setCount(CASTE, colony.getCount(CASTE) - 1);
                    manager.markChanged();
                }
            }
        }
    }

    /** Its body in the species file's fight numbers (M8 step 2a). */
    @Override
    public String fightBody() {
        return CASTE;
    }

    /** M8 step 3Q: its clip file has the cleaning clips (tools/groom_motion.py), not the digging and carrying ones. */
    @Override
    protected boolean hasGroomClips() {
        return true;
    }
}
