package com.antcolonies.savanna.client;

import java.util.EnumMap;
import java.util.Map;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.WarthogEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The warthog's model (2026-12-03): Neon's three models on one rig, picked by its look ({@link WarthogEntity#look}: the
 * piglet's, the sow's or the boar's), each with its own coat, all playing the one clip file ({@code warthog}). Standing
 * still or lying with its head up, its neck and head turn toward what it watches ({@link WarthogEntity#attention}),
 * shared between the two (my picks: the hare's way); grazing, wallowing, drinking or on the move its clips carry its head
 * alone.
 */
public class WarthogModel extends DefaultedEntityGeoModel<WarthogEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), and its head's turn at most (degrees). */
    private static final double NEAR = 32.0, EYES_AHEAD = 11.0, HEAD_TURN = 50.0;
    private static final Map<WarthogEntity.Look, ResourceLocation> GEOS = new EnumMap<>(WarthogEntity.Look.class),
            COATS = new EnumMap<>(WarthogEntity.Look.class);

    static {
        for (WarthogEntity.Look l : WarthogEntity.Look.values()) {
            GEOS.put(l, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + l.model + ".geo.json"));
            COATS.put(l, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + l.model + ".png"));
        }
    }

    public WarthogModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "warthog"));
    }

    @Override
    public ResourceLocation getModelResource(WarthogEntity warthog) {
        return GEOS.get(warthog.look());
    }

    /** Its coat (its mud masks are found by this name: {@code <model>_mud_1} to {@code _mud_7}, one a mud step). */
    @Override
    public ResourceLocation getTextureResource(WarthogEntity warthog) {
        return COATS.get(warthog.look());
    }

    @Override
    public void setCustomAnimations(WarthogEntity warthog, long instanceId, AnimationState<WarthogEntity> state) {
        super.setCustomAnimations(warthog, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, warthog.xo, warthog.getX()), y = Mth.lerp(pt, warthog.yo, warthog.getY()), z = Mth.lerp(pt, warthog.zo, warthog.getZ());
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            return;
        }
        byte doing = warthog.doing();
        boolean looks = !warthog.isDeadOrDying() && !warthog.walking()
                && (doing == WarthogEntity.CALM || doing == WarthogEntity.MOOD_ALERT || doing == WarthogEntity.REST)
                && !(warthog.getCustomName() != null && warthog.getCustomName().getString().startsWith("film:"));
        float yaw = Mth.rotLerp(pt, warthog.yBodyRotO, warthog.yBodyRot);
        WarthogEntity.Look look = warthog.look();
        double ahead = EYES_AHEAD * look.share * WarthogEntity.MODEL_SCALE * warthog.getScale() / look.share / 16.0;
        warthog.attention.aim(warthog, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(warthog.attention.headAim) > 1.0E-3) {      // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck"), warthog.attention.headAim * 0.35);
            turnY(getAnimationProcessor().getBone("head"), warthog.attention.headAim * 0.65);
        }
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
