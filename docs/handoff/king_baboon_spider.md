# Handoff Card: King Baboon Tarantula (*Pelinobius muticus*)

> **SIZE UPDATE (v12, 2026-12-01 — replaces older v11 `1.00b` / `0.50f` scale):**
> The user lowered the spider's size from `1.00` blocks (`0.50f`) down to **`0.70` blocks legspan (`MODEL_SCALE = 0.35f`, `px = 0.021875`, hitbox `0.65 × 0.35`)**. Use **`0.35f`** in `KingBaboonSpiderRenderer` (NOT the old `0.50f`!), and pair it with the new `block_moves/king_baboon_spider.json` vertical 1-block climb moves (`block_px = 45.7143`, baked for `0.35f` scale).

- **Status:** Ready for Java | Approved workshop version: `v12` | Branch: `neon/studio`
- **Mod & ID:** `savanna` (`antcolonies:king_baboon_spider`) | **Family:** `eight_legged`

## Asset Paths
- **Geo:** `savanna/src/main/resources/assets/antcolonies/geo/entity/king_baboon_spider.geo.json` (`37` bones, `301` boxes, `0` face clashes, `game_faces=True`)
- **Texture:** `savanna/src/main/resources/assets/antcolonies/textures/entity/king_baboon_spider.png` (`512×256` RGBA with crisp alpha-cutout **Crossed-V Spikes** setae cards)
- **Animations:** `savanna/src/main/resources/assets/antcolonies/animations/entity/king_baboon_spider.animation.json` (`13` clips)
- **Block Moves:** `savanna/src/main/resources/assets/antcolonies/block_moves/king_baboon_spider.json` (`up` → `step_up_1000`, `down` → `step_down_1000`, `lead_ticks=4`, `rest_ticks=2`)
- **Body plan:** `savanna/src/main/resources/assets/antcolonies/body_plans/king_baboon_spider.json` (registered in `body_plans/index.json`)
- **Generators:** `tools/king_baboon_spider_models.py` & `tools/king_baboon_spider_anims.py`

## Scale & Movement Numbers
- **Model bounds:** `31.89 px` W × `31.22 px` L × `11.82 px` H (`16 px = 1 block` before scale)
- **Drawn scale:** **`0.35`** at adult female `1.0×` (`MODEL_SCALE = 0.35`, `1 model px = 0.021875 blocks`, `45.7143 px = 1 block` → **`0.70 × 0.68 × 0.26` blocks** legspan). Scale down smoothly to `0.55–0.75×` for juveniles/spiderlings if age stages are added.
- **Hitbox (width × height):** `0.65 × 0.35` blocks (fits easily through 1-block burrow mouths)
- **Clip-matched speeds:**
  - `walk`: **`0.306 b/s`** (`14.0 px/s`, `0.80 s` alternating tetrapod stalk)
  - `walk_fast`: **`0.569 b/s`** (`26.0 px/s`, `0.48 s` crouched pursuit scuttle)

## Clips
| Clip | Length (s) | Loop | Notes / Exact Event Ticks (20 tps) |
|---|---|---|---|
| `idle` | `2.80` | `true` | Predatory stillness, book-lung breathing & sensory palp probes. Fangs are **100% tucked** inside ventral furrows. |
| `walk` | `0.80` | `true` | Alternating tetrapod gait (`L1/R2/L3/R4` vs `R1/L2/R3/L4`, `0.4375 b/s`). Scale speed with `SteadyController`. |
| `walk_fast` | `0.48` | `true` | Urgent crouched scuttle (`0.8125 b/s`). Scale speed with `SteadyController`. |
| `burrow_crouch` | `2.20` | `true` | Low burrow-mouth ambush hunker with braced high knees. |
| `threat_in` | `0.55` | `hold` | Rears onto Pairs II–IV, lifts Pair I, flares pedipalps & unfolds orthognath switchblade fangs (ticks `2–10`). |
| `threat_hold` | `1.40` | `true` | Reared King Baboon display with exposed fangs & stridulating palps/Pair I. Trigger stridulation hiss sound on ticks **`4`**, **`14`**, **`24`**. |
| `threat_bite` | `0.68` | `false` | Downward pickaxe fang strike launched directly from `threat_hold` (`0.0°` seam). Bite impact on **tick `5`** (`0.25 s`). |
| `threat_out` | `0.55` | `hold` | Folds fangs cleanly back into ventral furrows (ticks `0–8`) before settling back to `idle`. |
| `bite_lunge` | `0.72` | `false` | Grounded ambush coil (`0–4`) → explosive forward fang-strike pounce (**tick `7`**, `0.35 s`) → recoil (`10–14`). |
| `dig_bulldoze` | `1.20` | `true` | Authentic tarantula burrow excavation: rake dirt → scoop (**tick `10`**) → heave/eject dirt particles (**tick `16`**, `0.80 s`). |
| `death` | `0.95` | `hold` | Classic arachnid hydraulic death curl (legs fold up & inward cleanly above ground). |
| `step_up_1000` | `2.25` | `hold` | **BlockMove `up`** (`ahead_px=20.0`, `end_level=+1`, `45` ticks): lifts forebody onto vertical block face (`-84°`), crawls straight up the side of the 1-block wall with alternating tetrapod grip, flexes pedicel waist over the 90° top lip, and settles onto top. |
| `step_down_1000` | `2.25` | `hold` | **BlockMove `down`** (`ahead_px=19.0`, `end_level=-1`, `45` ticks): creeps to ledge, pitches head-first onto the vertical drop face (`+82°`), crawls straight down the side of the block, and steps cleanly onto the lower ground. |

## Special Bones (for Java / Renderer)
- **Head look / forebody:** `body` (carapace + eye turret; spiders have fused cephalothorax — keep yaw subtle or whole-body turn)
- **Retractable switchblade fangs:** `fang_left`, `fang_right` (children of `chelicera_left`, `chelicera_right`). Sculpted as **Variant A · Macro Razor Scythes** (10-segment curved obsidian scythes + crimson articular membrane + 5-tooth ventral cheliceral furrow + fiery oral scopula cushions). `100%` invisible/tucked in `idle`/`walk`/`walk_fast`/`burrow_crouch`/`dig_bulldoze` and swing out automatically during `threat_*` and `bite_lunge`. **Changed in the game (2026-12-03, the user's pick):** the fangs are 1.5 times the v12 size, length and thickness about the hinge (`FANG_SCALE` in `tools/king_baboon_spider_models.py`), so they show in the game; Neon's clips unchanged.
- **Stridulation & sensory bones:** `pedipalp_l1`, `pedipalp_l2`, `pedipalp_r1`, `pedipalp_r2`, `leg_l1_*`, `leg_r1_*`
- **Silk / rear:** `spinneret_left`, `spinneret_right` (children of `abdomen`)

## Verification
- [x] `body_plan.py check` passed (`32/32 OK`, `king_baboon_spider: OK`, `301` boxes, `37` bones, `0` face clashes)
- [x] `model_parts.game_faces()` applied on export (`512×256` RGBA texture)
- [x] `model_parts.block_moves_behind('king_baboon_spider')` empty (`block_moves/king_baboon_spider.json` synced to `step_up_1000` & `step_down_1000`)
- [x] Offline `clip_check.py king_baboon_spider "*" --switches --fresh` passed (**`0/13` clips flagged, `0/32` switches flagged**, `0` hanging feet, `0` pops, `0.0–0.2 px` knee-body, sub-pixel `<0.9 px` max lip graze across both vertical 1-block climbs)
- [ ] In-game `game_compare.py` & 3-angle frame check (once entity exists)

## Notes for Java
- **BlockMoves (`block_moves/king_baboon_spider.json`):** Load via `BlockMoves.of(KingBaboonSpiderEntity.class, "antcolonies", "king_baboon_spider")` (`sizes=[1.0]`, `up` / `down`, `lead_ticks=4`, `rest_ticks=2`). Because the `0.70`-block spider is shorter than a 1-block vertical step, `up` and `down` animate a real tarantula crawling vertically up/down the side face of the block.
- **Renderer (`entityCutoutNoCull`):** The model includes `69` thin angled alpha-cutout **Crossed-V Spikes** setae hair combs (legs, pedipalps, abdomen, chelicerae). Use `RenderType.entityCutoutNoCull(texture)` in `KingBaboonSpiderRenderer` so both sides of every bristle comb render cleanly without backface disappearance.
- **Threat State Machine:** Play `idle -> threat_in -> threat_hold` when cornered or defending its burrow; trigger `threat_bite` directly from `threat_hold` (exact `0.0°` seam — do **not** jump from `threat_hold` directly to `bite_lunge`), and return to normal movement via `threat_out -> idle`.
- **Burrow Ambush & Stridulation:** Use `burrow_crouch` while waiting at a 1-block burrow entrance, `bite_lunge` for sudden grounded ambush strikes on prey (e.g., ants/termites/beetles), `dig_bulldoze` when excavating or clearing its burrow, and pair `threat_hold` ticks `4/14/24` with an authentic King Baboon rasping stridulation hiss sound.
