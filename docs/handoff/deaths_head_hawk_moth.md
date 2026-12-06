# Handoff Card: African Death's-Head Hawk Moth (`antcolonies:deaths_head_hawk_moth`)

- **Status:** User-Approved & Offline Verified (`0/11` clips, `0/15` switches flagged, `0.00 px` ground clip, `body_plan.py check` 46/46 OK) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged` | **Batch:** Prey Batch 2 (#2 of 4)
- **Ecosystem Role:** Nocturnal savanna hawkmoth & honeybee-hive raider — perches camouflaged on tree bark/stems by day in its A-frame delta cloak framing the 3D skull, takes flight at dusk/night in rapid hummingbird hover, uncurls its coiled proboscis to sip flowers & raid wild beehives (`feed_sip`), and startle-flashes its bright saffron hindwings while squeaking when disturbed (`threat_squeak`). Feeds bushbabies, mantises, chameleons, and tarantulas.
- **Generators:** `tools/deaths_head_hawk_moth_models.py` (40-bone sculpted geometry + 32-cube 3D relief thorax skull + 2 lossless `512×512` opaque coats), `tools/deaths_head_hawk_moth_anims.py` (11-clip Sphingidae coupled 4-wing suite + zero-slide tripod walk + game exporter)
- **Inspiration Reference:** `references/inspiration/deaths_head_hawk_moth.png` (*Acherontia atropos*)

---

## Scale, Hitbox & Renderer Notes
- **Scale:** `MODEL_SCALE = 0.150f` (`1 model px = 0.009375 blocks`, `106.67 px = 1 block`)
  - **Body length:** `~0.34 blocks` (`~36.2 px` snout to anal tail tuft; `~43.6 px` / `0.409b` incl. forward antennae)
  - **4-wing span:** `~0.604 blocks` (`64.4 px` tip-to-tip in open flight; sleek narrow A-frame delta cloak when perched)
  - **Perched height:** `~0.142 blocks` (`15.2 px`, exact `y = 0.000` across all 6 sturdy furry legs)
- **Suggested Hitbox:** `0.42 × 0.28`
- **Renderer Note:** Both textures are **`512×512` 100% solid opaque PNGs** (all stepped-voxel wings & fringes are solid 3D geometry — zero alpha cutout or translucency needed!). Standard `RenderType.entityCutoutNoCull(texture)` or `RenderType.entitySolid(texture)` renders cleanly with zero sorting artifacts.

---

## Shared-Geo Assets (`game_faces=True`, `0` clashes, `268/300` boxes, `40` bones)
- **Geometry:** `savanna/src/main/resources/assets/antcolonies/geo/entity/deaths_head_hawk_moth.geo.json`
  - **Hero 32-Cube 3D Sculpted Relief Thorax Skull (`thorax_skull` child bone):** Arched 3-tier bone-ivory forehead dome, heavy brooding supraorbital brow ridges overhanging genuinely hollow `~0.80 px` recessed dark eye sockets, raised central nasal bridge, sunken inverted-spade nasal cavity, sweeping high cheekbones, tapered maxilla with 3 raised 3D striated teeth ribs & dark vertical clefts, and flanking posterior metathorax ochre collar tufts — framed by contoured pitch-velvet patagia capes and a furry neck ruff.
  - **Clean Furry Moth Head (NO face skull!):** Velvet dome with pale-buff brow stripe, 3-tier glossy hemispherical compound eyes with 2-px moonlight catchlight, dual-tier labial palps, 2-bone cream-tipped hooked antennae, and a **3-bone coiled watch-spring proboscis** (coiled snugly under chin at rest, uncurling straight forward in `feed_sip`!).
  - **Solid Stepped-Voxel 4-Wing System (`forewing_{l,r}` + `_tip`, `hindwing_{l,r}` + `_tip`):** Chunky Minecraft stepped-voxel blades with 3D leading-edge costal spars, median venation ribs, and scalloped trailing fringes.
  - **Body & Legs:** 3-bone plump banded bee-mimic torpedo abdomen with anal tail tuft and 6 exact `y = 0.000` grounded radial 3-bone legs (`leg_l1..r3`) with paired mid/hind hawkmoth tibial spurs.
- **2 Shared-Geo Coats (pick randomly on spawn, ~75% Classic Savanna / ~25% Midnight Obsidian):**
  1. **`textures/entity/deaths_head_hawk_moth.png`** — **Classic Savanna** (*Acherontia atropos*): warm bone-ivory & fawn-gold 3D relief skull, dark velvet shoulders, chunky camo-bark marbled forewings (charcoal, espresso, burnt russet, ochre, wavy pale-buff fascia + crisp cream discal dot, golden-buff underside), radiant golden-saffron hindwings with 2 jagged charcoal chevron bands, and gold/charcoal ringed abdomen with a sleek velvety **black dorsal line**.
  2. **`textures/entity/deaths_head_hawk_moth_midnight.png`** — **Midnight Obsidian** (rare melanic morph): ghostly bleached-ivory 3D relief skull, pitch-obsidian fur, moonlit charcoal-ash & burnt-copper forewings, fiery burnt-amber hindwings with jet-black chevrons, and amber/obsidian ringed abdomen with jet-black dorsal line.
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/deaths_head_hawk_moth.animation.json`
- **Body Plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/deaths_head_hawk_moth.json` (registered in `body_plans/index.json`)

---

## 11 Verified Animation Clips (`blend = 4` ticks)

| Clip | Length | Loop | Ground / Air | Behavior & Gameplay Wiring |
|---|---|---|---|---|
| `idle_perch` | `3.20 s` | `loop` | Grounded (`y=0`) | Camouflaged A-frame delta cloak hiding yellow hindwings & showcasing 100% of the 3D thorax skull; breathing pump & alert antenna sweeps (works on flat ground or clinging vertically to tree trunks!). |
| `walk` | `1.00 s` | `loop` | Grounded (`y=0`) | Exact `0.00 px` slide 6-leg alternating tripod bark crawl (**`0.0609 b/s`** / `6.50 px/s`) with folded delta wings & probing antennae. |
| `threat_squeak_in` | `0.45 s` | `hold` | Grounded (`y=0`) | Explosive wing-snap opening the delta cloak from `idle_perch(0)` into `threat_squeak(0)` to suddenly flash the yellow hindwings. |
| `threat_squeak` | `1.60 s` | `loop` | Grounded (`y=0`) | Signature *Acherontia atropos* startle display: 2 rapid high-frequency wing-shiver flashes, subtle 3D skull heave, and bee-striped abdomen squeak pump (pair with subtle high-pitched squeak SFX!). |
| `threat_squeak_out` | `0.45 s` | `hold` | Grounded (`y=0`) | Graceful re-folding from `threat_squeak(0)` back into the camouflaged delta cloak at `idle_perch(0)`. |
| `takeoff` | `0.85 s` | `hold` | Ground → Air | Launch crouch, delta cloak unfold, and 2 coupled power strokes lifting off `y = 0` while all 6 legs tuck smoothly into `hover_fly(0)`. |
| `hover_fly` | `0.36 s` | `loop` | Airborne | **Sphingidae hummingbird hover:** frenulum-coupled in-phase (`10°` hindwing lag) figure-8 strokes with crisp `tanh` pronation/supination & outer-wingtip whip, steep `18°` nose-up pitch, gimbal-stabilized head, and tucked furry legs. |
| `feed_sip` | `1.44 s` | `loop` | Airborne | 4 exact continuous `hover_fly` cycles leaning gently forward while **uncurling the 3-bone coiled proboscis straight out** to sip nectar or raid beehives! |
| `cruise_fly` | `0.34 s` | `loop` | Airborne | Streamlined fast nocturnal migration flight (`4.5°` nose-down pitch, slipstreamed antennae, swept-back coupled wingbeats). |
| `land` | `0.80 s` | `hold` | Air → Ground | Nose-up braking flare from `hover_fly(0)`, 6-leg landing gear deploy onto exact `y = 0`, and graceful delta cloak fold back into `idle_perch(0)`. |
| `death` | `0.80 s` | `hold` | Grounded (`y=0`) | Clean inward leg curl & slack asymmetric wings settling safely with `0.00 px` below `y = 0.000`. |

### Verified Switch Graph (`0/15` switches flagged at `blend = 4` ticks)
- `idle_perch <-> walk`
- `idle_perch -> threat_squeak_in -> threat_squeak -> threat_squeak_out -> idle_perch`
- `idle_perch -> takeoff -> hover_fly`
- `hover_fly <-> feed_sip`
- `hover_fly <-> cruise_fly`
- `hover_fly -> land -> idle_perch`
- `idle_perch -> death`

---

## Verification Checklist
- [x] `body_plan.py check`: **`deaths_head_hawk_moth: OK`** (`46/46 OK`)
- [x] `clip_check.py deaths_head_hawk_moth "*" --switches --fresh`: **`0 of 11` clips flagged, `0 of 15` clip changes flagged, `0.00 px` ground clipping**
- [x] `game_faces=True`, `0` face clashes, `268/300` boxes, `40` bones, exact `minY = 0.0000 px`
- [x] Stages 1–4 (Plain 3D Shape, 32-Cube 3D Relief Skull & Detail, 2 Pixel-Art Coats w/ Black Dorsal Stripe, and 11-Clip 60 FPS Animation Suite) visually verified and approved by user in live interactive 3D WebGL sidebar viewers
