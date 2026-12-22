package com.antcolonies.savanna.animal;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveSwarming;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A calm swarm on its way to a new home (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 6, part B): half
 * a hive flown out with its old queen, or a whole colony leaving, or a cluster setting off for the home its scouts found.
 * One light entity for the whole cloud, drawn as stage 4's angry swarm is ({@link SwarmCloud}); never saved, never hit,
 * never pushed, it passes through blocks (its bees inside a block are not drawn). Gentle: it stings nobody.
 *
 * <p>What it does: <b>pour</b> off the slots of the comb it left (that comb's block already shows what stays:
 * {@link HiveSwarming}); <b>mill</b> {@link #MILL_TICKS} whirling over it; <b>fly</b> at {@link #SPEED} to its cluster
 * spot or its home, at least {@link #OVER} blocks over the ground on the way; <b>land</b>: its hive put down there thinned
 * ({@link HiveSwarming#arrive}), its bees landing on its slots, then <b>settled</b>, the wall full; or, with nowhere to
 * go, <b>scatter</b> (the swarm is lost, as most real swarms are). Three real bees fly in it ({@link BeeSwarmer}). Its land
 * unloaded in the air (a save and quit), it settles by the hive book's sums.
 */
public class BeeSwarm extends Entity implements SwarmCloud, com.antcolonies.debug.FilmFacts {
    public static final byte POUR = 0, MILL = 1, FLY = 2, LAND = 3, SETTLED = 4, SCATTER = 5;
    /** Its speed (blocks a tick: 3 blocks a second, a walking player can follow it). */
    public static final double SPEED = 0.15;
    /** How long it whirls over the comb before it sets off (ticks), and where (blocks out and up). */
    public static final int MILL_TICKS = 300;
    static final double MILL_OUT = 3.0, MILL_UP = 2.0;
    /** The least height over the ground under it on the way (blocks), till it nears its goal. */
    static final double OVER = 6.0;
    /** It comes down to its goal from this far across (blocks). */
    static final double DESCENT = 10.0;
    /** How long a lost swarm takes to scatter (ticks). */
    static final int SCATTER_TICKS = 100;
    /** The real bees flying in it. */
    public static final int SWARMERS = 3;

    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(BeeSwarm.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_STATE_ID = SynchedEntityData.defineId(BeeSwarm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BEES = SynchedEntityData.defineId(BeeSwarm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> DATA_SLOTS_AT = SynchedEntityData.defineId(BeeSwarm.class, EntityDataSerializers.BLOCK_POS);
    /** The state of the hive its slots are read from (its block id), 0 to read the block there now. */
    private static final EntityDataAccessor<Integer> DATA_SLOTS_STATE = SynchedEntityData.defineId(BeeSwarm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ALL = SynchedEntityData.defineId(BeeSwarm.class, EntityDataSerializers.BOOLEAN);

    private int stateSince;
    private int shownStateId = -1;
    private Object clientBuzz;

    // ---- the server's (nothing saved)
    private int stateTicks;
    private BlockPos from = BlockPos.ZERO;
    @Nullable
    private BlockPos cluster, home;
    /** Its numbers: the bees and honey it carries to its new home. */
    private double colony, honey;
    private Vec3 millAt = Vec3.ZERO;
    private int drawnAtStart;
    private final List<HoneyBeeEntity> swarmers = new ArrayList<>();

    public BeeSwarm(EntityType<? extends BeeSwarm> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, POUR);
        builder.define(DATA_STATE_ID, 0);
        builder.define(DATA_BEES, 0);
        builder.define(DATA_SLOTS_AT, BlockPos.ZERO);
        builder.define(DATA_SLOTS_STATE, 0);
        builder.define(DATA_ALL, false);
    }

    /**
     * A swarm pours off the hive whose upper block is {@code hive} (its block was {@code was}: the bees fly off its slots,
     * every bee of it with {@code all}), out of {@code middle}, carrying {@code colony} bees and {@code honey} kg, to its
     * cluster spot (or null) and its home (or null: found later); it whirls out the way the comb's front ({@code front}) looks.
     */
    @Nullable
    public static BeeSwarm pour(ServerLevel level, BlockPos hive, BlockState was, boolean all, Vec3 middle, Vec3 front, int drawn,
            double colony, double honey, @Nullable BlockPos cluster, @Nullable BlockPos home) {
        BeeSwarm swarm = SavannaEntities.BEE_SWARM.get().create(level);
        if (swarm == null) {
            return null;
        }
        swarm.from = hive.immutable();
        swarm.cluster = cluster;
        swarm.home = home;
        swarm.colony = colony;
        swarm.honey = honey;
        swarm.drawnAtStart = drawn;
        swarm.entityData.set(DATA_BEES, drawn);
        swarm.entityData.set(DATA_SLOTS_AT, hive.immutable());
        swarm.entityData.set(DATA_SLOTS_STATE, Block.getId(was));
        swarm.entityData.set(DATA_ALL, all);
        swarm.moveTo(middle.x, middle.y, middle.z, 0.0F, 0.0F);
        swarm.millAt = middle.add(front.normalize().scale(MILL_OUT)).add(0, MILL_UP, 0);   // it whirls out in front of the comb
        level.addFreshEntity(swarm);
        return swarm;
    }

    // ---------------------------------------------------------------- what others read

    public byte state() {
        return entityData.get(DATA_STATE);
    }

    @Override
    public byte cloudLook() {
        return switch (state()) {
            case POUR -> SwarmCloud.POUR;
            case LAND -> SwarmCloud.LAND;
            case SETTLED -> SwarmCloud.SETTLED;
            default -> SwarmCloud.OUT;
        };
    }

    @Override
    public int bees() {
        return entityData.get(DATA_BEES);
    }

    @Override
    public boolean angry() {
        return false;
    }

    @Override
    public int stateAge() {
        return tickCount - stateSince;
    }

    @Override
    public BlockPos slotsAt() {
        return entityData.get(DATA_SLOTS_AT);
    }

    @Override
    @Nullable
    public BlockState slotsState(Level level) {
        int id = entityData.get(DATA_SLOTS_STATE);
        return id == 0 ? level.getBlockState(slotsAt()) : Block.stateById(id);
    }

    @Override
    public boolean allSlots() {
        return entityData.get(DATA_ALL);
    }

    /** The bees it carries (its numbers, not the ones drawn). */
    public double colony() {
        return colony;
    }

    public double honey() {
        return honey;
    }

    @Nullable
    public BlockPos clusterSpot() {
        return cluster;
    }

    @Nullable
    public BlockPos home() {
        return home;
    }

    /** Where it set out from. */
    public BlockPos from() {
        return from;
    }

    /** The real bees flying in it now. */
    public List<HoneyBeeEntity> swarmers() {
        swarmers.removeIf(Entity::isRemoved);
        return List.copyOf(swarmers);
    }

    private void to(byte state) {
        if (state != state()) {
            entityData.set(DATA_STATE, state);
            entityData.set(DATA_STATE_ID, entityData.get(DATA_STATE_ID) + 1);
            stateTicks = 0;
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STATE_ID.equals(key) && level().isClientSide) {
            stateSince = tickCount;
        }
    }

    // ---------------------------------------------------------------- the server's tick

    @Override
    public Object clientBuzz() {
        return clientBuzz;
    }

    @Override
    public void clientBuzz(Object buzz) {
        clientBuzz = buzz;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            int id = entityData.get(DATA_STATE_ID);
            if (id != shownStateId) {
                shownStateId = id;
                stateSince = tickCount;
            }
            if (tickCount % 40 == 1) { // (a buzz the game dropped starts anew)
                AngryBeeSwarm.startBuzz.accept(this);
            }
            return;
        }
        ServerLevel level = (ServerLevel) level();
        stateTicks++;
        switch (state()) {
            case POUR -> {
                if (stateTicks >= AngryBeeSwarm.SIT + AngryBeeSwarm.STREAM + AngryBeeSwarm.FLIGHT) {
                    to(MILL);
                    entityData.set(DATA_SLOTS_STATE, 0);
                }
            }
            case MILL -> {
                moveToward(millAt, SPEED * 0.5);
                if (stateTicks == 20) {
                    for (int i = 0; i < SWARMERS; i++) {
                        HoneyBeeEntity bee = HoneyBeeEntity.swarmer(level, SavannaEntities.HONEY_BEE.get(), this);
                        if (bee != null && level.addFreshEntity(bee)) {
                            swarmers.add(bee);
                        }
                    }
                }
                if (stateTicks >= MILL_TICKS) {
                    if (cluster == null && home == null) {
                        home = HiveSwarming.findHome(level, from);
                    }
                    to(cluster == null && home == null ? SCATTER : FLY);
                }
            }
            case FLY -> fly(level);
            case LAND -> {
                if (stateTicks >= AngryBeeSwarm.SIT + AngryBeeSwarm.STREAM + AngryBeeSwarm.FLIGHT) {
                    HiveSwarming.landed(level, slotsAt());
                    to(SETTLED);
                }
            }
            case SETTLED -> {
                if (stateTicks >= AngryBeeSwarm.LINGER) {
                    discard();
                }
            }
            case SCATTER -> {
                moveToward(position().add(0, 1, 0), SPEED * 0.3);
                entityData.set(DATA_BEES, (int) Math.round(drawnAtStart * Math.max(0, 1 - stateTicks / (double) SCATTER_TICKS)));
                if (stateTicks >= SCATTER_TICKS) {
                    discard();
                }
            }
        }
    }

    /** Its goal now: its cluster spot, else its home. */
    @Nullable
    private BlockPos goal() {
        return cluster != null ? cluster : home;
    }

    private void fly(ServerLevel level) {
        BlockPos goal = goal();
        if (goal == null) {
            to(SCATTER);
            return;
        }
        Vec3 here = position();
        // the goal's block is read only once it is near and its land is there (a far one's chunk was loaded for it on the spot)
        double off = Math.hypot(goal.getX() + 0.5 - here.x, goal.getZ() + 0.5 - here.z);
        Vec3 at = off <= DESCENT && HiveBook.landReady(level, goal) ? HiveSwarming.landingPoint(level, goal) : Vec3.atCenterOf(goal);
        double across = Math.sqrt((at.x - here.x) * (at.x - here.x) + (at.z - here.z) * (at.z - here.z));
        Vec3 aim = at;
        if (across > DESCENT) {
            // on the way: over the ground (and the trees) under it, coming down to its goal's height only near it
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(here.x), (int) Math.floor(here.z));
            double y = Math.max(at.y, ground + OVER);
            aim = new Vec3(at.x, y, at.z);
        }
        if (moveToward(aim, SPEED) && aim == at) {
            arrive(level, goal);
        }
    }

    private void arrive(ServerLevel level, BlockPos goal) {
        boolean toCluster = goal.equals(cluster);
        if (HiveSwarming.arrive(level, this, goal, toCluster)) {
            entityData.set(DATA_SLOTS_AT, goal);
            entityData.set(DATA_SLOTS_STATE, 0);
            entityData.set(DATA_ALL, false);
            to(LAND);
            for (HoneyBeeEntity bee : swarmers()) {
                bee.discard();            // (in with the cloud)
            }
            return;
        }
        // its spot was taken on the way: on to its home (a new one found from here), or lost
        if (toCluster) {
            cluster = null;
        } else {
            home = null;
        }
        if (home == null) {
            home = HiveSwarming.findHome(level, from);
        }
        if (home == null) {
            to(SCATTER);
        }
    }

    /** Moves its middle toward {@code to} at most {@code speed}; true once there. */
    private boolean moveToward(Vec3 to, double speed) {
        Vec3 way = to.subtract(position());
        double d = way.length();
        if (d <= speed) {
            setPos(to.x, to.y, to.z);
            return true;
        }
        Vec3 at = position().add(way.scale(speed / d));
        setPos(at.x, at.y, at.z);
        return false;
    }

    /**
     * The world is about to close, its land still loaded ({@code SavannaEvents.onServerStopping}): a swarm on its way
     * settles at its home by the hive book's sums, for it is not saved itself. (Until review R15-3 this hung on
     * {@code onRemovedFromLevel}, which the game calls for an unsaved entity with no reason given, so it never ran; and
     * its three bees were discarded there, out of the very list the game walks as the land goes: a crash. They go by
     * themselves once their swarm is gone, {@link BeeSwarmer}.)
     */
    public void settleNow(ServerLevel level) {
        if (!isRemoved() && state() <= FLY) {
            BlockPos to = home != null ? home : HiveSwarming.findHome(level, from);
            HiveSwarming.settleBySums(level, to, colony, honey);
            discard();
        }
    }

    // ---------------------------------------------------------------- a light, unsaved thing

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    private static final String[] STATES = {"pour", "mill", "fly", "land", "settled", "scatter"};

    /** For the film camera: what it is doing ({@code swarm}), its bees. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("swarm", STATES[Math.max(0, Math.min(STATES.length - 1, state()))]);
        out.put("bees", bees());
        out.put("colony", (int) colony);
    }

    @Override
    public String toString() {
        return "calm swarm of " + (int) colony + " bees (" + bees() + " drawn) from " + from.toShortString() + " state "
                + STATES[Math.max(0, Math.min(STATES.length - 1, state()))] + (cluster != null ? " to cluster " + cluster.toShortString() : "")
                + (home != null ? " home " + home.toShortString() : "");
    }
}
