package com.antcolonies.savanna.animal;

import com.antcolonies.colony.LandReady;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.antcolonies.animal.Sex;
import com.antcolonies.gametest.TestIsolation;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.worldgen.BigSavanna;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the land round each player stocked with its singing insects (2026-12-15, {@code docs/plans/singing-insects.md} step 3;
 * the user: in all the savanna lands), as {@code DrylandsWeather} does its tumbleweeds: cicadas on the bark of living trees,
 * field crickets in the plants. They are put where nobody is looking, go once nobody is near, and are never saved with the
 * world, so they cost a world nothing. Where there are more trees and plants there are more places, up to {@link #CICADAS} and
 * {@link #CRICKETS} round a player; on bare ground none. Spectators count too (the user looks round that way).
 */
public final class InsectStock {
    /** How many are kept round a player, how far round (blocks), and how near another of its kind none is put (my picks). */
    public static final int CICADAS = 6, CRICKETS = 8;
    public static final double CICADA_FIELD = 30, CRICKET_FIELD = 22, CICADA_APART = 5, CRICKET_APART = 4;
    /** Further than this from everybody it goes (blocks). */
    static final double GONE = 48;
    /** None is put this near a player, nor this near before his eyes. */
    static final double NEAREST = 6, UNSEEN = 20;
    /** How many columns round a player are tried in a second for each kind. */
    static final int TRIES = 40;
    /** Most cicadas are put at most this high over the player's feet (near enough to be found), one in so many anywhere. */
    static final double LOW = 7;
    static final int HIGH_ONE_IN = 5;
    /** One in so many is a female. */
    static final int FEMALE_ONE_IN = 3;
    private static final int EVERY = 20;

    private static final Map<ServerLevel, List<SmallCreature>> KEPT = new WeakHashMap<>();

    private InsectStock() {
    }

    /** Forgets every world's (the server stopped: each would keep its closed world in memory, BUGS 658). */
    public static void clear() {
        KEPT.clear();
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 7 || level.getServer() instanceof GameTestServer) {
            return;
        }
        List<SmallCreature> kept = KEPT.computeIfAbsent(level, l -> new ArrayList<>());
        List<ServerPlayer> players = level.players();
        for (SmallCreature c : kept) {
            if (!c.isRemoved() && !c.hasCustomName() && players.stream().noneMatch(p -> p.distanceToSqr(c) < GONE * GONE)) {
                c.discard();
            }
        }
        kept.removeIf(SmallCreature::isRemoved);
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) {
            return;
        }
        for (ServerPlayer p : players) {
            stock(level, p, players, kept);
        }
    }

    /** A second's share of stocking round this player: at most one of each kind comes. */
    public static void stock(ServerLevel level, ServerPlayer player, List<ServerPlayer> players, List<SmallCreature> kept) {
        RandomSource random = level.random;
        if (wants(player, kept, SavannaEntities.CICADA.get(), CICADA_FIELD, CICADAS)) {
            for (int n = 0; n < TRIES; n++) {
                BlockPos at = column(player, random, CICADA_FIELD);
                CicadaEntity.Bark bark = CicadaEntity.inColumn(level, at.getX(), at.getZ(), random);
                if (bark == null || bark.at().y - player.getY() > LOW && random.nextInt(HIGH_ONE_IN) != 0
                        || !free(level, player, players, kept, SavannaEntities.CICADA.get(), CICADA_APART, bark.at())) {
                    continue;
                }
                CicadaEntity c = SavannaEntities.CICADA.get().create(level);
                if (c != null) {
                    c.sitOn(bark);
                    c.setStocked();
                    put(level, c, kept);
                }
                break;
            }
        }
        if (wants(player, kept, SavannaEntities.FIELD_CRICKET.get(), CRICKET_FIELD, CRICKETS)) {
            for (int n = 0; n < TRIES; n++) {
                BlockPos plant = plant(level, column(player, random, CRICKET_FIELD));
                if (plant == null || !free(level, player, players, kept, SavannaEntities.FIELD_CRICKET.get(), CRICKET_APART, Vec3.atBottomCenterOf(plant))) {
                    continue;
                }
                FieldCricketEntity c = SavannaEntities.FIELD_CRICKET.get().create(level);
                if (c != null) {
                    c.moveTo(plant.getX() + 0.5, plant.getY(), plant.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
                    c.setStocked();
                    put(level, c, kept);
                }
                break;
            }
        }
    }

    private static boolean wants(ServerPlayer player, List<SmallCreature> kept, EntityType<?> kind, double field, int most) {
        double far = field + 6;                          // (one that has wandered or flown a little still counts)
        return kept.stream().filter(c -> !c.isRemoved() && c.getType() == kind && c.distanceToSqr(player) < far * far).count() < most;
    }

    private static BlockPos column(ServerPlayer player, RandomSource random, double field) {
        double way = random.nextDouble() * Math.PI * 2, far = field * Math.sqrt(random.nextDouble());
        return BlockPos.containing(player.getX() + Math.cos(way) * far, player.getY(), player.getZ() + Math.sin(way) * far);
    }

    /** A plant a cricket can sit in, in this column near this height; or null. */
    @Nullable
    private static BlockPos plant(ServerLevel level, BlockPos at) {
        if (!LandReady.at(level, at)) {
            return null;
        }
        BlockPos.MutableBlockPos p = at.mutable();
        for (int y = at.getY() + 6; y >= at.getY() - 10; y--) {
            p.setY(y);
            BlockState s = level.getBlockState(p);
            if (SmallCreature.cover(s) && s.getFluidState().isEmpty()) {
                BlockPos under = p.below();
                if (level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) {
                    return p.immutable();
                }
            }
        }
        return null;
    }

    /** Whether one may be put here: in a savanna land that is lived in, none of its kind near, and nobody to see it come. */
    private static boolean free(ServerLevel level, ServerPlayer player, List<ServerPlayer> players, List<SmallCreature> kept, EntityType<?> kind,
            double apart, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        if (kept.stream().anyMatch(c -> !c.isRemoved() && c.getType() == kind && c.distanceToSqr(at) < apart * apart)
                || players.stream().anyMatch(p -> notices(p, at)) || TestIsolation.inDifferentTests(player.blockPosition(), pos)) {
            return false;
        }
        var biome = level.getBiome(pos);
        return level.getServer() instanceof GameTestServer
                || biome.is(BiomeTags.IS_SAVANNA) && BigSavanna.lives(level, biome, Mth.floor(at.x), Mth.floor(at.z));
    }

    /** Whether this player would see one come there (it is about 8 dots long at 20 blocks). */
    private static boolean notices(ServerPlayer p, Vec3 at) {
        double far = p.getEyePosition().distanceTo(at);
        return far < NEAREST || far < UNSEEN && p.getLookAngle().dot(at.subtract(p.getEyePosition()).normalize()) > 0.35;
    }

    private static void put(ServerLevel level, SmallCreature c, List<SmallCreature> kept) {
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.NATURAL, null);
        c.life().setUp(false, level.random.nextInt(FEMALE_ONE_IN) == 0 ? Sex.FEMALE : Sex.MALE, level.random);
        if (level.addFreshEntity(c)) {
            kept.add(c);
        }
    }
}
