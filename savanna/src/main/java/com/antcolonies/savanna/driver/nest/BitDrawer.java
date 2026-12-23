package com.antcolonies.savanna.driver.nest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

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
 * Draws the soil on its way from the block to the heap ({@link SwipeBits}): bits that still stand in the wall just as the wall was
 * drawn there ({@link WallLook}), with the land's own way of drawing, so that nothing shows; then the same faces as they tip,
 * fall and break, and the crumbs with the colour of the very spot they were.
 */
final class BitDrawer {
    private static final Direction[] SIDES = Direction.values();
    private static final int N = WallLook.numbers();

    /** What this pile's swipe looked like in the wall, and in which tick that was taken. */
    private static final class Taken {
        final SwipeBits bits;
        final Map<BlockPos, WallLook> looks = new HashMap<>();
        final Map<BlockPos, Integer> lights = new HashMap<>();
        int tick = -1;

        Taken(SwipeBits bits) {
            this.bits = bits;
        }
    }

    /** One bit's six sides, and for each of its crumbs one colour a side (picture, colour, light). */
    private record Look(List<List<WallLook.Face>> sides, float[][][] crumbs) {
    }

    private final Map<SoilPile, Taken> taken = new WeakHashMap<>();
    private final Matrix3f turn = new Matrix3f(), spin = new Matrix3f();
    private final Vector3f v = new Vector3f(), normal = new Vector3f();

    void draw(SoilPile pile, SwipeBits bits, float now, Vec3 at, PoseStack poses, MultiBufferSource buffers, int light) {
        ClientLevel level = (ClientLevel) pile.level();
        Taken own = taken.get(pile);
        if (own == null || own.bits != bits) {
            taken.put(pile, own = new Taken(bits));
        }
        if (own.tick != pile.tickCount) {
            own.tick = pile.tickCount;
            own.lights.clear();
            // (at once, in case nobody looks this way later, and again just before they go)
            if (bits.waits(now) || own.looks.isEmpty() && bits.untouched()) {
                for (BlockPos block : bits.blocks) {
                    own.looks.put(block, WallLook.of(level, block, pile.look()));
                }
            }
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Matrix4f pose = poses.last().pose();
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());
        boolean clear = false;
        for (SwipeBits.Bit bit : bits.bits()) {
            if (!bit.out) {
                continue;
            }
            if (bit.look == null) {
                bit.look = look(level, own, bit, pile);
            }
            Look look = (Look) bit.look;
            if (bit.broken(now)) {
                crumbs(solid, pose, bit, look, now, at, eye, light);
            } else {
                clear |= whole(solid, pose, bits, bit, look, now, at, eye, light, false);
            }
        }
        for (SwipeBits.Speck speck : bits.dust()) {
            float u = (now - speck.starts()) / (speck.lands() - speck.starts());
            if (u > 0 && u < 1 && !bits.bits().isEmpty() && bits.bits().get(0).look instanceof Look look) {
                turn.identity();
                crumb(solid, pose, turn, new Vec3(Mth.lerp(u, speck.from().x, speck.to().x), Mth.lerp(u * u, speck.from().y, speck.to().y), Mth.lerp(u, speck.from().z, speck.to().z)), speck.size(),
                        look.crumbs[0], at, eye, light, 1.0F);
            }
        }
        if (clear) {                                // (turf: its green edge lies over the earth)
            VertexConsumer over = buffers.getBuffer(RenderType.cutoutMipped());
            for (SwipeBits.Bit bit : bits.bits()) {
                if (bit.out && !bit.broken(now)) {
                    whole(over, pose, bits, bit, (Look) bit.look, now, at, eye, light, true);
                }
            }
        }
    }

    private Look look(ClientLevel level, Taken own, SwipeBits.Bit bit, SoilPile pile) {
        WallLook wall = own.looks.computeIfAbsent(bit.block, b -> WallLook.of(level, b, pile.look()));
        int inside = own.lights.computeIfAbsent(bit.block, b -> LevelRenderer.getLightColor(level, b));
        List<List<WallLook.Face>> sides = new java.util.ArrayList<>();
        float x = bit.x / 8F, y = bit.y / 8F, z = bit.z / 8F, half = SwipeBits.CRUMB;
        for (Direction side : SIDES) {
            sides.add(wall.side(level, side, x, y, z, SwipeBits.BIT, inside));
        }
        float[][][] crumbs = new float[8][6][];
        for (int i = 0; i < 8; i++) {
            for (Direction side : SIDES) {
                crumbs[i][side.ordinal()] = wall.side(level, side, x + (i & 1) * half, y + (i >> 1 & 1) * half, z + (i >> 2) * half, half, inside).get(0).at(0.5F, 0.5F);
            }
        }
        return new Look(sides, crumbs);
    }

    /** A bit in one piece. True: some of its faces have holes and are still to be drawn. */
    private boolean whole(VertexConsumer into, Matrix4f pose, SwipeBits bits, SwipeBits.Bit bit, Look look, float now, Vec3 at, Vec3 eye, int light, boolean clear) {
        boolean loose = bit.loose(now), more = false;
        Vec3 pivot = bit.lump(now), in = bit.inLump();
        if (loose) {
            turn.rotation(bit.turns * bit.tipped(now), bit.axisX, 0, bit.axisZ);
        }
        float px = (float) (pivot.x - at.x), py = (float) (pivot.y - at.y), pz = (float) (pivot.z - at.z);
        // (from the block's corner to the middle the lump turns about)
        float ox = (float) (in.x - (bit.x + 0.5) * SwipeBits.BIT), oy = (float) (in.y - (bit.y + 0.5) * SwipeBits.BIT), oz = (float) (in.z - (bit.z + 0.5) * SwipeBits.BIT);
        for (Direction side : SIDES) {
            if (!bits.seen(bit, side, now)) {
                continue;
            }
            for (WallLook.Face face : look.sides.get(side.ordinal())) {
                if (face.clear() != clear) {
                    more |= face.clear();
                    continue;
                }
                float shade = 1.0F;
                normal.set(side.getStepX(), side.getStepY(), side.getStepZ());
                if (loose) {
                    turn.transform(normal);
                    shade = shade(normal) / shade(side);
                }
                float[] c = face.corners();
                for (int i = 0; i < 4; i++) {
                    int k = i * N;
                    v.set(c[k] + ox, c[k + 1] + oy, c[k + 2] + oz);
                    if (loose) {
                        turn.transform(v);
                    }
                    v.add(px, py, pz);
                    if (i == 0 && normal.dot((float) (eye.x - at.x) - v.x, (float) (eye.y - at.y) - v.y, (float) (eye.z - at.z) - v.z) <= 0) {
                        break;                      // (turned away)
                    }
                    pose.transformPosition(v);
                    corner(into, c, k + 3, shade, loose ? Math.min(1.0F, (now - bit.loose) / 6) : 0.0F, light);
                }
            }
        }
        return more;
    }

    /** A corner at {@link #v}: its picture, colour and light from {@code k} on; {@code free}: how far it has left the wall's light for that of the open place. */
    private void corner(VertexConsumer into, float[] c, int k, float shade, float free, int light) {
        int block = Math.round(Mth.lerp(free, c[k + 5], light & 0xFFFF)), sky = Math.round(Mth.lerp(free, c[k + 6], light >> 16 & 0xFFFF));
        into.addVertex(v.x, v.y, v.z, 0xFF000000 | colour(c[k + 2] * shade) << 16 | colour(c[k + 3] * shade) << 8 | colour(c[k + 4] * shade), c[k], c[k + 1], OverlayTexture.NO_OVERLAY, sky << 16 | block,
                normal.x, normal.y, normal.z);
    }

    private static int colour(float of) {
        return Mth.clamp(Math.round(of), 0, 255);
    }

    private void crumbs(VertexConsumer into, Matrix4f pose, SwipeBits.Bit bit, Look look, float now, Vec3 at, Vec3 eye, int light) {
        turn.rotation(bit.turns * bit.tipped(bit.hits), bit.axisX, 0, bit.axisZ);
        Vec3 pivot = bit.lump(bit.hits), in = bit.inLump();
        for (int i = 0; i < 8; i++) {
            SwipeBits.Crumb crumb = bit.crumbs[i];
            if (now > crumb.lands + 4) {
                continue;
            }
            float size, turned;
            Vec3 to;
            if (now < crumb.sweeps && now < crumb.rests) {
                float u = (now - bit.hits) / (crumb.rests - bit.hits);
                v.set((float) in.x + ((i & 1) - 0.5F) * SwipeBits.CRUMB, (float) in.y + ((i >> 1 & 1) - 0.5F) * SwipeBits.CRUMB, (float) in.z + ((i >> 2) - 0.5F) * SwipeBits.CRUMB);
                turn.transform(v);
                to = new Vec3(Mth.lerp(u, pivot.x + v.x, crumb.rest.x), Mth.lerp(u * u, pivot.y + v.y, crumb.rest.y), Mth.lerp(u, pivot.z + v.z, crumb.rest.z));
                size = Mth.lerp(u, SwipeBits.CRUMB, crumb.size);
                turned = u * crumb.spin * 0.2F;
            } else if (now < crumb.sweeps) {
                to = crumb.rest;
                float gone = Mth.clamp((now - crumb.fades) / 8, 0, 1);
                size = crumb.size * (1 - gone);
                turned = crumb.spin * 0.2F;
            } else {
                float u = Math.min(1.0F, (now - crumb.sweeps) / (crumb.lands - crumb.sweeps));
                to = crumb.swept(u);
                // (she has worn it down: it must go low under her)
                size = crumb.size * (1.0F - 0.45F * Mth.sin(Math.min(1.0F, u * 1.2F) * Mth.PI)) * (1.0F - Mth.clamp((now - crumb.lands) / 4, 0, 1));
                turned = crumb.spin * (0.2F + u);
            }
            if (size > 0.002F) {
                spin.rotation(turned, bit.axisZ, 0, -bit.axisX).rotateY(turned * 0.7F).mul(turn);
                crumb(into, pose, spin, to, size, look.crumbs[i], at, eye, light, Math.min(1.0F, (now - bit.loose) / 6));
            }
        }
    }

    /** A little cube, each side in one colour. */
    private void crumb(VertexConsumer into, Matrix4f pose, Matrix3f turned, Vec3 middle, float size, float[][] sides, Vec3 at, Vec3 eye, int light, float free) {
        float x = (float) (middle.x - at.x), y = (float) (middle.y - at.y), z = (float) (middle.z - at.z), half = size / 2;
        float ex = (float) (eye.x - middle.x), ey = (float) (eye.y - middle.y), ez = (float) (eye.z - middle.z);
        for (Direction side : SIDES) {
            turned.transform(normal.set(side.getStepX(), side.getStepY(), side.getStepZ()));
            if (normal.dot(ex, ey, ez) <= half) {
                continue;                           // (turned away)
            }
            float shade = shade(normal) / shade(side);
            for (int i = 0; i < 4; i++) {
                float[] c = CORNERS[side.ordinal()][i];
                turned.transform(v.set(c[0] * half, c[1] * half, c[2] * half)).add(x, y, z);
                pose.transformPosition(v);
                corner(into, sides[side.ordinal()], 3, shade, free, light);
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
