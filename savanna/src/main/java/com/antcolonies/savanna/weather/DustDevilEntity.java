package com.antcolonies.savanna.weather;

import com.antcolonies.colony.LandReady;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.antcolonies.block.SoilRampBlock;
import com.antcolonies.savanna.block.stone.BoulderBlock;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.TreeBlocks;
import com.antcolonies.savanna.worldgen.DrylandsWind;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A dust devil of the drylands ({@code docs/plans/drylands-wind.md}, part 4; the motion of Neon's approved page). Here is only what the server knows of one: where
 * it is, when it was born and when it is gone, how big it is, and what its wind ({@link DevilWind}) does to things. What is seen and heard of it, and the tug on a player,
 * are each player's own computer's ({@code client/dust/DustDevils}).
 *
 * <p>It goes roughly with the wind over open bare ground, round rocks and trees, and dies down early where no bare ground is left before it or the rain comes. It lifts and flings tumbleweeds,
 * whirls up dropped items and turns arrows in their flight. <b>It never moves an ant, a termite or an animal</b>: their legs are planned step by step. Nothing under a roof feels it. It is
 * no living thing, nothing can hit it, and it is never saved with the world. {@link DrylandsWeather} sends them.
 */
public class DustDevilEntity extends Entity {
    /** The shortest and the longest one lives, in ticks. */
    static final int SHORTEST = 320, LONGEST = 480;
    /** Off the bare ground for this long it dies down (ticks). */
    private static final int OFF = 30;
    private static final double DT = 0.05;
    /** A tumbleweed held this long this near its middle is flung out (seconds, blocks). */
    private static final double FLINGS = 0.72, FLINGS_WITHIN = 2.3;
    /** A dropped item is whirled round for so long, then thrown out and left alone for so long (ticks). */
    private static final int WHIRLS = 45, LEFT_ALONE = 60;

    /** Told of each one a player's computer has, every tick ({@code client/dust/DustDevils}). */
    public static Consumer<DustDevilEntity> onScreen = devil -> {
    };

    private static final EntityDataAccessor<Long> DATA_BORN = SynchedEntityData.defineId(DustDevilEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_ENDS = SynchedEntityData.defineId(DustDevilEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(DustDevilEntity.class, EntityDataSerializers.FLOAT);

    // the server's own
    private double aim = Double.NaN, vx, vz, wantX, wantZ, veer;
    private int offGround, side = 1, lives;
    private boolean onPan;
    /** How long each thing has been in it: a tumbleweed's seconds, an item's ticks. */
    private final Map<Integer, Double> caught = new HashMap<>();

    public DustDevilEntity(EntityType<? extends DustDevilEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BORN, 0L);
        builder.define(DATA_ENDS, 0L);
        builder.define(DATA_SIZE, 1.0F);
    }

    /** For {@code /summon antcolonies:dust_devil ~ ~ ~ {size:1.2f,ticks:480,age:80,way:90f}} (a film's): its size, how long it lives, how old it is, and the way it goes, as a player's facing; none is ever saved. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        begin(tag.contains("size") ? tag.getFloat("size") : anySize(), tag.contains("ticks") ? tag.getInt("ticks") : anyLife(), tag.contains("way") ? Math.toRadians(tag.getFloat("way") + 90) : Double.NaN);
        entityData.set(DATA_BORN, level().getGameTime() - tag.getInt("age"));
        entityData.set(DATA_ENDS, born() + lives);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("size", size());
    }

    float anySize() {
        return (float) Mth.lerp(random.nextDouble(), DevilWind.SMALLEST, DevilWind.BIGGEST);
    }

    int anyLife() {
        return SHORTEST + random.nextInt(LONGEST - SHORTEST + 1);
    }

    /** A new one's size, its life in ticks, and the way it goes (radians, 0 east, a quarter round south; not a number: the wind's). */
    void begin(float size, int ticks, double way) {
        entityData.set(DATA_SIZE, size);
        lives = ticks;
        aim = way;
        veer = random.nextDouble() * 2 - 1;
        side = random.nextBoolean() ? 1 : -1;
    }

    public float size() {
        return entityData.get(DATA_SIZE);
    }

    /** The world's time it was born at; 0 before its first tick. */
    public long born() {
        return entityData.get(DATA_BORN);
    }

    /** How long it has been there, in ticks. */
    public long age() {
        return born() == 0 ? 0 : level().getGameTime() - born();
    }

    /** How long it lives in all, in ticks. */
    public long life() {
        return entityData.get(DATA_ENDS) - born();
    }

    /** Whether it is all gone. */
    public boolean over() {
        return born() != 0 && age() >= life();
    }

    /** How strong its wind is now. */
    public double strength() {
        return DevilWind.strength(age() * DT, life() * DT, size());
    }

    /** It begins to die down, unless it is about to anyway. */
    public void dieDown() {
        long ends = level().getGameTime() + Math.round(DevilWind.DIES / DT);
        if (ends < entityData.get(DATA_ENDS)) {
            entityData.set(DATA_ENDS, ends);
        }
    }

    // ---------------------------------------------------------------- a tick

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (lerpSteps > 0) {
                lerpPositionAndRotationStep(lerpSteps--, lerpX, lerpY, lerpZ, getYRot(), getXRot());
            }
            onScreen.accept(this);
            return;
        }
        if (born() == 0) {
            entityData.set(DATA_BORN, level().getGameTime());
            entityData.set(DATA_ENDS, born() + (lives > 0 ? lives : anyLife()));
        }
        if (over()) {
            discard();
            return;
        }
        if (level().getRainLevel(1) > 0.2F) {
            dieDown();
        }
        go();
        double strength = strength();
        if (strength > 0.1) {
            blow(strength);
        }
    }

    // ---------------------------------------------------------------- its way

    /** The ground of a block column, under the open sky. */
    private record Ground(double top, boolean bare, boolean free) {
    }

    private Ground ground(double x, double z) {
        BlockPos at = BlockPos.containing(x, getY(), z);
        if (!LandReady.at(level(), at)) {
            return new Ground(getY(), false, false);
        }
        BlockPos top = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, at);
        BlockState state = level().getBlockState(top.below());
        boolean stands = state.getBlock() instanceof BoulderBlock || state.is(TreeBlocks.TREE_WOOD) || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || !state.getFluidState().isEmpty();
        return new Ground(top.getY(), GroundBlocks.onFlats(state) || GroundBlocks.driedPan(state) || state.getBlock() instanceof SoilRampBlock, !stands);
    }

    private void go() {
        if (Double.isNaN(aim)) {
            long time = level().getGameTime();
            aim = Math.atan2(DrylandsWind.z(time), DrylandsWind.x(time));
        }
        double age = age() * DT;
        if (tickCount % 4 == 1) {
            // it wanders a little to either side of its way, later on more than at first
            double way = aim + 0.5 * veer * DevilWind.smooth(5, 12, age) * Math.sin(age * 0.45 + veer);
            onPan |= ground(getX(), getZ()).bare;
            Double open = clear(way);
            if (open == null) {
                dieDown();
            }
            double speed = open == null ? 0.4 : DevilWind.speed(age), to = open == null ? way : open;
            wantX = Math.cos(to) * speed;
            wantZ = Math.sin(to) * speed;
        }
        vx += (wantX - vx) * DT * 1.6;
        vz += (wantZ - vz) * DT * 1.6;
        Ground here = ground(getX() + vx * DT, getZ() + vz * DT);
        double top = here.free && Math.abs(here.top - getY()) < 6 ? here.top : getY();
        setPos(getX() + vx * DT, getY() + (top - getY()) * 0.3, getZ() + vz * DT);
        offGround = here.bare ? 0 : offGround + 1;
        if (onPan && offGround > OFF) {
            dieDown();
        }
    }

    /** The way nearest to this one that is open for the next six blocks: level enough, nothing standing there, and bare if it began on bare ground; null if there is none. */
    private Double clear(double way) {
        for (int n = 0; n <= 12; n++) { // (the way itself, then further and further to both sides, the side it last turned to first)
            int turn = (n + 1) / 2 * (n % 2 == 1 ? side : -side);
            if (open(way + turn * 0.4)) {
                side = turn == 0 ? side : Integer.signum(turn);
                return way + turn * 0.4;
            }
        }
        return null;
    }

    private boolean open(double way) {
        double last = ground(getX(), getZ()).top;
        for (double far = 1.5; far <= 6; far += 1.5) {
            Ground g = ground(getX() + Math.cos(way) * far, getZ() + Math.sin(way) * far);
            if (!g.free || onPan && !g.bare || Math.abs(g.top - last) > 1.3) {
                return false;
            }
            last = g.top;
        }
        return true;
    }

    // ---------------------------------------------------------------- what its wind does

    /** Only these things, and nothing alive but a player, whose own computer moves him: here his fall is forgiven. */
    private void blow(double strength) {
        double size = size(), tall = DevilWind.height(size);
        AABB all = new AABB(getX() - DevilWind.REACH, getY() - 1, getZ() - DevilWind.REACH, getX() + DevilWind.REACH, getY() + tall, getZ() + DevilWind.REACH);
        for (Entity e : level().getEntities(this, all)) {
            double dx = e.getX() - getX(), dz = e.getZ() - getZ(), dist = Math.hypot(dx, dz);
            if (dist >= DevilWind.REACH) {
                continue;
            }
            double ux = dist > 0.05 ? dx / dist : 1, uz = dist > 0.05 ? dz / dist : 0, close = 1 - dist / DevilWind.REACH;
            if (e instanceof Player player) {
                player.resetFallDistance();
            } else if (e instanceof TumbleweedEntity weed && outside(e)) {
                lift(weed, ux, uz, dist, close * strength);
            } else if (e instanceof ItemEntity item && dist < 2.4 * size && strength > 0.4 && outside(e)) {
                whirl(item, ux, uz, dist, size);
            } else if ((e instanceof AbstractArrow || e instanceof ThrowableProjectile) && e.position().distanceToSqr(e.xo, e.yo, e.zo) > 0.01) { // (in flight)
                double by = 0.12 * close * strength;
                push(e, e.getDeltaMovement().add(-uz * by, 0.4 * by, ux * by));
            }
        }
        if (tickCount % 100 == 0) {
            caught.keySet().removeIf(id -> level().getEntity(id) == null);
        }
    }

    /** Whether nothing solid is over a spot, glass counted too: only out there is its wind felt. */
    public static boolean outside(Level level, double x, double y, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) <= Mth.floor(y) + 1;
    }

    private boolean outside(Entity e) {
        return outside(level(), e.getX(), e.getY(), e.getZ());
    }

    private static void push(Entity e, Vec3 to) {
        e.setDeltaMovement(to);
        e.hasImpulse = true;
    }

    /** A tumbleweed goes round and up as on the page, and after three quarters of a second near the middle it is flung out. */
    private void lift(TumbleweedEntity weed, double ux, double uz, double dist, double pull) {
        double in = dist > 1.2 ? 6.5 : -4.0, held = caught.getOrDefault(weed.getId(), 0.0) + DT;
        double x = (-uz * 14.5 - ux * in) * pull * DT, z = (ux * 14.5 - uz * in) * pull * DT, y = 12.0 * pull * DT;
        if (held > FLINGS && dist < FLINGS_WITHIN) {
            held = -0.8;
            weed.whirled(x + ux * 5.0 - uz * 3.6, y, z + uz * 5.0 + ux * 3.6, 4.6);
        } else {
            weed.whirled(x, y, z, Double.NEGATIVE_INFINITY);
        }
        caught.put(weed.getId(), held);
    }

    /** A dropped item is carried round and up to about two blocks, then thrown out to lie where it falls. */
    private void whirl(ItemEntity item, double ux, double uz, double dist, double size) {
        double ticks = caught.merge(item.getId(), 1.0, Double::sum);
        if (ticks < 0) {
            return;
        }
        if (ticks >= WHIRLS) {
            caught.put(item.getId(), (double) -LEFT_ALONE);
            push(item, new Vec3(ux * 0.16 - uz * 0.1, 0.3, uz * 0.16 + ux * 0.1));
            return;
        }
        double high = item.getY() - getY(), out = (0.7 * size + 0.25 * Math.max(0, high) - dist) * 0.12, round = 0.23;
        Vec3 want = new Vec3(vx * DT + ux * out - uz * round, Mth.clamp((2.3 * size - high) * 0.09, -0.06, 0.14), vz * DT + uz * out + ux * round);
        push(item, item.getDeltaMovement().lerp(want, 0.35).add(0, 0.04, 0)); // (0.04: its weight)
    }

    // ---------------------------------------------------------------- what it is to the rest of the world

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpSteps = 3;
    }
}
