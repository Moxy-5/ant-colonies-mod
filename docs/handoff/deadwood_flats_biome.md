# Drylands Biome #2 — Bleached Deadwood & Boulder Flats (`antcolonies:deadwood_flats`)

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-13
- **Status:** **Approved by user** across 4 interactive 3D studio passes (ground + 40-block intro, Cape Buffalo bone carcasses, B1 8px sunken boulders, and 4 Savuti/Etosha atmospheric extras). **Kopjes are explicitly parked for later** (animal behaviors will be tied to them — only standalone/paired boulders & cobbles go in now).
- **Generator & Verifier:** `node tools/deadwood_flats_export.js game` / `verify` (`PASS: 0 errors` — `31` PNGs, `26` custom models [`237` Minecraft 1.21.1 legal elements], `19` blockstates, `16` item models).

---

## 1. Biome Identity & 40-Block Gradual Intro Standard

Inspired by **Savuti Marsh / Chobe deadwood plains & Etosha dry flats** — wide, sun-drenched, stark open hardpan contrasting sharply with the lush Warm Honey-Bronze **Golden Grass Plains** (`antcolonies:dry_savanna`).

- **Suggested Biome Key & Tags:** `antcolonies:deadwood_flats`, included in `#minecraft:is_savanna` (so existing savanna spawns/systems stay compatible).
- **Atmosphere (`effects`):** Clear dry sky (`#66ABF5` / `6728693`), warm golden-cream horizon fog (`#F0E0C2` / `15786178`), dusty olive foliage (`#9E9654`).
- **Owner Standard — 40-Block Gradual Intro Zone (`t = 0.0` at border → `t = 1.0` at 40 blocks inside):**
  Never hard-cut biome ground or props at a border! Use a smooth 40-block transition noise band (`wobble ±4–6 b`):
  1. **0–12 blocks (`Thinning Sea`):** Golden-brown `straw_turf` still leads; tall plumes stop; golden grass thins from `~68% → ~42%`; `dust_earth` fingers creep in via ragged fringes (`ground_fringe_dust_*`); first `savanna_cobbles` & fallen bleached twigs appear.
  2. **12–26 blocks (`Dusty Margin`):** `straw_turf` breaks into ragged islands over `dust_earth` & `hardpan_flat`; grass drops `~38% → ~12%` and shifts to `dry_grass_clipped`; first medium sunken B1 boulders, `leadwood_dead_stump`, fallen bleached trunk & broken stag appear.
  3. **26–40 blocks (`Baking Flats`):** `hardpan_flat`, `pebble_grit` & soft rotated `hardpan_cracked` basins dominate; only `~2–6%` `dry_grass_clipped` survives tucked beside boulder/deadwood roots; full Leadwood sentinels, large sunken boulders & buffalo bone carcasses begin.
  4. **40+ blocks (`Deep Deadwood Flats`):** Wide open `85–92%` clear flats, cracked clay basins, rare dried seasonal pans, sunken B1 boulder outcrops, bleached Leadwood skeletons & buffalo carcasses.

---

## 2. Exported Asset Pack (Ready File-by-File from `neon/studio`)

All files live under `savanna/src/main/resources/assets/antcolonies/`:

### A. Ground, Dried Seasonal Pans & Wind-Blown Dust Drifts
- **Opaque Ground Blocks (4-way rotated blockstates, `cutout_mipped` for `GroundEdgeModel` fringes):**
  - `hardpan_flat` (`#C6A77A`), `hardpan_cracked` (`#BE9F73` w/ soft `#9E8059` hairline cracks), `dust_earth` (`#B48A58`), `pebble_grit` (`#B09673`)
  - **8 Ragged Fringe PNGs (`textures/block/`):** `ground_fringe_{dust,hardpan}_{0,1,2,c}.png`
- **Dried Seasonal Pan Saucers (Approved Extra #1):**
  - `alkali_pan_clay` (`#D8C7A8` pale salt-crusted cracked clay), `alkali_pan_tracks_hoof` (baked cloven Cape Buffalo hoof tracks), `alkali_pan_tracks_paw` (baked Lion pugmark tracks).
  - *Worldgen spec:* Rare shallow saucer depressions (`6–10 b` wide, `1 b` recessed) with `alkali_pan_clay` floor, `2–4` baked track blocks near the margin, ringed by `hardpan_cracked`, and elevated chance of a `buffalo_skull` or `savanna_bones_scatter` on the rim.
- **Wind-Blown Dust Drifts (Approved Extra #3):**
  - `dust_drift` (`layers=1..4` → `dust_drift_height_{2,4,6,8}.json`, snow-layer style `2, 4, 6, 8 px` tall).
  - *Worldgen spec:* Place `1–3` stepped layers hugging the leeward side of sunken boulders and fallen deadwood trunks.

### B. B1 Sunken Savanna Stone Kit (Approved Architecture — NO Kopjes Yet!)
- **Palette:** Warm sun-baked variation of vanilla `stone.png` (`#A0988D`) with subtle lichen tops (`savanna_stone_lichen.png`), vertical rain-wash sides (`savanna_stone_streaked.png`), and buff dust base (`savanna_stone_dusty.png`).
- **Sacred Rule — 1:1 World-Locked UVs + Sunken Solid Stone Underground:**
  - Every `8 px` half-block face slices its exact `8×8` pixel patch of the 16×16 stone texture (zero shrunk micro-pixels!).
  - **25%–50% Sunken Rule:** Sink every boulder's base lobe `25%–50%` below grade (`y < 0`), and **replace every sunken underground (`y < 0`) and interior voxel with plain solid full `savanna_stone` blocks** — zero floating boulders on slopes, real stone bedrock if mined!
- **Exported Blocks:** `savanna_stone` (solid full block), `savanna_stone_slab` (`bottom`/`top`/`double`), `savanna_stone_shell` (`shape=step|undercut|corner|undercut_corner|octant`, `facing=north|east|south|west`), and `savanna_cobbles` (`3` small 1-block scatter variants).

### C. Bone-Silver Bleached Leadwood Deadwood (All-Around Bark — Zero Eyeball Holes!)
- **Textures:** `leadwood_dead_bark.png`, `leadwood_dead_bark_top.png` (continuous weathered spiral bark — **never** use dark-pith log ends on limb tops!), `leadwood_dead_splinter.png`.
- **Exported Blocks:** `leadwood_dead_wood` (`axis=x|y|z`), `leadwood_dead_stump` (`2` jagged hollowed ancient stumps w/ flared roots — **Approved Extra #2**), `leadwood_bark_curls` (`2` flat 1–2 px silver bark-peel scatter blocks — **Approved Extra #2**).
- **Procedural Trees (Acacia V2 6-connected `0.25 b` limb architecture):** Standing Leadwood Sentinels (`7–9.5 b` upturned antler boughs), Broken Stags (`4.5–5.5 b` eagle/vulture perches), and Fallen Bleached Trunks (`5–7 b` termite/Matabele deadwood jackpots) using `leadwood_dead_wood` + all-around-bark quarter-limbs.

### D. Sun-Bleached Cape Buffalo Bone Carcasses & Scattered Bones
- **Textures (`8` PNGs):** `savanna_bone`, `savanna_bone_dusty`, `savanna_bone_marrow`, `buffalo_horn_boss`, `buffalo_horn`, `buffalo_horn_tip`, `savanna_bone_teeth`, `savanna_bone_cavity`.
- **Exported Blocks:**
  - `buffalo_skull` (`facing`, `jaw=false|true`) — hero `~1.05 × 1.45 b` Cape Buffalo bull skull w/ grooved fused helmet boss + center cleft, sweeping down-out-up horns, hollow dark eye orbits, brow/cheek arches, pear-shaped nasal cavity, upper molar rows & optional detached mandible!
  - `buffalo_ribcage` (`part=front|rear|buried`, `facing`) — place `front` + `rear` + adjacent `buffalo_skull` to form a complete `~3.4 b` articulated Cape Buffalo skeleton (tall thoracic hump spines, vaulted cathedral ribs w/ hyena-cracked marrow breaks, ridged scapula, butterfly pelvis w/ hollow hip rings & knobby femur/hoof tips); place `buried` alone for older weathered ribcage remnants!
  - `savanna_bones_scatter` (`3` 1-block variants: Femur+Ribs, Pelvis+Vertebrae, Scapula+Mandible+Tibia).
  - `dry_grass_clipped` — sparse `6–9 px` golden-brown 4-plane tuft tucked lightly around boulder & deadwood roots.

---

## 3. Midday Dust Devils Spec (Approved Extra #4 — Client-Side Only for Claude)

- **Trigger:** Daytime sunny weather (`10:00–15:30`, clear sky, inside `antcolonies:deadwood_flats` on open `hardpan_*` / `dust_earth` blocks).
- **Behavior:** Purely client-side visual particle emitter (zero server entity or tick cost, matching `dry-savanna.md`): spawns occasionally `18–48` blocks away, drifts slowly `6–14` blocks across open ground over `6–10` seconds, emitting a slender tapering helix (`0.4 b` base → `1.6 b` top, `5–8 b` tall) of warm buff dust particles (`#C6A77A` / `#D8C7A8`) that swirl upward and dissipate cleanly.
