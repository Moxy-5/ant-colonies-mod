package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.List;

import com.antcolonies.cubes.CubeMask;
import com.antcolonies.savanna.registry.SavannaEntities;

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
import net.minecraft.util.RandomSource;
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
 * whoever put it there says how big it is. The one behind a digger also shows her work: the cracks in the cubes she is at,
 * the lumps that fall when they break, and the crumbs her front legs throw back under her onto the heap
 * ({@code docs/plans/driver-ants-ten/swipe.md}). All of that is worked out by each player's game from two short messages.
 */
public final class SoilPile extends Entity {
    private static final EntityDataAccessor<BlockState> DATA_LOOK = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> DATA_CRACKS = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> DATA_BREAK = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
    /** One nobody has spoken for in this long goes away by itself (ticks). */
    private static final int FORGOTTEN = 100;

    /** Strokes of her front legs after the cubes broke, a throw of crumbs each, and the ticks between them ({@code swipe.md}). */
    private static final int THROWS = 6, THROWS_EVERY = 3;

    /** The server: when it goes, 0: when whoever put it there says so. */
    private int left;
    private int untouched;
    private int message, brokeAt = -100;

    // --- what a player's game draws ---
    /** A bit of soil on its way: from, to, how high its way bends, when it sets off and lands (this entity's ticks), how big (blocks), and until when it lies there. */
    public record Flying(Vec3 from, Vec3 to, double arch, float starts, float lands, float size, float spin, boolean falls, int tile, float gone) {
    }

    /** Cubes that are cracking: each cube's lowest corner, when it began and when it breaks. */
    public record Cracks(List<Vec3> cubes, BlockState soil, float starts, float ends) {
    }

    private final List<Flying> flying = new ArrayList<>();
    @Nullable
    private Cracks cracks;
    private float shownSize, shownSizeO;
    @Nullable
    private Vec3 shownAt, shownAtO;
    private BlockState thrown = Blocks.DIRT.defaultBlockState();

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

    /** Cracks begin to show in these cubes in {@code first} ticks and grow until they break in {@code in} ticks. */
    void cracks(List<DriverPlan.Part> cubes, int first, int in) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("N", ++message);
        tag.putInt("First", first);
        tag.putInt("In", in);
        tag.put("Cubes", corners(cubes));
        entityData.set(DATA_CRACKS, tag);
        untouched = 0;
    }

    /** They broke: lumps fall, and the crumbs are thrown back from under her. */
    void breaks(List<DriverPlan.Part> cubes, BlockState soil, Vec3 hit, Vec3 stand, double floor) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("N", ++message);
        tag.put("Cubes", corners(cubes));
        tag.put("Stand", floats(stand.x - getX(), stand.z - getZ(), floor - getY()));
        tag.putInt("Soil", net.minecraft.world.level.block.Block.getId(soil));
        entityData.set(DATA_BREAK, tag);
        brokeAt = tickCount;
        untouched = 0;
    }

    private ListTag corners(List<DriverPlan.Part> cubes) {
        ListTag list = new ListTag();
        for (DriverPlan.Part part : cubes) {
            for (long left = part.cubes(); left != 0; left &= left - 1) {
                int c = Long.numberOfTrailingZeros(left);
                BlockPos b = part.block();
                list.add(FloatTag.valueOf((float) (b.getX() + CubeMask.x(c) / 4.0 - getX())));
                list.add(FloatTag.valueOf((float) (b.getY() + CubeMask.y(c) / 4.0 - getY())));
                list.add(FloatTag.valueOf((float) (b.getZ() + CubeMask.z(c) / 4.0 - getZ())));
            }
        }
        return list;
    }

    private static ListTag floats(double... all) {
        ListTag list = new ListTag();
        for (double v : all) {
            list.add(FloatTag.valueOf((float) v));
        }
        return list;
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
        if (DATA_CRACKS.equals(key)) {
            CompoundTag tag = entityData.get(DATA_CRACKS);
            List<Vec3> cubes = read(tag);
            cracks = cubes.isEmpty() ? null : new Cracks(cubes, look(), tickCount + tag.getInt("First"), tickCount + tag.getInt("In"));
            scratches();
        } else if (DATA_BREAK.equals(key) && tickCount > 0) { // (not the last one, when a player only comes near)
            cracks = null;
            thrown = net.minecraft.world.level.block.Block.stateById(entityData.get(DATA_BREAK).getInt("Soil"));
            throwCrumbs(read(entityData.get(DATA_BREAK)), entityData.get(DATA_BREAK).getList("Stand", Tag.TAG_FLOAT));
        }
    }

    private List<Vec3> read(CompoundTag tag) {
        ListTag list = tag.getList("Cubes", Tag.TAG_FLOAT);
        List<Vec3> cubes = new ArrayList<>();
        for (int i = 0; i + 2 < list.size(); i += 3) {
            cubes.add(new Vec3(getX() + list.getFloat(i), getY() + list.getFloat(i + 1), getZ() + list.getFloat(i + 2)));
        }
        return cubes;
    }

    /**
     * The cubes fall as lumps, the lowest first, and lie on the ground before the wall until her front legs throw them low
     * under her belly onto the heap, smaller, with a handful of crumbs a stroke. No whole cube ever flies.
     */
    private void throwCrumbs(List<Vec3> cubes, ListTag stand) {
        if (cubes.isEmpty() || stand.size() < 3) {
            return;
        }
        RandomSource random = RandomSource.create(entityData.get(DATA_BREAK).getInt("N") * 31L + getId());
        Vec3 her = new Vec3(getX() + stand.getFloat(0), getY() + stand.getFloat(2), getZ() + stand.getFloat(1));
        Vec3 back = new Vec3(getX() - her.x, 0, getZ() - her.z).normalize(), across = new Vec3(-back.z, 0, back.x);
        double floor = her.y;
        Vec3 foot = her.subtract(back.scale(0.075));       // where her front feet meet the soil
        for (int n = 0; n < cubes.size(); n++) {
            Vec3 cube = cubes.get(n);
            double up = cube.y - floor;
            for (int i = 0; i < 9; i++) {
                Vec3 from = cube.add((i % 3 + 0.5) / 12.0, 0.05 + 0.17 * random.nextDouble(), (i / 3 + 0.5) / 12.0);
                float starts = tickCount + (float) Math.min(6.0, up * 5.0) + random.nextFloat() * 1.5F;
                double fall = Math.max(0.02, from.y - floor);
                float takes = (float) Math.sqrt(2.0 * fall / 0.045) + 0.5F;   // (a little slower than Minecraft's own falling, so the eye follows)
                Vec3 to = new Vec3(from.x + back.x * (0.03 + 0.10 * random.nextDouble() * Math.min(1, up + 0.3)) + across.x * (random.nextDouble() - 0.5) * 0.08, floor,
                        from.z + back.z * (0.03 + 0.10 * random.nextDouble() * Math.min(1, up + 0.3)) + across.z * (random.nextDouble() - 0.5) * 0.08);
                float size = 0.04F + 0.03F * random.nextFloat(), spin = random.nextFloat() * 50 - 25;
                int tile = random.nextInt(64);
                float swept = Math.max(starts + takes + 1.0F, tickCount + 3 + random.nextInt(THROWS) * THROWS_EVERY + random.nextFloat() * 1.6F);
                flying.add(new Flying(from, to, 0.0, starts, starts + takes, size, spin, true, tile, swept));
                flying.add(new Flying(to, onHeap(random), 0.02 + 0.03 * random.nextDouble(), swept, swept + 5.0F + 3.5F * random.nextFloat(), size * 0.62F, spin, false, tile, 0));
            }
        }
        int handful = Mth.clamp(3 + cubes.size(), 4, 8);
        for (int t = 0; t < THROWS; t++) {
            for (int i = 0; i < handful; i++) {
                double side = random.nextDouble() - 0.5;
                Vec3 from = foot.add(across.scale(side * 0.06)).add(0, 0.01 + 0.02 * random.nextDouble(), 0);
                float starts = tickCount + 2 + t * THROWS_EVERY + random.nextFloat() * 1.6F;
                flying.add(new Flying(from, onHeap(random), 0.035 + 0.035 * random.nextDouble(), starts, starts + 5.0F + 3.5F * random.nextFloat(),
                        0.014F + 0.020F * random.nextFloat(), random.nextFloat() * 80 - 40, false, random.nextInt(64), 0));
            }
        }
    }

    private Vec3 onHeap(RandomSource random) {
        double r = Math.sqrt(random.nextDouble()) * (0.05 + 0.03 * shownSize), a = random.nextDouble() * Math.PI * 2;
        return new Vec3(getX() + r * Math.cos(a), getY() + 0.03 * shownSize, getZ() + r * Math.sin(a));
    }

    /** While her front legs work at the wall little crumbs trickle down where she scratches. */
    private void scratches() {
        if (cracks == null) {
            return;
        }
        RandomSource random = RandomSource.create(entityData.get(DATA_CRACKS).getInt("N") * 17L + getId());
        Vec3 cube = cracks.cubes().get(0).add(0.125, 0, 0.125), ahead = new Vec3(cube.x - getX(), 0, cube.z - getZ()).normalize();
        Vec3 face = new Vec3(cube.x, getY(), cube.z).subtract(ahead.scale(0.16)), across = new Vec3(-ahead.z, 0, ahead.x);
        for (int i = 0; i < 12; i++) {
            Vec3 from = face.add(across.scale((random.nextDouble() - 0.5) * 0.16)).add(0, 0.05 + 0.08 * random.nextDouble(), 0);
            Vec3 to = new Vec3(from.x, getY(), from.z).subtract(ahead.scale(0.02 + 0.05 * random.nextDouble()));
            float starts = Mth.lerp(random.nextFloat(), cracks.starts(), cracks.ends()), takes = 3.0F + 1.5F * random.nextFloat();
            flying.add(new Flying(from, to, 0.0, starts, starts + takes, 0.010F + 0.012F * random.nextFloat(), random.nextFloat() * 80 - 40, true, random.nextInt(64), cracks.ends() + 4));
        }
    }

    public List<Flying> flying() {
        return flying;
    }

    @Nullable
    public Cracks cracks() {
        return cracks;
    }

    public BlockState thrown() {
        return thrown;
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
            float to = entityData.get(DATA_SIZE);
            shownSize = tickCount <= 1 ? to : shownSize + Mth.clamp(to - shownSize, -0.12F, 0.02F);
            flying.removeIf(f -> Math.max(f.lands() + 4, f.gone()) < tickCount);
            shownAtO = shownAt;
            Vec3 off = shownAt == null ? Vec3.ZERO : position().subtract(shownAt);
            // (a small heap goes on with its digger: pushed, not set there)
            shownAt = shownAt == null || off.length() < 0.015 || off.length() > 1.0 ? position() : shownAt.add(off.scale(0.015 / off.length()));
            if (cracks != null && cracks.ends() + 6 < tickCount) {
                cracks = null;                  // (she was called away)
            }
        } else if (left > 0 ? --left == 0 : ++untouched > FORGOTTEN) {
            discard();
        }
    }

    // ---------------------------------------------------------------- an entity that is hardly one

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LOOK, Blocks.DIRT.defaultBlockState());
        builder.define(DATA_SIZE, 0.0F);
        builder.define(DATA_CRACKS, new CompoundTag());
        builder.define(DATA_BREAK, new CompoundTag());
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
