# Drylands | Trees, thorn bushes and smaller plants

[Termites 2.0](README.md) / [Landscape](Drylands.md) / [Approved ground direction](Ground.md) / Vegetation proposal • 12 December 2026

**Design for discussion.** The art shows two deliberately composed views. Sizes, grouping, colors and seasonal behavior are prototype suggestions for the mod. They are not field measurements. Existing trees and plants keep their actual models and life cycles. A single scene should contain only a few of the proposed species.

## 1. The last patch of shade

![Dry season. Ivory forks beneath the shepherd’s tree, open grass, a distant camel thorn and a leafless baobab.](shepherd-tree.png)

The eye should find shade before individual leaves. Leave a long open view beside the nearest tree. In the distance, a low dark crown, spreading thorn canopy and thick bare trunk should be distinguishable even in silhouette. The picture compresses distances. Keep the actual baobab rare.

### Trees

| Tree | Shape and scale | Where to find it | What changes |
|---|---|---|---|
| Camel thorn • existing | Preserve both existing forms, their irregular limbs and broken canopy. The most familiar large dryland tree | Scattered singles in gold grass or on the open edge of thorn country. Occasionally an uneven pair | Keep existing ages, tree holes, branch loss, fire and decay |
| Baobab • existing | The thickest distant trunk. The bare crown is the landmark | A solitary giant with negative space around it. Keep a clear view of the trunk from at least one side | Preserve the existing leafless appearance, hollowing, death and collapse |
| Shepherd’s tree • first new tree | Trial 6–9 blocks high, crown 9–14 across. Warm ivory bark with muted gray scars, low split into two to four crooked branches, dark olive foliage in uneven rounded masses | Usually solitary where open turf meets red ground. One clear side under the crown, with two blocks of headroom on the approach. A small shaded clump may occupy the opposite side | Stay noticeably green in drought. First flush is a lighter rim. Try a broad fork and a sideways, wind-shaped form |
| Mopane • patch tree | Trial 4–8 high, narrower crowns 4–7 across. Multiple dark stems, paired butterfly-shaped leaf pixels. Include one low coppiced form | An occasional stand of 3–7 mixed heights on red ground, broken by gaps. It occupies part of the tree budget. Avoid copper trees dotted evenly over the plain | Olive in rain, then uneven ochre, russet and copper through drying. Some retain leaves while others thin out |
| Corkwood • small tree | Trial 3–5 high, 3–6 across. A swelling bent trunk with peeling tan plates, a few blunt forks and sparse little leaf fans | Singles and occasional pairs among stone and broken thorn patches. Keep the trunk visible | Bare limbs and bright peeling edges in the dry season. Small olive tufts return at the tips after rain |

The shepherd’s tree should read as pale wood even without sunlight. Avoid black horizontal birch markings. Keep its trunk visible below the leaves and make the shade physically accessible. Let the corkwood lean more strongly and give it warmer, darker bark so it never looks like a sapling shepherd’s tree.

## 2. Thorn country at walking height

![Corkwood at left, a walkable opening, dark hooked branches, upright striped leaves in shade and orange aloe flowers in sun.](thorn-country.png)

The opening between shrubs matters as much as the shrubs. Most encounters should show an ordinary dry thicket. The flowering aloe, striped leaves and peeling trunk appear together here for comparison. Use only one strong accent in a typical patch.

### Bushes

**Black thorn — the main thicket.** Trial 1.3–2.2 blocks high, about three blocks across per adult. Give it a low dark fork, diverging zigzag twigs, sparse gray-green leaflets and short ivory hooks at selected joints. Make three readable outlines, a low sprawling fan, a taller crooked fork and a partly dead open-sided bush. Combine two to five shrubs in offset groups. Let the outer tips visually meet while preserving openings between the groups. Dry growth shows more skeleton. After rain, a brief cream-white flowering passes through only part of a patch at once. Leave slowdown and damage out of the first trial. Branches must match where the player can walk.

**Sickle bush — a flowering edge.** Trial 1.5–2.5 high and 2–3 across. A light airy vase shape with fine paired leaves. Hang a few slim flowers with pink upper halves and pale yellow tips at the exposed edge. Follow with flat curled pods. Favor one or two plants on the sunny fringe of thorn scrub. The pink and yellow should first be noticed at close range.

**Raisin bush — familiar cover.** Reuse the existing gray-green vase, berries, life stages and irregular clumps. Keep its established tree-edge and mound-margin behavior. Let it carry the transition from woodland into open land. Where a raisin clump already occupies an edge, leave space instead of placing another thicket over it. See [RaisinBushFeature](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/RaisinBushFeature.java).

### Smaller plants

| Plant | Close-up design | Grouping and timing |
|---|---|---|
| Silver Bushman grass | Fine cream seed heads leaning to one side above a tawny base. Try 0.7–1.3 blocks, with a shorter broken form | Small irregular drifts behind short grass in open sun. Brightest during drying. First trial as a visual variation with unchanged food value |
| Aloe | Broad triangular blue-green leaves in a low rosette. Amber serrations only on outward edges. Trial 0.5–0.9 high with a torch reaching 1.5–2 | Two to four rosettes on a sunny stone lip. Usually one taller orange-red flower stalk or none. Dark spent stalks later |
| Sansevieria | Tight fans of upright dark green blades with pale broken bands. Trial 0.5–1 high. Keep the leaf tips stiff | One to three small fans on the shaded side of a shrub or stone. Avoid a ring around every tree |
| Impala lily • existing | Preserve its swollen stem and white, pink and crimson flowers | Retain dry open sites, singles or pairs away from water and mound footprints. Let these be the brightest pink in the open plain |
| Devil’s claw | A low, wide, lobed-leaf mat under 0.35 high. A small trumpet bloom gives way to a distinctive hooked dry pod | Rare on sandy openings. Bring the camera close to recognize it. No automatic snagging effect |
| Tsamma melon | A 2–4 block trailing vine hugging warm ground with gray-green cut leaves and an occasional round pale striped fruit | Sparse sandy patches after rain. Let foliage recede around mature fruit. Keep it distinct from the existing spiny horned melon near woodland water. No new food or water mechanics yet |

## 3. Put the plants together

| Walk | Dominant view | Occasional reward | Keep clear |
|---|---|---|---|
| Gold plain | Broad low turf, silver drift, isolated camel thorn | A deep green shepherd’s crown or distant baobab | The horizon between landmark trees and connected lanes through the tufts |
| Red thorn country | Dark hooked outlines over exposed iron-red ground | A copper mopane stand or one flowering sickle bush | Irregular gaps through cover and bare earth visible between bushes |
| Rock foot | Stone and bare soil, short corkwood | Orange torch in full light or striped leaves in shade | The stone silhouette, crevices and approaches |
| Woodland fringe | Umbrella thorns thinning into scattered camel thorns, raisin clumps | An impala lily in an open dry pocket | The gradual color transition toward the river |

**Placement experiment.** Begin with the older [dry savanna proposal](../../plans/dry-savanna.md) of roughly half the woodland giant-tree density and a third of its young-tree density. Measure the woodland reference on the same seed. Count occupied crown area and open sightlines too. A single mopane stand can obscure more horizon than several lone trees. Give each stand an opening at least four blocks wide as a first test, then check actual herd passage. Keep some sample views entirely tree-free. No rigid grid or minimum landmark per chunk.

Choose a patch’s main plant first. Add one compatible companion only if the light, space and substrate suit it. A sheltered leaf fan belongs behind the shrub and a flowering aloe belongs in the sun. Avoid adding new plants to established wallows, burrows, feeding holes, pan rims, or mound entrances. Check young plants at their grown footprint. Retain existing [woodland and impala lily conditions](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/WoodlandPlantFeature.java). Avoid duplicating the woodland flower mix.

## 4. Seasonal read

- **Late dry season.** Gold and rust dominate. Deep shepherd’s green, pale branches and an occasional aloe torch give direction. Baobab limbs and thorn skeletons are easiest to see.
- **First rains.** Keep old stalks standing. White appears briefly on selected black thorn tips. Add fresh olive shoots and small corkwood leaf tufts. The distant plain still reads as gold.
- **Established rains.** Fuller foliage, trailing vines, dusty greens and patchy new grass. Keep the same clearings and visible red ground.
- **Drying.** Mopane turns in uneven copper patches. Seed heads pale, pods become visible and the canopy opens. Keep the tree locations stable.

## 5. Build and judge in stages

1. **Existing assets first.** Compose an open sightline and a thorn-country opening with existing camel thorns, baobabs, raisin bushes, impala lilies and grass. Compare against the [approved ground study](Ground.md) in daylight without shaders.
2. **First new group.** Shepherd’s tree, black thorn and aloe. Check each in silhouette, then together at player height. The art is aspirational. Size foliage and twig detail to the actual mod’s pixel scale.
3. **Second group.** Copper mopane, corkwood, silver grass and sansevieria. Check the same walk at the beginning and end of the rains. Keep population and food changes separate from art changes.
4. **Small discoveries.** Sickle bush, devil’s claw and tsamma. Revisit these only once the earlier groups leave room for them.
5. **Integration checks.** Follow the [plant workshop](../../PLANT-MAKER-ENGINE.md) for shrubs and herbs. Check young and grown silhouettes, wind response, support after a neighboring block breaks, cross-chunk edges, shadow and render cost. Compare growth and placement rules for trees. Verify player, animal and insect routes at a bush edge, the visible passage of a raid, and reachable termite food near holes. Do not grant new wood, shade, fruit or thorn effects automatically. Animal interactions remain separate decisions.

No model exports, gameplay changes, animal integrations, terrain edits or new plant registrations are part of this study. Valleys remain parked.
