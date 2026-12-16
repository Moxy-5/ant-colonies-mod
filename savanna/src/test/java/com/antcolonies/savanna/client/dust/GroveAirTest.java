package com.antcolonies.savanna.client.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import com.antcolonies.savanna.animal.SongHours;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.antcolonies.savanna.block.MopaneLeavesBlock.Coat;
import com.antcolonies.savanna.block.MopaneLeavesBlock;
import com.antcolonies.savanna.registry.MopaneBlocks;
import com.antcolonies.savanna.tree.TreeStage;
import com.antcolonies.savanna.tree.mopane.MopanePlacer;
import com.antcolonies.savanna.tree.mopane.MopaneShape;
import com.antcolonies.savanna.worldgen.TreePlacer;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.world.level.block.state.BlockState;

/**
 * The air of the red thornveld's groves ({@link GroveAir}) over land made up here: as thick as on Neon's page close by, gone by 28 blocks, none by the Particles setting's Minimal, in the
 * rain or where there is no grove; and the hours of its sun specks, its steam and its voices. What it costs is printed.
 */
class GroveAirTest {
    /** The page's still air and full gust. */
    private static final double LULL = 0, GUST = 1;

    private static GroveAir.Column under(Coat coat) {
        GroveAir.Column c = new GroveAir.Column();
        c.ground = 64;
        c.crown = coat;
        c.under = 69;
        return c;
    }

    private static GroveAir.Column clay(boolean ours) {
        GroveAir.Column c = new GroveAir.Column();
        c.ground = 64;
        c.clay = true;
        c.ours = ours;
        return c;
    }

    /** Leaves let go as numbers: each is in the air {@code up} seconds, as one that sinks 5 blocks and lies a while is. */
    private static final class Leaves implements GroveAir.Leaf {
        final List<double[]> all = new ArrayList<>();
        int now;

        @Override
        public void falls(double x, double y, double z, int picture) {
            all.add(new double[] {x, y, z, picture, now});
        }

        int up(double seconds) {
            return (int) all.stream().filter(l -> now - l[4] < seconds * 20).count();
        }
    }

    private record Blown(GroveAir air, DustBits bits, Leaves leaves) {
        static Blown fresh() {
            return new Blown(new GroveAir(new Random(5)), new DustBits(), new Leaves());
        }

        Blown on(GroveAir.Canopy land, double gust, double leaf, double specks, double wisps, int seconds) {
            DustGround none = (x, z) -> new DustGround.Column();
            for (int t = 0; t < seconds * 20; t++) {
                leaves.now++;
                bits.step(0.05F, none);
                air.tick(land, bits, leaves, leaves.up(10), 0.5, 65.62, 0.5, -1, 0, gust, leaf, specks, wisps);
            }
            return this;
        }
    }

    /** Neon's scene: 16 blocks square, four trees of 15 blocks of crown each, red clay between. */
    private static final GroveAir.Canopy PAGE = (x, z) -> {
        GroveAir.Column nothing = new GroveAir.Column();
        if (x < -8 || x >= 8 || z < -8 || z >= 8) {
            nothing.ground = 64;
            return nothing;
        }
        int dx = Math.min(Math.abs(x + 4), Math.abs(x - 4)), dz = Math.min(Math.abs(z + 4), Math.abs(z - 4));
        return dx * dx + dz * dz <= 4 && dx + dz < 3 ? under(Coat.COPPER) : clay(true);
    };

    @Test
    void itIsAsThickAsOnThePage() {
        double[] calm = new double[3], gust = new double[3];
        for (int seed = 0; seed < 8; seed++) {
            for (double[] in : new double[][] {calm, gust}) {
                Blown b = new Blown(new GroveAir(new Random(seed)), new DustBits(), new Leaves()).on(PAGE, in == calm ? LULL : GUST, 1, 1, 1, 60);
                in[0] += b.leaves.up(10) / 8.0;
                in[1] += b.bits.countOf(DustBits.MOTE, DustBits.MOTE + 1) / 8.0;
                in[2] += b.bits.countOf(DustBits.STEAM, DustBits.STEAM + 1) / 8.0;
            }
        }
        System.out.printf(Locale.ROOT, "on the page's 16 by 16 blocks: %.0f leaves in still air, %.0f in a gust (Neon's 18 and 42); %.0f specks (46), %.0f wisps of steam (26)%n", calm[0], gust[0], calm[1], calm[2]);
        assertEquals(18, calm[0], 6, "leaves in still air");
        assertEquals(42, gust[0], 10, "leaves in a gust");
        assertEquals(46, calm[1], 10, "specks");
        assertEquals(26, calm[2], 9, "wisps of steam");
    }

    @Test
    void nothingPastTwentyEightBlocksAndNeverMoreThanTheMost() {
        Blown b = Blown.fresh().on((x, z) -> Math.floorMod(x + z, 2) == 0 ? under(Coat.COPPER) : clay(true), GUST, 1, 1, 1, 90); // (more grove than there ever is)
        assertTrue(b.leaves.all.stream().allMatch(l -> Math.hypot(Math.hypot(l[0] - 0.5, l[2] - 0.5), l[1] - 65.62) < GroveAir.FAR), "a leaf farther off than that");
        long near = b.leaves.all.stream().filter(l -> Math.hypot(l[0] - 0.5, l[2] - 0.5) < 11).count(), edge = b.leaves.all.stream().filter(l -> Math.hypot(l[0] - 0.5, l[2] - 0.5) > 24).count();
        assertTrue(near > 10 * edge, near + " leaves near and " + edge + " at the edge");
        for (int i = 0; i < b.bits.count(); i++) {
            assertTrue(Math.hypot(b.bits.x[i] - 0.5, b.bits.z[i] - 0.5) < GroveAir.FAR + 4, "dust farther off than that"); // (they drift a little)
        }
        assertTrue(b.leaves.up(10) <= GroveAir.MOST_LEAVES && b.bits.countOf(DustBits.MOTE, DustBits.MOTE + 1) <= GroveAir.MOST_MOTES
                && b.bits.countOf(DustBits.STEAM, DustBits.STEAM + 1) <= GroveAir.MOST_STEAM, "more than the most");
        assertEquals(GroveAir.MOST_LEAVES, b.leaves.up(10), "and so thick a grove has as many as there may be");
        // from 30 blocks up over the grove there is nothing to see
        GroveAir high = new GroveAir(new Random(1));
        Leaves none = new Leaves();
        for (int t = 0; t < 400; t++) {
            high.tick((x, z) -> under(Coat.COPPER), b.bits, none, 0, 0.5, 100, 0.5, -1, 0, 1, 1, 0, 0);
        }
        assertTrue(none.all.isEmpty(), "leaves fall far below an eye up in the air");
    }

    @Test
    void theSettingTheRainAndTheLandHaveTheirSay() {
        Blown off = Blown.fresh().on(PAGE, GUST, 0, 0, 0, 20);
        assertTrue(off.leaves.all.isEmpty() && off.bits.count() == 0, "something though nothing is wanted");
        Blown half = Blown.fresh().on((x, z) -> under(Coat.COPPER), GUST, 0.5, 0, 0, 60);
        assertEquals(GroveAir.MOST_LEAVES / 2, half.leaves.up(10), 1, "leaves on Decreased");
        Blown bare = Blown.fresh().on((x, z) -> new GroveAir.Column(), GUST, 1, 1, 1, 20);
        assertTrue(bare.leaves.all.isEmpty() && bare.bits.count() == 0, "something over land that is not there");
        Blown plain = Blown.fresh().on((x, z) -> clay(false), GUST, 1, 1, 1, 30);
        assertEquals(0, plain.bits.count(), "the gold plain's few red patches steam, with no thornveld about");
    }

    /** Copper crowns drop copper leaves, golden ones mostly golden, green ones few and green. */
    @Test
    void aCrownDropsItsOwnLeaves() {
        Blown copper = Blown.fresh().on((x, z) -> under(Coat.COPPER), LULL, 1, 0, 0, 120), ochre = Blown.fresh().on((x, z) -> under(Coat.OCHRE), LULL, 1, 0, 0, 120);
        assertTrue(copper.leaves.all.stream().allMatch(l -> l[3] <= 1) && copper.leaves.all.stream().anyMatch(l -> l[3] == 0) && copper.leaves.all.stream().anyMatch(l -> l[3] == 1), "a copper crown's");
        double golden = ochre.leaves.all.stream().filter(l -> l[3] == 2 || l[3] == 3).count() / (double) ochre.leaves.all.size();
        assertEquals(0.72, golden, 0.12, "a golden crown's golden share");
        GroveAir.Canopy small = (x, z) -> Math.hypot(x, z) < 5 ? under(Coat.OLIVE) : new GroveAir.Column(), copperSmall = (x, z) -> Math.hypot(x, z) < 5 ? under(Coat.COPPER) : new GroveAir.Column();
        int green = Blown.fresh().on(small, LULL, 1, 0, 0, 200).leaves.all.size(), red = Blown.fresh().on(copperSmall, LULL, 1, 0, 0, 200).leaves.all.size();
        assertTrue(green > 0 && green < red * 0.45, green + " leaves from a green crown, " + red + " from a copper one");
    }

    /** A speck drifts through the shade between the ground and the crown, a wisp goes up and spreads, and neither asks the ground anything. */
    @Test
    void specksHangInTheShadeAndSteamRises() {
        DustBits bits = new DustBits();
        GroveAir air = new GroveAir(new Random(3));
        Leaves none = new Leaves();
        DustGround wall = (x, z) -> { // (ground that would take any other bit away)
            DustGround.Column c = new DustGround.Column();
            c.top = 90;
            return c;
        };
        Vector3f right = new Vector3f(1, 0, 0), up = new Vector3f(0, 1, 0);
        float[] corners = new float[12];
        int specks = 0, wisps = 0;
        for (int t = 0; t < 600; t++) {
            bits.step(0.05F, wall);
            air.tick(PAGE, bits, none, 0, 0.5, 65.62, 0.5, -1, 0, 0.3, 0, 1, 1);
            for (int i = 0; i < bits.count(); i++) {
                boolean speck = bits.picture[i] < DustBits.STEAM;
                specks += speck ? 1 : 0;
                wisps += speck ? 0 : 1;
                assertTrue(speck ? bits.y[i] > 64.2 && bits.y[i] < 68.5 : bits.y[i] >= 64.1 && bits.y[i] < 67.5, (speck ? "a speck " : "a wisp ") + (bits.y[i] - 64) + " over the ground");
                float thick = bits.card(i, 0.5F, 0.5, 65.62, 30, right, up, corners);
                assertTrue(thick >= 0 && thick <= 1, "thickness " + thick);
                if (thick > 0) {
                    double wide = Math.abs(corners[3] - corners[0]), tall = Math.abs(corners[10] - corners[1]);
                    assertEquals(speck ? 1 : 1.35, tall / wide, 0.01, "how tall for its width");
                }
            }
        }
        assertTrue(specks > 5000 && wisps > 3000, specks + " specks and " + wisps + " wisps seen");
    }

    @Test
    void eachHasItsHours() {
        assertTrue(GroveAir.specks(10500) == 1 && GroveAir.specks(6000) > 0.6 && GroveAir.specks(6000) < 0.7 && GroveAir.specks(18000) == 0 && GroveAir.specks(0) == 0, "the sun specks");
        assertTrue(SongHours.cicadas(6500) == 1 && SongHours.cicadas(2500) == 0 && SongHours.cicadas(12000) == 0 && SongHours.cicadas(18000) == 0, "the cicadas");
        assertTrue(SongHours.crickets(13500) == 1 && SongHours.crickets(6000) == 0 && SongHours.crickets(20000) > 0.4 && SongHours.crickets(20000) < 0.7 && SongHours.crickets(23500) == 0, "the crickets");
        for (long t = 0; t < 24000; t += 10) { // (none of them begins or ends with a jolt)
            assertTrue(Math.abs(GroveAir.specks(t + 10) - GroveAir.specks(t)) < 0.04 && Math.abs(SongHours.cicadas(t + 10) - SongHours.cicadas(t)) < 0.02
                    && Math.abs(SongHours.crickets(t + 10) - SongHours.crickets(t)) < 0.02, "a jump at " + t);
            assertTrue(SongHours.cicadas(t) == 0 || SongHours.crickets(t) == 0, "cicadas and crickets together at " + t);
        }
        assertTrue(GroveAir.steam(0, 6000) == 0 && GroveAir.steam(600, 6000) == 1 && GroveAir.steam(GroveAir.STEAMS, 6000) == 0 && GroveAir.steam(600, 15000) == 0, "the steam");
    }

    /**
     * The wind: the ear turned away from the nearest tree hears 65% of the other (the user's ask, 2026-12-14), near or far, in a lull or a gust; a gust swells the leaves far more than
     * the air; the leaves are heard only near trees and nothing past {@link GroveAir#FAR}; and nothing jumps as one walks.
     */
    @Test
    void theWindIsAllRound() {
        GroveAir.Wind wind = new GroveAir.Wind();
        double keenAir = 1.318, keenLeaves = 2.57; // (Wind's own)
        for (double gust = 0.05; gust <= 1; gust += 0.05) {
            for (double far = 0.5; far < GroveAir.FAR; far += 0.5) {
                wind.set(gust, far);
                double near = 1 - far / GroveAir.FAR, around = keenAir * wind.air * wind.air + keenLeaves * wind.leaves * wind.leaves;
                double tree = wind.tree * near; // (the tree's side: all of it in the ear turned to it, as Minecraft plays it, measured)
                assertEquals(0.65, Math.sqrt(around / (around + tree * tree)), 1e-9, "the far ear at gust " + gust + ", " + far + " off");
                assertTrue(wind.air <= 1 && wind.leaves <= 1 && wind.tree <= 1, "Minecraft plays nothing louder than 1");
                GroveAir.Wind step = new GroveAir.Wind().set(gust, far + 0.25);
                assertTrue(Math.abs(step.air - wind.air) < 0.01 && Math.abs(step.leaves - wind.leaves) < 0.01 && Math.abs(step.tree * (near - 0.25 / GroveAir.FAR) - tree) < 0.01, "a jump at " + far);
            }
        }
        GroveAir.Wind lull = new GroveAir.Wind().set(0.14, 4), gust = new GroveAir.Wind().set(1, 4);
        double airSwell = 20 * Math.log10(gust.air / lull.air), leavesSwell = 20 * Math.log10(gust.leaves / lull.leaves);
        assertTrue(airSwell > 5 && airSwell < 10 && leavesSwell > 15 && leavesSwell < 35, "a gust swells the air " + airSwell + " dB and the leaves " + leavesSwell);
        assertTrue(new GroveAir.Wind().set(1, 18).leaves == 0 && new GroveAir.Wind().set(1, 17).leaves > 0, "the leaves only near trees");
        GroveAir.Wind gone = new GroveAir.Wind().set(1, GroveAir.FAR);
        assertTrue(gone.air == 0 && gone.leaves == 0 && gone.tree == 0, "nothing past " + GroveAir.FAR);
    }

    /** Its cost with {@code LevelCanopy}'s reading left out (a game test measures that). */
    @Test
    void itCostsLittle() {
        GroveAir.Column[] land = {under(Coat.COPPER), clay(true)};
        GroveAir.Canopy grove = (x, z) -> land[x + z & 1];
        Blown b = Blown.fresh().on(grove, GUST, 1, 1, 1, 120);
        DustGround none = (x, z) -> new DustGround.Column();
        long start = System.nanoTime();
        for (int t = 0; t < 4000; t++) {
            b.bits.step(0.05F, none);
            b.air.tick(grove, b.bits, b.leaves, GroveAir.MOST_LEAVES, 0.5, 65.62, 0.5, -1, 0, GUST, 1, 1, 1);
        }
        double ms = (System.nanoTime() - start) / 1.0E6 / 4000;
        System.out.printf(Locale.ROOT, "the grove's air: %.4f ms a tick with %d specks and wisps%n", ms, b.bits.count());
        assertTrue(ms < 0.2, ms + " ms a tick");
    }

    /** A leaf sinks all the way, no faster than a leaf does, and goes farther with the wind than without. */
    @Test
    void aLeafRocksDownWithTheWind() {
        double[] went = new double[2];
        Random random = new Random(2);
        for (int n = 0; n < 200; n++) {
            for (int strong = 0; strong < 2; strong++) {
                LeafFall leaf = new LeafFall(random);
                double x = 0, y = 5, turned = 0;
                int age = 0;
                while (y > 0) {
                    leaf.tick(++age, -1, 0, strong);
                    x += leaf.dx;
                    y += leaf.dy;
                    turned = Math.max(turned, Math.abs(leaf.pitch - 0.55));
                    assertTrue(leaf.dy < -0.009 && leaf.dy > -0.04, "it sinks " + leaf.dy + " blocks a tick");
                }
                assertTrue(age > 120 && age < LeafFall.FALLS, "5 blocks down in " + age + " ticks");
                assertTrue(turned > 0.5, "it does not rock");
                went[strong] -= x / 200;
            }
        }
        assertTrue(went[0] > 1 && went[0] < 4 && went[1] > 10, "blocks downwind from 5 up: " + went[0] + " in still air, " + went[1] + " in a gust");
    }

    /**
     * A grove with its air, to look at with no game running: {@code RedThornveldTest}'s piece of land with the leaves, specks and steam over it, for
     * {@code node tools/block_shot.js <out.png> savanna/build/grove_air.json}.
     */
    @Test
    void aSceneToLookAt() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        Path file = root.resolve("savanna/build/thornveld_scene.json");
        Assumptions.assumeTrue(Files.exists(file), "no land to look at");
        JsonObject scene = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        grove(scene.getAsJsonArray("blocks"));
        Map<Long, GroveAir.Column> columns = new HashMap<>();
        for (JsonElement e : scene.getAsJsonArray("blocks")) {
            JsonArray b = e.getAsJsonArray();
            String name = b.get(3).getAsString().replaceFirst(".*/", "");
            GroveAir.Column c = columns.computeIfAbsent((long) b.get(0).getAsInt() << 32 | b.get(2).getAsInt() & 0xFFFFFFFFL, k -> new GroveAir.Column());
            int y = b.get(1).getAsInt();
            if (name.startsWith("mopane_leaves")) {
                c.under = c.crown == null ? y : Math.min(c.under, y);
                c.crown = name.contains("olive") ? Coat.OLIVE : name.contains("ochre") ? Coat.OCHRE : Coat.COPPER;
            } else if (y == 0) {
                c.ground = 1;
                c.clay = c.ours = name.startsWith("red_");
            }
        }
        double[] eye = new double[3], to = new double[3];
        String from = System.getenv("GROVE_FROM"), at = System.getenv("GROVE_AT");
        for (int k = 0; k < 3; k++) {
            eye[k] = Double.parseDouble((from == null ? "70,2.6,72" : from).split(",")[k]);
            to[k] = Double.parseDouble((at == null ? "56,3.4,58" : at).split(",")[k]);
        }
        boolean rained = System.getenv("GROVE_STEAM") != null;
        DustBits bits = new DustBits();
        GroveAir air = new GroveAir(new Random(4));
        record Flying(LeafFall fall, double[] p, int picture, int[] age) {
        }
        List<Flying> leaves = new ArrayList<>();
        Random random = new Random(8);
        for (int t = 0; t < 400; t++) {
            bits.step(0.05F, (x, z) -> new DustGround.Column());
            for (Flying f : leaves) {
                if (f.age[1] > 0) {
                    f.age[1]++;
                    continue;
                }
                f.fall.tick(++f.age[0], -0.97, 0.24, 0.6);
                f.p[0] += f.fall.dx;
                f.p[1] += f.fall.dy;
                f.p[2] += f.fall.dz;
                if (f.p[1] < 1.04) {
                    f.p[1] = 1.05;
                    f.age[1] = 1;
                    f.fall.lands();
                }
            }
            leaves.removeIf(f -> f.age[0] > LeafFall.FALLS || f.age[1] > LeafFall.LIES);
            air.tick((x, z) -> columns.getOrDefault((long) x << 32 | z & 0xFFFFFFFFL, new GroveAir.Column()), bits,
                    (x, y, z, picture) -> leaves.add(new Flying(new LeafFall(random), new double[] {x, y, z}, picture, new int[2])), leaves.size(), eye[0], eye[1], eye[2], -0.97, 0.24, 0.6, 1, 1, rained ? 1 : 0);
        }
        JsonArray cards = new JsonArray();
        String[] pictures = {"copper_0", "copper_1", "ochre_0", "ochre_1", "olive_0"};
        for (Flying f : leaves) {
            Quaternionf turn = new Quaternionf().rotateY(f.fall.yaw).rotateX(f.fall.pitch);
            float[] c = new float[12];
            for (int k = 0; k < 4; k++) {
                Vector3f v = new Vector3f(k == 0 || k == 3 ? -f.fall.half : f.fall.half, k < 2 ? -f.fall.half : f.fall.half, 0).rotate(turn);
                c[3 * k] = (float) (v.x + f.p[0] - eye[0]);
                c[3 * k + 1] = (float) (v.y + f.p[1] - eye[1]);
                c[3 * k + 2] = (float) (v.z + f.p[2] - eye[2]);
            }
            cards.add(card(c, eye, "mopane_leaf_" + pictures[f.picture], 1 - f.age[1] / (float) LeafFall.LIES));
        }
        Vector3f ahead = new Vector3f((float) (to[0] - eye[0]), (float) (to[1] - eye[1]), (float) (to[2] - eye[2])).normalize(), right = new Vector3f(ahead).cross(0, 1, 0).normalize(), up = new Vector3f(right).cross(ahead);
        float[] corners = new float[12];
        for (int i = 0; i < bits.count(); i++) {
            float thick = bits.card(i, 1, eye[0], eye[1], eye[2], right, up, corners);
            if (thick > 0) {
                cards.add(card(corners, eye, DustBits.file(bits.picture[i]), thick));
            }
        }
        scene.add("cards", cards);
        for (String key : new String[] {"from", "at"}) {
            JsonArray three = new JsonArray();
            for (double v : key.equals("from") ? eye : to) {
                three.add(v);
            }
            scene.add(key, three);
        }
        Files.writeString(root.resolve("savanna/build/grove_air.json"), scene.toString());
        System.out.println("a grove to look at: " + leaves.size() + " leaves, " + bits.count() + " specks and wisps");
    }

    /** Seven mopanes on that land, in the block models the game draws them with, on their leaf carpet. */
    private static void grove(JsonArray blocks) {
        int[][] feet = {{60, 62}, {53, 59}, {58, 53}, {66, 56}, {49, 52}, {65, 66}, {56, 68}};
        Map<Long, String> carpet = new HashMap<>();
        long seed = 0;
        for (int[] foot : feet) {
            do {
                seed++;
            } while (MopaneShape.dead(seed) || MopaneShape.form(seed) == MopaneShape.Form.SCRUB);
            TreePlacer.Placed tree = MopanePlacer.placed(seed, 1, TreeStage.LIVING);
            for (int i = 0; i < tree.size(); i++) {
                BlockState state = tree.states()[i];
                String name = state.getBlock() instanceof MopaneLeavesBlock
                        ? "mopane_leaves_" + state.getValue(MopaneLeavesBlock.COAT).getSerializedName() + (state.getValue(MopaneLeavesBlock.SHADE) ? "_shade" : "")
                        : MopaneBlocks.isWood(state) ? "mopane_log" : null;
                int x = foot[0] + tree.xs()[i], y = 1 + tree.ys()[i], z = foot[1] + tree.zs()[i];
                if (name == null || y < 1) {
                    continue;
                }
                put(blocks, x, y, z, name);
                if (name.startsWith("mopane_leaves")) {
                    carpet.merge((long) x << 32 | z & 0xFFFFFFFFL, Math.hypot(x - foot[0], z - foot[1]) < 2.6 ? "thick" : "sparse", (one, two) -> one.equals("thick") ? one : two);
                }
            }
        }
        for (int i = blocks.size() - 1; i >= 0; i--) { // (the land's own plants make room)
            JsonArray b = blocks.get(i).getAsJsonArray();
            if (b.get(1).getAsInt() > 0 && !b.get(3).getAsString().contains("mopane") && Math.hypot(b.get(0).getAsInt() - 58, b.get(2).getAsInt() - 60) < 15) {
                blocks.remove(i);
            }
        }
        carpet.forEach((at, how) -> put(blocks, (int) (at >> 32), 1, at.intValue(), "mopane_leaf_litter_" + how));
    }

    private static void put(JsonArray blocks, int x, int y, int z, String model) {
        JsonArray b = new JsonArray();
        b.add(x);
        b.add(y);
        b.add(z);
        b.add("antcolonies:block/" + model);
        b.add(0);
        blocks.add(b);
    }

    private static JsonArray card(float[] corners, double[] eye, String picture, float thick) {
        JsonArray card = new JsonArray(), where = new JsonArray();
        for (int k = 0; k < 12; k++) {
            where.add((float) (corners[k] + eye[k % 3]));
        }
        card.add(where);
        card.add("antcolonies:particle/" + picture);
        for (int k = 0; k < 3; k++) {
            card.add(1);
        }
        card.add(thick);
        return card;
    }
}
