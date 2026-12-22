package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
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
 *     the animals' likings.</li>
 * <li><b>The deadwood flats</b> ({@link #DEADWOOD_FLATS}, {@link #intoFlats}): the driest heart of the dry savanna, and
 *     how many blocks inside it a spot lies.</li>
 * <li><b>The red thornveld</b> ({@link #RED_THORNVELD}, {@link #intoThornveld}): the dry savanna's hot side, the same way.</li>
 * <li><b>The rocky steppe</b> ({@link #ROCKY_STEPPE}, {@link #intoSteppe}): whole lands of their own, each at a place chosen for it
 *     ({@link Steppes}); the other lands stop at its edge, whatever the climate there, and inside one it is dry.</li>
 * </ul>
 */
public final class Drylands {
    public static final ResourceKey<Biome> DRY_SAVANNA = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "dry_savanna"));
    public static final ResourceKey<Biome> OPEN_WOODLAND = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "open_woodland"));
    /** The driest heart of the dry savanna: bare hardpan and dead trees ({@code docs/plans/deadwood-flats.md}). */
    public static final ResourceKey<Biome> DEADWOOD_FLATS = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "deadwood_flats"));
    /** The dry savanna's hot side: red earth, winding trails and thorn thickets ({@code docs/plans/red-thornveld.md}). */
    public static final ResourceKey<Biome> RED_THORNVELD = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "red_thornveld"));
    /** A whole land of its own, placed ({@link Steppes}): silver turf over flat granite, and the kopjes' country ({@code docs/plans/whole-steppes.md}). */
    public static final ResourceKey<Biome> ROCKY_STEPPE = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "rocky_steppe"));
    /** The rocky steppe's rivers: only their water and what lies close by it, put there with them ({@link SteppeRiverCarver}); no climate has it. */
    public static final ResourceKey<Biome> STEPPE_RIVER = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "steppe_river"));
    /** The lands with straw turf and our own gold grass: the dry savanna, and the deadwood flats, the red thornveld and the rocky steppe in it. */
    public static final TagKey<Biome> DRYLANDS = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "drylands"));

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

    /**
     * Where the deadwood flats lie: humidity under {@link #FLATS_TO}, the temperature at least {@link #FLATS_EDGE}
     * inside a savanna's two edges ({@link SavannaRegion#SHAPE}) and the land this far from the sea ({@link #FLATS_FROM},
     * continentalness). So they always lie inside a dry savanna, never against a forest, a desert or a beach. My picks
     * from the four map seeds (2026-12-13, {@code docs/plans/deadwood-flats.md}): about 14 percent of the dry savanna,
     * each flat about 700 blocks across.
     */
    public static final float FLATS_TO = -0.32F, FLATS_EDGE = 0.04F, FLATS_FROM = -0.08F;
    /**
     * Where the red thornveld lies: the dry savanna (humidity under {@link #DRY_TO}) where the temperature is over
     * {@link #THORNS_HOT}, but for its driest part, humidity under {@link #THORNS_FROM}, so gold grass always lies between
     * it and the deadwood flats. My picks from the four map seeds (2026-12-14, {@code docs/plans/red-thornveld.md}): a
     * quarter of the drylands, a typical stretch about 820 blocks across, the gold plains still the most of them (61
     * percent). The real red bushveld lies on the Kalahari's side of the savanna too.
     */
    public static final float THORNS_HOT = 0.30F, THORNS_FROM = -0.24F;
    /** How far outside a steppe's edge the savanna's own rivers end and the land is as dry as inside it, in blocks. */
    public static final double STEPPE_DRY = 60;
    /** {@link #intoFlats}, {@link #intoThornveld} and {@link #intoSteppe} stop counting here, in blocks, either way. */
    public static final double DEEP = 64;
    /** So far past a land's humidity limit no steepness the climate has brings its border within reach: one noise read answers. */
    private static final float FAR_OFF = 0.12F;
    /** How far off the climate is looked at to tell how steep it is, and the least steepness counted (a block). */
    private static final int REACH = 24;
    private static final double LEAST_SLOPE = 1.0e-4;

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

    /** The dryness number at a spot, by the world's own humidity noise; dry in a steppe, wherever it stands. */
    public static double dryness(Climate.Sampler sampler, int x, int z) {
        double dry = dryness(sampler.humidity().compute(new DensityFunction.SinglePointContext(x, 0, z)));
        Steppes steppes = dry >= 1 ? null : Steppes.of(sampler);
        return steppes == null ? dry : Math.max(dry, nearSteppe(steppes.into(x, z)));
    }

    /** How much a spot is a steppe's for the rivers and the dryness: 1 inside one, fading to 0 over {@link #STEPPE_DRY} blocks outside. */
    static double nearSteppe(double into) {
        return smooth((into + STEPPE_DRY) / STEPPE_DRY);
    }

    /** A land's own count of blocks inside it, cut off at a steppe's edge: the steppe stands over whatever the climate says. */
    private static double offSteppe(Climate.Sampler sampler, int x, int z, double into) {
        if (into <= -DEEP) {
            return into;
        }
        Steppes steppes = Steppes.of(sampler);
        return steppes == null ? into : Math.max(-DEEP, Math.min(into, -steppes.into(x, z)));
    }

    public static double dryness(ServerLevel level, BlockPos pos) {
        return dryness(level.getChunkSource().randomState().sampler(), pos.getX(), pos.getZ());
    }

    /**
     * About how many blocks inside the deadwood flats a spot lies: 0 on their border, under 0 outside, from
     * -{@link #DEEP} to {@link #DEEP}. For each of the three things that bound them ({@link #FLATS_TO}) it is
     * how far the climate is past its number over how steep it is here; the nearest border counts. The one number all
     * that fades over a flat's edge reads: the ground, the grass, the mounds.
     *
     * <p>The steepness is the most the climate changes over {@link #REACH} blocks any one way, so the middle of a small
     * hollow, flat on its own spot, is not taken for deep inside. Whether a spot <em>is</em> in the flats is its biome's
     * to say (a plateau, or another mod's land, may lie where this number says flats).
     */
    public static double intoFlats(Climate.Sampler sampler, int x, int z) {
        double humidity = at(sampler.humidity(), x, z);
        if (humidity > FLATS_TO + FAR_OFF) {
            return -DEEP; // (nearly everywhere: one noise read)
        }
        double dry = blocks(sampler.humidity(), x, z, humidity, FLATS_TO - humidity);
        double temperature = at(sampler.temperature(), x, z);
        double warm = blocks(sampler.temperature(), x, z, temperature, Math.min(
                temperature - (SavannaRegion.SHAPE.warmFrom() + FLATS_EDGE), SavannaRegion.SHAPE.warmTo() - FLATS_EDGE - temperature));
        double inland = at(sampler.continentalness(), x, z);
        return offSteppe(sampler, x, z, Math.min(Math.min(dry, warm), blocks(sampler.continentalness(), x, z, inland, inland - FLATS_FROM)));
    }

    public static double intoFlats(ServerLevel level, BlockPos pos) {
        return intoFlats(level.getChunkSource().randomState().sampler(), pos.getX(), pos.getZ());
    }

    /** About how many blocks inside the red thornveld a spot lies, as {@link #intoFlats} counts them. */
    public static double intoThornveld(Climate.Sampler sampler, int x, int z) {
        double humidity = at(sampler.humidity(), x, z);
        if (humidity < THORNS_FROM - FAR_OFF || humidity > DRY_TO + FAR_OFF) {
            return -DEEP;
        }
        double temperature = at(sampler.temperature(), x, z);
        double hot = blocks(sampler.temperature(), x, z, temperature, Math.min(temperature - THORNS_HOT, SavannaRegion.SHAPE.warmTo() - temperature));
        return offSteppe(sampler, x, z, Math.min(hot, blocks(sampler.humidity(), x, z, humidity, Math.min(humidity - THORNS_FROM, DRY_TO - humidity))));
    }

    public static double intoThornveld(ServerLevel level, BlockPos pos) {
        return intoThornveld(level.getChunkSource().randomState().sampler(), pos.getX(), pos.getZ());
    }

    /** How many blocks inside a rocky steppe a spot lies ({@link Steppes#into}), from -{@link #DEEP} to {@link #DEEP}; outside where the world has none. */
    public static double intoSteppe(Climate.Sampler sampler, int x, int z) {
        Steppes steppes = Steppes.of(sampler);
        return steppes == null ? -DEEP : Math.max(-DEEP, Math.min(DEEP, steppes.into(x, z)));
    }

    public static double intoSteppe(ServerLevel level, BlockPos pos) {
        return intoSteppe(level.getChunkSource().randomState().sampler(), pos.getX(), pos.getZ());
    }

    private static double at(DensityFunction climate, int x, int z) {
        return climate.compute(new DensityFunction.SinglePointContext(x, 0, z));
    }

    /** How many blocks it is to where {@code climate}, {@code here} at this spot, has changed by {@code margin}. */
    private static double blocks(DensityFunction climate, int x, int z, double here, double margin) {
        double overX = Math.max(Math.abs(at(climate, x + REACH, z) - here), Math.abs(at(climate, x - REACH, z) - here));
        double overZ = Math.max(Math.abs(at(climate, x, z + REACH) - here), Math.abs(at(climate, x, z - REACH) - here));
        return Math.max(-DEEP, Math.min(DEEP, margin / Math.max(LEAST_SLOPE, Math.hypot(overX, overZ) / REACH)));
    }

    /**
     * A number known at the four corners of a chunk and slid between them (one that changes over tens or hundreds of
     * blocks, so a chunk costs four reads of the climate, not 256). {@code c10}: the corner 16 blocks on in x;
     * {@code c01}: in z.
     */
    public record Corners(double c00, double c10, double c01, double c11) {
        /** How many blocks inside a land a column lies, where no world says it: the command's lands, and the tests'. */
        @FunctionalInterface
        public interface Into {
            double at(int x, int z);
        }

        /** The same number all over the chunk. */
        public static Corners all(double value) {
            return new Corners(value, value, value, value);
        }

        /** The chunk's dryness number ({@link Drylands#dryness}), from its first block. */
        public static Corners dryness(Climate.Sampler sampler, int x0, int z0) {
            return new Corners(Drylands.dryness(sampler, x0, z0), Drylands.dryness(sampler, x0 + 16, z0),
                    Drylands.dryness(sampler, x0, z0 + 16), Drylands.dryness(sampler, x0 + 16, z0 + 16));
        }

        /** How far the chunk lies inside the deadwood flats ({@link Drylands#intoFlats}). */
        public static Corners intoFlats(Climate.Sampler sampler, int x0, int z0) {
            return new Corners(Drylands.intoFlats(sampler, x0, z0), Drylands.intoFlats(sampler, x0 + 16, z0),
                    Drylands.intoFlats(sampler, x0, z0 + 16), Drylands.intoFlats(sampler, x0 + 16, z0 + 16));
        }

        /** How far the chunk lies inside the red thornveld ({@link Drylands#intoThornveld}). */
        public static Corners intoThornveld(Climate.Sampler sampler, int x0, int z0) {
            return new Corners(Drylands.intoThornveld(sampler, x0, z0), Drylands.intoThornveld(sampler, x0 + 16, z0),
                    Drylands.intoThornveld(sampler, x0, z0 + 16), Drylands.intoThornveld(sampler, x0 + 16, z0 + 16));
        }

        /** How far the chunk lies inside the rocky steppe ({@link Drylands#intoSteppe}). */
        public static Corners intoSteppe(Climate.Sampler sampler, int x0, int z0) {
            return new Corners(Drylands.intoSteppe(sampler, x0, z0), Drylands.intoSteppe(sampler, x0 + 16, z0),
                    Drylands.intoSteppe(sampler, x0, z0 + 16), Drylands.intoSteppe(sampler, x0 + 16, z0 + 16));
        }

        public double most() {
            return Math.max(Math.max(c00, c10), Math.max(c01, c11));
        }

        public double least() {
            return Math.min(Math.min(c00, c10), Math.min(c01, c11));
        }

        /** The number {@code dx, dz} blocks into the chunk. */
        public double at(int dx, int dz) {
            double tx = dx / 16.0, tz = dz / 16.0;
            return (c00 * (1 - tx) + c10 * tx) * (1 - tz) + (c01 * (1 - tx) + c11 * tx) * tz;
        }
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
            } else if (f instanceof Steppes.Mark mark) {
                f = mark.ridges();
            } else if (f instanceof FlatSavanna.Shared shared) {
                f = shared.argument();
            } else if (f instanceof FlatSavanna.Kept kept) {
                f = kept.argument();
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
    public record RiversEnd(DensityFunction ridges, DensityFunction dryness, DensityFunction drynessLarge, DensityFunction steppes, DensityFunction steppesLarge)
            implements DensityFunction {
        static final KeyDispatchDataCodec<RiversEnd> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(RiversEnd::ridges),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("dryness").forGetter(RiversEnd::dryness),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("dryness_large").forGetter(RiversEnd::drynessLarge),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("steppes").forGetter(RiversEnd::steppes),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("steppes_large").forGetter(RiversEnd::steppesLarge))
                .apply(i, RiversEnd::new)));

        private DensityFunction here() {
            return largeWorld ? drynessLarge : dryness;
        }

        /** How far the savanna's own rivers are gone at a spot: by the humidity, and whole in a steppe and close round it (it has its own river). */
        private double dry(FunctionContext context) {
            double dry = here().compute(context);
            return dry >= 1 ? dry : Math.max(dry, nearSteppe((largeWorld ? steppesLarge : steppes).compute(context)));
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
            double value = Math.abs(weirdness) >= VALLEY ? weirdness : moved(weirdness, dry(context));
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
            DensityFunction dry = here().mapAll(visitor), in = (largeWorld ? steppesLarge : steppes).mapAll(visitor);
            return visitor.apply(new RiversEnd(ridges.mapAll(visitor), dry, dry, in, in));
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
