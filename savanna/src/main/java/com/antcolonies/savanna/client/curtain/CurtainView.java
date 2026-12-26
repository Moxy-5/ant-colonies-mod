package com.antcolonies.savanna.client.curtain;

import org.joml.Vector3f;

import com.antcolonies.savanna.curtain.CurtainMotion;
import com.antcolonies.savanna.curtain.CurtainPlan;
import com.antcolonies.savanna.curtain.CurtainPlan.Slot;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.entity.DriverAntQueenEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a player's game keeps for one living curtain: how light it is in its room, how deep in the mass each ant sits, whether
 * anything of it can be seen at all, and the shiver that runs over it when somebody comes close.
 */
final class CurtainView {
    /** The blocks whose light is read: the room's own 4 x 2 x 3 and one more all round; the first one's middle in the room. */
    private static final int NX = 6, NY = 4, NZ = 5;
    private static final float X0 = -2.5F, Y0 = -0.5F, Z0 = -2.0F;
    /** Somebody this near (blocks from the mass, level) makes it shiver; again only after they were this far. */
    private static final double CLOSE = 3.6, OFF = 4.6;

    final LivingCurtain curtain;
    final CurtainPlan plan = CurtainPlan.current();
    /** Each ant's own tone, so that one can be told from the next. */
    final float[] tone;
    private final float[] block = new float[NX * NY * NZ], sky = new float[NX * NY * NZ];
    private final boolean[] open = new boolean[NX * NY * NZ];
    private int openAt;
    private float openShare;
    /** The queen lying under it, when nothing is the matter with her: drawn with the ants. */
    DriverAntQueenEntity queen;
    /** Whether the last frame drew this curtain. */
    boolean drawn;
    /** How many hang or are on their way. */
    int hanging;
    boolean seen = true;
    /** How much of the young on the floor lies there (0 to 1): a small curtain's queen has few, and they grow in number one by one (Claude's picks). */
    float brood;
    private boolean counted;
    private static final float ALL_BROOD_AT = 1000.0F, BROOD_A_TICK = 1.0F / 600.0F;
    private int unseen;
    private boolean near;
    /** Game time of the last shiver's start, and where it came from. */
    double shiverAt = -1.0E9;
    private float shiverStrength = 1.0F;
    /** In the game the look session's shiver could hardly be seen from the glass (Claude's pick: so much harder it trembles and draws in). */
    private static final float TREMBLES = 2.2F, DRAWS = 2.0F;
    final Vector3f shiverFrom = new Vector3f();

    CurtainView(LivingCurtain curtain) {
        this.curtain = curtain;
        int n = plan.slots.size();
        tone = new float[n];
        for (int i = 0; i < n; i++) {
            tone[i] = 0.90F + 0.22F * CurtainMotion.hash(i, 201);
        }
        countOpen();
        readLight();
    }

    private float broodWanted() {
        return Math.min(1.0F, curtain.ants() / ALL_BROOD_AT);
    }

    /** How much light gets in to a hanging ant with as many hanging as now: 0 to 1. */
    float open(Slot slot) {
        return Mth.lerp(openShare, slot.open()[openAt], slot.open()[Math.min(openAt + 1, slot.open().length - 1)]);
    }

    /** Which two of the plan's counts the number hanging now lies between. */
    private void countOpen() {
        int[] counts = plan.counts;
        hanging = curtain.hangingNow();
        openAt = 0;
        while (openAt < counts.length - 1 && hanging >= counts[openAt + 1]) {
            openAt++;
        }
        openShare = openAt == counts.length - 1 ? 0.0F : Mth.clamp((hanging - counts[openAt]) / (float) (counts[openAt + 1] - counts[openAt]), 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- once a tick

    void tick(Level level, Vec3 eye) {
        if ((curtain.tickCount & 7) == 0) {
            readLight();
            curtain.lookAtSoil();
        }
        brood = counted ? Mth.approach(brood, broodWanted(), BROOD_A_TICK) : broodWanted(); // (made before the curtain has heard its number)
        counted = true;
        findQueen(level);
        countOpen();
        boxes(level);
        boolean canSee = look(level, eye);
        unseen = canSee ? 0 : unseen + 1;
        seen = unseen < 4;
        double closest = Double.MAX_VALUE;
        Vec3 from = null;
        Vec3 middle = curtain.position().add(0, 1.0, 0);
        for (Player player : level.players()) {
            Vec3 at = player.getEyePosition();
            double d = Math.max(at.subtract(middle).horizontalDistance(), Math.abs(at.y - middle.y) - 1.0);
            if (d < closest && !player.isSpectator()) {
                closest = d;
                from = at;
            }
        }
        if (closest < CLOSE && !near) {
            near = true;
            shiver(level.getGameTime(), curtain.toRoom(from), 1.0F);
        } else if (closest > OFF) {
            near = false;
        } else if (near && level.getGameTime() - shiverAt > 180 && closest < CLOSE) {
            shiver(level.getGameTime(), curtain.toRoom(from), 0.45F);      // somebody is still there: a smaller one now and then
        }
    }

    /** The real ants' boxes go where they are drawn, so that a blow aimed at one hits her. */
    private void boxes(Level level) {
        if (curtain.real() == 0) {
            return;
        }
        CurtainMotion motion = curtain.motion();
        double now = level.getGameTime();
        for (DriverAntEntity ant : level.getEntitiesOfClass(DriverAntEntity.class, curtain.getBoundingBox().inflate(3.0, 2.5, 3.0), a -> a.curtain() == curtain.getId())) {
            if (ant.curtainPlace() >= plan.slots.size()) {
                continue;
            }
            motion.place(ant.curtainPlace(), now, SPOT);
            if (SPOT.gait != CurtainMotion.Gait.GONE && SPOT.onMass > 0) {
                float draw = drawnIn(SPOT.at, now) * SPOT.onMass;
                CurtainRenderer.sway(plan.motion, SPOT.at, SPOT.turn, now / 20.0, SPOT.onMass);
                CurtainRenderer.pull(plan.motion, SPOT.at, draw);
                Vec3 at = curtain.toWorld(SPOT.turn.transform(new Vector3f(0, plan.slots.get(ant.curtainPlace()).size().middle, 0)).add(SPOT.at));
                ant.setPos(at.x, at.y - ant.getBbHeight() / 2.0, at.z);
            }
        }
    }

    private static final CurtainMotion.Spot SPOT = new CurtainMotion.Spot();

    private void findQueen(Level level) {
        if ((curtain.tickCount & 15) == 0 || queen != null && queen.isRemoved()) {
            queen = level.getEntitiesOfClass(DriverAntQueenEntity.class, new AABB(curtain.position(), curtain.position()).inflate(1.0),
                    DriverAntQueenEntity::isNoAi).stream().findFirst().orElse(null);
        }
        if (queen != null && (!queen.isAlive() || queen.hurtTime > 0 || !queen.isNoAi() || queen.isInvisible())) {
            queen = null;                       // her own drawing shows a blow and her dying
        }
    }

    void shiver(double when, Vector3f from, float strength) {
        if (when - shiverAt > 105) {            // (the last one has died out)
            shiverAt = when;
            shiverStrength = strength;
            // it begins at the ant nearest to who came
            float nearest = Float.MAX_VALUE;
            for (Slot s : plan.slots.subList(0, Math.min(curtain.hangingNow(), plan.slots.size()))) {
                if (s.at().distanceSquared(from) < nearest) {
                    nearest = s.at().distanceSquared(from);
                    shiverFrom.set(s.at());
                }
            }
        }
    }

    /** How long the shiver has been where {@code at} is (seconds, under 0: not yet there). */
    private float since(Vector3f at, double now) {
        double since = (now - shiverAt) / 20.0;
        return since < 0 || since > 8.0 ? -1.0F : (float) since - at.distance(shiverFrom) / plan.motion.shiverSpeed();
    }

    /** It dies out with the way it has gone. */
    private float left(Vector3f at) {
        return Math.max(0.0F, 1.0F - at.distance(shiverFrom) / plan.motion.shiverReach());
    }

    /** How hard an ant at {@code at} trembles just now (1: as the look session has it). */
    float shake(Vector3f at, double now) {
        float x = since(at, now) / plan.motion.shiverSeconds();
        return x < 0 || x >= 1 ? 0.0F : Mth.sin(Mth.PI * (float) Math.pow(x, 0.45)) * left(at) * TREMBLES * shiverStrength;
    }

    /** How far the mass has drawn itself in there: quick to come, slow to go. */
    float drawnIn(Vector3f at, double now) {
        float u = since(at, now) / plan.motion.slow();
        if (u < 0 || u >= 1) {
            return 0.0F;
        }
        return DRAWS * shiverStrength * left(at) * (u < 0.2F ? Mth.square(u / 0.2F) * (3.0F - 2.0F * u / 0.2F) : Mth.square(Mth.cos((u - 0.2F) / 0.8F * Mth.HALF_PI)));
    }

    /** Seconds since a soldier at {@code at} began to look up at who came: under 0, or past the whole of it, she does not. */
    float stares(Vector3f at, double now) {
        CurtainPlan.Stare stare = plan.motion.stare();
        float x = since(at, now);
        return x < 0 || at.distance(shiverFrom) > stare.reach() ? -1.0F : x - stare.after();
    }

    /** Whether the eye can see any of some points about the mass past the blocks that hide things. */
    private boolean look(Level level, Vec3 eye) {
        if (eye.distanceToSqr(curtain.position()) < 9.0 || curtain.state().missing() != 0) { // (from above through one broken block it is all in sight)
            return true;
        }
        int seed = curtain.tickCount % 3;
        for (int i = 0; i < 18; i++) {
            Vector3f p = new Vector3f((i % 3 - 1) * 1.45F + (seed - 1) * 0.3F, 0.15F + 0.85F * (i / 3 % 3), i < 9 ? 0.9F : -0.9F);
            if (clear(level, eye, curtain.toWorld(p))) {
                return true;
            }
        }
        return false;
    }

    private static boolean clear(Level level, Vec3 eye, Vec3 to) {
        return BlockGetter.traverseBlocks(eye, to, level, (l, pos) -> l.getBlockState(pos).isSolidRender(l, pos) ? Boolean.FALSE : null, l -> Boolean.TRUE);
    }

    // ---------------------------------------------------------------- light

    private void readLight() {
        Level level = curtain.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < NY; y++) {
            for (int z = 0; z < NZ; z++) {
                for (int x = 0; x < NX; x++) {
                    Vec3 at = curtain.toWorld(new Vector3f(X0 + x, Y0 + y, Z0 + z));
                    pos.set(Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z));
                    int i = (y * NZ + z) * NX + x;
                    open[i] = !level.getBlockState(pos).isSolidRender(level, pos);
                    block[i] = level.getBrightness(LightLayer.BLOCK, pos);
                    sky[i] = level.getBrightness(LightLayer.SKY, pos);
                }
            }
        }
    }

    /** The light at a place in the room, evened out between the blocks about it, as Minecraft packs it. */
    int light(float x, float y, float z) {
        float fx = Mth.clamp(x - X0, 0, NX - 1.001F), fy = Mth.clamp(y - Y0, 0, NY - 1.001F), fz = Mth.clamp(z - Z0, 0, NZ - 1.001F);
        int ix = (int) fx, iy = (int) fy, iz = (int) fz;
        fx -= ix;
        fy -= iy;
        fz -= iz;
        float b = 0, s = 0, w = 0;
        for (int c = 0; c < 8; c++) {
            int i = ((iy + (c >> 1 & 1)) * NZ + iz + (c >> 2)) * NX + ix + (c & 1);
            if (open[i]) {
                float k = ((c & 1) == 0 ? 1 - fx : fx) * ((c >> 1 & 1) == 0 ? 1 - fy : fy) * ((c >> 2) == 0 ? 1 - fz : fz);
                b += k * block[i];
                s += k * sky[i];
                w += k;
            }
        }
        if (w < 1.0E-3F) {
            return 0;
        }
        return Math.round(b / w) << 4 | Math.round(s / w) << 20;
    }
}
