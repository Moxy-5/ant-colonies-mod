package com.antcolonies.savanna.worldgen.kopje;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.tree.steppe.SteppeTreeShape;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

/** The kopjes as they stand in the land ({@link Kopje}): the way up, the pools whole, no block in the air, the dens' light. */
class KopjeTest {
    /** A player gets onto every kopje, jumping a block at a time, and to the top of the great rocks but the castle's, by a few fallen blocks; a tor's boulder goes on balancing. */
    @Test
    void everyKopjeCanBeClimbed() {
        for (KopjeShape.Kind kind : KopjeShape.Kind.values()) {
            int most = 0, least = 99, low = 99, top = 0;
            long took = 0;
            for (int seed = 1; seed <= 40; seed++) {
                long from = System.nanoTime();
                Kopje k = Kopje.of(new Kopje.Pick(kind, seed, seed % 4, seed % 3 == 0));
                took += System.nanoTime() - from;
                int high = k.climbed()[2];
                most = Math.max(most, k.fallen);
                least = Math.min(least, k.fallen);
                low = Math.min(low, high);
                top += high >= 2 * k.tall - 10 ? 1 : 0;
            }
            System.out.printf("[kopjes] %s: %d to %d fallen blocks, the highest spot got at never lower than %.1f, near the top in %d of 40, %.1f ms each%n",
                    kind, least, most, low / 2.0, top, took / 40e6);
            assertTrue(low >= (kind.hero ? 12 : 3), kind + ": one can only be climbed " + low / 2.0 + " blocks");
            assertTrue(most <= (kind.hero ? 25 : 7), kind + ": " + most + " fallen blocks");
            assertTrue(kind != KopjeShape.Kind.SENTINEL_PROMONTORY && kind != KopjeShape.Kind.WHALEBACK_CROWN || top >= 38, kind + ": only " + top + " of 40 to the top");
            assertTrue(kind != KopjeShape.Kind.BALANCING_TOR || most <= 2, "a stair up to a balancing boulder");
        }
    }

    /**
     * The six written out for {@code tools/block_shot.js} as plain boxes, to look at with no game running: {@code savanna/build/kopje_*.json}
     * (Minecraft's own pictures from a folder named in {@code BLOCK_SHOT_ASSETS}).
     */
    @Test
    void writtenOutToLookAt() throws Exception {
        for (KopjeShape.Kind kind : KopjeShape.Kind.values()) {
            int rooted = 1; // (the third: the first one with a fig)
            while (Kopje.of(new Kopje.Pick(kind, rooted, 0, false)).trees().stream().noneMatch(KopjeTrees.Planted::fig)) {
                rooted++;
            }
            for (int seed : new int[] {42, 7, rooted}) {
                Kopje k = Kopje.of(new Kopje.Pick(kind, seed, 0, false));
                StringBuilder out = new StringBuilder("{\"blocks\":[],\"boxes\":[");
                for (int x = -k.half; x < k.half; x++) {
                    for (int z = -k.half; z < k.half; z++) {
                        box(out, x, -1, z, 0, 0, 0, 1, 1, 1, k.off(x, z) < 1.8 ? "antcolonies:block/bedrock_pavement" : "antcolonies:block/steppe_grit");
                        for (int y = 0; y < k.tall; y++) {
                            byte s = k.at(x, y, z);
                            if (s == KopjeShape.AIR) {
                                continue;
                            }
                            boolean part = s != KopjeShape.FULL && s != KopjeShape.WATER && s != KopjeShape.SOIL;
                            String of = picture(k.rock(x, y, z), part);
                            switch (s) {
                                case KopjeShape.SLAB -> box(out, x, y, z, 0, 0, 0, 1, 0.5, 1, of);
                                case KopjeShape.TOP_SLAB -> box(out, x, y, z, 0, 0.5, 0, 1, 1, 1, of);
                                case KopjeShape.WALL -> box(out, x, y, z, 0.25, 0, 0.25, 0.75, 1, 0.75, of);
                                case KopjeShape.STAIR, KopjeShape.TOP_STAIR -> {
                                    double low = s == KopjeShape.STAIR ? 0 : 0.5;
                                    int[] way = KopjeShape.WAYS[k.facing(x, y, z)];
                                    box(out, x, y, z, 0, low, 0, 1, low + 0.5, 1, of);
                                    box(out, x, y, z, way[0] > 0 ? 0.5 : 0, 0.5 - low, way[1] > 0 ? 0.5 : 0, way[0] < 0 ? 0.5 : 1, 1 - low, way[1] < 0 ? 0.5 : 1, of);
                                }
                                case KopjeShape.WATER -> box(out, x, y, z, 0, 0, 0, 1, 0.9, 1, of);
                                default -> box(out, x, y, z, 0, 0, 0, 1, 1, 1, of);
                            }
                        }
                    }
                }
                for (KopjeTrees.Planted tree : k.trees()) {
                    SteppeTreeShape.Tree of = tree.fig() ? SteppeTreeShape.Tree.ROCK_FIG : SteppeTreeShape.Tree.CORKWOOD;
                    SteppeTreeShape.Shape shape = SteppeTreeShape.at(of, tree.pick().seed(), tree.pick().age());
                    LongOpenHashSet wood = new LongOpenHashSet(shape.wood());
                    wood.addAll(tree.roots());
                    for (long c : wood) {
                        double x = tree.x() + BlockPos.getX(c) / 4.0, y = tree.y() + BlockPos.getY(c) / 4.0, z = tree.z() + BlockPos.getZ(c) / 4.0;
                        box(out, 0, 0, 0, x, y, z, x + 0.25, y + 0.25, z + 0.25, "antcolonies:block/" + of.kind + (shape.dead() ? "_dead_bark" : "_bark"));
                    }
                    for (var leaf : shape.leaves().long2ObjectEntrySet()) {
                        int x = tree.x() + BlockPos.getX(leaf.getLongKey()), y = tree.y() + BlockPos.getY(leaf.getLongKey()), z = tree.z() + BlockPos.getZ(leaf.getLongKey());
                        if (k.at(x, y, z) == KopjeShape.AIR) {
                            box(out, x, y, z, 0, 0, 0, 1, 1, 1, "antcolonies:block/" + of.kind + "_leaves" + (leaf.getValue() == SteppeTreeShape.Leaf.FLUSH ? "_flush" : ""));
                        }
                    }
                }
                out.setCharAt(out.length() - 1, ']');
                java.nio.file.Path root = java.nio.file.Path.of("").toAbsolutePath();
                while (!java.nio.file.Files.exists(root.resolve("settings.gradle"))) {
                    root = root.getParent();
                }
                java.nio.file.Path build = root.resolve("savanna/build");
                java.nio.file.Files.createDirectories(build);
                java.nio.file.Files.writeString(build.resolve("kopje_" + kind.name().toLowerCase() + "_" + (seed == rooted ? "fig" : seed) + ".json"), out.append('}'));
            }
        }
    }

    private static void box(StringBuilder to, int x, int y, int z, double x0, double y0, double z0, double x1, double y1, double z1, String of) {
        to.append('[').append(x + x0).append(',').append(y + y0).append(',').append(z + z0).append(',').append(x + x1).append(',').append(y + y1).append(',')
                .append(z + z1).append(",\"").append(of).append("\"],");
    }

    private static String picture(byte rock, boolean cut) {
        return switch (rock) {
            case KopjeShape.GRIT -> "antcolonies:block/steppe_grit";
            case KopjeShape.POOL -> "minecraft:block/brown_terracotta";
            case KopjeShape.WARM -> "minecraft:block/andesite";
            case KopjeShape.DARK, KopjeShape.STREAK, KopjeShape.WET -> "minecraft:block/tuff";
            case KopjeShape.ACCENT -> "minecraft:block/cobblestone";
            case KopjeShape.BASE -> cut ? "minecraft:block/andesite" : "minecraft:block/packed_mud";
            default -> cut ? "minecraft:block/andesite" : "minecraft:block/dripstone_block";
        };
    }
}
