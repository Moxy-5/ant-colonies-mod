package com.antcolonies.savanna.client;

import com.antcolonies.client.BoneMesh;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.hunt.PreyBug;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One part of a cut up bug by itself, in an ant's jaws or on the ground where she laid it: where her jaws have it is its middle, and it
 * points away from her. A leg is straight, its foot in her jaws, as she pulled it off; anything else is taken from before the bug, so its cut side
 * points ahead. Its faces are made ready once, on no bone that is drawn with, so a crowd's loads cost little and never show on another body.
 */
final class PartLook {
    /** A leg is held up a little (degrees); on the ground it lies flat. My pick. */
    private static final float LEG_UP = 8.0F;

    /** Its faces ({@link BoneMesh#FACE} numbers each, blocks at the model's size) and how far its lowest point is under her jaws. */
    record Mesh(float[] faces, float lowest) {
    }

    private static final Map<String, Mesh> MESHES = new HashMap<>();
    private static final Map<String, ResourceLocation> FILES = new HashMap<>();
    /** The model a mesh was made from: another after a reload of the resources. */
    private static final Map<String, BakedGeoModel> FROM = new HashMap<>();

    private PartLook() {
    }

    static ResourceLocation file(String path) {
        return FILES.computeIfAbsent(path, p -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, p));
    }

    static ResourceLocation model(String look) {
        return file("geo/entity/remains_" + look + ".geo.json");
    }

    static ResourceLocation coat(PreyBug bug, int coat) {
        return file("textures/entity/remains_" + bug.look + bug.coats[Math.floorMod(coat, bug.coats.length)] + ".png");
    }

    /** Draws it at the pose's place (its scale 1: blocks), pointing toward -z. {@code lies}: on the ground there. */
    static void draw(PoseStack pose, MultiBufferSource buffers, String look, PreyBug bug, int coat, float size, PreyBug.Part part, boolean lies, int light) {
        Mesh mesh = mesh(look, bug, part);
        if (mesh == null) {
            return;
        }
        pose.pushPose();
        float scale = bug.modelScale * size;
        pose.scale(scale, scale, scale);
        if (lies) {
            pose.translate(0.0F, -mesh.lowest + 0.005F, 0.0F);
        } else if (part.leg() >= 0) {
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(LEG_UP));
        }
        VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(coat(bug, coat)));
        PoseStack.Pose at = pose.last();
        float[] f = mesh.faces;
        for (int i = 0; i < f.length; i += BoneMesh.FACE) {
            for (int v = i + 4; v < i + BoneMesh.FACE; v += 5) {
                to.addVertex(at, f[v], f[v + 1], f[v + 2]).setColor(-1).setUv(f[v + 3], f[v + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(at, f[i], f[i + 1], f[i + 2]);
            }
        }
        pose.popPose();
    }

    @Nullable
    private static Mesh mesh(String look, PreyBug bug, PreyBug.Part part) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(model(look));
        if (model == null) {
            return null;
        }
        if (FROM.put(look, model) != model) {
            MESHES.keySet().removeIf(key -> key.startsWith(look + "/"));
        }
        return MESHES.computeIfAbsent(look + "/" + part.id(), key -> made(model, bug, part));
    }

    static Mesh made(BakedGeoModel model, PreyBug bug, PreyBug.Part part) {
        List<float[]> faces = new ArrayList<>();
        Matrix4f to = new Matrix4f();
        if (part.leg() >= 0) {
            PreyBug.Leg leg = bug.legs.get(part.leg());
            GeoBone thigh = model.getBone(leg.bones() + "_femur").orElse(null), foot = model.getBone(leg.bones() + "_tarsus").orElse(null);
            if (thigh != null && foot != null) {
                // (with no turn in it a leg of these models lies straight out to its side)
                float side = Math.signum(foot.getPivotX() - thigh.getPivotX());
                to.rotateY((float) (-Math.PI / 2.0) * side).translate(-(foot.getPivotX() + side * (float) leg.foot()) / 16.0F, -foot.getPivotY() / 16.0F, -foot.getPivotZ() / 16.0F);
                GeoBone hip = model.getBone(part.id()).orElse(thigh);
                straight(hip, to, faces);
            }
        } else {
            to.rotateY(Math.abs(part.from()) > 90.0 ? 0.0F : (float) Math.PI).translate((float) part.grip().x / 16.0F, (float) -part.grip().y / 16.0F, (float) -part.grip().z / 16.0F);
            for (String name : part.bones()) {
                model.getBone(name).ifPresent(bone -> add(bone, placed(bone.getParent(), to), faces));
            }
        }
        float[] all = new float[faces.size() * BoneMesh.FACE];
        float lowest = Float.MAX_VALUE;
        for (int i = 0; i < faces.size(); i++) {
            float[] face = faces.get(i);
            System.arraycopy(face, 0, all, i * BoneMesh.FACE, BoneMesh.FACE);
            for (int v = 5; v < BoneMesh.FACE; v += 5) {
                lowest = Math.min(lowest, face[v]);
            }
        }
        return new Mesh(all, faces.isEmpty() ? 0.0F : lowest);
    }

    private static Matrix4f placed(@Nullable GeoBone bone, Matrix4f to) {
        return bone == null ? new Matrix4f(to) : turned(bone, placed(bone.getParent(), to));
    }

    private static Matrix4f turned(GeoBone bone, Matrix4f at) {
        float x = bone.getPivotX() / 16.0F, y = bone.getPivotY() / 16.0F, z = bone.getPivotZ() / 16.0F;
        return new Matrix4f(at).translate(x, y, z).rotateZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX()).translate(-x, -y, -z);
    }

    private static void add(GeoBone bone, Matrix4f parent, List<float[]> out) {
        Matrix4f at = turned(bone, parent);
        put(bone, at, out);
        bone.getChildBones().forEach(child -> add(child, at, out));
    }

    /** The same with no turn in any joint. */
    private static void straight(GeoBone bone, Matrix4f at, List<float[]> out) {
        put(bone, at, out);
        bone.getChildBones().forEach(child -> straight(child, at, out));
    }

    private static void put(GeoBone bone, Matrix4f at, List<float[]> out) {
        Vector3f p = new Vector3f();
        for (float[] face : BoneMesh.faces(bone)) {
            float[] own = face.clone();
            at.transformDirection(p.set(face[0], face[1], face[2])).normalize();
            own[0] = p.x;
            own[1] = p.y;
            own[2] = p.z;
            for (int v = 4; v < BoneMesh.FACE; v += 5) {
                at.transformPosition(p.set(face[v], face[v + 1], face[v + 2]));
                own[v] = p.x;
                own[v + 1] = p.y;
                own[v + 2] = p.z;
            }
            out.add(own);
        }
    }
}
