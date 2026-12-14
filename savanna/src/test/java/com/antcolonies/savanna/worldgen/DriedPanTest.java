package com.antcolonies.savanna.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntBinaryOperator;

import javax.imageio.ImageIO;

import com.antcolonies.savanna.worldgen.BonesFeature.Piece;
import com.antcolonies.savanna.worldgen.DriedPan.Bone;
import com.antcolonies.savanna.worldgen.DriedPan.Plan;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

import org.junit.jupiter.api.Test;

/**
 * The deadwood flats' dried pans as they are worked out, with no game running ({@code docs/plans/deadwood-flats.md}, step 3).
 *
 * <p>{@code references/drylands/dried_pans_map.png}: twelve of them from above, the floor paler, its deeper middle darker,
 * hoofprints brown, a lion's red, bones white. {@code savanna/build/dried_pan_<n>.json}: the same as scenes for
 * {@code node tools/block_shot.js}, with the game's own models.
 */
class DriedPanTest {
    private static final IntBinaryOperator FLAT = (x, z) -> 80;

    private static Plan pan(long seed, IntBinaryOperator free) {
        RandomSource random = RandomSource.create(seed);
        return DriedPan.plan(random, 160 + 4 + random.nextInt(9), -320 + 4 + random.nextInt(9), free);
    }

    /** Over many pans: each in its 3 by 3 chunks, walked in and out of anywhere, its prints and bones on its floor, as many skeletons as asked for. */
    @Test
    void everyPanIsWhole() {
        int skeletons = 0, hidden = 0, skulls = 0, bare = 0, all = 600, smallest = 99, biggest = 0;
        long hooves = 0, lions = 0;
        for (long seed = 0; seed < all; seed++) {
            Plan p = pan(seed, FLAT);
            assertNotNull(p, "no pan on flat ground");
            assertEquals(p, pan(seed, FLAT), "the same dice gave another pan");
            assertEquals(79, p.middle().getY(), "not at the ground's top");
            smallest = Math.min(smallest, p.across());
            biggest = Math.max(biggest, p.across());
            for (Map.Entry<Long, Double> e : p.floor().entrySet()) {
                int x = BlockPos.getX(e.getKey()), z = BlockPos.getZ(e.getKey()), top = p.top(79, e.getKey());
                assertTrue(x >= 144 && x < 192 && z >= -336 && z < -288, "past the chunks round its site");
                for (int[] by : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    long beside = BlockPos.asLong(x + by[0], 0, z + by[1]);
                    assertTrue(Math.abs((p.floor().containsKey(beside) ? p.top(79, beside) : 79) - top) <= 1, "a side two blocks high in pan " + seed);
                }
            }
            assertTrue(p.floor().keySet().containsAll(p.hooves().keySet()) && p.floor().keySet().containsAll(p.paws().keySet()), "a print off the floor");
            Map<Long, Integer> at = new HashMap<>();
            for (Bone b : p.bones()) {
                long key = BlockPos.asLong(b.x(), 0, b.z());
                assertTrue(p.floor().containsKey(key), "a bone off the floor");
                assertNull(at.put(key, p.top(79, key)), "two bones on one spot");
            }
            if (p.skeleton()) {
                skeletons++;
                hidden += p.deep().contains(BlockPos.asLong(p.bones().get(0).x(), 0, p.bones().get(0).z())) ? 1 : 0;
                Bone ribs = p.bones().get(0), hips = p.bones().get(1), skull = p.bones().get(2);
                assertTrue(ribs.piece() == Piece.FRONT && hips.piece() == Piece.REAR && ribs.head() == hips.head()
                        && hips.x() == ribs.x() - ribs.head().getStepX() && hips.z() == ribs.z() - ribs.head().getStepZ(), "the hips are not behind the ribs");
                assertTrue(Math.abs(skull.x() - ribs.x()) + Math.abs(skull.z() - ribs.z()) <= 3 && skull.piece() != Piece.LOOSE, "its skull is not by it");
                for (Bone b : p.bones().subList(0, 3)) {
                    assertEquals(at.get(BlockPos.asLong(ribs.x(), 0, ribs.z())), at.get(BlockPos.asLong(b.x(), 0, b.z())), "a skeleton over a step in pan " + seed);
                }
            } else if (p.bones().stream().anyMatch(b -> b.piece() != Piece.LOOSE)) {
                skulls++;
            } else if (p.bones().isEmpty()) {
                bare++;
            }
            hooves += p.hooves().size();
            lions += p.paws().isEmpty() ? 0 : 1;
        }
        System.out.printf("[dried pans] of %d: %d whole skeletons (%d in the deep middle), %d lone skulls, %d with no bone; %d crossed by a lion; %.0f hoofprints each; %d to %d across%n", all,
                skeletons, hidden, skulls, bare, lions, hooves / (double) all, smallest, biggest);
        assertTrue(hidden < 0.05 * skeletons, hidden + " skeletons down in the deep middle");
        assertTrue(skeletons > 0.48 * all && skeletons < 0.62 * all, skeletons + " skeletons in " + all);
        assertTrue(skulls > 0.2 * all && bare > 0 && lions > 0.15 * all && hooves > 10 * all, "the pans lost their bones or prints");
    }

    /** The small ones: 8 to 14 across, one block deep, each in its 3 by 3 chunks and no farther than the trees keep off it, prints in them, a lone skull in some, no whole skeleton. */
    @Test
    void aSaucerIsASmallPan() {
        int skulls = 0, all = 600, smallest = 99, biggest = 0, prints = 0;
        double farthest = 0;
        for (long seed = 0; seed < all; seed++) {
            RandomSource random = RandomSource.create(seed);
            int mx = 160 + 4 + random.nextInt(9), mz = -320 + 4 + random.nextInt(9);
            Plan p = DriedPan.saucer(random, mx, mz, FLAT);
            assertNotNull(p, "no saucer on flat ground");
            assertTrue(p.saucer() && !p.skeleton() && p.deep().isEmpty() && p.paws().isEmpty(), "a saucer like a big pan");
            smallest = Math.min(smallest, p.across());
            biggest = Math.max(biggest, p.across());
            for (long column : p.floor().keySet()) {
                int x = BlockPos.getX(column), z = BlockPos.getZ(column);
                assertTrue(x >= 144 && x < 192 && z >= -336 && z < -288, "past the chunks round its site");
                assertEquals(p.floor().get(column) < 1 ? 79 : 78, p.top(79, column), "not one block deep inside its flush rim");
                farthest = Math.max(farthest, Math.hypot(x + 0.5 - mx, z + 0.5 - mz));
            }
            prints += p.hooves().size();
            skulls += p.bones().stream().anyMatch(b -> b.piece() != Piece.LOOSE) ? 1 : 0;
        }
        System.out.printf("[dried pans] of %d saucers: %d to %d across, the farthest clay %.1f from its middle, %d skulls, %.1f prints each%n", all, smallest, biggest, farthest, skulls, prints / (double) all);
        assertTrue(smallest == 8 && biggest == 14 && farthest < DriedPan.SAUCER_OPEN, "the saucers' size: " + smallest + " to " + biggest + ", " + farthest);
        assertTrue(skulls > 0.1 * all && skulls < 0.27 * all && prints > 3 * all, "the saucers' bones or prints");
    }

    /** On uneven ground it is only ever dug, never filled, its floor level in the middle; too uneven, there is none. */
    @Test
    void unevenGroundIsCutDown() {
        IntBinaryOperator slope = (x, z) -> 80 + Math.floorDiv(x - 160, 14);
        for (long seed = 0; seed < 200; seed++) {
            Plan p = pan(seed, slope);
            if (p == null) {
                continue; // (a big one over four steps)
            }
            for (Map.Entry<Long, Double> e : p.floor().entrySet()) {
                int ground = slope.applyAsInt(BlockPos.getX(e.getKey()), BlockPos.getZ(e.getKey())) - 1, top = p.top(ground, e.getKey());
                assertTrue(top <= ground && top >= p.middle().getY() - 2, "filled, or too deep");
                assertTrue(e.getValue() < 4 || top <= p.middle().getY() - 1, "the floor is not level 4 blocks in");
            }
        }
        assertNull(pan(3, (x, z) -> 80 + Math.floorDiv(x, 3)), "a pan on a hillside");
    }

    @Test
    void drawn() throws Exception {
        int scale = 8, n = 12, side = 52;
        BufferedImage map = new BufferedImage(4 * side * scale, 3 * side * scale, BufferedImage.TYPE_INT_RGB);
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        Files.createDirectories(root.resolve("savanna/build"));
        Files.createDirectories(root.resolve("references/drylands"));
        for (int i = 0; i < n; i++) {
            Plan p = pan(i, FLAT);
            StringBuilder scene = new StringBuilder("{\"blocks\":[");
            Map<Long, Bone> bones = new HashMap<>();
            p.bones().forEach(b -> bones.put(BlockPos.asLong(b.x(), 0, b.z()), b));
            for (int x = 0; x < side; x++) {
                for (int z = 0; z < side; z++) {
                    int wx = 144 + x - 2, wz = -336 + z - 2;
                    long key = BlockPos.asLong(wx, 0, wz);
                    Double in = p.floor().get(key);
                    DryGround.Kind kind = DryGround.kind(20261213L, wx, wz, 1, 64);
                    int colour = in == null ? p.ring().contains(key) ? 0xA98B60 : 0xC6A779 : p.hooves().containsKey(key) ? 0x8A6A44 : p.paws().containsKey(key) ? 0xB04A30
                            : p.deep().contains(key) ? 0xD8C9A4 : 0xE9DFC2;
                    Bone b = bones.get(key);
                    for (int k = 0; k < scale * scale; k++) {
                        map.setRGB((i % 4 * side + x) * scale + k % scale, (i / 4 * side + z) * scale + k / scale,
                                b != null && k % scale > 1 && k / scale > 1 ? b.piece() == Piece.LOOSE ? 0x9AA0A0 : 0xFFFFFF : colour);
                    }
                    int top = in == null ? 79 : p.top(79, key);
                    String block = in != null ? p.paws().containsKey(key) ? "alkali_pan_tracks_paw" : p.hooves().containsKey(key) ? "alkali_pan_tracks_hoof" : "alkali_pan_clay"
                            : p.ring().contains(key) || kind == DryGround.Kind.CRACKED ? "hardpan_cracked" : kind == DryGround.Kind.DUST ? "dust_earth"
                            : kind == DryGround.Kind.GRIT ? "pebble_grit" : "hardpan_flat";
                    var way = p.paws().containsKey(key) ? p.paws().get(key) : p.hooves().get(key);
                    scene.append(scene.length() > 11 ? "," : "").append("[").append(x).append(",").append(top - 80).append(",").append(z).append(",\"antcolonies:block/").append(block)
                            .append("\",").append(way == null ? 0 : turn(way)).append("]");
                    if (b != null) {
                        String model = switch (b.piece()) {
                            case FRONT -> "buffalo_ribcage_front";
                            case REAR -> "buffalo_ribcage_rear";
                            case BURIED -> "buffalo_ribcage_buried";
                            case SKULL -> "buffalo_skull";
                            case SKULL_AND_JAW -> "buffalo_skull_mandible";
                            case LOOSE -> "savanna_bones_scatter_0";
                        };
                        var facing = b.piece() == Piece.SKULL || b.piece() == Piece.SKULL_AND_JAW ? b.head().getOpposite() : b.piece() == Piece.LOOSE ? net.minecraft.core.Direction.NORTH
                                : b.head().getClockWise();
                        scene.append(",[").append(x).append(",").append(top - 79).append(",").append(z).append(",\"antcolonies:block/").append(model).append("\",").append(turn(facing)).append("]");
                    }
                }
            }
            Files.writeString(root.resolve("savanna/build/dried_pan_" + i + ".json"), scene.append("]}"));
        }
        ImageIO.write(map, "png", root.resolve("references/drylands/dried_pans_map.png").toFile());
    }

    /** A block state's turn for a way, as its file has it (north 0, east 90, clockwise). */
    private static int turn(net.minecraft.core.Direction way) {
        return (way.get2DDataValue() + 2) % 4 * 90;
    }
}
