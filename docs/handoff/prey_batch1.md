# Handoff Card: Savanna Small Prey Insects — Batch 1

- **Status:** User-Approved & Offline Verified (`0/26` clips, `0/62` switches flagged, `body_plan.py check` 39/39 OK) | Branch: `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged`
- **Ecosystem Role:** Primary small savanna prey feeding the **`0.70b` King Baboon Tarantula** (`antcolonies:king_baboon_spider`), future **Giant Devil's Flower Mantis**, chameleons, frogs, meerkats, scorpions & bushbabies.
- **Generators:** `tools/insect_prey_common.py`, `tools/armored_ground_cricket_models.py`, `tools/picasso_shield_bug_models.py`, `tools/sun_beetle_models.py`, `tools/prey_batch1_anims.py`

---

## 1. Armored Ground Cricket (*Acanthoplus discoidalis* — `antcolonies:armored_ground_cricket`)
- **Scale & Hitbox:** `MODEL_SCALE = 0.160f` (`1 model px = 0.0100 blocks`, `100 px = 1 block` -> **`0.30b` body length**, `0.24b` wide across legs, `0.15b` tall). Suggested hitbox: **`0.32 × 0.20`**.
- **Diet / Niche:** Opportunistic omnivore/scavenger (dry savanna grass, fallen sycamore figs, dead wood scraps). Dusk/night terrestrial crawler — primary King Baboon Tarantula burrow prey!
- **Assets (`game_faces=True`, `0` clashes, `146/150` boxes, `28` bones):**
  - `geo/entity/armored_ground_cricket.geo.json`
  - `textures/entity/armored_ground_cricket.png` (`512×256` solid RGB)
  - `animations/entity/armored_ground_cricket.animation.json` (`8` clips, `0/8` flagged, `0/20` switches flagged)
  - `body_plans/armored_ground_cricket.json` & `block_moves/armored_ground_cricket.json` (`up` / `down`, `sizes=[1.0]`, `lead=4`, `rest=2`)
- **Clips & Clip-Matched Speeds:**
  - `idle` (`2.60 s`, loop): deep katydid breathing, sweeping antenna waves & mandible probes
  - `walk` (`0.72 s`, loop, **`0.220 b/s`** / `22.0 px/s`): heavy alternating tripod walk
  - `walk_fast` (`0.42 s`, loop, **`0.420 b/s`** / `42.0 px/s`): startled desert scuttle
  - `graze_chomp` (`1.60 s`, loop): vertical head dip + rhythmic crushing mandible chomp
  - `threat_hunker` (`1.40 s`, loop): spiky armored saddle defense + double warning mandible snap
  - `death` (`0.85 s`, hold): clean upward insect leg curl
  - `step_up_1000` (`3.70 s`, hold, `ahead_px=23.0`) & `step_down_1000` (`4.20 s`, hold, `ahead_px=19.0`): vertical 1-block wall crawl

---

## 2. Picasso Shield Bug (*Sphaerocoris annulus* — `antcolonies:picasso_shield_bug`)
- **Scale & Hitbox:** `MODEL_SCALE = 0.125f` (`1 model px = 0.0078125 blocks`, `128 px = 1 block` -> **`0.17b` body length**, `0.14b` dome width / `0.20b` legs, `0.10b` tall). Suggested hitbox: **`0.24 × 0.16`**.
- **Diet / Niche:** Plant-sap drinker on dry savanna grass, bush stems & acacia shoots (feeds Mantises, Chameleons & Tarantulas).
- **Assets (`game_faces=True`, `0` clashes, `102/150` boxes, `25` bones — 8 Shared-Geo Polymorphic Coats!):**
  - `geo/entity/picasso_shield_bug.geo.json` (shared by all 8 coats!)
  - `animations/entity/picasso_shield_bug.animation.json` (`8` clips, `0/8` flagged, `0/20` switches flagged)
  - `body_plans/picasso_shield_bug.json` & `block_moves/picasso_shield_bug.json` (`up` / `down`, `sizes=[1.0]`)
  - **8 Shared-Geo `512×512` Solid RGB Texture Coats:**
    1. `textures/entity/picasso_shield_bug.png` — *Classic Savanna* (Chartreuse-lime, 5–4–2 11-ring coral/turquoise ocelli) — common
    2. `textures/entity/picasso_shield_bug_saffron.png` — *Sunset Saffron* (Marigold-gold, linked ruby totem) — common
    3. `textures/entity/picasso_shield_bug_ivory.png` — *Ivory Terracotta* (Porcelain-cream, Ndebele diamonds) — common
    4. `textures/entity/picasso_shield_bug_mint.png` — *Desert Mint* (Seafoam-mint, apricot/gold constellation) — common
    5. `textures/entity/picasso_shield_bug_turquoise.png` — *Turquoise Jewel* (Cerulean-teal, sunburst compass) — uncommon
    6. `textures/entity/picasso_shield_bug_crimson.png` — *Crimson Hibiscus* (Coral-scarlet, golden eclipse crescents) — uncommon
    7. `textures/entity/picasso_shield_bug_orchid.png` — *Orchid Mosaic* (Amethyst-magenta, stained-glass panes) — rare
    8. `textures/entity/picasso_shield_bug_obsidian.png` — *Royal Obsidian* (Glossy black inlaid w/ molten gold & jade) — rare
- **Clips & Clip-Matched Speeds:**
  - `idle` (`2.40 s`, loop): elbowed-antenna tapping & tiny head curiosity tilts
  - `walk` (`0.60 s`, loop, **`0.188 b/s`** / `24.0 px/s`): dainty low-sway shield-bug patter
  - `walk_fast` (`0.38 s`, loop, **`0.359 b/s`** / `46.0 px/s`): startled pebble dart
  - `sap_sip` (`2.00 s`, loop): pitches front dome & head down to sip sap via tucked rostrum
  - `stink_hunker` (`1.40 s`, loop): defensive turtle-dome flatten over tucked legs
  - `death` (`0.75 s`, hold): clean flat leg-tuck
  - `step_up_1000` (`3.80 s`, hold, `ahead_px=17.5`) & `step_down_1000` (`3.80 s`, hold, `ahead_px=16.0`): vertical 1-block wall crawl

---

## 3. African Sun Beetle (*Pachnoda marginata peregrina* — `antcolonies:sun_beetle`) *(Flight & Wings Remade 2026-12-06!)*
- **Scale & Hitbox:** `MODEL_SCALE = 0.145f` (`1 model px = 0.0090625 blocks`, `110.345 px = 1 block` -> **`0.23b` body length**, `0.15b` shell / `0.23b` legs, `0.10b` tall; unfolded broad scarab wingspan **`48.5 px` = `0.44b`**). Suggested hitbox: **`0.28 × 0.18`**.
- **Diet / Niche:** Fruit, nectar & tree-sap eater (fallen sycamore figs, acacia sap & blossoms). Crawls on ground/trunks and flies between trees & fallen fruit with dramatic open-elytra scarab flight (feeds Tarantulas, Mantises & Bullfrogs!).
- **Renderer Note (IMPORTANT):** Render with **`RenderType.entityCutoutNoCull(texture)`** (same as `king_baboon_spider`!) so the curved veined **alpha-cutout 2-segment origami-pleat hind wings** render crisply from both above and below. Standard GeckoLib 4 `GeoEntityRenderer` applies the wing bone `scale` channel automatically.
- **Assets (`game_faces=True`, `0` clashes, `115/150` boxes, `31` bones):**
  - `geo/entity/sun_beetle.geo.json` (sculpted banded `dorsal_abdomen` beneath elytra, outer-shoulder-hinged paired `elytron_left`/`elytron_right` that lift into high arched twin dome shields, and broad curved 2-segment origami-pleat hind wings `wing_{l,r}_inner -> wing_{l,r}_outer` 100% pleated & hidden inside closed elytra on all grounded clips)
  - `textures/entity/sun_beetle.png` (`512×512` **RGBA** — opaque body/elytra + broad curved alpha-cutout veined amber scarab wings w/ dark costal spar & pterostigma)
  - `animations/entity/sun_beetle.animation.json` (`10` clips, `0/10` flagged, `0/22` switches flagged)
  - `body_plans/sun_beetle.json` & `block_moves/sun_beetle.json` (`up` / `down`, `sizes=[1.0]`)
- **Clips & Clip-Matched Speeds:**
  - `idle` (`2.40 s`, loop): fan-club scarab antenna sniffing
  - `walk` (`0.68 s`, loop, **`0.199 b/s`** / `22.0 px/s`): sturdy flower-chafer trundle
  - `walk_fast` (`0.46 s`, loop, **`0.362 b/s`** / `40.0 px/s`): hurried sunlit scuttle
  - `fruit_nibble` (`1.80 s`, loop): shovel-lip clypeus dipping & scooping into fallen figs
  - **`buzz_takeoff` (`0.80 s`, hold) -> `buzz_fly` (`0.36 s`, loop) -> `buzz_land` (`0.80 s`, hold):** Strictly sequenced **zero-clip open-elytra origami-pleat scarab flight** (`0.0°` exact seam across `buzz_takeoff -> buzz_fly -> buzz_land`!) — golden-mahogany elytra lift high into arched twin shields FIRST (`0–34%`), broad veined amber wings unfurl cleanly in open air below them (`31–66%`), and `buzz_fly` beats strictly below the raised canopy with aeroelastic outer-blade flex!
  - `death` (`0.80 s`, hold): clean scarab leg-tuck
  - `step_up_1000` (`3.70 s`, hold, `ahead_px=17.5`) & `step_down_1000` (`3.70 s`, hold, `ahead_px=16.5`): vertical 1-block wall crawl

---

## Verification
- [x] `body_plan.py check`: `39/39 OK` (`armored_ground_cricket`, `picasso_shield_bug`, `sun_beetle` all registered in `body_plans/index.json`)
- [x] `clip_check.py armored_ground_cricket "*" --switches --fresh`: **`0/8` clips, `0/20` switches flagged**
- [x] `clip_check.py picasso_shield_bug "*" --switches --fresh`: **`0/8` clips, `0/20` switches flagged**
- [x] `clip_check.py sun_beetle "*" --switches --fresh`: **`0/10` clips, `0/22` switches flagged**
- [x] `game_faces=True` applied on all 3 geo files; `0` face clashes on all 3 models; all under `150` small-animal box budget (`146`, `102`, `117`)
