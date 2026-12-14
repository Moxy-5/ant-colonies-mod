package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.client.dust.DustClouds;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.weather.TumbleweedEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws a tumbleweed (Neon's model: gold, silver or copper), turned about its middle as far as it has rolled and squashed a little as it lands.
 * GeckoLib's own box drawing, not the mod's {@code BoneMeshRenderer}: its boxes are lace, and what is inside one shows through it.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class TumbleweedRenderer extends GeoEntityRenderer<TumbleweedEntity> {
    private static final ResourceLocation GEO = at("geo/entity/tumbleweed.geo.json"), CLIPS = at("animations/entity/tumbleweed.animation.json"),
            GOLD = at("textures/entity/tumbleweed.png"), SILVER = at("textures/entity/tumbleweed_silver.png"), COPPER = at("textures/entity/tumbleweed_copper.png");

    private static ResourceLocation at(String path) {
        return ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, path);
    }

    @SubscribeEvent
    public static void onRegister(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SavannaEntities.TUMBLEWEED.get(), TumbleweedRenderer::new);
        TumbleweedEntity.onScreen = DustClouds::tumbleweed;
    }

    public TumbleweedRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(TumbleweedEntity weed) {
                return GEO;
            }

            @Override
            public ResourceLocation getTextureResource(TumbleweedEntity weed) {
                return switch (weed.colour()) {
                    case GOLD -> GOLD;
                    case SILVER -> SILVER;
                    case COPPER -> COPPER;
                };
            }

            @Override
            public ResourceLocation getAnimationResource(TumbleweedEntity weed) {
                return CLIPS;
            }
        });
        shadowRadius = 0.36F;
    }

    @Override
    protected void applyRotations(TumbleweedEntity weed, PoseStack pose, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        float tall = weed.tall(partialTick), wide = 1 / (float) Math.sqrt(tall), size = weed.size(), middle = (float) TumbleweedEntity.RADIUS * size;
        pose.scale(wide, tall, wide);
        pose.translate(0, middle, 0);
        pose.mulPose(Axis.YP.rotation(weed.heading(partialTick)));
        pose.mulPose(Axis.ZP.rotation(weed.wobble(partialTick)));
        pose.mulPose(Axis.XP.rotation(weed.roll(partialTick)));
        pose.translate(0, -middle, 0);
        pose.scale(size, size, size);
    }
}
