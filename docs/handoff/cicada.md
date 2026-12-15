# Handoff Card: African Bark Cicada (`antcolonies:cicada`)

- **Status:** User-Approved & Offline Verified (`0/13` clips, `0/20` switches flagged on Male & Female, `body_plan.py check` OK, `inside the ground: nothing` on all clips) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged` | **Plan & Request:** `docs/plans/singing-insects.md`, `docs/handoff/singing_insects_request.md`
- **Ecosystem Role:** Daytime savanna trunk singer — clings camouflaged head-up on acacia/mopane/leadwood bark (`perch`), raises its body and pumps its abdomen/opercula in midday chorus (`sing_in` → `sing` → `sing_out`, driving `sounds/ambient/thornveld/cicada1..2.ogg`), drinks sap with its hinged rostrum (`feed`), sidles stealthily around trunks to hide behind bark when approached (`sidle_left`/`sidle_right`) or climbs (`climb`), bursts off with a startled buzz (`squawk` → `takeoff` → `fly` → `land`).
- **Inspiration Reference:** `references/inspiration/cicada.jpg`
- **Generators:** `tools/cicada_models.py` (34-bone shared-atlas Male & Female geometry + 2 `512×256` RGBA coats), `tools/cicada_anims.py` (13-clip bark-perch, chorus, sidle, climb & flight suite + game exporter)

---

## Scale, Hitbox, Budget & Renderer Notes
- **Scale:** `MODEL_SCALE = 0.145f` (`1 model px = 0.0090625 blocks`, `110.34 px = 1 block`)
  - **Folded body length:** **`~0.301 blocks`** (`33.2 px` brow to folded roof-tent wingtips)
  - **Open 4-wing span:** **`~0.508 blocks`** (`56.1 px` tip-to-tip in `fly`)
- **Suggested Hitbox:** `0.30 × 0.18` (flat against bark surface when perched)
- **Swarm/Chorus Budget:** Ultra-light **`61` Male / `60` Female cubes** across `34` bones so several singing cicadas on one trunk cost almost nothing.
- **Renderer Note (REQUIRED):** Use **`RenderType.entityTranslucent(texture)`** (both coats are `512×256` RGBA PNGs with alpha-carved translucent veined glass wing membranes).
- **Bark Surface Convention:** All grounded clips are authored with the feet planted cleanly on the `y = 0` plane (`head` toward `-Z`). Rotate the entity onto the vertical trunk face (head up, feet flush against the bark, same convention as `deaths_head_hawk_moth` `idle_perch`).

---

## Shared-Atlas Assets (`game_faces=True`, `0` clashes, `34` bones)
- **Male Geometry (`61` cubes):** `savanna/src/main/resources/assets/antcolonies/geo/entity/cicada.geo.json`
  - Broad blunt head with glowing wide-set compound eyes, 3 dorsal jewel ocelli, short whisker antennae, hinged sap-feeding `rostrum`, thickened digging/clinging fore-femora, roof-tent alpha-carved fore/hindwings, and articulated ventral male sound plates (`operculum_l`, `operculum_r`).
- **Female Geometry (`60` cubes):** `savanna/src/main/resources/assets/antcolonies/geo/entity/cicada_female.geo.json`
  - Shares exact UV atlas & skeleton; swaps ventral opercula for a slim tapered tail ovipositor.
- **2 Shared-Atlas `512×256` RGBA Coats (shared by both Male & Female geos):**
  1. **`textures/entity/cicada.png`** — **Savanna Bark Camo** *(default)*: mottled charcoal-brown bark thorax, fiery crimson-red compound eyes, golden-ochre banded abdomen, dark-veined translucent mottled glass wings with warm golden-amber wing shoulders.
  2. **`textures/entity/cicada_amber.png`** — **Sun-Amber Bushveld**: warm golden-olive & sunlit ochre morph with amber-veined translucent glass wings for leafy/sunlit trunks.
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/cicada.animation.json`
- **Body Plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/cicada.json` (registered in `body_plans/index.json`)

---

## 13 Verified Animation Clips (`blend = 4` ticks)

| Clip | Length | Loop | Surface / Air | Marks & Gameplay Wiring |
|---|---|---|---|---|
| `perch` | `3.00 s` | `loop` | Bark (`y=0`) | Calm bark idle: slow breathing, whisker-antenna twitches, subtle front-leg grip shift. |
| `sing_in` | `0.35 s` | `hold` | Bark (`y=0`) | Braces off bark, lifts abdomen, hinges male ventral opercula open, raises roof wings slightly. |
| `sing` | `1.20 s` | `loop` | Bark (`y=0`) | **Mark `"0": "sing_loop 1.20"`** — Midday chorus: fast 4-pump abdomen piston, flexing ventral sound plates & subtle wing buzz (`cicada1..2.ogg`). |
| `sing_out` | `0.35 s` | `hold` | Bark (`y=0`) | Settles abdomen, closes ventral opercula, tucks roof wings flush back over the abdomen. |
| `climb` | `0.80 s` | `loop` | Bark (`y=0`) | Zero-slide 6-leg alternating tripod bark climb (**`7.50 px/s` = `0.0680 b/s`**). |
| `sidle_left` | `0.85 s` | `loop` | Bark (`y=0`) | Sideways crab-like stealth shuffle left around a trunk (**`4.60 px/s` = `0.0417 b/s`**) while peeking back. |
| `sidle_right` | `0.85 s` | `loop` | Bark (`y=0`) | Sideways crab-like stealth shuffle right around a trunk (**`4.60 px/s` = `0.0417 b/s`**) to slip out of sight. |
| `feed` | `2.40 s` | `loop` | Bark (`y=0`) | Crouches flush to bark and hinges piercing `rostrum` down into the trunk to drink sap. |
| `takeoff` | `0.55 s` | `hold` | Bark → Air | **Mark `"0.25": "lift"`** — Crouches, snaps translucent glass wings open, pushes off bark into `fly(0)`. |
| `fly` | `0.32 s` | `loop` | Airborne | Fast, chunky V-dihedral cicada buzz flight (`0.508 b` open span) with all 6 legs tucked neatly beneath the chest. |
| `land` | `0.65 s` | `hold` | Air → Bark | Nose-up braking flare, 6-leg cushioned bark touchdown, and crisp wing refold back to `perch(0)`. |
| `squawk` | `0.60 s` | `hold` | Bark (`y=0`) | Startled panic buzz burst when grabbed or disturbed: wings half-snap & vibrate rapidly while front legs flail off bark. |
| `death` | `0.75 s` | `hold` | Ground (`y=0`) | Clean grounded curl with slightly ajar roof wings safely above `y = 0.000`. |

### Verified Switch Graph (`0/20` switches flagged at `blend = 4` ticks)
- `perch <-> sing_in -> sing -> sing_out -> perch`
- `perch <-> climb`, `perch <-> sidle_left`, `perch <-> sidle_right`, `perch <-> feed`
- `perch -> takeoff -> fly -> land -> perch`
- `perch -> squawk -> takeoff` / `squawk -> perch`
- `perch -> death`

---

## Verification Checklist
- [x] `body_plan.py check cicada`: **OK**
- [x] `clip_check.py cicada "*" --switches --fresh` (Male): **`0 of 13` clips flagged, `0 of 20` switches flagged**, `inside the ground: nothing` on every clip
- [x] `clip_check.py cicada "*" --model cicada_female --switches --fresh` (Female): **`0 of 13` clips flagged, `0 of 20` switches flagged**, `inside the ground: nothing` on every clip
- [x] `game_faces=True`, `0` face clashes, `61m / 60f` boxes, `34` bones, exact `y = 0.000`, approved by user in live 3D WebGL viewer
