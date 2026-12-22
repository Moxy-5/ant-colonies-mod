# Drylands | From the river to the open plain

Landscape proposal • 12 December 2026 • No world generation changes

![A proposed view back toward the wooded river from a dry rise](drylands.png)

**Scope update.** Finish the landscape, then return to termite design. [Wildlife distribution](Wildlife-later.md) is deferred. Large kopjes are parked. Keep the [scale study](Kopjes.html) for later. The [current implementation brief](Handoff.md) takes precedence over earlier proposals below.

## The experience

Walk away from a river. The first clue is sound and sight of water disappearing behind broad leaves. Then the roof of branches breaks up. The ground changes from green to olive to straw. At the first long view, the eye follows one dark line of trees back to water. Farther out, even that line disappears. A single thorn, a distant rocky outcrop and a rust-colored mound are enough to orient the player.

**The river is the heart of each stretch of country.** In a large savanna a player can cross several river corridors. The longest dry walks should happen between them, including deep inside the biome. Avoid a dry ring around the biome border and a compulsory river at the geometric center. A bend in the same river can have thick woodland on one side and a much shorter approach to open grass on the other.

## Existing agreements

Carry forward the [December 7 dry savanna plan](../../plans/dry-savanna.md) and its [earlier picture page](../../../references/dry_savanna_plan.html). These are design targets to measure across maps, not percentages to enforce in each view.

| Landscape | Share of savanna | Visual role |
|---|---:|---|
| River and floodplain | 10% | Blue water, green low ground, figs and palms |
| Woodland including open woodland | 30% | Shade, broad crowns, progressively longer gaps |
| Drylands | 60% | Wide sky, gold grass, rust soil and scattered cover |

Aim for a typical width around 3,200 blocks. Preserve the preferred 200–250 block fade where space allows. Retain the earlier suggested 150-block open center where practical, with some dry gaps reaching 400–450 blocks of open country. These are approximate. Where rivers pinch together, shorten the transition instead of drawing hard edges. Measure exceptions. Never erase an existing floodplain to satisfy a width target.

**Width check.** Two 200-block fades and a 150-block core already need 550 blocks before allowing for solid woodland. A 400-block opening between woodland edges cannot fit all three. For that example, two 125-block fades leave the 150-block center. On a wetter stretch, let the woodland occupy more ground. A narrow gap should feel different from an expansive one.

## Proposed dryland mix

Start with the look of golden open plains. Let terrain and patches of exposed soil bring in the red earth and thorn scrub. Use the most austere, stony ground sparingly. These percentages are a starting visual comparison within dry country, independent of the 60/30/10 agreement.

| Share of drylands | Share of whole savanna | Character | Keep visible |
|---|---:|---|---|
| 60% gold grassland | 36% | Straw and silver seed heads, swathes of short grass, a lone camel thorn or baobab | Long uninterrupted views and open walking lanes |
| 30% red thorn country | 18% | Broken rust soil, thorn clumps, dead branches and occasional copper foliage | Pockets of shade and cover with clear gaps between them |
| 10% stony rises and sparse ground | 6% | Low stone shelves, pale grass, sparse aloes, occasional exposed crests | An occasional rocky landmark. Large kopjes remain a separate proposal |

These are appearances within a landscape. They can occur side by side in any order. Keep thorn clumps irregular and large enough to walk through. Avoid a repeated scattering of every plant in every chunk. Avoid filling the horizon with baobabs or mounds. A distant lone tree is valuable because a player can remember it.

### Three views to judge before building

1. **River bend.** View from the bank looking out. One direction should close in with tall trees. Across the bend a gap should hint at the brighter country beyond.
2. **Last shade.** View at player height at the end of woodland. Keep one side shaded and frame a long opening between crowns. Color and spacing should change gradually with no line across the ground.
3. **Deep drylands.** From ground level the river may be entirely invisible. Short turf and bare patches let the player see small animals and feeding sites. An occasional dark tree or shallow pan breaks the distance. The illustration above is the elevated reverse view, not a promise of unlimited render distance.

### Season and water

Make the driest season straw, pale silver and muted red with visible soil. After rain, try short green shoots between old stems, darker earth and brief flowers in patches. Keep the same sparse tree pattern. A pan gives a small local flush of green and shade. It should not create a second woodland corridor. Check water-dependent animal access before reducing any existing water sources.

## How to prototype without disturbing the game

1. Use existing river and floodplain geography as the starting point. [SavannaRegion](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/SavannaRegion.java) already uses a terrain-generation signal for the floodplain. That signal is a proxy for river proximity, not a ruler in blocks. Compare it against actual bank distances on several seeds. Avoid scanning surrounding chunks at runtime.
2. Let regional humidity vary the reach of woodland. Then vary the dry ground locally using soil and relief. Keep a single shared interpretation for trees, decoration and animal preferences. [TreeLands](../../../savanna/src/main/java/com/antcolonies/savanna/tree/TreeLands.java) currently separates floodplain trees from the rest in this checkout. Check newer woodland work before implementation.
3. Compare several maps and short walks on the same seeds. Record area shares, fade widths, extent of genuinely open ground, woodland continuity, water access, new-world loading and generation cost. Compare at normal render distance in dry and rainy conditions. Judge player-height views before approving the look.
4. Preserve the separate woodland work. First prototype with existing materials, then select missing plants. Animals can favor habitats without invisible barriers. No creature moves, new species or interactions are scheduled by this document.
5. Before natural colony placement, compare drained woodland shoulders and grassy dry rises with food-poor rock, flooded lowlands and pan floors. Map reachable dry grass, scattered dead wood, neighboring live colonies and abandoned mounds together. Check Matabele scout routes against actual feeding sites. Do not move existing colonies or alter old worlds during landscape trials.

## Landscape decision • 12 December 2026

The owner chose mostly flat, expansive golden plains with substantial red thorn patches, gentle undulations and occasional prominent rocky landmarks. Preserve long open views. The 60/30/10 mix within dry country remains a trial palette. Large rock outcrops should be memorable exceptions.

See [Ground and grass](Ground.md) for the player-height design and seasonal comparison.

### Parked — shallow dry valleys

Owner decision, 12 December 2026. Leave valleys out of active design, prototypes and generation. Revisit only if the owner asks. The earlier idea below is retained for that eventuality.

**First try with no terrain changes.** Find a broad natural dip on a drylands test map. In a disposable scene, follow its low line with a broken ribbon of paler grass, patches of exposed soil and isolated thorn clumps. Leave the bottom mostly open. Judge the effect from walking height in both directions.

**Only if relief is needed.** Compare that scene with a broad, uneven trough about 60–100 blocks across and 3–5 blocks of relative relief. An example 80-block crossing drops four blocks over 35, stays low for ten and rises four over 35. Stagger the steps and let one shoulder dissolve into the plain. Try gently raising the flanks around an existing low spot before lowering the floor. These are prototype dimensions. No new watercourse or seasonal flooding system.

**Why this order.** [FlatSavanna](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/FlatSavanna.java) describes how terrain is flattened. The [height generator](../../../tools/flat_savannas/flat_offset.py) deliberately lifts small dips clear of sea level and shapes the river and floodplain separately. Cutting a deep channel could undo that work. Keep rivers, floodplains, coasts and pan sites out of this trial. If adopted, shape continuous ground during terrain generation before trees and nests are placed.

**Go or skip.** Walk along and across the same stretch with and without the treatment. Keep it only if the descent and reveal are noticeable, crossing stays easy, the skyline stays open and no unintended ponds, abrupt edges or disconnected routes appear. Check generation time and multiple seeds before rollout. If the natural dip reads well, skip the extra terrain work.
