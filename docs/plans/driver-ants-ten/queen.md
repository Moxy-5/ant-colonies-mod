# 7. The queen

Film: `Blockbench/Driver-ant-films/films/queen.mp4` (12 seconds at real speed, then the egg and the two checks 3 times slower). Made by
`python tools/driver_ants_queen.py OUT film`, then `slow`, then `join`; `check1` and `check2` measure it (about 10 seconds each).

**What happens.** She walks, low and heavy, feelers tapping the ground. She stops at once; the belly comes down after her, front plates first, and gives a
little before it lies. She breathes in a slow wave. The belly shivers, two waves run down it from the waist, it arches and the tip goes to the ground. The egg slides
out over the small shelf under the tip. She lifts her tail off it and holds it up while the nurse works. **The little thing:** the nurse pats the egg, opens her
jaws, steps in, does not take it, steps back and strokes it once more, slowly, with both feelers. Then she takes it, and off she goes.

**True:** an army ant queen stops all at once, stands on all six with her underside on the ground, shivers, and waves run down the belly from the front
while the eggs come out over that shelf and workers pick them up (Schneirla, on *Eciton*; nobody has described it for ours). Real ones come in bursts, many at a time.

**My picks.** One egg, not a burst. Its size: 0.42 of Astra's model, a third as long as the nurse, about 0.04 of a block; bigger than life, I believe (not looked up), so that it can be seen.
Walk 0.17 of a block a second, one stride a second. The arch and the lifted tail: so that egg and nurse can be seen. The nurse is a small worker.

**In the game.** Halt: she has nowhere to go. Rest: whenever she stands. Laying: the colony lays an egg, the thing that happens now, and a small worker is near; no
worker near, she still lays and the egg waits. The nurse goes for an egg she can smell and nobody has. She takes it to the brood pile. The second check: always for
now; if it gets old, only for an egg that is just laid.

**Pieces to use again.**
- `Queen` + `QueenWalk`: walk, halt and rest on any path and pace; the ground holds the belly up, whatever the pose. "Make Way for the Queen" needs nothing more.
- `laying(t, spine, swell)`: laying alone. `about(...)`: a standing ant feeling about.
- The nurse's part: little steps on the spot (`steps`), feelers on a thing, the jaws brought to a thing (`nurse_pose`), a thing held in the jaws (`held`).

**Round the shared tools, not changed:** `Ant.pose` knows two belly joints, the queen has seven (petiole, gaster 1 to 5, terminal). The walk's search for the feelers does not
get hers to the ground, because they are folded back in the model; hers are solved directly here, elbow up. The walk could not make steps shorter than a stride; the
nurse's pace is raised by hand for them.

**Measured** (30 pictures a second, the whole film): a planted foot slides 0.00 for both, never fewer than three feet down; belly, egg and feet never more than 0.02 under
the ground (80 is her length), the nurse's feeler tips 0.1 as they tap; the egg does not move while it lies, nor in the jaws; nurse and queen never touch. Feelers and jaws
go at most 0.09 into the egg where they touch it. Her hind feet stand a little wider and further forward than in the model, or the thighs went into the belly.

**Unsure.** From where a player stands the egg is one bright speck and the nurse hardly more: the arch and the lifted tail show, the second check is for a crouching player.
The waves swell each plate by up to 9 percent through the bones' scale, undone in the next plate; not tried in GeckoLib. While her tip is down the middle of the belly is
off the ground, where a real one stays flat. For one moment at the grip a hind foot of the nurse hangs a hair (0.1) short of its spot.

**The three helpers.** Black shapes: checking and taking looked alike, so she now stands off, steps in and steps back. Film: clean and cute, dull while the camera passed
along the belly, so that is shorter and further away, and the end stands still. Faults: the thighs in the belly and a tail that stopped dead, both mended.
