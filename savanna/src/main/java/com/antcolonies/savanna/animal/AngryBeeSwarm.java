package com.antcolonies.savanna.animal;

import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import com.antcolonies.savanna.bee.HiveBees;
import com.antcolonies.savanna.bee.HiveBook;
import com.antcolonies.savanna.bee.HiveDefence;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * An angry hive's swarm (the bees' plan {@code docs/plans/honey-bees-game.md}, stage 4; the card's one
 * {@code AngryBeeSwarmEntity}): one light entity for the whole cloud, so a hundred bees cost the server one thing and
 * the network a few numbers. The server knows its middle, how many bees it holds, its target and what it is doing; the
 * players' computers draw every bee ({@code client/bee/SwarmRenderer}) and play its one buzz.
 *
 * <p>What it does ({@link HiveDefence} sets it off): <b>warn</b>, 20 guards round the intruder's head; <b>pour</b>, its
 * bees stream off the comb onto the target, lowest launch rank first; <b>chase</b>, its middle on the target's head at
 * {@link #SPEED} (5 blocks a second: walking you are caught, sprinting you slowly get away), handing out a sting every
 * {@link #STING_STILL} ticks to its real stingers ({@link BeeDefender}), every {@link #STING_RUN} at a runner;
 * <b>wait</b> over the water while its target is under it; <b>home</b>, back to the comb; <b>land</b>, each bee back onto
 * its own slot; <b>settled</b>, the wall full again. The chase ends past {@link #GIVE_UP} blocks from home, under water
 * (after the wait), or when its target is dead, gone or a spectator. A hive broken while it was out has no home: its
 * swarm rises and is gone. Never saved, never hit, never pushed; it passes through blocks (its bees inside a block are
 * not drawn).
 */
public class AngryBeeSwarm extends Entity implements com.antcolonies.debug.FilmFacts, SwarmCloud {
    public static final byte WARN = 0, POUR = 1, CHASE = 2, WAIT = 3, HOME = 4, LAND = 5, SETTLED = 6;
    /** The warning's guards. */
    public static final int WARN_BEES = 20;
    /** Its speed (blocks a tick): the chase's 5 blocks a second, the warning's guards a little quicker off the comb. */
    public static final double SPEED = 0.25, WARN_SPEED = 0.3;
    /** The chase ends with its target this far from the comb (blocks; the card's 40 to 60). */
    public static final double GIVE_UP = 50.0;
    /**
     * The pour and the landing (ticks): the first {@link #SIT} its bees still sit on their slots (the wall's picture is
     * drawn again meanwhile), then bee {@code i} of {@code n} leaves at {@code SIT + STREAM * i / n} and takes
     * {@link #FLIGHT} to its place. Landing the other way round, then they sit {@link #LINGER} till the wall is full again.
     */
    public static final int SIT = 4, STREAM = 20, FLIGHT = 14, LINGER = 10;
    /** How long it waits over the water for a diver (ticks). */
    public static final int WAIT_TICKS = 100;
    /** The rhythm of its stings (ticks): one every 2.5 s at a target standing or walking, every 4 s at a runner. */
    public static final int STING_STILL = 50, STING_RUN = 80;
    /** Its middle this near its target's head, it stings (blocks). */
    public static final double STING_REACH = 2.5;
    /** A target faster than this (blocks a tick, on the ground) is running: no bee can land on it. */
    public static final double RUNNING = 0.2;
    /** A swarm whose hive is gone rises this long, then is gone (ticks). */
    static final int RISE = 60;

    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(AngryBeeSwarm.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_STATE_ID = SynchedEntityData.defineId(AngryBeeSwarm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BEES = SynchedEntityData.defineId(AngryBeeSwarm.class, EntityDataSerializers.INT);
    /** How many of its bees were already round the target when it erupted (the warning's guards). */
    private static final EntityDataAccessor<Integer> DATA_WARNED = SynchedEntityData.defineId(AngryBeeSwarm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(AngryBeeSwarm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> DATA_HOME = SynchedEntityData.defineId(AngryBeeSwarm.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_ERUPTED = SynchedEntityData.defineId(AngryBeeSwarm.class, EntityDataSerializers.BOOLEAN);

    /** The players' computers start its buzz through this (set by the client's setup; nothing on a server). */
    public static Consumer<Entity> startBuzz = swarm -> { };
    private Object clientBuzz;
    /** The client's tick when its state last changed (its bees' timing). */
    private int stateSince;
    private int shownStateId = -1;

    // ---- the server's (nothing saved)
    @Nullable
    private UUID target;
    private Vec3 homeAt = Vec3.ZERO;
    private int stateTicks, stingTimer = STING_STILL / 2, stings;
    private Vec3 waitAt = Vec3.ZERO;
    @Nullable
    private Vec3 targetWas;
    private double targetSpeed;
    /** The cling points on its target now taken (a bit each). */
    private int pointsTaken;
    /** The stinger whose sting is on its way now (one at a time), or null. */
    @Nullable
    private BeeDefender stinging;

    public AngryBeeSwarm(EntityType<? extends AngryBeeSwarm> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, WARN);
        builder.define(DATA_STATE_ID, 0);
        builder.define(DATA_BEES, 0);
        builder.define(DATA_WARNED, 0);
        builder.define(DATA_TARGET, -1);
        builder.define(DATA_HOME, BlockPos.ZERO);
        builder.define(DATA_ERUPTED, false);
    }

    // ---------------------------------------------------------------- made by an angry hive

    /** A warning: 20 guards off the comb at {@code middle} to the intruder's head. */
    @Nullable
    public static AngryBeeSwarm warn(ServerLevel level, BlockPos hive, Vec3 middle, LivingEntity target) {
        AngryBeeSwarm swarm = make(level, hive, middle, target);
        if (swarm == null) {
            return null;
        }
        swarm.entityData.set(DATA_BEES, WARN_BEES);
        level.addFreshEntity(swarm);
        return swarm;
    }

    /** An eruption with no warning: {@code bees} pour off the comb at its target. */
    @Nullable
    public static AngryBeeSwarm erupt(ServerLevel level, BlockPos hive, Vec3 middle, LivingEntity target, int bees) {
        AngryBeeSwarm swarm = make(level, hive, middle, target);
        if (swarm == null) {
            return null;
        }
        swarm.erupt(target, bees);
        level.addFreshEntity(swarm);
        return swarm;
    }

    @Nullable
    private static AngryBeeSwarm make(ServerLevel level, BlockPos hive, Vec3 middle, LivingEntity target) {
        AngryBeeSwarm swarm = SavannaEntities.ANGRY_BEE_SWARM.get().create(level);
        if (swarm == null) {
            return null;
        }
        swarm.homeAt = middle;
        swarm.entityData.set(DATA_HOME, hive.immutable());
        swarm.moveTo(middle.x, middle.y, middle.z, 0.0F, 0.0F);
        swarm.aim(target);
        return swarm;
    }

    private void aim(LivingEntity target) {
        this.target = target.getUUID();
        entityData.set(DATA_TARGET, target.getId());
    }

    /** The warning turns into the eruption (or a swarm starts with one): its target, all its bees pouring off. */
    public void erupt(LivingEntity target, int bees) {
        aim(target);
        if (!erupted()) {
            entityData.set(DATA_WARNED, state() == WARN ? Math.min(bees, bees()) : 0);
        }
        entityData.set(DATA_ERUPTED, true);
        entityData.set(DATA_BEES, Math.max(bees, bees()));
        to(POUR);
    }

    /** The warning is over (the intruder walked off): its guards go back in. */
    public void calm() {
        if (state() == WARN) {
            to(HOME);
        }
    }

    // ---------------------------------------------------------------- what others read

    public byte state() {
        return entityData.get(DATA_STATE);
    }

    /** How many bees it holds now (the stingers it made are no longer in it). */
    @Override
    public int bees() {
        return entityData.get(DATA_BEES);
    }

    /** How many of its first bees were the warning's guards (already round the target when it poured). */
    @Override
    public int warned() {
        return entityData.get(DATA_WARNED);
    }

    /** Whether it is a real eruption (not only a warning). */
    public boolean erupted() {
        return entityData.get(DATA_ERUPTED);
    }

    /** The hive it came out of (its upper block). */
    public BlockPos home() {
        return entityData.get(DATA_HOME);
    }

    /** Its target's id on this side, or -1. */
    public int targetId() {
        return entityData.get(DATA_TARGET);
    }

    /** How long since its state last changed, on the players' computers (ticks). */
    @Override
    public int stateAge() {
        return tickCount - stateSince;
    }

    // ---- how it is drawn (the one way, {@link SwarmCloud})
    @Override
    public byte cloudLook() {
        return switch (state()) {
            case WARN -> SwarmCloud.WARN;
            case POUR -> SwarmCloud.POUR;
            case LAND -> SwarmCloud.LAND;
            case SETTLED -> SwarmCloud.SETTLED;
            default -> SwarmCloud.OUT;
        };
    }

    @Override
    public boolean tight() {
        return state() == WARN || !erupted();
    }

    @Override
    public boolean angry() {
        return erupted();
    }

    @Override
    public BlockPos slotsAt() {
        return home();
    }

    @Override
    @Nullable
    public net.minecraft.world.level.block.state.BlockState slotsState(Level level) {
        return level.getBlockState(home());
    }

    /** Whether it is after its target now (its stingers sting only then). */
    public boolean chasing() {
        byte s = state();
        return s == POUR || s == CHASE;
    }

    /** Its target on the server, or null when it has none any more. */
    @Nullable
    public LivingEntity target(ServerLevel level) {
        Entity e = target == null ? null : level.getEntity(target);
        return e instanceof LivingEntity l && l.isAlive() && !l.isRemoved() && !l.isSpectator() && l.level() == level ? l : null;
    }

    /** Whether its target is running now (no bee can land on it). */
    public boolean targetRunning() {
        return targetSpeed > RUNNING;
    }

    /** A stinger came out of it: one bee fewer in the cloud. */
    public void takeOne() {
        entityData.set(DATA_BEES, Math.max(0, bees() - 1));
    }

    /** A sting was given (taken off its hive's bees when it is home). */
    public void stung() {
        stings++;
    }

    /** A free cling point on its target (0 to 5), taken; -1 when all are. */
    public int claimPoint() {
        int start = random.nextInt(BeeDefender.POINTS.length);
        for (int k = 0; k < BeeDefender.POINTS.length; k++) {
            int i = (start + k) % BeeDefender.POINTS.length;
            if ((pointsTaken & (1 << i)) == 0) {
                pointsTaken |= 1 << i;
                return i;
            }
        }
        return -1;
    }

    public void freePoint(int i) {
        if (i >= 0) {
            pointsTaken &= ~(1 << i);
        }
    }

    /** A stinger could not take its sting (no way to its target): the next one gets it soon (once none is on its way). */
    public void stingAgain() {
        stingTimer = Math.min(stingTimer, 10);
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
                startBuzz.accept(this);
            }
            return;
        }
        ServerLevel level = (ServerLevel) level();
        stateTicks++;
        LivingEntity t = target(level);
        if (t != null) {
            Vec3 at = t.position();
            targetSpeed = targetWas == null ? 0 : Math.sqrt((at.x - targetWas.x) * (at.x - targetWas.x) + (at.z - targetWas.z) * (at.z - targetWas.z));
            targetWas = at;
            if (t.isSprinting()) {
                targetSpeed = Math.max(targetSpeed, RUNNING + 0.01);
            }
        }
        // (a comb its colony has left since, for a fire, is no home either)
        // (its land not loaded is not "gone": looking at it would hold the whole game up until it is)
        boolean hive = !com.antcolonies.colony.LandReady.at(level, home())
                || level.getBlockState(home()).getBlock() instanceof HiveBlock && HiveBook.get(level).at(home()) != null;
        switch (state()) {
            case WARN -> {
                if (t == null) {
                    to(HOME);
                } else {
                    moveToward(t.getEyePosition(), WARN_SPEED);
                }
            }
            case POUR -> {
                if (t == null) {
                    to(HOME);
                } else {
                    moveToward(t.getEyePosition(), SPEED);
                    stingTimer--;
                    if (stateTicks >= SIT + STREAM) {
                        to(CHASE);
                    }
                }
            }
            case CHASE -> chase(level, t);
            case WAIT -> {
                moveToward(waitAt, SPEED);
                if (t != null && !t.isUnderWater() && t.position().distanceTo(homeAt) <= GIVE_UP) {
                    to(CHASE);
                } else if (stateTicks >= WAIT_TICKS) {
                    to(HOME);
                }
            }
            case HOME -> {
                if (!hive && erupted()) {
                    moveToward(position().add(0, 1, 0), SPEED * 0.5);     // its hive is gone: up and away
                    if (stateTicks >= RISE) {
                        discard();
                    }
                } else if (moveToward(homeAt, SPEED)) {
                    to(LAND);
                }
            }
            case LAND -> {
                if (stateTicks >= SIT + STREAM + FLIGHT) {
                    if (erupted()) {
                        to(SETTLED);
                        HiveDefence.home(level, home(), stings);
                    } else {
                        HiveDefence.calmed(level, home());
                        discard();
                    }
                }
            }
            case SETTLED -> {
                if (stateTicks >= LINGER) {
                    discard();
                }
            }
        }
    }

    private void chase(ServerLevel level, @Nullable LivingEntity t) {
        if (t == null || t.position().distanceTo(homeAt) > GIVE_UP) {
            to(HOME);
            return;
        }
        if (t.isUnderWater()) {
            BlockPos.MutableBlockPos at = BlockPos.containing(t.getEyePosition()).mutable();
            for (int i = 0; i < 24 && level.getFluidState(at).is(FluidTags.WATER); i++) {
                at.move(0, 1, 0);
            }
            waitAt = new Vec3(t.getX(), at.getY() + 1.2, t.getZ());
            to(WAIT);
            return;
        }
        if (bees() == 0 && HiveBees.outOf(level, home()).stream().noneMatch(b -> b.role() == HoneyBeeEntity.Role.DEFENDER)) {
            to(HOME);             // every bee of it has stung: nothing left to chase with
            return;
        }
        Vec3 eye = t.getEyePosition();
        moveToward(eye, SPEED);
        if (stinging != null && !stinging.owesSting()) {
            stinging = null;
        }
        if (position().distanceTo(eye) <= STING_REACH) {
            stingTimer = Math.max(0, stingTimer - 1);
            // one sting on its way at a time: the rhythm is never quicker, only slower when a stinger cannot get there
            if (stingTimer == 0 && stinging == null) {
                BeeDefender stinger = BeeDefender.nextStinger(level, home(), t);
                if (stinger != null) {
                    stinger.sting(t, targetRunning());
                    stinging = stinger;
                    stingTimer = targetRunning() ? STING_RUN : STING_STILL;
                } else {
                    stingTimer = 5;
                }
            }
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

    /** For the tests: the stings it has handed out. */
    public int stings() {
        return stings;
    }

    private static final String[] STATES = {"warn", "pour", "chase", "wait", "home", "land", "settled"};

    /** For the film camera: what it is doing ({@code swarm}), its bees, its stings. */
    @Override
    public void filmFacts(java.util.Map<String, Object> out) {
        out.put("swarm", STATES[Math.max(0, Math.min(STATES.length - 1, state()))]);
        out.put("bees", bees());
        out.put("stings", stings);
        out.put("erupted", erupted());
    }

    @Override
    public String toString() {
        return "bee swarm of " + bees() + " from " + home().toShortString() + " state " + state();
    }

    /** The real bees out of its hive now (the tests). */
    public java.util.List<HoneyBeeEntity> bees(ServerLevel level) {
        return HiveBees.outOf(level, home());
    }
}
