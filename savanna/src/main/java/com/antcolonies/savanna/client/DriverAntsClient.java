package com.antcolonies.savanna.client;

import com.antcolonies.client.AntRenderer;
import com.antcolonies.client.CarriedLoadLayer;
import com.antcolonies.client.InsectModel;
import com.antcolonies.client.LoadLooks;
import com.antcolonies.client.OutOfSight;
import com.antcolonies.entity.load.FrameworkLoads;
import com.antcolonies.entity.load.LoadKind;
import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.driver.nest.SoilPileRenderer;
import com.antcolonies.savanna.entity.DriverAnt;
import com.antcolonies.savanna.client.curtain.CurtainRenderer;
import com.antcolonies.savanna.client.curtain.ShaderPacks;
import com.antcolonies.savanna.driver.hunt.BugLoads;
import com.antcolonies.savanna.entity.DriverAntEntity;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.species.InsectSizes;
import com.mojang.blaze3d.vertex.PoseStack;

import software.bernie.geckolib.cache.object.GeoBone;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** How the driver ants are drawn (models: {@code tools/driver_ant_models.py}; clips: {@code tools/driver_ant_clips.py}). */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class DriverAntsClient {
    /** From here (blocks) the simpler models are drawn: 7 blocks for a Matabele major, nearer for her smaller body. My picks. */
    private static final float SOLDIER_FAR = 5.5F;
    private static final float MEDIUM_FAR = 3.5F;

    /** A part of a bug sits so far back between her jaws from their tips (in her own lengths). My picks. */
    private static final float SITS = 0.03F, SITS_SOLDIER = 0.10F;

    private DriverAntsClient() {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SavannaEntities.BUG_IN_PIECES.get(), BugInPiecesRenderer::new);
        LoadLooks.signUp(BugLoads.PART, context -> (pose, carrier, load, buffers, light, overlay) -> {
            BugLoads.Held held = BugLoads.held(load);
            if (held == null || !(carrier instanceof DriverAntEntity ant)) {
                return;
            }
            float drawn = 1.0F / Math.max(0.01F, ant.getDrawScale()); // (the pose is at her own size, the part at the bug's)
            pose.scale(drawn, drawn, drawn);
            pose.translate(0.0F, 0.0F, (ant.build() == DriverAntEntity.Build.SOLDIER ? SITS_SOLDIER : SITS) * (float) ant.bodyLength());
            PartLook.draw(pose, buffers, held.look(), held.bug(), held.coat(), held.size(), held.part(), false, light);
        });
        event.registerEntityRenderer(SavannaEntities.DRIVER_ANT_SMALL.get(), context -> renderer(context, "driver_ant_small", 0.0F));
        event.registerEntityRenderer(SavannaEntities.DRIVER_ANT_MEDIUM.get(), context -> renderer(context, "driver_ant_medium", MEDIUM_FAR));
        event.registerEntityRenderer(SavannaEntities.DRIVER_ANT_SOLDIER.get(), context -> renderer(context, "driver_ant_soldier", SOLDIER_FAR));
        event.registerEntityRenderer(SavannaEntities.DRIVER_ANT_QUEEN.get(), context -> renderer(context, "driver_ant_queen", 0.0F));
    }

    private static <T extends DriverAnt> AntRenderer<T> renderer(EntityRendererProvider.Context context, String name, float far) {
        ResourceLocation model = ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, name);
        AntRenderer<T> renderer = new AntRenderer<>(context, new InsectModel<T>(model)) {
            /** Her load sits right between her jaws. */
            @Override
            protected CarriedLoadLayer<T> loadLayerOf(AntRenderer<T> drawer, EntityRendererProvider.Context itsContext) {
                return new CarriedLoadLayer<>(drawer, itsContext) {
                    @Override
                    protected void toBone(PoseStack poseStack, GeoBone bone) {
                        // (GeckoLib has done it)
                    }

                    @Override
                    protected LoadLooks.Look lookOf(LoadKind kind, EntityRendererProvider.Context c) {
                        return kind == FrameworkLoads.SOIL ? (pose, carrier, load, buffers, light, overlay) -> SoilPileRenderer.clod(pose, buffers, load.block(), light, SoilPileRenderer.bigness(carrier))
                                : super.lookOf(kind, c);
                    }
                };
            }

            /**
             * One who hangs in a living curtain, or the queen under it, is drawn with its other ants ({@code client/curtain});
             * one behind solid ground, as all of them are in their nest by day, is not drawn (but for a shader pack: her
             * shadow may fall in sight).
             */
            @Override
            public boolean shouldRender(T ant, Frustum frustum, double x, double y, double z) {
                return !(ant instanceof DriverAntEntity worker && worker.curtain() != 0) && !CurtainRenderer.drawsHer(ant) && super.shouldRender(ant, frustum, x, y, z)
                        && (ShaderPacks.on() || !OutOfSight.hides(ant, x, y, z));
            }
        };
        if (far > 0.0F) {
            renderer.withFarLook(context, InsectModel.farLook(model, model.withSuffix("_far")), far);
        }
        return renderer.withScale(InsectSizes.DRIVER_ANT_DRAWN, InsectSizes.DRIVER_ANT_DRAWN);
    }
}
