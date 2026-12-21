package com.antcolonies.savanna.tree;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.TreePlacer;
import com.mojang.math.Transformation;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Step 5c, the fall (docs/DESIGN.md "Death and the fall", the user's picks "real topple" and "crush all"): a dead
 * acacia that has shed its limbs comes down in sight as a real tree does. It creaks and cracks for 2 seconds, then the
 * standing wood swings over on the hinge of its stump toward its heavier side, slowly at first and fast at the end (drawn
 * with block displays, the blocks themselves taken away), and crashes: the fallen hollow log is placed, with a boom,
 * dust and bark bits. Whatever it sweeps through is crushed: anything alive is hit hard (an insect dies, armour helps a
 * player), soft blocks in its way are smashed (they drop), and the ground and hard stone stay.
 * <p>
 * The displays carry a tag; any found when land loads (a stop in the middle of a fall) are thrown away, and the tree,
 * still marked toppling, is placed fallen at once.
 * <p>
 * A new acacia's limb block (the acacias remake's step 6: the stubs of its boughs on the shed snag, small cubes kept in
 * the block) is drawn as the boxes its cubes join into ({@code AcaciaLimbBlockEntity.shapeOf}, as its collision), each
 * a display of its bark's trunk block scaled to the box: the stubs' shape exactly, their bark pattern finer (a block's
 * whole picture on each box) for the 3 seconds of the fall.
 */
public final class TreeFall {
    /** The creak before it goes, and the swing over (ticks; my picks: 2 seconds, 3 seconds). */
    public static final int CREAK = 40, DROP = 60;
    /** How often the displays get a new pose (they glide between poses on the players' screens). */
    static final int KEY = 3;
    /** How hard the falling tree hits what is under it (my pick: 15 hearts before armour; an insect dies). */
    public static final float CRUSH = 30;
    /** At most this many displays draw one tree (the inside of the wood is never seen). */
    static final int MAX_DISPLAYS = 2500;
    /** The tag on the displays. */
    public static final String TAG = SavannaMod.MODID + "_tree_fall";
    /** The damage a falling tree does ({@code data/antcolonies/damage_type/falling_tree.json}). */
    public static final ResourceKey<DamageType> FALLING_TREE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "falling_tree"));

    private final ServerLevel level;
    private final Forest forest;
    private final Forest.Tree tree;
    private final TreePlacer.Placed from, to;
    private final BlockPos foot;
    /** The hinge it swings over on (the stump's edge on the side it falls to) and the line it swings round. */
    private final Vec3 pivot;
    private final Vector3f axis;
    /** The blocks that swing over (from the foot), and the outer ones of them (drawn, and sweeping what is in the way). */
    private final LongOpenHashSet moving = new LongOpenHashSet();
    /** The swinging blocks that are whole blocks (wood of cubes, a new acacia's limb or a leadwood, is not: what is behind it shows). */
    private final LongOpenHashSet movingWhole = new LongOpenHashSet();
    /** The swinging blocks that are leaves alone (a shepherd's tree comes down green): drawn, but they smash and hurt nothing. */
    private final LongOpenHashSet light = new LongOpenHashSet();
    private final List<BlockPos> outer = new ArrayList<>();
    private final List<BlockState> outerStates = new ArrayList<>();
    /** What the displays draw: a block (at its corner, from the foot) and the box of it each display fills (in blocks). */
    private final List<Piece> pieces = new ArrayList<>();

    private record Piece(BlockPos rel, BlockState state, Vector3f min, Vector3f size) {
    }
    /** Every block of the standing tree (from the foot): never smashed by its own fall. */
    private final LongOpenHashSet own = new LongOpenHashSet();
    private final LongOpenHashSet looked = new LongOpenHashSet();
    private final List<Display.BlockDisplay> displays = new ArrayList<>();
    /** The piece each display draws. */
    private final List<Piece> shown = new ArrayList<>();
    private final Set<UUID> hit = new HashSet<>();
    private final double reach;
    private final double fallAz;
    /** How far over it swings: past level, until its top meets the ground. */
    private final double end;
    private int tick;
    private double lastAngle;

    TreeFall(ServerLevel level, Forest forest, Forest.Tree tree, TreePlacer.Placed from, TreePlacer.Placed to) {
        this.level = level;
        this.forest = forest;
        this.tree = tree;
        this.from = from;
        this.to = to;
        this.foot = tree.foot;
        LongOpenHashSet lying = new LongOpenHashSet();
        double sx = 0, sz = 0;
        for (int i = 0; i < to.size(); i++) {
            long k = BlockPos.asLong(to.xs()[i], to.ys()[i], to.zs()[i]);
            lying.add(k);
            int x = to.xs()[i], z = to.zs()[i];
            if (to.ys()[i] >= 0 && x * x + z * z > 9) {
                sx += x;
                sz += z;
            }
        }
        boolean mopane = tree.treeKind().isMopane(); // (as tall as a house at most: it lies within a few blocks of its stump, along the blocks)
        if (mopane) {
            net.minecraft.core.Direction way = com.antcolonies.savanna.tree.mopane.MopaneShape.fallen(com.antcolonies.savanna.tree.mopane.MopaneShape.at(tree.seed, TreeLife.shapeAge(tree.age))).way();
            sx = way.getStepX();
            sz = way.getStepZ();
        }
        // It falls the way the log lies (the shape put it on the heavier side, DeadWood.heavierSide).
        fallAz = Math.atan2(sz, sx);
        double dx = Math.cos(fallAz), dz = Math.sin(fallAz);
        int lowest = Integer.MAX_VALUE;
        for (int i = 0; i < from.size(); i++) {
            long k = BlockPos.asLong(from.xs()[i], from.ys()[i], from.zs()[i]);
            own.add(k);
            if (from.ys()[i] >= (mopane ? 1 : 2) && !lying.contains(k)) {
                moving.add(k);
                if (!(from.states()[i].getBlock() instanceof com.antcolonies.savanna.block.CubeWoodBlock)) {
                    movingWhole.add(k);
                }
                if (from.states()[i].getBlock() instanceof com.antcolonies.savanna.block.AcaciaLeavesBlock
                        || from.states()[i].getBlock() instanceof com.antcolonies.savanna.block.MopaneLeavesBlock
                        || from.states()[i].getBlock() instanceof com.antcolonies.savanna.block.MistletoeBlock) {
                    light.add(k);
                }
                lowest = Math.min(lowest, from.ys()[i]);
            }
        }
        double edge = 0, far = 0;
        for (long k : moving) {
            int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
            if (y == lowest) {
                edge = Math.max(edge, x * dx + z * dz + 0.5);
            }
        }
        pivot = new Vec3(foot.getX() + 0.5 + dx * edge, foot.getY() + (lowest == Integer.MAX_VALUE ? 2 : lowest), foot.getZ() + 0.5 + dz * edge);
        // Turning by a positive angle round (dz, 0, -dx) takes straight up over to the way it falls.
        axis = new Vector3f((float) dz, 0, (float) -dx).normalize();
        for (int i = 0; i < from.size(); i++) {
            int x = from.xs()[i], y = from.ys()[i], z = from.zs()[i];
            long k = BlockPos.asLong(x, y, z);
            if (!moving.contains(k)) {
                continue;
            }
            far = Math.max(far, centre(x, y, z).length());
            if (pieces.size() < MAX_DISPLAYS && !inside(x, y, z)) {
                BlockPos rel = new BlockPos(x, y, z);
                outer.add(rel);
                outerStates.add(from.states()[i]);
                addPieces(rel, from.states()[i], from.cubesAt(i));
            }
        }
        reach = far + 1;
        // It swings over until its top meets the log's far end where it lies (lower down a slope, higher up one).
        double tipAlong = 0;
        for (int i = 0; i < to.size(); i++) {
            tipAlong = Math.max(tipAlong, to.xs()[i] * dx + to.zs()[i] * dz);
        }
        int tipY = Integer.MAX_VALUE;
        for (int i = 0; i < to.size(); i++) {
            if (to.xs()[i] * dx + to.zs()[i] * dz >= tipAlong - 3) {
                tipY = Math.min(tipY, to.ys()[i]);
            }
        }
        double land = foot.getY() + (tipY == Integer.MAX_VALUE ? 0 : tipY) + 0.5;
        end = Mth.clamp(Math.PI / 2 + Math.atan((pivot.y - land) / Math.max(4, reach)), Math.PI / 4, Math.PI * 0.9);
    }

    /** Whether a block is shut in on every side by other swinging whole blocks (never seen, not drawn). */
    private boolean inside(int x, int y, int z) {
        return movingWhole.contains(BlockPos.asLong(x + 1, y, z)) && movingWhole.contains(BlockPos.asLong(x - 1, y, z))
                && movingWhole.contains(BlockPos.asLong(x, y + 1, z)) && movingWhole.contains(BlockPos.asLong(x, y - 1, z))
                && movingWhole.contains(BlockPos.asLong(x, y, z + 1)) && movingWhole.contains(BlockPos.asLong(x, y, z - 1));
    }

    /**
     * The displays that draw one swinging block: the block itself, or wood of cubes (a new acacia's limb, a leadwood) as its
     * boxes, with the leaf it grows through (a shepherd's tree).
     */
    private void addPieces(BlockPos rel, BlockState state, com.antcolonies.savanna.tree.acacia.LimbCubes cubes) {
        if (cubes == null || !(state.getBlock() instanceof com.antcolonies.savanna.block.CubeWoodBlock)) {
            pieces.add(new Piece(rel, state, new Vector3f(), new Vector3f(1, 1, 1)));
            return;
        }
        BlockState leaf = com.antcolonies.savanna.tree.cube.CubeKind.leafOf(state);
        if (leaf != null) {
            pieces.add(new Piece(rel, leaf, new Vector3f(), new Vector3f(1, 1, 1)));
        }
        for (AABB box : com.antcolonies.savanna.block.AcaciaLimbBlockEntity.shapeOf(cubes.all()).toAabbs()) {
            if (pieces.size() >= MAX_DISPLAYS) {
                return;
            }
            int tile = cubes.tileAt(com.antcolonies.savanna.tree.acacia.LimbCubes.bit((int) Math.round(box.minX * 4),
                    (int) Math.round(box.minY * 4), (int) Math.round(box.minZ * 4)));
            pieces.add(new Piece(rel, com.antcolonies.savanna.tree.acacia.AcaciaPlacer.barkBlock(state, tile),
                    new Vector3f((float) box.minX, (float) box.minY, (float) box.minZ),
                    new Vector3f((float) box.getXsize(), (float) box.getYsize(), (float) box.getZsize())));
        }
    }

    /** How many displays draw the fall (for the tests). */
    public int displays() {
        return pieces.size();
    }

    /** A block's middle from the hinge, while it stands. */
    private Vector3f centre(int x, int y, int z) {
        return new Vector3f((float) (foot.getX() + x + 0.5 - pivot.x), (float) (foot.getY() + y + 0.5 - pivot.y), (float) (foot.getZ() + z + 0.5 - pivot.z));
    }

    /** How far over it has swung after so many ticks of falling: slowly at first, fast at the end, as a falling pole. */
    double angle(int t) {
        double f = Mth.clamp(t / (double) DROP, 0, 1);
        return end * f * f;
    }

    /** One tick of the fall. Returns true when it is done (landed, or its land went away). */
    boolean tick() {
        if (!LandReady.at(level, foot) || !LandReady.at(level, BlockPos.containing(pivot))) {
            // Its land went away in the middle: the displays went with it (thrown away when it loads), and the tree,
            // still marked toppling, is placed fallen when the land is back.
            displays.clear();
            return true;
        }
        if (tick < CREAK) {
            creak();
        } else if (tick == CREAK) {
            letGo();
        } else {
            int t = tick - CREAK;
            double a = angle(t);
            sweep(lastAngle, a);
            lastAngle = a;
            if (t % KEY == 0 && t < DROP) {
                pose(angle(Math.min(DROP, t + KEY)));
            }
            if (t >= DROP) {
                land();
                return true;
            }
        }
        tick++;
        return false;
    }

    /** The creak: wood groaning and bark bits dropping from the hinge. */
    private void creak() {
        if (tick % 13 == 0) {
            level.playSound(null, pivot.x, pivot.y + 4, pivot.z, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 3f, 0.45f + 0.1f * level.getRandom().nextFloat());
            level.playSound(null, pivot.x, pivot.y + 1, pivot.z, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 2f, 0.5f);
        }
        if (tick % 4 == 0 && !outerStates.isEmpty()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, outerStates.get(0)), pivot.x, pivot.y + 0.5, pivot.z, 6, 0.8, 0.4, 0.8, 0.05);
        }
    }

    /** It goes: the standing wood is taken away and drawn by displays from here on. */
    private void letGo() {
        level.playSound(null, pivot.x, pivot.y + 1, pivot.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 4f, 0.5f);
        for (Piece piece : pieces) {
            BlockPos rel = piece.rel();
            if (level.getBlockState(foot.offset(rel)).isAir()) {
                continue; // (chopped off it before it fell)
            }
            Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
            if (d == null) {
                continue;
            }
            d.setPos(foot.getX() + rel.getX(), foot.getY() + rel.getY(), foot.getZ() + rel.getZ());
            d.setBlockState(piece.state());
            d.setTransformationInterpolationDuration(KEY);
            d.setViewRange(3f);
            d.addTag(TAG);
            level.addFreshEntity(d);
            displays.add(d);
            shown.add(piece);
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < from.size(); i++) {
            long k = BlockPos.asLong(from.xs()[i], from.ys()[i], from.zs()[i]);
            if (!moving.contains(k)) {
                continue;
            }
            pos.set(foot.getX() + from.xs()[i], foot.getY() + from.ys()[i], foot.getZ() + from.zs()[i]);
            BlockState there = level.getBlockState(pos);
            if (from.cubesAt(i) != null && com.antcolonies.savanna.tree.cube.CubeChop.leaveOthers(level, pos, from.cubesAt(i), null)) {
                continue;                                    // another dead tree's bough crosses it here: that one stays
            }
            if (TreePlacer.same(there, from.states()[i])) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            } else if (TreePlacer.housedIn(there, from.states()[i])) {
                TreePlacer.houseGone(level, pos);            // a hive's hollow in its swinging wood: the bees out, it gone
            }
        }
        pose(angle(KEY));
    }

    /** Every display glides to where its block is when the tree has swung over so far. */
    private void pose(double a) {
        Quaternionf q = new Quaternionf().rotationAxis((float) a, axis);
        for (int i = 0; i < displays.size(); i++) {
            Display.BlockDisplay d = displays.get(i);
            Piece piece = shown.get(i);
            // The display stands at its block's corner; turned round the hinge, the corner goes to pivot + q (corner - pivot),
            // and the box inside the block (from min, so big) turns with it: its corner at moved + q min, scaled to the box.
            Vector3f o = new Vector3f((float) (d.getX() - pivot.x), (float) (d.getY() - pivot.y), (float) (d.getZ() - pivot.z));
            Vector3f moved = q.transform(new Vector3f(o)).sub(o).add(q.transform(new Vector3f(piece.min())));
            d.setTransformation(new Transformation(moved, new Quaternionf(q), new Vector3f(piece.size()), null));
            d.setTransformationInterpolationDelay(0);
        }
    }

    /** What the swinging wood passes through between two angles: soft blocks smashed, anything alive hit. */
    private void sweep(double a0, double a1) {
        if (a1 <= a0) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Quaternionf q = new Quaternionf();
        Vector3f p = new Vector3f();
        for (BlockPos rel : outer) {
            if (light.contains(rel.asLong())) {
                continue;
            }
            Vector3f c = centre(rel.getX(), rel.getY(), rel.getZ());
            int n = Math.max(1, (int) Math.ceil((a1 - a0) * c.length()));
            for (int s = 1; s <= n; s++) {
                q.rotationAxis((float) (a0 + (a1 - a0) * s / n), axis);
                q.transform(c, p);
                pos.set(Mth.floor(pivot.x + p.x), Mth.floor(pivot.y + p.y), Mth.floor(pivot.z + p.z));
                if (!looked.add(pos.asLong()) || own.contains(BlockPos.asLong(pos.getX() - foot.getX(), pos.getY() - foot.getY(), pos.getZ() - foot.getZ()))) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (!state.isAir() && smashes(level, pos, state)) {
                    level.destroyBlock(pos, true);
                }
            }
        }
        // Anything alive in the swept wood is hit, once.
        AABB box = new AABB(pivot, pivot).inflate(reach + 2);
        int n = Math.max(1, (int) Math.ceil((a1 - a0) * reach));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (hit.contains(e.getUUID())) {
                continue;
            }
            AABB b = e.getBoundingBox();
            Vec3[] points = {new Vec3(b.getCenter().x, b.minY + 0.05, b.getCenter().z), b.getCenter(), new Vec3(b.getCenter().x, b.maxY - 0.05, b.getCenter().z)};
            search:
            for (int s = 1; s <= n; s++) {
                q.rotationAxis((float) -(a0 + (a1 - a0) * s / n), axis);
                for (Vec3 w : points) {
                    // Turned back, where would this point be on the standing tree?
                    q.transform((float) (w.x - pivot.x), (float) (w.y - pivot.y), (float) (w.z - pivot.z), p);
                    long k = BlockPos.asLong(Mth.floor(pivot.x + p.x) - foot.getX(), Mth.floor(pivot.y + p.y) - foot.getY(), Mth.floor(pivot.z + p.z) - foot.getZ());
                    if (moving.contains(k) && !light.contains(k)) {
                        crush(level, e);
                        hit.add(e.getUUID());
                        break search;
                    }
                }
            }
        }
    }

    /** The crash: the displays go, the fallen log is placed, a boom, dust and bark bits. */
    private void land() {
        for (Display.BlockDisplay d : displays) {
            d.discard();
        }
        displays.clear();
        forest.landed(level, tree, from, to);
        dropStubs();
        crushUnder(level, foot, from, to, hit); // what lay where the log now lies
        level.playSound(null, pivot.x, pivot.y, pivot.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4f, 0.45f);
        level.playSound(null, pivot.x, pivot.y, pivot.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 4f, 0.4f);
        double dx = Math.cos(fallAz), dz = Math.sin(fallAz);
        for (int i = 0; i < reach; i += 2) {
            double x = pivot.x + dx * i, z = pivot.z + dz * i;
            BlockState ground = level.getBlockState(BlockPos.containing(x, foot.getY() - 1, z));
            if (!ground.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, foot.getY() + 0.5, z, 20, 1.5, 0.5, 1.5, 0.15);
            }
            level.sendParticles(ParticleTypes.POOF, x, foot.getY() + 1, z, 4, 1.5, 0.5, 1.5, 0.05);
            if (!outerStates.isEmpty()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, outerStates.get(i % outerStates.size())), x, foot.getY() + 1.5, z, 8, 1, 0.6, 1, 0.1);
            }
        }
    }

    /**
     * The stubs a new acacia broke in the crash (the acacias remake's step 6: its limb blocks on the shed snag; the page's
     * log keeps only two short stubs at its end): each bough of them (limb blocks joined corner to corner) lies as a
     * fallen branch where its middle hit the ground, swung over with the tree (real: a dead tree's last limbs snap as it
     * crashes and lie round the log). Called as it lands in sight, and by the tree book for a tree that fell out of sight.
     * A tree of cubes lies with its boughs still on: nothing more drops.
     */
    void dropStubs() {
        if (!tree.treeKind().isAcaciaV2()) {
            return;
        }
        LongOpenHashSet limbs = new LongOpenHashSet();
        for (int i = 0; i < from.size(); i++) {
            long k = BlockPos.asLong(from.xs()[i], from.ys()[i], from.zs()[i]);
            if (moving.contains(k) && from.states()[i].getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock) {
                limbs.add(k);
            }
        }
        Quaternionf q = new Quaternionf().rotationAxis((float) end, axis);
        java.util.Random dice = TreeLife.dice(tree.seed, -83);
        LongOpenHashSet seen = new LongOpenHashSet();
        for (long start : limbs) {
            if (!seen.add(start)) {
                continue;
            }
            Vector3f middle = new Vector3f();
            int n = 0;
            List<Long> todo = new ArrayList<>(List.of(start));
            while (!todo.isEmpty()) {
                long k = todo.remove(todo.size() - 1);
                int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                middle.add(centre(x, y, z));
                n++;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            long o = BlockPos.asLong(x + dx, y + dy, z + dz);
                            if (limbs.contains(o) && seen.add(o)) {
                                todo.add(o);
                            }
                        }
                    }
                }
            }
            q.transform(middle.div(n));
            BlockPos landed = BlockPos.containing(pivot.x + middle.x, pivot.y + middle.y + 1, pivot.z + middle.z);
            Forest.dropBranch(level, landed, dice);
        }
    }

    /**
     * What a falling giant smashes on its way (my pick for "crush all"): leaves, plants and anything soft (easier to
     * break than stone); the ground (dirt, sand, gravel, what a shovel digs), stone, wood and fluids stop it, and so does a
     * termite mound (the user, 2026-11-24; review R7-11: real Macrotermes walls are hard as brick, the log comes to rest
     * on the mound as on a hill; the mound's blocks are softer than stone only so that a player can dig them).
     */
    public static boolean smashes(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.getFluidState().isEmpty() || state.is(com.antcolonies.savanna.registry.SavannaTags.STOPS_FALLING_TREES)) {
            return false;
        }
        if (state.is(BlockTags.LEAVES) || state.canBeReplaced()) {
            return true;
        }
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0 && hardness < 1.5f && !state.is(BlockTags.MINEABLE_WITH_SHOVEL);
    }

    /**
     * Where the log comes to lie, soft blocks are smashed first (whether it fell in sight or not), so it lies whole
     * except where the ground or hard stone stopped it.
     */
    static void clearWhereItLies(ServerLevel level, BlockPos foot, TreePlacer.Placed standing, TreePlacer.Placed lying) {
        LongOpenHashSet own = blocksOf(standing);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < lying.size(); i++) {
            int x = lying.xs()[i], y = lying.ys()[i], z = lying.zs()[i];
            if (y < 0 || own.contains(BlockPos.asLong(x, y, z))) {
                continue;
            }
            pos.set(foot.getX() + x, foot.getY() + y, foot.getZ() + z);
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !TreePlacer.isOpen(state) && smashes(level, pos, state)) {
                level.destroyBlock(pos, true);
            }
        }
    }

    /** Every place a standing tree has a block at, from its foot (null: none). */
    private static LongOpenHashSet blocksOf(TreePlacer.Placed standing) {
        LongOpenHashSet own = new LongOpenHashSet();
        for (int i = 0; standing != null && i < standing.size(); i++) {
            own.add(BlockPos.asLong(standing.xs()[i], standing.ys()[i], standing.zs()[i]));
        }
        return own;
    }

    /** Something alive under the falling tree is hit. */
    static void crush(ServerLevel level, LivingEntity e) {
        e.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(FALLING_TREE)), CRUSH);
    }

    /**
     * Anything alive where the log now lies is crushed (step 5c), but where the standing tree already had a block: its
     * stump and root steps never moved, and who stands on them, by the side away from the fall, had nothing fall on him
     * (review R20-23: the axeman at the foot was hit for 15 hearts).
     */
    static void crushUnder(ServerLevel level, BlockPos foot, TreePlacer.Placed standing, TreePlacer.Placed lying, Set<UUID> already) {
        LongOpenHashSet own = blocksOf(standing), blocks = new LongOpenHashSet();
        for (int i = 0; i < lying.size(); i++) {
            if (lying.ys()[i] >= 0 && !own.contains(BlockPos.asLong(lying.xs()[i], lying.ys()[i], lying.zs()[i]))
                    && !(lying.states()[i].getBlock() instanceof com.antcolonies.savanna.block.LitterBlock)) { // (the leaves round it hurt nothing)
                blocks.add(BlockPos.asLong(foot.getX() + lying.xs()[i], foot.getY() + lying.ys()[i], foot.getZ() + lying.zs()[i]));
            }
        }
        AABB box = AABB.of(lying.box(foot)).inflate(1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            BlockPos at = e.blockPosition();
            if (!already.contains(e.getUUID()) && (blocks.contains(at.asLong()) || blocks.contains(at.above().asLong()))) {
                crush(level, e);
            }
        }
    }

    /** The tree this fall draws. */
    public Forest.Tree tree() {
        return tree;
    }
}
