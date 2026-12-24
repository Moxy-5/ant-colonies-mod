package com.antcolonies.savanna.driver.nest;

import com.antcolonies.savanna.entity.DriverAnt;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.species.InsectSizes;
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
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws a {@link SoilPile}: a mound of little lumps for a crumb; a digger's soil in little blocks ({@link BitDrawer}). */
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

    private static final BitDrawer LOOSE = new BitDrawer();

    public SoilPileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SoilPile pile) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(SoilPile pile, float yaw, float part, PoseStack poses, MultiBufferSource buffers, int light) {
        Vec3 at = pile.getPosition(part);
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        float size = pile.drawnSize(part);
        if (size > 0.004F) {
            // (a small heap is as steep as a big one: both ways go with the third root of how much it is)
            float grown = (float) Math.cbrt(size), wide = WIDE * grown, high = HIGH * grown;
            TextureAtlasSprite sprite = sprite(pile.look());
            int tint = tint(pile, pile.look());
            float share = Math.max(0.07F, grown * grown);
            for (int i = 0; i < LUMPS; i++) {
                float[] m = MOUND[i];
                // (every lump has its own turn to come, so that the others lie still while the heap grows)
                float in = Math.min(1.0F, (share * 1.06F - m[6]) * 20.0F);
                if (in <= 0.0F) {
                    continue;
                }
                poses.pushPose();
                poses.translate(m[0] * wide, m[1] * high + m[3] * 0.25F, m[2] * wide);
                poses.mulPose(Axis.YP.rotationDegrees(m[4]));
                lump(solid, poses, in * m[3] * (0.75F + 0.25F * grown), sprite, (int) m[5], light, tint);
                poses.popPose();
            }
        }
        pile.arms.forEach((id, arm) -> {
            if (pile.level().getEntity(id) instanceof DriverAnt ant && arm.shown > 0) {
                float full = Mth.lerp(part, arm.shownO, arm.shown), big = bigness(ant) * (float) Math.cbrt(full) * InsectSizes.DRIVER_ANT_DRAWN * ant.getScale(); // (just as it is drawn in her jaws)
                Vec3 there = SoilPile.mouth(ant, part).subtract(at);
                poses.pushPose();
                poses.translate(there.x, there.y + 0.06 * big, there.z);
                poses.mulPose(Axis.YP.rotationDegrees(-ant.yBodyRot + 140 * full)); // (it rolls together)
                poses.scale(big, big, big);
                clod(poses, buffers, pile.look(), light, 1.0F);
                poses.popPose();
            }
        });
        SwipeBits bits = pile.bits(part);
        if (bits != null || pile.lies().length > 0 || !pile.scooped.isEmpty()) {
            LOOSE.draw(pile, bits, pile.clock() + part, at, poses, buffers, light);
        }
    }

    static TextureAtlasSprite sprite(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
    }

    private static int tint(SoilPile pile, BlockState state) {
        return 0xFFFFFFFF;
    }

    /** How big a load is in her jaws, for her body: the bigger she is, the more she takes on top of being bigger. */
    public static float bigness(Entity ant) {
        return ant instanceof DriverAntEntity worker ? DriverScoop.drawn(worker.build()) : 1.0F;
    }

    /** A clod in an ant's jaws: a few lumps like those of the heap, round the pose's middle. {@code big}: {@link #bigness}. */
    public static void clod(PoseStack poses, MultiBufferSource buffers, BlockState soil, int light, float big) {
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(InventoryMenu.BLOCK_ATLAS));
        TextureAtlasSprite sprite = sprite(soil);
        for (float[] l : CLOD) {
            poses.pushPose();
            poses.translate(l[0] * big, l[1] * big, l[2] * big);
            poses.mulPose(Axis.YP.rotationDegrees(l[4]));
            poses.mulPose(Axis.XP.rotationDegrees(l[4] * 0.6F));
            lump(solid, poses, l[3] * big, sprite, (int) l[5], light, 0xFFFFFFFF);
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
