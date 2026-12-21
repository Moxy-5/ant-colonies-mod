package com.antcolonies.savanna.worldgen;

import java.util.List;

import com.antcolonies.savanna.animal.LandShares;
import com.antcolonies.savanna.registry.SavannaFeatures;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

/**
 * Puts land animals in the spawn lists of the lands they live in, by the one table ({@link LandShares}): a file of this type
 * says only how an animal comes (weight, group size), never where. Each weight is times the land's share, so among kinds
 * that share one group (the savanna insects) the ones a land has lots of come most.
 */
public record LandAnimalsModifier(List<SpawnerData> spawners) implements BiomeModifier {
    public static final MapCodec<LandAnimalsModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            SpawnerData.CODEC.listOf().fieldOf("spawners").forGetter(LandAnimalsModifier::spawners)).apply(i, LandAnimalsModifier::new));

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD) {
            return;
        }
        SavannaLands.Land land = SavannaLands.of(biome);
        for (SpawnerData s : spawners) {
            float share = LandShares.share(s.type, land);
            if (share > 0) {
                builder.getMobSpawnSettings().addSpawn(s.type.getCategory(),
                        new SpawnerData(s.type, Math.max(1, Math.round(s.getWeight().asInt() * share)), s.minCount, s.maxCount));
            }
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return SavannaFeatures.LAND_ANIMALS.get();
    }
}
