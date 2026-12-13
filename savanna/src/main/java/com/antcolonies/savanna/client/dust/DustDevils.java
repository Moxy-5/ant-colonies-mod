package com.antcolonies.savanna.client.dust;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.client.PlantWind;
import com.antcolonies.savanna.registry.SavannaEntities;
import com.antcolonies.savanna.weather.DevilWind;
import com.antcolonies.savanna.weather.DustDevilEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The dust devils ({@link DustDevilEntity}) on this player's computer: what is drawn of each ({@link DustDevil}, in {@link DustClouds}' one batch), its sound, its tug on
 * the player (who moves himself; the server only forgives the fall), and the dust closing in over the screen inside one ({@link DustScreen}).
 *
 * <p>Minecraft's Particles setting thins the dust; the funnel itself is always drawn, as it pulls.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class DustDevils {
    private static final Map<DustDevilEntity, DustDevil> HERE = new IdentityHashMap<>();
    private static final Random RANDOM = new Random();

    private DustDevils() {
    }

    @SubscribeEvent
    public static void onRegister(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SavannaEntities.DUST_DEVIL.get(), NoopRenderer::new); // (drawn with the rest of the dust)
        DustDevilEntity.onScreen = DustDevils::met;
    }

    /** One has ticked on this computer. */
    private static void met(DustDevilEntity entity) {
        DustDevil devil = HERE.get(entity);
        if (devil == null && entity.born() != 0 && entity.level() == Minecraft.getInstance().level) {
            devil = new DustDevil(entity.getX(), entity.getY(), entity.getZ(), entity.size(), seconds(entity));
            devil.phase = devil.oldPhase = entity.getId() * 1.7 % Mth.TWO_PI;
            HERE.put(entity, devil);
            DustDevilSound.start(entity);
        }
    }

    private static double seconds(DustDevilEntity entity) {
        return Math.max(0, entity.age()) / 20.0;
    }

    static Iterable<DustDevil> here() {
        return HERE.values();
    }

    /** Their winds, for the plants round them ({@code client/LilySway}). */
    public static Iterable<? extends PlantWind> winds() {
        return HERE.values();
    }

    static void clear() {
        HERE.clear();
        DustScreen.clear();
    }

    /** A tick: each goes on, whirls up its dust ({@code amount} of it, 0 to 1), pulls at the player and covers the screen. */
    static void tick(ClientLevel level, LevelDustGround ground, DustBits bits, Vec3 eye, double amount) {
        HERE.keySet().removeIf(DustDevilEntity::isRemoved);
        int wanted = 0;
        boolean inside = false;
        LocalPlayer player = Minecraft.getInstance().player;
        for (Map.Entry<DustDevilEntity, DustDevil> e : HERE.entrySet()) {
            DustDevilEntity entity = e.getKey();
            DustDevil devil = e.getValue();
            devil.tick(0.05F, entity.getX(), entity.getY(), entity.getZ(), seconds(entity), entity.life() / 20.0);
            devil.light = ground.at(Mth.floor(devil.x), Mth.floor(devil.z)).light;
            boolean coarse = Mth.square(eye.x - devil.x) + Mth.square(eye.z - devil.z) > DustDevil.COARSE * DustDevil.COARSE;
            wanted += (int) (devil.most(coarse) * amount);
            devil.dust(0.05F, bits, RANDOM, amount, coarse);
            inside |= devil.holds(eye.x, eye.y, eye.z) && DustDevilEntity.outside(level, eye.x, eye.y, eye.z);
            if (player != null && !player.isSpectator() && !player.isPassenger() && !player.getAbilities().flying && DustDevilEntity.outside(level, player.getX(), player.getY(), player.getZ())) {
                double[] tug = DevilWind.tug(player.getX() - devil.x, player.getY() - devil.y, player.getZ() - devil.z,
                        DevilWind.strength(devil.age, devil.life, devil.size), devil.size, player.onGround());
                player.setDeltaMovement(player.getDeltaMovement().add(tug[0], tug[1], tug[2]));
            }
        }
        bits.forDevils = Math.min(wanted, DustBits.MOST / 2);
        DustScreen.tick(inside);
    }
}
