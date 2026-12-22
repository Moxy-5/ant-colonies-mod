package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.MartialEagleChickEntity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * A martial eagle chick's model (2026-11-30): Neon's downy hatchling its first days, the brancher with its first grey
 * feathers after ({@link MartialEagleChickEntity#brancher}); each with its own coat and clips (the same names, the
 * hatchling's with its hatching too).
 */
public class MartialEagleChickModel extends GeoModel<MartialEagleChickEntity> {
    private static final ResourceLocation[] HATCHLING = files("martial_eagle_hatchling"), BRANCHER = files("martial_eagle_brancher");

    private static ResourceLocation[] files(String name) {
        return new ResourceLocation[] {
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + name + ".geo.json"),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/" + name + ".png"),
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "animations/entity/" + name + ".animation.json")};
    }

    private static ResourceLocation[] of(MartialEagleChickEntity chick) {
        return chick.brancher() ? BRANCHER : HATCHLING;
    }

    @Override
    public ResourceLocation getModelResource(MartialEagleChickEntity chick) {
        return of(chick)[0];
    }

    @Override
    public ResourceLocation getTextureResource(MartialEagleChickEntity chick) {
        return of(chick)[1];
    }

    @Override
    public ResourceLocation getAnimationResource(MartialEagleChickEntity chick) {
        return of(chick)[2];
    }
}
