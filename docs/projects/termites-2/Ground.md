# Drylands | Ground and grass

[Termites 2.0](README.md) / [Landscape](Drylands.md) / Ground study 01 • 12 December 2026

![Left, late dry season. Right, first green shoots among dry stalks and darker earth after rain.](ground-seasons.png)

Owner approved this visual direction on 12 December 2026. The images are concepts. Implementation and numerical settings remain open. Continue to [vegetation](Vegetation.md). The left panel is the main palette. The right explores the first rains. Use the mod’s own pixel density and plant silhouettes in a playable prototype. The image shows the intended color relationship. Its irregular block edges and scattered shoots on exposed earth are artistic suggestions.

## What should catch the eye

At a distance the plains read as straw gold. Looking down, patches of cropped ochre turf separate the tufts. A few clear stretches should let the player follow small insects. Silvery heads catch the light in groups. Rust earth shows through in broad broken shapes, especially near thorns. On the ground the deepest warm shadows and most sculpted red shapes should belong to termite mounds.

Keep height and terrain generation unchanged. Work with the open plains, existing gentle rolls and isolated rocky landmarks. Valleys are parked by the owner.

## Surface palette

These are daylight color targets for comparing samples, not final biome tint values. Texture color, tint and lighting multiply together.

| Material | Midtone | First prototype |
|---|---|---|
| Sun-dried turf | #CCB060 | Existing grass block with a muted straw tint, occasional olive and brown flecks |
| Worn ochre edge | #B68B50 | Duller soil and broken straw between turf and rust patches. Try coarse dirt first |
| Compact red earth | #AE5838 | Warm, low-contrast oxide clay with tiny dark grains. Compare coarse dirt and red sand on supported ground with an original compact-earth face if needed |
| Damp earth | #80452F | Darker version of the same patch after rain, retaining the red undertone |
| Straw tips | #E7CD91 | Existing dry grass and small groups of pale seed heads |
| First shoots | #849343 | Muted olive, concentrated in small colonies along grassy edges |

Start with the existing blocks. If red sand reads as desert or falls into opened galleries, favor one stable, diggable red soil with a few texture variations. Keep ochre margins and little stones as texture details where possible. No blanket of cracked clay. Save conspicuous cracking for existing drying mud.

## Three ground samples

Aim for these first comparisons on gently rolling or flat ground. Patch widths guide the sketches. They are not fixed spawn distances or quotas.

| Place | Underfoot | Grass and spacing |
|---|---|---|
| Gold plain | Mostly straw turf. An occasional irregular 3–7 block earth opening | Low tufts gather in loose islands separated by visible turf. Place a few pale seed heads toward the back of larger clumps |
| Thorn country | Several joined 8–18 block rust patches with grassy fingers and a broken ochre rim | Shorter, more scattered clumps. Taller grass survives in sheltered pockets. Dead twigs near actual shrubs |
| Rocky landmark foot | Weathered gravel and dusty stone nearest the rock, then ochre and turf | Thin grass at cracks and denser tufts away from the stone. Avoid a perfect stone ring |

Choose the broad patch first. Break its edge in a few places and vary the texture within it. Let shapes cross chunk borders. Avoid isolated random red squares, circular halos, continuous dirt roads and perimeter outlines. The woodland transition should first lose tall green cover, then open up between clumps, then show more red soil. Do not change all three on one line.

## Heights and seasons

- **Cropped turf** stays visible between clumps. An open patch should still look finished when viewed from standing height or down beside an insect.
- **Short grass** supplies most of the visible plants. Retain [the existing short and tall forms](../../../references/termites/preview/dry_grass.png). Leave connected openings through groups without drawing a deliberate trail to every hole.
- **Tall dry grass** forms irregular pockets. Add a silvery seed-head variant only if the base plants look repetitive. Start with a visual variant that adds no new edible plant.
- **Late dry season** has pale tips, dull olive at the roots and powdery rust soil. **First rain** darkens exposed soil locally and brings small green shoots among the old stalks. **Established rains** allow connected olive patches while ochre openings remain. **Drying** turns the tips pale first. Dense bright green remains characteristic of the river corridor.

Treat the seasonal look as a design target. Do not reset every edible tuft to green when rain starts or convert every dry block to mud. A cosmetic shift should not silently change which plants can feed a colony.

## Termite and world checks

The [Macrotermes profile](../../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) gives a dry short tuft four pieces and a dry tall tuft eight. The [short](../../../savanna/src/main/resources/data/antcolonies/worldgen/placed_feature/patch_dry_grass.json) and [tall](../../../savanna/src/main/resources/data/antcolonies/worldgen/placed_feature/patch_tall_dry_grass.json) features currently request four and one patches per chunk respectively. These are placement attempts. Count actual plants and their accessible food near functioning holes. Changing the mix can change the food supply even when the total plant count stays constant.

[BarePatches](../../../savanna/src/main/java/com/antcolonies/savanna/colony/BarePatches.java) checks grass blocks near holes and can restore grass after temporary clearing. Keep permanently exposed red ground distinct from a temporary feeding scar. Test regrowth through a save, an absence and a return. Preserve the original substrate. Verify digging, grass survival, hole placement, rainfall and movement before adding any block type.

## First review in a future prototype

1. Compare plain turf, earth edges and stone margins without trees, animals or shaders. Use the same camera and neutral lighting. Check for tile repetition and visible chunk seams.
2. Compare normal walking height with a low close view. Follow a termite carrying a piece and a marching column across an opening. Check that pale bodies are visible against both turf and red soil.
3. Compare the existing patch counts against the older proposal of seven short patch attempts. Keep tall density unchanged for this comparison. Record both visibility and accessible food. If denser grass hides insects, prefer texture variation over more plants.
4. Check the same ground during the first rain. Existing dry forage should remain identifiable and the plain should still look distinct from woodland. Verify temporary darkening does not require scanning the landscape each tick.

No new blocks, models, climate rules, terrain or spawning changes are implemented by this study.
