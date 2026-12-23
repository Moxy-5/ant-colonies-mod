package com.antcolonies.savanna.client.curtain;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.curtain.CurtainMotion;
import com.antcolonies.savanna.curtain.CurtainMotion.Gait;
import com.antcolonies.savanna.curtain.CurtainMotion.Spot;
import com.antcolonies.savanna.curtain.CurtainPlan;
import com.antcolonies.savanna.curtain.CurtainPlan.Size;
import com.antcolonies.savanna.curtain.CurtainPlan.Slot;
import com.antcolonies.savanna.curtain.LivingCurtain;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws every living curtain's ants, real ones and drawn ones alike ({@code docs/plans/driver-ants-game/curtain-game.md}).
 * Each ant is one short call to the graphics card: her pose lies there ready ({@link AntMesh}), only her place, light and
 * shade are told. The light on her is Minecraft's own for creatures, with the shine of her armour on top ({@code shaders/core/curtain_ant});
 * with a shader pack on she is drawn with Minecraft's creature shader, which the pack puts its own in place of.
 *
 * <p>Left out: a curtain off the screen, behind solid blocks ({@link CurtainView}) or past {@link #REACH}; single ants off the
 * screen; parts thinner than about a pixel; from {@link #FAR} on the simpler models.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class CurtainRenderer {
    /** How far off a curtain is drawn (blocks). */
    private static final double REACH = 64.0;
    /** From here the medium one's and the soldier's simpler models (blocks; the living ants' own distances, {@code DriverAntsClient}). */
    private static final float[] FAR = {Float.MAX_VALUE, 3.5F, 5.5F, Float.MAX_VALUE};
    /** A face narrower than this on the screen is left out (pixels). */
    private static final float THIN = 0.45F;
    private static final Map<LivingCurtain, CurtainView> VIEWS = new LinkedHashMap<>();
    private static final CurtainMeshes MESHES = new CurtainMeshes();

    // What one frame draws, gathered by model: near small, medium, soldier, grub, then their far looks.
    private static final int SIZES = Size.values().length, GROUPS = 2 * SIZES, KEPT = 8;
    private static final Group[] GROUP = new Group[GROUPS];
    /** Where the shine's light is: outside the window, over the player's head. */
    private static final Vector3f LAMP = new Vector3f(0.0F, 2.4F, 3.2F);
    /** How much light is left to an ant deep in the mass (the look session's number). */
    private static final float DEEP = 0.20F;
    private static ShaderInstance antShader;

    static {
        for (int i = 0; i < GROUPS; i++) {
            GROUP[i] = new Group();
        }
    }

    /** For measuring ({@link CurtainMeter}): the last frame's pass, the ants drawn and their faces. */
    static float passMs;
    static int drawnAnts, drawnFaces;

    private static final class Group {
        float[] at = new float[KEPT * 256];
        int[] what = new int[3 * 256];
        int count;

        void add(float x, float y, float z, Quaternionf q, float shade, float frame, int faces, int light) {
            if (count * 3 == what.length) {
                at = Arrays.copyOf(at, at.length * 2);
                what = Arrays.copyOf(what, what.length * 2);
            }
            int i = count * KEPT, k = count * 3;
            at[i] = x;
            at[i + 1] = y;
            at[i + 2] = z;
            at[i + 3] = q.x;
            at[i + 4] = q.y;
            at[i + 5] = q.z;
            at[i + 6] = q.w;
            at[i + 7] = shade;
            what[k] = Float.floatToRawIntBits(frame);
            what[k + 1] = faces;
            what[k + 2] = light;
            count++;
        }
    }

    private CurtainRenderer() {
    }

    /** Whether a curtain draws this queen with its ants, in the same light. */
    public static boolean drawsHer(Entity queen) {
        for (CurtainView view : VIEWS.values()) {
            if (view.queen == queen && view.drawn) {
                return true;
            }
        }
        return false;
    }

    /** Whether a curtain whose room begins there was drawn this frame: then its roots were too. */
    static boolean isDrawnAt(Vec3 room) {
        for (CurtainView view : VIEWS.values()) {
            if (view.drawn && view.curtain.position().distanceToSqr(room) < 0.25) {
                return true;
            }
        }
        return false;
    }

    @EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(SavannaEntities.LIVING_CURTAIN.get(), NoopRenderer::new);
            event.registerBlockEntityRenderer(com.antcolonies.savanna.registry.SavannaBlockEntities.TREE_ROOTS.get(), context -> new TreeRootsRenderer());
            LivingCurtain.clientJoined = c -> VIEWS.put(c, new CurtainView(c));
            LivingCurtain.clientLeft = VIEWS::remove;
        }

        @SubscribeEvent
        public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "curtain_ant"),
                    DefaultVertexFormat.NEW_ENTITY), s -> antShader = s);
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (!VIEWS.isEmpty()) {
                VIEWS.clear();
            }
            MESHES.close();
            return;
        }
        VIEWS.keySet().removeIf(c -> c.isRemoved() || c.level() != mc.level);
        if (!mc.isPaused()) {
            Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
            VIEWS.values().forEach(v -> {
                if (v.curtain.distanceToSqr(eye) < REACH * REACH) {
                    v.tick(mc.level, eye);
                }
            });
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        passMs = 0;
        drawnAnts = drawnFaces = 0;
        if (VIEWS.isEmpty()) {
            return;
        }
        CurtainMeter.begin();
        long start = System.nanoTime();
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = event.getCamera().getPosition();
        boolean shaders = ShaderPacks.on();
        double now = clock(mc.level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false), start, mc.level.tickRateManager().tickrate());
        VIEWS.values().forEach(v -> v.drawn = false);
        for (CurtainView view : VIEWS.values()) {
            LivingCurtain curtain = view.curtain;
            double away = Math.sqrt(curtain.distanceToSqr(eye));
            AABB box = new AABB(curtain.position(), curtain.position()).inflate(2.7, 0.2, 2.7).expandTowards(0, 2.3, 0);
            if (away > REACH || !view.seen || curtain.level() != mc.level || !event.getFrustum().isVisible(box)) {
                continue;
            }
            if (!MESHES.ready(shaders)) {
                break;
            }
            view.drawn = true;
            draw(view, eye, now, event.getProjectionMatrix(), mc.getWindow().getHeight(), shaders);
        }
        passMs = (System.nanoTime() - start) / 1.0E6F;
        CurtainMeter.end(VIEWS.keySet().iterator().next());
    }

    private static double real, lag;
    private static long clockAt;

    /**
     * The game's time without its jumps: a slow server's time packet sets a player's clock back about once a second. After a jump the
     * curtain goes on from where it was and comes round to the right time in the next seconds.
     */
    private static double clock(double time, long nano, float rate) {
        double step = time - real, seconds = Math.min(0.25, (nano - clockAt) / 1.0E9);
        if (step < 0 || step > Math.max(5.0, 2.0 * rate * seconds)) {
            lag -= step;
        }
        lag = Math.abs(lag) > Math.max(40.0, 2.0 * rate) ? 0.0 : lag * Math.exp(-seconds);
        real = time;
        clockAt = nano;
        return time + lag;
    }

    private static final Matrix4f ROOM = new Matrix4f(), ANT = new Matrix4f(), SCREEN = new Matrix4f();
    private static final FrustumIntersection FRUSTUM = new FrustumIntersection();
    private static final Spot SPOT = new Spot();
    private static final Quaternionf Q = new Quaternionf();
    private static final Vector3f V = new Vector3f(), EYE = new Vector3f();

    private static void draw(CurtainView view, Vec3 eye, double now, Matrix4f projection, int height, boolean shaders) {
        LivingCurtain curtain = view.curtain;
        Vec3 off = curtain.position().subtract(eye);
        float turn = curtain.roomTurn();
        ROOM.set(RenderSystem.getModelViewMatrix()).translate((float) off.x, (float) off.y, (float) off.z).rotateY(turn);
        FRUSTUM.set(projection.mul(ROOM, SCREEN));
        EYE.set((float) -off.x, (float) -off.y, (float) -off.z).rotateY(-turn);
        // a thing w blocks broad is under THIN pixels past w * reach blocks
        float reach = Math.abs(projection.m11()) * height / 2.0F / THIN;
        float zoom = Math.abs(projection.m11()) / 1.428F;       // 1 at Minecraft's usual view of 70 degrees
        for (Group g : GROUP) {
            g.count = 0;
        }
        CurtainMotion motion = curtain.motion();
        double seconds = now / 20.0;
        int most = motion.most(now);
        for (int k = 0; k < most; k++) {
            if (curtain.gone().get(k)) {
                continue;
            }
            motion.place(k, now, SPOT);
            if (SPOT.gait != Gait.GONE) {
                fine = SPOT.gait == Gait.HANG ? 1.0F : 0.5F;
                ant(view, view.plan.slots.get(k), k, now, seconds, reach, zoom);
            }
        }
        fine = 0.4F;
        int passing = Math.max(curtain.state().from(), curtain.state().to()) / CurtainMotion.PASSING;
        for (int i = 0; i < passing; i++) {
            Slot slot = motion.passing(i, now, SPOT);
            if (SPOT.gait != Gait.GONE) {
                ant(view, slot, -1, now, seconds, reach, zoom);
            }
        }
        for (int i = 0;; i++) {
            CurtainPlan.Climber her = motion.climber(i, now, SPOT);
            if (her == null) {
                break;
            }
            if (SPOT.gait != Gait.GONE) {
                float draw = view.drawnIn(SPOT.at, now) * SPOT.onMass;
                sway(view.plan.motion, SPOT.at, SPOT.turn, seconds, SPOT.onMass);
                pull(view.plan.motion, SPOT.at, draw);
                boolean climbs = SPOT.onMass > 0;
                String pose = climbs ? her.pose() : SPOT.gait == Gait.FALL ? "fall" : CurtainMeshes.WALK;
                double time = climbs ? SPOT.walked : SPOT.gait == Gait.FALL ? seconds : SPOT.walked / her.size().stride;
                add(her.size(), SPOT.at, SPOT.turn, pose, time, SPOT.gait == Gait.WALK, Mth.lerp(SPOT.out, DEEP, 0.95F), SPOT.at.distance(EYE), reach, zoom,
                        view.light(SPOT.at.x, SPOT.at.y, SPOT.at.z));
            }
        }
        int court = view.queen == null ? 0 : most > 0 ? CurtainMotion.COURT.length : 0;
        for (int i = 0; i < court; i++) {
            motion.court(i, now, SPOT);
            if (SPOT.gait == Gait.GONE) {
                continue;
            }
            float away = SPOT.at.distance(EYE);
            Size size = CurtainMotion.COURT[i].size();
            boolean walks = SPOT.gait == Gait.WALK;
            add(size, SPOT.at, SPOT.turn, walks ? CurtainMeshes.WALK : SPOT.gait == Gait.STAND ? CurtainMeshes.STAND : CurtainMeshes.TEND,
                    walks ? SPOT.walked / size.stride : seconds + i * 1.7, walks, 1.0F, away, reach, zoom, view.light(SPOT.at.x, SPOT.at.y, SPOT.at.z));
        }
        send(view, projection, turn, (float) off.length(), reach, shaders || antShader == null, seconds);
        HangingRoots.draw(view, off, turn, now);
    }

    /** One ant into her model's group: the mass's sway, the shiver, her pose at this moment, her light. */
    private static void ant(CurtainView view, Slot slot, int k, double now, double seconds, float reach, float zoom) {
        Vector3f at = SPOT.at;
        CurtainPlan.Motion motion = view.plan.motion;
        float extra = 0.0F;
        if (SPOT.onMass > 0) {
            float draw = view.drawnIn(at, now) * SPOT.onMass, shake = SPOT.gait == Gait.HANG ? view.shake(slot.at(), now) : 0.0F;
            sway(motion, at, SPOT.turn, seconds, SPOT.onMass);
            if (shake > 0) {
                float beat = (float) (seconds % 1000.0 * Math.PI * 2 * motion.shiverHertz()) + slot.at().x * 11.0F + slot.at().y * 17.0F + slot.at().z * 7.0F, far = shake * motion.shiverFar();
                at.add(far * Mth.sin(beat), 0.0F, far * Mth.cos(beat * 0.83F));
                SPOT.turn.mul(Q.rotationXYZ(shake * motion.shiverTurn() * Mth.sin(beat * 0.9F), shake * motion.shiverTurn() * Mth.cos(beat), 0.0F));
                extra = shake * 0.35F;
            }
            pull(motion, at, draw);
        }
        if (!FRUSTUM.testSphere(at.x, at.y, at.z, 0.32F)) {
            return;
        }
        float away = at.distance(EYE), tone = k < 0 ? 1.0F : view.tone[k], shade = tone;
        int light = view.light(at.x, at.y, at.z);
        Size size = slot.size();
        String pose = slot.alone() != null && view.hanging <= slot.aloneTo() ? slot.alone() : slot.pose();
        double time;
        switch (SPOT.gait) {
            case WALK -> {
                boolean over = SPOT.onMass > 0.5F;
                pose = over ? "climb" : CurtainMeshes.WALK;
                time = -1.0;
                if (size == Size.GRUB) {        // a grub goes nowhere by herself: a medium one has her in her jaws
                    add(Size.MEDIUM, at, SPOT.turn, pose, over ? SPOT.walked / Size.MEDIUM.climb : SPOT.walked / Size.MEDIUM.stride, true, shade, away, reach, zoom, light);
                    at.add(SPOT.turn.transform(V.set(0.0F, 1.0F, -8.6F).mul(Size.MEDIUM.scale)));
                    Q.rotationY(Mth.HALF_PI);
                    SPOT.turn.mul(Q);
                    pose = slot.pose();
                    time = seconds + slot.phase();
                } else {
                    add(size, at, SPOT.turn, pose, SPOT.walked / (over ? size.climb : size.stride) + slot.phase(), true, shade, away, reach, zoom, light);
                    return;
                }
            }
            case LET_GO -> {
                pose = "let_go";
                time = SPOT.since;
            }
            case FALL -> {
                pose = "fall";
                time = seconds + slot.phase();
            }
            case LAND -> {
                pose = "land";
                time = SPOT.since;
            }
            case STAND -> {
                pose = CurtainMeshes.STAND;
                time = seconds + slot.phase() * 7.0;
            }
            default -> {
                time = seconds + slot.phase() * 7.0 + extra;
                shade = tone * Mth.lerp(view.open(slot), DEEP, 1.08F);
                CurtainPlan.Stare stare = motion.stare();
                float up = size == Size.SOLDIER ? view.stares(slot.at(), now) : -1.0F;
                if (up >= 0 && up < stare.in() + stare.seconds() + stare.out() && CurtainMeshes.stares(size, pose)) {
                    if (up >= stare.in() && up < stare.in() + stare.seconds()) {
                        CurtainPlan.Pose held = view.plan.poses.get(size).get(pose + CurtainPlan.STARE);
                        pose = held.name();     // (whole rounds of it, so that it ends as it began)
                        time = (up - stare.in()) / stare.seconds() * Math.max(1, Math.round(stare.seconds() / held.seconds())) * held.seconds();
                    } else {
                        // between her quiet pose, as it is at the moment nearest to hers, and the look
                        float quiet = view.plan.poses.get(size).get(pose).seconds();
                        double met = time - (up < stare.in() ? up : up - stare.in() - stare.seconds() - stare.out());
                        pose = CurtainMeshes.between(pose, met / quiet);
                        float u = up < stare.in() ? up / stare.in() : 1.0F - (up - stare.in() - stare.seconds()) / stare.out();
                        time = u * u * (3.0F - 2.0F * u);
                    }
                }
            }
        }
        if (size == Size.GRUB) {
            pose = slot.pose();
        }
        add(size, at, SPOT.turn, pose, time, false, shade, away, reach, zoom, light);
    }

    /** Of those who stand apart from the mass thinner parts are drawn too: against the floor a leg that is missing shows. */
    private static float fine = 1.0F;

    /** {@code round}: {@code time} counts rounds of the pose, not seconds. */
    private static void add(Size size, Vector3f at, Quaternionf turn, String pose, double time, boolean round, float shade, float away, float reach, float zoom,
            int light) {
        boolean far = away > FAR[size.ordinal()] * zoom;
        AntMesh mesh = MESHES.ant(size, far);
        AntMesh.Clip clip = mesh.clips.get(pose);
        if (clip == null) {                     // a plan without this pose
            clip = mesh.clips.get(pose.equals("climb") || pose.equals("fall") ? CurtainMeshes.WALK : CurtainMeshes.STAND);
        }
        GROUP[size.ordinal() + (far ? SIZES : 0)].add(at.x, at.y, at.z, turn, shade, clip.at(round ? time * clip.seconds() : time), mesh.facesFor(away / reach * fine), light);
    }

    /**
     * The mass moves as one: it swings, more the lower, and breathes, and leans as it swings so that the chains hang along their
     * own line (the look session's sums, {@code docs/plans/driver-ants-game/curtain.md}). A smooth field, so ants that hold each other keep
     * hold. {@code turn}: leaned with it, or null.
     */
    static void sway(CurtainPlan.Motion m, Vector3f at, Quaternionf turn, double seconds, float share) {
        float h = Math.max(0.0F, CurtainPlan.ROOF - at.y), x = at.x;
        share *= m.free(at.y);
        if (h < 1.0E-3F || share <= 0) {
            return;
        }
        float round = (float) (Math.PI * 2);
        float sx = Mth.sin(round * (float) (seconds / m.secondsX() % 1.0) + x * 0.7F), sz = Mth.sin(round * (float) (seconds / m.secondsZ() % 1.0) + x * 0.9F + 1.0F);
        float k = (float) Math.pow(h / 1.3F, 1.6) * share;
        float breath = m.breath() * Mth.sin(round * (float) (seconds / m.breathSeconds() % 1.0) - h * 1.3F) * Math.min(1.0F, h / 0.4F) * share;
        at.x += m.swayX() * k * sx + breath * x;
        at.y -= breath * 0.18F * h;
        // and each strand a little for itself (Claude's pick): neighbours still go together, the two ends of the mass do not
        float own = Mth.sin(round * (float) (seconds / 4.7 % 1.0) + x * 4.0F + at.z * 3.0F);
        at.x += m.swayX() * 0.45F * k * own;
        at.z += m.swayZ() * k * sz + breath * 2.2F * at.z;
        if (turn != null) {
            float g = 1.6F * (float) Math.pow(h / 1.3F, 0.6) / 1.3F * share;
            turn.premul(LEAN.rotationXYZ(-m.swayZ() * g * sz, 0.0F, m.swayX() * g * sx));
        }
    }

    /** The mass draws itself in and up when it shivers: {@code draw} 0 to 1. */
    static void pull(CurtainPlan.Motion m, Vector3f at, float draw) {
        draw *= m.free(at.y);
        if (draw > 0) {
            at.y += draw * m.up() * (CurtainPlan.ROOF - at.y);
            float in = draw * m.in() * Math.min(1.0F, (CurtainPlan.ROOF - at.y) / 0.6F);     // (those at the roof hold still)
            at.x *= 1.0F - in;
            at.z *= 1.0F - in * 1.6F;
        }
    }

    private static final Quaternionf LEAN = new Quaternionf();

    // ---------------------------------------------------------------- to the graphics card

    private static void send(CurtainView view, Matrix4f projection, float turn, float distance, float reach, boolean shaders, double seconds) {
        for (int i = 0; i < GROUPS; i++) {
            Group group = GROUP[i];
            if (group.count == 0) {
                continue;
            }
            Size size = Size.values()[i % SIZES];
            AntMesh mesh = MESHES.ant(size, i >= SIZES);
            Pass pass = new Pass(mesh, projection, turn, distance, shaders);
            for (int k = 0; k < group.count; k++) {
                int a = k * KEPT, w = k * 3;
                float[] at = group.at;
                Q.set(at[a + 3], at[a + 4], at[a + 5], at[a + 6]);
                pass.draw(at[a], at[a + 1], at[a + 2], Q, Float.intBitsToFloat(group.what[w]), group.what[w + 1], group.what[w + 2], at[a + 7]);
            }
            pass.end();
        }
        if (view.queen != null) {
            AntMesh mesh = MESHES.brood(CurtainMeshes.QUEEN);
            Vector3f at = view.curtain.toRoom(view.queen.position());
            // she lays most of the time (a driver ant queen lays by the hundred thousand), and rests a round between
            AntMesh.Clip rest = mesh.clips.get(CurtainMeshes.STAND), lay = mesh.clips.get(CurtainMeshes.LAY);
            double part = seconds % (rest.seconds() + 3 * lay.seconds());
            float frame = part < rest.seconds() ? rest.at(part) : lay.at(part - rest.seconds());
            Pass pass = new Pass(mesh, projection, turn, distance, shaders);
            pass.draw(at.x, at.y, at.z, Q.rotationY(Mth.PI - view.queen.yBodyRot * Mth.DEG_TO_RAD - turn), frame, mesh.facesFor(at.distance(EYE) / reach),
                    view.light(at.x, at.y + 0.2F, at.z), 1.1F);
            pass.end();
        }
        for (BroodHeap.Lot lot : BroodHeap.LOTS) {
            AntMesh mesh = MESHES.brood(lot.model());
            Pass pass = new Pass(mesh, projection, turn, distance, shaders);
            for (BroodHeap.Young y : lot.young().subList(0, Mth.ceil(lot.young().size() * view.brood))) {
                float away = V.set(y.x(), y.y(), y.z()).distance(EYE);
                pass.draw(y.x(), y.y(), y.z(), y.turn(), 0, mesh.facesFor(away / reach), view.light(y.x(), y.y(), y.z()), y.tone());
            }
            pass.end();
        }
    }

    /** One model's draws: Minecraft's own creature shader set up once, then only what differs from ant to ant. */
    private static final class Pass {
        private final AntMesh mesh;
        private final RenderType type;
        private final ShaderInstance shader;
        private final boolean whole;
        /** Her place and turn, told straight to the card. */
        private Uniform place, turn, step;

        Pass(AntMesh mesh, Matrix4f projection, float turn, float distance, boolean shaders) {
            this.mesh = mesh;
            type = RenderType.entityCutout(mesh.texture);
            type.setupRenderState();
            whole = shaders;
            shader = shaders ? RenderSystem.getShader() : antShader;
            shader.setDefaultUniforms(VertexFormat.Mode.QUADS, ROOM, projection, Minecraft.getInstance().getWindow());
            if (!shaders) {
                // the world's two lights as the room sees them
                var first = shader.LIGHT0_DIRECTION.getFloatBuffer();
                var second = shader.LIGHT1_DIRECTION.getFloatBuffer();
                shader.LIGHT0_DIRECTION.set(V.set(first.get(0), first.get(1), first.get(2)).rotateY(-turn));
                shader.LIGHT1_DIRECTION.set(V.set(second.get(0), second.get(1), second.get(2)).rotateY(-turn));
                shader.safeGetUniform("Eye").set(EYE.x, EYE.y, EYE.z);
                shader.safeGetUniform("Lamp").set(LAMP.x, LAMP.y, LAMP.z);
                place = shader.getUniform("AntPlace");
                this.turn = shader.getUniform("AntTurn");
                step = shader.getUniform("AntStep");
            }
            shader.apply();
            mesh.bind(shaders);
        }

        void draw(float x, float y, float z, Quaternionf q, float frame, int faces, int light, float shade) {
            if (whole) {                        // a shader pack works more out of the matrix than the matrix
                shader.MODEL_VIEW_MATRIX.set(ANT.set(ROOM).translate(x, y, z).rotate(q));
                shader.apply();
            } else {
                if (place != null) {
                    place.set(x, y, z, shade);
                    place.upload();
                }
                if (turn != null) {
                    turn.set(q.x, q.y, q.z, q.w);
                    turn.upload();
                }
            }
            int first = (int) frame;
            if (step != null && !whole) {
                step.set(frame - first);
                step.upload();
            }
            mesh.draw(whole ? Math.round(frame) : first, faces, light, whole ? Math.min(1.0F, shade * 1.25F) : -1.0F);
            drawnAnts++;
            drawnFaces += faces;
        }

        void end() {
            shader.clear();
            VertexBuffer.unbind();
            type.clearRenderState();
        }
    }
}
