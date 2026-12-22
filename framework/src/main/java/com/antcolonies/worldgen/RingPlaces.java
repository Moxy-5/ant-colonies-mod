package com.antcolonies.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.ColonyFrameworkMod;
import com.mojang.datafixers.util.Pair;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;

/**
 * The strongholds' places (every structure laid in rings round the world's middle), found one by one instead of all at
 * once ({@code docs/plans/savanna-loading-3.md}; put in by {@code mixin/RingPlacesMixin} and {@code RingPlacementMixin}).
 *
 * <p>Why: at every opening of a world Minecraft looks for all 128 strongholds together, over 400,000 biome reads on every
 * spare thread, and the first thing a new chunk asks is whether it holds one. The first chunks of a new world stood in line
 * behind all of it: for the first two seconds or more the world builder did nothing else.
 *
 * <p>How: a stronghold starts from a rolled spot and is moved to a good biome no farther than {@link #REACH} blocks off. The
 * rolls are made at once, in Minecraft's own order with its own dice, so each search is the very one Minecraft would make. A
 * chunk farther than that from every rolled spot holds none, and is told so without any search; a chunk near one waits for
 * that one search alone. One quiet thread of the lowest priority finds them all in turn meanwhile, so an eye of ender or
 * {@code /locate}, which asks for the whole list, finds it ready as before; asked sooner, what is left is looked for by all the
 * spare threads together, as Minecraft had it.
 */
public final class RingPlaces extends CompletableFuture<List<ChunkPos>> {
    /** What a world's structures say of themselves ({@code mixin/RingPlacesMixin}): the places of one kind laid in rings, or null when Minecraft found them. */
    public interface Holder {
        @Nullable RingPlaces antcolonies$places(ConcentricRingsStructurePlacement placement);
    }

    /** How far Minecraft moves one from its rolled spot, in blocks, and the chunks that can come to (from a chunk's middle). */
    private static final int REACH = 112, CHUNKS = REACH / 16 + 1;

    private final BiomeSource biomes;
    private final Climate.Sampler sampler;
    private final ConcentricRingsStructurePlacement placement;
    private final ChunkPos[] rolled;
    private final RandomSource[] dice;
    /** The places found so far (null: not looked for yet); each is written under its own dice's lock. */
    private final @Nullable ChunkPos[] found;
    private @Nullable Thread quiet;

    /** Minecraft's own rolls ({@code ChunkGeneratorStructureState.generateRingPositions}), number for number. */
    public RingPlaces(BiomeSource biomes, Climate.Sampler sampler, ConcentricRingsStructurePlacement placement, long seed) {
        this.biomes = biomes;
        this.sampler = sampler;
        this.placement = placement;
        int distance = placement.distance(), count = placement.count(), spread = placement.spread(), inRing = 0, ring = 0;
        this.rolled = new ChunkPos[count];
        this.dice = new RandomSource[count];
        this.found = new ChunkPos[count];
        RandomSource random = RandomSource.create();
        random.setSeed(seed);
        double angle = random.nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < count; i++) {
            double far = (double) (4 * distance + distance * ring * 6) + (random.nextDouble() - 0.5) * (double) distance * 2.5;
            rolled[i] = new ChunkPos((int) Math.round(Math.cos(angle) * far), (int) Math.round(Math.sin(angle) * far));
            dice[i] = random.fork();
            angle += (Math.PI * 2) / (double) spread;
            if (++inRing == spread) {
                ring++;
                inRing = 0;
                spread += 2 * spread / (ring + 1);
                spread = Math.min(spread, count - i);
                angle += random.nextDouble() * Math.PI * 2.0;
            }
        }
    }

    /** Finds them all in turn on a quiet thread of its own. */
    public RingPlaces begin() {
        long started = System.nanoTime();
        quiet = new Thread(() -> {
            join();
            ColonyFrameworkMod.LOGGER.info("[ring places] all {} found, quietly, in {} ms", rolled.length, (System.nanoTime() - started) / 1_000_000);
        }, "ring structure places");
        quiet.setDaemon(true);
        quiet.setPriority(Thread.MIN_PRIORITY);
        quiet.start();
        return this;
    }

    /** Whether one lies in this chunk: Minecraft's own answer, with no more looked for than it takes. */
    public boolean in(int x, int z) {
        for (int i = 0; i < rolled.length; i++) {
            if (Math.abs(rolled[i].x - x) <= CHUNKS && Math.abs(rolled[i].z - z) <= CHUNKS) {
                if (found[i] == null) {
                    hurry();
                }
                ChunkPos at = place(i);
                if (at.x == x && at.z == z) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Somebody waits for a place the quiet thread may be at: from now on it gives way to nobody (on a busy PC it hardly gets a turn else). */
    private void hurry() {
        Thread thread = quiet;
        if (thread != null && thread.getPriority() < Thread.NORM_PRIORITY) {
            thread.setPriority(Thread.NORM_PRIORITY);
        }
    }

    private ChunkPos place(int i) {
        synchronized (dice[i]) {
            ChunkPos at = found[i];
            if (at == null) {
                Pair<BlockPos, net.minecraft.core.Holder<Biome>> pair = biomes.findBiomeHorizontal(SectionPos.sectionToBlockCoord(rolled[i].x, 8), 0,
                        SectionPos.sectionToBlockCoord(rolled[i].z, 8), REACH, placement.preferredBiomes()::contains, dice[i], sampler);
                found[i] = at = pair == null ? rolled[i] : new ChunkPos(pair.getFirst());
            }
            return at;
        }
    }

    /** The whole list, in Minecraft's order; what is not found yet is looked for here, by all the spare threads where the game itself waits for it. */
    @Override
    public List<ChunkPos> join() {
        if (!isDone()) {
            if (Thread.currentThread() != quiet) {
                hurry();
                IntStream.range(0, rolled.length).parallel().forEach(this::place);
            }
            List<ChunkPos> all = new ArrayList<>(rolled.length);
            for (int i = 0; i < rolled.length; i++) {
                all.add(place(i));
            }
            complete(all);
        }
        return super.join();
    }

    @Override
    public List<ChunkPos> get() {
        return join();
    }

    @Override
    public List<ChunkPos> get(long timeout, TimeUnit unit) {
        return join();
    }
}
