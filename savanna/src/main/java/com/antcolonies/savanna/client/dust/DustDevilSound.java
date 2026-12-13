package com.antcolonies.savanna.client.dust;

import com.antcolonies.savanna.weather.DustDevilEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * The rush of one dust devil: the wind Minecraft plays on a glider's ears, low, swelling as it builds up and as it comes near. That sound is made for both ears, so it has no side it
 * comes from; how loud it is goes by how far off the devil is.
 */
final class DustDevilSound extends AbstractTickableSoundInstance {
    /** Not heard farther off than this (blocks), and how loud at its middle. */
    private static final double FAR = 24;
    private static final float LOUD = 0.6F;
    private final DustDevilEntity devil;

    private DustDevilSound(DustDevilEntity devil) {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        this.devil = devil;
        looping = true;
        delay = 0;
        relative = true;
        attenuation = Attenuation.NONE;
        volume = 0;
        follow();
    }

    static void start(DustDevilEntity devil) {
        Minecraft.getInstance().getSoundManager().queueTickingSound(new DustDevilSound(devil));
    }

    private void follow() {
        double far = Math.sqrt(devil.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())), near = Mth.clamp(1 - far / FAR, 0, 1);
        float strong = (float) Math.min(1, devil.strength() / 1.5);
        volume = LOUD * strong * (float) (near * near);
        pitch = 0.65F + 0.25F * strong;
    }

    @Override
    public void tick() {
        if (devil.isRemoved()) {
            stop();
        } else {
            follow();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
