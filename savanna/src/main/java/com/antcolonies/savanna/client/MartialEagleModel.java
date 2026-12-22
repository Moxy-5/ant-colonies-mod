package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The martial eagle's model (2026-11-29): its clips as made ({@code tools/martial_eagle_anims.py}); perched (idle or
 * alert) or standing on the ground, its neck and head turned toward what holds its eye ({@link MartialEagleEntity#attention}),
 * shared down its neck (my picks). Flying, feeding or preening, its clips carry its head alone.
 */
public class MartialEagleModel extends DefaultedEntityGeoModel<MartialEagleEntity> {
    /** Looking about only within this many blocks of the camera, how far forward of its middle its eyes are (model px), and its head's turn at most (degrees). */
    private static final double NEAR = 48.0, EYES_AHEAD = 6.0, HEAD_TURN = 75.0;

    /** The pale young eagle's coat (Neon's, 2026-11-30 evening) on the same model, so every clip fits it. */
    private static final ResourceLocation YOUNG_COAT =
            ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/martial_eagle_juvenile.png");

    public MartialEagleModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "martial_eagle"));
    }

    @Override
    public ResourceLocation getTextureResource(MartialEagleEntity eagle) {
        return eagle.young() ? YOUNG_COAT : super.getTextureResource(eagle);
    }

    @Override
    public void setCustomAnimations(MartialEagleEntity eagle, long instanceId, AnimationState<MartialEagleEntity> state) {
        super.setCustomAnimations(eagle, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, eagle.xo, eagle.getX()), y = Mth.lerp(pt, eagle.yo, eagle.getY()), z = Mth.lerp(pt, eagle.zo, eagle.getZ());
        if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            return;
        }
        byte doing = eagle.doing();
        boolean looks = !eagle.isDeadOrDying() && !eagle.duet().on()
                && (doing == MartialEagleEntity.PERCH || doing == MartialEagleEntity.PERCH_ALERT || doing == MartialEagleEntity.STAND)
                && !(eagle.getCustomName() != null && eagle.getCustomName().getString().startsWith("film:"));
        float yaw = Mth.rotLerp(pt, eagle.yBodyRotO, eagle.yBodyRot);
        double ahead = EYES_AHEAD * MartialEagleEntity.MODEL_SCALE * eagle.getScale() / 16.0;
        eagle.attention.aim(eagle, pt, x - Mth.sin(yaw * Mth.DEG_TO_RAD) * ahead, z + Mth.cos(yaw * Mth.DEG_TO_RAD) * ahead, yaw,
                looks ? HEAD_TURN : 0.0);
        if (Math.abs(eagle.attention.headAim) > 1.0E-3) {     // eased out, never dropped
            turnY(getAnimationProcessor().getBone("neck_1"), eagle.attention.headAim * 0.2);
            turnY(getAnimationProcessor().getBone("neck_2"), eagle.attention.headAim * 0.3);
            turnY(getAnimationProcessor().getBone("head"), eagle.attention.headAim * 0.5);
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
