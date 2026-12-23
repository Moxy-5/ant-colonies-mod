# 1. Everyone's walk

`python tools/driver_ants_walks.py OUT [check|pieces|keys|black|sheet|film|slow|join]`, film `Blockbench/Driver-ant-films/films/walks.mp4`.
`check small`, `check film` and so on run one part; the parts can run side by side.

**What happens.** The soldier plods along the trail and stops. A small worker comes hurrying up behind and runs straight under her, between
her legs and out under her jaws, without slowing. A medium worker, walking the other way, is rushed past; she stops, turns on the spot and hurries
after her. The soldier plods on. **The little thing:** when the soldier stops, her heavy head sinks a beat after her body, comes up a little too far, and settles once.

**The pieces**, for each of the three sizes: walk, hurry, stop, start, turn on the spot either way. `Mover(ant, (x, z, heading), marks, bend)` with
marks such as `[(0, 'walk'), (3, 'stop'), (5, 'turn', 90), (7, 'hurry')]`; it is a `Walk`, so a scene can take over from `pose(t)`. The medium worker's plain walk
through it is the approved one exactly (`check same`: 0.0000 apart).

- *Stop:* her speed goes first, her feet take one or two smaller steps more, so all six end under her, never in the middle of a stride.
- *Turn:* feelers, head, body, belly, in that order, stepping round (34 degrees a stride, the soldier 27), feet set a little wider so no leg brushes her head.
- *Hurry:* faster beat, longer steps (the soldier's are only quicker), body lower, feelers further out. *Standing:* she breathes, the feelers go on by turns, never twice on one spot.

**Numbers for the lead to move into `GAITS`** (mine; the medium worker's stay as they are). The rest is in `WALKS`, `HURRY` and `EXTRA`.

| | period | travel | lift | up | head | heavy | new: wide, sway, bob | blocks a second, walk / hurry |
|---|---|---|---|---|---|---|---|---|
| small | .24 | 5.6 | 1.15 | -.15 | -6 | .5 | 0, .8, .07 | .18 / .28 |
| medium | .36 | 7.3 | 1.5 | -.1 | -7 | 1.0 | 0, 1, .09 | .22 / .31 |
| soldier | .66 | 6.2 | 1.7 | .4 | -5 | 1.8 | .4, 1.9, .17 | .16 / .25 |

Hurry, period and travel: small .185 and 6.5, medium .27 and 7.7, soldier .43 and 6.2 (her legs reach no further with the body low).

**In the game.** Hurry: a touch from a hurrying sister, food or an alarm; it passes on by touch. Stop: something under her or in her way. Turn on the spot:
she has lost the trail, or was called back. Small ones may path under a soldier who stands; she stands half a pixel taller than she walks, head up, and that is what makes the room.

**Shared tools, worked round here.** `Walk` with a `pace` freezes her legs in mid-stride when she stops; `Mover` does not. `Stage.film` counts the cameras before the first
picture, so give `stage(...)` as many as you will set. Use your own scratchpad, not `/tmp`: the ten sessions share it.

**Measured.** Planted feet slide 0.00 in every piece and in the film; never fewer than three feet down; nobody in anybody else; no lower leg in her own head or
belly. Feeler tips go up to 0.15 of a stage unit into the ground at a stop (0.06 in the approved walk). Knees are no sharper for their beat than in the approved walk,
but for the soldier's plod, a little.

**Unsure.** Speeds in the game are not decided. The soldier's feelers are too short to reach the ground with her head up, so standing she feels the air
just above it. Only the small worker has been tried under the soldier, and only while the soldier stands still.
