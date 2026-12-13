# Drylands Wind & Weather Effects — Physical Dust Devils, Wind-Blown Dust Drifts & Unbundling Tumbleweeds

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-13
- **Status:** **Approved by user** across `drylands_wind_effects_studio.html` v2 (Physical Dust Devil w/ 4.0 s build-up + overscanned 1st-Person Screen Dust FX + Bramble-Gold Tumbleweeds) and `dust_drifts_studio.html` (**Option F · Hybrid: Full Option A Streamers & Crest Banners + Boosted Minecraft Dust Pellets**).
- **Exporter & Verifier:** `node tools/drylands_wind_effects_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`25` PNGs, `6` particle JSONs, `2` GeckoLib 4 `.geo.json` models [`25` bones, `182` cubes], `2` `.animation.json` suites [`7` clips], and `1` MC 1.21.1 loot table).

---

## 1. Exported Asset Pack (`savanna/src/main/resources/`)

### A. Physical Rolling Tumbleweed (`antcolonies:tumbleweed`)
- **GeckoLib 4 Model (`MODEL_SCALE = 1.0`, `~0.94 b` diameter, render with `RenderType.entityCutoutNoCull`):**
  - `assets/antcolonies/geo/entity/tumbleweed.geo.json` — **10 articulated bones** (`root`, `core`, `bundle_s/n/e/w`, `bundle_top`, `bundle_bot`, `snagged_clues`, `snagged_loot`), 1:1 Minecraft pixel density, angled `±22.5°/±45°` crooked driftwood/bleached thorn ribs + woven golden dry-grass sprays + tiny peeking eagle feather & amber seed pods.
- **3 Shared-Geo `64×64` RGBA Looks (`textures/entity/`):**
  - `tumbleweed.png` (**Option A · Savanna Bramble & Gold Grass**, ~72% on Flats/Plains — dark driftwood thorns + bleached tips + golden dry grass + peeking feather/pods)
  - `tumbleweed_silver.png` (**Option B · Bleached Flats & Bushman Grass**, ~28% on deep Deadwood Flats)
  - `tumbleweed_copper.png` (**Option C · Red Thornveld Copper Tangle**, if spawned in `red_thornveld`)
- **Animations (`assets/antcolonies/animations/entity/tumbleweed.animation.json`):**
  - `idle` (calm rest, hides `snagged_loot`), `snag_shudder` (`0.60 s` loop — trembles when pressed against a boulder/deadwood trunk), `bounce_squash` (`0.35 s` — springy squash-and-stretch on landing after a 1-block step hop or gust bounce), and **`unbundle`** (`1.00 s` / 20 ticks, `hold_on_last_frame`).
  - **Custom Timeline Markers in `unbundle`:**
    - `0.05 s` (`tick 1`): `crackle;` → play dry-twig break/rustle sound + burst `~12–16` `drylands_dust_puff` particles.
    - `0.55 s` (`tick 11`): `loot_pop;` → drop loot from `loot_table/entities/tumbleweed.json` with a cheerful upward arc (`vy ≈ 0.28–0.36 b/t`) + burst `~14–18` `drylands_dust_debris` (sticks & golden straw chaff).
    - `0.95 s` (`tick 19`): `crumble;` → remove entity cleanly.
- **Loot Table:** `data/antcolonies/loot_table/entities/tumbleweed.json`
  - **Right-click (`unbundle`):** Guaranteed `2–4× minecraft:stick` + `1–2` wind-snagged rolls (`baobab_fibre`, `feather`, `bone`, `string`, `flint`, `impala_lily_seed`, `camel_thorn_pods`, `tsamma_melon_seeds`, `devils_claw_pod`, `sun_daisy_seeds`, `lions_ear_seeds`, rare `gold_nugget`, `raw_copper`, `honeycomb`, or `shepherds_tree_seedling`).
  - **Left-click smash:** Breaks immediately for only `1–2× minecraft:stick` (rewarding right-clicking to unbundle!).

### B. Physical Volumetric Dust Devil (`antcolonies:dust_devil`) + Screen Buildup Overlay
- **GeckoLib 4 Physical Core Model (`MODEL_SCALE = 1.0`, `~8.0 b` tall, scalable `0.65×–1.25×` per devil; render with `RenderType.entityTranslucent` + biome RGB tint!):**
  - `assets/antcolonies/geo/entity/dust_devil.geo.json` — **15 bones** (`root`, `inner_0..6`, `outer_0..6`): 2 nested, counter-spinning tapered 8-sided translucent dust-sheath shells giving real 3D physical mass & sunlit-vs-shadow depth from afar.
  - `assets/antcolonies/textures/entity/dust_devil_sheath.png` (`32×32` RGBA grayscale swirling wind bands — multiply by biome RGB tint!).
  - `assets/antcolonies/animations/entity/dust_devil.animation.json` — **`spin_up` (`4.0 s` / 80 ticks, bottom-up tier-by-tier rising build animation w/ timeline markers `0.05: eddy_start;`, `1.40: funnel_rise;`, `3.85: full_power;`)**, `swirl_loop` (`2.0 s` seamless counter-spin + S-bend spine sway), and **`collapse` (`2.2 s` realistic base-first suction cutoff while upper crown disperses)**.
- **First-Person Screen Dust Buildup Overlay (`textures/misc/dust_devil_overlay.png`):**
  - `256×256` RGBA crisp pixel-art ragged dust border vignette (grayscale/white — tint dynamically by biome RGB!).
- **Custom `16×16` Pixel-Art Particle Sheets (`textures/particle/` + `particles/`):**
  - `drylands_dust_puff` (`0..3`, grayscale — heavy sunlit-top / earth-bellied billowing clouds for base scour collar, funnel mass, & footstep kick-ups)
  - `drylands_dust_arc` (`0..1`, grayscale — curved spiral wind bands whipping around outer funnel)
  - **`drylands_dust_drift` (`0..3`, grayscale — Option A braided sinuous ground streamers `0..1` + boulder/log/static-drift crest peel banners & leeward eddy plumes `2..3`)**
  - **`drylands_dust_pellet` (`0..3`, grayscale — crisp Minecraft dust pellets: `0..1` fine `1–2 px` skipping sand grains + `2..3` chunky shaded block-crumb mini-cubes!)**
  - **`drylands_dust_grit` (`0`, grayscale — fine sparkling saltation sand flecks)**
  - `drylands_dust_debris` (`0..4`, full color — `0` golden grass straw, `1` silver Leadwood bark curl, `2` Shepherd olive leaf, `3` copper Mopane leaf, `4` snapped thorn twig)

---

## 2. Java Implementation Spec for Claude (Deadwood Flats Step 4 & Drylands Wind)

### 1. Shared Regional Gusting Wind (`DrylandsWind`, deterministic from `level.getGameTime()`)
- One shared wind direction (drifting slowly every few minutes) and gust wave `gust ∈ [0.16, 1.0]` alternating calm lulls (`~8–14 s`) and brisk gusts (`~6–12 s`). Both server (`TumbleweedEntity`) and client (`DustDriftParticles`) evaluate the exact same formula from `gameTime` with zero network packets!

### 2. Physical Rolling `TumbleweedEntity` (Lightweight Non-Living Entity)
- **Spawning & Caps:** Spawns naturally on `antcolonies:deadwood_flats` (and optionally rare border drift) `24–56 b` upwind of players; hard cap `4–6` per player area; `shouldBeSaved() = false` (or auto-crumbles after `60–90 s` or `15 s` snagged so worlds never clutter). Zero mob AI/pathfinder, zero pushing on mobs/colonies.
- **Physics:** Driven by `DrylandsWind` (`targetSpeed ≈ 0.02–0.18 b/tick`); rotates `pitch` proportionally to ground distance rolled (`Δdist / 0.46`); hops briskly (`vy ≈ 0.34–0.42`) when meeting a 1-block step or during gust peaks (`bounce_squash`); plays `snag_shudder` when pressed against boulders/deadwood; igniting sets it on fire as a flaming rolling tumbleweed!
- **Interaction:** Right-clicking (`interact()`) works even while rolling — freezes horizontal drift, settles upright, locks into `unbundle` (20 ticks), fires loot drop at tick `11` (`loot_pop`), and discards cleanly at tick `19`.

### 3. Physical `DustDevilEntity` (Real Wind + `LilySway` Plant/Tree Sway + Screen Dust Buildup)
- **Spawning, Progressive Build-Up & Caps:** Sunny midday (`dayTime 4000–10000`, clear sky) on open `deadwood_flats` hardpan (`18–52 b` away); hard cap `1–2` per player area, `16–24 s` life, `shouldBeSaved() = false`.
  - **Realistic 4-Stage Build-Up While Moving (`buildProg = smoothstep(0, 4.0s, age)`):**
    1. **Ground Eddy (`0.0–1.4 s`, `eddy_start;`):** Starts as a low, restless swirling dust ring (`~0.8–1.5 b`) cruising slowly across the hot hardpan with gentle wind (`~14%` strength — light grass rustle only).
    2. **Rising Column (`1.4–4.0 s`, `funnel_rise;`):** `spin_up` unspools the 7 vertical tiers upward from the ground one-by-one while it moves, accelerating spin, swelling particle height & density, and ramping wind radius (`3.4 b → 9.0 b`).
    3. **Full Maturity Surge (`4.0 s+`, `full_power;` → `swirl_loop`):** Non-linear wind surge **`windPower = fadeEnv * (0.12 + 1.13 * buildProg^2.2)`** — once it reaches full strength, it pushes plants, outer tree leaves, and tumbleweeds **dramatically harder** (`1.25×` peak whip, full `9.0 b` plant sway radius, leaf/chaff tear-off & tumbleweed slingshot!).
    4. **Base-First Collapse (`last 2.2 s`, `collapse`):** Lower suction cuts out first as the upper dust crown drifts apart and wind falls back to `0`.
- **Biome Tints (RGB `0..1`):**
  - `deadwood_flats`: Core `[0.80, 0.66, 0.47]`, Base Skirt `[0.64, 0.48, 0.31]`, Crown/Haze `[0.92, 0.84, 0.70]`
  - `red_thornveld`: Core `[0.74, 0.39, 0.24]`, Base Skirt `[0.56, 0.26, 0.15]`, Crown/Haze `[0.88, 0.59, 0.42]`
  - `dry_savanna` (Golden Plains): Core `[0.79, 0.64, 0.38]`, Base Skirt `[0.64, 0.49, 0.27]`, Crown/Haze `[0.91, 0.81, 0.59]`
- **Real Server Wind Physics (`radius ~4.4 b`):**
  - **Tumbleweeds:** Spiral orbit pull + upward lift → after `~0.7 s` near core, slingshot outward & upward (`vy ≈ 0.42`)!
  - **Dropped items / feathers / arrows / small insects:** Spiraled upward `1–3 b` and scattered gently.
  - **Players & light mobs:** Gentle swirling sideways tug + tiny safe upward buoyancy inside the core (strictly capped — zero fall damage; heavy mobs `width >= 1.2` unaffected).
- **Client Vortex FX & Wake-on-Wind Plant/Tree Sway (`LilySway` hook):**
  - Render `dust_devil.geo.json` (`entityTranslucent`, tinted) + thick boiling `drylands_dust_puff` base collar (`0–1.4 b`) + swirling funnel clouds + outer `drylands_dust_arc` streaks + contextual `drylands_dust_debris` (straws on plains, silver bark curls when brushing Leadwood, olive/copper leaves near rim trees).
  - **Zero-Idle-Cost Plant & Outer Leaf Sway (`radius ~7.5–8.5 b`):** Feed the Dust Devil's tangential + outward wind vector `(-uz * 0.85 + ux * 0.52)` into `LilySway`'s existing wake-on-impulse mesh bend (`HIDDEN` → live bent draw → re-bake once settled) for dry grass, clipped grass, lilies, flowers, saplings, and up to `~36–48` outer tree leaf blocks within the wind cone + tear loose `drylands_dust_debris` leaf particles!
- **First-Person Screen Dust Buildup (`DustDevilHudOverlay`, client HUD layer):**
  - Track client float `exposure ∈ [0.0, 1.0]`: while camera/player is inside any active Dust Devil (`dist < 2.2 * scale` and `y ∈ [devilY - 0.5, devilY + height]`), ramp `exposure += dt / 3.5` (faster in core, ~3.5 s to 100%); once outside, clear `exposure -= dt / 2.5` (~2.5 s).
  - Render **3 layers** when `exposure > 0.005` (tinted by current Dust Devil biome RGB):
    1. **Warm Sunlit Dust Haze Wash:** full-screen `fill()` at `alpha = exposure * 0.36` (keeps center navigable!).
    2. **Pixel-Art Ragged Dust Vignette (`textures/misc/dust_devil_overlay.png`):** `RenderSystem.enableBlend()`, `depthMask(false)`, **ALWAYS overscanned strictly `>= 1.05×` viewport size** (Layer 1 scales `1.44× → 1.05×`, shake clamped inside `±0.35 * (dw - w)`) so outer borders NEVER detach from screen edges even at `100%` exposure (`alpha = pow(exposure, 0.78) * 0.94`), plus a 2nd subtly drifting overscanned pass above `45%` exposure (`1.36× → 1.08×`, clamped drift)!
    3. **Screen-Edge Whipping Grit Streaks:** above `14%` exposure, draw `~30–46` lightweight pixel rectangles streaking horizontally/diagonally across the outer screen borders!

### 4. Client-Side Wind-Blown Dust Drifts (Approved Option F · Hybrid: Full Option A Streamers + Boosted MC Dust Pellets)
- Reads `DrylandsWind` (`gust ∈ [0.14, 1.0]`, rolling calm lulls ↔ sweeping gust waves — zero server cost, biome-tinted to buff/terracotta/ochre):
  1. **Full Option A Sinuous Ground Streamers (`drylands_dust_drift_0..1`):** Coherent 4–6-segment weaving chains of stretched translucent wind ribbons slithering `0.08–0.34 b` above `hardpan_*`, `dust_earth`, `alkali_pan_clay`, and `red_dust_*`, climbing and cascading smoothly over 1-block terrain steps!
  2. **Boulder, Fallen-Log & Static-`dust_drift` Crest Banners (`drylands_dust_drift_2..3` + `drylands_dust_pellet` spray):** Feathering dust banners curling off wind-exposed boulder shoulders, fallen Leadwood logs, 1-block step lips, and static `dust_drift` / `red_dust_drift` layers, shedding extra crisp Minecraft dust pellets off the crests!
  3. **Boosted Minecraft Dust Pellets (`drylands_dust_pellet_0..3` + `drylands_dust_grit_0`):** Crisp skipping `1–2 px` sand grains and chunky shaded block-crumb mini-cubes hopping/bouncing rapidly downwind (`0.06–0.32 b`) right alongside the soft streamers — authentic Minecraft voxel feel with zero horizon clutter!
  4. **Wind-Sheared Footstep / Hoof Kick-Ups:** Walking/sprinting players and herds crossing powdery dust blocks or static `dust_drift` layers kick up both a tiny grounded `drylands_dust_puff` AND `2–3` crisp hopping `drylands_dust_pellet` crumbs sheared immediately downwind!
