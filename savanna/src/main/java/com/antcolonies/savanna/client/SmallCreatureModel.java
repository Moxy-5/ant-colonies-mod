package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.PicassoShieldBugEntity;
import com.antcolonies.savanna.animal.SmallCreature;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The model of a small creature (2026-12-03: the King Baboon spider and the three prey insects, Neon's models and clips):
 * its own geo, clips and coat by its model's name; the Picasso shield bug's coat is the one it wears
 * ({@link PicassoShieldBugEntity#COATS}). On a block move it is drawn on the move's path, not its box
 * ({@link com.antcolonies.entity.body.MoveRider#drawnShift}); the step clip carries all of its body.
 */
public class SmallCreatureModel<T extends SmallCreature> extends DefaultedEntityGeoModel<T> {
    /** Its block moves are drawn on their path only within this many blocks of the camera. */
    private static final double NEAR = 32.0;
    private final ResourceLocation[] coats;

    public SmallCreatureModel(String model) {
        this(model, new String[] {""});
    }

    public SmallCreatureModel(String model, String[] coats) {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, model));
        this.coats = new ResourceLocation[coats.length];
        for (int c = 0; c < coats.length; c++) {
            this.coats[c] = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + model + coats[c] + ".png");
        }
    }

    @Override
    public ResourceLocation getTextureResource(T creature) {
        int coat = creature instanceof PicassoShieldBugEntity bug ? bug.coat() : 0;
        return coats[Mth.clamp(coat, 0, coats.length - 1)];
    }

    @Override
    public void setCustomAnimations(T creature, long instanceId, AnimationState<T> state) {
        super.setCustomAnimations(creature, instanceId, state);
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, creature.xo, creature.getX()), y = Mth.lerp(pt, creature.yo, creature.getY());
        double z = Mth.lerp(pt, creature.zo, creature.getZ());
        boolean onMove = creature.rider().play() != null;
        if (!onMove && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            creature.rider().notDrawn();
            return;
        }
        float yaw = Mth.rotLerp(pt, creature.yBodyRotO, creature.yBodyRot);
        StandTilt.nudge(getAnimationProcessor().getBone("root"), creature.rider().drawnShift(x, y, z, yaw, pt));
    }
}
