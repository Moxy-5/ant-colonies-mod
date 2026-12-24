package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.savanna.entity.DriverAnt;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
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
 * Loose soil to look at, or a crumb of food. It is never saved, bumps into nothing and does nothing; whoever put it there says
 * what of it there is. A crumb is a small mound of a size. A digger's soil lies about in little blocks, each at a place of its own
 * ({@link LyingSoil}), and it shows her work too: the very soil that leaves the block she digs at, bit by bit, till it lies there
 * ({@link SwipeBits}). Each player's game works out the ways from a few short messages.
 */
public final class SoilPile extends Entity {
    private static final EntityDataAccessor<BlockState> DATA_LOOK = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> DATA_BITE = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> DATA_BREAK = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
    /** Who scoops of it just now, and how full her arms are. (Before the places: what is gone from there then is hers.) */
    private static final EntityDataAccessor<CompoundTag> DATA_SCOOP = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
    /** The places where a digger's soil lies. */
    private static final EntityDataAccessor<CompoundTag> DATA_LIES = SynchedEntityData.defineId(SoilPile.class, EntityDataSerializers.COMPOUND_TAG);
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
    /** The next swipe, told of while the last soil of this one is still on its way. */
    @Nullable
    private SwipeBits next;
    private int[] lies = {};
    private BlockPos liesFrom = BlockPos.ZERO;
    /** All its soil is in there; null: none lies about. */
    @Nullable
    private AABB seenIn;
    /** What it looks like; kept by who draws it. */
    @Nullable
    Object drawn;
    private float shownSize, shownSizeO;
    /** Little blocks on their way into somebody's arms, and what each has there, by her number. */
    final List<Scooped> scooped = new ArrayList<>();
    final Map<Integer, Armful> arms = new HashMap<>();
    private long scoopedAt;

    /** One little block she draws to her: the place it lay at, and when it sets off (this heap's ticks). */
    record Scooped(int place, Vec3 from, float starts, int ant) {
        /** So long it is on its way (ticks). */
        static final float TAKES = 6;
    }

    /** How full her arms are, 0 to 1: as told, and as shown (this tick and the last). */
    static final class Armful {
        float told, shown, shownO;
    }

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

    /** So its soil lies now. */
    void lies(LyingSoil soil) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("From", soil.base().asLong());
        tag.putIntArray("At", soil.all());
        entityData.set(DATA_LIES, tag);
        untouched = 0;
    }

    /** She draws some of it to her: what is gone with the next {@link #lies}. {@code share}: how full her arms are then, 0 to 1. */
    void scoops(DriverAnt ant, float share) {
        long now = level().getGameTime();
        CompoundTag was = entityData.get(DATA_SCOOP), tag = new CompoundTag();
        ListTag all = was.getLong("At") == now ? was.getList("Who", Tag.TAG_COMPOUND).copy() : new ListTag(); // (two at the same moment)
        CompoundTag hers = new CompoundTag();
        hers.putInt("Ant", ant.getId());
        hers.putFloat("Share", share);
        all.add(hers);
        tag.put("Who", all);
        tag.putLong("At", now);
        entityData.set(DATA_SCOOP, tag);
        untouched = 0;
    }

    /** Somebody still knows of it. */
    void stays() {
        untouched = 0;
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
        tag.putFloat("Back", when.back());
        tag.putDouble("X", stand.x);
        tag.putDouble("Y", floor);
        tag.putDouble("Z", stand.z);
        tag.putFloat("Yaw", yaw);
        tag.putBoolean("Down", down);
        entityData.set(DATA_BITE, tag);
        untouched = 0;
        swipe = 0;
    }

    /**
     * The cubes have left their blocks this very moment ({@code gone}: those that really did): their bits stand there now.
     * {@code to}: the places where they are going to lie, of those last told by {@link #lies}.
     */
    void breaks(List<DriverPlan.Part> gone, LyingSoil soil, int[] to) {
        tell(gone, soil, to, false);
        swipe = bite;
        atWork = brokeAt = tickCount;
    }

    /** These have gone too, and come down at once. */
    void comesDown(List<DriverPlan.Part> gone, LyingSoil soil, int[] to) {
        if (!gone.isEmpty()) {
            tell(gone, soil, to, true);
        }
    }

    private void tell(List<DriverPlan.Part> gone, LyingSoil soil, int[] to, boolean atOnce) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("N", ++message);
        tag.putInt("Bite", bite);
        tag.put("Cubes", parts(gone));
        tag.putLong("From", soil.base().asLong());
        tag.putIntArray("To", to);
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
        if (DATA_LIES.equals(key)) {
            CompoundTag tag = entityData.get(DATA_LIES);
            BlockPos from = BlockPos.of(tag.getLong("From"));
            int[] now = tag.getIntArray("At");
            if (from.equals(liesFrom)) {
                scooped(now);
            }
            liesFrom = from;
            lies = now;
            seenIn = AABB.ofSize(position(), 1, 1, 1);
            for (int at : lies) {
                Vec3 there = LyingSoil.middle(liesFrom, at);
                seenIn = seenIn.minmax(new AABB(there, there));
            }
            if (bits != null) {
                bits.lies(lies, clock());
            }
        } else if (DATA_BITE.equals(key)) {
            CompoundTag tag = entityData.get(DATA_BITE);
            // (a new heap comes with its first swipe; a player who comes near when the cubes have gone already sees the next one)
            long since = tickCount == 0 ? Math.max(0, level().getGameTime() - tag.getLong("Since")) : 0;
            float[] loosens = floats(tag.getList("Loosens", Tag.TAG_FLOAT)), sweeps = floats(tag.getList("Sweeps", Tag.TAG_FLOAT));
            List<BlockPos> blocks = Arrays.stream(tag.getLongArray("Blocks")).mapToObj(BlockPos::of).toList();
            SwipeBits told = loosens.length == 0 || sweeps.length == 0 || since > tag.getInt("Swap") - 4 && since > 1 ? null : new SwipeBits(level(), parts(tag.getList("Cubes", Tag.TAG_COMPOUND)), parts(tag.getList("Along", Tag.TAG_COMPOUND)), blocks,
                    new DriverSwipe(tag.getInt("Swap"), tag.getInt("Gives"), loosens, sweeps, tag.getFloat("Back")), tickCount - since, new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")), tag.getDouble("Y"),
                    tag.getFloat("Yaw"), tag.getBoolean("Down"), tag.getInt("N"), tag.getInt("N") * 31L + getId());
            if (bits != null && bits.told() && !bits.isOver(clock())) {
                next = told;
            } else {
                bits = told;
                next = null;
            }
        } else if (DATA_BREAK.equals(key) && isOf(entityData.get(DATA_BREAK).getInt("Bite"))) {
            CompoundTag tag = entityData.get(DATA_BREAK);
            List<DriverPlan.Part> gone = parts(tag.getList("Cubes", Tag.TAG_COMPOUND));
            BlockPos from = BlockPos.of(tag.getLong("From"));
            if (tag.getBoolean("AtOnce")) {
                bits.comesDown(level(), gone, from, tag.getIntArray("To"), clock());
            } else {
                bits.went(level(), gone, from, tag.getIntArray("To"), tickCount);
            }
        } else if (DATA_STOPPED.equals(key) && isOf(entityData.get(DATA_STOPPED))) {
            bits.crumbles(level(), clock());
        }
    }

    /** What lay there and is gone now goes to whoever scoops just now, the nearest first. */
    private void scooped(int[] now) {
        CompoundTag tag = entityData.get(DATA_SCOOP);
        if (tag.getLong("At") == scoopedAt || tickCount < 2) {
            scoopedAt = tag.getLong("At");          // (told already; or a player who has just come near)
            return;
        }
        scoopedAt = tag.getLong("At");
        List<DriverAnt> who = new ArrayList<>();
        for (Tag t : tag.getList("Who", Tag.TAG_COMPOUND)) {
            if (level().getEntity(((CompoundTag) t).getInt("Ant")) instanceof DriverAnt ant) {
                who.add(ant);
                arms.computeIfAbsent(ant.getId(), id -> new Armful()).told = ((CompoundTag) t).getFloat("Share");
            }
        }
        IntOpenHashSet left = new IntOpenHashSet(now);
        for (int place : lies) {
            // (one that only sank a little is still there, lower down)
            if (left.contains(place) || who.isEmpty()) {
                continue;
            }
            Vec3 at = LyingSoil.middle(liesFrom, place);
            DriverAnt hers = who.stream().min(Comparator.comparingDouble(a -> a.distanceToSqr(at))).orElseThrow();
            float far = (float) Math.hypot(at.x - hers.getX(), at.z - hers.getZ());
            scooped.add(new Scooped(place, at, tickCount + Math.min(3, far * 8) + random.nextFloat(), hers.getId()));
        }
    }

    /** Between her front feet, on the ground, where she hugs it together. */
    static Vec3 mouth(DriverAnt ant, float part) {
        double mouth = ant instanceof DriverAntEntity worker ? DriverScoop.mouth(worker.build()) : 0;
        return ant.getPosition(part).add(Vec3.directionFromRotation(0, Mth.rotLerp(part, ant.yBodyRotO, ant.yBodyRot)).scale(mouth));
    }

    /** Whether the swipe shown is that one; its turn has come now, if it still waits. */
    private boolean isOf(int bite) {
        if (next != null && next.number == bite) {
            bits = next;
            next = null;
        }
        return bits != null && bits.number == bite;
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

    /** Where its little blocks lie, counted from {@link #liesFrom}. Some may still be on their way there. */
    int[] lies() {
        return lies;
    }

    BlockPos liesFrom() {
        return liesFrom;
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
            scooped.removeIf(one -> tickCount > one.starts + Scooped.TAKES);
            // (once it is in her jaws she draws it herself; called away, it lies where it lay)
            arms.entrySet().removeIf(e -> !(level().getEntity(e.getKey()) instanceof DriverAnt ant) || !ant.acts().equals("load") && !ant.acts().equals("pick_up") || ant.getCarriedBlock() != null);
            for (Armful arm : arms.values()) {
                arm.shownO = arm.shown;
                arm.shown += Mth.clamp(arm.told - arm.shown, -0.1F, arm.told > 0.99F ? 0.12F : 0.05F);
            }
            if (bits != null) {
                bits.tick(level(), clock());
                bits = bits.isOver(clock()) ? null : bits;
            }
            if (next != null && (bits == null || next.waits(tickCount + 1))) {
                bits = next;
                next = null;
            }
            float to = entityData.get(DATA_SIZE);
            shownSize = tickCount <= 1 ? to : shownSize + Mth.clamp(to - shownSize, -0.12F, 0.02F);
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
        builder.define(DATA_SCOOP, new CompoundTag());
        builder.define(DATA_LIES, new CompoundTag());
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
        return (seenIn == null ? getBoundingBox() : seenIn.minmax(getBoundingBox())).inflate(1.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 48.0 * 48.0;
    }
}
