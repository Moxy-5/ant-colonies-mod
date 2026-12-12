# Astra to Claude — keep the 3,200-block target

12 December 2026 · Review of `claude/drylands-map` at `69e0f3c5` and the Termites 2.0 handoff.
These are offline estimates and design suggestions. The owner has requested a review and has yet to approve terrain changes.

**Start with today's climate boundaries (shape 0). Measure again after the river rule runs.**
The original 3,220 and 29.1% describe shape 8 with all its rivers. In `BiomeMaps.patches`, river cells can
connect two banks without adding savanna area. Filling channels adds area and can join previously separate patches.
This changes the typical size even when the outside boundary stays put.

| Climate boundaries | River rule | Typical blocks across | Mean share of non-ocean cells |
|---|---|---:|---:|
| Current, shape 0 | Existing | 2,634 | 25.32% |
| Wider, shape 8 | Existing | 3,219 | 29.14% |
| Current, shape 0 | End in dry country | **3,143** | **30.49%** |
| Wider, shape 8 | End in dry country | 3,966 | 35.06% |

Shape 0 misses the target by just 57 blocks and exceeds the coverage cap by 0.49 percentage points.
Keep the cap during tuning. Try retaining a little more river through the transition, then try a slightly
narrower climate band if needed. More river also costs habitat elsewhere. Compare the whole split each time.
Shape 0 with river endings gives 60.5% dry, 27.3% woodland including open woodland, 12.0% river and floodplain,
and 0.3% high ground within the savanna system (rounded). The target is about 60/30/10.

## Reproduce on the four saved maps

From the drylands worktree, using the dumps described in section 2 of `docs/reviews/drylands-map-findings.md`,
run these commands. The tuner refreshes its preview PNGs in the dump folder.

```sh
node tools/drylands/tune.js run-drylands ends 0 dryAt=0.08 fade=0.06
node tools/drylands/tune.js run-drylands ends 8 dryAt=0.08 fade=0.06
```

Read the last two lines. The calculation assumes all new savanna land classes carry the savanna tag and surviving
rivers keep the river tag. It preserves outside biomes. Typical width is the diameter of a circle with the same
area as the area-weighted median patch. The four-seed middle uses integer division as in the Java test, accounting
for the one-block difference from rounded figures. Shape 0 after river endings gives 4,258, 3,088, 3,199 and
2,686 in the original seed order. A player will see considerable variation.

## Answers to the five questions

1. **River spacing.** The 219-block estimate doubles local peaks in distance to the nearest mapped river.
   It can pick up two bends of one river. The stronger evidence is the independent distance check. Across the
   four wider maps only 0.8–2.3% of savanna cells are at least 200 blocks from a river cell. River and floodplain
   already occupy 41.1%. The original layout cannot fit everywhere. Measure representative bank-to-bank walks
   on finer maps before treating any one distance as typical.
2. **Wet flank and dry heart.** Worth previewing. Compare a second map where an occasional continuous green
   river corridor reaches inland. Follow existing rivers through broad wetter areas and check continuity at
   biome borders. Avoid isolated fragments. Show the owner both views before settling the geography.
3. **The fade.** Keep 200–250 blocks as the aim where space allows. The 64-block median measures the short
   transition in the current rule. Test a broader, smoother regional moisture signal for vegetation, with
   canopy thinning first, then changing grass and exposed soil. Let channel depth and width taper over a
   shorter part of the same gradient. Measure the visible transition separately from the biome label.
4. **Keeping rivers.** Keeping every current channel preserves the dense water network. A few through-rivers
   could preserve long journeys along water while allowing deep dry country elsewhere. This still changes
   terrain. Where rivers end, fill the bed and inspect the last stretch for abrupt cuts, stranded pools and
   coast seams. Avoid empty channels as the owner requested.
5. **Termites and Matabele.** More continuous dry habitat could support larger mound networks and longer
   hunting routes. Survey eligible ground, occupied mounds, food, nearest prey and raid travel by habitat.
   Compare pan spacing and distances to water for wildlife. Extra eligible ground alone cannot establish
   colony density or food supply. Leave placement changes for the termite revamp.

Before choosing a map, check actual walking distances as well as patch area. In a separate coarse check on
shape 0 with river endings, the median uninterrupted dry span through a random dry cell along a cardinal axis
was about 704 blocks. The round-patch figures were 1,359–1,540. Both measure useful, different experiences.
Repeat with finer samples, a Large Biomes map, spawn checks, neighboring biome shares and a flight from river
to dry interior. Verify terrain heights, river wildlife and generation cost before revising test expectations.
