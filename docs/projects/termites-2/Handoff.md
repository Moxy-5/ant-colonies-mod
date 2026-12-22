# The Drylands | Claude’s implementation brief

**12 December 2026 · Ant & Termite Colonies · Minecraft 1.21.1 / NeoForge / Java 21**

Claude, build the landscape in small, reviewable steps. Start with a measured map, make a convincing walk on existing assets, then add approved vegetation. The owner wants you to carry the look through to the game without copying the expensive detail in the artwork. This document and the four images beside it are the complete active brief. The landscape comes first. Astra takes the termite and Matabele work afterward.

## First session

1. Read the current checkout’s CLAUDE.md, docs/TESTING.md, docs/HANDOFF.md and docs/plans/dry-savanna.md. Check active woodland branches and uncommitted work. Follow the current worktree and build rules. The older dry-savanna plan supplies history. Use the owner's newer scope below where they differ, especially for animals and tests.
2. Compare your active code with the file locations below. Astra designed against c2d8e108 on codex/astra-colonies and checked the relevant changes through 9b8b681a in the shared checkout. Start from your current integrated gameplay base. There is no reason to switch to Astra’s branch or merge it to read this package.
3. Capture baseline maps and the existing width, coverage and load time before retuning the biome table. Establish whether the dryland and habitat pieces have since landed. Reuse working parts. For the first implementation milestone change only the land classification and its necessary compatibility wiring. Preserve the existing artwork so the map can be judged on its own.
4. Present a before/after map, measured tradeoffs and a short walk or flight with seed, coordinates and direction. Invite the owner to judge where the landscape changes before pouring effort into art. Use plain English and mark measurements, estimates and choices separately.

## Scope the owner settled

| Carry forward | Keep open for visual review | Leave out of this build |
|---|---|---|
| The river is the heart. Open golden plains dominate. Red thorn patches, sparse big trees, soft changes in color and mostly level ground. | Exact proportions inside the drylands, tree spacing, species to add first, need for custom soil, palette under actual lighting. | Valleys, large kopjes and their generator, wildlife redistribution, new animal interactions, new seasonal calendar, dust devils. |
| The owner approved the ground concept and likes the vegetation layout. Preserve the mod’s block scale, legibility and performance. | Final tree and shrub shapes. Start with available assets. Small ordinary stones can be surface detail if inexpensive. | Termite and Matabele logic, models, properties, food values, spawn spacing, mound size and placement, raid tuning, saved-colony conversion. |
| Drylands should be the largest part. Woodland work and river habitats must continue to function. | New dryland placement can reveal existing compatibility problems. Document these individually. | No changes to where animal species prefer to live. No retroactive conversion of occupied chunks. |

The proposed **13-block maximum belongs to the later termite redesign**. It is not a dryland rock target. Earlier designs show rocky hills and a mound for scale. Do not implement either from those pictures. Large rocks may be revisited in a separate test world only when requested. Keep existing animal homes working as a regression check. The owner parked distribution, including moving current animals into new habitats.

## 1. What the player should experience

![Landscape composition, looking from open gold country back to a green river corridor](drylands.png)

**Take from this image** the long clear center, dark distant tree line, uneven crown heights, broken red foreground and isolated silhouettes. Ignore the exaggerated lighting, compressed viewing distance, large rock formation, proposed mound and tiny branches.

At the river, a player stands among wet ground, figs and palms. Walking out, the water disappears behind trees. Gaps in the canopy lengthen. The ground shifts through green and olive before it reaches gold. A player standing in the last shade can look across open grass without walking into a wall of shrubs. Turning around, the thicker green trees suggest where the river lies. Deep in the drylands, even that line can disappear. Some views should have no large tree at all.

The river is the center of each corridor. A big savanna may contain several corridors and deep dry land between them. Avoid a single central river requirement, concentric biome rings, an identical strip on each bank or dry ground confined to the outer biome border.

### Map targets and what to measure

| Measure | Target or trial | Interpretation |
|---|---|---|
| Savanna width | About 3,200 blocks typical, previously about 2,800 in the earlier notes | Use the existing map statistic. Compare across seeds and keep the neighboring forest, jungle and desert measurements. |
| Land within the whole savanna system | 60% dryland, 30% woodland including open woodland, 10% river plus floodplain | An aggregate target. Report variation by seed. Do not force each river bend or chunk into those ratios. |
| Within dryland only | Trial 60% gold plain, 30% exposed red thorn country, 10% stonier ground | Rough visual balance, equivalent to 36%, 18%, 6% of the whole if the main split holds. These are appearances within dry land. The 10% includes sparse turf and pebbles. It does not reserve land for large rocks. |
| Woodland fade | Aim for 200–250 blocks where space allows | Vary reach with humidity. Protect floodplain and recognizable woodland. Shorten the fade in close gaps. |
| Open stretches | Earlier proposal of about 150 blocks of dry center where feasible, reaching 400–450 in some drier gaps | Report the distribution of actual widths. Treat narrow bends as exceptions. |

**Width sanity check.** Two 200-block transitions and 150 blocks of dry center need 550 blocks after solid woodland. If only 400 are available, two 125-block fades leave 150. The two sides can differ. If a pinch cannot fit the full sequence, preserve the water and let the landscape narrow naturally. Avoid forcing a one-chunk stripe. This is a way to judge samples, not a direction to search for both banks while generating every chunk.

### Map implementation notes

Java names below are relative to savanna/src/main/java/com/antcolonies/savanna unless marked framework. Data files are under savanna/src/main/resources/data. Treat names as navigation aids on newer branches.

- Start at worldgen/SavannaRegion.table and addRiversAndFloodplains. Keep the river, inland-width and floodplain assignments working. The floodplain already uses a climate band around zero weirdness. This signal approximates river position. It does not measure walking distance. Humidity should expand the woodland on wetter stretches and narrow it on drier stretches. Keep the existing terrain lift, riverbed and coast handling in FlatSavanna and tools/flat_savannas/flat_offset.py.
- Earlier proposed keys are antcolonies:open_woodland and antcolonies:dry_savanna. Reuse existing savanna for the woodland and retain existing keys for savanna_river and savanna_floodplain. Start with equivalent climate, effects and generation features on the new land biomes. Preserve TerraBlender integration and other mod regions. Compare normal, Large Biomes and a single-biome test world. A forced test biome does not demonstrate the normal climate layout.
- Use one deterministic dryness value, 0 at woodland and 1 at the dry end, derived from the same climate rules as placement. Have canopy spacing, tree mix, grass height and exposed ground transition at different points along that fade. Use local patches to break uniformity. No repeated scans to find a river, forced chunk loads, global per-tick terrain updates or separate wetness calculations per feature.
- Audit explicit biome keys and tag membership. Inspect MinecraftZones, BigSavanna, SavannaSpawn, FlatSavanna, MudSites, PanSites, WarthogFamilyFeature, TreeLands, Forest, biome modifiers, mounds, spawn filters and test fixtures. Distinguish all savanna land, dry open land, floodplain and water. Match intended overworld, savanna and village tags. Do not indiscriminately mark land as river or floodplain.
- In this checkout minecraft/tags/worldgen/biome/is_savanna.json already adds the floodplain. antcolonies/neoforge/biome_modifier/dry_grass.json applies to that broad tag. A new biome can therefore inherit the existing grass pass. Check for duplicate plants, missing rain, vanilla trees returning, structures failing, cave suppression, and unsupported spawn sites. Preserve existing membership where changing a tag would shift behavior outside the new landscape.
- Tree selection must agree for natural generation and later regrowth. Inspect tree/TreeLands.mayStand, GiantTreeStructure, Forest.sproutIn and the new-mound tree hook. Keep player planting freedom. Flag any needed colony change to Astra. Keep world generation deterministic across chunk borders and generation order.

### Protect the evidence

The existing gametest/BiomeMaps.kind groups savanna-tagged biomes together. Keep that aggregate for the old coverage and connected-area checks. Add a separate detailed classification or overlay by actual biome key so the five land and water classes remain visible. Report the denominator for each statistic. Count savanna river water only in the corridor split. Do not quietly mix that number with savanna coverage of all land.

Run the existing SavannaWorldTests map seeds **-3635740773639857461, 1, 20261106, 424242** with the same extent, scale, legend and measurement method before and after. Include a Large Biomes sample and spawn check. Show actual cross-river distances at wet and dry stretches. Keep width, largest patch, small fragments, spacing, spawn eligibility, neighboring biomes and coverage on the report.

**Known test conflict.** The current SavannaWorldTests caps the middle width at 3,000 and mean land coverage at 30%. The proposed width is about 3,200. The older plan estimates coverage near 31%, which needs measurement. First compare partitioning the existing footprint with widening it. Try to retain the land-share limit. If width intentionally changes, revise the affected width expectation with measured justification, leaving a meaningful upper bound. If the wider map pushes past 30%, show both alternatives to the owner before accepting extra land. Do not loosen unrelated assertions or regenerate terrain fingerprints blindly. Compare actual surface heights, channels, world features and mound survey results.

## 2. Ground, grass and rains

![Approved palette study. Late dry season at left, first rain at right.](ground-seasons.png)

The left panel is the default visual reference. Keep recognizable grass-block tops and exposed dirt sides at Minecraft texture resolution. The right panel demonstrates how little green is needed to suggest returning life. Preserve still-golden stems. The scalloped margins in the illustration can be suggested with color and irregular patches. There is no need for a custom mesh around every block.

| Material | Daylight color reference | First implementation |
|---|---|---|
| Golden turf | #CCB060 | Muted straw grass tint with olive flecks. Judge the final texture after lighting and biome color multiplication. |
| Worn margin | #B68B50 | Broken ochre edges, sparse stubble and small grains. Try coarse dirt in context. |
| Rust soil | #AE5838 | Matte red-brown with darker flecks. Compare existing soil and supported red sand in a test patch. Prefer a stable, diggable surface if sand falls into galleries or reads as desert. |
| Damp earth | #80452F | Local darker tone after rain if feasible. Keep the same patch and red undertone. Preserve existing mud. |
| Seed heads / shoots | #E7CD91 / #849343 | Pale grouped heads, muted olive growth. Avoid neon green and constant visual noise. |

**Placement recipe.** Choose the broad patch, break the outline with smaller irregular fingers, then vary the texture within. Place the surface before its dependent plants. Follow the existing PlainSurface performance approach and trial a top-layer feature. The earlier plan records a costly TerraBlender surface chooser when adding a surface rule. Check the active version before changing that path. Respect water, wet mud, stone, existing structure footprints, exposed openings and player builds. Do not create straight paths, circular halos, equal spacing, checkerboard noise or chunk-aligned borders.

- Gold plain — mostly continuous turf. Trial occasional 3–7 block earth openings and low grass islands with connected gaps.
- Thorn country — trial joined 8–18 block rust patches, broken ochre margins, open soil between bushes. Avoid continuous red desert. Use twigs where suitable existing vegetation produces them.
- Stonier ground — subdued gravel flecks or weathered surface detail on existing gentle rises. No new elevation or kopje generator.
- Woodland edge — lose some tall green cover first, then widen sightlines, then expose progressively more soil. Keep fig and palm banks distinct.

**Grass and colony safeguard.** The current placed features request four short and one tall dry-grass patch attempts per chunk. They are attempts, not successful plant counts. Compare the current mix to the earlier seven-short trial on identical ground, holding tall attempts constant. Avoid accidental four-plus-seven. In the current Macrotermes profile a dry short tuft supplies four pieces and a dry tall one eight. A green tuft is not equivalent. Count actual accessible plants by stage and height near working holes. A silver seed head should initially be visual variation only. If visibility suffers, vary the texture before adding more plants.

BarePatches distinguishes grass blocks temporarily exposed by harvesting from permanent terrain. Inspect survival, regrowth, block support, soil tags, digging and restoration through save and return. Never turn permanent red patches into generic grass or drop unsupported sand through a gallery. Preserve usable fallen branches and dead wood. Report a conflict with insect logic to Astra rather than rebalancing colonies to hide it.

**Season integration.** framework/src/main/java/com/antcolonies/season/Seasons.java currently supplies RAINS and DRY with a fixed RAINS default outside tests. Keep the base look attractive and golden under that default. A real shower, a plant growth stage and the season are separate signals. No second calendar, instant landscape recoloring, forced pan refill, new breeding trigger or reset of edible grass.

| Visual moment | What players see |
|---|---|
| Late dry | Straw, silver tips, dusty earth, bare thorn skeletons, deep green shade |
| First showers | Small green islands between old stems, brief earth darkening, a few cream thorn flowers |
| Established rains | More olive patches, fuller leaves and visible red openings. Keep the river corridor greener |
| Drying | Tips bleach before bases. Uneven copper stands and pods appear as cover thins |

These are art targets. Start with the permanent base and existing cycles. Add transition effects later only if the shared season source supports them. Preserve the same tree positions and the underlying land.

## 3. Trees and open views

![Shepherd’s tree in the foreground with open gold between it and a distant baobab](shepherd-tree.png)

The subject is the space between the trees. Give each silhouette room to read. Preserve some long grassland views with no large tree in the frame. A viewer should recognize the nearest shade by its dark canopy and ivory fork, the camel thorn by its spread, and a distant baobab by its trunk. Use the current mod’s actual trees as the standard. Render this scene once without shaders. It must work in that view.

**Prototype with what exists.** Keep both existing camel thorn forms, baobabs, umbrella thorns, raisin bushes, impala lilies and grass. Retain the woodland’s existing species and the floodplain’s own trees. Do not stall the map for new artwork. As a first density comparison, try roughly half the woodland giant-tree count and a third of its young-tree count per dryland area. Compare crown area and clear sightlines as well as trunks. A new grove should take the place of scattered trees, not sit on top of the normal tree allowance.

| Tree | Look and placement | Art and behavior limits |
|---|---|---|
| Camel thorn, existing | Main big tree out on gold. Usually solitary with an occasional uneven pair. Replace umbrella dominance gradually through the edge. | Preserve existing forms, stages, holes, branches, fire, decay and fallen wood. Avoid new per-tree work. |
| Baobab, existing | Rare solitary landmark, an open side to its trunk. Allow a broad bare crown silhouette. | Keep current life cycle, leafless form, hollows, death and fall. No new giant model. |
| Shepherd’s tree, priority proposal | 6–9 high, crown 9–14 across. Low ivory fork with warm gray scars, two to four angular limbs, two or three uneven dense olive canopy masses. Keep at least one accessible shaded side with two blocks of headroom. | One broad fork and one sideways form. Avoid black birch marks. Keep the dry crown green. Use clustered leaves and texture for fine branching. Test shade without writing new animal AI. |
| Mopane, later proposal | 4–8 high, 4–7 across, multi-stem silhouettes in occasional groups of 3–7 on red earth. Mix heights and leave openings. | Paired leaf shapes in textures, olive through drying copper and russet. Stagger colors within stands. Avoid a blanket of autumn orange. |
| Corkwood, later proposal | 3–5 high, 3–6 across. A bent, swollen trunk with warm peeling bark and few blunt forks on dry soil. | Put peeling details in the bark texture. Sparse leaves at the tips. Keep lower and warmer than the shepherd’s tree. |

## 4. Thorn patches and smaller discoveries

![Thorn opening with corkwood, a striped leaf fan under the branches and orange aloe in full sun](thorn-country.png)

Take the opening, asymmetry and relationship of sun to shade. Keep a broad walkable gap. The illustration deliberately shows several species together. In normal generation choose one dominant group, then at most an occasional companion that fits the light. A bush without flowers must look convincing. Put hooks and scratches in textures. Reserve real geometry for the few branches that define the outline.

| Plant | Form, size and grouping | Placement or timing |
|---|---|---|
| Black thorn, priority proposal | Chest-high, about 1.3–2.2 high and 3 across. Three outlines, low fan, upright fork and open-sided weathered shrub. Dark twig silhouette, isolated ivory hooks, olive tips. | Offset groups of 2–5 with clear breaks. Try four-block gaps between groups. Brief cream flowering on some plants after rain. No snag, damage or slowdown mechanic. |
| Raisin bush, existing | Keep the gray-green vase shape, berries, stages and loose clumps. | Preserve tree-edge and mound-margin rules. Do not stack thorns onto existing clumps. Check RaisinBushFeature for slope, water, wallow and burrow exclusions. |
| Sickle bush, later | Airy vase, 1.5–2.5 high, fine leaves, short pink-over-yellow lanterns and curved pods. | Singles or pairs on sunny thicket edges. Subtle at distance. |
| Aloe, priority proposal | 0.5–0.9 high, few chunky blue-green tapered leaves. A torch reaches 1.5–2. A clump of 2–4, usually only one flowering. | Exposed warm ground or existing stone lip. Orange-red in the dry look. Leave most groups unflowered. |
| Silver Bushman grass, later | 0.7–1.3 high, cream seed heads leaning above shorter turf. | Small drifts, not a continuous tall screen. Preserve existing food and growth semantics. |
| Sansevieria, later | 0.5–1 high. One to three upright fans of stiff banded blades. | Shade on one side of a bush. Avoid perfect rings. |
| Impala lily, existing | Keep the swollen base and white, pink and crimson flowers. | Retain dry, open singles or pairs, away from water and mound footprints. Check WoodlandPlantFeature. |
| Devil’s claw, optional | A low mat under 0.35 high with lobed leaves, trumpet bloom and hooked dry pod. | Rare sandy openings. No automatic snagging. |
| Tsamma melon, optional | A 2–4 block vine with cut leaves and occasional striped fruit. | Sparse warm sandy sites. Distinguish from the existing horned melon near woodland water. No food or drinking behavior in this build. |

All proposed dimensions are in-game sketches. New species need their own approval and asset pass. Start the first new set with shepherd’s tree, black thorn and aloe if chosen. Second set is mopane, corkwood, silver grass and sansevieria. Leave sickle bush, devil’s claw and tsamma until the rest proves there is room. Do not treat these sets as a requirement to ship ten new species before reviewing the landscape.

**Asset handoff to Neon.** Supply the two views, footprint, silhouette, growth stages, closest existing style match and required clearances. Follow docs/PLANT-MAKER-ENGINE.md for plants and the existing acacia/tree workflow for trees. Check the actual engine capabilities before relying on planned effects. Use the current asset handoff board. Review a model at player height beside an existing plant before mass placement. Show young and mature footprints, test rotation, support and destruction at a chunk border. No individually modeled twig forests, decorative block entity per plant or distant plant animation loops. Check collisions match visible wood and leave passable spaces. If art and cost conflict, keep the shape and reduce interior detail.

## 5. Build order and evidence to show the owner

Use the latest project instructions. The owner’s December 10 rule in docs/TESTING.md restricts game tests to affected categories or named classes. **A full suite requires the owner’s explicit request.** Ignore the obsolete automatic full-run cadence in older planning pages. After implementation changes run the project build and correct errors. For example, in the implementation worktree with Git Bash, use ./gradlew build and, when those categories apply, ANTCOLONIES_TESTS=worldgen,mound bash tools/run_game_tests.sh. Confirm current filters first. Do not launch an unfiltered suite or an unrelated soak. Avoid concurrent builds in the directory running the owner's client.

| Step | Make one change group | Deliver proof before widening scope |
|---|---|---|
| 0. Baseline | Record branch, commit, mods, seeds, settings and existing visual behavior. Inventory woodland work in progress. | Original maps, one reference walk, current spawn/load timings and a list of reused assets. |
| 1. Map | Compare subdivision at current width to proposed wider footprint. Keep visuals initially equivalent. | Four paired maps, the Large Biomes sample, coverage and gap table, spawn and water checks. Use worldgen and affected mound checks. Give an F3 flight route. |
| 2. Ground | Introduce tint, then trial compact soil, then compare grass density. Separate changes for diagnosis. | Same locations before/after, close and aerial. Check affected worldgen, termitefood, mound and colony tests as appropriate. Inspect bare patch recovery and dry forage. |
| 3. Existing canopy | Fade tree types and clumps. Keep fallen wood and compatibility. | Compare tree counts, visible crown cover, suitable homes, regrowth and unobstructed movement. Include affected tree and plant tests. |
| 4. Approved additions | One approved plant group at a time, beginning with a small sample scene. | Screenshots against existing assets, footprint and performance checks. Keep unapproved proposals in the notes. |
| 5. Landscape acceptance | Revisit all reference views, load new chunks adjacent to a copy of old land, and measure game cost. | Final map, matched screenshots, scoped test results, timing comparison, outstanding tradeoffs, exact seed and travel instructions for the owner and Astra. |

### Camera list

Use fresh worlds for comparisons, keep seed, coordinates, camera angle, time, weather, render distance, field of view and shaders consistent. If the layout shifts, show an exact-coordinate pair and an equivalent habitat pair. Use unfiltered game screenshots for acceptance.

1. River bend, looking inland. Preserve the green bank and a shaded route. Show wet and dry sides of a bend.
2. Last shade at eye height. Frame the bright plain through the last two crowns, then turn around toward the darker river corridor. Watch for obvious color steps and repeated rows.
3. Heart of the plain. Show a long view with very little in it. Keep the river out of sight. The player should still recognize savanna from the ground palette alone.
4. Thorn margin. Frame red earth, shadow under one bush and a clear path past the clump. Inspect from the side and near the ground. No decorative hooks floating in air.
5. Existing pan. Verify an open approach, water, bare margin, surviving trees and viable homes. No new distribution logic.
6. Near an existing termite feeding site. Follow a carrier at low level, check grass visibility and accessible dry food, then verify that a harvested patch can recover. Do not alter a raid to make the clip work.
7. Fly above one entire transition and across a chunk boundary. Look for stripes, circles, abrupt canopy walls and terrain seams. Repeat key views in clear weather and rain. Label staged tests separately.

### Performance and regression checklist

Use normal project settings, no competing builds and the same machine. Separate headless server cost from client rendering. Use absolute numbers and changes. A repeated 10% slowdown is a suggested investigation trigger, not an established rule. Do not claim a gain from a single noisy sample.

- Compare three starts per version on a fixed seed. Record median and longest spawn search, total time to control and any freeze. Watch for a return of bug 649 from expensive terrain or biome lookups.
- tools/flight.sh 8675309 120 uses a headless flight at view distance 12. Confirm the script on your branch. It recreates run-flight, so preserve previous reports first. Run the baseline and candidate on their own builds. The old option changes historical wiring and is not a substitute for the baseline. Compare terrain throughput, stalls and tick times. Where spawn shifts add matched-terrain measurements. Use 77777 as a second stress seed if needed.
- At the same client settings compare frame times on an empty plain, thickest thorn edge, woodland and a pan after warm-up. Record median and 95th percentile if available. Identify expensive dense views and simplify foliage or remove excess decoration before reducing the whole biome’s identity.
- Check normal-speed server tick times and slow ticks beside live colonies and busy pans. A sustained 50 ms per tick consumes the entire normal 20-tick budget. Compare equal populations as well as natural scenes. Check navigation failures, missing water, lost den shade and inaccessible burrows. Resolve landscape regressions through compatibility and placement. Do not tune wildlife or insects here.
- PanSites.APART = 160 is minimum site spacing. One successful pan per roughly 192 × 192 is an earlier density estimate. Neither guarantees a maximum walking distance. Check actual accepted water sites and paths. Preserve existing LionPrides and BuffaloHerds logic.
- Generated land keeps its old biome data. Check new boundaries on a copy and report seams. Do not rewrite the owner’s saved chunks or erase a test failure by replacing expected fingerprints without explaining each change.

### Completion note for Astra

Return a compact record with the following fields. Say what was skipped and why. A detailed report is useful only if the owner can also walk straight to the result.

- Implementation branch, commit, launch worktree and exact run instructions.
- Seed, dimension, XYZ, yaw, pitch, time and weather for each reference view. Identify a golden plain, a red thorn patch, an edge, a pan, near and distant mound locations and an abandoned mound where available.
- Map widths, corridor split, total savanna land share, terrain exceptions and representative river gaps. Include one wet and one dry example.
- Art actually installed, assets reused, optional concepts outstanding and any departure from the approved look.
- Actual accessible dry grass by growth stage and height, fallen wood examples, tested soil support and diggability, active colony and old mound observations. Record locations of blocked routes without changing the colony code.
- Build and scoped test outcomes, known flakes, before/after performance, old-world observations and remaining uncertainties.

**Stop point.** Once the owner can evaluate the dryland walk and the transition is stable, hand the playable baseline to Astra. Return to Termites 2.0. Leave wildlife preferences, large rock formations and valleys parked until the owner brings them back.
