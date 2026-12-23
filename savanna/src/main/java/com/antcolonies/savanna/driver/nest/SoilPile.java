package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.antcolonies.savanna.registry.SavannaEntities;

import it.unimi.dsi.fastutil.longs.LongArrayList;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A loose heap to look at: soil behind a digger, or a crumb of food. It is never saved, bumps into nothing and does nothing;
 * whoever put it there says how big it is. The one behind a digger also shows her work: the very soil that leaves the block
 * she digs at, bit by bit, till it lies on this heap ({@link SwipeBits}). Each player's game works that out from a few short messages.
 */
public final class SoilPile extends Entity {
    private static final EntityDataAccessor<BlockState> DATA_LOOK = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> DATA_BITE = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> DATA_BREAK = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
    /** The number of the swipe she stopped in the middle of. */
    private static final EntityDataAccessor<Integer> DATA_STOPPED = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.INT);
    /** One nobody has spoken for in this long goes away by itself (ticks). */
    private static final int FORGOTTEN = 100;

    /** The server: when it goes, 0: when whoever put it there says so. */
    private int left;
    private int untouched;
    private int message, bite, brokeAt = -100;
    /** The bite whose cubes have gone and that is still going on, 0: none; and when she was last seen at it. */
    private int swipe, atWork;

    // --- what a player's game draws ---
    @Nullable
    private SwipeBits bits;
    private float shownSize, shownSizeO;
    @Nullable
    private Vec3 shownAt, shownAtO;

    public SoilPile(EntityType<? extends SoilPile> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Puts one down: {@code size} 0 to 1, {@code ticks} until it goes by itself, 0: when it is taken away. */
    public static SoilPile put(ServerLevel level, Vec3 at, BlockState look, float size, int ticks) {
        SoilPile pile = new SoilPile(SavannaEntities.SOIL_PILE.get(), level);
        pile.setPos(at.x, groundUnder(level, at), at.z);
        pile.entityData.set(DATA_LOOK, look);
        pile.setSize(size);
        pile.left = ticks;
        level.addFreshEntity(pile);
        return pile;
    }

    /** The height of the ground at a place, a little under or over it. */
    static double groundUnder(Level level, Vec3 at) {
        HitResult hit = level.clip(new ClipContext(at.add(0, 0.3, 0), at.add(0, -1.0, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : at.y;
    }

    public void setSize(float size) {
        entityData.set(DATA_SIZE, Mth.clamp(size, 0.0F, 1.0F));
        untouched = 0;
    }

    public BlockState look() {
        return entityData.get(DATA_LOOK);
    }

    void setLook(BlockState look) {
        entityData.set(DATA_LOOK, look);
    }

    /**
     * She begins a swipe: what she strikes at, what will lose its hold with it, and every block that may lose something, so
     * that its look can be taken before. Nothing is to be seen yet.
     */
    void bites(List<DriverPlan.Part> cubes, List<DriverPlan.Part> along, Iterable<BlockPos> blocks, DriverSwipe when, Vec3 stand, double floor, float yaw, boolean down) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("N", bite = ++message);
        tag.putLong("Since", level().getGameTime());
        tag.put("Cubes", parts(cubes));
        tag.put("Along", parts(along));
        LongArrayList all = new LongArrayList();
        blocks.forEach(b -> all.add(b.asLong()));
        tag.putLongArray("Blocks", all.toLongArray());
        tag.putInt("Swap", when.swap());
        tag.putInt("Gives", when.gives());
        tag.put("Loosens", floats(when.loosens()));
        tag.put("Sweeps", floats(when.sweeps()));
        tag.putDouble("X", stand.x);
        tag.putDouble("Y", floor);
        tag.putDouble("Z", stand.z);
        tag.putFloat("Yaw", yaw);
        tag.putBoolean("Down", down);
        entityData.set(DATA_BITE, tag);
        untouched = 0;
        swipe = 0;
    }

    /** The cubes have left their blocks this very moment ({@code gone}: those that really did): their bits stand there now. */
    void breaks(List<DriverPlan.Part> gone) {
        tell(gone, false);
        swipe = bite;
        atWork = brokeAt = tickCount;
    }

    /** These have gone too, and come down at once. */
    void comesDown(List<DriverPlan.Part> gone) {
        if (!gone.isEmpty()) {
            tell(gone, true);
        }
    }

    private void tell(List<DriverPlan.Part> gone, boolean atOnce) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("N", ++message);
        tag.putInt("Bite", bite);
        tag.put("Cubes", parts(gone));
        tag.putBoolean("AtOnce", atOnce);
        entityData.set(DATA_BREAK, tag);
        untouched = 0;
    }

    /** She is still at it (told every tick; if not, what is loose crumbles down). */
    void atWork() {
        atWork = tickCount;
    }

    /** The swipe has come to its end. */
    void done() {
        swipe = 0;
    }

    /** It is not needed any more: it goes, as soon as nothing is on its way to it. */
    void goes() {
        if (tickCount - brokeAt > 60) {
            discard();
        } else {
            setSize(0.0F);
            left = 60;
        }
    }

    private static ListTag parts(List<DriverPlan.Part> cubes) {
        ListTag list = new ListTag();
        for (DriverPlan.Part part : cubes) {
            CompoundTag t = new CompoundTag();
            t.putLong("At", part.block().asLong());
            t.putLong("Cubes", part.cubes());
            list.add(t);
        }
        return list;
    }

    private static List<DriverPlan.Part> parts(ListTag list) {
        List<DriverPlan.Part> cubes = new ArrayList<>();
        for (Tag t : list) {
            cubes.add(new DriverPlan.Part(BlockPos.of(((CompoundTag) t).getLong("At")), ((CompoundTag) t).getLong("Cubes")));
        }
        return cubes;
    }

    private static ListTag floats(float[] all) {
        ListTag list = new ListTag();
        for (float v : all) {
            list.add(FloatTag.valueOf(v));
        }
        return list;
    }

    private static float[] floats(ListTag list) {
        float[] all = new float[list.size()];
        for (int i = 0; i < all.length; i++) {
            all[i] = list.getFloat(i);
        }
        return all;
    }

    /** The server: crumbs fly onto it just now. */
    boolean throwsNow() {
        return tickCount - brokeAt < 30;
    }

    // ---------------------------------------------------------------- the players' side

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) {
            return;
        }
        if (DATA_BITE.equals(key)) {
            CompoundTag tag = entityData.get(DATA_BITE);
            // (a new heap comes with its first swipe; a player who comes near when the cubes have gone already sees the next one)
            long since = tickCount == 0 ? Math.max(0, level().getGameTime() - tag.getLong("Since")) : 0;
            float[] loosens = floats(tag.getList("Loosens", Tag.TAG_FLOAT)), sweeps = floats(tag.getList("Sweeps", Tag.TAG_FLOAT));
            List<BlockPos> blocks = Arrays.stream(tag.getLongArray("Blocks")).mapToObj(BlockPos::of).toList();
            bits = loosens.length == 0 || sweeps.length == 0 || since > tag.getInt("Swap") - 4 && since > 1 ? null : new SwipeBits(level(), parts(tag.getList("Cubes", Tag.TAG_COMPOUND)), parts(tag.getList("Along", Tag.TAG_COMPOUND)), blocks,
                    new DriverSwipe(tag.getInt("Swap"), tag.getInt("Gives"), loosens, sweeps), tickCount - since, new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")), tag.getDouble("Y"),
                    tag.getFloat("Yaw"), tag.getBoolean("Down"), position(), tag.getInt("N"), tag.getInt("N") * 31L + getId());
        } else if (DATA_BREAK.equals(key) && bits != null && entityData.get(DATA_BREAK).getInt("Bite") == bits.number) {
            CompoundTag tag = entityData.get(DATA_BREAK);
            List<DriverPlan.Part> gone = parts(tag.getList("Cubes", Tag.TAG_COMPOUND));
            if (tag.getBoolean("AtOnce")) {
                bits.comesDown(level(), gone, clock());
            } else {
                bits.went(gone, tickCount);
            }
        } else if (DATA_STOPPED.equals(key) && bits != null && entityData.get(DATA_STOPPED) == bits.number) {
            bits.crumbles(clock());
        }
    }

    /** The soil on its way from the block to this heap, null: none. {@code part}: as for drawing. */
    @Nullable
    public SwipeBits bits(float part) {
        if (bits != null) {
            bits.look(level(), clock() + part);
        }
        return bits;
    }

    /** The time on the swipe's own clock (ticks). */
    int clock() {
        return tickCount - (bits == null ? 0 : bits.late());
    }

    /** Where the heap itself is drawn. */
    public Vec3 drawnAt(float part) {
        return shownAt == null ? position() : shownAtO == null ? shownAt : shownAtO.lerp(shownAt, part);
    }

    /** How big it is drawn, 0 to 1: it grows and shrinks softly. */
    public float drawnSize(float part) {
        return Mth.lerp(part, shownSizeO, shownSize);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            shownSizeO = shownSize;
            if (bits != null) {
                bits.tick(level(), clock());
                bits = bits.isOver(clock()) ? null : bits;
            }
            // (it grows as the soil comes to lie on it, not before)
            float to = Math.max(0.0F, entityData.get(DATA_SIZE) - (bits == null ? 0.0F : bits.onItsWay(clock()) / DriverHome.PILE_FULL));
            shownSize = tickCount <= 1 ? to : shownSize + Mth.clamp(to - shownSize, -0.12F, 0.02F);
            shownAtO = shownAt;
            Vec3 off = shownAt == null ? Vec3.ZERO : position().subtract(shownAt);
            // (a small heap goes on with its digger: pushed, not set there)
            shownAt = shownAt == null || off.length() < 0.015 || off.length() > 1.0 ? position() : shownAt.add(off.scale(0.015 / off.length()));
        } else {
            if (swipe != 0 && tickCount - atWork > 2) { // (scared off, hurt, called away or dead)
                entityData.set(DATA_STOPPED, swipe);
                swipe = 0;
            }
            if (left > 0 ? --left == 0 : ++untouched > FORGOTTEN) {
                discard();
            }
        }
    }

    // ---------------------------------------------------------------- an entity that is hardly one

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LOOK, Blocks.DIRT.defaultBlockState());
        builder.define(DATA_SIZE, 0.0F);
        builder.define(DATA_BITE, new CompoundTag());
        builder.define(DATA_BREAK, new CompoundTag());
        builder.define(DATA_STOPPED, 0);
    }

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
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5, 2.0, 1.5);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 48.0 * 48.0;
    }
}
