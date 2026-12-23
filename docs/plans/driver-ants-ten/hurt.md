# 10. Hurt and falling

Film: `Blockbench/Driver-ant-films/films/hurt.mp4` (the scene at real speed, the fall 3 times slower, then all three sizes as the game would play it).
Made by `tools/driver_ants_hurt.py`. Not in the game yet.

**What happens.** A medium worker is walking and is hit from her left. She drops and jerks away, feelers flat back, and is up again in half a second. Her left front
foot stays up; she tries it once and it does not hold. She goes on with five legs: when the good front foot hurries forward nothing holds her up in front, so she
dips towards the sore leg and catches herself, a little lower each time. Then her right legs give way one after another, front to back, she tips on to her right side, and
the legs fold in over her belly with all the feet together. **The little thing:** one feeler still feels about, lifts once more, less than before, and lies down.

**True to the real ant.** An ant with a hurt leg does not switch to a neat new walk at once, she stumbles (Matabele ants, Frank 2017), and losing a front leg disturbs the
walk most (Zeng 2024). A dead insect's legs fold in because the muscles that bend them are the stronger ones; ants and wasps mostly curl up and lie on their side.

**My picks.** The left front leg; four limping strides, 0.60 to 0.80 seconds each and slower every time, against 0.36 for a healthy one; which side she falls to; Minecraft's red flash in the film.
No blood, nothing comes off, no thrashing.

**In the game.**
- *Flinch* (`flinch`): every time she loses health. It is laid over whatever she is doing, standing or walking, and her feet stay where they are.
- *Limp* (`Limp`): while her health is low (say under a third), until she has healed. Slower than the walk: about a quarter of its speed.
- *Falling* (`Fall.short`): when she dies; it lasts Minecraft's own second (20 ticks). `Fall.long` (about 4.3 seconds) is for the film, or for a body that may lie longer.
- **Minecraft tips every dying creature 90 degrees by itself; that must be turned off for these ants**, or she turns over twice. The red flash comes by itself.

**To use again.** `Hurt.free_pose`: legs that can be let go and are held up by the ground, and a body and feelers that never go under it; `FOLDED`: a dead ant's legs (also for a
body that is carried away); `Track`: smooth values over time. The flinch and the short fall fit the small worker, the medium worker and the soldier as they are.

**Measured** (`check`; its eight parts can run side by side, about 10 seconds). A foot that is down slides at most 0.02 of a stage unit (the limit is 0.05). At least three feet are down until she falls. Nothing goes more than 0.1 of a
unit under the ground (feeler tips, and one hind leg of the soldier). In the limp and the long fall no joint turns more than about 27 degrees in a 60th of a second. The blow and the one-second death are faster
(up to about 48, mostly the small foot pieces). When she lies still no leg is inside her body.

**Unsure.** For a quarter of a second, while she rolls over, the right front leg brushes through the underside of her head and a hind leg grazes her back end; it is on the far side and I could not
see it at real speed. The limp was made for the medium worker only; the small worker and the soldier need their own stride length first. She always falls to her right; a mirrored
fall is easy to add. Fresh eyes found the limp too quiet at first, so it was made stronger; the user should say if it is enough. Not seen in the game, where a small worker is a speck.
