package com.antcolonies.savanna.client;

import com.antcolonies.savanna.animal.AngryBeeSwarm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * An angry hive's swarm's one buzz (the bees' plan, stage 4, part C), following the swarm's middle: Minecraft's own calm
 * bee loop, soft, while its guards warn; its angry bee loop once it erupts, louder the more bees it holds; fading as its
 * bees land back on the comb. One sound for the whole cloud, never one a bee.
 */
final class SwarmBuzzSound extends AbstractTickableSoundInstance {
    private final AngryBeeSwarm swarm;
    private final boolean angry;

    private SwarmBuzzSound(AngryBeeSwarm swarm, boolean angry) {
        super(angry ? SoundEvents.BEE_LOOP_AGGRESSIVE : SoundEvents.BEE_LOOP, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.swarm = swarm;
        this.angry = angry;
        looping = true;
        delay = 0;
        follow();
    }

    /** Starts the buzz for a swarm the player's computer has just got. */
    static void start(AngryBeeSwarm swarm) {
        Minecraft.getInstance().getSoundManager().queueTickingSound(new SwarmBuzzSound(swarm, swarm.erupted()));
    }

    private void follow() {
        x = swarm.getX();
        y = swarm.getY();
        z = swarm.getZ();
        float full = angry ? 0.5F + 0.7F * Mth.clamp(swarm.bees() / 120.0F, 0.0F, 1.0F) : 0.45F;
        byte state = swarm.state();
        if (state == AngryBeeSwarm.LAND) {
            full *= 1.0F - Mth.clamp(swarm.stateAge() / (float) (AngryBeeSwarm.STREAM + AngryBeeSwarm.FLIGHT), 0.0F, 1.0F) * 0.85F;
        } else if (state == AngryBeeSwarm.SETTLED) {
            full *= 0.15F;
        }
        volume = swarm.bees() <= 0 ? 0.0F : full;
        pitch = angry ? 1.0F : 0.9F;
    }

    @Override
    public void tick() {
        if (swarm.isRemoved()) {
            stop();
            return;
        }
        if (!angry && swarm.erupted()) {
            stop();
            Minecraft.getInstance().getSoundManager().queueTickingSound(new SwarmBuzzSound(swarm, true));
            return;
        }
        follow();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
