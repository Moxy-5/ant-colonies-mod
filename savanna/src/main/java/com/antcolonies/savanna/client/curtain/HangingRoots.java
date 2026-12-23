package com.antcolonies.savanna.client.curtain;

import java.util.List;

import org.joml.Vector3f;

import com.antcolonies.savanna.curtain.CurtainPlan;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The thin roots the curtain's ants hold on to ({@link CurtainPlan.Root}): square sticks from point to point, thinner to the tip, swaying
 * with the mass. About ninety short pieces, so written anew each frame.
 */
final class HangingRoots {
    private static final ResourceLocation BARK = ResourceLocation.withDefaultNamespace("textures/block/oak_log.png");
    private static final float TIP = 0.45F;

    private HangingRoots() {
    }

    static void draw(CurtainView view, Vec3 off, float turn, double seconds) {
        List<CurtainPlan.Root> roots = view.plan.roots;
        if (roots.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource source = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = RenderType.entitySolid(BARK);
        VertexConsumer out = source.getBuffer(type);
        Vector3f a = new Vector3f(), b = new Vector3f();
        for (CurtainPlan.Root root : roots) {
            int n = root.points().size();
            for (int i = 0; i + 1 < n; i++) {
                CurtainRenderer.sway(view.plan.motion, a.set(root.points().get(i)), seconds, 1.0F);
                CurtainRenderer.sway(view.plan.motion, b.set(root.points().get(i + 1)), seconds, 1.0F);
                float ta = root.thick() * 0.5F * Mth.lerp((float) i / (n - 1), 1.0F, TIP), tb = root.thick() * 0.5F * Mth.lerp((i + 1.0F) / (n - 1), 1.0F, TIP);
                int la = view.light(a.x, a.y, a.z), lb = view.light(b.x, b.y, b.z);
                float va = i % 4 / 4.0F;
                for (int side = 0; side < 4; side++) {
                    float nx = side == 0 ? 1 : side == 2 ? -1 : 0, nz = side == 1 ? 1 : side == 3 ? -1 : 0;
                    corner(out, a, ta * (nx + nz), ta * (nz - nx), nx, nz, 0.375F, va, la, off, turn);
                    corner(out, a, ta * (nx - nz), ta * (nz + nx), nx, nz, 0.5F, va, la, off, turn);
                    corner(out, b, tb * (nx - nz), tb * (nz + nx), nx, nz, 0.5F, va + 0.25F, lb, off, turn);
                    corner(out, b, tb * (nx + nz), tb * (nz - nx), nx, nz, 0.375F, va + 0.25F, lb, off, turn);
                }
            }
        }
        source.endBatch(type);
    }

    private static final Vector3f P = new Vector3f(), N = new Vector3f();

    private static void corner(VertexConsumer out, Vector3f at, float dx, float dz, float nx, float nz, float u, float v, int light, Vec3 off, float turn) {
        P.set(at.x + dx, at.y, at.z + dz).rotateY(turn);
        N.set(nx, 0, nz).rotateY(turn);
        out.addVertex((float) off.x + P.x, (float) off.y + P.y, (float) off.z + P.z, 0xFFE6D6C4, u, v, OverlayTexture.NO_OVERLAY, light, N.x, N.y, N.z);
    }
}
