package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.antcolonies.savanna.block.ground.DustDriftBlock;
import com.antcolonies.savanna.block.ground.DustFill;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/**
 * Where the flats' dust settles ({@link DustDrifts}): behind every boulder new land makes, deepest against it and thinning out, never on
 * its windward side; and how it runs on up to the stone ({@link DustFill}). Writes {@code savanna/build/dust_drifts.json}, three boulders and a step of
 * the ground with their dust, for {@code node tools/block_shot.js <out.png> savanna/build/dust_drifts.json}.
 */
class DustDriftsTest {
    private static final long SEED = 424242;

    /** A boulder standing at 0, 0 on level ground (its blocks from 0 up). */
    private static DustDrifts.Land land(BoulderShape rock) {
        return (x, y, z) -> y < 0 ? DustDrifts.Stops.GROUND : rock.cells(x, y, z) != 0 ? DustDrifts.Stops.ROCK : DustDrifts.Stops.NOTHING;
    }

    @Test
    void everyBoulderHasItsDustBehindIt() {
        RandomSource random = RandomSource.create(5);
        double[] byStep = new double[DustDrifts.REACH];
        for (int n = 0; n < 400; n++) {
            BoulderShape rock = BoulderFeature.any(random);
            DustDrifts.Land land = land(rock);
            int r = rock.reach() + 4, columns = 0, deepest = 0, offX = random.nextInt(20000), offZ = random.nextInt(20000);
            for (int x = -r; x < r; x++) {
                for (int z = -r; z < r; z++) {
                    int fx = x, fz = z;
                    int deep = rock.cells(x, 0, z) != 0 ? 0 : DustDrifts.layers(SEED, offX + x, 0, offZ + z, (bx, by, bz) -> land.at(bx - offX, by, bz - offZ));
                    if (deep == 0) {
                        continue;
                    }
                    columns++;
                    deepest = Math.max(deepest, deep);
                    int behind = 0;
                    for (int d = 1; d <= DustDrifts.REACH && behind == 0; d++) {
                        behind = rock.cells(fx + d, 0, fz) != 0 || rock.cells(fx + d, 0, fz - 1) != 0 || rock.cells(fx + d, 0, fz + 1) != 0 ? d : 0;
                    }
                    assertTrue(behind > 0, "dust " + deep + " deep at " + x + " " + z + " of a rock with nothing upwind (east) of it");
                    if (rock.cells(fx + behind, 0, fz) != 0 && rock.cells(fx + behind, 0, fz - 1) != 0 && rock.cells(fx + behind, 0, fz + 1) != 0) {
                        byStep[behind - 1] += deep;
                    }
                }
            }
            assertTrue(columns >= 6 && columns <= 34 && deepest >= 3, "a rock " + 2 * rock.reach() + " across has " + columns + " blocks of dust, the deepest " + deepest);
        }
        assertTrue(byStep[0] > 1.2 * byStep[1] && byStep[1] > 1.5 * byStep[2] && byStep[2] > 0, "the dust does not thin out away from the rocks: "
                + String.format(Locale.ROOT, "%.0f %.0f %.0f", byStep[0], byStep[1], byStep[2]));
    }

    /** A lying trunk keeps its dust only where dust gathers round the dead wood ({@link DeadForest#dusty}); there it lies as behind a low rock. */
    @Test
    void deadWoodHasDustHereAndThere() {
        DustDrifts.Land wood = (x, y, z) -> y < 0 ? DustDrifts.Stops.GROUND : y == 0 && x == 0 ? DustDrifts.Stops.WOOD : DustDrifts.Stops.NOTHING;
        DustDrifts.Land rock = (x, y, z) -> wood.at(x, y, z) == DustDrifts.Stops.WOOD ? DustDrifts.Stops.ROCK : wood.at(x, y, z);
        int dusty = 0, long_ = 4000;
        for (int z = 0; z < long_; z++) {
            int deep = DustDrifts.layers(SEED, -1, 0, z, wood), low = DustDrifts.layers(SEED, -1, 0, z, rock);
            double holds = DeadForest.dusty(SEED, -1, z);
            assertTrue(low > 0 && deep <= low && (holds < 1 || deep == low) && (holds > 0 || deep == 0), deep + " layers behind a trunk, " + low + " behind a rock, where it holds " + holds);
            dusty += deep > 0 ? 1 : 0;
        }
        assertTrue(dusty > long_ / 7 && dusty < long_ * 2 / 5, "of " + long_ + " blocks of a trunk " + dusty + " have dust");
    }

    /** A step of the ground has dust in stretches, only where it goes down with the wind; level ground has none. */
    @Test
    void aStepHasDustInStretches() {
        DustDrifts.Land down = (x, y, z) -> y < (x >= 0 ? 1 : 0) ? DustDrifts.Stops.GROUND : DustDrifts.Stops.NOTHING;
        int dusty = 0, long_ = 2000;
        for (int z = 0; z < long_; z++) {
            dusty += DustDrifts.layers(SEED, -1, 0, z, down) > 0 ? 1 : 0;
            assertEquals(0, DustDrifts.layers(SEED, 0, 1, z, down), "dust on top of a step");
            assertEquals(0, DustDrifts.layers(SEED, -5, 0, z, down), "dust on open ground");
            assertEquals(0, DustDrifts.layers(SEED, 3, 0, z, (x, y, zz) -> down.at(-x, y, zz)), "dust on a step's windward side");
        }
        assertTrue(dusty > long_ / 5 && dusty < long_ * 3 / 5, "of " + long_ + " blocks of a step " + dusty + " have dust");
    }

    @Test
    void theDustRunsOnToTheStone() {
        int west = 3;
        int[] beyond = new int[4];
        assertEquals(Direction.WEST, DustFill.SIDES[west]);
        beyond[west] = 3;
        int[] deep = DustFill.columns(beyond, (x, y, z) -> x > 0.5); // rock in the eastern half
        for (int c = 0; c < 16; c++) {
            assertEquals(c % 4 < 2 ? 3 : 0, deep[c], "column " + c);
        }
        assertEquals(null, DustFill.columns(beyond, (x, y, z) -> true), "dust inside whole stone");
        assertEquals(null, DustFill.columns(new int[4], (x, y, z) -> false), "dust from nowhere");
        deep = DustFill.columns(beyond, (x, y, z) -> y < 0.2); // a root lower than the dust: covered, half way in
        assertEquals(3, deep[0]);
        assertEquals(0, deep[3]);
    }

    /** Three boulders and a step, as the rules lay them, for a picture. */
    @Test
    void aSceneToLookAt() throws IOException {
        BoulderShape[] rocks = {new BoulderShape(BoulderShape.Kind.DOME, 0, false, 1.1, BoulderShape.Kind.DOME.sink), new BoulderShape(BoulderShape.Kind.WHALEBACK, 1, false, 1, BoulderShape.Kind.WHALEBACK.sink),
                new BoulderShape(BoulderShape.Kind.BALANCING, 0, false, 1.1, BoulderShape.Kind.BALANCING.sink)};
        int[][] at = {{8, 8}, {20, 18}, {24, 5}};
        int wide = 34, deepZ = 26;
        java.util.function.IntBinaryOperator ground = (x, z) -> x >= 30 - (z / 6) ? 1 : 0; // a step to the east
        interface Cells {
            int at(int x, int y, int z);
        }
        Cells cells = (x, y, z) -> {
            for (int i = 0; i < 3; i++) {
                int c = rocks[i].cells(x - at[i][0], y - ground.applyAsInt(at[i][0], at[i][1]), z - at[i][1]);
                if (c != 0) {
                    return c;
                }
            }
            return 0;
        };
        DustDrifts.Land land = (x, y, z) -> y < ground.applyAsInt(x, z) ? DustDrifts.Stops.GROUND : cells.at(x, y, z) != 0 ? DustDrifts.Stops.ROCK : DustDrifts.Stops.NOTHING;
        StringBuilder blocks = new StringBuilder(), boxes = new StringBuilder();
        int[][] dust = new int[wide][deepZ];
        for (int x = 0; x < wide; x++) {
            for (int z = 0; z < deepZ; z++) {
                int y = ground.applyAsInt(x, z);
                String name = switch (DryGround.kind(SEED, x - 5000, z - 5200, 1, 64)) {
                    case CRACKED -> "hardpan_cracked";
                    case DUST -> "dust_earth";
                    case GRIT -> "pebble_grit";
                    default -> "hardpan_flat";
                };
                for (int k = 0; k <= y; k++) {
                    blocks.append(blocks.isEmpty() ? "" : ",").append(String.format("[%d,%d,%d,\"antcolonies:block/%s\"]", x, k - 1, z, name));
                }
                dust[x][z] = cells.at(x, y, z) != 0 ? 0 : DustDrifts.layers(SEED, x, y, z, land);
                if (dust[x][z] > 0) {
                    blocks.append(String.format(",[%d,%d,%d,\"antcolonies:block/dust_drift_height_%d\"]", x, y, z, dust[x][z] * DustDriftBlock.THICK));
                }
            }
        }
        for (int x = 0; x < wide; x++) {
            for (int z = 0; z < deepZ; z++) {
                for (int y = 0; y < 5; y++) {
                    int c = cells.at(x, y, z);
                    for (int i = 0; i < 8; i++) {
                        if ((c >> i & 1) != 0) {
                            box(boxes, x + (i & 1) * 0.5, y + (i >> 2) * 0.5, z + (i >> 1 & 1) * 0.5, 0.5, 0.5, "savanna_stone");
                        }
                    }
                    if (c == 0 || y != ground.applyAsInt(x, z)) {
                        continue;
                    }
                    int[] beyond = new int[4];
                    for (int k = 0; k < 4; k++) {
                        int nx = x + DustFill.SIDES[k].getStepX(), nz = z + DustFill.SIDES[k].getStepZ();
                        beyond[k] = nx < 0 || nz < 0 || nx >= wide || nz >= deepZ || ground.applyAsInt(nx, nz) != y ? 0 : dust[nx][nz];
                    }
                    int[] fill = DustFill.columns(beyond, (px, py, pz) -> (c >> ((px > 0.5 ? 1 : 0) + (pz > 0.5 ? 2 : 0) + (py > 0.5 ? 4 : 0)) & 1) != 0);
                    for (int i = 0; fill != null && i < 16; i++) {
                        if (fill[i] > 0) {
                            box(boxes, x + i % 4 * 0.25, y, z + i / 4 * 0.25, 0.25, fill[i] * DustDriftBlock.THICK / 16.0, "dust_earth");
                        }
                    }
                }
            }
        }
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        Files.createDirectories(root.resolve("savanna/build"));
        Files.writeString(root.resolve("savanna/build/dust_drifts.json"), "{\"blocks\":[" + blocks + "],\"boxes\":[" + boxes + "],\"from\":[-6,9,22],\"at\":[13,0,9],\"fov\":50}");
    }

    private static void box(StringBuilder out, double x, double y, double z, double wide, double high, String picture) {
        out.append(out.isEmpty() ? "" : ",").append(String.format(Locale.ROOT, "[%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,\"antcolonies:block/%s\"]", x, y, z, x + wide, y + high, z + wide, picture));
    }
}
