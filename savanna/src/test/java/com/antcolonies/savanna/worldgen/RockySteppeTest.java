package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.savanna.worldgen.DryGround.Kind;
import com.antcolonies.savanna.worldgen.GrassFields.Plant;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import javax.imageio.ImageIO;

import net.minecraft.world.level.biome.Climate;

import org.junit.jupiter.api.Test;

/**
 * The rocky steppe's ground and grass ({@link DryGround#steppe}, {@link GrassFields#steppe}; {@code
 * docs/plans/rocky-steppe.md}, step 1) drawn and counted, with no game running.
 *
 * <p>{@code references/drylands/steppe_map.png}: 400 by 260 blocks, three pixels a block, the land's border 40 blocks from
 * the left edge, gold plain before it. Look at it after any change to the rule.
 */
class RockySteppeTest {
    private static final long SEED = 20261215L;

    private static Path root() {
        Path at = Path.of("").toAbsolutePath();
        while (at != null && !Files.exists(at.resolve("settings.gradle"))) {
            at = at.getParent();
        }
        return at == null ? Path.of("").toAbsolutePath() : at;
    }

    private static Plant plant(long seed, int x, int z, double into, Kind kind) {
        return kind != Kind.TURF ? Plant.NONE : GrassFields.steppe(seed, x, z, 1, into);
    }

    private static boolean stones(int x, int z, double into, Kind kind) {
        return (kind == Kind.STEPPE || kind == Kind.GRIT) && DryGround.stones(SEED, x, z, into);
    }

    @Test
    void theRuleDrawnAsAMap() throws Exception {
        int w = 400, h = 260, big = 3;
        BufferedImage map = new BufferedImage(w * big, h * big, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                double into = x - 40;
                Kind kind = DryGround.steppe(SEED, x, z, 1, into);
                int ground = switch (kind) {
                    case TURF -> 0xB98B42;
                    case OCHRE -> 0xA5713B;
                    case RED -> 0xA04E31;
                    case STEPPE -> 0xA5845B;
                    case GRIT -> 0xAF9673;
                    case PAVEMENT -> 0x8C857C;
                    default -> 0xFF00FF;
                };
                Plant plant = plant(SEED, x, z, into, kind);
                int on = stones(x, z, into, kind) ? 0x5F5850 : plant == Plant.SHORT ? 0xE3B85C : plant == Plant.TALL ? 0xF6DC8C : ground;
                for (int px = 0; px < big; px++) {
                    for (int pz = 0; pz < big; pz++) {
                        map.setRGB(x * big + px, z * big + pz, px == 1 && pz == 1 || plant == Plant.TALL && px > 0 && pz > 0 ? on : ground);
                    }
                }
            }
        }
        Path out = root().resolve("references/drylands");
        Files.createDirectories(out);
        ImageIO.write(map, "png", out.resolve("steppe_map.png").toFile());
    }

    /**
     * A piece of the land written out for {@code tools/block_shot.js}, to look at with no game running: {@code
     * savanna/build/steppe_scene.json}, 120 by 120 blocks, the border 10 blocks from its west edge; its ground at y 0.
     * (The ragged edges between the grounds are drawn by the game's own code and are not in it.)
     */
    @Test
    void aPieceOfItWrittenOutToLookAt() throws Exception {
        StringBuilder blocks = new StringBuilder("{\"blocks\":[");
        Random dice = new Random(5);
        for (int x = 0; x < 120; x++) {
            for (int z = 0; z < 120; z++) {
                double into = x - 10;
                int wx = 30 + x, wz = 60 + z;
                Kind kind = DryGround.steppe(SEED, wx, wz, 1, into);
                put(blocks, x, 0, z, switch (kind) {
                    case TURF -> "straw_turf";
                    case OCHRE -> "ochre_earth";
                    case STEPPE -> "steppe_grit";
                    case GRIT -> "pebble_grit";
                    case PAVEMENT -> "bedrock_pavement";
                    default -> "red_earth";
                }, 90 * dice.nextInt(4));
                int turn = 90 * dice.nextInt(4), shape = dice.nextInt(4);
                if (stones(wx, wz, into, kind)) {
                    put(blocks, x, 1, z, "savanna_cobbles_" + dice.nextInt(3), turn);
                    continue;
                }
                String growth = new String[] {"green", "drying", "dry"}[GrassFields.dried(SEED, wx, wz, false)];
                switch (plant(SEED, wx, wz, into, kind)) {
                    case SHORT -> put(blocks, x, 1, z, "dry_grass_" + growth + (shape == 0 ? "" : "_" + shape), turn);
                    case TALL -> {
                        String which = growth + (shape % 3 == 0 ? "" : "_" + shape % 3);
                        put(blocks, x, 1, z, "tall_dry_grass_bottom_" + which, turn);
                        put(blocks, x, 2, z, "tall_dry_grass_top_" + which, turn);
                    }
                    default -> { }
                }
            }
        }
        blocks.setCharAt(blocks.length() - 1, ']');
        Path out = root().resolve("savanna/build");
        Files.createDirectories(out);
        Files.writeString(out.resolve("steppe_scene.json"), blocks.append('}'));
    }

    private static void put(StringBuilder to, int x, int y, int z, String model, int turn) {
        to.append('[').append(x).append(',').append(y).append(',').append(z).append(",\"antcolonies:block/").append(model).append("\",").append(turn).append("],");
    }

    /** The biome table names the steppe by the place's mark alone ({@link Steppes.Mark}): whatever the climate under it, and no climate without it. */
    @Test
    void theBiomeIsGivenByTheMarkAlone() {
        var table = new Climate.ParameterList<>(SavannaRegion.table(SavannaRegion.SHAPE));
        Random random = new Random(11);
        for (int i = 0; i < 40000; i++) {
            float t = -1 + 2 * random.nextFloat(), h = -1 + 2 * random.nextFloat(), c = -1.1F + 2.1F * random.nextFloat(), e = -1 + 2 * random.nextFloat();
            assertEquals(Drylands.ROCKY_STEPPE, table.findValue(Climate.target(t, h, c, e, 0, Steppes.MARKED)), "marked, at temperature " + t + ", humidity " + h + ", inland " + c);
            assertTrue(table.findValue(Climate.target(t, h, c, e, 0, -1.3F + 2.6F * random.nextFloat())) != Drylands.ROCKY_STEPPE,
                    "steppe with no mark at temperature " + t + ", humidity " + h + ", inland " + c);
        }
    }

    /** Away from a steppe nothing of it lies; round its edge a fringe of gravel and flat rock, never further out than {@link DryGround#STEPPE_FRINGE}. */
    @Test
    void itsFringeReachesALittleWayOut() {
        long fringe = 0, edge = 0;
        for (long seed : new long[] {1, 7, SEED}) {
            for (int x = -150; x < 150; x++) {
                for (int z = -150; z < 150; z++) {
                    assertEquals(Kind.TURF, DryGround.steppe(seed, x, z, 0.9, -DryGround.STEPPE_FRINGE - 1), "the steppe's ground far outside it");
                    assertEquals(Kind.TURF, DryGround.steppe(seed, x, z, 0.9, -Drylands.DEEP), "the steppe's ground far outside it");
                    fringe += DryGround.steppe(seed, x, z, 0.9, -8) != Kind.TURF ? 1 : 0;
                    edge += DryGround.steppe(seed, x, z, 0.9, 3) != Kind.TURF ? 1 : 0;
                }
            }
        }
        assertTrue(fringe > 2700 && fringe < 81000 && edge > fringe, fringe + " of 270000 spots 8 blocks outside are gravel or rock, " + edge + " of them 3 blocks inside");
    }

    /** Deep inside: mostly silver turf, stony patches and gravel between; rock on every step's edge more than on the level; both grasses on the turf. */
    @Test
    void deepInsideItIsSilverTurfAndStone() {
        long all = 0, turf = 0, rock = 0, gravel = 0, steps = 0, wine = 0, silver = 0, loose = 0;
        for (long seed : new long[] {1, 7, SEED}) {
            for (int x = 0; x < 320; x++) {
                for (int z = 0; z < 320; z++) {
                    Kind kind = DryGround.steppe(seed, x, z, 1, 200);
                    all++;
                    turf += kind == Kind.TURF ? 1 : 0;
                    rock += kind == Kind.PAVEMENT || kind == Kind.ROCK ? 1 : 0;
                    gravel += kind == Kind.STEPPE ? 1 : 0;
                    Kind onStep = DryGround.steppe(seed, x, z, 1, 200, 2);
                    steps += onStep == Kind.ROCK ? 1 : 0;
                    assertTrue(onStep != Kind.PAVEMENT, "flat granite on a step's edge");
                    Plant plant = plant(seed, x, z, 200, kind);
                    wine += plant == Plant.WINE ? 1 : 0;
                    silver += plant == Plant.SILVER_TALL || plant == Plant.SILVER_SHORT ? 1 : 0;
                    assertTrue(plant != Plant.SHORT && plant != Plant.TALL, "the plain's gold grass inside a steppe");
                    loose += kind == Kind.STEPPE && DryGround.stones(seed, x, z, 200) ? 1 : 0;
                }
            }
        }
        String said = String.format("[rocky steppe] deep in: silver turf %.1f%%, rock %.1f%%, gravel %.1f%%; rock on %.1f%% of steps' edges; wine grass on %.1f%%, silver grass on %.1f%%",
                100.0 * turf / all, 100.0 * rock / all, 100.0 * gravel / all, 100.0 * steps / all, 100.0 * wine / all, 100.0 * silver / all);
        System.out.println(said);
        assertTrue(turf > 0.45 * all && turf < 0.9 * all && rock > 0.04 * all && rock < 0.4 * all && gravel > 0.02 * all, said);
        assertTrue(steps > 1.5 * rock && wine > 0.005 * all && silver > 0.1 * all && silver > wine, said);
    }

    /** What the rule costs a chunk of new land, beside the gold plain's own (said, not judged: the machine may be busy). */
    @Test
    void theRuleIsQuick() {
        long[] took = new long[2];
        int seen = 0;
        for (int round = 0; round < 6; round++) {
            for (int which = 0; which < 2; which++) {
                long from = System.nanoTime();
                for (int x = 0; x < 320; x++) {
                    for (int z = 0; z < 320; z++) {
                        double into = which == 0 ? 0 : 60;
                        Kind kind = DryGround.steppe(round, x, z, 1, into);
                        seen += plant(round, x, z, into, kind).ordinal() + (DryGround.stones(round, x, z, into) ? 1 : 0);
                    }
                }
                took[which] = System.nanoTime() - from;
            }
        }
        System.out.printf("[rocky steppe] the ground and grass rules for a chunk: the plain %.3f ms, the steppe %.3f ms (%d)%n", took[0] / 400e6, took[1] / 400e6, seen);
    }
}
