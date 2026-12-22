package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The savanna mod's own sounds (M8 step 2e): the Matabele ant's squeak (made by {@code tools/matabele_squeak.py}; real
 * Megaponera stridulate, loud enough for a person to hear, when held or when the nest is broken into).
 */
public final class SavannaSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, SavannaMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> MATABELE_SQUEAK = SOUNDS.register("matabele_squeak",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "matabele_squeak")));

    /** A fly cloud's buzz (fly clouds step 2, 2026-11-20; made by {@code tools/fly_buzz.py}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> FLY_BUZZ = SOUNDS.register("fly_buzz",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "fly_buzz")));

    /** The bullfrog's lowing call and its bark (prey plan step 3, 2026-11-20; made by {@code tools/bullfrog_sounds.py}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> BULLFROG_CALL = SOUNDS.register("bullfrog_call",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "bullfrog_call")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BULLFROG_BARK = SOUNDS.register("bullfrog_bark",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "bullfrog_bark")));

    /** The death's-head hawk moth's squeak (prey batch 2 step 4, 2026-12-09; made by {@code tools/moth_squeak.py}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTH_SQUEAK = SOUNDS.register("moth_squeak",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, "moth_squeak")));

    /** The red thornveld's (step 5, 2026-12-14; cut from real recordings by {@code tools/thornveld_sounds.py}): dry leaves underfoot and broken, cicadas, crickets, the wind: the air and the leaves all round (two channels) and the nearest crown. */
    public static final DeferredHolder<SoundEvent, SoundEvent> LITTER_STEP = own("mopane_litter_step"), LITTER_BREAK = own("mopane_litter_break"),
            CICADA = own("thornveld_cicada"), CRICKET = own("thornveld_cricket"), CANOPY_RUSTLE = own("mopane_canopy_rustle"),
            WIND_AIR = own("thornveld_wind_air"), WIND_LEAVES = own("thornveld_wind_leaves"),
            FALLS_RUMBLE = own("falls_rumble"), FALLS_ROAR = own("falls_roar"), FALLS_NEAR = own("falls_near");
    /** The kopjes' rock gongs, low, mid and high (the rocky steppe's step 5, 2026-12-16; made by {@code tools/rock_gong_sound.py}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> GONG_LOW = own("kopje_gong_low"), GONG_MID = own("kopje_gong_mid"),
            GONG_HIGH = own("kopje_gong_high");

    /** A disturbed cicada's squawk (2026-12-15; made by {@code tools/cicada_squawk.py}), and the armored ground cricket's trill (one of the red thornveld's recordings). */
    public static final DeferredHolder<SoundEvent, SoundEvent> CICADA_SQUAWK = own("cicada_squawk"), ARMORED_TRILL = own("armored_cricket_trill");

    /** The spotted hyena's (2026-12-21, Neon's, {@code docs/handoff/spotted_hyena.md}). */
    public static final DeferredHolder<SoundEvent, SoundEvent> HYENA_LAUGH = own("spotted_hyena_laugh"), HYENA_GROWL = own("spotted_hyena_growl"),
            HYENA_BITE = own("spotted_hyena_bite"), HYENA_BONE_CRUNCH = own("spotted_hyena_bone_crunch"),
            HYENA_HURT = own("spotted_hyena_hurt"), HYENA_DEATH = own("spotted_hyena_death");

    /** The African elephant's (2026-12-21, Astra's edits of the owner's recordings, {@code docs/handoff/african_elephant.md}); from the startle on they are the calf's. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ELEPHANT_RUMBLE = own("african_elephant_rumble"), ELEPHANT_GREETING = own("african_elephant_greeting"),
            ELEPHANT_WARNING = own("african_elephant_warning"), ELEPHANT_CHARGE = own("african_elephant_charge"),
            ELEPHANT_STEP = own("african_elephant_step"), ELEPHANT_EAR_FAN = own("african_elephant_ear_fan"),
            ELEPHANT_CALF_STARTLE = own("african_elephant_calf_startle"), ELEPHANT_CALF_LOST = own("african_elephant_calf_lost"),
            ELEPHANT_CALF_CONTENT = own("african_elephant_calf_content"), ELEPHANT_CALF_SLEEPY = own("african_elephant_calf_sleepy"),
            ELEPHANT_CALF_NUZZLE = own("african_elephant_calf_nuzzle");

    private static DeferredHolder<SoundEvent, SoundEvent> own(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SavannaMod.MODID, name)));
    }

    private SavannaSounds() {
    }
}
