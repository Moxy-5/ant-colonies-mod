# Handoff Card: African Spotted Hyena (`Crocuta crocuta`)

- **Status:** Ready for Java (user approved!) | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:spotted_hyena`) | **Family:** `upright_four_legs`
- **Biome Focus:** **Bleached Deadwood & Boulder Flats (`antcolonies:deadwood_flats`)** primary apex clan hunter & bone-crusher (also roams Golden Grass Plains & Red-Earth Thornveld near pans and kills!)
- **Makers (never hand-edit exported files):**
  - `python tools/spotted_hyena_models.py game` — Approved Classic Blocky 28-bone geo + 3 opaque RGB `256×128` coats (`Savuti Ochre`, `Etosha Ash`, `Dark Chocolate Cub`)
  - `python tools/spotted_hyena_anims.py game` — 24 audio-synced solo & life clips + `spotted_hyena_carcass` + `body_plans/spotted_hyena.json` + `block_moves/spotted_hyena.json`
  - `python tools/spotted_hyena_sounds.py` — 9 mono 44.1 kHz studio-dry Ogg Vorbis vocalizations & crunch effects mastered from curated ElevenLabs SFX + dry Mathevon et al. real giggles (`sounds/entity/spotted_hyena_*.ogg`; `spotted_hyena_hurt` uses vanilla `minecraft:entity.wolf.hurt` at `0.82–0.88×` pitch)

## Asset Paths
- **Geo (`28` bones, `70/400` cubes, `0` face clashes, `game_faces=True`, `minY = 0.000`):**
  - `savanna/src/main/resources/assets/antcolonies/geo/entity/spotted_hyena.geo.json` (`256×128` UV)
- **Textures (`100%` solid opaque RGB `256×128` PNGs, crisp pixel-art real high-contrast spotting):**
  - **Savuti Ochre (Primary Adult ~65%):** `savanna/src/main/resources/assets/antcolonies/textures/entity/spotted_hyena.png` — sunlit sandy-gold base coat w/ bold espresso-black blotches, fiery ginger-ochre spiky dorsal mane, dark charcoal muzzle & socks.
  - **Etosha Ash (Arid-Flats Adult ~35%):** `savanna/src/main/resources/assets/antcolonies/textures/entity/spotted_hyena_ash.png` — pale arid-flats silver-buff coat w/ stark jet-black spots & smoky silver-taupe mane.
  - **Dark Chocolate Cub (Young Clan Cub ~0.55× scale):** `savanna/src/main/resources/assets/antcolonies/textures/entity/spotted_hyena_cub.png` — authentic dark espresso-chocolate young cub coat sharing the exact same rig & clips!
- **Animations (`24` clips + carcass):**
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/spotted_hyena.animation.json`
  - `savanna/src/main/resources/assets/antcolonies/animations/entity/spotted_hyena_carcass.animation.json` (`carcass`, exact final frame of `death`)
- **Body plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/spotted_hyena.json` (registered in `body_plans/index.json`)
- **Block moves:** `savanna/src/main/resources/assets/antcolonies/block_moves/spotted_hyena.json` (`step_up`, `step_down`)

## Scale & Movement Numbers
- **Drawn scale:** `MODEL_SCALE = 1.0f` for adults (`0.55f` for cubs; `16 px = 1 block`)
- **Model bounds (at scale `1.0`, W × H × L):** `0.54 × 1.46 × 2.02` blocks (`~1.14 b` shoulder height, `1.46 b` ear tips)
- **Suggested hitbox (width × height):** `0.90 × 1.15` blocks (cub `0.55 × 0.68`)
- **4-Gear Endurance Predator Gait Ladder (zero-slide ground-locked IK stances):**
  - `walk`: `0.82 b/s` (`13.09 px/s`) — low-headed patrolling flats prowl
  - `trot`: `1.88 b/s` (`30.00 px/s`, `from: 18.982 px/s`) — effortless marathon endurance loping trot
  - `lope`: `2.62 b/s` (`41.88 px/s`, `from: 42.000 px/s`) — rocking pursuit canter across open pans
  - `sprint`: `3.53 b/s` (`56.43 px/s`, `from: 56.531 px/s`, scales up to `1.8×` ≈ `6.35 b/s`) — flat-out clan chase / lion-escape gallop
- **Transition blend:** `blend: 6` ticks (`0.30 s`) configured in `body_plans/spotted_hyena.json`.

## Full Animation Table (`24` Clips — Audio-Synced!)
| Clip | Length | Loop | Notes / Gameplay & Sound Event Ticks (20 tps) |
|---|---|---|---|
| `idle` | `3.20 s` | `true` | Calm alert breathing, horizon scan, ear twitches, gentle tail sway |
| `walk` | `1.10 s` | `true` | `13.09 px/s` — 4-beat low-headed savanna/flats patrol |
| `trot` | `0.72 s` | `true` | `30.00 px/s` — endurance marathon trot |
| `lope` | `0.64 s` | `true` | `41.88 px/s` — rocking pursuit canter |
| `sprint` | `0.56 s` | `true` | `56.43 px/s` — flat-out chase / fleeing lions |
| `whoop` | `2.00 s` | `false` | Dusk/night rising contact call (**`call` at `0.20 s` / tick 4** — synced to `spotted_hyena_whoop_1/2` climax at `1.00–1.45 s`) |
| `laugh` | `2.25 s` | `false` | Excited 2-bout cackle/giggle w/ mid-gasp (**`laugh` at `0.05 s` / tick 1** — synced to `spotted_hyena_laugh_1/2`) |
| `groan` | `1.20 s` | `false` | Warm close-range clan greeting murmur, low head-nod & friendly tail wag (**`groan` at `0.10 s` / tick 2** — synced to `spotted_hyena_groan`) |
| `threat_bristle` | `1.45 s` | `true` | Facing down lions/rivals: `1.34×` bristled hackles, pinned ears, wide snarl surge (**`growl` at `0.05 s` / tick 1** — synced to `spotted_hyena_growl`) |
| `sniff` | `2.20 s` | `true` | Nose-down scavenging & carcass-trail tracking |
| `bite` | `0.60 s` | `false` | Explosive forward lunge snap (**`bite` at `0.15 s` / tick 3**, **`hit` jaw-clamp at `0.30 s` / tick 6** matching exact snap peak!) |
| `bone_crunch` | `1.60 s` | `true` | Deadwood Flats sideways molar bone-cracking (**`crunch` at `0.15 s` / tick 3** -> massive crack at `0.30 s` + 3 splinter chews at `0.60/0.90/1.15 s`!) |
| `hurt` | `0.45 s` | `false` | Snappy hit-reaction flinch recoil, pinned ears & yelp jaw (**`hurt` at `0.00 s` / tick 0** — synced to `spotted_hyena_hurt`) |
| `feed` | `2.40 s` | `true` | Carcass meat tearing & chin-up swallowing |
| `drink` | `2.40 s` | `false` | Waterhole dip, 3 laps, clean rise back to `idle` |
| `sit_down` / `sit` / `sit_up` | `0.65 / 3.00 / 0.60 s` | `false/true/false` | Watchful sitting lookout (`sitting` posture) |
| `rest_down` / `rest` / `rest_up` | `0.80 / 3.20 / 0.75 s` | `false/true/false` | Midday shade sphinx rest (`lying` posture) |
| `death` | `1.05 s` | `hold` | Grounded side collapse w/ falling groan peak at `0.50–0.65 s` (**`death` at `0.00 s` / tick 0**; carcass holds exact end frame) |
| `step_up_1000` / `step_down_1000` | `0.95 / 0.95 s` | `hold` | 1-block climbs & descents (`ahead_px: 19.0 / 9.5`, verified zero wall/ground clipping in `block_moves/spotted_hyena.json`) |

## Vocalizations & Sound Events (`sounds.json` + `lang/en_us.json`)
9 custom mono 44.1 kHz Ogg Vorbis files are mastered in `tools/spotted_hyena_sounds.py` from curated studio-dry ElevenLabs SFX (`references/audio/spotted_hyena/elevenlabs/hyena_elevenlabs_master.wav`) + dry noise-gated real *Crocuta crocuta* giggles (Mathevon et al., *BMC Ecology* 2010 CC BY 2.0 in `references/audio/spotted_hyena/`), and all 8 sound events are registered under `antcolonies`:

| Sound Event | Files | Attenuation | Clip / Gameplay Trigger |
|---|---|---|---|
| `antcolonies:spotted_hyena_whoop` | `spotted_hyena_whoop_1.ogg`, `whoop_2.ogg` | `64` blocks | `whoop` clip (`call` at `0.20 s` / tick 4) — iconic dusk/night rising contact & clan-rally call |
| `antcolonies:spotted_hyena_laugh` | `spotted_hyena_laugh_1.ogg`, `laugh_2.ogg` | `32` blocks | `laugh` clip (`laugh` at `0.05 s` / tick 1) — 2-bout staccato cackle/giggle over kills or mobbing |
| `antcolonies:spotted_hyena_groan` | `spotted_hyena_groan.ogg` | `16` blocks | `groan` clip (`groan` at `0.10 s` / tick 2) — close-range ambient & nose-to-nose clan greeting murmur |
| `antcolonies:spotted_hyena_growl` | `spotted_hyena_growl.ogg` | `24` blocks | `threat_bristle` clip (`growl` at `0.05 s` / tick 1) — deep rattling defensive snarl-growl |
| `antcolonies:spotted_hyena_bite` | `spotted_hyena_bite.ogg` | `16` blocks | `bite` clip (`bite` at `0.15 s` / tick 3, jaw `hit` at `0.30 s` / tick 6) — explosive lunge bark + snap |
| `antcolonies:spotted_hyena_bone_crunch` | `spotted_hyena_bone_crunch.ogg` | `16` blocks | `bone_crunch` clip (`crunch` at `0.15 s` / tick 3 -> main crack `0.30 s` + 3 chews) |
| `antcolonies:spotted_hyena_hurt` | `minecraft:entity.wolf.hurt` (`type: event`, pitch `0.82 / 0.88`) | vanilla | `hurt` clip (`hurt` at `0.00 s` / tick 0) — hit-reaction flinch recoil |
| `antcolonies:spotted_hyena_death` | `spotted_hyena_death.ogg` | `24` blocks | `death` clip (`death` at `0.00 s` / tick 0) — falling carnivore groan timed to `1.05 s` collapse |

## Special Bones & Gameplay Hooks (for Java / Fable)
- **Head look:** `neck` → `head` | **Mouth:** `jaw` + crimson cavity + pink tongue + 4 sharp canines | **Carry socket:** `carry` (hold scavenged bones or meat scraps!)
- **Dynamic hackles (`scale` animated in clips):** `mane_neck`, `mane_chest`, `mane_back` bristle up to `1.28×` during `threat_bristle`, `laugh`, `whoop`, and `bite`!
- **Render type:** Standard opaque `RenderType.entityCutoutNoCull` (`100%` solid opaque RGB PNGs).
- **Deadwood Flats Ecosystem Ideas:**
  - Matriarchal clans (`3–6` adults + `1–2` dark chocolate cubs) resting in shade/hollow logs by day, patrolling the bleached flats and rare wet pans from dusk through dawn.
  - Interact with the **buffalo bone carcasses** already on the Deadwood Flats using `bone_crunch`!
  - Classic **Savuti rivalry with Lions**: lone hyenas flee adult lions (`sprint`), while a clan of `3+` stands ground (`threat_bristle`, `laugh`) and tries to mob/steal kills; male lions actively chase/target lone hyenas.
  - Hunt **Impala**, **Warthogs**, **Buffalo calves**, and the upcoming **Gemsbok / Oryx** (leaving carcasses for the upcoming **White-Backed Vulture**!).

## Verification
- [x] `body_plan.py check` — `spotted_hyena: OK` (`70/400` cubes, `0` face clashes, `minY = 0.000`)
- [x] `game_faces=True` applied on export
- [x] `clip_check.py spotted_hyena "*" --switches --fresh` — **0 of 22 clips flagged, 0 of 76 clip changes flagged**
- [x] `model_parts.block_moves_behind("spotted_hyena")` — `[]` (exact match)
