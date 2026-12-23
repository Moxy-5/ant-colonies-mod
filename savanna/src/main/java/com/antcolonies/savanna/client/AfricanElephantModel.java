package com.antcolonies.savanna.client;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.AfricanElephantEntity;
import com.antcolonies.savanna.client.trunk.TrunkPlay;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The African elephant's model (2026-12-21): Neon's bull, cow and old tusker on one suite of clips, the calf on its own.
 * Standing calm or lying, its head turns a little toward what catches its eye ({@link AfricanElephantEntity#attention}); in
 * every other clip and on the move its clips carry its head alone. On a block move it is drawn on the move's path.
 * Drinking and showering, its trunk is laid live over its clip ({@link TrunkPlay}).
 */
public class AfricanElephantModel extends DefaultedEntityGeoModel<AfricanElephantEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (blocks), and its head's turn at most (degrees). */
    private static final double NEAR = 48.0, EYES_AHEAD = 2.8, HEAD_TURN = 32.0;

    private record Files(ResourceLocation geo, ResourceLocation coat, ResourceLocation clips) {
    }

    /** Each elephant's living trunk (gone with the elephant). */
    private final Map<AfricanElephantEntity, TrunkPlay> trunks = new WeakHashMap<>();
    private static final Map<AfricanElephantEntity.Look, Files> FILES = new EnumMap<>(AfricanElephantEntity.Look.class);

    static {
        for (AfricanElephantEntity.Look l : AfricanElephantEntity.Look.values()) {
            FILES.put(l, new Files(file("geo/entity/" + l.model + ".geo.json"), file("textures/entity/" + l.model + ".png"),
                    file("animations/entity/" + l.suite() + ".animation.json")));
        }
    }

    public AfricanElephantModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "african_elephant"));
    }

    private static ResourceLocation file(String path) {
        return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, path);
    }

    @Override
    public ResourceLocation getModelResource(AfricanElephantEntity elephant) {
        return FILES.get(elephant.look()).geo;
    }

    @Override
    public ResourceLocation getTextureResource(AfricanElephantEntity elephant) {
        return FILES.get(elephant.look()).coat;
    }

    @Override
    public ResourceLocation getAnimationResource(AfricanElephantEntity elephant) {
        return FILES.get(elephant.look()).clips;
    }

    @Override
    public void setCustomAnimations(AfricanElephantEntity elephant, long instanceId, AnimationState<AfricanElephantEntity> state) {
        super.setCustomAnimations(elephant, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, elephant.xo, elephant.getX()), y = Mth.lerp(pt, elephant.yo, elephant.getY()), z = Mth.lerp(pt, elephant.zo, elephant.getZ());
        boolean onMove = elephant.rider().play() != null;
        if (!onMove && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            elephant.rider().notDrawn();
            return;
        }
        float yaw = Mth.rotLerp(pt, elephant.yBodyRotO, elephant.yBodyRot);
        StandTilt.nudge(getAnimationProcessor().getBone("root"), elephant.rider().drawnShift(x, y, z, yaw, pt));
        byte doing = elephant.doing();
        boolean looks = !elephant.isDeadOrDying() && !elephant.walking() && !onMove
                && (doing == AfricanElephantEntity.CALM || doing == AfricanElephantEntity.REST);
        double ahead = EYES_AHEAD * elephant.getScale();
        elephant.attention.aim(elephant, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(elephant.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck"), elephant.attention.headAim * 0.4);
            turnY(getAnimationProcessor().getBone("head"), elephant.attention.headAim * 0.6);
        }
        String trunk = elephant.isDeadOrDying() || onMove || elephant.isCalf() ? null
                : doing == AfricanElephantEntity.DRINK ? "drink" : doing == AfricanElephantEntity.SHOWER ? "shower" : null;
        trunks.computeIfAbsent(elephant, e -> new TrunkPlay()).frame(elephant, trunk, pt, new Vec3(x, y, z), yaw, getAnimationProcessor()::getBone);
    }

    /** Turns a bone this many degrees more about its up axis (toward its right for positive), leaving the marks. */
    private static void turnY(GeoBone bone, double degrees) {
        if (bone == null) {
            return;
        }
        boolean marked = bone.hasRotationChanged() || bone.hasPositionChanged() || bone.hasScaleChanged();
        bone.setRotY(bone.getRotY() - (float) Math.toRadians(degrees));
        if (!marked) {
            bone.resetStateChanges();
        }
    }
}
