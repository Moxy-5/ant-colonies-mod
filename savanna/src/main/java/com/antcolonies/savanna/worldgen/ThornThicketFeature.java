package com.antcolonies.savanna.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.lily.GrownLilyBlock;
import com.antcolonies.savanna.block.lily.LilyRoom;
import com.antcolonies.savanna.block.plant.WoodlandBushBlock;
import com.antcolonies.savanna.block.plant.WoodlandFlowerBlock;
import com.antcolonies.savanna.block.plant.WoodlandPlant;
import com.antcolonies.savanna.registry.GroundBlocks;
import com.antcolonies.savanna.registry.WoodlandPlantBlocks;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Puts the red thornveld's thorn bushes where {@link ThornThickets} says ({@code docs/plans/red-thornveld.md}, step 3), once for each
 * chunk, after its ground, grass, mopanes and the raisin bushes. The rule knows only the place; here the ground as it lies has its say: a
 * bush wants its 9 columns at one height on red, pebbly or ochre earth or turf, {@link WoodlandPlantFeature#GAP} blocks from water, mud
 * and sand and from bushes of other kinds, {@link RaisinBushFeature#TREE_FOOT_CLEAR} from a tree's foot, and no spider's or warthogs'
 * burrow or wallow in its chunk. Each grown one is at its own point of its round, so about a third of the black thorns are in white flower; a few
 * are young. A flame lily is put only where a grown bush stands beside it for it to climb.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public class ThornThicketFeature extends Feature<NoneFeatureConfiguration> {
    /** What new land laid since the server started, and the time it took (written to the log when it stops). */
    private static final AtomicInteger CHUNKS = new AtomicInteger(), BLACK_THORNS = new AtomicInteger(), SICKLES = new AtomicInteger(), LILIES = new AtomicInteger(),
            MISSED = new AtomicInteger();
    private static final AtomicLong TOOK = new AtomicLong();

    public ThornThicketFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        var sampler = level.getLevel().getChunkSource().randomState().sampler();
        if (Drylands.Corners.intoThornveld(sampler, x0, z0).most() <= 0 || BoulderFeature.dug(level, x0 >> 4, z0 >> 4)) {
            return false;
        }
        long from = System.nanoTime();
        int laid = lay(level, context.random(), level.getSeed(), x0, z0, (x, z) -> Drylands.intoThornveld(sampler, x, z), offTheTrees(RaisinBushFeature.near(level, x0, z0)), false);
        CHUNKS.incrementAndGet();
        TOOK.addAndGet(System.nanoTime() - from);
        return laid > 0;
    }

    /** The columns of new land a bush may root in: off the trunks, and off a baobab's bare apron. */
    static RaisinBushFeature.Area offTheTrees(RaisinBushFeature.Near near) {
        List<RaisinBushFeature.Tree> baobabs = near.trees().stream().filter(t -> ThornveldTrees.bare(t.kind()) > RaisinBushFeature.TREE_FOOT_CLEAR).toList();
        return baobabs.isEmpty() ? near.kept() : (x, z) -> near.kept().in(x, z)
                && baobabs.stream().allMatch(t -> Math.hypot(x - t.foot().getX(), z - t.foot().getZ()) >= ThornveldTrees.bare(t.kind()));
    }

    /**
     * The thickets' bushes and lilies in the chunk whose corner is {@code x0, z0}, {@code into} blocks inside the thornveld, on the columns
     * {@code kept}; how many plants. {@code anyLand}: not only in the thornveld's own biome (the command's and the tests' way in).
     */
    public static int lay(WorldGenLevel level, RandomSource random, long seed, int x0, int z0, Drylands.Corners.Into into, RaisinBushFeature.Area kept, boolean anyLand) {
        List<ThornThickets.Plant> all = ThornThickets.round(seed, x0, z0, 2 + WoodlandPlantFeature.GAP, into), here = new ArrayList<>();
        for (ThornThickets.Plant p : all) {
            if (p.x() >= x0 && p.x() < x0 + 16 && p.z() >= z0 && p.z() < z0 + 16) {
                here.add(p);
            }
        }
        if (here.isEmpty()) {
            return 0;
        }
        WoodlandPlantFeature.Wet wet = WoodlandPlantFeature.Wet.read(level, x0, z0);
        RaisinBushFeature.Area ours = (x, z) -> all.stream().anyMatch(p -> p.x() == x && p.z() == z);
        int laid = 0;
        for (ThornThickets.Plant p : here) {
            boolean bush = p.kind() != ThornThickets.Kind.FLAME_LILY;
            BlockPos feet = WoodlandPlantFeature.feet(level, p.x(), p.z());
            boolean room = !wet.wet(p.x(), p.z(), 1 + WoodlandPlantFeature.GAP) && (!bush || kept.in(p.x(), p.z()))
                    && (anyLand || level.getBiome(feet).is(Drylands.RED_THORNVELD)) && (!bush || !WoodlandPlantFeature.otherBushNear(level, feet, ours));
            if (room && put(level, random, feet, p.kind())) {
                laid++;
                (bush ? p.kind() == ThornThickets.Kind.BLACK_THORN ? BLACK_THORNS : SICKLES : LILIES).incrementAndGet();
            } else if (bush) {
                MISSED.incrementAndGet();
            }
        }
        return laid;
    }

    /** Puts one plant at feet if the ground there has room for it: a bush at any point of its round, a flame lily only as a climber. */
    public static boolean put(WorldGenLevel level, RandomSource random, BlockPos feet, ThornThickets.Kind kind) {
        WoodlandPlant plant = switch (kind) {
            case BLACK_THORN -> WoodlandPlant.BLACK_THORN;
            case SICKLE_BUSH -> WoodlandPlant.SICKLE_BUSH;
            case FLAME_LILY -> WoodlandPlant.FLAME_LILY;
        };
        if (WoodlandPlantBlocks.of(plant).grown().get() instanceof WoodlandBushBlock grown) {
            return WoodlandPlantFeature.flat(level, feet, ThornThicketFeature::soil) && WoodlandPlantFeature.put(level, random, feet, grown,
                    grown.at(grown.defaultBlockState().setValue(WoodlandBushBlock.SHAPE3, random.nextInt(3))
                            .setValue(GrownLilyBlock.FACING, Direction.from2DDataValue(random.nextInt(4))), WoodlandPlantFeature.roundStage(plant, random)));
        }
        WoodlandFlowerBlock grown = (WoodlandFlowerBlock) WoodlandPlantBlocks.of(plant).grown().get();
        LilyRoom.Choice choice = LilyRoom.chooseNew(level, feet, grown, random);
        return soil(level.getBlockState(feet.below())) && choice.form() == LilyRoom.climbingForm(grown.species())
                && WoodlandPlantFeature.put(level, random, feet, grown, grown.at(LilyRoom.apply(grown.defaultBlockState(), choice), WoodlandPlantFeature.roundStage(plant, random)));
    }

    private static boolean soil(BlockState ground) {
        return WoodlandPlantFeature.plainSoil(ground) || GroundBlocks.openRed(ground);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        if (CHUNKS.get() > 0) {
            SavannaMod.LOGGER.info("[thorn thickets] new land this sitting: {} chunks of red thornveld; {} black thorns, {} sickle bushes, {} flame lilies; {} bushes found no room; {} ms a chunk",
                    CHUNKS.get(), BLACK_THORNS.get(), SICKLES.get(), LILIES.get(), MISSED.get(), String.format("%.2f", TOOK.get() / 1e6 / CHUNKS.get()));
        }
        for (AtomicInteger n : new AtomicInteger[] {CHUNKS, BLACK_THORNS, SICKLES, LILIES, MISSED}) {
            n.set(0);
        }
        TOOK.set(0);
    }
}
