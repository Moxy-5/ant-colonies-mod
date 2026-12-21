package com.antcolonies.savanna.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.animal.SingingInsect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The singing insects' voices on this player's side (2026-12-15, {@code docs/plans/singing-insects.md} step 3; the user: the
 * ambient sounds "properly come from them"): each cicada, field cricket and armored ground cricket that sings
 * ({@link SingingInsect}) is heard from where it is, as loud as its hour, for as long as its wings go; when it stops, its voice
 * stops. The nearest {@link #MOST} of a kind at once. Minecraft's Ambient/Environment slider turns them down.
 */
@EventBusSubscriber(modid = SavannaMod.MODID, value = Dist.CLIENT)
public final class InsectVoices {
    /** Heard this far (blocks; {@code sounds.json}: each fades out evenly to there), and how many of a kind at once. */
    private static final double FAR = 27;
    private static final int MOST = 3, LOOKS = 5;
    /** However quiet its hour, one that sings is heard at this share of its loudest (its wings are going: never silent). */
    private static final float LEAST = 0.25F;

    private static final List<Voice> VOICES = new ArrayList<>();
    private static ClientLevel in;
    private static int nextLook;

    private InsectVoices() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != in) {
            in = level;
            VOICES.clear();                              // (their sounds end by themselves with the world)
        }
        if (level == null || mc.isPaused() || --nextLook > 0) {
            return;
        }
        nextLook = LOOKS;
        if (muted()) {
            return;                                      // (the voices end themselves; new ones start once it is up again)
        }
        long now = level.getGameTime();
        VOICES.removeIf(v -> v.isStopped() || now - v.born > 40 && !mc.getSoundManager().isActive(v));
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        List<Entity> singers = new ArrayList<>(level.getEntities((Entity) null, AABB.ofSize(ear, 2 * FAR, 2 * FAR, 2 * FAR),
                e -> e instanceof SingingInsect s && s.singing() && e.distanceToSqr(ear) < FAR * FAR));
        singers.sort(Comparator.comparingDouble(e -> e.distanceToSqr(ear)));
        for (Entity e : singers) {
            if (VOICES.stream().anyMatch(v -> v.entity == e) || VOICES.stream().filter(v -> v.kind == e.getType()).count() >= MOST) {
                continue;
            }
            Voice voice = new Voice(e, (SingingInsect) e, now);
            VOICES.add(voice);
            mc.getSoundManager().queueTickingSound(voice);
        }
    }

    /** The slider all the way down: Minecraft would call a voice active ever after and play nothing, so it ends itself (R19-4, R21-67). */
    private static boolean muted() {
        return Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.AMBIENT) <= 0;
    }

    /** One insect's song, following it. */
    private static final class Voice extends AbstractTickableSoundInstance {
        private final Entity entity;
        private final EntityType<?> kind;
        private final SingingInsect insect;
        private final long born;
        private final float loud;

        Voice(Entity entity, SingingInsect insect, long born) {
            super(insect.song(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.entity = entity;
            this.insect = insect;
            this.born = born;
            kind = entity.getType();
            loud = insect.songLoud() * (0.75F + 0.25F * random.nextFloat());
            pitch = 0.94F + 0.12F * random.nextFloat();
            looping = true;
            delay = 0;
            volume = 0;
            follow();
        }

        private void follow() {
            x = entity.getX();
            y = entity.getY();
            z = entity.getZ();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            boolean sings = insect.singing();
            if (entity.isRemoved() || muted() || mc.level != entity.level() || !sings && volume <= 0.001F
                    || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) > (FAR + 4) * (FAR + 4)) {
                stop();
                return;
            }
            follow();
            float wanted = sings ? loud * Math.max(LEAST, (float) insect.songHour(mc.level.getDayTime())) : 0;
            volume += Mth.clamp(wanted - volume, -0.08F, 0.025F); // (it stops short, as its wings do; it strikes up over a second)
        }
    }
}
