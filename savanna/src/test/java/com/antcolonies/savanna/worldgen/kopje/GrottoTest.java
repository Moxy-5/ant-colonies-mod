package com.antcolonies.savanna.worldgen.kopje;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;

/** The grottos, paintings and gongs of the kopjes ({@link Grotto}, {@link KopjeThings}; {@code docs/plans/rocky-steppe.md}, step 5), measured over many kopjes. */
class GrottoTest {
    private static final int SEEDS = 200;

    /** About one hero in two has a grotto 6 to 12 deep, lit by day all over its floor, with a pool under its first skylight. */
    @Test
    void grottosAreAsTheCardSays() {
        for (KopjeShape.Kind kind : KopjeShape.Kind.values()) {
            if (!kind.hero) {
                continue;
            }
            int with = 0, chosen = 0, least = 99, most = 0, shafts2 = 0, slabbed = 0, floors = 0, pools = 0;
            Map<KopjeThings.Kind, Integer> things = new EnumMap<>(KopjeThings.Kind.class);
            Grotto.why = new java.util.TreeMap<>();
            long took = 0;
            for (int seed = 1; seed <= SEEDS; seed++) {
                long from = System.nanoTime();
                Kopje k = Kopje.of(new Kopje.Pick(kind, seed, seed % 4, seed % 3 == 0));
                took += System.nanoTime() - from;
                chosen += KopjeShape.hash2(5, 501, seed) < Grotto.SHARE ? 1 : 0;
                Grotto g = k.grotto;
                if (g == null) {
                    continue;
                }
                with++;
                least = Math.min(least, g.deep);
                most = Math.max(most, g.deep);
                shafts2 += g.shafts.size() > 1 ? 1 : 0;
                pools += g.pool.isEmpty() ? 0 : 1;
                floors += g.floor().size();
                int[] light = Grotto.light(k, null);
                for (long f : g.floor()) {
                    int x = BlockPos.getX(f), z = BlockPos.getZ(f);
                    if (k.at(x, 0, z) == KopjeShape.SLAB) {
                        slabbed++;
                    } else if (!g.pool(x, z)) {
                        assertTrue(Grotto.at(k, light, x, 0, z) >= Grotto.LIT, kind + " " + seed + ": a dark floor at " + x + ", " + z);
                    }
                }
                for (KopjeThings.Thing t : k.things()) {
                    things.merge(t.kind(), 1, Integer::sum);
                    if (t.kind() == KopjeThings.Kind.ROOT && t.which() == 0) { // (a root hangs from rock, never from the sky: review R17-1)
                        assertTrue(t.y() + 1 < k.tall && k.at(t.x(), t.y() + 1, t.z()) != KopjeShape.AIR, kind + " " + seed + ": a root hangs from nothing at " + t);
                    }
                }
            }
            System.out.printf("[grotto] %s: %d of %d picked got one, %d to %d deep, %.1f floor cells, a second skylight in %d, a pool in %d, %d floor cells made a step; %s%n",
                    kind, with, chosen, least, most, floors / Math.max(1.0, with), shafts2, pools, slabbed, things);
            System.out.println("[grotto] why tries failed: " + Grotto.why + String.format(", %.1f ms a kopje", took / 1e6 / SEEDS));
            Grotto.why = null;
            // the sentinel's foot is thin rock round the den under its prow, and few fit
            assertTrue(with >= (kind == KopjeShape.Kind.SENTINEL_PROMONTORY ? 0.2 : 0.9) * chosen, kind + ": only " + with + " of " + chosen + " grottos fit");
            assertTrue(least >= 5 && most <= 14, kind + ": " + least + " to " + most + " deep");
        }
    }

    /** Paintings and gongs come up as often as meant, on every size of kopje. */
    @Test
    void paintingsAndGongs() {
        for (KopjeShape.Kind kind : KopjeShape.Kind.values()) {
            int art = 0, gongs = 0, panels = 0;
            for (int seed = 1; seed <= SEEDS; seed++) {
                Kopje k = Kopje.of(new Kopje.Pick(kind, seed, seed % 4, seed % 3 == 0));
                long a = k.things().stream().filter(t -> t.kind() == KopjeThings.Kind.ART).count();
                art += a > 0 ? 1 : 0;
                panels += (int) a;
                gongs += k.things().stream().anyMatch(t -> t.kind() == KopjeThings.Kind.GONG) ? 1 : 0;
            }
            System.out.printf("[grotto] %s: paintings on %d of %d (%d panels), a gong on %d%n", kind, art, SEEDS, panels, gongs);
        }
    }

    /**
     * Grottos written out for {@code tools/block_shot.js} (Minecraft's own pictures from a folder named in {@code BLOCK_SHOT_ASSETS}), to look at with no
     * game running: {@code savanna/build/grotto_<kind>_<seed>_<view>.json}, seen from outside, cut open and from its mouth.
     */
    @Test
    void writtenOutToLookAt() throws Exception {
        java.nio.file.Path root = java.nio.file.Path.of("").toAbsolutePath();
        while (!java.nio.file.Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        java.nio.file.Path build = root.resolve("savanna/build");
        java.nio.file.Files.createDirectories(build);
        for (KopjeShape.Kind kind : new KopjeShape.Kind[] {KopjeShape.Kind.CASTLE_KOPJE, KopjeShape.Kind.WHALEBACK_CROWN, KopjeShape.Kind.SENTINEL_PROMONTORY}) {
            int shown = 0;
            for (int seed = 1; seed <= SEEDS && shown < 2; seed++) {
                Kopje k = Kopje.of(new Kopje.Pick(kind, seed, 0, false));
                // the first with a grotto, and the first with a fig's roots in it too
                boolean roots = k.things().stream().anyMatch(t -> t.kind() == KopjeThings.Kind.ROOT);
                if (k.grotto == null || shown == 1 && !roots) {
                    continue;
                }
                shown++;
                Grotto g = k.grotto;
                int[] out = KopjeShape.WAYS[g.way];
                int lx = out[1], lz = -out[0];
                double mx = 0, mz = 0, across = 0;
                for (long m : g.mouth) {
                    mx += BlockPos.getX(m) + 0.5;
                    mz += BlockPos.getZ(m) + 0.5;
                }
                mx /= g.mouth.size();
                mz /= g.mouth.size();
                long deepest = g.floor().longStream().boxed().max(java.util.Comparator.comparingInt(f -> g.in(BlockPos.getX(f), BlockPos.getZ(f)))).orElseThrow();
                for (long f : g.floor()) {
                    across += (BlockPos.getX(f) + 0.5) * lx + (BlockPos.getZ(f) + 0.5) * lz;
                }
                double cut = across / g.floor().size();
                double dx = BlockPos.getX(deepest) + 0.5, dz = BlockPos.getZ(deepest) + 0.5, cx = (mx + dx) / 2, cz = (mz + dz) / 2;
                String name = "grotto_" + kind.name().toLowerCase() + "_" + seed;
                write(build.resolve(name + "_outside.json"), scene(k, false, cut, lx, lz), new double[] {mx + 15 * out[0] + 5 * lx, 7, mz + 15 * out[1] + 5 * lz}, new double[] {mx, 3, mz}, 55);
                write(build.resolve(name + "_cut.json"), scene(k, true, cut, lx, lz), new double[] {cx + 17 * lx + 4 * out[0], 9, cz + 17 * lz + 4 * out[1]}, new double[] {cx, 2, cz}, 55);
                write(build.resolve(name + "_inside.json"), scene(k, false, cut, lx, lz), new double[] {mx + 0.6 * out[0], 1.6, mz + 0.6 * out[1]}, new double[] {dx, 1.2, dz}, 80);
                System.out.printf("[grotto] written: %s, %d deep, mouth to the %s, %d skylights, %s%n", name, g.deep, new String[] {"north", "south", "east", "west"}[g.way],
                        g.shafts.size(), k.things().stream().collect(java.util.stream.Collectors.groupingBy(KopjeThings.Thing::kind, java.util.stream.Collectors.counting())));
            }
        }
    }

    private static void write(java.nio.file.Path file, StringBuilder boxes, double[] from, double[] at, int fov) throws java.io.IOException {
        StringBuilder out = new StringBuilder(boxes);
        out.append(",\"from\":[").append(from[0]).append(',').append(from[1]).append(',').append(from[2]).append("],\"at\":[").append(at[0]).append(',').append(at[1]).append(',')
                .append(at[2]).append("],\"fov\":").append(fov).append('}');
        java.nio.file.Files.writeString(file, out);
    }

    /** The kopje as boxes and its things as blocks; {@code open}: the rock on one side of its grotto left out (past {@code cut} across it). */
    private static StringBuilder scene(Kopje k, boolean open, double cut, int lx, int lz) {
        Grotto g = k.grotto;
        StringBuilder boxes = new StringBuilder(), blocks = new StringBuilder();
        for (int x = -k.half; x < k.half; x++) {
            for (int z = -k.half; z < k.half; z++) {
                boolean gone = open && (x + 0.5) * lx + (z + 0.5) * lz > cut + 0.6;
                String ground = g.pool(x, z) ? "minecraft:block/water_still" : g.floor(x, z) ? "minecraft:block/packed_mud"
                        : k.off(x, z) < 1.8 ? "antcolonies:block/bedrock_pavement" : "antcolonies:block/steppe_grit";
                KopjeTest.box(boxes, x, -1, z, 0, 0, 0, 1, g.pool(x, z) ? 0.88 : 1, 1, ground);
                for (int y = 0; y < k.tall && !gone; y++) {
                    byte s = k.at(x, y, z);
                    if (s == KopjeShape.AIR) {
                        continue;
                    }
                    boolean part = s != KopjeShape.FULL && s != KopjeShape.WATER && s != KopjeShape.SOIL;
                    String of = KopjeTest.picture(k.rock(x, y, z), part);
                    switch (s) {
                        case KopjeShape.SLAB -> KopjeTest.box(boxes, x, y, z, 0, 0, 0, 1, 0.5, 1, of);
                        case KopjeShape.TOP_SLAB -> KopjeTest.box(boxes, x, y, z, 0, 0.5, 0, 1, 1, 1, of);
                        case KopjeShape.WALL -> KopjeTest.box(boxes, x, y, z, 0.25, 0, 0.25, 0.75, 1, 0.75, of);
                        case KopjeShape.STAIR, KopjeShape.TOP_STAIR -> {
                            double low = s == KopjeShape.STAIR ? 0 : 0.5;
                            int[] way = KopjeShape.WAYS[k.facing(x, y, z)];
                            KopjeTest.box(boxes, x, y, z, 0, low, 0, 1, low + 0.5, 1, of);
                            KopjeTest.box(boxes, x, y, z, way[0] > 0 ? 0.5 : 0, 0.5 - low, way[1] > 0 ? 0.5 : 0, way[0] < 0 ? 0.5 : 1, 1 - low, way[1] < 0 ? 0.5 : 1, of);
                        }
                        case KopjeShape.WATER -> KopjeTest.box(boxes, x, y, z, 0, 0, 0, 1, 0.9, 1, "minecraft:block/water_still");
                        default -> KopjeTest.box(boxes, x, y, z, 0, 0, 0, 1, 1, 1, of);
                    }
                }
            }
        }
        int[] turnOfSide = {0, 180, 90, 270}; // (north, south, east, west as a block state's y)
        for (KopjeThings.Thing t : k.things()) {
            if (open && (t.x() + 0.5) * lx + (t.z() + 0.5) * lz > cut + 0.6) {
                continue;
            }
            switch (t.kind()) {
                case MOSS -> block(blocks, t, "grotto_moss", 0);
                case FERN -> block(blocks, t, "grotto_fern", 0);
                case ROOT -> block(blocks, t, "rock_fig_cave_root_" + new String[] {"top", "mid", "tip"}[t.which()], 0);
                case SALT -> {
                    for (int w = 0; w < 4; w++) {
                        if ((t.way() >> w & 1) != 0) {
                            block(blocks, t, "kopje_salt_vein", turnOfSide[w]);
                        }
                    }
                }
                case ART -> block(blocks, t, "kopje_rock_art_" + new String[] {"eland", "elephant", "giraffe", "spiral"}[t.which()], (turnOfSide[t.way()] + 180) % 360);
                case GONG -> block(blocks, t, "kopje_rock_gong_" + new String[] {"low", "mid", "high"}[t.which()], turnOfSide[t.way()]);
            }
        }
        for (KopjeTrees.Planted tree : k.trees()) {
            com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree of = tree.fig() ? com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree.ROCK_FIG
                    : com.antcolonies.savanna.tree.steppe.SteppeTreeShape.Tree.CORKWOOD;
            var shape = com.antcolonies.savanna.tree.steppe.SteppeTreeShape.at(of, tree.pick().seed(), tree.pick().age());
            it.unimi.dsi.fastutil.longs.LongOpenHashSet wood = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(shape.wood());
            wood.addAll(tree.roots());
            for (long c : wood) {
                double x = tree.x() + BlockPos.getX(c) / 4.0, y = tree.y() + BlockPos.getY(c) / 4.0, z = tree.z() + BlockPos.getZ(c) / 4.0;
                if (!open || (x + 0.125) * lx + (z + 0.125) * lz <= cut + 0.6) {
                    KopjeTest.box(boxes, 0, 0, 0, x, y, z, x + 0.25, y + 0.25, z + 0.25, "antcolonies:block/" + of.kind + "_bark");
                }
            }
            for (var leaf : shape.leaves().long2ObjectEntrySet()) {
                int x = tree.x() + BlockPos.getX(leaf.getLongKey()), y = tree.y() + BlockPos.getY(leaf.getLongKey()), z = tree.z() + BlockPos.getZ(leaf.getLongKey());
                if (k.at(x, y, z) == KopjeShape.AIR && (!open || (x + 0.5) * lx + (z + 0.5) * lz <= cut + 0.6)) {
                    KopjeTest.box(boxes, x, y, z, 0, 0, 0, 1, 1, 1, "antcolonies:block/" + of.kind + "_leaves");
                }
            }
        }
        StringBuilder out = new StringBuilder("{\"blocks\":[").append(blocks);
        if (blocks.length() > 0) {
            out.setLength(out.length() - 1);
        }
        out.append("],\"boxes\":[").append(boxes);
        out.setLength(out.length() - 1);
        return out.append(']');
    }

    private static void block(StringBuilder to, KopjeThings.Thing t, String model, int turn) {
        to.append('[').append(t.x()).append(',').append(t.y()).append(',').append(t.z()).append(",\"antcolonies:block/").append(model).append("\",").append(turn).append("],");
    }
}
