# Handoff Card: Cape Buffalo (Batch 2 — Defense, Grazing, Turns & Hornless Calf)

- **Status:** Ready for Java (Batch 2 drop-in + new clips & calf look) | Workshop version: `v13` | Branch: `neon/studio` | Plan: `docs/plans/lion-hunt-animations.md`
- **Mod & ID:** `savanna` (`antcolonies:buffalo`) | **Family:** `upright_four_legs`

## Asset Paths
- **Adult Geo:** `savanna/src/main/resources/assets/antcolonies/geo/entity/buffalo.geo.json` (`36` bones, `230/400` boxes, `minY=0.000 px`, dedicated `horns` child bone under `head` + enclosed furry cranium dome underneath)
- **Hornless Calf Geo:** `savanna/src/main/resources/assets/antcolonies/geo/entity/buffalo_calf.geo.json` (`36` bones, `149/250` boxes, `minY=0.000 px`, zero horns/boss, fuzzy dome + tiny horn-bud whorls, `1.38×` floppy leaf ears, flat non-humped barrel making slender legs read ~22% lankier, 100% rig-compatible with `buffalo.animation.json` & `buffalo_carcass.animation.json`)
- **Textures:**
  - Adult: `assets/antcolonies/textures/entity/buffalo.png` (`512×512`)
  - Calf: `assets/antcolonies/textures/entity/buffalo_calf.png` (`512×512`, warm mahogany-russet fuzzy calf coat)
  - Mud masks (`tools/mud_masks.py`): `buffalo_mud_low.png`, `buffalo_mud_full.png`, `buffalo_calf_mud_low.png`, `buffalo_calf_mud_full.png`
- **Animations:**
  - `assets/antcolonies/animations/entity/buffalo.animation.json` (**54 clips**)
  - `assets/antcolonies/animations/entity/buffalo_carcass.animation.json` (grounded side-lying `carcass` pose matching `death` end frame)
- **Body plan:** `assets/antcolonies/body_plans/buffalo.json` (with `turns`, `gaits.*.young`, `postures.grazing`, `horns` bone, updated `--gait-changes`, preserved Claude `spots`/`course`/`verify`/`controller`)
- **Block moves:** `assets/antcolonies/block_moves/buffalo.json` (`lead_ticks=5`, multi-size `0.9` cow + `1.0` bull, slower `2.40 s` climb / `2.10 s` descent)
- **Spots:** `assets/antcolonies/spots/buffalo.json` (plus re-synced `lion.json`, `lioness.json`, `lion_cub.json` via `spots.py write`)

## Scale & Movement Numbers
- **Model dimensions (adult at `1.0×`):** `3.83 × 2.28 × 2.29` blocks (`16 px = 1 block`, `1 px = 0.0625 b`)
- **Drawn scale:** bull `1.0`, cow `0.9`, calf `0.36–0.70` (`young.below = 0.72`)
- **Clip-matched gait speeds (adult `1.0×` / `checks.walks`):**
  - `walk`: `16.0 px/s` (`1.0 b/s`; remade from real bulls 2026-12-24)
  - `trot` / `retreat_lookback`: `22.222 px/s` (`1.389 b/s`)
  - `charge` / `flee`: **`79.365 px/s` (`4.960 b/s`)** — real-speed pursuit/flight gallop (~`1.0×` playback at chase speed)
  - `calf_walk`: `20.364 px/s` (`0.509 b/s` at `0.4×`)
  - `calf_trot`: `43.981 px/s` (`1.100 b/s` at `0.4×`)
  - `calf_charge`: `130.208 px/s` (`3.255 b/s` at `0.4×`, up to `6.5+ b/s` within `2.2×` speed cap — fixes `BUGS 378`)

## Batch 2 Clip Summary (54 Clips Total)
| Group | Clips | Length (s) | Loop | Notes / Event Ticks (20 tps) |
|---|---|---|---|---|
| **Gaits** | `walk`, `trot`, `charge` | `1.40 / 0.72 / 0.45` | `true` | `charge` reworked to `79.365 px/s` (`4.96 b/s`); `--gait-changes` updated |
| **Flee (NEW)** | `flee` | `0.45` | `true` | `79.365 px/s` panic gallop: head strained high, wide eyes, pinned ears, alarm tail |
| **Calf Gaits (NEW)** | `calf_walk`, `calf_trot`, `calf_charge` | `1.10 / 0.48 / 0.32` | `true` | Auto-picked by `Gaits.java` via `gaits.*.young` (`below: 0.72`); zero Java changes required |
| **Defense Strikes (Reworked)** | `charge_headbutt`, `headbutt`, `gore` | `1.80 / 1.25 / 1.10` | `hold` | `charge_headbutt`: real-speed strides `0..0.80 s` (`RUN_UNTIL=16`) -> wide braking plant -> UP/OUT ram (`CHARGE_HIT=24`); `headbutt`: coiled dip -> front-right stomp lunge (`HEADBUTT_HIT=9`); `gore`: `GORE_HIT=8` |
| **Defense Threats (NEW)** | `threat_stomp`, `head_toss`, `retreat_lookback` | `1.60 / 1.35 / 1.44` | `hold` | `threat_stomp`: alternating front hoof ground-slam; `head_toss`: low-to-high defiant horn whip & shake; `retreat_lookback`: exact 2 trot cycles (`22.222 px/s`) with 56° over-the-shoulder glare |
| **Grazing Split (NEW + Reworked)** | `graze_down`, `graze_loop`, `graze_up`, `graze`, `drink` | `0.85 / 3.20 / 0.85 / 4.00 / 3.60` | `hold / true / hold / hold / hold` | Muzzle reaches grass/water (`head minY +0.04..+0.31 px`, `0` ground clip); legacy `graze` keeps `GRAZE_HEAD_DOWN=9`, `GRAZE_BITE=30`, `GRAZE_HEAD_UP=69`; posture `grazing` registered in `body_plans/buffalo.json` |
| **16 Turn Clips (NEW)** | `walk_turn_{left,right}_{0,25,50,75}`, `trot_turn_{left,right}_{0,25,50,75}` | `2.80–3.85` (walk) / `2.16–2.70` (trot) | `hold` | `90°` turns over `2.4` strides (`TurnSteps` + `arc root` note); planted foot slide `0.002–0.023 px/tick`; `turns.from: 60` + `turns.bow` configured in `body_plans/buffalo.json` |
| **Rest / Held / Death (Fixed)** | `rest_down`, `rest`, `rest_up`, `held_sink`, `held_down`, `death`, `death_down` | `2.4 / 4.4 / 2.4 / 2.0 / 2.4 / 1.4 / 1.4` | `hold / true` | `BUGS 466` fixed (`held_down -> rest_up` `1.0 px`, `held_sink -> rest_up` `0.8 px`, 0 flags); `death`/`death_down`/`carcass` grounded (`chest minY=0.00 px`, `hips=0.75 px`, `horns=1.24 px`, tail clear) |
| **Block Moves (Updated)** | `step_up_0900`, `step_up_1000`, `step_down_0900`, `step_down_1000` | `2.40 / 2.10` | `hold` | `lead_ticks=5`, cow (`0.9`) & bull (`1.0`) sizes, slower deliberate climb (`2.40 s` vs `1.60 s`) |

## Special Bones & Renderer Hooks (for Java)
- **Hornless Calf option A (recommended):** Swap `BuffaloModel` / `RemainsRenderer` to `geo/entity/buffalo_calf.geo.json` + `textures/entity/buffalo_calf.png` (plus `buffalo_calf_mud_{low,full}.png`) when `isBaby()` / `scale < 0.72` for the bespoke floppy-eared, flat-backed, lanky-legged calf look. Same 36 bones and exact clip compatibility (`buffalo.animation.json`, `buffalo_carcass.animation.json`).
- **Hornless Calf option B (fallback):** On adult `buffalo.geo.json`, hide the dedicated child bone `horns` (`parent: "head"`) — an enclosed rounded furry cranium dome sits cleanly underneath with zero hole.
- **Mud Coat Layer:** `buffalo_mud_low.png`, `buffalo_mud_full.png`, `buffalo_calf_mud_low.png`, `buffalo_calf_mud_full.png` are ready in `textures/entity/`.

## Verification
- [x] `body_plan.py check`: **27/27 OK**
- [x] `spots.py --check`: **PASS** (lion/lioness/cub `feed` jaw height miss `0.000 px`, buffalo 13 spots across 9 clips)
- [x] `model_parts.game_faces()` applied on adult & calf export (`minY=0.000 px`, 0 mouth leaks)
- [x] Offline `clip_check.py buffalo "*" --switches --fresh`: **0 of 54 clip(s) flagged, 0 of 178 clip change(s) flagged**
- [x] Offline `clip_check.py buffalo --model buffalo_calf --size 0.4 ...`: **0 of 9 calf clip(s) flagged**
- [x] `steer_check.py buffalo --clips` & `--gait walk`: **passed** (`0.003–0.012 px/tick` handed turn-clip foot slide)
- [x] Watched 9 rendered `--video` `.mp4`s (`charge_headbutt`, `headbutt`, `charge`, `flee`, `graze_loop`, `threat_stomp`, `trot_turn_left_0`, `death`, and `buffalo_calf` `calf_charge`) directly
