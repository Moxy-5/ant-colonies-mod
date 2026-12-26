package com.antcolonies.savanna.client.curtain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL32C;

import com.antcolonies.client.BoneMesh;
import com.antcolonies.savanna.SavannaMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.math.MathValue;

/**
 * One insect model in a number of ready poses, kept on the graphics card: every pose is the whole model worked out once
 * ({@link BoneMesh#faces}, the faces that can be seen), so an ant is drawn by naming a pose and her place, whatever number
 * of boxes she has. Where the bees' and carpets' passes write every corner every frame (60 millionths of a millisecond a
 * face), this writes nothing but one matrix an ant.
 *
 * <p>All poses hold the same faces in the same order, the broadest first, so a far ant is drawn up to the first face too
 * thin to see ({@link #facesFor}). Light and tint are not in the picture: they are set for each ant ({@link #draw}).
 */
final class AntMesh implements AutoCloseable {
    /** Poses a second kept of an ant's own clip (the card works out what lies between two). */
    private static final float RATE = 12.0F;
    private static final int MOST = 40;
    /** Where the shader looks for the next frame's corners and normals. */
    private static final int NEXT = 6, NEXT_NORMAL = 7;
    /** The places of the corners' colour and light among the format's parts (Position, Color, UV0, UV1, UV2, Normal). */
    private static final int COLOR = 1, WHITE = 3, LIGHT = 4;

    /** A pose: its first frame, how many, and the seconds they last. */
    record Clip(int first, int count, float seconds, boolean loop) {
        /** The frame at {@code t} seconds, and how far on to the next one. (After a loop's last lies its first again.) */
        float at(double t) {
            if (count == 1) {
                return first;
            }
            double round = t / seconds;
            // (rounding must not reach the frame after the last: it has no next one)
            return loop ? Math.min(first + (float) ((round - Math.floor(round)) * count), Math.nextDown((float) (first + count)))
                    : first + (float) (Math.clamp(round, 0.0, 1.0) * (count - 1));
        }
    }

    final ResourceLocation texture;
    final Map<String, Clip> clips = new HashMap<>();
    /** Faces a pose, and how broad each is (blocks), the broadest first. */
    final int faces;
    private final float[] broad;
    private final VertexBuffer buffer;

    /** The bones' turns and shifts of one frame, as GeckoLib holds them: radians (x and y the other way round), pixels. */
    interface Posing {
        float[] of(String bone);
    }

    /** A pose's frames as they lie on the card. */
    record Frames(List<Posing> list, float seconds, boolean loop) {
    }

    /** A bone's face. {@code round}: for each corner the way a round body in the box's place would look there, and how much it shines. */
    private record Face(int bone, float[] f, float broad, int[] round) {
    }

    static ResourceLocation geo(String model) {
        return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + model + ".geo.json");
    }

    /** @param scale blocks a model pixel is drawn at */
    AntMesh(BakedGeoModel model, String texture, float scale, Map<String, Frames> poses, boolean shaderPack) {
        this.texture = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + texture + ".png");
        List<GeoBone> bones = new ArrayList<>();
        List<Integer> parents = new ArrayList<>();
        for (GeoBone top : model.topLevelBones()) {
            gather(top, -1, bones, parents);
        }
        float grow = scale * 16.0F;
        List<Face> all = new ArrayList<>();
        for (int b = 0; b < bones.size(); b++) {
            List<float[]> own = BoneMesh.faces(bones.get(b));
            Rounding rounding = new Rounding(bones.get(b).getName(), own);
            for (float[] f : own) {
                float broad = grow * Math.min(edge(f, 0, 1), edge(f, 1, 2));
                all.add(new Face(b, f, broad, rounding.of(f)));
                if (((int) f[3] & BoneMesh.WHOLE) == 0) {
                    all.add(new Face(b, turned(f), broad, rounding.of(turned(f))));  // a card is seen from both sides
                }
            }
        }
        all.sort(Comparator.comparingDouble(Face::broad).reversed());
        faces = all.size();
        broad = new float[faces];
        for (int i = 0; i < faces; i++) {
            broad[i] = all.get(i).broad;
        }
        int frames = 0;
        for (Map.Entry<String, Frames> e : poses.entrySet()) {
            int count = e.getValue().list().size();
            clips.put(e.getKey(), new Clip(frames, count, e.getValue().seconds(), e.getValue().loop()));
            frames += count + 1;
        }
        buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        int corners = Math.max(1, frames * faces * 4);
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(corners * (DefaultVertexFormat.NEW_ENTITY.getVertexSize() + 20))) {
            BufferBuilder out = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            Matrix4f[] place = new Matrix4f[bones.size()];
            Matrix3f[] turn = new Matrix3f[bones.size()];
            Vector3f v = new Vector3f(), n = new Vector3f();
            for (Frames clip : poses.values()) {
                List<Posing> list = new ArrayList<>(clip.list());
                list.add(list.get(clip.loop() ? 0 : list.size() - 1));
                for (Posing posing : list) {
                    for (int b = 0; b < place.length; b++) {
                        place[b] = parents.get(b) < 0 ? new Matrix4f().scale(grow) : new Matrix4f(place[parents.get(b)]);
                        pose(place[b], bones.get(b), posing.of(bones.get(b).getName()));
                        turn[b] = place[b].normal(new Matrix3f());
                    }
                    for (Face face : all) {
                        write(out, face, place[face.bone], turn[face.bone], v, n);
                    }
                }
            }
            MeshData mesh = out.build();
            if (mesh != null) {
                buffer.bind();
                VertexFormat format = mesh.drawState().format();
                buffer.upload(mesh);
                if (!shaderPack) {
                    // the same corners once more, one frame on (the buffer just filled is still the bound one)
                    int stride = format.getVertexSize(), frame = faces * 4 * stride;
                    GL20C.glEnableVertexAttribArray(NEXT);
                    GL20C.glVertexAttribPointer(NEXT, 3, GL11C.GL_FLOAT, false, stride, (long) frame + format.getOffset(VertexFormatElement.POSITION));
                    GL20C.glEnableVertexAttribArray(NEXT_NORMAL);
                    GL20C.glVertexAttribPointer(NEXT_NORMAL, 3, GL11C.GL_BYTE, true, stride, (long) frame + format.getOffset(VertexFormatElement.NORMAL));
                }
                VertexBuffer.unbind();
            }
        }
    }

    private static void gather(GeoBone bone, int parent, List<GeoBone> bones, List<Integer> parents) {
        int own = bones.size();
        bones.add(bone);
        parents.add(parent);
        for (GeoBone child : bone.getChildBones()) {
            gather(child, own, bones, parents);
        }
    }

    /**
     * The round body behind a bone's boxes, for the shine (the look session's sums, {@code docs/plans/driver-ants-game/curtain.md}): a
     * corner looks away from the part's middle line. Legs and feelers keep their faces' own way and shine less.
     */
    private static final class Rounding {
        private final float[] middle = new float[3], half = new float[3];
        private final boolean thin, head;
        private final int shine;

        Rounding(String bone, List<float[]> faces) {
            thin = bone.contains("leg") || bone.contains("antenna");
            head = bone.contains("head");
            shine = bone.contains("leg") ? 66 : bone.contains("thorax") || bone.contains("petiole") ? 153 : bone.contains("head") ? 158
                    : bone.contains("mandible") ? 204 : 255;
            for (int i = 0; i < 3; i++) {
                float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
                for (float[] f : faces) {
                    for (int c = 0; c < 4; c++) {
                        lo = Math.min(lo, f[4 + c * 5 + i]);
                        hi = Math.max(hi, f[4 + c * 5 + i]);
                    }
                }
                middle[i] = (lo + hi) / 2.0F;
                half[i] = hi - lo > 1.0E-4F ? (hi - lo) / 2.0F * 16.0F : 1.0F;
            }
        }

        /** Each corner's way, a signed byte an axis, and the shine on top. */
        int[] of(float[] f) {
            int[] out = new int[4];
            Vector3f v = new Vector3f();
            for (int c = 0; c < 4; c++) {
                v.set(f[0], f[1], f[2]);
                if (!thin) {
                    float x = (f[4 + c * 5] - middle[0]) * 16.0F / half[0], y = (f[5 + c * 5] - middle[1]) * 16.0F / half[1],
                            z = (f[6 + c * 5] - middle[2]) * 16.0F / half[2];
                    v.set((x * 1.2F + f[0] * 0.35F) / half[0], (y * 1.2F + f[1] * 0.35F) / half[1], (z * z * z * 1.6F + f[2] * 0.3F) / half[2] * (head ? 0.5F : 1.0F));
                }
                if (v.lengthSquared() < 1.0E-8F) {
                    v.set(0, 1, 0);
                }
                v.normalize(127.0F);
                out[c] = shine << 24 | (Math.round(v.x) & 0xFF) << 16 | (Math.round(v.y) & 0xFF) << 8 | Math.round(v.z) & 0xFF;
            }
            return out;
        }
    }

    /** A corner's round way turned with its bone, as a colour: half grey is none; the shine is the alpha. */
    private static int packed(int round, Matrix3f turn, Vector3f v) {
        turn.transform(v.set((byte) (round >> 16), (byte) (round >> 8), (byte) round)).normalize();
        return round & 0xFF000000 | Math.round(v.x * 127 + 128) << 16 | Math.round(v.y * 127 + 128) << 8 | Math.round(v.z * 127 + 128);
    }

    private static float edge(float[] f, int a, int b) {
        float x = f[4 + a * 5] - f[4 + b * 5], y = f[5 + a * 5] - f[5 + b * 5], z = f[6 + a * 5] - f[6 + b * 5];
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    /** The same face seen from its other side. */
    private static float[] turned(float[] f) {
        float[] t = f.clone();
        for (int c = 0; c < 4; c++) {
            System.arraycopy(f, 4 + (3 - c) * 5, t, 4 + c * 5, 5);
        }
        return t;
    }

    /** GeckoLib's own steps ({@code RenderUtil.prepMatrixForBone}) with the model's saved rest and the pose added to it. */
    private static void pose(Matrix4f m, GeoBone bone, float[] p) {
        BoneSnapshot rest = bone.getInitialSnapshot();
        float rx = rest != null ? rest.getRotX() : bone.getRotX(), ry = rest != null ? rest.getRotY() : bone.getRotY(),
                rz = rest != null ? rest.getRotZ() : bone.getRotZ();
        if (p != null) {
            rx += p[0];
            ry += p[1];
            rz += p[2];
            m.translate(-p[3] / 16.0F, p[4] / 16.0F, p[5] / 16.0F);
        }
        float x = bone.getPivotX() / 16.0F, y = bone.getPivotY() / 16.0F, z = bone.getPivotZ() / 16.0F;
        m.translate(x, y, z).rotateZ(rz).rotateY(ry).rotateX(rx).translate(-x, -y, -z);
    }

    private static void write(BufferBuilder out, Face face, Matrix4f place, Matrix3f turn, Vector3f v, Vector3f n) {
        float[] f = face.f;
        turn.transform(n.set(f[0], f[1], f[2])).normalize();
        // the corners must go round the way the graphics card takes for a front, seen from where the face looks
        float[] corner = new float[12];
        for (int c = 0; c < 4; c++) {
            place.transformPosition(v.set(f[4 + c * 5], f[5 + c * 5], f[6 + c * 5]));
            corner[c * 3] = v.x;
            corner[c * 3 + 1] = v.y;
            corner[c * 3 + 2] = v.z;
        }
        boolean back = false;
        if (((int) f[3] & BoneMesh.WHOLE) != 0) {
            float ax = corner[3] - corner[0], ay = corner[4] - corner[1], az = corner[5] - corner[2];
            float bx = corner[6] - corner[0], by = corner[7] - corner[1], bz = corner[8] - corner[2];
            float looks = (ay * bz - az * by) * n.x + (az * bx - ax * bz) * n.y + (ax * by - ay * bx) * n.z;
            back = looks < 0 != (((int) f[3] & BoneMesh.INWARD) != 0);
        }
        for (int i = 0; i < 4; i++) {
            int c = back ? 3 - i : i;
            out.addVertex(corner[c * 3], corner[c * 3 + 1], corner[c * 3 + 2], packed(face.round[c], turn, v), f[7 + c * 5], f[8 + c * 5],
                    OverlayTexture.NO_OVERLAY, 0xF000F0, n.x, n.y, n.z);
        }
    }

    // ---------------------------------------------------------------- the poses

    /** A pose of the curtain's file, its frames as they are. */
    static Frames of(com.antcolonies.savanna.curtain.CurtainPlan.Pose pose) {
        List<Posing> out = new ArrayList<>();
        for (Map<String, float[]> given : pose.frames()) {
            Map<String, float[]> frame = new HashMap<>();
            given.forEach((bone, v) -> {
                float[] m = v.clone();
                m[0] = -m[0] * (float) Math.PI / 180.0F;
                m[1] = -m[1] * (float) Math.PI / 180.0F;
                m[2] = m[2] * (float) Math.PI / 180.0F;
                frame.put(bone, m);
            });
            out.add(frame::get);
        }
        return new Frames(out, pose.seconds(), pose.loop());
    }

    /** In {@code count} steps from the frame of {@code a} at {@code part} of its round to the first of {@code b}; a second long. */
    static Frames between(com.antcolonies.savanna.curtain.CurtainPlan.Pose a, float part, com.antcolonies.savanna.curtain.CurtainPlan.Pose b, int count) {
        List<Posing> from = of(a).list(), to = of(b).list(), out = new ArrayList<>();
        Posing first = from.get(Math.min(from.size() - 1, Math.round(part * from.size()))), last = to.get(0);
        for (int i = 0; i < count; i++) {
            float u = i / (count - 1.0F);
            out.add(bone -> {
                float[] p = first.of(bone), q = last.of(bone);
                if (p == null && q == null) {
                    return null;
                }
                float[] m = new float[6];
                for (int k = 0; k < 6; k++) {
                    m[k] = (p == null ? 0 : p[k]) * (1 - u) + (q == null ? 0 : q[k]) * u;
                }
                return m;
            });
        }
        return new Frames(out, 1.0F, false);
    }

    /** One of the ant's own clips, {@link #RATE} steps a second. */
    static Frames of(Animation clip) {
        return of(clip, Math.clamp(Math.round(clip.length() / 20.0 * RATE), 2, MOST));
    }

    /** One of the ant's own clips in {@code count} even steps. */
    static Frames of(Animation clip, int count) {
        List<Posing> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double tick = clip.length() * i / count;
            Map<String, float[]> pose = new HashMap<>();
            for (BoneAnimation bone : clip.boneAnimations()) {
                KeyframeStack<Keyframe<MathValue>> r = bone.rotationKeyFrames(), p = bone.positionKeyFrames();
                pose.put(bone.boneName(), new float[] {at(r.xKeyframes(), tick), at(r.yKeyframes(), tick), at(r.zKeyframes(), tick),
                        at(p.xKeyframes(), tick), at(p.yKeyframes(), tick), at(p.zKeyframes(), tick)});
            }
            out.add(pose::get);
        }
        return new Frames(out, (float) Math.max(0.05, clip.length() / 20.0), true);
    }

    private static float at(List<Keyframe<MathValue>> keys, double tick) {
        double from = 0;
        for (Keyframe<MathValue> key : keys) {
            if (tick <= from + key.length()) {
                double t = key.length() <= 0 ? 1 : (tick - from) / key.length();
                return (float) (key.startValue().get() + (key.endValue().get() - key.startValue().get()) * t);
            }
            from += key.length();
        }
        return keys.isEmpty() ? 0.0F : (float) keys.get(keys.size() - 1).endValue().get();
    }

    // ---------------------------------------------------------------- drawing

    /** How many faces to draw when one {@code thinnest} blocks broad is as thin as can be seen; the body always. */
    int facesFor(float thinnest) {
        int lo = Math.min(faces, 12), hi = faces;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (broad[mid] >= thinnest) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** Makes this the model the next {@link #draw}s are of; the shader and its picture are set already. {@code tinted}: by one colour an ant. */
    void bind(boolean tinted) {
        buffer.bind();
        if (tinted) {
            GL20C.glDisableVertexAttribArray(COLOR);
            GL20C.glDisableVertexAttribArray(WHITE);
        } else {
            GL20C.glEnableVertexAttribArray(COLOR);
        }
        GL20C.glDisableVertexAttribArray(LIGHT);
    }

    /** One ant: the matrix is the shader's already. {@code light} packed as Minecraft does; {@code tint} 1 as painted, under 0 none given. */
    void draw(int frame, int count, int light, float tint) {
        if (tint >= 0.0F) {
            GL20C.glVertexAttrib4f(COLOR, tint, tint, tint, 1.0F);
            // no shine of our own here: a tenth of the game's white (its creatures' flash) keeps black ants from being holes in the picture
            org.lwjgl.opengl.GL30C.glVertexAttribI2i(WHITE, Math.round(2.0F * tint), 10);
        }
        org.lwjgl.opengl.GL30C.glVertexAttribI2i(LIGHT, light & 0xFFFF, light >>> 16);
        GL32C.glDrawElementsBaseVertex(GL11C.GL_TRIANGLES, count * 6, RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).type().asGLType, 0L,
                frame * faces * 4);
    }

    @Override
    public void close() {
        buffer.close();
    }
}
