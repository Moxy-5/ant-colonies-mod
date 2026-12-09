# Handoff Card: Savanna Locust (`antcolonies:savanna_locust`)

- **Status:** User-Approved & Offline Verified (`0/9` clips, `0/12` switches flagged, `body_plan.py check` 47/47 OK, zero knee/wing/flight clipping) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged` | **Batch:** Prey Batch 2 (#3 of 4)
- **Ecosystem Role:** Daytime open-savanna grazer & periodic swarm insect — rests camouflaged in grass with vertical roof-tent tegmina (`idle`), forages in zero-slide tripod strides (`walk`) and voraciously nibbles grass/crops (`graze_chomp`), coils low (`jump_charge`) and fires an explosive straight-back hind-leg catapult kick (`jump_launch`) into high-energy 4-wing golden-fan swarm flight (`flutter_fly` / `swarm_glide`), then folds its wings cleanly before landing (`jump_land`). Feeds tarantulas, mantises, chameleons, meerkats, bushbabies, and savanna birds.
- **Generators:** `tools/savanna_locust_models.py` (38-bone swarm-optimized 106-box geometry + 2 lossless `256×256` opaque phase coats), `tools/savanna_locust_anims.py` (9-clip Orthopteran catapult-jump & swarm-flight suite + zero-slide tripod walk + game exporter), `tools/savanna_locust_viewer.py` (Z-buffered UV self-check renderer)

---

## Scale, Hitbox, Swarm Budget & Renderer Notes
- **Scale:** `MODEL_SCALE = 0.145f` (`1 model px = 0.0090625 blocks`, `110.34 px = 1 block`)
  - **Body length:** `~0.30 blocks` (`~33.2 px` brow to folded tegmina tips; `~39.7 px` / `0.360b` incl. forward antennae)
  - **Towering knee height:** `~0.136 blocks` (`15.01 px` from exact `y = 0.000` feet to dark semilunar knee hoods)
  - **Open 4-wing glide span:** `~0.469 blocks` (`51.80 px` tip-to-tip in `flutter_fly` / `swarm_glide`)
- **Suggested Hitbox:** `0.34 × 0.22`
- **Swarm-Optimized Geometry Budget:** Deliberately streamlined from `246` → **`106 / 300` boxes** (`−57%`) and **`256×256` atlas** (`−50%` VRAM) so swarms of **10–30+ locusts** run effortlessly alongside termite colonies (`10` locusts = `1,060` boxes).
- **Renderer Note:** Both textures are **`256×256` 100% solid opaque PNGs** — standard `RenderType.entitySolid(texture)` or `RenderType.entityCutoutNoCull(texture)` renders cleanly with zero alpha-sorting overhead.
- **Important GeckoLib Scale Channel Note:** `hindwing_l`, `hindwing_l_tip`, `hindwing_r`, and `hindwing_r_tip` animate bone `scale` (`[0.76, 0.46, 0.08]` accordion-pleated inside the folded tegmina at rest ↔ `[1.0, 1.0, 1.0]` full fan spread in flight). Standard GeckoLib 4 `GeoEntityRenderer` applies bone scale automatically.

---

## Shared-Geo Assets (`game_faces=True`, `0` clashes, `106/300` boxes, `38` bones)
- **Geometry:** `savanna/src/main/resources/assets/antcolonies/geo/entity/savanna_locust.geo.json`
  - **Hypognathous Helmet-Wedge Head:** Tall upright locust face with painted vertical frontal costa, 3 golden ocelli, 2-tier vertical oval compound eyes, slender palps, articulated chewing `mandible_l`/`mandible_r`, and stout 2-bone banded antennae.
  - **Arched Saddle Pronotum & Tapered Abdomen:** Sculpted high-arched pronotum with raised dorsal median carina keel, painted 3-groove transverse saddle sulci, 3-bone segmented abdomen with painted tympanal ears & spiracles, and twin pointed tail cerci.
  - **Zero-Clip 4-Wing & Jumping-Leg Architecture:** Narrow leathery tegmina (`forewing_{l,r}` + `_tip`) fold cleanly inside `|X| ≤ 1.96 px` while widened jumping hind legs (`leg_l3/r3`) ride cleanly outside (`|X| ≥ 2.01..6.32 px`) with zero wing-leg contact; all 6 knees feature fortified zero-clip hoods + recessed condyles across `0°–150°` bend; jumping hind tibiae carry 3 bold two-tone spines + terminal ankle kick-spur.
- **2 Shared-Geo Real-Life Locust Phases (use Emerald Solitary for lone/small-group locusts and Golden Swarm for gregarious swarm spawns — or let high local density shift them into Golden Swarm!):**
  1. **`textures/entity/savanna_locust.png`** — **Emerald Solitary** (solitarious phase): vibrant savanna grass-emerald chitin, vertical bronze-and-espresso striped eyes, ivory dorsal pronotum keel, olive-mottled tegmina, luminous lemon-chartreuse radiating-vein hindwing fans, deep-olive herringbone thigh chevrons, bronze-trimmed dark knee hoods, and vivid terracotta-coral hind tibiae w/ ivory-base, black-tipped spines.
  2. **`textures/entity/savanna_locust_swarm.png`** — **Golden Swarm** (gregarious plague phase): electric chrome-gold & jet-black armored pronotum saddle, crimson-and-black vertical striped eyes, black sub-ocular cheek stripes, bold black-and-gold dorsal abdomen bars, heavily dark-spotted golden tegmina, blazing chrome-yellow radiating hindwing fans, jet-black herringbone chevrons on gold thighs, and fiery chrome-amber hind tibiae.
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/savanna_locust.animation.json`
- **Body Plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/savanna_locust.json` (registered in `body_plans/index.json`)

---

## 9 Verified Animation Clips (`blend = 4` ticks)

| Clip | Length | Loop | Ground / Air | Behavior & Gameplay Wiring |
|---|---|---|---|---|
| `idle` | `3.00 s` | `loop` | Grounded (`y=0`) | Folded parallel roof-tent tegmina (zero wing-leg clip), rhythmic Orthopteran abdominal breathing pump, alert vertical-eye scan & stout antenna taps. |
| `walk` | `0.84 s` | `loop` | Grounded (`y=0`) | Exact zero-slide 6-leg alternating tripod foraging walk (**`0.0816 b/s`** / `9.00 px/s`) with folded wings & probing antennae. |
| `graze_chomp` | `2.00 s` | `loop` | Grounded (`y=0`) | Savanna grass/crop nibbling: forebody & helmet head dip forward, antennae tap grass blades, and `mandible_l`/`mandible_r` rapidly scissor open & shut. |
| `jump_charge` | `0.40 s` | `hold` | Grounded (`y=0`) | Low spring-loaded catapult crouch coiling all 6 grounded legs & angling nose upward before liftoff. |
| `jump_launch` | `0.65 s` | `hold` | Ground → Air | Zero-clip sequenced takeoff: hind legs drop & kick straight down-and-back below the abdomen *before* all 4 wings burst open cleanly above them into `flutter_fly(0)`. |
| `flutter_fly` | `0.32 s` | `loop` | Airborne | High-energy Orthopteran 4-wing swarm flight: dorsal-biased wingstroke (`+1°..+48°`, `24°` hindwing lag) flying cleanly above horizontally trailing hind legs underneath. |
| `swarm_glide` | `0.80 s` | `loop` | Airborne | Buoyant dihedral V-wing savanna thermal glide (`+19°/+16°`) with subtle wingtip micro-shimmer between flight bursts. |
| `jump_land` | `0.70 s` | `hold` | Air → Ground | Zero-clip sequenced landing: nose-up braking flare folds all 4 wings cleanly into the roof-tent *before* hind knees swing back up for a cushioned `y = 0` touchdown into `idle(0)`. |
| `death` | `0.75 s` | `hold` | Grounded (`y=0`) | Clean inward leg curl & slack slump settling safely with `0.00 px` below `y = 0.000`. |

### Verified Switch Graph (`0/12` switches flagged at `blend = 4` ticks)
- `idle <-> walk`
- `idle <-> graze_chomp`
- `idle -> jump_charge -> jump_launch -> flutter_fly`
- `flutter_fly <-> swarm_glide`
- `flutter_fly -> jump_land -> idle`
- `idle -> death`

---

## Verification Checklist
- [x] `body_plan.py check`: **`savanna_locust: OK`** (`47/47 OK`)
- [x] `clip_check.py savanna_locust "*" --switches --fresh`: **`0 of 9` clips flagged, `0 of 12` clip changes flagged**
- [x] `game_faces=True`, `0` face clashes, **`106/300` swarm-optimized boxes**, `38` bones, exact `minY = -0.0009 px`
- [x] Zero knee-cap clipping (`0°–150°`), zero folded wing-leg clipping (`|X| ≤ 1.96` vs `≥ 2.01`), and zero flight wing-leg clipping (hind legs lowered cleanly beneath dorsal wingstroke) visually verified and approved by user in live interactive 3D WebGL sidebar viewers
