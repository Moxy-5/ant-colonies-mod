package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * The drylands (the user, 2026-12-12; {@code docs/plans/dry-savanna.md}, "Step 1, as built"): a savanna is wet on one
 * side and dry on the other, by Minecraft's humidity noise. The wet side is the woodland as it was, with its rivers
 * and floodplains; through the open woodland the rivers narrow, shallow and end; the dry savanna, the bigger half, has
 * no river at all, its ground level plain where one would have run.
 *
 * <p>The real thing (the ant nerd's half): in the dry savannas of southern and eastern Africa most of the land lies far
 * from any river that runs all year, and the rivers that do reach it lose their water into the ground and end
 * (the Okavango ends in a delta in the Kalahari; many smaller rivers simply stop). The user did not want empty sand
 * beds (real ones fill with sand and soil, and an empty channel looks made in the game), so here the land is filled.
 *
 * <p>This is the one place that answers how dry a spot is:
 * <ul>
 * <li><b>The rivers</b> ({@link #riverDryness}, {@link #moved}, {@link RiversEnd}): Minecraft's rivers run where its
 *     weirdness noise crosses zero, and the land and the biomes both read that noise. So the noise itself is moved away
 *     from zero where the savanna is dry: nothing else has to know, and the water and the river's biome always agree.</li>
 * <li><b>The lands' names</b> ({@link #DRY_TO}, {@link #WOOD_FROM}; cut in {@link SavannaRegion}): dry savanna, open
 *     woodland, woodland (Minecraft's own savanna biome).</li>
 * <li><b>The dryness number</b> ({@link #dryness}): 0 deep woodland to 1 deep dry land, a long smooth fade (about 220
 *     blocks at the humidity's usual slope) for everything that thins or thickens over it: trees, grass, bare ground,
 *     the animals' likings. Nothing reads it yet (step 1 is the map alone).</li>
 * </ul>
 */
public final class Drylands {
    public static final ResourceKey<Biome> DRY_SAVANNA = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "dry_savanna"));
    public static final ResourceKey<Biome> OPEN_WOODLAND = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "open_woodland"));

    /**
     * Where the rivers end, by the humidity: gone at {@link #RIVERS_END} or less, whole from {@link #RIVERS_FULL}, a
     * smooth step between. The same two numbers as the land's data ({@code tools/flat_savannas/flat_json.py}; a build
     * check, {@code DrylandsTest}, reads the written file against them). My picks from the four map seeds
     * ({@code node tools/drylands/tune.js <folder> ends 0}): the dry savanna 60 percent of a savanna, the woodland with
     * the open woodland 26, river and floodplain 13; a typical savanna 3,140 blocks across.
     */
    public static final float RIVERS_END = -0.02F, RIVERS_FULL = 0.12F;
    /**
     * How far inside a savanna's two temperature edges ({@link SavannaRegion#SHAPE}) the rivers are still whole, fading
     * to the humidity's rule over it (about 60 blocks): nothing outside a savanna changes, and a river that comes in
     * from the plains or the desert runs a little way into the dry savanna and ends there.
     */
    public static final float EDGE = 0.02F;
    /** The lands' names by the humidity: dry savanna under the first, woodland from the second, open woodland between. */
    public static final float DRY_TO = 0.02F, WOOD_FROM = 0.14F;
    /**
     * The dryness number's fade: 1 at {@link #DRIEST} or less, 0 from {@link #WETTEST}. Three times as long as the
     * rivers' own step and laid over it (Astra's review, 2026-12-12: the trees thin over a long stretch, the rivers end
     * over a short part of it), so the woodland's edge has begun to thin (0.2) and the dry savanna's edge still holds
     * some trees (0.6). My picks, to tune when the trees read it (step 3).
     */
    public static final float DRIEST = -0.16F, WETTEST = 0.26F;

    /** A river's valley is weirdness within a third of zero ("peaks and valleys" under 0). */
    static final double VALLEY = 1.0 / 3.0;

    /** True while the running world is a Large Biomes world (set with {@link FlatSavanna}'s whole-world flag). */
    private static volatile boolean largeWorld;

    private Drylands() {
    }

    /** For the tests' made-up Large Biomes land (set back in a finally). */
    public static void setLargeWorld(boolean on) {
        largeWorld = on;
    }

    public static boolean largeWorld() {
        return largeWorld;
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** How far the rivers are gone at a humidity inside a savanna: 0 whole, 1 gone (the data's spline, as a sum). */
    public static double riverDryness(double humidity) {
        return 1 - smooth((humidity - RIVERS_END) / (RIVERS_FULL - RIVERS_END));
    }

    /**
     * The weirdness after the rivers ended: inside a valley it is moved away from zero, so the valley's depth ("peaks
     * and valleys", 3 times the distance from zero less 1) is what it was times {@code 1 - dry}. Outside a valley, and
     * where nothing is dry, the weirdness itself.
     */
    public static double moved(double weirdness, double dry) {
        double a = Math.abs(weirdness);
        if (dry <= 0 || a >= VALLEY) {
            return weirdness;
        }
        double m = a + Math.min(1, dry) * (VALLEY - a);
        return weirdness < 0 ? -m : m;
    }

    /**
     * Where a river's edge lies after: an edge at weirdness {@code half} from zero on wet land (the river's or the
     * floodplain's half width, {@link SavannaRegion#RIVER_HALF}) lies this far from zero in the noise as it was; 0 once
     * the band is gone (the offline tuner's rule, {@code tools/drylands/tune.js}).
     */
    public static double narrowed(double half, double dry) {
        return dry >= 1 ? 0 : Math.max(0, (half - dry * VALLEY) / (1 - dry));
    }

    /** The dryness number at a humidity: 0 deep woodland to 1 deep dry land. */
    public static double dryness(double humidity) {
        return 1 - smooth((humidity - DRIEST) / (WETTEST - DRIEST));
    }

    /** The dryness number at a spot, by the world's own humidity noise. */
    public static double dryness(Climate.Sampler sampler, int x, int z) {
        return dryness(sampler.humidity().compute(new DensityFunction.SinglePointContext(x, 0, z)));
    }

    public static double dryness(ServerLevel level, BlockPos pos) {
        return dryness(level.getChunkSource().randomState().sampler(), pos.getX(), pos.getZ());
    }

    /**
     * The weirdness as Minecraft's noise gives it, before the rivers ended: for whoever reads the shape of a river's
     * middle line from the noise's slopes ({@link RiverBends}; the moved noise jumps across the line where a river is
     * narrowed). The world's own weirdness when it is not ours (another mod's land recipe).
     */
    public static DensityFunction rawWeirdness(DensityFunction weirdness) {
        DensityFunction f = weirdness;
        for (int depth = 0; depth < 8; depth++) {
            if (f instanceof RiversEnd ends) {
                return ends.ridges();
            } else if (f instanceof FlatSavanna.Shared shared) {
                f = shared.argument();
            } else if (f instanceof DensityFunctions.MarkerOrMarked marked) {
                f = marked.wrapped();
            } else {
                break;
            }
        }
        return weirdness;
    }

    /**
     * {@code antcolonies:rivers_end}: Minecraft's weirdness ({@code ridges}) moved by the river dryness
     * ({@link #moved}). It holds the dryness of both world sizes, as Minecraft's Large Biomes worlds share one weirdness
     * with normal ones while their climate is another noise; the running world's is the one wired in and read.
     */
    public record RiversEnd(DensityFunction ridges, DensityFunction dryness, DensityFunction drynessLarge) implements DensityFunction {
        static final KeyDispatchDataCodec<RiversEnd> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(RiversEnd::ridges),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("dryness").forGetter(RiversEnd::dryness),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("dryness_large").forGetter(RiversEnd::drynessLarge))
                .apply(i, RiversEnd::new)));

        private DensityFunction here() {
            return largeWorld ? drynessLarge : dryness;
        }

        /** A thread's last answer: whose, where and what. */
        private static final class Last {
            RiversEnd of;
            int x, z;
            double value;
        }

        private static final ThreadLocal<Last> LAST = ThreadLocal.withInitial(Last::new);

        /**
         * Only a valley is moved, so outside one (about 4 spots in 10) the dryness, three more noises, is never read.
         *
         * <p>The last column's answer is kept (per thread; the weirdness has no height in it): Minecraft's land-height
         * curves read the weirdness at dozens of places for one spot, and nothing else keeps it where no chunk is being
         * made (a single biome read, a ground height's look round a spot for the water table). Measured 2026-12-12
         * without it: a ground height in savanna 3.5 ms (2.4 before the rivers ended), a biome read 0.08 ms (0.05).
         */
        @Override
        public double compute(FunctionContext context) {
            Last last = LAST.get();
            int x = context.blockX(), z = context.blockZ();
            if (last.of == this && last.x == x && last.z == z) {
                return last.value;
            }
            double weirdness = ridges.compute(context);
            double value = Math.abs(weirdness) >= VALLEY ? weirdness : moved(weirdness, here().compute(context));
            last.of = this;
            last.x = x;
            last.z = z;
            last.value = value;
            return value;
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            provider.fillAllDirectly(array, this);
        }

        /** Wired with the running world's dryness alone, so the other size's noise is never worked out. */
        @Override
        public DensityFunction mapAll(Visitor visitor) {
            DensityFunction dry = here().mapAll(visitor);
            return visitor.apply(new RiversEnd(ridges.mapAll(visitor), dry, dry));
        }

        @Override
        public double minValue() {
            return Math.min(ridges.minValue(), -VALLEY);
        }

        @Override
        public double maxValue() {
            return Math.max(ridges.maxValue(), VALLEY);
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }
}
