package com.antcolonies.savanna.client.bee;

import java.util.HashSet;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.AngryBeeSwarm;
import com.antcolonies.savanna.animal.SwarmCloud;
import com.antcolonies.savanna.bee.HiveSlots;
import com.antcolonies.savanna.block.hive.HiveBlock;
import com.antcolonies.savanna.block.hive.HiveModels;
import com.antcolonies.savanna.registry.SavannaEntities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Every moving bee that is not a real mob, drawn in one {@link BeeBatch} pass a frame (the bees' plan
 * {@code docs/plans/honey-bees-game.md}, stage 4, parts C and D; the bench's way, {@code client/bench/BeeBench}): the
 * angry swarms' clouds and the calm walls' crawlers ({@link WallCrawlers}). The swarm entity's own renderer draws nothing.
 *
 * <p><b>A swarm's bees.</b> Bee {@code i} of a swarm has its own orbit round the swarm's middle (0.68 to 3 blocks out,
 * bobbing, a little quicker the nearer in; the warning's 20 guards a tighter ring), its wings up and down by turns.
 * Pouring, bee {@code i} sits on its own launch slot ({@link HiveSlots#launchers}, the very bee its wall left out when
 * it thinned) till its turn, then flies a curve out from the comb to its place in the cloud; landing, the other way. The
 * card's hollow eye: no bee nearer the camera than 0.68 blocks, so a cloud round the player's own head never blinds; a
 * bee inside a solid block is left out.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class SwarmRenderer {
    /** The card's hollow eye (blocks). */
    static final double EYE = 0.68;
    /** A bee's thickness: a bee sitting on a wall that still shows it sits on its back. */
    static final double PROUD = 0.045;
    /** The wings' see-through while flying (a blur) and folded. */
    static final int BLUR = 0xB8FFFFFF, FOLDED = 0xFFFFFFFF;
    /** How far off swarms are drawn (blocks). */
    static final double REACH = 96;

    private static final BeeBatch BATCH = new BeeBatch();
    private static int frame;

    private SwarmRenderer() {
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !BeeFaces.ready()) {
            return;
        }
        frame++;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 eye = event.getCamera().getPosition();
        BATCH.begin(event.getCamera(), event.getProjectionMatrix(), mc.getWindow().getHeight());
        Draw draw = new Draw(level, eye, BATCH);
        AABB near = new AABB(eye, eye).inflate(REACH);
        Set<BlockPos> warning = new HashSet<>();
        for (AngryBeeSwarm swarm : level.getEntities(SavannaEntities.ANGRY_BEE_SWARM.get(), near, e -> !e.isRemoved())) {
            swarm(draw, swarm, swarm, partial);
            if (swarm.state() == AngryBeeSwarm.WARN) {
                warning.add(swarm.home());
            }
        }
        for (com.antcolonies.savanna.animal.BeeSwarm swarm : level.getEntities(SavannaEntities.BEE_SWARM.get(), near, e -> !e.isRemoved())) {
            swarm(draw, swarm, swarm, partial);     // a calm swarm on its way to a new home (stage 6): the same cloud
        }
        WallCrawlers.draw(draw, partial, warning);
        BATCH.end(mc.renderBuffers().bufferSource());
    }

    /** What one frame's drawing needs: the level, the camera's eye and the batch, and a few things to work in. */
    static final class Draw {
        final ClientLevel level;
        final Vec3 eye;
        final BeeBatch batch;
        final Matrix4f m = new Matrix4f();
        final BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();

        Draw(ClientLevel level, Vec3 eye, BeeBatch batch) {
            this.level = level;
            this.eye = eye;
            this.batch = batch;
        }

        /** The light where a bee is, or -1 when it is inside a solid block (not drawn). */
        int light(double x, double y, double z) {
            cell.set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
            BlockState s = level.getBlockState(cell);
            if (s.isSolidRender(level, cell)) {
                return -1;
            }
            return LevelRenderer.getLightColor(level, cell);
        }

        /** A bee sitting on a slot of the hive whose upper block is {@code upper}, {@code proud} blocks out of the comb. */
        void sit(BlockPos upper, float[] slot, int turns, double proud, BeeFaces pose, int tint) {
            Matrix4f cling = HiveSlots.cling(slot, turns);
            Vector3f out = cling.getColumn(1, new Vector3f()).normalize();
            double x = upper.getX() + cling.m30() + out.x * proud, y = upper.getY() + cling.m31() + out.y * proud,
                    z = upper.getZ() + cling.m32() + out.z * proud;
            int light = light(x, y, z);
            if (light < 0) {
                return;
            }
            m.set(cling).setTranslation((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z));
            batch.add(m, pose, light, tint);
        }

        /**
         * A flying bee at {@code at}, its head along {@code way} (any length; nose a little up), wings by turns. Kept
         * {@link #EYE} from the camera.
         */
        void fly(Vec3 at, Vec3 way, int i) {
            double dx = at.x - eye.x, dy = at.y - eye.y, dz = at.z - eye.z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d < EYE) {
                if (d < 1.0E-3) {
                    return;
                }
                double k = EYE / d;
                dx *= k;
                dy *= k;
                dz *= k;
            }
            int light = light(eye.x + dx, eye.y + dy, eye.z + dz);
            if (light < 0) {
                return;
            }
            float yaw = way.horizontalDistanceSqr() < 1.0E-8 ? 0.0F : (float) Math.atan2(-way.x, -way.z);
            float pitch = (float) Mth.clamp(Math.atan2(way.y, Math.sqrt(way.horizontalDistanceSqr()) + 1.0E-6), -0.9, 0.9) + 0.25F;
            m.translation((float) dx, (float) dy, (float) dz).rotateY(yaw).rotateX(pitch);
            batch.add(m, (frame + i) % 2 == 0 ? BeeFaces.wingsUp() : BeeFaces.wingsDown(), light, BLUR);
        }
    }

    // ---------------------------------------------------------------- a swarm's bees

    /** The place of bee {@code i} in a swarm's cloud round {@code middle} at {@code time} (seconds). */
    static Vec3 cloud(Vec3 middle, int i, double time, boolean warning) {
        float h1 = Mth.frac(i * 0.61803F), h2 = Mth.frac(i * 0.38197F + 0.3F), h3 = Mth.frac(i * 0.7548F + 0.6F);
        double r = EYE + (warning ? 0.9 : 2.3) * h1, angle = Mth.TWO_PI * h2 + time * (1.5 + 2.5 * h3) / r;
        double y = (warning ? 0.45 : 0.9) * Math.sin(time * (1 + h3) + Mth.TWO_PI * h1);
        return new Vec3(middle.x + r * Math.cos(angle), middle.y + y, middle.z + r * Math.sin(angle));
    }

    private static void swarm(Draw draw, net.minecraft.world.entity.Entity entity, SwarmCloud swarm, float partial) {
        int n = swarm.bees();
        if (n <= 0) {
            return;
        }
        byte look = swarm.cloudLook();
        double age = swarm.stateAge() + partial;
        double time = (entity.tickCount + partial) / 20.0;
        Vec3 middle = entity.getPosition(partial);
        boolean warning = swarm.tight();
        // the slots its bees pour off or land on, if that hive is still there (a calm swarm keeps the state it poured off)
        BlockPos home = swarm.slotsAt();
        BlockState hive = swarm.slotsState(draw.level);
        float[][] slots = null;
        if (hive != null && hive.getBlock() instanceof HiveBlock block && HiveBlock.upper(hive)) {
            slots = swarm.allSlots() && !(block instanceof com.antcolonies.savanna.block.hive.CavityHiveBlock)
                    ? HiveSlots.all(block, hive) : HiveSlots.launchers(block, hive);
        }
        if (slots != null && slots.length == 0) {
            slots = null;
        }
        int turns = slots == null ? 0 : HiveModels.quarterTurns(hive);
        // a warning's guards sit on the backs of a wall that still shows them (it thins only at the eruption)
        double proud = warning ? PROUD : 0.0;
        int warned = swarm.warned();
        double dt = 0.05;
        for (int i = 0; i < n; i++) {
            Vec3 place = cloud(middle, i, time, warning);
            float[] slot = slots == null ? null : slots[i % slots.length];
            double out;                         // 0 on its slot, 1 in the cloud
            switch (look) {
                case SwarmCloud.WARN -> out = leaving(age, i, n);
                case SwarmCloud.POUR -> out = i < warned ? 1 : leaving(age, i - warned, n - warned);
                case SwarmCloud.LAND -> out = 1 - leaving(age + AngryBeeSwarm.SIT, i, n);
                case SwarmCloud.SETTLED -> out = 0;
                default -> out = 1;
            }
            if (slot == null) {
                out = look == SwarmCloud.SETTLED || look == SwarmCloud.LAND ? 0 : 1;
                if (out == 0) {
                    continue;                   // no hive to land on: gone in
                }
            }
            if (out <= 0) {
                draw.sit(home, slot, turns, proud, BeeFaces.rest(), FOLDED);
                continue;
            }
            Vec3 at = out >= 1 ? place : between(home, slot, turns, place, out);
            Vec3 next = out >= 1 ? cloud(middle, i, time + dt, warning) : between(home, slot, turns, place, Math.min(1, out + 0.08));
            Vec3 way = next.subtract(at);
            if (look == SwarmCloud.LAND && out < 1) {
                way = way.reverse();            // flying back in: head first onto the comb
            }
            draw.fly(at, way, i);
        }
    }

    /**
     * How far out of the comb bee {@code k} of {@code m} is {@code age} ticks into a pour (0 on its slot, 1 in the
     * cloud): the first {@link AngryBeeSwarm#SIT} ticks every bee sits, then bee {@code k} leaves at
     * {@code SIT + STREAM * k / m} and takes {@link AngryBeeSwarm#FLIGHT} ticks.
     */
    static double leaving(double age, int k, int m) {
        double start = AngryBeeSwarm.SIT + AngryBeeSwarm.STREAM * (double) k / Math.max(1, m);
        return Mth.clamp((age - start) / AngryBeeSwarm.FLIGHT, 0.0, 1.0);
    }

    /** A bee {@code out} of the way from its slot to its place in the cloud: eased, bowed out from the comb. */
    private static Vec3 between(BlockPos upper, float[] slot, int turns, Vec3 place, double out) {
        HiveSlots.Spot spot = HiveSlots.spot(upper, slot, turns, PROUD);
        double e = out * out * (3 - 2 * out);
        double bow = 0.6 * Math.sin(Math.PI * out);
        return spot.at().add(place.subtract(spot.at()).scale(e)).add(spot.out().scale(bow));
    }
}
