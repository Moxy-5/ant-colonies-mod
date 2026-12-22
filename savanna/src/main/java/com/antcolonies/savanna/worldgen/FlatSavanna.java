package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.SavannaMod;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Flat savannas (the user, 2026-11-07; {@code docs/DESIGN.md}, "Flat savannas"): real savanna is flat to gently
 * rolling plain, Minecraft's is hill country. The land is shaped in data, two of Minecraft's own terrain numbers
 * overridden where the climate is the savanna's ({@code data/minecraft/worldgen/density_function/overworld/erosion.json}
 * and {@code ridges_folded.json}, the mask in {@code data/antcolonies/worldgen/density_function/.../savanna_flatness.json}).
 *
 * <p>This class is the one piece data cannot do: in a single-biome savanna world (the user's test worlds) the climate
 * says "savanna" only in patches, but every block of land is savanna, so the whole world must be flat. The density
 * function {@code antcolonies:whole_savanna} wraps the climate mask and answers 1 everywhere while such a world runs.
 */
@EventBusSubscriber(modid = SavannaMod.MODID)
public final class FlatSavanna {
    public static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTION_TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, SavannaMod.MODID);

    static {
        DENSITY_FUNCTION_TYPES.register("whole_savanna", () -> WholeSavanna.CODEC.codec());
        DENSITY_FUNCTION_TYPES.register("shared", () -> Shared.CODEC.codec());
        DENSITY_FUNCTION_TYPES.register("kept", () -> Kept.CODEC.codec());
        DENSITY_FUNCTION_TYPES.register("rivers_end", () -> Drylands.RiversEnd.CODEC.codec()); // the drylands, 2026-12-12
        DENSITY_FUNCTION_TYPES.register("highland_rise", () -> Highland.Rise.CODEC.codec()); // the highland, 2026-12-18
        DENSITY_FUNCTION_TYPES.register("highland_raise", () -> Highland.Raise.CODEC.codec());
        DENSITY_FUNCTION_TYPES.register("highland_cut", () -> Highland.Cut.CODEC.codec());
        DENSITY_FUNCTION_TYPES.register("steppes", () -> Steppes.Source.CODEC.codec()); // whole steppes, 2026-12-17
        DENSITY_FUNCTION_TYPES.register("steppe_mark", () -> Steppes.Mark.CODEC.codec());
    }

    /** True while the running world is one biome, a savanna: the mask is 1 everywhere. */
    private static volatile boolean wholeWorld;
    /** Goes up when the kind of world changes, so no {@link Kept} answers with a number of the kind before. */
    private static volatile int kindOfWorld;

    private FlatSavanna() {
    }

    /** For the tests' made-up single-biome land (set back in a finally). */
    public static void setWholeWorld(boolean on) {
        wholeWorld = on;
        kindOfWorld++;
    }

    public static boolean wholeWorld() {
        return wholeWorld;
    }

    /** Before any land is made: is the overworld one biome, a savanna? */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        wholeWorld = isSingleBiomeSavanna(event.getServer());
        Drylands.setLargeWorld(isOverworld(event.getServer(), net.minecraft.world.level.levelgen.NoiseGeneratorSettings.LARGE_BIOMES));
        Highland.setOff(isOverworld(event.getServer(), net.minecraft.world.level.levelgen.NoiseGeneratorSettings.AMPLIFIED));
        Steppes.setSeed(event.getServer().getWorldData().worldGenOptions().seed());
        kindOfWorld++;
        if (wholeWorld) {
            SavannaMod.LOGGER.info("[flat savannas] single-biome savanna world: the whole world is flattened");
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        wholeWorld = false;
        Drylands.setLargeWorld(false);
        Highland.setOff(false);
        kindOfWorld++;
    }

    private static boolean isSingleBiomeSavanna(MinecraftServer server) {
        return server.registryAccess().registry(Registries.LEVEL_STEM)
                .map(stems -> stems.get(LevelStem.OVERWORLD))
                .map(stem -> stem.generator().getBiomeSource() instanceof FixedBiomeSource fixed
                        && fixed.possibleBiomes().stream().allMatch(b -> b.is(BiomeTags.IS_SAVANNA)))
                .orElse(false);
    }

    /** Whether the overworld's land is this recipe of Minecraft's (Large Biomes: its climate is another noise, {@link Drylands.RiversEnd}). */
    private static boolean isOverworld(MinecraftServer server, net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.NoiseGeneratorSettings> recipe) {
        return server.registryAccess().registry(Registries.LEVEL_STEM)
                .map(stems -> stems.get(LevelStem.OVERWORLD))
                .map(stem -> stem.generator() instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise
                        && noise.generatorSettings().is(recipe))
                .orElse(false);
    }

    /**
     * {@code antcolonies:shared} (savanna loading, round 2, {@code docs/plans/savanna-loading-2.md}): its argument,
     * unchanged, worked out exactly as before. Only the wiring is quicker.
     *
     * <p>Why: before Minecraft works out a ground height for land not made yet (or a whole chunk), it wires up its land
     * recipe afresh ({@code NoiseChunk}'s {@code mapAll}). That walks the recipe as a tree: a part used in ten places is
     * rebuilt ten times, and every rebuilt part is looked up in a table (hashed) to find it was already there. The flat
     * savanna's parts (the savanna mask, its erosion, peaks and floodplain) sit inside Minecraft's land-height curves at
     * dozens of places, so since the flat savannas a ground height took about 7.5 ms (was 2.5), 4 parts in 5 of it wiring.
     * Wrapped in this, a part is wired once per wiring and the same wired part handed to every place that uses it: the
     * very object Minecraft's own table would have handed back, so the wired recipe, and the land, are the same.
     *
     * <p>Remembered per thread (land is made on several at once): the last wiring ({@code Visitor}) seen and, for it,
     * each part's answer. One memory per thread for every part ({@link #WIRING}), cleared when a new wiring starts, so
     * at most one wiring per thread is held. (Until 2026-11-16 each part kept its own per-thread memory; the wired copies
     * made their own too, and as a thread's memory of a copy held the copy's own wiring, none was ever let go: every
     * ground height worked out kept its whole wiring, about 5 KB, for as long as the thread lived, BUGS 222.)
     */
    public static final class Shared implements DensityFunction {
        static final KeyDispatchDataCodec<Shared> CODEC = KeyDispatchDataCodec.of(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").xmap(Shared::new, Shared::argument));
        /**
         * For the speed tests only: true wires every use afresh, as Minecraft does (the same land, only slower); the flight
         * run's "before" ({@code tools/flight.sh ... old}, system property {@code antcolonies.landWiringOld}).
         */
        public static volatile boolean off = Boolean.getBoolean("antcolonies.landWiringOld");

        /** A thread's memory: the wiring it is in and each part's wired answer in it (by the part itself, not equality). */
        private static final class Wiring {
            Visitor visitor;
            final java.util.IdentityHashMap<Shared, DensityFunction> wired = new java.util.IdentityHashMap<>();
        }

        private static final ThreadLocal<Wiring> WIRING = ThreadLocal.withInitial(Wiring::new);

        private final DensityFunction argument;
        private final int hash;

        public Shared(DensityFunction argument) {
            argument = Kept.under(argument);
            this.argument = argument;
            this.hash = argument.hashCode() * 31 + 11;
        }

        public DensityFunction argument() {
            return argument;
        }

        @Override
        public double compute(FunctionContext context) {
            return argument.compute(context);
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            argument.fillArray(array, provider);
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            if (off) {
                return visitor.apply(new Shared(argument.mapAll(visitor)));
            }
            Wiring memory = WIRING.get();
            if (memory.visitor != visitor) {
                memory.visitor = visitor;
                memory.wired.clear();
            }
            DensityFunction known = memory.wired.get(this);
            if (known != null) {
                return known;
            }
            DensityFunction result = visitor.apply(new Shared(argument.mapAll(visitor)));
            if (memory.visitor != visitor) {
                // another wiring ran inside this one (and cleared the memory): start this one's memory again
                memory.visitor = visitor;
                memory.wired.clear();
            }
            memory.wired.put(this, result);
            return result;
        }

        @Override
        public double minValue() {
            return argument.minValue();
        }

        @Override
        public double maxValue() {
            return argument.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }

        /** Equal when they wrap equal parts, as Minecraft's own parts are (its wiring shares equal parts). */
        @Override
        public boolean equals(Object other) {
            return other == this || other instanceof Shared s && s.hash == hash && s.argument.equals(argument);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    /**
     * {@code antcolonies:kept} (savanna loading, round 3): its argument, unchanged, remembering its answer for the last
     * column asked, per thread. {@link Shared} puts one just inside every {@code flat_cache} it holds, by itself.
     *
     * <p>Why: {@code flat_cache} says "this part has no height in it, keep it for the column", but Minecraft keeps it only
     * for the columns of a chunk being made. A single biome read (the spawn search, the strongholds, every structure's
     * place), a ground height's look round a spot, and a chunk's look past its own edge for the water table each worked
     * out every part again at every place Minecraft's land-height curves read it: one biome read worked out the same
     * handful of climate noises dozens of times over.
     *
     * <p>Only ever inside a {@code flat_cache}, so only for a part with no height in it: where a chunk is being made
     * Minecraft's own table answers in front of this one, and past its edge, where Minecraft's table steps aside, this one
     * does. The answer kept is the argument's own for that very block, so nothing is rounded and the land is the same.
     *
     * <p>One memory a thread, a place in it for each part of the recipe (every wired copy of a part uses the same place), holding
     * numbers alone: a wiring is known by its number, never held on to, so none outlives its use (BUGS 222).
     */
    public static final class Kept implements DensityFunction {
        static final KeyDispatchDataCodec<Kept> CODEC = KeyDispatchDataCodec.of(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").xmap(Kept::new, Kept::argument));
        /** Places in a thread's memory; the recipe has about 25 such parts a world size, so two seldom share one (they would only forget sooner). */
        private static final int PLACES = 64;
        private static final java.util.concurrent.atomic.AtomicInteger PARTS = new java.util.concurrent.atomic.AtomicInteger();
        private static final java.util.concurrent.atomic.AtomicLong COPIES = new java.util.concurrent.atomic.AtomicLong();

        private static final class Memory {
            final long[] copy = new long[PLACES], column = new long[PLACES];
            final int[] kind = new int[PLACES];
            final double[] value = new double[PLACES];
        }

        private static final ThreadLocal<Memory> MEMORY = ThreadLocal.withInitial(Memory::new);

        private final DensityFunction argument;
        private final int hash, place;
        private final long copy = COPIES.incrementAndGet(); // (from 1: an empty place is nobody's)

        public Kept(DensityFunction argument) {
            this(argument, PARTS.getAndIncrement() & PLACES - 1);
        }

        private Kept(DensityFunction argument, int place) {
            this.argument = argument;
            this.hash = argument.hashCode() * 31 + 13;
            this.place = place;
        }

        /** A {@code flat_cache} with its inside kept; anything else as it is. (A part written out in the data comes in Minecraft's wrapper for names, without one.) */
        static DensityFunction under(DensityFunction part) {
            DensityFunction f = part;
            while (f instanceof DensityFunctions.HolderHolder named && named.function() instanceof Holder.Direct) {
                f = named.function().value();
            }
            return f.getClass() == FLAT && f instanceof DensityFunctions.MarkerOrMarked flat && !(flat.wrapped() instanceof Kept)
                    && "flat_cache".equals(((StringRepresentable) (Object) flat.type()).getSerializedName()) ? DensityFunctions.flatCache(new Kept(flat.wrapped())) : part;
        }

        /** Minecraft's own note "keep this" as the data gives it (not what a chunk's wiring puts in its place). */
        private static final Class<?> FLAT = DensityFunctions.flatCache(DensityFunctions.zero()).getClass();

        public DensityFunction argument() {
            return argument;
        }

        @Override
        public double compute(FunctionContext context) {
            Memory memory = MEMORY.get();
            int kind = kindOfWorld;
            long column = (long) context.blockX() << 32 | context.blockZ() & 0xFFFFFFFFL;
            if (memory.copy[place] == copy && memory.column[place] == column && memory.kind[place] == kind) {
                return memory.value[place];
            }
            double value = argument.compute(context);
            memory.copy[place] = copy;
            memory.column[place] = column;
            memory.kind[place] = kind;
            memory.value[place] = value;
            return value;
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            argument.fillArray(array, provider);
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Kept(argument.mapAll(visitor), place));
        }

        @Override
        public double minValue() {
            return argument.minValue();
        }

        @Override
        public double maxValue() {
            return argument.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }

        /** Equal when they wrap equal parts, as {@link Shared}. */
        @Override
        public boolean equals(Object other) {
            return other == this || other instanceof Kept k && k.hash == hash && k.argument.equals(argument);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    /** {@code antcolonies:whole_savanna}: its argument (the climate mask), or 1 in a single-biome savanna world. */
    public record WholeSavanna(DensityFunction argument) implements DensityFunction {
        static final KeyDispatchDataCodec<WholeSavanna> CODEC = KeyDispatchDataCodec.of(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").xmap(WholeSavanna::new, WholeSavanna::argument));

        @Override
        public double compute(FunctionContext context) {
            return wholeWorld ? 1.0 : argument.compute(context);
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            if (wholeWorld) {
                java.util.Arrays.fill(array, 1.0);
            } else {
                argument.fillArray(array, provider);
            }
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new WholeSavanna(argument.mapAll(visitor)));
        }

        @Override
        public double minValue() {
            return Math.min(argument.minValue(), 1.0);
        }

        @Override
        public double maxValue() {
            return Math.max(argument.maxValue(), 1.0);
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }
}
