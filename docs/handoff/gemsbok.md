# Gemsbok (`antcolonies:gemsbok`) — Neon Studio Handoff

**Status:** Stage 1A, Stage 1B, and Stage 2 Complete & User-Approved  
**Branch Target:** `neon/studio` (`C:\Ant Mod\neon-studio`)  
**Species:** Gemsbok / Southern Oryx (*Oryx gazella*) · `savanna` · `upright_four_legs` · `MODEL_SCALE = 1.0`

## Delivered Files
- `geo/gemsbok.geo.json` — Adult Bull (`geometry.gemsbok`, 31 bones w/ stifle split, 155 cubes, `512×512`, `minY = 0.000`)
- `geo/gemsbok_female.geo.json` — Adult Cow (`geometry.gemsbok_female`, 31 bones, 155 cubes, `512×512`, `minY = 0.000`)
- `geo/gemsbok_baby.geo.json` — Sandy-Tan Calf (`geometry.gemsbok_baby`, 31 bones, 147 cubes, `512×256`, `minY = 0.000`)
- `textures/entity/gemsbok/gemsbok.png` — 100% opaque RGB (`RenderType.entityCutoutNoCull` safe)
- `textures/entity/gemsbok/gemsbok_female.png` — 100% opaque RGB
- `textures/entity/gemsbok/gemsbok_baby.png` — 100% opaque RGB
- `animations/gemsbok.animation.json` — 14 GeckoLib animations (`idle`, `walk`, `trot`, `gallop`, `graze`, `drink`, `horn_threat`, `horn_charge`, `horn_gore`, `rest_start`, `rest_loop`, `sleep_loop`, `rest_end`, `death`)
- `body_plans/gemsbok.json` — Soft joint limits (`chest/hips/neck_base: 1.2`) and Bull/Cow/Calf hitbox & eye-height metadata

## Verified QA Checks
- **Head & Face:** Locked Option B Sculpted Regal (43° adult / 37° calf carriage, connected Gemsbok mask, annulated 6-segment rapier horns, tucked Bull throatlatch).
- **Anatomy & Feet:** 31-bone rig with true stifle joint (`bl_gaskin` / `br_gaskin`), sculpted two-toed cloven hooves, angled white pasterns, coronet rim, and twin rear dewclaws.
- **Bounds & Clipping:** `minY = 0.000 px` on all 3 variants; exact 3-element `visible_bounds_offset` (avoids BUGS 562); `rest_loop`, `sleep_loop`, and `death` verified on Calf (avoids BUGS 563); zero tail clipping across all 14 clips.

## Taken into the game (Claude, 2026-12-19)
- In the game on `master`: its own spawn group (`antcolonies:gemsbok`, cap 6), spawning only on `antcolonies:deadwood_flats` (the user's call).
- `body_plans/gemsbok.json` was not in the game's body plan format (no `model` key) and nothing reads it, so it failed the build's plan check; it is kept as `docs/handoff/gemsbok.notes.json`. If the gemsbok should use the body plan system (soft joints), make a real plan with `python tools/body_plan.py new gemsbok`.
- The spawn egg was registered twice in `SavannaItems` (would not compile); one removed.
- **Turns the wrong way round (2026-12-19).** The geo files and the clips were written with every turn about x and z opposite to the Bedrock convention the game (GeckoLib) and `tools/viewer_common.js` read: in the game every tilted box was flipped (horns in loose pieces, a jumbled head) and the graze clip lifted the head. The game's copies are converted with `python tools/neon_turns.py gemsbok gemsbok_female gemsbok_baby --clips gemsbok` (it negates x and z of every rotation; run it once on freshly copied files). Neon: please export in the game's convention (check a model in `tools/model_viewer.py`, which draws as the game does), then this step goes. Checked in the game with `tools/film.sh once gemsbok_look`.
- **The painted faces (2026-12-21).** The same command now also turns every box's painted faces for the game (`game_faces`, which our own animals always went through; these files never had): without it the face mask was scrambled. The game beside the approved model: `docs/handoff/gemsbok-face.png`. This step stays even once the turns come right from Neon.
