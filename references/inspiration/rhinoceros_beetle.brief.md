# Savanna Rhinoceros Beetle (*Oryctes boas*) — Model Workshop Brief

**Prey Batch 2 (#4 of 4)** (`antcolonies:rhinoceros_beetle`, `savanna`, `six_legged` family).
Inspired by `references/inspiration/rhinoceros_beetle.png` (hero 3/4 savanna pose, Front/Back/Side/Top orthos, 4 close-ups: hooked horn + basal spur, eye + clubbed antenna, glossy mahogany shell highlight, golden ventral setae fringe, plus 5 animation pose thumbnails).

## Approved Scale, Variants & Proportions (User Approved 2026-12-06)
- **In-game scale:** `MODEL_SCALE = 0.160f` (`100` model px = `1.0` real block, `1 model px = 0.0100 blocks`).
- **Overall size (`1.0×` adult):**
  - **Male total length (horn tip to rear elytron):** **`~0.40 blocks`** (`~40.0 px`; `~33.5 px` / `0.335b` body without horn).
  - **Shell dome width:** `~0.204 blocks` (`~20.4 px`); **Leg stance width:** `~0.304 blocks` (`~30.4 px`).
  - **Height:** `~0.215 blocks` (`~21.5 px`) at vaulted elytra dome, **`~0.250 blocks`** (`~25.0 px`) at male cephalic horn tip.
  - **Open-wing flight span:** `~0.62 blocks` (`~62 px` unfolded 3-segment honey-parchment hindwings beneath open mahogany dome-V elytra).
  - **Suggested hitbox:** `0.42 × 0.26` (heavyweight armored mini-tank of Prey Batch 2 beside the `0.23b` Sun Beetle, `0.30b` Cricket/Locust, `0.34b` Hawk Moth, and `0.70b` King Baboon Tarantula).
- **Variants & Coats (all sharing 1 unified rig & 8-clip suite):**
  - **Male (`rhinoceros_beetle.geo.json`):** Towering curved cephalic horn w/ hooked tip + smaller inner basal horn spur + concave scooped pronotum crowned by a peaked thoracic ridge.
  - **Hornless Female (`rhinoceros_beetle_female.geo.json`):** Smooth rounded armored pronotum dome + subtle stubby brow tubercle (no tall horn), sharing the exact same rig, textures, and clips.
  - **Coat 1 — Classic Savanna Mahogany (`rhinoceros_beetle.png`):** Glossy cherry-mahogany / burnished chestnut elytra w/ crisp specular glaze highlights, dark roasted-espresso/plum pronotum & horn, warm golden-straw ventral setae fringe, amber-terracotta antenna clubs, and warm honey-parchment veined wings.
  - **Coat 2 — Rare Midnight Obsidian (`rhinoceros_beetle_obsidian.png`):** Glossy ebony-obsidian elytra w/ cool slate-violet glints, jet-charcoal horn, warm burnt-ochre setae fringe, dark amber antenna clubs, and smoky parchment wings.

## Anatomy & Construction Plan
- **3-Part Heavy Tank Body:**
  1. **Vaulted Paired Elytra (`elytron_l`, `elytron_r`):** High rounded faceted turtle dome with crisp recessed dark center seam; shoulder-hinged to pop high and wide into a proud V-canopy in flight.
  2. **Sculpted Ribbed Dorsal Abdomen & Dark Sternum (`body`):** Hidden under closed elytra, gleams when elytra open in flight; framed underneath along lower elytron rims, chest, and rump by layered **alpha-cutout golden-straw setae bristle fringe cards** (`RenderType.entityCutoutNoCull`).
  3. **Articulated Armored Pronotum (`pronotum`) & Head (`head`):** Separate pronotum bone for natural digging/scooping pitch; dark blocky head with recessed glossy-black eyes + 1-pixel white glints, 2-bone clubbed scarab antennae (`antenna_{l,r}1..2`), and dedicated `horn` bone.
- **3-Segment Z-Fold Veined Hindwings (`wing_{l,r}1 -> 2 -> 3`):** 100% invisibly stowed inside the closed elytra at rest, unfolding smoothly into wide veined honey-parchment wings in `takeoff` & `fly`.
- **6 Heavy Fossorial Legs (`leg_{l,r}{1,2,3}_{femur,tibia,tarsus}`):** Thick dark espresso armor with warm mahogany joint bands, digging tibial spurs, and wide flared 3-prong gripping feet planted solidly on `y = 0.000`.
- **Box Budget:** Target **`~165–210 / 300` boxes** (`0` face clashes, `game_faces=True`, `512×256` RGBA texture).

## Approved Stage 5 Animation Suite (8 Core Clips, `blend = 4` ticks)
1. `idle` (loop) — Armored breathing, gentle antenna sniffing & subtle horn bob.
2. `walk` (loop) — Zero-slide heavy 6-leg alternating tripod tank trundle (`~0.16–0.20 b/s`).
3. `dig_push` (loop) — Nose-down horn scoop & fossorial foreleg digging/pushing stance.
4. `horn_threat` (one-shot / loop) — Braced defensive horn lower + powerful upward toss/flip (with exact hit tick).
5. `takeoff` (hold, ground → air) — Elytra pop into dome-V canopy, 3-segment veined wings unfold cleanly, liftoff.
6. `fly` (loop, airborne) — Heavy ~22° nose-up humming scarab flight with high V-canopy elytra & dangling tucked legs.
7. `land` (hold, air → ground) — Nose-up braking flare, 6-leg touchdown on `y = 0`, wings stow 100% inside closing shell.
8. `death` (hold) — Heavy armored leg-tuck settle with `0.00 px` ground clip.
