package com.antcolonies.savanna.client.curtain;

import java.util.List;

import org.joml.Vector3f;

import com.antcolonies.savanna.block.TreeRootsBlock;
import com.antcolonies.savanna.block.TreeRootsBlock.Where;
import com.antcolonies.savanna.block.TreeRootsBlockEntity;
import com.antcolonies.savanna.curtain.CurtainPlan;
import com.antcolonies.savanna.worldgen.DryGround;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the thin roots that hang where rooted soil was dug ({@link TreeRootsBlock}) with the living curtain's own roots
 * ({@link HangingRoots}): in a nest's room those very ones in their very places, till the curtain is there and draws them
 * itself; anywhere else two to four of them, turned and moved about.
 */
final class TreeRootsRenderer implements BlockEntityRenderer<TreeRootsBlockEntity> {
    /** What is drawn of a root over the cell it hangs in, so that it comes out of the soil and not off it (blocks, the plan's own). */
    private static final float IN_SOIL = 0.05F;
    /** A root's room to sway beside a wall. */
    private static final double FREE = 0.07;
    /** How long a root may be with solid ground under its cell. */
    private static final float SHORT = 0.9F;
    /** Farther from the eye than this they hang still, and farther than the second their side twigs, thinner than a dot there, are left out (blocks). */
    private static final double STILL = 14.0, PLAIN = 20.0;
    private final Vector3f a = new Vector3f(), b = new Vector3f(), eye = new Vector3f();

    @Override
    public void render(TreeRootsBlockEntity roots, float partial, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        Level level = roots.getLevel();
        BlockState state = roots.getBlockState();
        if (level == null || !(state.getBlock() instanceof TreeRootsBlock)) {
            return;
        }
        CurtainPlan plan = CurtainPlan.current();
        List<List<Integer>> whole = HangingRoots.whole(plan.roots);
        if (whole.isEmpty()) {
            return;
        }
        double now = level.getGameTime() + (double) partial;
        BlockPos pos = roots.getBlockPos();
        Where where = state.getValue(TreeRootsBlock.WHERE);
        VertexConsumer out = buffers.getBuffer(RenderType.entitySolid(HangingRoots.BARK));
        if (where == Where.LOOSE) {
            loose(out, stack.last(), plan, whole, level, pos, now / 20.0, light);
            return;
        }
        // the room's own coordinates begin in the middle of its floor, between the two middle cells
        Direction front = state.getValue(TreeRootsBlock.FRONT), right = front.getCounterClockWise();
        double along = -(where.x + 0.5);
        Vec3 off = new Vec3(0.5 + right.getStepX() * along, -1.0, 0.5 + right.getStepZ() * along);
        if (CurtainRenderer.isDrawnAt(Vec3.atLowerCornerOf(pos).add(off))) {
            return;
        }
        float turn = -front.toYRot() * Mth.DEG_TO_RAD, cos = Mth.cos(turn), sin = Mth.sin(turn);
        for (List<Integer> root : whole) {
            int x = Mth.floor(plan.roots.get(root.get(0)).from().x);
            if (x != where.x && !(where.wide && x == (where.x < 0 ? where.x - 1 : where.x + 1))) {
                continue;
            }
            for (int i : root) {
                CurtainPlan.Root piece = plan.roots.get(i);
                if (piece.from().y >= HangingRoots.LOWEST) {
                    CurtainRenderer.sway(plan.motion, a.set(piece.from()), null, now / 20.0, 1.0F);
                    CurtainRenderer.sway(plan.motion, b.set(piece.to()), null, now / 20.0, 1.0F);
                    HangingRoots.piece(out, stack.last(), plan.roots, i, a, b, light, light, off, cos, sin, null);
                }
            }
        }
    }

    private void loose(VertexConsumer out, PoseStack.Pose pose, CurtainPlan plan, List<List<Integer>> whole, Level level, BlockPos pos, double seconds, int light) {
        long seed = pos.asLong();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Vec3.atLowerCornerOf(pos));
        double far = camera.distanceToSqr(0.5, 0.5, 0.5);
        float moves = (float) Math.max(0.0, Math.min(1.0, (STILL - Math.sqrt(far)) / 3.0)); // (it dies down before it stops)
        boolean plain = far > PLAIN * PLAIN;
        boolean open = level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
        int many = 2 + (int) (3 * DryGround.hash(seed, 1, 0, 7161));
        for (int n = 0; n < many; n++) {
            List<Integer> root = whole.get((int) (whole.size() * DryGround.hash(seed, n, 1, 7162)));
            Vector3f top = plan.roots.get(root.get(0)).from();
            float turn = (float) (Math.PI * 2 * DryGround.hash(seed, n, 2, 7163)), cos = Mth.cos(turn), sin = Mth.sin(turn);
            float lowest = top.y, x0 = 0, x1 = 0, z0 = 0, z1 = 0;
            for (int i : root) {
                Vector3f to = plan.roots.get(i).to();
                float x = to.x - top.x, z = to.z - top.z, tx = x * cos + z * sin, tz = z * cos - x * sin;
                lowest = Math.min(lowest, to.y);
                x0 = Math.min(x0, tx);
                x1 = Math.max(x1, tx);
                z0 = Math.min(z0, tz);
                z1 = Math.max(z1, tz);
            }
            float size = open ? 1.0F : Math.min(1.0F, SHORT / (CurtainPlan.ROOF - lowest));
            // (one in each quarter of the cell, so that they never stand in a bunch)
            int quarter = (n + (int) (4 * DryGround.hash(seed, 0, 3, 7164))) & 3;
            Vec3 off = new Vec3(within(0.12 + 0.5 * (quarter & 1) + 0.26 * DryGround.hash(seed, n, 4, 7165), x0, x1), 1.0 + IN_SOIL,
                    within(0.12 + 0.5 * (quarter >> 1) + 0.26 * DryGround.hash(seed, n, 5, 7166), z0, z1));
            double when = seconds + 20.0 * DryGround.hash(seed, n, 6, 7167);
            double ex = camera.x - off.x, ez = camera.z - off.z;
            eye.set((float) (ex * cos - ez * sin), (float) (camera.y - off.y), (float) (ez * cos + ex * sin));
            Vector3f last = null;
            for (int i : root) {
                CurtainPlan.Root piece = plan.roots.get(i);
                boolean on = last != null && last.distanceSquared(piece.from()) < 1.0E-6F;
                if (on) {
                    a.set(b);
                } else if (plain && last != null) {
                    break; // (the main root's pieces come first, one on the other)
                } else {
                    a.set(piece.from());
                    if (moves > 0) {
                        CurtainRenderer.sway(plan.motion, a, null, when, moves);
                    }
                    a.sub(top).mul(1.0F, size, 1.0F);
                }
                last = piece.to();
                b.set(last);
                if (moves > 0) {
                    CurtainRenderer.sway(plan.motion, b, null, when, moves);
                }
                b.sub(top).mul(1.0F, size, 1.0F);
                HangingRoots.piece(out, pose, plan.roots, i, a, b, light, light, off, cos, sin, eye);
            }
        }
    }

    /** Where a root that reaches so far to both sides comes out of the soil: so that all of it, swaying too, stays in its cell and none goes into a wall. */
    private static double within(double at, float back, float ahead) {
        double least = FREE - back, most = 1.0 - FREE - ahead;
        return least > most ? (least + most) / 2 : Mth.clamp(at, least, most);
    }

    /** They reach down into the cell below, and in a room to the sides. */
    @Override
    public AABB getRenderBoundingBox(TreeRootsBlockEntity roots) {
        return new AABB(roots.getBlockPos()).inflate(1.0, 0.1, 1.0).expandTowards(0, -1.0, 0);
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
