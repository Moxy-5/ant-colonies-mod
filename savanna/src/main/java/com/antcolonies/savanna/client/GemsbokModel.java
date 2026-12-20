package com.antcolonies.savanna.client;

import java.util.EnumMap;
import java.util.Map;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.GemsbokEntity;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Gemsbok's model: three sculpted variants (Bull, Cow, Calf) on a shared 31-bone rig, all using
 * {@code animations/entity/gemsbok.animation.json}.
 */
public class GemsbokModel extends DefaultedEntityGeoModel<GemsbokEntity> {
    private static final Map<GemsbokEntity.Look, ResourceLocation> GEOS = new EnumMap<>(GemsbokEntity.Look.class);
    private static final Map<GemsbokEntity.Look, ResourceLocation> TEXTURES = new EnumMap<>(GemsbokEntity.Look.class);

    static {
        for (GemsbokEntity.Look look : GemsbokEntity.Look.values()) {
            GEOS.put(look, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "geo/entity/" + look.model + ".geo.json"));
            TEXTURES.put(look, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/gemsbok/" + look.model + ".png"));
        }
    }

    public GemsbokModel() {
        super(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "gemsbok"));
    }

    @Override
    public ResourceLocation getModelResource(GemsbokEntity gemsbok) {
        return GEOS.get(gemsbok.look());
    }

    @Override
    public ResourceLocation getTextureResource(GemsbokEntity gemsbok) {
        return TEXTURES.get(gemsbok.look());
    }
}
