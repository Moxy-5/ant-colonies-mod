package com.antcolonies.savanna.driver.nest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws a {@link SoilPile}: a mound of little lumps with the soil's own picture on them, the cracks, and what falls and flies. */
public final class SoilPileRenderer extends EntityRenderer<SoilPile> {
    /** Lumps in a whole mound, its half width and its height (blocks). */
    private static final int LUMPS = 96;
    private static final float WIDE = 0.21F, HIGH = 0.115F;
    /** Where each lump lies (x, z in half widths, y in heights) and how big it is, the lowest first, its turn, picture, and when it comes. The same for all. */
    private static final float[][] MOUND = new float[LUMPS][];

    /** The lumps of a clod: x, y, z, size (blocks of the model), turn, picture. */
    private static final float[][] CLOD = {{0, 0, 0, 0.115F, 24, 9}, {0.055F, 0.03F, -0.045F, 0.075F, 61, 30}, {-0.06F, -0.02F, -0.05F, 0.07F, -35, 44}, {-0.01F, 0.06F, 0.02F, 0.065F, 10, 17}};

    static {
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < LUMPS; i++) {
            float u = (i + 0.5F) / LUMPS, r = (float) Math.sqrt(1 - u) * (0.75F + 0.35F * random.nextFloat()), a = i * 2.39996F;
            MOUND[i] = new float[] {r * Mth.cos(a), u * u * 0.6F + u * 0.4F, r * Mth.sin(a), 0.026F + 0.028F * random.nextFloat(), random.nextFloat() * 360, random.nextInt(64), turn(i)};
        }
    }

    /** When a lump comes as the heap grows, 0 to 1: each number once, well mixed (steps of an even length would run in step with the spiral they lie on). */
    private static float turn(int i) {
        long to = 1;
        for (int k = 0; k < 5; k++) {
            to = to * (i + 1) % (LUMPS + 1);
        }
        return to / (LUMPS + 1.0F);
    }

    public SoilPileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SoilPile pile) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(SoilPile pile, float yaw, float part, PoseStack poses, MultiBufferSource buffers, int light) {
        float now = pile.tickCount + part;
        Vec3 at = pile.getPosition(part);
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        float size = pile.drawnSize(part);
        if (size > 0.004F) {
            // (a small heap is as steep as a big one: both ways go with the third root of how much it is)
            float grown = (float) Math.cbrt(size), wide = WIDE * grown, high = HIGH * grown;
            TextureAtlasSprite sprite = sprite(pile.look());
            int tint = tint(pile, pile.look());
            float share = Math.max(0.07F, grown * grown);
            Vec3 heap = pile.drawnAt(part).subtract(at);
            for (int i = 0; i < LUMPS; i++) {
                float[] m = MOUND[i];
                // (every lump has its own turn to come, so that the others lie still while the heap grows)
                float in = Math.min(1.0F, (share * 1.06F - m[6]) * 20.0F);
                if (in <= 0.0F) {
                    continue;
                }
                poses.pushPose();
                poses.translate(heap.x, heap.y, heap.z);
                poses.translate(m[0] * wide, m[1] * high + m[3] * 0.25F, m[2] * wide);
                poses.mulPose(Axis.YP.rotationDegrees(m[4]));
                lump(solid, poses, in * m[3] * (0.75F + 0.25F * grown), sprite, (int) m[5], light, tint);
                poses.popPose();
            }
        }
        if (!pile.flying().isEmpty()) {
            TextureAtlasSprite sprite = sprite(pile.thrown());
            int tint = tint(pile, pile.thrown());
            for (SoilPile.Flying f : pile.flying()) {
                float u = (now - f.starts()) / (f.lands() - f.starts());
                float shrunk = 1.0F;
                if (u < 0) {
                    continue;                   // (what has not set off yet is still part of what fell)
                }
                if (u > 1) {
                    shrunk = f.falls() ? 1.0F : 1.0F - (now - f.lands()) / 4.0F;
                    u = 1;
                    if (shrunk <= 0 || f.falls() && now > f.gone()) {
                        continue;
                    }
                }
                double fallen = f.falls() ? u * u : u;
                poses.pushPose();
                poses.translate(Mth.lerp(u, f.from().x, f.to().x) - at.x, Mth.lerp(fallen, f.from().y, f.to().y) + f.arch() * 4 * u * (1 - u) + f.size() * 0.4 - at.y,
                        Mth.lerp(u, f.from().z, f.to().z) - at.z);
                if (u < 1) {
                    poses.mulPose(Axis.XP.rotationDegrees(f.spin() * u * 6));
                }
                poses.mulPose(Axis.YP.rotationDegrees(f.spin() * 7));
                lump(solid, poses, f.size() * shrunk, sprite, f.tile(), light, tint);
                poses.popPose();
            }
        }
        SoilPile.Cracks cracks = pile.cracks();
        if (cracks != null && now >= cracks.starts()) {
            int stage = Mth.clamp((int) (10 * (now - cracks.starts()) / Math.max(1, cracks.ends() - cracks.starts())), 0, 9);
            VertexConsumer into = buffers.getBuffer(ModelBakery.DESTROY_TYPES.get(stage));
            for (Vec3 cube : cracks.cubes()) {
                poses.pushPose();
                poses.translate(cube.x - at.x, cube.y - at.y, cube.z - at.z);
                cracked(into, poses, pile, cube, light);
                poses.popPose();
            }
        }
    }

    /** The cracks on those sides of a cube that one can see, a hair before it. */
    private static void cracked(VertexConsumer into, PoseStack poses, SoilPile pile, Vec3 cube, int light) {
        for (Direction side : Direction.values()) {
            BlockPos by = BlockPos.containing(cube.x + 0.125 + side.getStepX() * 0.25, cube.y + 0.125 + side.getStepY() * 0.25, cube.z + 0.125 + side.getStepZ() * 0.25);
            long left = com.antcolonies.cubes.CutSoils.remaining(pile.level(), by);
            int x = Mth.floor((cube.x + 0.125 + side.getStepX() * 0.25 - by.getX()) * 4), y = Mth.floor((cube.y + 0.125 + side.getStepY() * 0.25 - by.getY()) * 4),
                    z = Mth.floor((cube.z + 0.125 + side.getStepZ() * 0.25 - by.getZ()) * 4);
            if (com.antcolonies.cubes.CubeMask.has(left, x & 3, y & 3, z & 3)) {
                continue;
            }
            quad(into, poses.last(), side, -0.001F, 0.251F, 0, 0, 1, 1, light, 0xFFFFFFFF);
        }
    }

    static TextureAtlasSprite sprite(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
    }

    private static int tint(SoilPile pile, BlockState state) {
        return 0xFFFFFFFF;
    }

    /** A clod in an ant's jaws: a few lumps like those of the heap, round the pose's middle. */
    public static void clod(PoseStack poses, MultiBufferSource buffers, BlockState soil, int light) {
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        TextureAtlasSprite sprite = sprite(soil);
        for (float[] l : CLOD) {
            poses.pushPose();
            poses.translate(l[0], l[1], l[2]);
            poses.mulPose(Axis.YP.rotationDegrees(l[4]));
            poses.mulPose(Axis.XP.rotationDegrees(l[4] * 0.6F));
            lump(solid, poses, l[3], sprite, (int) l[5], light, 0xFFFFFFFF);
            poses.popPose();
        }
    }

    /** One lump: a cube this big round the pose's middle, a piece of the soil's picture of its own size on each side. */
    static void lump(VertexConsumer into, PoseStack poses, float size, TextureAtlasSprite sprite, int tile, int light, int tint) {
        float px = Math.max(1.0F, Math.round(size * 16.0F)) / 16.0F, u = (tile & 7) / 8.0F * (1 - px), v = (tile >> 3) / 8.0F * (1 - px);
        float half = size / 2;
        for (Direction side : Direction.values()) {
            quad(into, poses.last(), side, -half, half, sprite.getU(u), sprite.getV(v), sprite.getU(u + px), sprite.getV(v + px), light, tint);
        }
    }

    private static void quad(VertexConsumer into, PoseStack.Pose pose, Direction side, float a, float b, float u0, float v0, float u1, float v1, int light, int tint) {
        float[][] c = switch (side) {
            case DOWN -> new float[][] {{a, a, b}, {a, a, a}, {b, a, a}, {b, a, b}};
            case UP -> new float[][] {{a, b, a}, {a, b, b}, {b, b, b}, {b, b, a}};
            case NORTH -> new float[][] {{b, b, a}, {b, a, a}, {a, a, a}, {a, b, a}};
            case SOUTH -> new float[][] {{a, b, b}, {a, a, b}, {b, a, b}, {b, b, b}};
            case WEST -> new float[][] {{a, b, a}, {a, a, a}, {a, a, b}, {a, b, b}};
            case EAST -> new float[][] {{b, b, b}, {b, a, b}, {b, a, a}, {b, b, a}};
        };
        float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
        for (int i = 0; i < 4; i++) {
            into.addVertex(pose, c[i][0], c[i][1], c[i][2]).setColor(tint).setUv(uv[i][0], uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
        }
    }
}
