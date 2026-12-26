package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.registry.SavannaStructures;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One giant savanna tree in new land (see {@link GiantTreeStructure}): saved as its record (kind, seed, age, stage and
 * foot), so each chunk it crosses works out the same tree and puts in its own part of it ({@link TreePlacer}).
 */
public class GiantTreePiece extends StructurePiece {
    private final GiantTreeStructure.Pick pick;
    private final BlockPos foot;

    public GiantTreePiece(GiantTreeStructure.Pick pick, BlockPos foot, BoundingBox box) {
        super(SavannaStructures.GIANT_TREE_PIECE.get(), 0, box);
        this.pick = pick;
        this.foot = foot;
    }

    public GiantTreePiece(CompoundTag tag) {
        super(SavannaStructures.GIANT_TREE_PIECE.get(), tag);
        pick = new GiantTreeStructure.Pick(tag.getString("kind"), tag.getLong("seed"), tag.getDouble("age"), stage(tag.getString("stage")));
        foot = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
    }

    private static TreeStage stage(String id) {
        for (TreeStage s : TreeStage.values()) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return TreeStage.LIVING;
    }

    public GiantTreeStructure.Pick pick() {
        return pick;
    }

    public BlockPos foot() {
        return foot;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("kind", pick.kind());
        tag.putLong("seed", pick.seed());
        tag.putDouble("age", pick.age());
        tag.putString("stage", pick.stage().id);
        tag.putInt("x", foot.getX());
        tag.putInt("y", foot.getY());
        tag.putInt("z", foot.getZ());
    }

    /**
     * Trees with something lying (a fallen log, broken limbs round a dead one) fitted to their land, kept while their
     * chunks are put in (each chunk would work it out the same). Enough are kept for every tree being made round a
     * player (was 16, docs/plans/savanna-loading.md).
     */
    private static final java.util.Map<String, TreePlacer.Placed> FITTED = kept(256);
    /** The dead wood round each tree fitted to its land: worked out when the tree is planned, kept for its chunks. */
    private static final java.util.Map<String, TreePlacer.Placed> LITTER = kept(512);

    /** The server has stopped: nothing is kept for the next world opened (review R7-7). */
    public static void forgetShapes() {
        FITTED.clear();
        LITTER.clear();
    }

    private static java.util.Map<String, TreePlacer.Placed> kept(int most) {
        return java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>(most * 2, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(java.util.Map.Entry<String, TreePlacer.Placed> eldest) {
                return size() > most;
            }
        });
    }

    private static String key(GiantTreeStructure.Pick pick, BlockPos foot) {
        return pick.kind() + "|" + pick.seed() + "|" + pick.age() + "|" + pick.stage().id + "|" + foot.asLong();
    }

    /**
     * A dead tree in new land with what lies on the ground fitted to it (see {@link TreePlacer#rest}). The land's height comes from the
     * world's shape itself, not from blocks, so every chunk of the tree gets the same answer even where the chunks next
     * to it are not made yet.
     */
    private TreePlacer.Placed lying(WorldGenLevel level, ChunkGenerator generator, TreePlacer.Placed tree) {
        return FITTED.computeIfAbsent(key(pick, foot), k -> TreePlacer.rest(tree, foot, ground(level, generator)));
    }

    /**
     * A big tree still standing: past the young look, not lying and not a baobab's heap (living, a snag, mud-climbed or
     * shed). Eagles live only at these (review R13-13).
     */
    static boolean standingBig(GiantTreeStructure.Pick pick, TreePlacer.Placed tree) {
        TreeStage s = pick.stage();
        return pick.age() >= com.antcolonies.savanna.tree.TreeLife.YOUNG_END && tree.lying() == null
                && (s == TreeStage.LIVING || s == TreeStage.SNAG || s == TreeStage.MUD || s == TreeStage.SHED);
    }

    /** Step 6c: a young tree of new land that is instead a dead young tree lying in the grass (no tree in the book). */
    public static boolean fallenYoung(GiantTreeStructure.Pick pick) {
        return pick.stage() == com.antcolonies.savanna.tree.TreeStage.FALLEN && pick.age() < com.antcolonies.savanna.tree.TreeLife.YOUNG_END;
    }

    /**
     * Step 6c: the dead wood lying round a tree of new land (see {@link com.antcolonies.savanna.tree.Litter}), laid on the land
     * given by {@code ground}: under a living tree its fallen branches and maybe a giant limb; a fallen young tree is all
     * litter; a dead tree has its own fallen pieces already (nothing more), but for a new acacia shed or fallen: the boughs
     * it broke off lie under where they hung ({@link #brokenBoughs}); a dead shepherd's tree: its branches; a mopane: its leaves and twigs.
     */
    public static TreePlacer.Placed litter(GiantTreeStructure.Pick pick, BlockPos foot, TreePlacer.Ground ground) {
        com.antcolonies.savanna.tree.TreeVoxels v;
        if (TreePlacer.kind(pick.kind()).cubes() != null) {
            return TreePlacer.kind(pick.kind()).cubes().litter(pick.seed(), pick.age(), foot, ground);
        }
        if (TreePlacer.kind(pick.kind()).isMopane()) {
            return com.antcolonies.savanna.tree.mopane.MopanePlacer.litter(pick.seed(), pick.age(), foot, ground);
        }
        if (fallenYoung(pick)) {
            v = com.antcolonies.savanna.tree.Litter.fallenYoung(pick.seed());
        } else if (pick.stage() == com.antcolonies.savanna.tree.TreeStage.LIVING) {
            com.antcolonies.savanna.tree.TreeKind kind = TreePlacer.kind(pick.kind());
            TreePlacer.Placed tree = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
            double reach = Math.max(Math.max(-tree.minX(), tree.maxX()), Math.max(-tree.minZ(), tree.maxZ()));
            v = com.antcolonies.savanna.tree.Litter.underTree(pick.seed(), pick.age(), reach, kind.trunk().radius(), kind.isBaobab());
        } else if (TreePlacer.kind(pick.kind()).isAcaciaV2()
                && (pick.stage() == com.antcolonies.savanna.tree.TreeStage.SHED || pick.stage() == com.antcolonies.savanna.tree.TreeStage.FALLEN)) {
            v = com.antcolonies.savanna.tree.Litter.boughsDown(brokenBoughs(pick), pick.seed());
        } else {
            v = new com.antcolonies.savanna.tree.TreeVoxels();
        }
        return TreePlacer.rest(TreePlacer.litter(v, pick.kind()), foot, ground);
    }

    /**
     * Where the boughs a dead new acacia of new land has broken off hung ({x, z} from its foot): its snag's limb blocks
     * not in the shape it stands in now (a fallen one: not in its fully shed shape, the boughs that broke while it stood;
     * the stubs broken in its fall are left out, my pick), grouped into boughs as play groups them ({@code Forest.boughs}).
     */
    static java.util.List<int[]> brokenBoughs(GiantTreeStructure.Pick pick) {
        TreePlacer.Placed snag = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), com.antcolonies.savanna.tree.TreeStage.SNAG);
        TreePlacer.Placed now = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), com.antcolonies.savanna.tree.TreeStage.SHED);
        it.unimi.dsi.fastutil.longs.LongOpenHashSet kept = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (int i = 0; i < now.size(); i++) {
            if (now.states()[i].getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock) {
                kept.add(BlockPos.asLong(now.xs()[i], now.ys()[i], now.zs()[i]));
            }
        }
        java.util.List<BlockPos> gone = new java.util.ArrayList<>();
        for (int i = 0; i < snag.size(); i++) {
            if (snag.states()[i].getBlock() instanceof com.antcolonies.savanna.block.AcaciaLimbBlock && snag.ys()[i] > 2
                    && !kept.contains(BlockPos.asLong(snag.xs()[i], snag.ys()[i], snag.zs()[i]))) {
                gone.add(new BlockPos(snag.xs()[i], snag.ys()[i], snag.zs()[i]));
            }
        }
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (BlockPos p : com.antcolonies.savanna.tree.Forest.boughs(gone)) {
            out.add(new int[] {p.getX(), p.getZ()});
        }
        return out;
    }

    /**
     * {@link #litter} for a tree of new land, on the land as the world's shape makes it: worked out once when the tree is
     * planned and kept for its chunks (docs/plans/savanna-loading.md; every chunk would work it out the same).
     */
    static TreePlacer.Placed newLandLitter(GiantTreeStructure.Pick pick, BlockPos foot, TreePlacer.Ground ground) {
        String key = key(pick, foot);
        TreePlacer.Placed kept = LITTER.get(key);
        if (kept == null) {
            kept = litter(pick, foot, ground);
            LITTER.put(key, kept);
        }
        return kept;
    }

    /** The land's height as the world's shape makes it (the same answer for every chunk, made yet or not). */
    private static TreePlacer.Ground ground(WorldGenLevel level, ChunkGenerator generator) {
        net.minecraft.world.level.levelgen.RandomState random = level.getLevel().getChunkSource().randomState();
        return GroundHeights.ground(generator, level, random);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        long start = System.nanoTime();
        try {
            putDown(level, generator, box);
        } finally {
            com.antcolonies.debug.Perf.newLand(com.antcolonies.debug.Perf.NewLand.PLACING, System.nanoTime() - start);
        }
    }

    /**
     * Whether one of Minecraft's ravines or caves has opened under a tree's trunk or a root within 2 blocks of its foot: the land's shape
     * knows nothing of them, so the tree hung over the hole (2026-12-14, a shepherd's tree; BUGS 660). Nothing of it is put
     * down then. Only the 3 by 3 chunks round the one being made may be read: from further off nothing but a fallen bough
     * reaches in.
     */
    static boolean cutAway(WorldGenLevel level, BlockPos foot, TreePlacer.Placed tree, TreePlacer.Ground land, BoundingBox box) {
        // the trunk's columns told to the ground first, worked out side by side (BUGS 685; the same answers, sooner)
        it.unimi.dsi.fastutil.ints.IntArrayList wx = new it.unimi.dsi.fastutil.ints.IntArrayList(), wz = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int i = 0; i < tree.size(); i++) {
            int x = foot.getX() + tree.xs()[i], z = foot.getZ() + tree.zs()[i];
            if (tree.ys()[i] == 0 && Math.abs(tree.xs()[i]) <= 2 && Math.abs(tree.zs()[i]) <= 2
                    && Math.abs((x >> 4) - (box.minX() >> 4)) <= 1 && Math.abs((z >> 4) - (box.minZ() >> 4)) <= 1) {
                wx.add(x);
                wz.add(z);
            }
        }
        land.warm(wx.toIntArray(), wz.toIntArray());
        for (int i = 0; i < tree.size(); i++) {
            if (tree.ys()[i] != 0 || Math.abs(tree.xs()[i]) > 2 || Math.abs(tree.zs()[i]) > 2) {
                continue;
            }
            int x = foot.getX() + tree.xs()[i], z = foot.getZ() + tree.zs()[i];
            if (Math.abs((x >> 4) - (box.minX() >> 4)) > 1 || Math.abs((z >> 4) - (box.minZ() >> 4)) > 1) {
                continue;
            }
            BlockPos top = new BlockPos(x, land.freeY(x, z) - 1, z);
            if (level.getBlockState(top).isAir() && level.getBlockState(top.below()).isAir()) {
                return true;
            }
        }
        return false;
    }

    /** {@link #cutAway}, for the game tests. */
    public static boolean cutAwayForTests(WorldGenLevel level, BlockPos foot, TreePlacer.Placed tree, TreePlacer.Ground land, BoundingBox box) {
        return cutAway(level, foot, tree, land, box);
    }

    /** Puts a tree into a world that is there, as new land does (the commands' and the tests' way in): what lies round it, and the tree through the tree book. */
    public static void put(ServerLevel level, GiantTreeStructure.Pick pick, BlockPos foot) {
        TreePlacer.place(level, litter(pick, foot, TreePlacer.ground(level, foot)), foot, BoundingBox.infinite(), Block.UPDATE_CLIENTS);
        if (!fallenYoung(pick)) {
            com.antcolonies.savanna.tree.Forest forest = com.antcolonies.savanna.tree.Forest.get(level);
            long today = com.antcolonies.savanna.tree.Forest.today(level);
            var t = forest.add(new com.antcolonies.savanna.tree.Forest.Tree(pick.kind(), foot, pick.seed(), pick.age(), pick.stage(), -1, today));
            TreePlacer.placed(pick.kind(), pick.seed(), com.antcolonies.savanna.tree.TreeLife.shapeAge(pick.age()), pick.stage()); // (worked out now, so the book puts it at once)
            forest.update(level, t, today);
        }
    }

    private void putDown(WorldGenLevel level, ChunkGenerator generator, BoundingBox box) {
        if (com.antcolonies.savanna.tree.Forest.retired(pick.kind())) {
            return; // an old world's tree of today's acacias, its kind taken out (the acacias remake, step 8): nothing put down
        }
        TreePlacer.Ground land = ground(level, generator);
        TreePlacer.Placed litter = TreePlacer.kind(pick.kind()).isMopane() ? litter(pick, foot, TreePlacer.madeGround(level, foot, box)) : newLandLitter(pick, foot, land);
        if (fallenYoung(pick)) {
            TreePlacer.place(level, litter, foot, box, Block.UPDATE_CLIENTS);
            return; // only dead wood: nothing for the tree book
        }
        TreePlacer.Placed tree = TreePlacer.placed(pick.kind(), pick.seed(), pick.age(), pick.stage());
        if (cutAway(level, foot, tree, land, box)) {
            return;
        }
        if (tree.lying() != null) {
            tree = lying(level, generator, tree);
        }
        if (TreePlacer.kind(pick.kind()).cubes() instanceof com.antcolonies.savanna.tree.river.RiverTreePlacer && box.isInside(foot.below())
                && !TreePlacer.isSoil(level.getBlockState(foot.below()))) {
            level.setBlock(foot.below(), com.antcolonies.savanna.registry.GroundBlocks.STEPPE_GRIT.get().defaultBlockState(), Block.UPDATE_CLIENTS); // (a pocket of soil in a ledge's rock)
        }
        TreePlacer.place(level, tree, foot, box, Block.UPDATE_CLIENTS);
        TreePlacer.place(level, litter, foot, box, Block.UPDATE_CLIENTS);
        if (pick.stage() == com.antcolonies.savanna.tree.TreeStage.LIVING && tree.lying() == null) {
            // a grown acacia's small dead sticks round it (2026-11-30 night)
            com.antcolonies.savanna.tree.GroundSticks.lay(level, pick.kind(), pick.age(), tree, foot, box, land,
                    TreePlacer.kind(pick.kind()).trunk().radius());
        }
        boolean shepherd = TreePlacer.kind(pick.kind()).isShepherd();
        if (shepherd && pick.age() >= com.antcolonies.savanna.tree.TreeShapes.GROWN) { // (worn by what rests in its shade: none under a little one)
            com.antcolonies.savanna.tree.shepherd.ShepherdPlacer.ring(level, foot, box, Block.UPDATE_CLIENTS);
        }
        // Under one or another of the living trees, small kinds too, lives a driver ant colony (once, by the chunk that holds the foot).
        if (WildHives.mayHold(pick, tree) && box.isInside(foot.getX(), box.minY(), foot.getZ())) {
            com.antcolonies.savanna.driver.life.WildDriverNests.treeLaid(level.getLevel(), foot);
        }
        if (TreePlacer.kind(pick.kind()).cubes() != null || TreePlacer.kind(pick.kind()).isMopane()) {
            // no eagle, no hole and no bees in a small tree of cubes or a mopane, the plains' lone giants the only landmarks with a nest in them
            com.antcolonies.savanna.tree.Forest.queue(level.getLevel(), pick.kind(), foot, pick.seed(), pick.age(), pick.stage());
            return;
        }
        ThornveldTrees.apron(level, pick.kind(), foot, box, false, Block.UPDATE_CLIENTS); // (a baobab of the red thornveld's)
        // One giant tree in four has a martial eagle (laid with the land, kept for good; 2026-11-29); a living one a nest
        // in its fork and a pair (2026-11-30). Only a big tree still standing (review R13-13; with BUGS 540 fixed new land
        // has young trees again, and a young tree or a log is no eagle's home). None in a savanna too small to live in: it
        // grows the trees (2026-12-02) but none of the animals (BigSavanna).
        if (standingBig(pick, tree) && BigSavanna.livesInLand(level.getLevel(), foot)) {
            BlockPos nest = EagleNests.lay(level, pick, tree, foot, box);
            EagleHomes.lay(level, foot, box, nest);
        }
        // Its tree holes (the tree holes' plan, step 2), worked out from its seed as the tree book will rot it, then the wild
        // honey bee hive (the bees' plan, stage 7; the tree holes' step 4): a big living tree with a hole rolls one in its
        // first hole, one with none a comb under a limb, each by its own odds; none in a savanna too small to live in (its
        // trees keep their holes).
        java.util.List<com.antcolonies.savanna.tree.TreeHoles.Place> holes = com.antcolonies.savanna.tree.TreeHoles.newLand(pick, tree);
        boolean hive = WildHives.mayHold(pick, tree) && WildHives.rolls(foot, !holes.isEmpty()) && BigSavanna.livesInLand(level.getLevel(), foot)
                && WildHives.landLets(level.getLevel(), foot);
        WildHives.Site site = hive ? WildHives.planned(pick, tree, foot, holes) : null;
        com.antcolonies.savanna.tree.TreeHoles.lay(level, holes, site == null || site.kind() == WildHives.Kind.HANGING ? null : site.at(), foot, box);
        if (hive) {
            WildHives.lay(level, pick, tree, foot, box, holes);
        }
        // The tree goes into the tree book (M7.5 step 4), so it grows from here (once, whichever of its chunks is first).
        com.antcolonies.savanna.tree.Forest.queue(level.getLevel(), pick.kind(), foot, pick.seed(), pick.age(), pick.stage());
    }
}
