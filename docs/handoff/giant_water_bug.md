# Handoff Card: African Giant Water Bug (`antcolonies:giant_water_bug`)

- **Status:** User-Approved & Offline Verified (`0/15` clips, `0/22` switches flagged, `body_plan.py check` 50/50 OK) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged`
- **Species:** *Lethocerus cordofanus* (African Giant Water Bug / "Toe-Biter" / "Electric Light Bug")
- **Ecosystem Role:** Apex aquatic ambush insect of still/slow savanna pans, oxbows, and riverbanks — hangs head-down at the surface breathing through twin retractable tail siphons (`hang_breathe`), snaps passing **Bullfrog Tadpoles**, **River Barbs**, **Tilapia fry**, **young Froglets**, **River Snails**, and **Spent Mayflies** into its raptorial claws (`strike` → `hold_feed`), rows through water with synchronized twin setae-fringed oars (`swim` / `swim_fast`), crawls clumsily onto banks (`crawl`), freezes as a dead leaf when startled (`play_dead_*`), delivers a painful toe-biter jab if stepped on or cornered (`bite`), and buzzes out on dusk/night dispersal flights toward bright light (`takeoff` → `fly` → `land`).
- **Generators:** `tools/giant_water_bug_models.py` (33-bone sculpted geometry + 2 lossless `512×512` RGBA pixel-art coats), `tools/giant_water_bug_anims.py` (15-clip animation suite + body plan + game exporter)
- **Visual Reference:** Built strictly from real macro & field photos (no AI image) — *Belostomatidae* dorsal proportions & pronotum/scutellum/X-wing geometry (Wikipedia/Lichen Labs), 8× head/rostrum macro (Lichen Labs), open 4-wing specimen with amber dorsal tergites (UF/IFAS EENY-301), and real *Lethocerus cordofanus* African color morphs (Wikimedia Commons `Category:Lethocerus_cordofanus`, Tanzania & Zambia).

---

## Scale, Hitbox & Renderer Notes
- **Scale:** `MODEL_SCALE = 0.160f` (`1 model px = 0.0100 blocks`, `100.0 px = 1.0 real block`)
  - **Core oval hull:** `~0.506 × 0.217 × 0.079 blocks` (`50.6 × 21.7 × 7.9 px`, `2.33:1` L:W ratio)
  - **Full predator reach:** `~0.616 blocks` (`61.6 px` including forward raptorial claws & tail siphons)
  - **Grounded stance span:** `~0.445 blocks` (`44.5 px` across splayed swimming oars, exact `y = 0.000`)
  - **Open 4-wing flight span:** `~0.765 blocks` (`76.5 px` tip-to-tip milky fan hindwings)
- **Suggested Hitbox:** `0.55 × 0.22` (or `0.50 × 0.22` in water/land; `visible_bounds` in geo: `0.95 × 0.55`)
- **Renderer Note (IMPORTANT):** Both textures are **`512×512` RGBA** with semi-translucent milky-pearl hindwing membranes (`alpha ~ 155–225`), opaque structural veins/spars, and 2-tier golden alpha-cutout swimming-oar setae fringes. Render with **`RenderType.entityTranslucent(texture)`** so both the translucent veined hindwings and the thin golden paddle combs render cleanly from above and below.

---

## Shared-Geo Assets (`game_faces=True`, `0` clashes, `248/300` boxes, `33` bones)

- **Geometry:** `savanna/src/main/resources/assets/antcolonies/geo/entity/giant_water_bug.geo.json`
  - **Body & Head:** Hydrofoil flat-oval hull with checkered alternating connexivum rim, sculpted segmented ventral sternites, **hidden burnt-amber dorsal tergites** (100% concealed under closed hemelytra at rest, revealed in flight!), trapezoidal pronotum with transverse furrow, midline crease & pale flared lateral flange, bossed dark/pale-corner triangular scutellum, bulging obsidian-mahogany kidney eyes with orbital rims & tucked sub-ocular antennae, and a **hinged 2-bone amber piercing rostrum** (`rostrum_base` + `rostrum_tip`, folded under chin at rest, swinging forward to stab during `strike`, `hold_feed`, and `bite`).
  - **Raptorial Forelegs & Swimming Oars:** Mantis-class raptorial Pair I (`leg_{l,r}1_*`) with massive flattened-oval femora, recessed switchblade clasping groove flanked by raised lips, serrated sickle tibia, and hooked tarsal claw; broad flattened paddle-blade Pair II/III oars (`leg_{l,r}{2,3}_*`) with 2-tier golden setae fringes.
  - **4-Wing Stack & Snorkels:** X-crossing overlapping leathery hemelytra (`forewing_{l,r}`) with costal beading & parallel membrane veins; 2-bone pleated milky-translucent fan hindwings (`hindwing_{l,r}_{in,out}`, stowed 100% invisibly under closed hemelytra at rest); twin retractable posterior breathing straps (`siphon_l`, `siphon_r`).
- **2 Shared-Geo `512×512` RGBA Coats (pick randomly on spawn):**
  1. **`textures/entity/giant_water_bug.png`** — **Dead-Leaf Olive-Tan** (Common, ~65%): mottled khaki-olive & umber sunken-leaf camo, twin pale tawny pronotum stripes, dark scutellum with ochre corners, banded sandy-tan legs, glowing amber beak tip, and milky veined hindwings.
  2. **`textures/entity/giant_water_bug_mahogany.png`** — **Dark River Mahogany** (Uncommon, ~35%, Tanzania morph): wet-peat dark mahogany & burnished bronze armor, russet pronotum streaks, smoky obsidian wingtips, chestnut leg bands, and bright amber beak tip.
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/giant_water_bug.animation.json`
- **Body Plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/giant_water_bug.json` (registered in `body_plans/index.json`)

---

## Universal Prey-Capture Architecture (`prey_socket`, Option A — User-Approved)

Rather than authoring separate two-animal duet files for every aquatic prey species, the rig includes a dedicated empty anchor bone **`prey_socket`** (`parent: "body"`, rest pivot `[0.0, 3.7, -29.2]` px = `[0.000, +0.037, -0.292]` blocks at `MODEL_SCALE = 0.160f`) positioned right inside the raptorial foreleg claw cradle directly in front of the hinged amber rostrum tip.

- **How Java wires predation (works on ALL small aquatic prey at any body pitch):**
  1. Trigger **`strike`** (`0.45 s`, `hold`) when prey enters ambush reach from `hang_breathe` or `swim`.
  2. At the **`hold` timeline event (tick `4` / `0.20 s`)**, lock the prey entity onto the bug's live `prey_socket` world transform (e.g., via `MoveRider` / bone-socket mount) and transition smoothly into **`hold_feed`** (`2.40 s`, `loop`).
  3. While held, play the prey's existing **`struggle`** (or `held`) clip — **`TadpoleEntity`** (`STRUGGLE`), **`BarbEntity`** (`STRUGGLE` / `HELD`), and **`TilapiaEntity`** fry (`HELD`) already have these clips in Java, and any future small aquatic prey (**young Froglets**, **River Snails**, **Spent Mayflies**) automatically works the same way!
  4. Because `prey_socket` is parented to `body`, the held prey tracks head-down `hang_breathe`, `strike` recoil, `hold_feed` current sway, and submerged swimming automatically at any pitch angle.

---

## 15 Verified Animation Clips (`blend = 6` ticks)

| Clip | Length | Loop | Medium / Ground | Timeline Events | Behavior & Gameplay Wiring |
|---|---|---|---|---|---|
| `idle` | `2.80 s` | `loop` | Grounded (`y=0`) | — | Calm shore/bank/lamp rest with subtle breathing and alert head/eye scan. |
| `crawl` | `0.90 s` | `loop` | Grounded (`y=0`) | — | Clumsy wide-splayed tripod land/stem waddle (`14.0 px/s` = **`0.140 b/s`**). |
| `hang_breathe` | `3.20 s` | `loop` | Water | — | Iconic head-down (`+28°` pitch) stem ambush at surface: twin tail siphons extended up, raptorial forelegs cocked open ready to snap. |
| `swim` | `0.70 s` | `loop` | Water | — | Synchronized Belostomatidae twin-oar rowing (`l2/r2` + `l3/r3` power stroke & feathered recovery), raptorial arms streamlined forward. |
| `swim_fast` | `0.40 s` | `loop` | Water | — | High-cadence power-rowing chase or escape dart strokes. |
| `strike` | `0.45 s` | `hold` | Water | `0.20 s` (tick `4`): `hold` | Lightning raptorial clamp + forward amber rostrum stab, settling cleanly into `hold_feed(0)`. |
| `hold_feed` | `2.40 s` | `loop` | Water | — | Raptorial claws locked around `prey_socket` with pulsing rostrum feeding & gentle underwater current sway. |
| `bite` | `0.70 s` | `hold` | Grounded (`y=0`) | `0.30 s` (tick `6`): `hit` | Defensive "toe-biter" threat rear-up and sharp forward needle-beak jab (when player steps on or corners it on land/shallows). |
| `play_dead_in` | `0.50 s` | `hold` | Grounded (`y=0`) | — | Startled tuck into dead-leaf thanatosis freeze. |
| `play_dead` | `2.00 s` | `loop` | Grounded (`y=0`) | — | Rock-still sunken dead-leaf freeze: all 6 legs tucked flush against oval hull, siphons retracted. |
| `play_dead_out` | `0.60 s` | `hold` | Grounded (`y=0`) | — | Cautious leg-test twitch and unfold smoothly back to `idle(0)`. |
| `takeoff` | `0.90 s` | `hold` | Ground → Air | — | Sequenced zero-clip dome-V hemelytra lift **first** → broad milky fan hindwings unfurl cleanly behind/below → buzzing lift into `fly(0)`. |
| `fly` | `0.35 s` | `loop` | Airborne | — | Heavy "electric light bug" night dispersal cruise: open dome-V hemelytra revealing bright amber tergites, rapid blurred fan strokes, dangling oars. |
| `land` | `0.85 s` | `hold` | Air → Ground | — | Braking flare → 6-leg shore thump → hindwings pleat first → hemelytra snap cleanly shut over amber back into `idle(0)`. |
| `death` | `0.80 s` | `hold` | Grounded (`y=0`) | — | Limp inward leg curl settling cleanly above `y = 0.000`. |

### Verified Switch Graph (`0/22` switches flagged at `blend = 6` ticks)
- **Land:** `idle <-> crawl`, `idle <-> bite`, `idle -> play_dead_in -> play_dead -> play_dead_out -> idle`, `idle -> death`
- **Flight:** `idle -> takeoff -> fly -> land -> idle`
- **Water & Predation:** `hang_breathe <-> swim <-> swim_fast`, `hang_breathe -> strike -> hold_feed`, `swim -> strike -> hold_feed`, `hold_feed -> swim`, `hold_feed -> hang_breathe`

---

## Verification Checklist
- [x] `body_plan.py check`: **`giant_water_bug: OK`** (`50/50 OK`)
- [x] `clip_check.py giant_water_bug "*" --switches --fresh`: **`0 of 15` clips flagged, `0 of 22` clip changes flagged**
- [x] `game_faces=True`, `0` face clashes, `248/300` boxes, `33` bones, `minY = 0.000 px`, `0` amber tergite peek at rest
- [x] Both `512×512` RGBA coats, all 15 clips, `▶ Ambush Hunt` / `▶ Flight Cycle` chains, and live `prey_socket` Tadpole & River Barb cradle visually verified and approved by user in interactive 3D WebGL sidebar viewer
