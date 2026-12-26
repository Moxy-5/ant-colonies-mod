package com.antcolonies.savanna.client.curtain;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import com.antcolonies.savanna.curtain.CurtainPlan;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The thin roots the curtain's ants hold on to ({@link CurtainPlan.Root}): square sticks, swaying
 * with the mass. About ninety short pieces, so written anew each frame.
 */
final class HangingRoots {
    static final ResourceLocation BARK = ResourceLocation.withDefaultNamespace("textures/block/oak_log.png");

    /** What begins lower is left out: the queen lies there. */
    static final float LOWEST = 0.62F;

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
        PoseStack.Pose here = new PoseStack().last();
        float cos = Mth.cos(turn), sin = Mth.sin(turn);
        CurtainPlan.Motion motion = view.plan.motion;
        for (int i = 0; i < roots.size(); i++) {
            CurtainPlan.Root root = roots.get(i);
            if (root.from().y < LOWEST) {
                continue;                       // the queen lies there
            }
            float drawA = view.drawnIn(root.from(), now), drawB = view.drawnIn(root.to(), now);
            CurtainRenderer.sway(motion, a.set(root.from()), null, now / 20.0, 1.0F);
            CurtainRenderer.sway(motion, b.set(root.to()), null, now / 20.0, 1.0F);
            CurtainRenderer.pull(motion, a, drawA);
            CurtainRenderer.pull(motion, b, drawB);
            piece(out, here, roots, i, a, b, view.light(a.x, a.y, a.z), view.light(b.x, b.y, b.z), off, cos, sin, null);
        }
        source.endBatch(type);
    }

    /**
     * One piece of a root from {@code a} to {@code b}, turned about {@code off}; thick as the plan has the {@code i}th one. With
     * the {@code eye} told (in the same coordinates as {@code a}), the sides that look away from it are left out.
     */
    static void piece(VertexConsumer out, PoseStack.Pose pose, List<CurtainPlan.Root> roots, int i, Vector3f a, Vector3f b, int la, int lb, Vec3 off, float cos, float sin, @Nullable Vector3f eye) {
        CurtainPlan.Root root = roots.get(i);
        // a piece ends as thick as the next one begins
        float ta = root.thick() * 0.5F;
        float tb = i + 1 < roots.size() && roots.get(i + 1).from().distanceSquared(root.to()) < 1.0E-6F ? roots.get(i + 1).thick() * 0.5F : ta * 0.8F;
        float va = i % 4 / 4.0F;
        for (int side = 0; side < 4; side++) {
            float nx = side == 0 ? 1 : side == 2 ? -1 : 0, nz = side == 1 ? 1 : side == 3 ? -1 : 0;
            if (eye != null) {
                // (straight out of this side: its edges are level, and run from a to b)
                float dy = b.y - a.y, along = nx * (b.x - a.x) + nz * (b.z - a.z);
                float seen = (nx * dy * (eye.x - a.x) - along * (eye.y - a.y) + nz * dy * (eye.z - a.z)) * Math.signum(dy);
                if (seen < Math.abs(dy) * ta - 0.02F * Math.abs(dy)) {
                    continue;
                }
            }
            pose.transformNormal(nx * cos + nz * sin, 0, nz * cos - nx * sin, N);
            corner(out, pose, a, ta * (nx + nz), ta * (nz - nx), 0.375F, va, la, off, cos, sin);
            corner(out, pose, a, ta * (nx - nz), ta * (nz + nx), 0.5F, va, la, off, cos, sin);
            corner(out, pose, b, tb * (nx - nz), tb * (nz + nx), 0.5F, va + 0.25F, lb, off, cos, sin);
            corner(out, pose, b, tb * (nx + nz), tb * (nz - nx), 0.375F, va + 0.25F, lb, off, cos, sin);
        }
    }

    /**
     * The plan's pieces by the root they belong to: those of each one that comes out of the roof, its branches with it. The
     * curtain's plan never changes while the game runs, but a look session may load another.
     */
    static List<List<Integer>> whole(List<CurtainPlan.Root> roots) {
        if (sorted == roots) {
            return byRoot;
        }
        List<List<Integer>> all = new ArrayList<>();
        List<Integer> ways = new ArrayList<>(); // (which root each piece belongs to)
        for (int i = 0; i < roots.size(); i++) {
            Vector3f from = roots.get(i).from();
            int mine = -1;
            if (from.y > CurtainPlan.ROOF) {
                mine = all.size();
                all.add(new ArrayList<>());
            } else {
                float near = Float.MAX_VALUE;
                for (int k = 0; k < i; k++) {
                    float d = Math.min(roots.get(k).to().distanceSquared(from), roots.get(k).from().distanceSquared(from));
                    if (d < near) {
                        near = d;
                        mine = ways.get(k);
                    }
                }
            }
            ways.add(mine);
            all.get(mine).add(i);
        }
        sorted = roots;
        byRoot = all;
        return all;
    }

    private static List<CurtainPlan.Root> sorted;
    private static List<List<Integer>> byRoot = List.of();

    private static final Vector3f P = new Vector3f(), N = new Vector3f();

    /** Turned as {@link Vector3f#rotateY} does, its side's way in {@link #N}. All in one call: the builder's quick way, for there are thousands. */
    private static void corner(VertexConsumer out, PoseStack.Pose pose, Vector3f at, float dx, float dz, float u, float v, int light, Vec3 off, float cos, float sin) {
        float x = at.x + dx, z = at.z + dz;
        pose.pose().transformPosition((float) off.x + x * cos + z * sin, (float) off.y + at.y, (float) off.z + z * cos - x * sin, P);
        out.addVertex(P.x, P.y, P.z, 0xFFE6D6C4, u, v, OverlayTexture.NO_OVERLAY, light, N.x, N.y, N.z);
    }
}
