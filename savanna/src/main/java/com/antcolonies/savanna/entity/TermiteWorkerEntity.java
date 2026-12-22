package com.antcolonies.savanna.entity;

import com.antcolonies.entity.AbstractAntEntity;
import com.antcolonies.entity.ColonyBorn;
import com.antcolonies.entity.WorkerHunger;
import com.antcolonies.colony.AwayLife;
import com.antcolonies.colony.Caste;
import com.antcolonies.colony.Colony;
import com.antcolonies.colony.ColonyManager;
import com.antcolonies.colony.ColonyRole;
import com.antcolonies.savanna.entity.goal.FoundingCareGoal;
import com.antcolonies.colony.Population;
import com.antcolonies.nav.AntPathFinder;
import com.antcolonies.savanna.colony.Alarm;
import com.antcolonies.savanna.colony.SavannaParts;
import com.antcolonies.entity.goal.AllogroomGoal;
import com.antcolonies.entity.goal.GroomGoal;
import com.antcolonies.entity.goal.AntWanderGoal;
import com.antcolonies.savanna.entity.goal.BuildMoundGoal;
import com.antcolonies.entity.goal.CarryCorpseGoal;
import com.antcolonies.entity.goal.CarryEggGoal;
import com.antcolonies.entity.goal.ClipGrassGoal;
import com.antcolonies.entity.goal.FeedLarvaGoal;
import com.antcolonies.entity.goal.FeedQueenGoal;
import com.antcolonies.entity.goal.FleeGoal;
import com.antcolonies.entity.goal.GatherFoodGoal;
import com.antcolonies.entity.goal.GoInsideGoal;
import com.antcolonies.entity.goal.NoticeGoal;
import com.antcolonies.savanna.entity.goal.PlugHoleGoal;
import com.antcolonies.entity.goal.ScoutGoal;
import com.antcolonies.entity.goal.SealGoal;
import com.antcolonies.savanna.entity.goal.ShapeMoundGoal;
import com.antcolonies.entity.goal.StandByQueenGoal;
import com.antcolonies.entity.goal.StoreFoodGoal;
import com.antcolonies.entity.goal.DigGoal;
import com.antcolonies.entity.goal.EatGoal;
import com.antcolonies.savanna.SavannaSpecies;
import com.antcolonies.savanna.colony.Phase7Trial;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;

/**
 * A termite worker (Macrotermes): pale, soft and blind. It digs (the first workers open the entrance the royal pair
 * sealed, then the fungus garden rooms and galleries under the mound for soil), builds the mound layer by layer and
 * shapes its pieces, gathers dead plant material (forage) and builds it into fungus comb in the gardens, and wanders
 * near the nest. Like the ants' workers they share the work out: nurses (from 3 workers on) carry the queen's eggs into
 * the gardens and feed fungus nodules to her and the nymphs, the rest are half builders (digging and building) and half
 * foragers; one with nothing to do for a few seconds helps with the other jobs. Foragers go out at night and in the rain, through the foraging holes (which the
 * workers open then and plug again afterwards) or now and then by a chimney; the rest of the time every worker stays
 * inside the nest and the mound, out of the sun. It joins the nearest termite colony when put down with a spawn egg,
 * and is born into its colony when a nymph grows up.
 */
public class TermiteWorkerEntity extends AbstractAntEntity implements ColonyBorn, AwayLife.Returning, Population.WorkerForms {
    public enum Form { MINOR, MAJOR }

    // Older trial workers and unspecialized adults use the original worker group.
    private Form form;

    public Form workerForm() {
        return form == null ? Form.MINOR : form;
    }

    @Override
    public boolean secondWorkerForm() {
        return form == Form.MAJOR;
    }

    @Override
    public void restoreWorkerForm(Colony colony, boolean second) {
        if (colony.version() != SavannaParts.TERMITE_TRIAL || form != null)
            throw new IllegalStateException("Worker form already set or outside trial");
        form = second ? Form.MAJOR : Form.MINOR;
    }

    private final ReturnWalk returnWalk = new ReturnWalk();

    @Override
    public void resumeReturn(ServerLevel level, Colony colony, long elapsed) {
        returnWalk.resume(level, colony, this, elapsed);
    }

    /** Counted under the same caste name as ant workers (each colony has its own counts). */
    public static final String CASTE = Caste.WORKER;
    /** How close (in blocks) a termite colony must be for a new worker to join it. */
    private static final double JOIN_RADIUS = 32.0;

    private boolean colonyChecked;
    /**
     * Its own meals (once its colony has comb): a young worker eats a fungus nodule, an older one a bite of old comb,
     * once a day; without it slows down and then starves. The numbers are in the species profile ({@code worker}).
     */
    @org.jetbrains.annotations.Nullable
    private WorkerHunger hunger; // (made on first use: the goals are set up before the fields, in the mob's constructor)

    private WorkerHunger hunger() {
        if (hunger == null) {
            hunger = new WorkerHunger(this);
        }
        return hunger;
    }

    public TermiteWorkerEntity(EntityType<? extends TermiteWorkerEntity> type, Level level) {
        super(type, level);
        this.moveControl = new TermiteMoveControl(this);
    }

    @Override
    public net.minecraft.resources.ResourceLocation species() {
        return SavannaSpecies.MACROTERMES;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 1.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // A worker that feels a Matabele close (or a stung nestmate) runs for the nearest hole and goes down (M8 2b+).
        this.goalSelector.addGoal(0, new FleeGoal(this));
        // A raid broke into the gallery: workers between the break and the nest go deeper, and pack it shut behind them (M8 2f).
        this.goalSelector.addGoal(0, new com.antcolonies.savanna.entity.goal.RetreatGoal(this));
        // A hungry worker eats before anything else: a nodule (young) or old comb (older) in the fungus garden.
        this.goalSelector.addGoal(1, new EatGoal(this, hunger()));
        // What a termite holds goes where it belongs first: forage to the food store, soil to the mound.
        this.goalSelector.addGoal(1, new StoreFoodGoal(this));
        this.goalSelector.addGoal(1, new BuildMoundGoal(this));
        this.goalSelector.addGoal(2, new ShapeMoundGoal(this));
        // Nurses carry the queen's eggs into the fungus gardens and feed nodules to the queen and the nymphs.
        this.goalSelector.addGoal(2, new CarryEggGoal(this));
        this.goalSelector.addGoal(2, new FeedLarvaGoal(this));
        this.goalSelector.addGoal(2, new FeedQueenGoal(this));
        this.goalSelector.addGoal(2, new PlugHoleGoal(this));
        // Builders keep the nest shut: any opening in its walls (a cave, a block a player broke) is packed with mound soil.
        this.goalSelector.addGoal(2, new SealGoal(this));
        // Builders dig, foragers fetch food off the ground and cut it off plants.
        this.goalSelector.addGoal(3, new DigGoal(this, () -> true, () -> mayDo(ColonyRole.BUILDER)));
        this.goalSelector.addGoal(3, new GatherFoodGoal(this));
        this.goalSelector.addGoal(3, new CarryCorpseGoal(this));
        this.goalSelector.addGoal(4, new FoundingCareGoal(this));
        this.goalSelector.addGoal(4, new ClipGrassGoal(this));
        this.goalSelector.addGoal(4, new ScoutGoal(this));
        // Outside when it is time to stay in: back inside.
        this.goalSelector.addGoal(4, new GoInsideGoal(this));
        // With nothing to do, a player's steps or a jump shaking the ground near: it freezes, antennae up (it is blind).
        this.goalSelector.addGoal(4, new NoticeGoal(this));
        // M8 3Q: at rest, cleaning its antennae and its nestmates (often: termites groom each other constantly); no naps
        this.goalSelector.addGoal(5, new GroomGoal(this));
        this.goalSelector.addGoal(5, new AllogroomGoal(this));
        // (after the cleaning, review R3-12: at the same rank a nurse standing by the queen, which she does for good,
        // never cleaned herself or a nestmate, so the queen's court stood still; real court workers groom all the time)
        this.goalSelector.addGoal(6, new StandByQueenGoal(this));
        this.goalSelector.addGoal(7, new AntWanderGoal(this, 1.0, 160, 5, () -> true).hangsFromCeilings(0.25F).restsFirst(1.0F)); // M8 3Q: rest first
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected boolean hasColonyRole() {
        return true;
    }

    /**
     * This worker joins no colony (a termite a test walks around by hand): otherwise it would join the nearest termite
     * colony on its first tick, which may be another test's colony nearby.
     */
    @Override
    public void keepOutOfColonies() {
        colonyChecked = true;
    }

    /** A worker that grew up from a nymph of this colony belongs to it from the start (and is counted). */
    @Override
    public void joinColony(Colony colony) {
        if (colony.version() == SavannaParts.TERMITE_TRIAL && form == null) form = Form.MINOR;
        setColonyId(colony.getId());
        com.antcolonies.colony.LineageIssue.mark(colony, this);
        colonyChecked = true;
        colony.setCount(CASTE, colony.getCount(CASTE) + 1);
    }

    private static final double ALARM_STEP_COST = 4.0;

    // Trial workers prefer a shorter exposure to a local alarm. Charge for danger
    // instead of forbidding it: a trapped carrier still needs its only way home.
    @Override
    public AntPathFinder.StepCosts walkHabits() {
        var usual = super.walkHabits();
        var colony = getColony();
        if (colony == null || colony.version() != SavannaParts.TERMITE_TRIAL
                || !colony.isAlarmed(level(), blockPosition())) return usual;
        var alarm = colony.part(SavannaParts.ALARM).orElse(null);
        if (alarm == null) return usual;
        // Snapshot only incidents this worker can feel when the walk begins.
        var here = blockPosition();
        var local = alarm.felt(level()).stream().filter(f -> f.kind() != Alarm.Kind.FELT
                && here.distSqr(f.at()) <= f.strength() * f.strength()).toList();
        if (local.isEmpty()) return usual;
        return usual.and((from, to, kind) -> {
            for (var danger : local) {
                if (to.cell().distSqr(danger.at()) <= danger.strength() * danger.strength()) return ALARM_STEP_COST;
            }
            return 0.0;
        });
    }

    /** Whether this worker has gone a day without a meal. */
    public boolean isHungry() {
        return hunger().isHungry();
    }

    /** For the tests: pretend the last meal was at this game time. */
    public void setLastAte(long gameTime) {
        hunger().setLastAte(gameTime);
    }

    @Override
    public long getLastMeal() {
        return hunger().getLastAte();
    }

    @Override
    public void setLastMeal(long gameTime) {
        hunger().setLastAte(gameTime);
    }

    // Once a second: hungry for a day and a half = slower, for three days = dead.
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 20 == 0 && level() instanceof ServerLevel serverLevel) {
            hunger().tick(serverLevel);
        }
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        hunger().save(tag);
        returnWalk.save(this, tag);
        if (form != null) tag.putString("WorkerForm", form.name());
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        hunger().load(tag);
        returnWalk.load(tag);
        form = tag.contains("WorkerForm") ? Form.valueOf(tag.getString("WorkerForm")) : null;
        // Restore the scaled hitbox before the first wall check beside a plant or in a tunnel.
        if (form != null) refreshDimensions();
    }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved()) {
            return; // back from being frozen, it went into its colony's numbers (see colony.AwayLife)
        }
        returnWalk.afterTick(this);
        // Once, on the first tick: a worker put down with a spawn egg joins the nearest termite colony.
        if (!colonyChecked && level() instanceof ServerLevel serverLevel) {
            colonyChecked = true;
            ColonyManager manager = ColonyManager.get(serverLevel);
            if (getColonyId() == null || manager.getColony(getColonyId()) == null) {
                Colony colony = manager.findNearest(blockPosition(), JOIN_RADIUS, SavannaSpecies.MACROTERMES);
                setColonyId(null);
                if (colony != null) {
                    joinColony(colony);
                    manager.markChanged();
                }
            }
        }
    }

    // A dead worker leaves the colony's headcount, and what it carried is left for another worker to pick up.
    private boolean lineageDeathCounted;

    @Override
    public void die(DamageSource source) {
        var priorOwner = getColony();
        boolean wasDead = dead;
        super.die(source);
        if (getColonyId() != null && level() instanceof ServerLevel serverLevel) {
            ColonyManager manager = ColonyManager.get(serverLevel);
            Colony colony = manager.getColony(getColonyId());
            if (colony != null) {
                // Native death is cancellable. Only one confirmed loss of this registered
                // Phase 8 member can release its obligations and change the household census.
                if (colony.royalLineage().isPresent()) {
                    if (wasDead || !dead || isAlive() || lineageDeathCounted || priorOwner != colony
                            || serverLevel.getEntity(getUUID()) != this) return;
                    lineageDeathCounted = true;
                }
                colony.part(SavannaParts.RAID_DEFENCE).ifPresent(raid -> raid.memberLost(serverLevel, this, false));
                colony.foodMap().lostFinder(getUUID());
                if (colony.nest().phase6Cathedral()) {
                    colony.part(SavannaParts.MOUND).ifPresent(mound -> mound.phase6BuilderDeparted(serverLevel, this));
                    AwayLife.releasePhase6Pellet(serverLevel, colony, this, "death");
                }
                dropLoadOnDeath(serverLevel, colony);
                colony.setCount(CASTE, colony.getCount(CASTE) - 1);
                manager.markChanged();
            }
        }
    }

    @Override
    protected void onFallParalysed() {
        if (!(level() instanceof ServerLevel level) || !isCarryingSeed()) return;
        Colony colony = getColony();
        if (!Phase7Trial.active(colony)) return;
        // The inherited item drop clears the jaw, strips harvested credit and keeps disposable-plot ownership.
        ItemStack load = getCarriedSeed();
        dropLoadOnDeath(level, colony);
        colony.foodMap().lostFinder(getUUID());
        colony.food().releaseStorePlace(getUUID());
        ColonyManager.get(level).markChanged();
        com.antcolonies.savanna.SavannaMod.LOGGER.info("[p7-defense] tick={} colony={} subject={} event=paralysed-cargo-released count={} cell={}",
                level.getGameTime(), colony.getId(), getUUID(), load.getCount(), blockPosition());
    }

    @Override
    public void carriedOff(ServerLevel level, boolean captured) {
        Colony colony = getColonyId() == null ? null : ColonyManager.get(level).getColony(getColonyId());
        if (colony != null)
            colony.part(SavannaParts.RAID_DEFENCE).ifPresent(raid -> raid.memberCollected(level, this, captured));
        super.carriedOff(level, captured);
    }

    // A dead worker leaves a body behind where it died (see AbstractAntEntity.remove).
    @Override
    protected boolean leavesBody() {
        return true;
    }

    @Override
    public String nestCaste() {
        return CASTE;
    }

    @Override
    public void comeOutOfNest(Colony colony, long grownUpAt) {
        super.comeOutOfNest(colony, grownUpAt);
        colonyChecked = true;
        hunger().eat();
    }

    /** M8 step 3Q: its clip file has the cleaning clips (tools/groom_motion.py), not the digging and carrying ones. */
    @Override
    protected boolean hasGroomClips() {
        return true;
    }
}
