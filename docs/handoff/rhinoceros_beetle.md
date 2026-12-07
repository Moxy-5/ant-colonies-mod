# Handoff Card: Savanna Rhinoceros Beetle (`antcolonies:rhinoceros_beetle`)

- **Status:** User-Approved & Offline Verified (`0/8` clips, `0/11` switches flagged on BOTH Male & Hornless Female; `body_plan.py check` OK; `0.0 px` ground dip across all clips; zero-clip origami-pleat flight) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged` | **Batch:** Prey Batch 2 (#4 of 4 — completes Prey Batch 2!)
- **Ecosystem Role:** Dusk/night armored scarab tank (*Oryctes boas*) foraging around fallen sycamore figs, rotting acacia wood, and damp mulch — trundles steadily on zero-slide 6-leg tripod gait (`walk`), bulldozes & scrapes soil/wood with its 3-tooth fore-tibiae and horn (`dig_push`), braces all 6 legs to heave ants or rivals skyward with an explosive upward horn flip (`horn_threat`), and takes off in heavy buzzing flight (`takeoff` -> `fly` -> `land`) to clear ledges or relocate between trees. Feeds King Baboon tarantulas, scorpions, meerkats, and bushbabies.
- **Generators:** `tools/rhinoceros_beetle_models.py` (33-bone shared Male/Female geometry + 2 coats × 2 forms lossless `512×512` RGBA painter), `tools/rhinoceros_beetle_anims.py` (8-clip shared animation suite + zero-slide tripod walk + sequenced zero-clip flight + game exporter), `tools/rhinoceros_beetle_viewer.py` (Z-buffered UV self-check renderer & sidebar viewer builder)

---

## Scale, Hitbox, Variants & Renderer Notes
- **Scale:** `MODEL_SCALE = 0.160f` (`1 model px = 0.010 blocks`, `100 px = 1 block`)
  - **Male (Horned) length:** `~0.403 blocks` (`40.3 px` incl. sweeping curved cephalic horn) | **Height:** `~0.256 blocks` (`25.6 px` to horn tip)
  - **Female (Hornless) length:** `~0.351 blocks` (`35.1 px` brow tubercle to rump) | **Height:** `~0.213 blocks` (`21.3 px` to dome crown)
  - **Leg stance width:** `~0.333 blocks` | **Open wing span:** `~0.676 blocks` (`67.6 px` tip-to-tip in `takeoff` / `fly`)
- **Suggested Hitbox:** `0.42 × 0.28`
- **Renderer Note (IMPORTANT):** Render with **`RenderType.entityCutoutNoCull(texture)`**! Both the 2-tier jagged golden ventral setae fringe skirt (`setae_outer` / `setae_inner`) and the curved veined almond-leaf hindwings (`wing_{l,r}_inner` / `wing_{l,r}_outer`) are single-card alpha-cutout textures that must be visible from both sides with crisp cutout edges.
- **Important GeckoLib Scale Channel Note:** `wing_l_inner`, `wing_l_outer`, `wing_r_inner`, and `wing_r_outer` animate bone `scale` (`[0.36, 1.0, 0.24]` / `[0.22, 1.0, 0.22]` origami-pleated invisibly inside the closed elytra dome on grounded clips ↔ `[1.0, 1.0, 1.0]` full broad almond-leaf span in open air). Standard GeckoLib 4 `GeoEntityRenderer` applies bone scale automatically.

---

## Sexual Dimorphism & Coat Assets (`game_faces=True`, `0` clashes, `33` shared bones)
Both forms share the **exact same 33-bone skeleton** (Female keeps the `horn` bone as a stout *Oryctes boas* brow tubercle) and share **one single animation file** (`rhinoceros_beetle.animation.json`):

- **Geometries (`geo/entity/`):**
  1. **`rhinoceros_beetle.geo.json`** — **Male (Horned)** (`188/300` boxes): sweeping curved cephalic horn with beveled front keel, backward-hooked apex, armored base collar & sharpened inner basal spur, plus concave peaked pronotum scoop ridge (sealed solid inside, zero hollow gap).
  2. **`rhinoceros_beetle_female.geo.json`** — **Female (Hornless)** (`176/300` boxes): smooth rounded armored pronotum dome + stout brow tubercle.
- **4 Lossless `512×512` RGBA Cutout Textures (`textures/entity/`):**
  - **Classic Savanna Mahogany (Common):**
    - `rhinoceros_beetle.png` (Male) & `rhinoceros_beetle_female.png` (Female) — glossy oxblood-to-cherry-mahogany vaulted elytra with subtle longitudinal striae & soft glossy dome sheen, sleek roasted-espresso pronotum/head/horn/legs, dark recessed eyes w/ crisp white catchlight, warm terracotta-amber lamellate antenna clubs, shaggy 2-tier golden-straw ventral setae fringe, gleaming 5-ring copper-bronze dorsal tergites, and warm veined honey-parchment hindwings.
  - **Rare Midnight Obsidian (Uncommon/Rare variant, e.g., ~15–20% spawn chance):**
    - `rhinoceros_beetle_obsidian.png` (Male) & `rhinoceros_beetle_female_obsidian.png` (Female) — lacquered volcanic ebony-indigo elytra with a cool moonlight sheen, sleek charcoal-steel pronotum/head/horn/legs, burnt-copper antenna clubs, antique amber-gold setae fringe, gunmetal dorsal tergites, and smoky veined parchment hindwings.
- **Shared Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/rhinoceros_beetle.animation.json`
- **Body Plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/rhinoceros_beetle.json` (registered in `body_plans/index.json`)

---

## 8 Shared Verified Animation Clips (`blend = 4` ticks)

| Clip | Length | Loop | Ground / Air | Behavior & Gameplay Wiring |
|---|---|---|---|---|
| `idle` | `2.80 s` | `loop` | Grounded (`y=0`) | Heavy armored breathing, subtle pronotum/horn poise, alternating 3-bead antenna sniffing; wings 100% invisibly stowed inside closed dome. |
| `walk` | `0.80 s` | `loop` | Grounded (`y=0`) | Zero-slide 6-leg alternating tripod tank trundle (**`0.160 b/s`** / `16.0 px/s`) with heavy shoulder roll & stabilized horn. |
| `dig_push` | `1.80 s` | `loop` | Grounded (`y=0`) | Nose-down bulldozing scoop around fallen figs/rotting wood with alternating 3-tooth fore-tibia soil scraping & raised antennae. |
| `horn_threat` | `1.30 s` | `hold` | Grounded (`y=0`) | Braced catapult crouch into explosive upward **horn toss/flip** (**hit / knockback apex at `0.62 s` = tick `12`**) settling smoothly back to `idle(0)`. |
| `takeoff` | `0.90 s` | `hold` | Ground → Air | Strictly sequenced zero-clip liftoff: twin mahogany elytra arch HIGH & WIDE into dome-V canopies *first* (`0–34%`) → broad veined wings sweep out & unfurl in open air (`31–60%`) → liftoff & leg tuck seamlessly into `fly(0)`. |
| `fly` | `0.40 s` | `loop` | Airborne | Heavy `22°` nose-up humming scarab flight; broad veined almond-leaf wings beat strictly below the raised twin-dome canopy with aeroelastic tip flex & tucked legs beneath the setae fringe. |
| `land` | `0.90 s` | `hold` | Air → Ground | Exact smooth reverse: cushioned 6-leg touchdown onto `y = 0` → wings fold/pleat in open air while canopy stays open → elytra close flush into `idle(0)`. |
| `death` | `0.85 s` | `hold` | Grounded (`y=0`) | Heavy armored sternum settle with all 6 fossorial legs curled cleanly above `y = 0.000`. |

### Verified Switch Graph (`0/11` switches flagged at `blend = 4` ticks)
- `idle <-> walk`
- `idle <-> dig_push`
- `idle <-> horn_threat`
- `idle -> takeoff -> fly -> land -> idle`
- `idle -> death`

*(Note: Like Savanna Locust and Death's-Head Hawk Moth, Rhinoceros Beetle flies over 1-block ledges rather than using vertical block-climb moves.)*

---

## Verification Checklist
- [x] `body_plan.py check`: **`rhinoceros_beetle: OK`** (`48/48 OK`)
- [x] `clip_check.py rhinoceros_beetle "*" --switches --fresh` (Male): **`0 of 8` clips flagged, `0 of 11` clip changes flagged**, **`nothing`** inside the ground on every clip
- [x] `clip_check.py rhinoceros_beetle "*" --model rhinoceros_beetle_female --switches --fresh` (Female): **`0 of 8` clips flagged, `0 of 11` clip changes flagged**
- [x] `game_faces=True`, `0` face clashes, solid sealed pronotum/head interior, exact `minY = -0.0008 px`
- [x] Visually verified across all 8 animation panels & approved by user across both sexes and both coats in live interactive 3D UV-textured WebGL sidebar viewer
