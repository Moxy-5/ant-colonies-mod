package com.antcolonies.savanna.client;

import com.antcolonies.savanna.animal.AngryBeeSwarm;
import com.antcolonies.savanna.animal.SwarmCloud;
import net.minecraft.world.entity.Entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * A swarm's one buzz (the bees' plan, stage 4, part C), following the swarm's middle: Minecraft's own calm bee loop,
 * soft, while an angry hive's guards warn and for a calm swarm on its way to a new home (stage 6); its angry bee loop once
 * a hive erupts, louder the more bees it holds; fading as its bees land on a comb. One sound for the whole cloud, never
 * one a bee.
 */
final class SwarmBuzzSound extends AbstractTickableSoundInstance {
    private final Entity entity;
    private final SwarmCloud swarm;
    private final boolean angry;

    private SwarmBuzzSound(Entity entity, boolean angry) {
        super(angry ? SoundEvents.BEE_LOOP_AGGRESSIVE : SoundEvents.BEE_LOOP, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.entity = entity;
        this.swarm = (SwarmCloud) entity;
        this.angry = angry;
        looping = true;
        delay = 0;
        follow();
    }

    /** Starts the buzz for a swarm the player's computer has just got, or whose buzz the game has dropped. */
    static void start(Entity swarm) {
        if (swarm instanceof SwarmCloud cloud && FlyBuzzSound.silent(cloud.clientBuzz())) {
            play(new SwarmBuzzSound(swarm, cloud.angry()));
        }
    }

    private static void play(SwarmBuzzSound buzz) {
        buzz.swarm.clientBuzz(buzz);
        Minecraft.getInstance().getSoundManager().queueTickingSound(buzz);
    }

    private void follow() {
        x = entity.getX();
        y = entity.getY();
        z = entity.getZ();
        float full = angry ? 0.5F + 0.7F * Mth.clamp(swarm.bees() / 120.0F, 0.0F, 1.0F) : 0.45F;
        byte state = swarm.cloudLook();
        if (state == SwarmCloud.LAND) {
            full *= 1.0F - Mth.clamp(swarm.stateAge() / (float) (AngryBeeSwarm.STREAM + AngryBeeSwarm.FLIGHT), 0.0F, 1.0F) * 0.85F;
        } else if (state == SwarmCloud.SETTLED) {
            full *= 0.15F;
        }
        volume = swarm.bees() <= 0 ? 0.0F : full;
        pitch = angry ? 1.0F : 0.9F;
    }

    @Override
    public void tick() {
        if (entity.isRemoved() || FlyBuzzSound.muted()) {
            stop();
            return;
        }
        if (!angry && swarm.angry()) {
            stop();
            play(new SwarmBuzzSound(entity, true));
            return;
        }
        follow();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
