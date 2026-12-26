package com.antcolonies.savanna.driver.nest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.antcolonies.savanna.entity.DriverAnt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a digger's soil: the little blocks that still stand in the wall just as the wall was drawn there ({@link WallLook}), with
 * the land's own way of drawing, so that nothing shows; the same blocks as they tip, fall and are swept past her ({@link
 * SwipeBits}); and the same again where they lie ({@link LyingSoil}). Each keeps its own piece of the wall's picture all the way.
 */
final class BitDrawer {
    private static final Direction[] SIDES = Direction.values();
    private static final int N = WallLook.numbers();

    /** What this pile's soil looks like: of its swipe in the wall, and of what lies there. */
    private static final class Taken {
        @Nullable
        SwipeBits bits;
        final Map<BlockPos, WallLook> looks = new HashMap<>();
        final Map<BlockPos, Integer> lights = new HashMap<>();
        int tick = -1;
        /** By place, of those that lie there: what each looks like, and which of its sides can be seen (a bit for each). */
        final Int2ObjectMap<Look> lying = new Int2ObjectOpenHashMap<>();
        int[] seen = {};
        /** How much the walls round it shade each (1: not at all), and that of every block a bit is in this tick, at its four corners. */
        float[] dim = {};
        final Map<BlockPos, float[]> shades = new HashMap<>();
        int[] lies = {};
        BlockPos from = BlockPos.ZERO;
        int landed = -1;
    }

    /** One bit: its place in the block it came from (its corners are told from there), its six sides, each with one colour for a speck of dust. {@code clear}: some have holes (turf's green edge). */
    private record Look(int x, int y, int z, List<List<WallLook.Face>> sides, float[][] dust, boolean clear) {
    }

    private final Matrix3f turn = new Matrix3f();
    private final Vector3f v = new Vector3f(), normal = new Vector3f();

    void draw(SoilPile pile, @Nullable SwipeBits bits, float now, Vec3 at, PoseStack poses, MultiBufferSource buffers, int light) {
        ClientLevel level = (ClientLevel) pile.level();
        Taken own = pile.drawn instanceof Taken there ? there : new Taken();
        pile.drawn = own;
        if (own.bits != bits) {
            own.bits = bits;
            own.looks.clear();
            own.landed = -1;
        }
        if (own.tick != pile.tickCount) {
            own.tick = pile.tickCount;
            own.lights.clear();
            own.shades.clear();
            // (at once, in case nobody looks this way later, and again just before they go)
            if (bits != null && (bits.waits(now) || own.looks.isEmpty() && bits.untouched())) {
                for (BlockPos block : bits.blocks) {
                    own.looks.put(block, WallLook.of(level, block, pile.look()));
                }
            }
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Matrix4f pose = poses.last().pose();
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());
        scooped(solid, pose, pile, own, level, now + (pile.tickCount - pile.clock()), at, eye, light);
        boolean clear = lying(solid, pose, pile, own, level, now, at, eye, light, false);
        if (bits != null) {
            clear |= flying(solid, pose, pile, own, level, now, at, eye, light, false);
            for (SwipeBits.Speck speck : bits.dust()) {
                float u = (now - speck.starts()) / (speck.lands() - speck.starts());
                if (u > 0 && u < 1 && !bits.bits().isEmpty() && bits.bits().get(0).look instanceof Look look) {
                    speck(solid, pose, new Vec3(Mth.lerp(u, speck.from().x, speck.to().x), Mth.lerp(u * u, speck.from().y, speck.to().y), Mth.lerp(u, speck.from().z, speck.to().z)), speck.size(),
                            look.dust, at, eye, light);
                }
            }
        }
        if (clear) {                                // (turf: its green edge lies over the earth)
            VertexConsumer over = buffers.getBuffer(RenderType.cutoutMipped());
            lying(over, pose, pile, own, level, now, at, eye, light, true);
            if (bits != null) {
                flying(over, pose, pile, own, level, now, at, eye, light, true);
            }
        }
    }

    // ---------------------------------------------------------------- in the wall and on the way

    /** True: some of it has holes and is still to be drawn. */
    private boolean flying(VertexConsumer into, Matrix4f pose, SoilPile pile, Taken own, ClientLevel level, float now, Vec3 at, Vec3 eye, int light, boolean clear) {
        SwipeBits bits = own.bits;
        boolean more = false;
        for (SwipeBits.Bit bit : bits.bits()) {
            if (!bit.out || bit.lies(now)) {
                continue;
            }
            if (bit.look == null) {
                WallLook wall = own.looks.computeIfAbsent(bit.block, b -> WallLook.of(level, b, pile.look()));
                bit.look = look(level, wall, bit.x, bit.y, bit.z, own.lights.computeIfAbsent(bit.block, b -> LevelRenderer.getLightColor(level, b)));
            }
            Look look = (Look) bit.look;
            more |= look.clear;
            if (clear && !look.clear) {
                continue;
            }
            if (bit.place >= 0) {
                own.lying.put(bit.place, look);     // (it will lie there looking as it does now)
            }
            float size = 1.0F, tone = 1.0F, free = 0.0F, dim = 1.0F;
            Vec3 middle = bit.middle;
            boolean loose = bit.loose(now);
            if (loose) {
                turn.rotation(bit.turns * bit.tipped(now), bit.axisX, 0, bit.axisZ);
                Vec3 in = bit.inLump(), pivot = bit.lump(now);
                turn.transform(v.set((float) in.x, (float) in.y, (float) in.z));
                middle = pivot.add(v.x, v.y, v.z);
                free = Math.min(1.0F, (now - bit.loose) / 6);
                if (now >= bit.hits) {
                    turn.rotation(bit.turns * bit.tipped(bit.hits), bit.axisX, 0, bit.axisZ).transform(v.set((float) in.x, (float) in.y, (float) in.z));
                    Vec3 end = bit.lump(bit.hits);
                    middle = bit.along(now, end.add(v.x, v.y, v.z));
                    turn.rotation(bit.rolled(now), bits.rollX(), 0, bits.rollZ()).rotate(bit.turns * bit.tipped(now), bit.axisX, 0, bit.axisZ);
                    size = bit.size(now);
                    tone = bit.place < 0 ? 1.0F : Mth.lerp(bit.way(now), 1.0F, tone(bit.place));
                }
            }
            if (loose) {
                dim = dim(level, own, middle);
            }
            for (Direction side : SIDES) {
                if (bits.seen(bit, side, now)) {
                    side(into, pose, look, side, middle, size, loose ? turn : null, tone, free, dim, at, eye, light, clear);
                }
            }
        }
        return more;
    }

    private static Look look(ClientLevel level, WallLook wall, int bx, int by, int bz, int inside) {
        List<List<WallLook.Face>> sides = new ArrayList<>();
        float[][] dust = new float[6][];
        boolean clear = false;
        for (Direction side : SIDES) {
            List<WallLook.Face> faces = wall.side(level, side, bx / 8F, by / 8F, bz / 8F, SwipeBits.BIT, inside);
            sides.add(faces);
            dust[side.ordinal()] = faces.get(0).at(0.5F, 0.5F);
            for (WallLook.Face face : faces) {
                clear |= face.clear();
            }
        }
        return new Look(bx, by, bz, sides, dust, clear);
    }

    /** One side of a little block whose middle is there, turned and pressed as told. */
    private void side(VertexConsumer into, Matrix4f pose, Look look, Direction side, Vec3 middle, float size, @Nullable Matrix3f turned, float tone, float free, float dim, Vec3 at,
            Vec3 eye, int light, boolean clear) {
        float px = (float) (middle.x - at.x), py = (float) (middle.y - at.y), pz = (float) (middle.z - at.z);
        float ex = (float) (eye.x - at.x), ey = (float) (eye.y - at.y), ez = (float) (eye.z - at.z);
        float ox = (look.x + 0.5F) * SwipeBits.BIT, oy = (look.y + 0.5F) * SwipeBits.BIT, oz = (look.z + 0.5F) * SwipeBits.BIT;
        for (WallLook.Face face : look.sides.get(side.ordinal())) {
            if (face.clear() != clear) {
                continue;
            }
            float shade = tone;
            normal.set(side.getStepX(), side.getStepY(), side.getStepZ());
            if (turned != null) {
                turned.transform(normal);
                shade *= shade(normal) / shade(side);
            }
            float[] c = face.corners();
            for (int i = 0; i < 4; i++) {
                int k = i * N;
                v.set((c[k] - ox) * size, (c[k + 1] - oy) * size, (c[k + 2] - oz) * size);
                if (turned != null) {
                    turned.transform(v);
                }
                v.add(px, py, pz);
                if (i == 0 && normal.dot(ex - v.x, ey - v.y, ez - v.z) <= 0) {
                    break;                          // (turned away)
                }
                pose.transformPosition(v);
                corner(into, c, k + 3, shade, free, dim * 255 * shade(side), light);
            }
        }
    }

    /** Those that somebody draws to her: along the ground into her arms, and smaller as they are pressed together there. {@code now}: this heap's ticks. */
    private void scooped(VertexConsumer into, Matrix4f pose, SoilPile pile, Taken own, ClientLevel level, float now, Vec3 at, Vec3 eye, int light) {
        for (SoilPile.Scooped one : pile.scooped) {
            Look look = own.lying.get(one.place());
            float u = Mth.clamp((now - one.starts()) / SoilPile.Scooped.TAKES, 0.0F, 1.0F);
            if (look == null || u >= 1 || !(level.getEntity(one.ant()) instanceof DriverAnt ant)) {
                continue;
            }
            Vec3 to = SoilPile.mouth(ant, now - Mth.floor(now)).add(0, 0.03, 0);
            float go = u * u * (3 - 2 * u), size = 1.0F - 0.65F * u * u;
            Vec3 middle = new Vec3(Mth.lerp(go, one.from().x, to.x), Mth.lerp(Math.min(1, 1.6 * go), one.from().y, to.y), Mth.lerp(go, one.from().z, to.z));
            float yaw = -ant.yBodyRot * Mth.DEG_TO_RAD;
            turn.rotation(1.9F * u, Mth.cos(yaw), 0, -Mth.sin(yaw));   // (it rolls towards her)
            for (Direction side : SIDES) {
                side(into, pose, look, side, middle, size, turn, tone(one.place()), 1.0F, dim(level, own, middle), at, eye, light, false);
            }
        }
    }

    // ---------------------------------------------------------------- where they lie

    /** The same little blocks where they lie; those still on their way are left out. True: some have holes and are still to be drawn. */
    private boolean lying(VertexConsumer into, Matrix4f pose, SoilPile pile, Taken own, ClientLevel level, float now, Vec3 at, Vec3 eye, int light, boolean clear) {
        int[] lies = pile.lies();
        int landed = own.bits == null ? 0 : own.bits.lying(now);
        if (own.lies != lies || own.landed != landed) {
            if (!own.from.equals(pile.liesFrom())) { // (the places are counted from somewhere else now)
                own.from = pile.liesFrom();
                own.lying.clear();
            }
            own.lies = lies;
            own.landed = landed;
            sides(pile, own, level, now);
        }
        boolean more = false;
        for (int i = 0; i < lies.length; i++) {
            if (own.seen[i] == 0) {
                continue;
            }
            Look look = own.lying.get(lies[i]);
            more |= look.clear;
            if (clear && !look.clear) {
                continue;
            }
            Vec3 middle = LyingSoil.middle(pile.liesFrom(), lies[i]);
            float tone = tone(lies[i]);
            for (Direction side : SIDES) {
                if ((own.seen[i] & 1 << side.ordinal()) != 0) {
                    side(into, pose, look, side, middle, 1.0F, null, tone, 1.0F, own.dim[i], at, eye, light, clear);
                }
            }
        }
        return more;
    }

    /** Which sides of what lies there can be seen; and a look for those that nobody saw come. */
    private void sides(SoilPile pile, Taken own, ClientLevel level, float now) {
        IntOpenHashSet there = new IntOpenHashSet();
        for (int at : own.lies) {
            if (own.bits == null || !own.bits.isComing(at, now)) {
                there.add(at);
            }
        }
        own.seen = new int[own.lies.length];
        own.dim = new float[own.lies.length];
        WallLook earth = null;
        for (int i = 0; i < own.lies.length; i++) {
            int at = own.lies[i];
            if (!there.contains(at)) {
                continue;
            }
            own.dim[i] = dim(level, own, LyingSoil.middle(own.from, at));
            for (Direction side : SIDES) {
                if (side != Direction.DOWN && !there.contains(LyingSoil.beside(at, side))) {
                    own.seen[i] |= 1 << side.ordinal();
                }
            }
            if (!own.lying.containsKey(at)) {
                earth = earth == null ? WallLook.bare(pile.look(), pile.liesFrom()) : earth;
                long dice = Mth.getSeed(at, 3, at >> 8);
                own.lying.put(at, look(level, earth, (int) (dice & 7), (int) (dice >> 3 & 7), (int) (dice >> 6 & 7), 0));
            }
        }
        if (own.lying.size() > own.lies.length + 64) { // (what is gone is forgotten)
            IntOpenHashSet all = new IntOpenHashSet(own.lies);
            own.lying.keySet().removeIf(at -> !all.contains(at));
        }
    }

    /** How much the blocks round this place shade it, as the land's own floor is there; a little less, for loose soil is fresh. */
    private static float dim(ClientLevel level, Taken own, Vec3 place) {
        BlockPos in = BlockPos.containing(place);
        float[] c = own.shades.computeIfAbsent(in, b -> {
            float[] by = new float[9], corners = new float[4];
            for (int i = 0; i < 9; i++) {
                BlockPos p = b.offset(i % 3 - 1, 0, i / 3 - 1);
                by[i] = i == 4 ? 1.0F : level.getBlockState(p).getShadeBrightness(level, p);
            }
            for (int i = 0; i < 4; i++) {
                int x = i & 1, z = i >> 1;
                corners[i] = (by[x + 3 * z] + by[x + 1 + 3 * z] + by[x + 3 * z + 3] + by[x + 3 * z + 4]) / 4;
            }
            return corners;
        });
        float x = (float) (place.x - in.getX()), z = (float) (place.z - in.getZ());
        return 0.15F + 0.85F * Mth.lerp(z, Mth.lerp(x, c[0], c[1]), Mth.lerp(x, c[2], c[3]));
    }

    /** Each a little lighter or darker than the next, so that one sees little blocks and not one lump. */
    private static float tone(int place) {
        return 0.90F + 0.14F * ((Mth.getSeed(LyingSoil.x(place), LyingSoil.y(place), LyingSoil.z(place)) >> 5 & 255) / 255.0F);
    }

    // ---------------------------------------------------------------- the faces

    /** A corner at {@link #v}: its picture, colour and light from {@code k} on; {@code free}: how far it has left the wall's light for that of the open place, {@code open}: how bright a side is there. */
    private void corner(VertexConsumer into, float[] c, int k, float shade, float free, float open, int light) {
        // (what the wall's corners shaded there is left behind; a tint, as grass has, is kept)
        boolean tinted = Math.max(c[k + 2], Math.max(c[k + 3], c[k + 4])) - Math.min(c[k + 2], Math.min(c[k + 3], c[k + 4])) > 6;
        float red = tinted ? c[k + 2] : Mth.lerp(free, c[k + 2], open), green = tinted ? c[k + 3] : Mth.lerp(free, c[k + 3], open), blue = tinted ? c[k + 4] : Mth.lerp(free, c[k + 4], open);
        int block = Math.round(Mth.lerp(free, c[k + 5], light & 0xFFFF)), sky = Math.round(Mth.lerp(free, c[k + 6], light >> 16 & 0xFFFF));
        into.addVertex(v.x, v.y, v.z, 0xFF000000 | colour(red * shade) << 16 | colour(green * shade) << 8 | colour(blue * shade), c[k], c[k + 1], OverlayTexture.NO_OVERLAY, sky << 16 | block,
                normal.x, normal.y, normal.z);
    }

    private static int colour(float of) {
        return Mth.clamp(Math.round(of), 0, 255);
    }

    /** A speck of dust, each side in one colour. */
    private void speck(VertexConsumer into, Matrix4f pose, Vec3 middle, float size, float[][] sides, Vec3 at, Vec3 eye, int light) {
        float half = size / 2;
        for (Direction side : SIDES) {
            normal.set(side.getStepX(), side.getStepY(), side.getStepZ());
            if (normal.dot((float) (eye.x - middle.x), (float) (eye.y - middle.y), (float) (eye.z - middle.z)) <= half) {
                continue;                           // (turned away)
            }
            for (int i = 0; i < 4; i++) {
                float[] c = CORNERS[side.ordinal()][i];
                v.set((float) (middle.x - at.x) + c[0] * half, (float) (middle.y - at.y) + c[1] * half, (float) (middle.z - at.z) + c[2] * half);
                pose.transformPosition(v);
                corner(into, sides[side.ordinal()], 3, 1.0F, 0.0F, 0.0F, light);
            }
        }
    }

    /** How bright a side is that looks this way: Minecraft's own numbers, and between them for what is tipped. */
    private static float shade(Vector3f n) {
        return Math.min(1.0F, n.x * n.x * 0.6F + n.y * n.y * ((3.0F + n.y) / 4.0F) + n.z * n.z * 0.8F);
    }

    private static float shade(Direction side) {
        return switch (side) {
            case DOWN -> 0.5F;
            case UP -> 1.0F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
        };
    }

    private static final float[][][] CORNERS = {
            {{-1, -1, 1}, {-1, -1, -1}, {1, -1, -1}, {1, -1, 1}},
            {{-1, 1, -1}, {-1, 1, 1}, {1, 1, 1}, {1, 1, -1}},
            {{1, 1, -1}, {1, -1, -1}, {-1, -1, -1}, {-1, 1, -1}},
            {{-1, 1, 1}, {-1, -1, 1}, {1, -1, 1}, {1, 1, 1}},
            {{-1, 1, -1}, {-1, -1, -1}, {-1, -1, 1}, {-1, 1, 1}},
            {{1, 1, 1}, {1, -1, 1}, {1, -1, -1}, {1, 1, -1}}};
}
