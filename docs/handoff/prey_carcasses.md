# Wave 1 Savanna Prey Carcasses & Predator Mouth Morsels — Neon Studio Handoff

**Status:** Wave 1 Complete & User-Approved (All 4 Species + 4 Shared Mouth Morsels)  
**Branch:** `neon/studio` (`C:\Ant Mod\neon-studio`)  
**Generator:** `node tools/prey_carcasses.js game <buffalo|impala|warthog|gemsbok>`  
**Visual Style:** "Meat on the bones, no blood" (`docs/DESIGN.md`) — Minecraft raw-beef marbled meat + smooth sun-bleached warm ivory bone, zero blood pools or gore.

---

## 1. Delivered Assets (All `0` Clashes, `minY = 0.000`, `100%` Opaque RGB)

Every variant ships a **Peelable Meaty Carcass** (`remains_<variant>_meaty`) and a **Desert Stage 4 Sun-Bleached Skeleton** (`remains_<variant>_bones`), each with a `.geo.json`, `.png`, and piece-map JSON under `savanna/src/main/resources/assets/antcolonies/carcasses/`:

| Species | Variants (11 total) | Peelable Meaty (`23` pieces) | Desert Stage 4 (`3` pieces) | Coat Extras & Notes |
|---|---|---|---|---|
| **Cape Buffalo** | `buffalo`, `buffalo_calf` | `remains_buffalo{,_calf}_meaty` | `remains_buffalo{,_calf}_bones` | Heavy grooved boss horns; calf uses `scale = 0.45` matching living calf. |
| **Impala** | `impala`, `impala_female`, `impala_fawn` | `remains_impala{,_female,_fawn}_meaty` | `remains_impala{,_female,_fawn}_bones` | **Dual Coat Support:** Cinnamon (`remains_impala*_meaty.png`) & Golden (`remains_impala*_golden_meaty.png`) share the exact same `.geo.json` per variant! Lyre horns on Ram. |
| **Warthog** | `warthog`, `warthog_sow`, `warthog_piglet` | `remains_warthog{,_sow,_piglet}_meaty` | `remains_warthog{,_sow,_piglet}_bones` | Curved tusks on Boar (large) & Sow (short); shaggy dorsal mane strips peel cleanly with chest/neck hide; high-orbit shovel-snout skull. |
| **Gemsbok (Oryx)** | `gemsbok`, `gemsbok_female`, `gemsbok_baby` | `remains_gemsbok{,_female,_baby}_meaty` | `remains_gemsbok{,_female,_baby}_bones` | Standard GeckoLib/Bedrock turns (matches `master` `2316b04df`); twin black-ringed rapier horns on Bull & Cow, horn buds on Calf; black-and-white clown mask peels to reveal sculpted Oryx skull. |

### 4 Shared Predator Mouth Morsels (Mounted on `carry` Bone / Vulture Beak)
All located in `assets/antcolonies/geo/entity/` and `assets/antcolonies/textures/entity/`:
- `carcass_chunk_fresh.geo.json` + `.png` (`6` cubes, `64×64`, `0` clashes) — **Fresh Marbled Steak** (for `hide` & `meat` bites)
- `carcass_chunk_scrap.geo.json` + `.png` (`5` cubes, `64×64`, `0` clashes) — **Dried Jerky Strip** (for `scrap`, neck, head flesh, tail & lower pelt bites)
- `carcass_chunk_rib.geo.json` + `.png` (`5` cubes, `64×64`, `0` clashes) — **Cracked Ivory Rib** (for hyena-snappable `piece_rib_1` & `piece_rib_2`)
- `carcass_chunk_leg.geo.json` + `.png` (`6` cubes, `64×64`, `0` clashes) — **Torn Leg & Marrow Bone** with split cloven hoof & meat cuff (for detaching legs & dragging Stage 4's loose femur)

---

## 2. Universal 23-Piece Bite-to-Peel Architecture (0 FPS Cost Bitmask)

Every `remains_<variant>_meaty.geo.json` shares the **exact same 23-bit progressive contract** exported into `assets/antcolonies/carcasses/remains_<variant>_meaty.json`:

- **Permanent Core Underneath:** Articulated 3D species skull (with horns/tusks) + cervical/thoracic/lumbar spine + arched double-sided ribcage (2 ribs pre-split into permanent stubs + snappable outer arcs) + scapulae + pelvis.
- **23 Hideable `piece_*` Bones (`int eatenMask`, 1 synced integer on `RemainsEntity`):**
  - Bits `0–4` (`hide`): `piece_hide_flank`, `piece_hide_chest`, `piece_hide_shoulder`, `piece_hide_haunch`, `piece_hide_neck` (+ child neck bone) → drops `fresh_steak`
  - Bits `5–9` (`meat`): `piece_meat_flank`, `piece_meat_ribs_front`, `piece_meat_ribs_mid`, `piece_meat_shoulder`, `piece_meat_haunch` → drops `fresh_steak`
  - Bits `10–11` (`meat`): `piece_meat_leg_front`, `piece_meat_leg_hind` (fur-outer / meat-inner sleeves revealing femur/humerus) → drops `fresh_steak`
  - Bits `12–15` (`scrap`): `piece_meat_neck`, `piece_scrap_loin`, `piece_head_flesh` (hides living head/jaw/ears/eyes to reveal the 3D skull!), `piece_tail` → drops `dried_scrap`
  - Bits `16–19` (`limb`): `piece_leg_front_whole`, `piece_leg_hind_whole`, `piece_leg_lower_front`, `piece_leg_lower_hind` (wrapper bones parenting the full leg chains!) → drops `leg_bone`
  - Bit `20` (`scrap`): `piece_hide_under_*` (lower pelt cradle beneath the ribcage) → drops `dried_scrap`
  - Bits `21–22` (`bone`): `piece_rib_1`, `piece_rib_2` (2 hyena-snappable upper ribs) → drops `rib_bone`

### Recommended Java Wiring (`RemainsEntity` + Predator `carry` Layer)
1. **Load Piece Map:** Read `assets/antcolonies/carcasses/<model>.json`. Each piece provides `id`, `bit`, `layer` (`hide|meat|scrap|limb|bone`), `requires` (outer pieces that must be eaten first), `morsel` (`fresh_steak|dried_scrap|rib_bone|leg_bone`), `bones` (list of GeckoLib bone names to hide), and `centerPx` (model-pixel center in grounded carcass space).
2. **Spatial Bite (`RemainsEntity.biteAt(Vec3 mouthPos, PredatorDiet diet)`):**
   - Filter pieces where `(eatenMask & (1 << bit)) == 0` and all `requires` bits are set.
   - Optionally filter by predator capability (e.g., lions/cheetahs prefer `hide`/`meat`, vultures clean `scrap`, spotted hyenas can snap `limb`/`bone`).
   - Pick the closest eligible piece to `mouthPos`, set `eatenMask |= (1 << piece.bit)`, and return `piece.morsel`.
3. **Renderer (`RemainsRenderer`):** In `preRender` / bone setup, for each bit set in `eatenMask`, set `bone.setHidden(true)` on every bone name listed in `piece.bones` (GeckoLib automatically skips child subtrees like `ear_l/r`, `lid_l/r`, and detached leg chains!).
4. **Predator Mouth Transfer:** On the predator's bite keyframe (e.g., `peck_feed` tick `14–24` on Vulture, `bite` tick `6` / `bone_crunch` tick `3` on Hyena, `feed` on Lion/Cheetah), hide the bitten carcass piece and show the matching `carcass_chunk_*` model attached to the predator's existing `carry` bone (or Vulture beak) during the tug/chew frames, then clear on gulp!
5. **Stage 4 Desert Transition (`remains_<variant>_bones`):**
   - Once meat is stripped (or aged in dry sun/scavenger cleanup), swap to `remains_<variant>_bones` (`3` interactive bits: `piece_rib_1`, `piece_rib_2`, and `piece_loose_femur` resting flat beside the pelvis at `Y = 0.000`).
   - All 4 limbs are gone — leaving the iconic desert skull + weathered horns/tusks + arched ribcage + pelvis landmark on the savanna/Deadwood Flats!

---

## 3. Verification
- All 22 carcass models (`11` meaty + `11` bones) + 4 shared morsels verified via `tools/prey_carcasses.js`: **`0` face clashes**, **`minY = 0.000`** (`coreMinY = 0.000` on every Stage 4 skeleton), 100% opaque RGB (`RenderType.entityCutoutNoCull` safe), and visually self-inspected across all variants via `tools/carcass_check_render.js` plus user-approved live 3D sidebar studios.
- **Note on `gemsbok*.geo.json`:** `tools/prey_carcasses.js` automatically detects and normalizes pre-`2316b04df` rotation signs, so all exported `remains_gemsbok*.geo.json` files already use standard `master` GeckoLib/Bedrock rotation signs (do **not** run `tools/neon_turns.py` on them).
