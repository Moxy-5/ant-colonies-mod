# The living curtain: how it looks and moves

The file is `savanna/src/main/resources/assets/antcolonies/driver_ants/curtain.json`, written by `python tools/driver_ants_curtain.py` (about a minute). Never edit it by hand.
Films and pictures: `python tools/driver_ants_curtain_film.py still OUT.jpg [how many ants]`.

**First rough version (23 December, 02:35).** The format below will stay; numbers, poses and the shape will still change.

## The file

| Key | What |
|---|---|
| `unit` | blocks in one pixel of the model file, for each size (the films' and the game's sizes) |
| `slots` | who hangs where, **in the order to draw them**: the first n are always a whole curtain, and `holds` only names earlier ones |
| `poses` | `poses[size][pose]`: `seconds`, `loop`, `holds` (the claws that hold in this pose, the ant's own left and right), `frames`: evenly spaced, `{bone: [rx, ry, rz, px, py, pz]}` as in a clip file; a bone that is not named has all zeros |
| `roof` | the height of the roof the topmost ants hold on to: 2.0 |
| `roots` | the hanging roots they hang on: `points` (blocks) and `width` (blocks at the top, thinner below). Ants hold them, so draw them |
| `motion` | the numbers of the sway, the breath and the shiver (below) |
| `counts` | the numbers of ants that `open` is worked out for |

A slot: `size` (`small`, `medium`, `soldier`, and also `grub`: white brood held in the mass), `pose`, `at`, `turn`, `holds` (empty: she holds on to the roof or a root), `layer`, `phase` (0 to 1, times the pose's `seconds`), and
`open`: how much light gets in to her (0 to 1), one number for each of `counts` (null: she is not there yet).

**Where a point of the model goes:** `at + turn * (unit[size] * p)`, with `p` in pixels as GeckoLib has it once the model is baked: the `.geo.json`'s x with its sign turned round, y up, her head towards -z, feet at y = 0.
So in the game: move to `at`, turn by `turn`, scale so that one model pixel is `unit[size]` blocks, draw. No extra half turn.

A looping pose goes from the last frame back to the first; one that does not loop (`let_go`, `land`, `hook_on`) ends on its last frame.
