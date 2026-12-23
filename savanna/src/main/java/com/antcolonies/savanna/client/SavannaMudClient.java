package com.antcolonies.savanna.client;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.block.SavannaMudBlock;
import com.antcolonies.savanna.registry.SavannaBlocks;
import com.antcolonies.savanna.registry.SavannaItems;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * How savanna mud is drawn (2026-11-21, {@code docs/plans/savanna-mud.md}): Neon's grey looks tinted by the soil's tone and
 * how wet it is ({@link SavannaMudBlock#tint}), and the screen gone brown while the camera is under the mud's surface (as
 * powder snow's white).
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class SavannaMudClient {
    /** How thick the brown is with the eyes under the mud (out of 255; my pick: you see shapes, barely). */
    private static final int UNDER_ALPHA = 225;

    private SavannaMudClient() {
    }

    @SubscribeEvent
    public static void onBlockColours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> SavannaMudBlock.tint(state), SavannaBlocks.SAVANNA_MUD.get());
    }

    @SubscribeEvent
    public static void onItemColours(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> 0xFF000000 | SavannaMudBlock.tint(SavannaBlocks.SAVANNA_MUD.get().defaultBlockState()),
                SavannaItems.SAVANNA_MUD.get());
    }

    /** The coats' colours (mud step 4): Neon's soil tints, wet to dry ({@link SavannaMudBlock.Tone#colour}). */
    @SubscribeEvent
    public static void onClientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        com.antcolonies.client.MudCoatLook.tint = (tone, dryness) -> SavannaMudBlock.Tone.values()[tone & 3].colour(dryness, 1.0F);
    }

    /** Mud on players (mud step 4): Neon's player masks over both skins. */
    @SubscribeEvent
    public static void onAddLayers(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
                renderer.addLayer(new MudPlayerLayer(renderer));
            }
        }
    }

    /** The savanna's particles' looks (2026-11-23): the red mist of a kill under water, the muddy footprints, the mopane's falling leaves. */
    @SubscribeEvent
    public static void onParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.BLOOD_MIST.get(), BloodMistParticle.Provider::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.MUD_FOOTPRINT.get(), MudFootprintParticle.Provider::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.MOPANE_FALLING_LEAF.get(), MopaneLeafParticle.Provider::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.KOPJE_GONG_WAVE.get(), RingParticle.Gong::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.KOPJE_POOL_RIPPLE.get(), RingParticle.Ripple::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.KOPJE_HEAT_SHIMMER.get(), KopjeAirParticle.Shimmer::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.KOPJE_POOL_MIDGE.get(), KopjeAirParticle.Midge::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.KOPJE_SUNBEAM_MOTE.get(), KopjeAirParticle.Mote::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.KOPJE_SUNBEAM.get(), SunbeamParticle.Provider::new);
        event.registerSpriteSet(com.antcolonies.savanna.registry.SavannaParticles.WATER_JET.get(), WaterJetParticle::pictures);
        falls(event, com.antcolonies.savanna.registry.SavannaParticles.CASCADE_FOAM.get(), com.antcolonies.savanna.client.dust.FallsAir.Part.FOAM);
        falls(event, com.antcolonies.savanna.registry.SavannaParticles.CASCADE_SPRAY.get(), com.antcolonies.savanna.client.dust.FallsAir.Part.SPRAY);
        falls(event, com.antcolonies.savanna.registry.SavannaParticles.CASCADE_DROPLET.get(), com.antcolonies.savanna.client.dust.FallsAir.Part.DROP);
        falls(event, com.antcolonies.savanna.registry.SavannaParticles.CASCADE_STREAK.get(), com.antcolonies.savanna.client.dust.FallsAir.Part.STREAK);
        falls(event, com.antcolonies.savanna.registry.SavannaParticles.CASCADE_LIP.get(), com.antcolonies.savanna.client.dust.FallsAir.Part.LIP);
        falls(event, com.antcolonies.savanna.registry.SavannaParticles.CASCADE_SURFACE.get(), com.antcolonies.savanna.client.dust.FallsAir.Part.FROTH);
        falls(event, com.antcolonies.savanna.registry.SavannaParticles.CASCADE_RING.get(), com.antcolonies.savanna.client.dust.FallsAir.Part.RING);
    }

    private static void falls(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event, net.minecraft.core.particles.SimpleParticleType type,
            com.antcolonies.savanna.client.dust.FallsAir.Part part) {
        event.registerSpriteSet(type, sprites -> FallParticle.pictures(part, sprites));
    }

    /**
     * Mud on your own arm in first person (2026-11-23): Minecraft draws only the arm there, never the body's layers, so a
     * muddy player saw no mud on themself. Once the mud is up past the legs (the full mask, coverage 3 on), the arm is
     * drawn as Minecraft draws it and the mask over it in the coat's colour.
     */
    @SubscribeEvent
    public static void onRenderArm(net.neoforged.neoforge.client.event.RenderArmEvent event) {
        net.minecraft.client.player.AbstractClientPlayer player = event.getPlayer();
        float alpha = fullMaskAlpha(player);
        if (alpha <= 0 || player.isInvisible()
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player)
                        instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer)) {
            return;
        }
        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        boolean right = event.getArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        event.setCanceled(true);
        // Minecraft's own arm first (this event is fired from inside it, so it is asked not to fire it again)
        drawingArm = true;
        try {
            if (right) {
                renderer.renderRightHand(pose, buffers, light, player);
            } else {
                renderer.renderLeftHand(pose, buffers, light, player);
            }
        } finally {
            drawingArm = false;
        }
        var model = renderer.getModel();
        var arm = right ? model.rightArm : model.leftArm;
        var sleeve = right ? model.rightSleeve : model.leftSleeve;   // (hidden with the player's own skin setting)
        var mud = buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(
                ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "textures/entity/player_mud_full.png")));
        int colour = com.antcolonies.client.MudCoatLook.argb(player, alpha);
        arm.render(pose, mud, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, colour);
        sleeve.render(pose, mud, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, colour);
    }

    /** Set while Minecraft's own arm is drawn from {@link #onRenderArm}, so the event it fires again is let through. */
    private static boolean drawingArm;

    /** How much of the full mask shows on this player now (0 when the arm is clean or the arm is being drawn plain). */
    private static float fullMaskAlpha(net.minecraft.client.player.AbstractClientPlayer player) {
        if (drawingArm || com.antcolonies.coat.MudCoat.coverage(player) == 0) {
            return 0;
        }
        return com.antcolonies.client.MudCoatLook.alphas(com.antcolonies.coat.MudCoat.coverage(player),
                com.antcolonies.coat.MudCoat.dryness(player))[1];
    }

    @SubscribeEvent
    public static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CAMERA_OVERLAYS, ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "under_mud"),
                SavannaMudClient::drawUnderMud);
    }

    private static void drawUnderMud(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !minecraft.gameRenderer.getMainCamera().isInitialized()) {
            return;
        }
        BlockState at = minecraft.gameRenderer.getMainCamera().getBlockAtCamera();
        if (!(at.getBlock() instanceof SavannaMudBlock) || minecraft.player != null && minecraft.player.isSpectator()) {
            return;
        }
        int colour = SavannaMudBlock.tint(at) & 0xFFFFFF;
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (UNDER_ALPHA << 24) | colour);
    }
}
