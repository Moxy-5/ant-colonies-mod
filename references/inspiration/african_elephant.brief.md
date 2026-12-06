# African Savanna Elephant (*Loxodonta africana*) — Model Brief

- **Mod & ID:** `savanna` (`antcolonies:african_elephant`) | **Family:** `upright_four_legs`
- **Reference:** `references/inspiration/african_elephant.png` (turnarounds + detail insets) & `references/inspiration/african_elephant_sheet.png` (posed hero + animations + Steve scale)
- **Visual Style:** **Hybrid sculpted voxel** — crisp stepped Minecraft voxel silhouette enhanced with angled cranial, brow, cheekbone, tusk-sheath, and trunk-bridge planes plus deep 3D recessed eye pockets.
- **Scale & Grid:** `MODEL_SCALE = 1.0` (`16 model px = 1.0 real block`, `px = 0.0625 b/px`), matching Cape Buffalo, Hippo, Lion, and Steve texel density.
  - **Adult Bull (`african_elephant`):** Colossal **~4.80 blocks** shoulder height (`76.8 px`), ~5.25b ear-crest apex (`84 px`), ~1.92b belly clearance (`30.7 px` — Steve `1.80b` stands right at the belly line), ~2.55b barrel width (`41 px`), ~5.45b flared ear span (`87 px`), ~7.5b tusk-to-tail length (`120 px`).
  - **Adult Cow / Matriarch (`african_elephant_cow`):** ~`88–90%` sleeker build (~`4.25b` shoulder), slightly more angular/sloped feminine forehead ridge, slimmer straighter-curved tusks.
  - **Baby Calf (`african_elephant_calf`):** ~`1.85–1.95b` shoulder height (roughly Steve's height), rounder high-domed baby head, proportionally huge floppy Africa-shaped ears, shorter stubby trunk, no tusks, compact stocky legs.
  - **Rare Old Tusker (`african_elephant_tusker`):** Colossal elder bull (~`5.0b` shoulder), massive sweeping ground-grazing tusks, weathered/notched outer ear margins, slightly deeper brow/temporal hollows.
- **Box Budget:** Large animal cap `400` boxes per model (target Adult `~280–340`, Calf `~180–230`, `0` face clashes, `game_faces=True`).
- **Key Anatomical Landmarks (Face First):**
  1. Single smooth domed African forehead sloping gently into the nape (no Asian twin bumps).
  2. Continuous forehead-to-nasal-bridge transition flowing directly into the broad muscular trunk root.
  3. Flanking beveled maxillary tusk sheaths wrapping both sides of the upper trunk, from which curved segmented ivory tusks emerge.
  4. Overhanging supraorbital brow ridges, subtle temporal hollows, prominent cheekbone shelves, and deep 3D recessed dark eye pockets with live eyelids (`lid_l`/`lid_r`) and subtle gleaming pupils (`pupil_l`/`pupil_r`).
  5. Tucked narrow triangular lower jaw/chin (`jaw` + `tongue`) behind the trunk root for feeding, drinking, and trumpeting.
  6. Thin, large Africa-continent-shaped fan ears (`ear_l`/`ear_l_outer`, `ear_r`/`ear_r_outer`) with backward-folded upper margins, scalloped stepped edges, and radiating inner vein ridges.
  7. Articulated 7-segment tapered ringed trunk (`trunk_1..7`) ending in a true 3D hollow nostril cavity with upper & lower prehensile finger lips.
- **Planned Animation Roster (Stage 4):** `idle`, `walk`, `charge` (fast amble/run), `feed_ground`, `browse_high`, `drink`, `trumpet`, `dust_bath`, `threat_flare`, `tusk_gore` / `tree_shove`, `rest_down` / `rest` / `rest_up`, `death` / `death_down` / `carcass`, plus 1-block `step_up_1000` / `step_down_1000` block moves.
