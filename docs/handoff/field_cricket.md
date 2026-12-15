# Handoff Card: African Field Cricket (`antcolonies:field_cricket`)

- **Status:** User-Approved & Offline Verified (`0/16` clips, `0/24` switches flagged on Male & Female, `body_plan.py check` OK, `inside the ground: nothing` on all clips) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged` | **Plan & Request:** `docs/plans/singing-insects.md`, `docs/handoff/singing_insects_request.md`
- **Ecosystem Role:** Calm dusk/evening savanna grass & burrow singer (distinctly non-spiky & cute compared to `armored_ground_cricket`) — waves its long whip feelers & tasting 2-segment maxillary palps (`idle`), grooms both front feet (`groom`/`groom_right`) and both antennae (`groom_antenna`/`groom_antenna_right`), nibbles grass/seeds (`eat`), raises its ridged male tegmina to ~45° for its evening chirp (`call_in` → `call` → `call_out`, driving `sounds/ambient/thornveld/cricket1..3.ogg`), freezes flat when startled (`hush`), slips head-first into grass/burrow cover (`slip_in`) before cautiously peeking back out (`peek`), scuttles (`walk`) or launches a ~1-block escape hop (`hop`), and hangs limp when carried by the King Baboon Spider (`in_fangs`).
- **Inspiration Reference:** `references/inspiration/field_cricket.jpg` (+ real *Tettigonia* grooming reference)
- **Generators:** `tools/field_cricket_models.py` (39-bone shared-atlas Male & Female geometry w/ 2-segment maxillary palps + 2 `256×256` opaque RGB coats), `tools/field_cricket_anims.py` (16-clip suite incl. bilateral foot & springy-physics antenna grooming + game exporter)

---

## Scale, Hitbox, Budget & Renderer Notes
- **Scale:** `MODEL_SCALE = 0.132f` (`1 model px = 0.00825 blocks`, `121.21 px = 1 block`)
  - **Body length:** **`~0.213 blocks`** (`25.8 px` brow to abdomen tip; `~0.35 b` incl. upward-arching 3-segment whip antennae)
  - **Towering jumping-knee height:** `~0.115 blocks` (`13.9 px` from exact `y = 0.000` feet)
- **Suggested Hitbox:** `0.24 × 0.16`
- **Swarm/Chorus Budget:** Compact **`65` Male / `66` Female cubes** across `39` bones and **`256×256` 100% opaque RGB atlas** — multiple evening crickets near a player are super cheap to render.
- **Renderer Note:** Both textures are **`256×256` 100% solid opaque RGB PNGs** — standard **`RenderType.entitySolid(texture)`** or **`RenderType.entityCutoutNoCull(texture)`** renders cleanly with zero alpha-sorting cost.
- **GeckoLib Scale Channel Note:** `groom_antenna` and `groom_antenna_right` smoothly animate `leg_l1_tibia` / `leg_r1_tibia` `scale` (`[1.0, 1.0, 1.0]` → `[1.45, 1.0, 1.0]` → `[1.0, 1.0, 1.0]`) so the front leg hooks directly over the antenna shaft and pushes it cleanly down into the curling palps & chewing mandibles. Standard GeckoLib 4 `GeoEntityRenderer` applies bone scale automatically.

---

## Shared-Atlas Assets (`game_faces=True`, `0` clashes, `39` bones)
- **Male Geometry (`65` cubes):** `savanna/src/main/resources/assets/antcolonies/geo/entity/field_cricket.geo.json`
  - Rounded glossy cricket head with bright bead eyes, sculpted labrum, paired articulated `mandible_l`/`mandible_r`, **2-segment articulated maxillary palps (`palp_l1`, `palp_l2`, `palp_r1`, `palp_r2`)**, graceful upward-arching 3-segment whip antennae (`~26.9 px` > body length), convex ridged harp tegmina (`wing_l`/`wing_r`) with twin pale shoulder spots, ochre-and-espresso banded abdomen, twin tail cerci, and towering chamfered jumping hind legs with 4 tidy pale cream tibial spurs per leg.
- **Female Geometry (`66` cubes):** `savanna/src/main/resources/assets/antcolonies/geo/entity/field_cricket_female.geo.json`
  - Shares exact UV atlas & skeleton; sleeker veined tegmina + long straight ovipositor needle between the tail cerci.
- **2 Shared-Atlas `256×256` Opaque RGB Coats (shared by both Male & Female geos):**
  1. **`textures/entity/field_cricket.png`** — **Savanna Walnut & Amber** *(default, turnaround-sheet coat)*: rich dark-walnut head & pronotum, warm mahogany ridged tegmina with golden shoulder spots, amber-ochre & espresso banded abdomen, warm umber legs w/ cream tibial spurs.
  2. **`textures/entity/field_cricket_ebony.png`** — **Classic Two-Spotted Ebony**: glossy midnight-obsidian *Gryllus bimaculatus* morph with crisp pale-yellow twin wing-base spots & charcoal legs.
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/field_cricket.animation.json`
- **Body Plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/field_cricket.json` (registered in `body_plans/index.json`)

---

## 16 Verified Animation Clips (`blend = 4` ticks)

| Clip | Length | Loop | Ground / Air | Marks & Gameplay Wiring |
|---|---|---|---|---|
| `idle` | `3.00 s` | `loop` | Grounded (`y=0`) | Calm evening breathing, upward-arching whip waves & curious alternating 2-segment palp wiggles. |
| `groom` | `2.20 s` | `hold` | Grounded (`y=0`) | **Left Foot Groom:** thorax sits back tall, chin tucks down & left, `leg_l1` elbows wide outside the cheek (0 head clip) and folds cleanly between both curling palps & chewing jaws. |
| `groom_right` | `2.20 s` | `hold` | Grounded (`y=0`) | **Right Foot Groom:** exact bilateral mirror of `groom` (`leg_r1`) — randomly alternate `groom` & `groom_right` during idle! |
| `groom_antenna` | `2.90 s` | `hold` | Grounded (`y=0`) | **Left Antenna Groom:** stretched `leg_l1` hooks over `antenna_l1` and pushes it deeply (`+78°`) straight between both curling palps & jaws → taut fishing-rod bow w/ chewing quiver while head pulls feeler through → damped harmonic whip *twang* on release! |
| `groom_antenna_right` | `2.90 s` | `hold` | Grounded (`y=0`) | **Right Antenna Groom:** exact bilateral mirror of `groom_antenna` (`leg_r1` + `antenna_r`) — randomly alternate with `groom_antenna` & foot grooms! |
| `walk` | `0.72 s` | `loop` | Grounded (`y=0`) | Zero-slide 6-leg alternating tripod scuttle (**`10.50 px/s` = `0.0866 b/s`**) with palps tapping ahead. |
| `hop` | `0.80 s` | `hold` | Gnd → Air → Gnd | **Marks `"0.20": "kick_off"`, `"0.60": "land"`** — Coils jumping hind knees, launches a ~1-block escape hop, cushions touchdown into `idle(0)`. |
| `call_in` | `0.35 s` | `hold` | Grounded (`y=0`) | Smoothly raises male ridged tegmina up to ~45° ready to chirp. |
| `call` | `0.80 s` | `loop` | Grounded (`y=0`) | **Mark `"0": "call_loop 0.80"`** — Evening chirp: tegmina held ~45° rubbing rapidly side-to-side while body stays still (`cricket1..3.ogg`). |
| `call_out` | `0.35 s` | `hold` | Grounded (`y=0`) | Smoothly folds tegmina flat back over the banded abdomen. |
| `hush` | `0.65 s` | `hold` | Grounded (`y=0`) | Startled silence: drops low, freezes flat, sweeps whips back & tucks palps up under chin. |
| `slip_in` | `0.75 s` | `hold` | Grounded (`y=0`) | Low hunched head-first hurried scuttle into grass/burrow cover with whips & palps tucked safe. |
| `peek` | `1.10 s` | `hold` | Grounded (`y=0`) | Cautious emergence feelers-first from cover with curious palp drumming before rising cleanly to `idle(0)`. |
| `eat` | `1.80 s` | `loop` | Grounded (`y=0`) | Grass/seed nibbling with both 2-segment palps actively scooping & tucking food into scissoring mandibles. |
| `in_fangs` | `1.00 s` | `loop` | Airborne | Limp dangling carried pose matching `armored_ground_cricket` for the King Baboon Spider's fangs. |
| `death` | `0.75 s` | `hold` | Grounded (`y=0`) | Clean inward leg curl & tucked palps safely above `y = 0.000`. |

### Verified Switch Graph (`0/24` switches flagged at `blend = 4` ticks)
- `idle <-> walk`
- `idle <-> groom`, `idle <-> groom_right`, `idle <-> groom_antenna`, `idle <-> groom_antenna_right`
- `idle <-> eat`, `idle <-> hop`
- `idle -> call_in -> call -> call_out -> idle`
- `idle -> hush -> peek -> idle` & `hush -> slip_in -> peek -> idle` *(route recovery from `hush`/`slip_in` through `peek` for silky 0-snap blends)*
- `idle -> death`

---

## Verification Checklist
- [x] `body_plan.py check field_cricket`: **OK**
- [x] `clip_check.py field_cricket "*" --switches --fresh` (Male): **`0 of 16` clips flagged, `0 of 24` switches flagged**, `inside the ground: nothing` on every clip
- [x] `clip_check.py field_cricket "*" --model field_cricket_female --switches --fresh` (Female): **`0 of 16` clips flagged, `0 of 24` switches flagged**, `inside the ground: nothing` on every clip
- [x] `game_faces=True`, `0` face clashes, `65m / 66f` boxes, `39` bones (incl. 2-segment maxillary palps), exact `y = 0.000`, verified zero head-clip across all grooming clips, approved by user in live 3D WebGL viewer
