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
import net.minecraft.world.phys.Vec3;

/**
 * The thin roots the curtain's ants hold on to ({@link CurtainPlan.Root}): square sticks, swaying
 * with the mass. About ninety short pieces, so written anew each frame.
 */
final class HangingRoots {
    private static final ResourceLocation BARK = ResourceLocation.withDefaultNamespace("textures/block/oak_log.png");

    private HangingRoots() {
    }

    static void draw(CurtainView view, Vec3 off, float turn, double now) {
        List<CurtainPlan.Root> roots = view.plan.roots;
        if (roots.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource source = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = RenderType.entitySolid(BARK);
        VertexConsumer out = source.getBuffer(type);
        Vector3f a = new Vector3f(), b = new Vector3f();
        CurtainPlan.Motion motion = view.plan.motion;
        for (int i = 0; i < roots.size(); i++) {
            CurtainPlan.Root root = roots.get(i);
            if (root.from().y < 0.62F) {
                continue;                       // the queen lies there
            }
            float drawA = view.drawnIn(root.from(), now), drawB = view.drawnIn(root.to(), now);
            CurtainRenderer.sway(motion, a.set(root.from()), null, now / 20.0, 1.0F);
            CurtainRenderer.sway(motion, b.set(root.to()), null, now / 20.0, 1.0F);
            CurtainRenderer.pull(motion, a, drawA);
            CurtainRenderer.pull(motion, b, drawB);
            // a piece ends as thick as the next one begins
            float ta = root.thick() * 0.5F;
            float tb = i + 1 < roots.size() && roots.get(i + 1).from().distanceSquared(root.to()) < 1.0E-6F ? roots.get(i + 1).thick() * 0.5F : ta * 0.8F;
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
        source.endBatch(type);
    }

    private static final Vector3f P = new Vector3f(), N = new Vector3f();

    private static void corner(VertexConsumer out, Vector3f at, float dx, float dz, float nx, float nz, float u, float v, int light, Vec3 off, float turn) {
        P.set(at.x + dx, at.y, at.z + dz).rotateY(turn);
        N.set(nx, 0, nz).rotateY(turn);
        out.addVertex((float) off.x + P.x, (float) off.y + P.y, (float) off.z + P.z, 0xFFE6D6C4, u, v, OverlayTexture.NO_OVERLAY, light, N.x, N.y, N.z);
    }
}
