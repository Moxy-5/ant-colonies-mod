# Request card: the King Baboon spider's last clips (Claude → Neon, 2026-12-04)

The user, 2026-12-04: "could you give neon all the tools and assets they would need to make these animations". So these
clips are yours to make; Claude wires them into the game after (Java, tests, films). The spider's plan, with every reason
and number: `docs/plans/spider-hunt.md` ("The burrow life", parts A3, C, D, E).

## 1. Take the branch first

- **`git merge claude/neon-spider-kit`** in `C:\Ant Mod\neon-studio`. It is your `neon/studio` at `b44ababf` (the impala)
  with all of `claude/root-trap` merged in and every clash already settled, so it is a fast-forward unless you have
  committed since. It brings the spider's game files as the game plays them (the fangs at 1.5 times your v12's, the
  user's pick; the burrow clips; the catch duet), the burrow and hunt makers, the holds file and the newest engine.
- How the clashes were settled: the spider's, the insects' and the acacias' files took Claude's (you had not changed them
  since Claude took them); the warthog's took yours (newer); the python's body plan keeps both (its `controller` and your
  `duets`); `clip_check.py`'s duet seams keep both (your swallowed partner and the spider's list of entry clips).
- Already fixed there for you: `python tools/engine_selftest.py` failed at `chacma_baboon`'s move file (its rows
  worked out from the unrounded path, the clip's note keeping 3 decimals: up to 0.0005 apart). Your maker now works
  them out from the note's own 3 decimals (`make_primate_step`) and the file is written again from the clips.
  The merged branch builds and every check passes.

## 2. The tools (all on that branch)

| File | What it is |
|---|---|
| `tools/spider_burrow_clips.py` | **The burrow clip maker.** `python tools/spider_burrow_clips.py check` (every burrow clip's offline checks), `page` (writes `references/spider_burrow_life.html`, the page the user approved the moves on, "The Spider at Home"), `game` (writes the burrow clips into the spider's clip file with their place and mark notes). |
| `tools/spider_hunt_clips.py` | `sense`, `sense_turn_left`/`_right`, `creep` (the search and the stalk). |
| `tools/spider_cricket_duet.py` | **The catch duet** (spider and cricket), and `game` to bake it at the three proportions. The template for the shield bug's and sun beetle's duets. |
| `tools/spider_burrow_blocks.py`, `tools/spider_burrow_preview.py` | The burrow's blocks (the ring, shaft, chamber, silk) as the checks and the page see them. |
| `savanna/.../holds/king_baboon_spider.json` | Where a carried insect hangs in the fangs (`bone`, `prey.<insect>.tips`). |
| `tools/remains_models.py` | The bolus (what is left of a meal, a remains kind). |
| `tools/duets.py`, `tools/clip_check.py --duet` | The duet table (`python tools/duets.py write king_baboon_spider`) and its checks. |

**How a burrow clip is made** (in `spider_burrow_clips.py`). Copy `push_out`, the newest one (`_push_move`, `push_pose`,
`make_push_out`): it starts and ends on the sit, its body moving along the shaft's up track.
- `Move(UP, UP_TRACK, keys)` is the body's way along the track. `UP_SIT` is the sit's place on it.
- `pose_on(move, t, extra)` gives the pose with every leg solved onto its hold and the palps kept off the earth.
  `extra(p, t, palps)` adds the clip's own touches and returns lifts for planted feet.
- `HeldLeg(leg_target(SHAFT_UP, key, SHAFT_UP_LEN))` keeps a foot on its sit hold for the whole clip.
- `_sit_touch(1.0)` adds the sit's own touches.
- `build_clip(length, pose_at, round(length * KEYS), loop)` keys the clip at 30 a second.
- Register a new clip in `build_all()`, `FRAMES`, `BURROW_CLIPS` and a line in `check()` (`check_feet`, plus
  `check_bolus` if it holds the ball).

**What the game reads from the clip file:**
- **Every burrow clip is in one frame:** the hole's middle at ground level, facing away from the chamber. `game` writes
  it there.
- **The root turns only about y.** The place note refuses any other turn.
- **The game draws the root where the clip's "place" note puts it, never blended.** So a clip may carry the whole spider,
  and clips follow on with no jump only if each ends where the next begins.
- **A moment the game must know is a mark:** `"<seconds>": "mark <name> x y z"` in the clip's timeline, the point in the
  burrow frame in model px at size 1. Example: `push_out`'s `mark drop` (where the bolus is let go).
- **Check every clip at 0.75 and 1.1 of the spider's size.** The hole is the same for both, so fix a foot through a wall
  by bending the leg, not by a second clip.

## 3. The clips wanted

Animals are fun first: real behaviour where it makes the game better.
- **Real:** king baboons are among the most defensive tarantulas. They rear with the front legs and palps high and the
  fangs unfolded, and hiss loudly by rubbing bristles on their mouthparts.
- **At a burrow:** the display comes up out of the hole. A tap on the silk brings one charging out and straight back in.
  Badly frightened, it drops down rear first and later comes back up slowly, front legs first.
- **Picks:** times are starting points, my picks; set them against the references.

**The user's ask (2026-12-04): "a defensive posture at the nest hole where it bares its fangs up when something big walks
near its hole".** This comes first, and its key poses go to the user before the clips. The game plays it when a walking
player, or an animal about warthog size or bigger, moves within 3 blocks of the hole (1.5 for a crouching player). It
holds while the threat stays within 5 blocks. A buffalo or hippo right beside the hole sends the spider down instead
(`mouth_bolt`).

| Clip | Length | Loop | From → to | What happens; marks |
|---|---|---|---|---|
| `mouth_pop` | 0.3 s | hold | sit → `mouth_threat_hold`'s first frame | It surges up the track. Its front half comes out over the rim and its rear stays over the hole. Legs I and II and the palps rise high, the fangs unfold and point up and out at the threat (as `threat_in`'s, the forebody steeper), and legs III and IV brace on the rim or walls. **The user's posture: key poses to the user first.** |
| `mouth_threat_hold` | ~1.4 s | loop | | The display held: a slight sway, legs I trembling, palps stridulating, fangs flexing. Marks `rasp_1`, `rasp_2`, `rasp_3` (the hiss, as `threat_hold`'s ticks 4, 14 and 24). Try your own `threat_hold` posed on the rim first; make this one only where its feet fall into the hole. |
| `mouth_threat_turn_left`, `_right` | ~0.35 s | hold | display → display turned 30° | It shuffles round the hole to keep facing the threat. The root turns about the hole's middle, the rear staying over the hole. |
| `mouth_sink` | 0.5 s | hold | display → sit | The fangs fold, the front legs come down onto the silk and it settles back into the sit. |
| `mouth_turn_left`, `_right` | 0.3 s | hold | sit → sit turned 30° | Quick jerky twists in the hole toward something moving within 3 blocks (an insect). Legs I and II re-step on the silk, III and IV regrip the walls. |
| `mouth_feel` | 0.8 s | hold | sit → sit | A front leg lifts and taps the silk twice toward the front. |
| `mouth_lunge` | 0.5 s | hold | sit (or the display's first frame) → sit | Half out over the rim, the front legs slam down and the fangs strike at about tick 4. Mark `strike` (the fang tips at the strike: the game bites what is in reach of it). |
| `mouth_bolt` | 0.25 s | hold | sit or display → down the shaft | It drops rear first, fangs to the mouth to the last, and ends with its head about 1.5 blocks below the rim, out of sight, facing up (my pick). |
| `mouth_peek` | 3 s | hold | `mouth_bolt`'s end → sit | It comes back up slowly: the front legs over the rim first, a pause, then the head, then the sit. |
| `mouth_burst_near`, `_mid`, `_far` | ~0.4 s | hold | sit → the catch duet's first pose | It bursts out onto an insect on the silk and ends exactly in `duet_take_cricket`'s first frame (the spider's part), at a spot 0.6, 0.8 and 1.0 blocks straight ahead of the hole's middle (my pick: three versions; the game turns to face first and takes the nearest, and the duet's own 4-tick ease covers the rest). Mark `spot` (the end's root). |

**Part D, the shield bug caught and spat out.** At night it sleeps under its plant. Taken, it stinks; the spider drops it,
wipes its fangs and leaves shield bugs alone till the next night.
- **The duet `spider_spit_bug`:** the spider's `duet_spit_bug`, the bug's `duet_spat`. Made as the cricket's catch, and
  baked at proportions 0.79, 1.0 and 1.2. The spider takes it, the stink hits (the bug's `stink_hunker` look) and it jerks
  back and flicks the bug off. The bug lands on its back.
- **Spider `wipe_fangs`:** about 1.5 s; the fangs and jaws dragged on the ground, the palps cleaning them.
- **Shield bug `right_itself`:** about 1 s; on its back, legs waving, then flipping over.

**Part E, the sun beetle caught.** At night it sleeps under its plant, where it cannot fly off.
- **The duet `spider_take_beetle`:** the spider's `duet_take_beetle`, the beetle's `duet_taken`. Grabbed, it lifts its
  wing cases to take off and is pinned with them half open. It ends in the carry as the cricket's does.
- **For the carry:** an `in_fangs` clip for the beetle, and a `sun_beetle` entry in `holds/king_baboon_spider.json` (its
  `tips`), so the game can draw it carried home.

## 4. The checks before the user sees them

- `python tools/spider_burrow_clips.py check`: every planted foot within about 1 px of its hold and no part in the earth,
  at 0.75, 1 and 1.1.
- `python tools/clip_check.py king_baboon_spider <clips> --switches`, plus `--duet` for D and E.
- `python tools/body_plan.py check`, `python tools/duets.py --check`, `python tools/engine_selftest.py`.
- `python tools/spider_burrow_clips.py game` last, so the clip file holds them with their notes.

**The user's stages:** the key poses of the pop-up and the hold, the lunge and the bolt are the user's call first. Then
the clips, shown on a page beside the burrow (as "The Spider at Home").

## 5. Back to Claude

Add a line under "Ready for Claude" in `docs/HANDOFF.md` with each clip's name, length, loop and marks. Claude then
writes the game's part:
- the den playing the clips for their reasons: footsteps near, a tap on the silk, hurt below half, prey on the silk;
- the hiss on the rasp marks, the bite on `strike`, and the duets;
- the tests and the in-game films.
