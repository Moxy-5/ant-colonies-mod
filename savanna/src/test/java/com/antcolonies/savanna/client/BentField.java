package com.antcolonies.savanna.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.antcolonies.savanna.block.SwayingPlant;
import com.antcolonies.savanna.worldgen.DryGround;
import com.antcolonies.savanna.worldgen.GrassFields;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * A field of our grass with no game running, as {@link LilySway} bends it: grown by new land's own rule ({@link GrassFields}), each tuft the model's own faces, moved by the
 * same springs, pushes and bend. For {@code GrassInWindTest}, which blows on it and has it drawn ({@code node tools/block_shot.js}).
 */
public final class BentField {
    /** The flat ground the tufts stand on. */
    public static final int GROUND = 64;
    public final List<Tuft> tufts = new ArrayList<>();
    private final long seed;
    private final int half;

    /** One tuft: how it leans and its faces. */
    public static final class Tuft {
        final LilySway.Plant plant;
        private final List<LilySway.Mesh.Part> parts = new ArrayList<>();
        private final List<String> pictures = new ArrayList<>();
        public final boolean two;

        Tuft(LilySway.Plant plant, boolean two) {
            this.plant = plant;
            this.two = two;
        }

        public double x() {
            return plant.x;
        }

        public double z() {
            return plant.z;
        }

        /** How far over it is, in degrees. */
        public double lean() {
            return Math.toDegrees(Math.hypot(plant.spring.x, plant.spring.z));
        }

        public double leanX() {
            return plant.spring.x;
        }

        public double leanZ() {
            return plant.spring.z;
        }

        public boolean still() {
            return plant.still(0);
        }
    }

    /** Gold grass {@code half} blocks each way from 0, 0. */
    public BentField(long seed, int half) throws IOException {
        this.seed = seed;
        this.half = half;
        Path root = root();
        JsonObject model = JsonParser.parseString(Files.readString(root.resolve("savanna/src/main/resources/assets/antcolonies/models/block/dry_grass_tuft.json"))).getAsJsonObject();
        for (int x = -half; x < half; x++) {
            for (int z = -half; z < half; z++) {
                GrassFields.Plant plant = DryGround.kind(seed, x, z, 1) == DryGround.Kind.TURF ? GrassFields.plant(seed, x, z, 1) : GrassFields.Plant.NONE;
                if (plant == GrassFields.Plant.NONE) {
                    continue;
                }
                Tuft tuft = new Tuft(new LilySway.Plant(new BlockPos(x, GROUND, z), SwayingPlant.Feel.GRASS), plant == GrassFields.Plant.TALL);
                java.util.Random random = new java.util.Random(seed * 31 + x * 73471L + z * 9127L);
                double ox = random.nextDouble() * 0.5 - 0.25, oz = random.nextDouble() * 0.5 - 0.25;
                tuft.plant.x += ox;
                tuft.plant.z += oz;
                int look = random.nextInt(16);
                for (int up = 0; up < (tuft.two ? 2 : 1); up++) {
                    String name = tuft.two ? up == 0 ? "tall_dry_grass_bottom_dry" : "tall_dry_grass_top_dry" : "dry_grass_dry";
                    int looks = tuft.two ? 3 : 4, n = look;
                    for (JsonElement e : model.getAsJsonArray("elements")) {
                        LilySway.Mesh.Part part = new LilySway.Mesh.Part(null, 4);
                        face(part, e.getAsJsonObject(), look & 3, ox, up, oz);
                        tuft.parts.add(part.halved());
                        tuft.pictures.add("antcolonies:block/" + name + (n % looks == 0 ? "" : "_" + n % looks));
                        n++;
                    }
                }
                tufts.add(tuft);
            }
        }
    }

    public static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        return root;
    }

    /** The south face of one of the model's flat pieces, its corners in Minecraft's order (from its upper left down and round), turned a few quarters. */
    private static void face(LilySway.Mesh.Part part, JsonObject e, int quarters, double ox, double oy, double oz) {
        double[] from = numbers(e.getAsJsonArray("from")), to = numbers(e.getAsJsonArray("to")), about = {0, 0, 0};
        double angle = 0;
        if (e.has("rotation")) {
            about = numbers(e.getAsJsonObject("rotation").getAsJsonArray("origin"));
            angle = Math.toRadians(e.getAsJsonObject("rotation").get("angle").getAsDouble());
        }
        boolean south = e.getAsJsonObject("faces").has("south");
        double[][] corners = south ? new double[][] {{from[0], to[1], to[2]}, {from[0], from[1], to[2]}, {to[0], from[1], to[2]}, {to[0], to[1], to[2]}}
                : new double[][] {{to[0], to[1], to[2]}, {to[0], from[1], to[2]}, {to[0], from[1], from[2]}, {to[0], to[1], from[2]}};
        float[][] uv = {{0, 0}, {0, 16}, {16, 16}, {16, 0}};
        for (int i = 0; i < 4; i++) {
            double x = corners[i][0] - about[0], z = corners[i][2] - about[2];
            double tx = (x * Math.cos(angle) + z * Math.sin(angle) + about[0]) / 16 - 0.5, tz = (-x * Math.sin(angle) + z * Math.cos(angle) + about[2]) / 16 - 0.5;
            for (int q = 0; q < quarters; q++) {
                double was = tx;
                tx = -tz;
                tz = was;
            }
            part.addVertex((float) (tx + 0.5 + ox), (float) (corners[i][1] / 16 + oy), (float) (tz + 0.5 + oz), -1, uv[i][0], uv[i][1], 0, 0xF000F0, 0, 1, 0);
        }
    }

    private static double[] numbers(JsonArray a) {
        return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    /** A tick of these winds, and of a body's box going this way (one long) if one is there. */
    public void tick(List<? extends PlantWind> winds, AABB body, double wayX, double wayZ) {
        for (Tuft tuft : tufts) {
            LilySway.Plant plant = tuft.plant;
            plant.calm();
            if (body != null) {
                double[] to = LilySway.push(body, wayX, wayZ, plant.x, plant.z, 0.5);
                plant.spring.wantX += (float) (to[0] * plant.most() * to[2]);
                plant.spring.wantZ += (float) (to[1] * plant.most() * to[2]);
                plant.pushed = to[2] > 0;
            }
            plant.within(plant.most());
            for (PlantWind wind : winds) {
                if (plant.blow(wind, 1)) {
                    wind.mayTear(plant.x, GROUND + (tuft.two ? 2 : 1) * 0.7, plant.z);
                }
            }
            plant.within(plant.flat());
            plant.step();
        }
    }

    /** Every tuft's faces as they are drawn now, {@code out} taking them from the eye as the game's buffer does. Returns how many corners. */
    public int draw(VertexConsumer out, double eyeX, double eyeY, double eyeZ) {
        int[] n = {0};
        for (Tuft tuft : tufts) {
            each(tuft, out, eyeX, eyeY, eyeZ);
            n[0] += tuft.parts.size() * 8;
        }
        return n[0];
    }

    private static void each(Tuft tuft, VertexConsumer out, double eyeX, double eyeY, double eyeZ) {
        BlockPos pos = tuft.plant.pos;
        float ox = (float) (pos.getX() - eyeX), oy = (float) (pos.getY() - eyeY), oz = (float) (pos.getZ() - eyeZ);
        for (LilySway.Mesh.Part part : tuft.parts) {
            part.replay(new PlantPushClient.Bend(out, ox + 0.5F, oy, oz + 0.5F, tuft.two ? 2 : 1, tuft.plant.spring.x, tuft.plant.spring.z, 0, 0), ox, oy, oz);
        }
    }

    /** The field for {@code tools/block_shot.js}: the ground's blocks and every tuft's faces as cards, after these. */
    public JsonObject scene(JsonArray cards) {
        JsonObject scene = new JsonObject();
        JsonArray blocks = new JsonArray();
        for (int x = -half; x < half; x++) {
            for (int z = -half; z < half; z++) {
                DryGround.Kind kind = DryGround.kind(seed, x, z, 1);
                JsonArray block = new JsonArray();
                block.add(x);
                block.add(GROUND - 1);
                block.add(z);
                block.add("antcolonies:block/" + (kind == DryGround.Kind.TURF ? "straw_turf" : kind == DryGround.Kind.RED ? "red_earth" : "ochre_earth"));
                blocks.add(block);
            }
        }
        for (Tuft tuft : tufts) {
            for (int p = 0; p < tuft.parts.size(); p++) {
                Corners got = new Corners();
                BlockPos pos = tuft.plant.pos;
                tuft.parts.get(p).replay(new PlantPushClient.Bend(got, pos.getX() + 0.5F, pos.getY(), pos.getZ() + 0.5F, tuft.two ? 2 : 1, tuft.plant.spring.x, tuft.plant.spring.z, 0, 0),
                        pos.getX(), pos.getY(), pos.getZ());
                for (int k = 0; k + 3 < got.at.size(); k += 4) {
                    JsonArray card = new JsonArray(), where = new JsonArray(), uv = new JsonArray();
                    for (int i = 0; i < 4; i++) {
                        float[] c = got.at.get(k + i);
                        where.add(c[0]);
                        where.add(c[1]);
                        where.add(c[2]);
                        uv.add(c[3]);
                        uv.add(c[4]);
                    }
                    card.add(where);
                    card.add(tuft.pictures.get(p));
                    for (int i = 0; i < 4; i++) {
                        card.add(1);
                    }
                    card.add(uv);
                    cards.add(card);
                }
            }
        }
        scene.add("blocks", blocks);
        scene.add("cards", cards);
        return scene;
    }

    private static final class Corners implements VertexConsumer {
        final List<float[]> at = new ArrayList<>();

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            at.add(new float[] {x, y, z, u, v});
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
