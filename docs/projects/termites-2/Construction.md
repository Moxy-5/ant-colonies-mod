# Building the Cathedral from inside

Termites 2.0 • Construction proposal • 12 December 2026

[Step through the build](Inside-cathedral.html) · [Compare the exterior](Mound-viewer.html) · [Explore the rooms below](Underground.md)

![The worker route to the final chimney](Inside-cathedral.png)

**Watch the same job from two sides.** Outside, a tiny opening appears and a patch of fresh soil rises against the dry wall. Inside, a minor worker has climbed a passage with one pellet. She braces against the channel, presses it into place and backs down. Her feet stay inside.

## Follow one pellet

1. **Choose work.** Repair exposed occupied rooms first when safe. Then open access for other builders, complete supported walls and shape the outside. Retreat takes priority during local danger. Keep enough minors available to feed the brood.
2. **Collect soil.** Use material from necessary digging first, then the soil galleries below the nest. Keep the existing conversion of one dug block into five pellets. A minor can dig and build on the same trip. Carry one pellet at a time.
3. **Find a foothold.** Keep the [existing reach rules](../../../savanna/src/main/java/com/antcolonies/savanna/colony/MoundReach.java). A shaft worker can reach neighboring cells. A tunnel worker can open a small window in the wall. A diagonal reach needs a clear intermediate space outside the plan. Hollow spire pieces allow upward work only. The mouth ends the route.
4. **Reserve a place.** Give one worker a claim on a layer and its window. Let others work on separate faces. Wait at a wider junction for a returning worker to clear a narrow spire. Before placing, recheck support, occupancy and whether the layer is still needed.
5. **Press and withdraw.** Animate antenna contact, a jaw press and a short backward step. Change the block at the press. Five deposits complete a soil block. Wait for wet soil to set before stacking. Keep the existing one-pellet cost for newly shaped ramps, spire pieces and mouths. Plug the window after withdrawal.
6. **Keep a route home.** Before filling a channel, check for workers beyond it. Preserve a route or wait for them to return. If interrupted, release the claim and close the unattended window once clear. Before the press the worker owns the pellet. Afterward it belongs to the wall. Save partial excavation progress to prevent extra pellets after reloading.

## Growth in the approved seed 42 shape

| Stage | What to watch |
|---|---|
| 1 | Build eight cells around the entrance from the shaft below. Keep the center open. |
| 2–4 | Carve the first tunnel into a wall. Start a small chimney. As the shoulders grow, a previous spire can become an internal channel. |
| 5–8 | Remove temporary core blocks from the side to extend the open shaft. Branch through the shoulders. Stage 8 has 45 tunnel blocks. |
| 9–12 | Raise side spires and reshape slopes. Maintain access behind the shell for repairs. |
| 13 | Complete the four-block taper. The mature shape has 223 occupied cells, including 90 tunnel blocks, plus seven open shaft cells. |

Keep the current construction allowance as an upper limit. Actual deposits determine visible progress. A small or hungry colony can pause safely. The stage number does not specify how many days have passed.

### Two jobs worth watching

**Buttress, job 457.** A minor reaches (−3, 0, 3) through a tunnel carved one job earlier. She opens a window overhead to shape a ramp immediately above her. Test interruption before the press, afterward and after closure.

**Tip, job 458.** The open shaft spans heights 0–6. Two tunnel blocks at 7 and 8 continue the climb. Three hollow spire sections at 9, 10 and 11 lead to the compact cap at 12. The builder remains in the last spire piece, installs the mouth overhead and retreats down the same passage. The upper edge reaches 13 blocks. The cap still needs a compatible in-game channel and collision model.

## What was tested

The isolated [MoundGrowth](../../../savanna/src/main/java/com/antcolonies/savanna/colony/MoundGrowth.java) simulation completed all 13 stages. Ten randomized orders finished. Ten additional trials with a 10% chance of temporarily blocking each intermediate cell finished with the final stage unobstructed. No exterior repair sites were unreachable. The simulation treats the compact tip as a mouth with a downward connection.

The [trace](mound-study/construction.trace) records a working position for each job in one possible order. The viewer reconstructs an access path before the job and displays the result afterward. There are 73 soil placements, 59 carvings, 164 piece placements, 156 reshapes and six shaft clearances. Reshaping also creates tunnels. The 458 jobs exclude individual pellet trips, drying and passive crumbling.

## First playable experiment

Build the first ring in an isolated world. Check for 40 deposits, eight finished cells and an open shaft. Block one window, reload after the third pellet and verify no duplicate soil. Then test the side ramp and final chimney. Film the jaw press and outside placement together.

Share passage connectivity among builders and update it on geometry changes. Recheck a selected target on arrival. Avoid a separate entity for each pellet or ticking block for each window. Test crowding, wet soil, distant progress, damage, frame and server cost and other seeds before changing the playable generator.
