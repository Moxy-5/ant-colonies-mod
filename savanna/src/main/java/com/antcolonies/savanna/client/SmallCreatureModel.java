package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.SmallCreature;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The model of a small creature (2026-12-03: the King Baboon spider and the three prey insects, Neon's models and clips):
 * its own geo, clips and coat by its model's name; its geo and coat are the ones it wears ({@link SmallCreature#look},
 * {@link SmallCreature#coat}: the Picasso shield bug's eight coats, the rhinoceros beetle's hornless female and her two
 * coats, 2026-12-08), its clips always its kind's. On a block move it is drawn on the move's path, not its box
 * ({@link com.antcolonies.entity.body.MoveRider#drawnShift}); the step clip carries all of its body. Dug in, it is drawn
 * sunk into the ground ({@link SmallCreature#drawnSink}).
 */
public class SmallCreatureModel<T extends SmallCreature> extends DefaultedEntityGeoModel<T> {
    /** Its block moves are drawn on their path only within this many blocks of the camera. */
    private static final double NEAR = 32.0;
    private final String model;
    /** Its coats' last names (after its look's name: "" the first). */
    private final String[] coats;
    /** Each look's geo and each look and coat's texture, made once. */
    private final java.util.Map<String, ResourceLocation> geos = new java.util.HashMap<>(), textures = new java.util.HashMap<>();

    public SmallCreatureModel(String model) {
        this(model, new String[] {""});
    }

    public SmallCreatureModel(String model, String[] coats) {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, model));
        this.model = model;
        this.coats = coats.clone();
    }

    @Override
    public ResourceLocation getModelResource(T creature) {
        String look = creature.look();
        return look.equals(model) ? super.getModelResource(creature)
                : geos.computeIfAbsent(look, l -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + l + ".geo.json"));
    }

    @Override
    public ResourceLocation getTextureResource(T creature) {
        String name = creature.coatLook() + coats[Mth.clamp(creature.coat(), 0, coats.length - 1)];
        return textures.computeIfAbsent(name, n -> ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + n + ".png"));
    }

    /** A leg in a driver ant's jaws is drawn to those jaws, whatever else moves it ({@link HeldLegs}). */
    @Override
    public void setCustomAnimations(T creature, long instanceId, AnimationState<T> state) {
        super.setCustomAnimations(creature, instanceId, state);
        placeRoot(creature, state);
        HeldLegs.draw(creature, name -> getAnimationProcessor().getBone(name), state.getPartialTick());
    }

    private void placeRoot(T creature, AnimationState<T> state) {
        float pt = state.getPartialTick();
        double x = Mth.lerp(pt, creature.xo, creature.getX()), y = Mth.lerp(pt, creature.yo, creature.getY());
        double z = Mth.lerp(pt, creature.zo, creature.getZ());
        Vec3 pin = creature.pinnedRoot();
        if (pin != null) {
            pinned(creature, pin, x, y, z, pt);
            return;
        }
        GeoBone root = getAnimationProcessor().getBone("root");
        if (root != null && creature.rootStill()) {
            // (a clip of its own that moved its root, eased out of after it was pinned, must not draw it off its box)
            root.setPosX(0.0F);
            root.setPosY(0.0F);
            root.setPosZ(0.0F);
            root.setRotY(0.0F);
        }
        double sink = creature.drawnSink(pt);
        if (sink > 0.0) {
            // dug in: its root drawn that far down (blocks to model px at its drawn scale and size)
            double scale = creature.modelScale() * Math.max(0.05, creature.getScale());
            StandTilt.nudge(root, new Vector3d(0.0, -sink / scale * 16.0, 0.0));
        }
        boolean onMove = creature.rider().play() != null;
        if (!onMove && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > NEAR * NEAR) {
            creature.rider().notDrawn();
            return;
        }
        float yaw = Mth.rotLerp(pt, creature.yBodyRotO, creature.yBodyRot);
        StandTilt.nudge(getAnimationProcessor().getBone("root"), creature.rider().drawnShift(x, y, z, yaw, pt));
    }

    /**
     * Drawn with its root at a place of its kind's choosing (the spider in its burrow): its root where its clip's own
     * place note has it ({@link SmallCreature#drawnRoot}), its clip's path at the world's size (its root's place divided
     * by its size), then the whole moved from where its box stands to that place, turned as its renderer turns it
     * ({@link SmallCreature#pinnedYaw}).
     */
    private void pinned(T creature, Vec3 pin, double x, double y, double z, float pt) {
        GeoBone root = getAnimationProcessor().getBone("root");
        if (root == null) {
            return;
        }
        creature.rider().notDrawn();
        float[] own = creature.drawnRoot(pt);
        if (own != null) {
            // (GeckoLib reads a clip's x and y turns negated: its root's own turn as GeckoLib would draw it)
            root.setPosX(own[0]);
            root.setPosY(own[1]);
            root.setPosZ(own[2]);
            root.setRotX(0.0F);
            root.setRotY((float) -Math.toRadians(own[3]));
            root.setRotZ(0.0F);
        }
        double size = Math.max(0.05, creature.getScale()), scale = creature.modelScale() * size;
        root.setPosX((float) (root.getPosX() / size));
        root.setPosY((float) (root.getPosY() / size));
        root.setPosZ((float) (root.getPosZ() / size));
        Vector3d m = new Vector3d(pin.x - x, pin.y - y, pin.z - z).rotateY(-Math.toRadians(180.0 - creature.pinnedYaw())).div(scale);
        StandTilt.nudge(root, new Vector3d(-m.x * 16.0, m.y * 16.0, m.z * 16.0));
    }
}
