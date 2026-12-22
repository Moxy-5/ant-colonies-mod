# The fungus gardens

Termites 2.0 • Visual direction approved • 12 December 2026 • See the [six-room layout](Underground.md) for the first architecture test.

![Termite-height concept looking along an ochre path between low beds](Garden-concept.png)

**The first impression should be that someone has been working here.** One patch is freshly topped with dark plant fragments, the next is striated with ivory threads, and a nurse is taking the last white tip off another. Make the beds richest in color where workers are busiest.

The concept sets the lighting and composition. The block studies below govern scale and geometry. Follow the existing game order with pale old comb underneath and darker new material on top, even where the concept reverses it. Use the existing spectator lighting for viewing. The fungus emits no light.

## A garden you can read from the doorway

![Four model studies drawn on a 16 pixel grid](Comb-lifecycle.png)

| Bed | Visual cue | What a player can infer |
|---|---|---|
| Fresh | Dark chestnut fragments with occasional straw flecks | Food has reached a processor recently |
| Ripe | Amber with winding ivory lines, dark pockets and a few broken ridges | The garden has developing food |
| Nodule-bearing | Up to three pale cuboids with a bright top and shaded rim | A nurse can actually collect these |
| Old | Pale biscuit bands, a dry porous top and sparse dark pits | Older workers can still eat here |

These are examples of mixed-age beds. Nodules are counted independently, so a nodule may remain after the layer that produced it has aged. Never paint fake collectible tips into a texture. Use two or three variations in the painted pattern, chosen once by position. Keep the relief on the texture and leave the walking surface flat.

## A room we can build

![Isometric block plan of a garden with the roof and near walls cut away](Garden-layout.png)

Try one 9 × 8 room in isolation. An offset clay pier splits the view. Leave a continuous walking route through the room, with short side paths so nurses can reach beds without meeting every returning carrier head-on. Put a nursery entrance on the protected side and the incoming passage on the other. Keep wall openings clear. The cutaway omits the roof and lowers the near walls. The occupied cells below are an art test, not a required world generation footprint.

```text
###.##.##
#RR.#.RN#
#NO...NO#
....RR..#
#FR.##.R#
#RN....N#
#...FN..#
#RO.FF..#
```

F means two fresh layers. R means one old and two ripe with one nodule. N means two old and two ripe with three nodules. O means two old. A dot is open floor and # is clay. The near edge opens toward the camera. Keep at least one full block of vertical space above the floor before placing beds. Check every approach with a loaded major, a nurse and a turning soldier. Shrink the footprint to fit the actual nest before changing any tunnels. Start with a single productive patch and expand unevenly as supplies arrive.

## From a grass stem to a meal

1. Start with dry grass and a fallen branch. The current [species profile](../../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) gives them four and eight pieces respectively. Keep current dry and dead plant sources, including existing wood stages. Leave dung out of the first pass until there is a natural in-world supply.
2. A major cuts one real fragment. Either worker form can carry it home. At a free edge a young major takes the piece and works it into the top of a bed. Show a brief chewing motion followed by placement. A lone major can do the entire job. If the processor is busy, the carrier retains the load or transfers it into a reserved receiving place. Do not require two workers to meet on the same tick.
3. Keep a delivered raw fragment separate from edible food. Convert it once into one fresh layer. Reuse the current [garden](../../../savanna/src/main/java/com/antcolonies/savanna/colony/FungusGarden.java) rules. Growth of a nodule ages one ripe layer. Picking the nodule removes one tip. Older workers eat old layers from below. If the last supporting layer disappears, any remaining nodules go with it.
4. Nurses feed dependents including the royals, soldiers and brood. Keep the current worker food preferences and fallback meals initially. A successful feeding changes one recipient's hunger. Watch for nursing bottlenecks with 50 soldiers.
5. In dry weather let actual supply determine the appearance. When carriers stop arriving the dark tops disappear first, then the remaining food is consumed or crumbles. Keep the existing aboveground Termitomyces response to rain and garden health. Reserve mushroom caps for the surface. After rain, follow the first new delivery and check that depleted beds can recover without free food.

The [ecology review](https://pmc.ncbi.nlm.nih.gov/articles/PMC11611000/) and [study of feeding roles](https://www.mdpi.com/2218-1989/11/12/839) inform the age differences and seasonal imagery. Piece counts, colors, shape and time compression are game choices.

## Geometry and performance

The [live block](../../../savanna/src/main/java/com/antcolonies/savanna/block/FungusCombBlock.java) permits four layers of 2/16 block each and three nodules. Some generated files go to eight layers. Keep the live half-block limit. Use standard static multipart JSON with opaque faces. Keep the existing collision surface and layer states. A nodule is one 3 × 2 × 3 pixel cuboid resting on the bed with its bottom face omitted. Paint the bright crown onto the top. No extra block entities, animated textures, light updates, particles or per-bed ticking are needed for this art.

| Geometry before world culling | Existing models | Proposed |
|---|---:|---:|
| One to three age bands with internal horizontal faces omitted | 6 / 10 / 14 | 6 / 10 / 14 |
| One nodule | 11 | 5 |
| Three bands and three nodules | 47 | 29 |
| 22 beds in the study, with 27 nodules | 489 | 327 |

The room contains 192 bed faces plus 27 times the nodule cost. Counts exclude clay and creatures. Compare [a two-band bed](../../../savanna/src/main/resources/assets/antcolonies/models/block/fungus_comb_4_2_0.json) and [the current three-nodule model](../../../savanna/src/main/resources/assets/antcolonies/models/block/fungus_comb_nodules_4_3.json). These are model quads before culling. Actual frame time depends on scene, lighting and chunk updates.

## First playable check

- Use the existing art generator and comb viewer in a separate prototype. Compare the same 22 beds with untouched models, then the new textures alone, then simplified tips. Inspect from a doorway and at termite height under identical lighting. Check all four heights and each nodule count for floating tips or clipped feet.
- Compare a settled chamber with rapid harvest and regrowth across the existing six-room setting. Measure client frame times, chunk rebuilds and server tick times separately, including the slowest 5%. Reuse the current garden update pass. Group changes to a bed before writing its final state where safe.
- Follow a single unit from cut to deposit to meal. Interrupt a handoff, unload during aging and remove the last supporting layer. Compare watched and distant results in the affected termite food, away and mushroom tests. Keep the existing garden clock until those comparisons pass.

[Image prompt and drawing source](Garden-art.md)
