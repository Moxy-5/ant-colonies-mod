package com.antcolonies.savanna.curtain;

import java.util.BitSet;
import java.util.function.Consumer;

import org.joml.Vector3f;

import com.antcolonies.colony.LandReady;
import com.antcolonies.savanna.curtain.CurtainPlan.Slot;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The driver ants' living curtain ({@code docs/plans/driver-ants-game/curtain-game.md}): one light entity in the middle of the
 * room's floor for the whole hanging mass. The server knows how many ants hang and what frightened them ({@link CurtainState});
 * the players' games draw every ant ({@code client/curtain}). Some of them are real driver ants ({@link #setReal}): each
 * keeps to her place in the plan and moves by the same sums, is drawn with the others, and can be hit. Struck, she lets
 * go and is an ant like any other; her place stays empty.
 *
 * <p>The room's roof and its window are watched: a block of them broken frightens the curtain, and nobody hangs where the
 * roof is gone until it is mended.
 */
public class LivingCurtain extends Entity {
    /** Ants at night for every hundred by day: the others are out hunting (Claude's pick). */
    public static final float NIGHT = 0.35F;
    /** So many a new curtain has: the great one, that takes the queen in (Claude's pick). */
    public static final int FIRST = 2000;
    public static final int MOST = 5000, MOST_REAL = 150;
    /** Real ants put in a tick, so a big number does not stall one. */
    private static final int A_TICK = 10;
    private static final EntityDataAccessor<CompoundTag> DATA_STATE = SynchedEntityData.defineId(LivingCurtain.class, EntityDataSerializers.COMPOUND_TAG);

    /** Told when a curtain comes into or leaves a player's game (set by the client's setup; nothing on a server). */
    public static Consumer<LivingCurtain> clientJoined = c -> { }, clientLeft = c -> { };

    private int ants = FIRST, real;
    private boolean night;
    private CurtainState state = CurtainState.still(FIRST);
    /** The room it hangs in, and the one it shall have as soon as nobody is on a long way through the old one (null: this one). */
    private CurtainSpace space = CurtainSpace.USUAL, nextSpace;
    /** Places whose real ant was struck, killed or taken. */
    private BitSet gone = new BitSet();
    private BitSet realSlots = new BitSet();
    /** Rises with every new state, so a player's game knows to look. */
    private int stateId;
    private CurtainMotion motion;
    /** The server's: which roof and window blocks stood at the last look (roof first, a bit each); -1: not looked yet. */
    private int stood = -1;
    private final java.util.Map<Integer, DriverAntEntity> held = new java.util.HashMap<>();

    public LivingCurtain(EntityType<? extends LivingCurtain> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, new CompoundTag());
    }

    /** The colony whose queen it hangs over: gone with it, whoever ended it and wherever the players were. Null: nobody's. */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID colony;

    public boolean hasColony() {
        return colony != null;
    }

    public void belongTo(java.util.UUID colony) {
        this.colony = colony;
    }

    // ---------------------------------------------------------------- what it is told

    public int ants() {
        return ants;
    }

    public int real() {
        return real;
    }

    public boolean isNight() {
        return night;
    }

    public CurtainState state() {
        return state;
    }

    /** Places without an ant. */
    public BitSet gone() {
        return gone;
    }

    public int stateId() {
        return stateId;
    }

    /** How many ants it shall have by day; the change is a coming and going of ants. */
    public void setAnts(int count) {
        ants = Mth.clamp(count, 0, Math.min(MOST, CurtainPlan.current().slots.size()));
        real = Math.min(real, ants);
        gone.clear();
        change();
    }

    /** So many ants and real ones, there at once, for measuring. */
    public void setAtOnce(int count, int realOnes) {
        ants = Mth.clamp(count, 0, Math.min(MOST, CurtainPlan.current().slots.size()));
        real = Mth.clamp(realOnes, 0, Math.min(MOST_REAL, ants));
        gone.clear();
        publish(CurtainState.still(ants));
    }

    /** How many of them are real ants. Lost ones are replaced. */
    public void setReal(int count) {
        real = Mth.clamp(count, 0, Math.min(MOST_REAL, ants));
        gone.clear();
        publish(state);
    }

    /**
     * The open room in the curtain's own coordinates (0 0 0: the middle of its floor; z grows to the front) and which holes at the back of its
     * side walls are open: the ants come and go through those, and climb the back wall. Told to the players and saved. A change waits until a
     * coming, a going or a fright is over; who is only passing through at that moment is gone. May be called as often as one likes.
     */
    public void setRoom(float minX, float maxX, float minZ, float maxZ, boolean leftHole, boolean rightHole) {
        CurtainSpace wanted = new CurtainSpace(minX, maxX, minZ, maxZ, leftHole, rightHole, false);
        nextSpace = wanted.equals(space) ? null : wanted;
        if (!isAddedToLevel()) {
            newSpace();
        }
    }

    public CurtainSpace room() {
        return space;
    }

    private void newSpace() {
        if (nextSpace != null) {
            space = nextSpace;
            nextSpace = null;
            publish(new CurtainState(state.from(), state.to(), state.changeAt(), state.dropAt(), state.dropPoint(), state.missing(), state.before(), state.mendedAt(),
                    level().getGameTime(), state.wasFrom(), state.wasAt()));
        }
    }

    public void setNight(boolean dark) {
        night = dark;
        change();
    }

    private int wanted() {
        return night ? Math.round(ants * NIGHT) : ants;
    }

    private void change() {
        if (level().isClientSide) {
            return;
        }
        if (state.dropping()) {
            publish(state);                     // after a fright the curtain comes back at the number then wanted
            return;
        }
        int now = state.to();
        long time = level().getGameTime();
        if (wanted() != now && motion().settled(time)) {    // (else when all are where they were going: tick())
            publish(new CurtainState(now, wanted(), time, CurtainState.NEVER, new Vector3f(), state.missing(), 0, state.mendedAt(), state.passingFrom(),
                    state.from(), state.from() == state.to() ? CurtainState.NEVER : state.changeAt()));
        } else {
            publish(state);
        }
    }

    /** How many hang or are on their way at this moment . */
    public int hangingNow() {
        if (state.from() == state.to()) {
            return state.to();
        }
        float share = (float) ((level().getGameTime() - state.changeAt()) / 20.0) / CurtainMotion.spread(state.to() - state.from());
        return Math.round(Mth.lerp(Mth.clamp(share, 0.0F, 1.0F), state.from(), state.to()));
    }

    /** Frightens it: everybody lets go, those nearest {@code from} (in the world) first. */
    public void frighten(Vec3 from) {
        frighten(from, state.missing());
    }

    /** {@code missing}: the roof's blocks gone by now, the ones that made the fright among them. */
    private void frighten(Vec3 from, int missing) {
        if (level().isClientSide || state.dropping()) {
            return;
        }
        Vector3f point = toRoom(from);
        if (point.length() > 4.0F) {
            point.normalize(4.0F);              // (each lets go the later the further off she is: from afar it is only a side)
        }
        publish(new CurtainState(state.from(), state.to(), state.changeAt(), level().getGameTime(), point, missing, state.missing(),
                state.mendedAt(), state.passingFrom(), state.wasFrom(), state.wasAt()));
    }

    // ---------------------------------------------------------------- the room's own directions

    /** The turn (radians, about y) that takes the room's +z, the player's side, to the way this entity faces. */
    public float roomTurn() {
        return -getYRot() * Mth.DEG_TO_RAD;
    }

    public Vec3 toWorld(Vector3f inRoom) {
        Vector3f v = new Vector3f(inRoom).rotateY(roomTurn());
        return position().add(v.x, v.y, v.z);
    }

    public Vector3f toRoom(Vec3 inWorld) {
        Vec3 d = inWorld.subtract(position());
        return new Vector3f((float) d.x, (float) d.y, (float) d.z).rotateY(-roomTurn());
    }

    /** The room's ants' ways at this moment. */
    public CurtainMotion motion() {
        if (motion == null || motion.state != state || motion.space != space || motion.soil != soil && !space.own()) {
            boolean under = motion != null && !motion.settled(level().getGameTime());
            motion = new CurtainMotion(CurtainPlan.current(), state, motion, space, soil, under);
        }
        return motion;
    }

    /** A nest's soil at the last look, its blocks (the cubes left of each) then, and when that was. */
    @org.jetbrains.annotations.Nullable
    private CurtainSoil soil;
    private long[] blocks = {};
    private CurtainSpace lookedIn;
    private long lookedAt;
    /** While somebody digs the ants' ways are found anew this often at most (ticks, a pick). */
    private static final int LOOKS = 60;

    /**
     * Looks at the soil round a nest's room, so that its ants go over what is there. Cheap when nothing was dug. For the server's
     * real ants and in every player's game; not in a fright, when all are on their ways.
     */
    public void lookAtSoil() {
        long time = level().getGameTime();
        if (space.own() || soil != null && (state.dropping() || Math.abs(time - lookedAt) < LOOKS)) {
            return;
        }
        long[] now = new long[CurtainSoil.WIDE * CurtainSoil.HIGH * CurtainSoil.DEEP];
        BlockPos[] at = new BlockPos[now.length];
        for (int i = 0; i < now.length; i++) {
            at[i] = BlockPos.containing(toWorld(new Vector3f(CurtainSoil.X0 + i % CurtainSoil.WIDE + 0.5F,
                    CurtainSoil.Y0 + i / CurtainSoil.WIDE / CurtainSoil.DEEP + 0.5F, CurtainSoil.Z0 + i / CurtainSoil.WIDE % CurtainSoil.DEEP + 0.5F)));
            if (!LandReady.at(level(), at[i])) {
                return;
            }
            now[i] = com.antcolonies.cubes.CutSoils.remaining(level(), at[i]);
        }
        if (soil != null && space.equals(lookedIn) && java.util.Arrays.equals(now, blocks)) {
            return;
        }
        blocks = now;
        lookedIn = space;
        lookedAt = time;
        soil = new CurtainSoil(space, (x, y, z) -> {
            int i = ((Mth.floor(y - CurtainSoil.Y0) * CurtainSoil.DEEP) + Mth.floor(z - CurtainSoil.Z0)) * CurtainSoil.WIDE + Mth.floor(x - CurtainSoil.X0);
            if (now[i] == 0 || now[i] == -1L) {
                return now[i] != 0;
            }
            Vec3 in = toWorld(new Vector3f(x, y, z)).subtract(Vec3.atLowerCornerOf(at[i]));
            return (now[i] >>> com.antcolonies.cubes.CubeMask.index(Mth.floor(in.x * 4), Mth.floor(in.y * 4), Mth.floor(in.z * 4)) & 1) != 0;
        });
    }

    // ---------------------------------------------------------------- living

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (colony != null && tickCount % 100 == 50 && com.antcolonies.colony.ColonyManager.get(server).getColony(colony) == null) {
            discard();
            return;
        }
        if (tickCount % 5 == 1) {
            watchRoom(server);
        }
        long time = level().getGameTime();
        if (state.dropping() && time - state.dropAt() > CurtainMotion.DROP_OVER * 20.0F) {
            int home = state.to();
            publish(new CurtainState(home, home, time, CurtainState.NEVER, new Vector3f(), state.missing(), 0, CurtainState.whole(), time));
            change();
        } else if (nextSpace != null && motion().settled(time)) {
            newSpace();
        } else if (tickCount % 10 == 2 && wanted() != state.to() && motion().settled(time)) {
            change();
        }
        keepReal(server);
    }

    /** The roof's blocks (12) and the window's (4 wide, 2 high): any of them broken is a fright. */
    private void watchRoom(ServerLevel server) {
        long time = level().getGameTime();
        if (state.dropping() && time - state.dropAt() > CurtainMotion.CALM * 20.0F) {
            return;                             // the first are home again: what breaks now is noticed when all are
        }
        int now = 0;
        BlockPos first = null;
        for (int i = 0; i < 20; i++) {
            BlockPos pos = watched(i);
            if (!LandReady.at(server, pos)) {
                return;
            }
            if (!server.getBlockState(pos).getCollisionShape(server, pos).isEmpty()) {
                now |= 1 << i;
            } else if (stood != -1 && (stood >> i & 1) != 0 && first == null) {
                first = pos;
            }
        }
        int roof = (1 << 12) - 1, missing = ~now & roof;
        boolean broken = first != null;
        stood = now;
        if (state.dropping()) {
            missing |= state.missing();         // mended during a fright: they come back to it after it
            if (missing != state.missing()) {
                publish(new CurtainState(state.from(), state.to(), state.changeAt(), state.dropAt(), state.dropPoint(), missing, state.before(), state.mendedAt(),
                        state.passingFrom(), state.wasFrom(), state.wasAt()));
            }
            return;
        }
        if ((state.missing() & ~missing) != 0) {
            long[] mended = state.mendedAt().clone();
            for (int i = 0; i < mended.length; i++) {
                if (((state.missing() & ~missing) >> i & 1) != 0) {
                    mended[i] = time;
                }
            }
            publish(new CurtainState(state.from(), state.to(), state.changeAt(), CurtainState.NEVER, new Vector3f(), state.missing() & missing, 0, mended,
                    state.passingFrom(), state.wasFrom(), state.wasAt()));
        }
        if (broken) {
            frighten(Vec3.atCenterOf(first), missing);
        } else if (missing != state.missing()) {
            publish(new CurtainState(state.from(), state.to(), state.changeAt(), CurtainState.NEVER, new Vector3f(), missing, 0, state.mendedAt(), state.passingFrom(),
                    state.wasFrom(), state.wasAt()));
        }
    }

    private BlockPos watched(int i) {
        Vector3f at = i < 12
                ? new Vector3f(i % CurtainState.COLUMNS + 0.5F - CurtainState.COLUMNS / 2.0F, CurtainPlan.ROOF + 0.5F, i / CurtainState.COLUMNS + 0.5F - CurtainState.ROWS / 2.0F)
                : new Vector3f((i - 12) % 4 - 1.5F, (i - 12) / 4 + 0.5F, CurtainPlan.HALF_DEPTH + 0.5F);
        return BlockPos.containing(toWorld(at));
    }

    /** The real ants: one in each of their places, put where the plan has her now. */
    private void keepReal(ServerLevel server) {
        if (real == 0 && held.isEmpty()) {
            return;
        }
        if (soil == null || tickCount % 10 == 4) {
            lookAtSoil();
        }
        CurtainPlan plan = CurtainPlan.current();
        CurtainMotion ways = motion();
        CurtainMotion.Spot spot = new CurtainMotion.Spot();
        double now = level().getGameTime();
        held.entrySet().removeIf(e -> {
            DriverAntEntity ant = e.getValue();
            if (!ant.isRemoved() && ant.curtain() == getId() && realSlots.get(e.getKey()) && !gone.get(e.getKey())) {
                return false;
            }
            if (!ant.isRemoved() && ant.curtain() == getId()) {
                ant.discard();                  // fewer real ones wanted
            }
            return true;
        });
        int made = 0;
        for (int k = realSlots.nextSetBit(0); k >= 0; k = realSlots.nextSetBit(k + 1)) {
            if (gone.get(k)) {
                continue;
            }
            Slot slot = plan.slots.get(k);
            ways.place(k, now, spot);
            DriverAntEntity ant = held.get(k);
            if (spot.gait == CurtainMotion.Gait.GONE) {
                if (ant != null) {
                    ant.discard();
                    held.remove(k);
                }
                continue;
            }
            Vector3f back = spot.turn.transform(new Vector3f(0, slot.size().middle, 0));
            Vec3 at = toWorld(back.add(spot.at));
            if (ant == null) {
                if (made++ >= A_TICK || !server.isPositionEntityTicking(BlockPos.containing(at))) {
                    continue;
                }
                ant = type(slot).create(server);
                if (ant == null) {
                    continue;
                }
                ant.hangIn(this, k);
                ant.setPos(at.x, at.y - ant.getBbHeight() / 2.0, at.z);
                server.addFreshEntity(ant);
                held.put(k, ant);
                continue;
            }
            double y = at.y - ant.getBbHeight() / 2.0;
            if (spot.gait != CurtainMotion.Gait.HANG || ant.distanceToSqr(at.x, y, at.z) > 1.0E-6) {
                ant.setPos(at.x, y, at.z);
            }
        }
    }

    private static EntityType<DriverAntEntity> type(Slot slot) {
        return switch (slot.size()) {
            case SMALL -> SavannaEntities.DRIVER_ANT_SMALL.get();
            case MEDIUM -> SavannaEntities.DRIVER_ANT_MEDIUM.get();
            case SOLDIER -> SavannaEntities.DRIVER_ANT_SOLDIER.get();
            case GRUB -> throw new IllegalStateException("a grub is only drawn");    // CurtainPlan.real leaves them out
        };
    }

    /** A real ant has let go for good: her place stays empty. */
    public void lost(int slot) {
        held.remove(slot);
        gone.set(slot);
        publish(state);
    }

    @Override
    public void remove(RemovalReason reason) {      // (not called when its land is unloaded: see DriverAntEntity.tick)
        if (!level().isClientSide) {
            held.values().forEach(ant -> {
                if (!ant.isRemoved() && ant.curtain() == getId()) {
                    ant.discard();
                }
            });
            held.clear();
        }
        super.remove(reason);
    }

    // ---------------------------------------------------------------- told to the players' games, and saved

    private void publish(CurtainState next) {
        state = next;
        stateId++;
        realSlots = CurtainPlan.current().real(ants, real);
        if (!level().isClientSide) {
            entityData.set(DATA_STATE, write(), true);
        }
    }

    private CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Ants", ants);
        tag.putInt("Real", real);
        tag.putBoolean("Night", night);
        tag.putInt("StateId", stateId);
        tag.putInt("From", state.from());
        tag.putInt("To", state.to());
        tag.putLong("ChangeAt", state.changeAt());
        if (state.dropping()) {
            tag.putLong("DropAt", state.dropAt());
            tag.putFloat("DropX", state.dropPoint().x);
            tag.putFloat("DropY", state.dropPoint().y);
            tag.putFloat("DropZ", state.dropPoint().z);
        }
        tag.putInt("Missing", state.missing());
        tag.putInt("Before", state.before());
        tag.putLong("PassingFrom", state.passingFrom());
        tag.putInt("WasFrom", state.wasFrom());
        tag.putLong("WasAt", state.wasAt());
        tag.putLongArray("MendedAt", state.mendedAt());
        tag.putLongArray("Gone", gone.toLongArray());
        if (!space.own()) {
            CompoundTag room = new CompoundTag();
            room.putFloat("Left", space.left());
            room.putFloat("Right", space.right());
            room.putFloat("Back", space.back());
            room.putFloat("Front", space.front());
            room.putBoolean("LeftHole", space.leftHole());
            room.putBoolean("RightHole", space.rightHole());
            tag.put("Room", room);
        }
        return tag;
    }

    private void read(CompoundTag tag) {
        int most = CurtainPlan.current().slots.size();
        ants = Mth.clamp(tag.getInt("Ants"), 0, MOST);
        real = Mth.clamp(tag.getInt("Real"), 0, Math.min(MOST_REAL, ants));
        night = tag.getBoolean("Night");
        stateId = tag.getInt("StateId");
        long[] mended = tag.getLongArray("MendedAt");
        state = new CurtainState(Mth.clamp(tag.getInt("From"), 0, MOST), Mth.clamp(tag.getInt("To"), 0, MOST), tag.getLong("ChangeAt"),
                tag.contains("DropAt") ? tag.getLong("DropAt") : CurtainState.NEVER,
                new Vector3f(tag.getFloat("DropX"), tag.getFloat("DropY"), tag.getFloat("DropZ")), tag.getInt("Missing"), tag.getInt("Before"),
                mended.length == CurtainState.COLUMNS * CurtainState.ROWS ? mended : CurtainState.whole(), tag.contains("PassingFrom") ? tag.getLong("PassingFrom") : CurtainState.NEVER,
                Mth.clamp(tag.getInt("WasFrom"), 0, MOST), tag.contains("WasAt") ? tag.getLong("WasAt") : CurtainState.NEVER);
        gone = BitSet.valueOf(tag.getLongArray("Gone"));
        CompoundTag room = tag.getCompound("Room");
        CurtainSpace told = room.isEmpty() ? CurtainSpace.USUAL : new CurtainSpace(room.getFloat("Left"), room.getFloat("Right"), room.getFloat("Back"), room.getFloat("Front"),
                room.getBoolean("LeftHole"), room.getBoolean("RightHole"), false);
        space = told.equals(space) ? space : told;
        realSlots = most == 0 ? new BitSet() : CurtainPlan.current().real(ants, real);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STATE.equals(key) && level().isClientSide && entityData.get(DATA_STATE).contains("Ants")) {
            read(entityData.get(DATA_STATE));
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level().isClientSide) {
            clientJoined.accept(this);
        } else {
            publish(state);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (level().isClientSide) {
            clientLeft.accept(this);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Curtain")) {
            read(tag.getCompound("Curtain"));
            stood = tag.contains("Stood") ? tag.getInt("Stood") : -1;
        }
        colony = tag.hasUUID("Colony") ? tag.getUUID("Colony") : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Curtain", write());
        if (colony != null) {
            tag.putUUID("Colony", colony);
        }
        tag.putInt("Stood", stood);
    }

    // ---------------------------------------------------------------- nothing touches the mass itself

    @Override
    public boolean hurt(DamageSource source, float amount) {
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
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }
}
