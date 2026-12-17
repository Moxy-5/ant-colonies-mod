package com.antcolonies.savanna.worldgen;

import com.antcolonies.savanna.SavannaMod;

import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.carver.CanyonCarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CanyonWorldCarver;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.CaveCarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CaveWorldCarver;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.neoforged.neoforge.registries.DeferredRegister;

import org.apache.commons.lang3.mutable.MutableBoolean;

/**
 * No cave or ravine opens in the savanna's ground (BUGS 660, 2026-12-15; the user, 2026-11-07: "no dips, ravines or caves").
 * The savanna's own biomes start none (the biome modifier {@code no_savanna_ravines_or_caves}), but Minecraft asks for the
 * biome at height 0, where a savanna far inland has the dripstone or lush caves under it, and those start them; and one
 * started in the next land runs on for 100 blocks. So Minecraft's two diggers are told here where they may not dig: the
 * first {@link #ROOF} blocks under a savanna's (or its rivers') ground. The caves themselves stay, under a roof.
 *
 * <p>The overworld's three cave files ({@code data/minecraft/worldgen/configured_carver}, Minecraft's own numbers, written by
 * {@code tools/flat_savannas/flat_caves.py}) name these two in place of Minecraft's. The caves made of noise are closed there too.
 */
public final class CaveRoof {
    public static final DeferredRegister<WorldCarver<?>> CARVERS = DeferredRegister.create(Registries.CARVER, SavannaMod.MODID);

    static {
        CARVERS.register("roofed_cave", Cave::new);
        CARVERS.register("roofed_canyon", Canyon::new);
        CARVERS.register("steppe_river", SteppeRiverCarver::new);
    }

    /** How many blocks of ground stay over a cave: more than a pan, a burrow or a tree's roots reach down (my pick). */
    public static final int ROOF = 12;

    private CaveRoof() {
    }

    /** Whether this block belongs to the roof the savanna keeps over its caves. Only a chunk's own columns may be asked for. */
    public static boolean keeps(ChunkAccess chunk, BlockPos pos) {
        int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ());
        if (pos.getY() <= ground - ROOF) {
            return false;
        }
        var land = chunk.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(ground), QuartPos.fromBlock(pos.getZ()));
        return land.is(RiverBankFeature.WATERS) || land.is(Drylands.STEPPE_RIVER);
    }

    private static final class Cave extends CaveWorldCarver {
        Cave() {
            super(CaveCarverConfiguration.CODEC);
        }

        @Override
        protected boolean carveBlock(CarvingContext context, CaveCarverConfiguration config, ChunkAccess chunk, Function<BlockPos, Holder<Biome>> biomes,
                CarvingMask mask, BlockPos.MutableBlockPos pos, BlockPos.MutableBlockPos check, Aquifer aquifer, MutableBoolean surface) {
            return !keeps(chunk, pos) && super.carveBlock(context, config, chunk, biomes, mask, pos, check, aquifer, surface);
        }
    }

    private static final class Canyon extends CanyonWorldCarver {
        Canyon() {
            super(CanyonCarverConfiguration.CODEC);
        }

        @Override
        protected boolean carveBlock(CarvingContext context, CanyonCarverConfiguration config, ChunkAccess chunk, Function<BlockPos, Holder<Biome>> biomes,
                CarvingMask mask, BlockPos.MutableBlockPos pos, BlockPos.MutableBlockPos check, Aquifer aquifer, MutableBoolean surface) {
            return !keeps(chunk, pos) && super.carveBlock(context, config, chunk, biomes, mask, pos, check, aquifer, surface);
        }
    }
}
