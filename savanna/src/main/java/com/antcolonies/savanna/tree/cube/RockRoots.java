package com.antcolonies.savanna.tree.cube;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.block.AcaciaLimbBlockEntity;
import com.antcolonies.savanna.tree.TreeLife;
import com.antcolonies.savanna.tree.acacia.JsMath;
import com.antcolonies.savanna.tree.acacia.LimbCubes;
import com.antcolonies.savanna.worldgen.TreePlacer;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A tree's roots over the rock it stands on ({@code docs/plans/rocky-steppe.md}, step 4; real: <i>Ficus ingens</i> pours pale roots
 * down the face under it to the soil): each runs from the trunk's foot out over the ledge to its edge, then down the face, pressed
 * to the stone, till it comes down on ground or on a ledge, or the stone draws back from it. So they follow whatever rock is there:
 * a kopje's numbers or the land's heights while new land is made, the world's blocks under a tree a player plants. A tree on level
 * ground has none. As thick as Neon's, three quarters of a block, then a half. The rock fig's ({@code FigRoots}) and the
 * waterberry's ({@code tree/river/RiverTreePlacer}).
 *
 * @param limb the block they are made of
 * @param tile their bark in that block's model ({@code tile_2})
 * @param most how many roots the tree of a number has at most, at an age, by its dice
 * @param wood the tree's own wood at an age, in quarters from its foot
 */
public record RockRoots(Supplier<? extends Block> limb, int tile, Most most, Wood wood) {
    /** How far from the trunk a ledge's edge may lie, how deep a root goes at most, and the least it must go down to be one. */
    private static final int OUT = 4, DOWN = 9, LEAST = 2;
    /** How far along a root it is thick, and how far it wanders to the side on a face (blocks). */
    private static final double THICK = 0.42, WANDERS = 0.12;

    /** How many roots at most. */
    public interface Most {
        int at(long seed, double age, Random dice);
    }

    /** The tree's own wood. */
    public interface Wood {
        LongOpenHashSet at(long seed, double age);
    }

    /** What a root meets in a block, counted from the tree's foot. */
    public interface Rock {
        /** Nothing: a root may run through it. */
        boolean open(int x, int y, int z);

        /** Whole stone or soil: a root may lie on it and hold to its side. */
        boolean whole(int x, int y, int z);
    }

    /** The rock of a world that is there, round a foot (an older root, snow and plants are no hindrance). */
    public Rock world(LevelReader level, BlockPos foot) {
        return new Rock() {
            @Override
            public boolean open(int x, int y, int z) {
                BlockState state = level.getBlockState(foot.offset(x, y, z));
                return state.is(limb.get()) || TreePlacer.isOpen(state) && state.getFluidState().isEmpty();
            }

            @Override
            public boolean whole(int x, int y, int z) {
                BlockPos at = foot.offset(x, y, z);
                return level.getBlockState(at).isSolidRender(level, at);
            }
        };
    }

    /** One block a root runs through, and the side it is pressed to ({@code lx, ly, lz}: down on a ledge, inward on a face). */
    private record Step(int x, int y, int z, double lx, double ly, double lz) {
    }

    /** One root: its way, how far it goes down, its heading (and which of the twelve that is), and its cells, worked out once it is chosen. */
    private record Way(List<Step> steps, int down, double heading, int number, @Nullable LongOpenHashSet cells) {
    }

    /** The cells of the roots of the tree of this number on this rock, in quarters from its foot; what the grown tree's own wood needs is left out. */
    public LongOpenHashSet cells(long seed, double age, Rock rock) {
        LongOpenHashSet out = new LongOpenHashSet();
        ways(seed, age, rock).forEach(w -> out.addAll(w.cells()));
        return out;
    }

    /** The cells of a root outside the blocks of the tree's own wood, or null where they would hang apart from that wood (a flare of the trunk in their way). */
    private static @Nullable LongOpenHashSet joined(LongOpenHashSet drawn, LongOpenHashSet wood, LongOpenHashSet own, Rock rock) {
        LongOpenHashSet out = new LongOpenHashSet(), met = new LongOpenHashSet();
        for (long c : drawn) {
            long b = block(c);
            if (!own.contains(b) && rock.open(BlockPos.getX(b), BlockPos.getY(b), BlockPos.getZ(b))) {
                out.add(c);
            }
        }
        LongArrayList next = new LongArrayList();
        for (long c : out) {
            for (Direction d : Direction.values()) {
                if (wood.contains(BlockPos.offset(c, d)) && met.add(c)) {
                    next.add(c);
                }
            }
        }
        for (int i = 0; i < next.size(); i++) {
            for (Direction d : Direction.values()) {
                long n = BlockPos.offset(next.getLong(i), d);
                if (out.contains(n) && met.add(n)) {
                    next.add(n);
                }
            }
        }
        return met.size() == out.size() ? out : null;
    }

    /** The same as blocks of the tree's root wood, to be put round its foot. */
    public TreePlacer.Placed placed(LongOpenHashSet cells) {
        return CubeTree.blocks(cells, null, 0, 0, limb.get().defaultBlockState(), tile);
    }

    /** Where the trunk of a growing tree has come into a block an older root lies in, both are there (a block holds one tree's wood, root or not). */
    public void meet(LevelAccessor level, BlockPos foot, TreePlacer.Placed tree) {
        for (int i = 0; i < tree.size(); i++) {
            LimbCubes wood = tree.ys()[i] > 0 ? null : tree.cubesAt(i);
            BlockPos at = foot.offset(tree.xs()[i], tree.ys()[i], tree.zs()[i]);
            if (wood != null && level.getBlockState(at).is(limb.get()) && level.getBlockEntity(at) instanceof AcaciaLimbBlockEntity there
                    && (wood.all() & ~there.cubes().all()) != 0) {
                there.setCubes(wood.with(there.cubes()));
            }
        }
    }

    /** How far down the roots of a tree here would go, all of them together (how well a place suits one). */
    public int down(long seed, double age, Rock rock) {
        return ways(seed, age, rock).stream().mapToInt(Way::down).sum();
    }

    private static long block(long c) {
        return BlockPos.asLong(BlockPos.getX(c) >> 2, BlockPos.getY(c) >> 2, BlockPos.getZ(c) >> 2);
    }

    /** The roots it has: of twelve headings those that go down farthest and join its trunk, a sixth of a round apart at least. */
    private List<Way> ways(long seed, double age, Rock rock) {
        Random r = TreeLife.dice(seed, -600);
        double turn = r.nextDouble() * Math.PI / 6;
        int most = this.most.at(seed, age, r);
        List<Way> all = new ArrayList<>(), out = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Way way = way(turn + i * Math.PI / 6, i, rock);
            if (way != null) {
                all.add(way);
            }
        }
        all.sort(Comparator.comparingInt((Way w) -> -w.down()).thenComparingInt(w -> w.steps().size()));
        if (all.isEmpty()) {
            return out;
        }
        LongOpenHashSet wood = this.wood.at(seed, age), own = new LongOpenHashSet();
        wood.forEach((long c) -> own.add(block(c)));
        for (Way way : all) {
            if (out.size() < most && out.stream().allMatch(w -> Math.cos(w.heading() - way.heading()) < 0.51)) {
                LongOpenHashSet cells = joined(drawn(way, TreeLife.dice(seed, -601 - way.number())), wood, own, rock);
                if (cells != null) {
                    out.add(new Way(way.steps(), way.down(), way.heading(), way.number(), cells));
                }
            }
        }
        return out;
    }

    /** The way of a root setting off on a heading, or null: no edge that way within reach. */
    private static @Nullable Way way(double heading, int number, Rock rock) {
        double dx = JsMath.cos(heading), dz = JsMath.sin(heading);
        List<Step> steps = new ArrayList<>(List.of(new Step(0, 0, 0, 0, -1, 0)));
        int x = 0, z = 0;
        while (true) {
            // (a block on along the heading, side by side: the one of the two ways on that keeps nearer it)
            int sx = dx < 0 ? -1 : 1, sz = dz < 0 ? -1 : 1;
            boolean alongX = Math.abs((x + sx) * dz - z * dx) < Math.abs(x * dz - (z + sz) * dx);
            int bx = x, bz = z;
            x += alongX ? sx : 0;
            z += alongX ? 0 : sz;
            if (Math.hypot(x, z) > OUT + 0.5 || !rock.open(x, 0, z)) {
                return null;
            }
            if (rock.whole(x, -1, z)) {
                steps.add(new Step(x, 0, z, 0, -1, 0));
                continue;
            }
            if (!rock.open(x, -1, z)) {
                return null; // a slab or a stair: no edge to pour over
            }
            int ix = bx - x, iz = bz - z, down = 0;
            steps.add(new Step(x, 0, z, 0.9 * ix, -0.9, 0.9 * iz));
            while (down < DOWN && rock.open(x, -down - 1, z) && rock.whole(x + ix, -down - 1, z + iz)) {
                down++;
                steps.add(new Step(x, -down, z, ix, 0, iz));
            }
            if (down < LEAST) {
                return null;
            }
            if (rock.whole(x, -down - 1, z) && rock.open(x - ix, -down, z - iz) && rock.whole(x - ix, -down - 1, z - iz)) {
                steps.set(steps.size() - 1, new Step(x, -down, z, 0.9 * ix, -0.9, 0.9 * iz)); // it comes down, and runs on a little
                steps.add(new Step(x - ix, -down, z - iz, 0, -1, 0));
            }
            return new Way(steps, down, heading, number, null);
        }
    }

    /** A root's cells along its way: a brush pressed to the stone. */
    private static LongOpenHashSet drawn(Way way, Random r) {
        LongOpenHashSet out = new LongOpenHashSet();
        List<Step> steps = way.steps();
        double[] aside = new double[steps.size()];
        for (int i = 1; i < aside.length; i++) {
            aside[i] = steps.get(i).ly() == 0 ? (r.nextDouble() - 0.5) * 2 * WANDERS : 0;
        }
        for (int i = 0; i + 1 < steps.size(); i++) {
            Step a = steps.get(i), b = steps.get(i + 1);
            for (int s = 0; s <= 8; s++) {
                double u = s / 8.0;
                int quarters = (i + u) / (steps.size() - 1) <= THICK ? 3 : 2;
                double in = 0.5 - quarters / 8.0, w = aside[i] + (aside[i + 1] - aside[i]) * u;
                double lx = a.lx() + (b.lx() - a.lx()) * u, ly = a.ly() + (b.ly() - a.ly()) * u, lz = a.lz() + (b.lz() - a.lz()) * u;
                double cx = a.x() + (b.x() - a.x()) * u + 0.5 + lx * in + (Math.abs(lx) < 0.5 ? w : 0);
                double cy = a.y() + (b.y() - a.y()) * u + 0.5 + ly * in;
                double cz = a.z() + (b.z() - a.z()) * u + 0.5 + lz * in + (Math.abs(lz) < 0.5 ? w : 0);
                int x0 = JsMath.round(cx * 4 - quarters * 0.5), y0 = JsMath.round(cy * 4 - quarters * 0.5), z0 = JsMath.round(cz * 4 - quarters * 0.5);
                for (int k = 0; k < quarters * quarters * quarters; k++) {
                    out.add(BlockPos.asLong(x0 + k % quarters, y0 + k / quarters % quarters, z0 + k / quarters / quarters));
                }
            }
        }
        return out;
    }
}
