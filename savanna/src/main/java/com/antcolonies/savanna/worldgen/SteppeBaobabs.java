package com.antcolonies.savanna.worldgen;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.kopje.Kopjes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * The rocky steppe's rare baobabs ({@code docs/plans/rocky-steppe.md}, step 4; real: baobabs rooted in the cracks of bare rock): each
 * alone on a wide piece of the flat granite, out in the open between the kopjes, at most one to every 288 by 288 blocks
 * ({@code structure_set/steppe_baobabs.json}). The numbers are my picks.
 */
public final class SteppeBaobabs {
    /** The structure's size name. */
    static final String SIZE = "steppe";
    private static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET,
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "steppe_baobabs"));
    /** How deep in the steppe (blocks, {@link Drylands#intoSteppe}) the first stand, and how far off the middles of a hero kopje and of a tor. */
    static final int DEEP = 40, OFF_HERO = 36, OFF_TOR = 28;
    /** How many places round its chunk are looked at, and how far off its middle they lie at most. */
    private static final int SPOTS = 120, MOVE = 40;
    /** How far off the grid's chunk a kopje may matter. */
    static final int KOPJES_WITHIN = MOVE + OFF_HERO;
    /** How far round the trunk the rock is asked for, and at how many of eight spots there it must lie. */
    private static final int ROUND = 4, ROCKY = 6;

    private SteppeBaobabs() {
    }

    /** A baobab that will stand, if the ground at its place takes a trunk. */
    record Place(GiantTreeStructure.Pick pick, int x, int z) {
    }

    /** The baobab of one chunk of the grid, or null: no wide flat rock near it. */
    static @Nullable Place at(long seed, ChunkPos from, Drylands.Corners.Into into, List<Kopjes.Place> kopjes) {
        if (into.at(from.getMiddleBlockX(), from.getMiddleBlockZ()) < DEEP - MOVE) {
            return null;
        }
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, from.x, from.z);
        GiantTreeStructure.Pick pick = GiantTreeStructure.pick(SIZE, random);
        for (int spot = 0; spot < SPOTS; spot++) {
            int x = from.getMiddleBlockX() + random.nextInt(2 * MOVE + 1) - MOVE, z = from.getMiddleBlockZ() + random.nextInt(2 * MOVE + 1) - MOVE;
            if (rock(seed, x, z) && kopjes.stream().noneMatch(k -> Math.hypot(k.x() - x, k.z() - z) < (k.pick().kind().hero ? OFF_HERO : OFF_TOR)) && into.at(x, z) >= DEEP) {
                return new Place(pick, x, z);
            }
        }
        return null;
    }

    /** Whether the flat granite lies at a spot of the deep steppe and nearly all round it. */
    private static boolean rock(long seed, int x, int z) {
        if (DryGround.steppe(seed, x, z, 1, Drylands.DEEP) != DryGround.Kind.PAVEMENT) {
            return false;
        }
        int rocky = 0;
        for (int i = 0; i < 8; i++) {
            rocky += DryGround.steppe(seed, x + (int) Math.round(ROUND * Math.cos(i * Math.PI / 4)), z + (int) Math.round(ROUND * Math.sin(i * Math.PI / 4)), 1, Drylands.DEEP)
                    == DryGround.Kind.PAVEMENT ? 1 : 0;
        }
        return rocky >= ROCKY;
    }

    /** How many blocks inside the steppe a column of new land lies where a baobab may stand; 0 outside, and round a pan. */
    static Drylands.Corners.Into into(BiomeSource biomes, Climate.Sampler sampler, long seed) {
        return (x, z) -> {
            if (!SiteBiomes.at(biomes, sampler, x, z).is(Drylands.ROCKY_STEPPE)) {
                return 0;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (PanSites.site(biomes, sampler, seed, (x >> 4) + dx, (z >> 4) + dz)) {
                        return 0;
                    }
                }
            }
            return Drylands.intoSteppe(sampler, x, z);
        };
    }

    /** The command's way in: stands the baobabs of the grid within {@code reach} blocks of a middle (a square), as new land would on ground that is there; how many. */
    public static int byCommand(ServerLevel level, BlockPos middle, int reach, Drylands.Corners.Into into) {
        int stood = 0;
        if (level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(SET) instanceof StructureSet set && set.placement() instanceof RandomSpreadStructurePlacement grid) {
            int wide = 16 * grid.spacing();
            for (int gx = Math.floorDiv(middle.getX() - reach, wide); gx <= Math.floorDiv(middle.getX() + reach, wide); gx++) {
                for (int gz = Math.floorDiv(middle.getZ() - reach, wide); gz <= Math.floorDiv(middle.getZ() + reach, wide); gz++) {
                    ChunkPos from = grid.getPotentialStructureChunk(level.getSeed(), gx * grid.spacing(), gz * grid.spacing());
                    Place p = at(level.getSeed(), from, into, KopjeStructure.near(level.registryAccess(), level.getSeed(), level.getChunkSource().randomState(), from.getMiddleBlockX(), from.getMiddleBlockZ(), KOPJES_WITHIN));
                    stood += p != null && ThornveldTrees.stand(level, p.pick, new BlockPos(p.x, middle.getY(), p.z)) != null ? 1 : 0;
                }
            }
        }
        return stood;
    }

    /** One of them, for the command and the tests. */
    public static GiantTreeStructure.Pick pick(RandomSource random) {
        return GiantTreeStructure.pick(SIZE, random);
    }
}
