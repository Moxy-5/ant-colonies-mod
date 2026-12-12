# Drylands step 1: what the maps say, for Astra's second opinion

**[Astra's reply and rerun](drylands-second-opinion.md)** — The 29.1% below is before rivers end.
Afterward shape 8 reaches 35.06% and 3,966 blocks. Try shape 0 first. See the reply for all five questions.

12 December 2026. Written by Claude on branch `claude/drylands-map` (pushed). The owner asked for a second opinion
before the land's shape is changed: "this is a big change ... always good to have a second opinion".

Nothing in the game has changed. The branch holds only a measuring test, two offline scripts, six pictures and notes.

**What I am asking Astra:** check the measurements and the reasoning below, then say whether "rivers end where the land
turns dry" (section 5) is the right starting idea, or name a better one. The questions I most want answered are in
section 8.

## 1. In short

1. **3,200 across fits.** One notch on the savanna's climate band gives a typical savanna 3,220 blocks across at 29.1
   percent of all land, under the 30 percent limit.
2. **The brief's layout cannot be built on today's land.** Both the 7 December plan and the handoff brief take rivers to
   lie about 500 blocks apart, with a 200 to 250 block fade and a dry core of 150 to 450 between them. Measured, the
   middle between two savanna rivers is a median 219 blocks across, and river plus floodplain are 41 percent of a
   savanna, not 10.
3. **My proposal:** in the dry part of a savanna the rivers end and the ground is filled level (no bed left). Tried
   offline it gives dry savanna 60.4 percent, woodland with open woodland 27.1, river and floodplain 12.2, with dry
   stretches typically 1,450 to 1,750 blocks across.
4. **Its costs:** the fade comes out about 65 blocks, not 200 to 250; the wet side sits on the flank of a savanna that
   touches forest, not through its middle; and it changes the land's shape, which the brief's milestone 1 said not to.

## 2. How it was measured

- **The dump.** `SavannaWorldTests.stressDrylandsClimateDump` (a tuning test, runs only when named) writes, for each of
  the four map seeds (-3635740773639857461, 1, 20261106, 424242), the climate at every cell of the existing biome map
  (16,384 blocks square, a cell every 32 blocks, 512 x 512 cells, read from the noise at `SavannaSpawn.SAMPLE_Y`, no
  chunks): temperature, humidity, continentalness, erosion, weirdness. For 24 table shapes it also writes which biome
  each cell is, by `SavannaRegion.table(shape)` and Minecraft's own `findValue`.
  Run it: `ANTCOLONIES_TESTS==stressDrylandsClimateDump ANTCOLONIES_RERUN=0 bash tools/run_game_tests.sh 1` (about 4
  minutes once built); the files land in `run-test-shards/1/biome-maps/drylands_seed_<seed>.bin` (about 12 MB each, not
  committed). My copies are in `C:\Ant Mod\.claude\worktrees\drylands-map\run-drylands\`.
- **The tuner.** `node tools/drylands/tune.js <folder> shapes` (size and share of every shape),
  `... split <shape> [k=v]` (today's rivers kept, the land sorted into bands), `... ends <shape> [k=v]` (rivers ending
  by humidity); `node tools/drylands/far.js <folder>` (how far from river water the land lies). They print the numbers
  below and write a picture a seed.
- **A check that the dump is the real map:** shape 0 (today's) gives typical 2,635 across and 25.3 percent of land,
  the same as the map test's own figures (2,634 and 25.3 in `docs/plans/big-savannas-big-rivers.md`).

**Limits to keep in mind.**
- The grid is 32 blocks, so nothing under about 64 blocks is measured well (thin ribbons, short fades).
- The dump's biomes assume every zone has our table (true with no other biome mod).
- Distances are "as the crow flies" on the grid from river-biome cells, not from the water's edge.
- Section 5's numbers come from a rule applied offline to the dump. The land itself was not made, so how a river's end
  looks in blocks is not known.

## 3. The savanna's size (decided by the owner: 3,200)

Shape = (warm band from, warm band to, dry part to). Typical = the size of the savanna a random savanna spot lies in.

| Shape | Typical by seed | Middle | Biggest | Savanna of land | Forest | Jungle | Desert | Plains |
|---|---|---|---|---|---|---|---|---|
| 0.05, 0.60, 0.30 (today) | 2,070 2,850 2,960 2,419 | 2,635 | 4,919 | 25.3% | 18.6 | 0.7 | 1.6 | 9.0 |
| 0.05, 0.60, 0.45 | 2,944 3,004 3,071 2,537 | 2,974 | 5,459 | 27.5% | 18.0 | 0.2 | 1.6 | 8.4 |
| 0.05, 0.65, 0.45 | 3,086 3,004 3,205 2,657 | 3,045 | 5,586 | 28.2% | 18.0 | 0.2 | 1.0 | 8.5 |
| **0.00, 0.60, 0.30 (my pick)** | 3,906 2,991 3,036 3,403 | **3,220** | 5,343 | **29.1%** | 16.4 | 0.8 | 1.6 | 8.1 |
| 0.00, 0.60, 0.35 | 3,980 3,992 3,091 3,476 | 3,728 | 5,437 | 30.3% | 16.1 | 0.5 | 1.6 | 7.7 |
| -0.05, 0.60, 0.30 | 4,034 3,852 3,213 3,568 | 3,710 | 5,947 | 32.5% | 14.4 | 1.0 | 1.6 | 7.4 |

(Forest and the rest are shares of the whole map, sea included; the other 18 shapes are in the tuner's output.)

Widening toward the cool side (the first number) grows the savanna into forest and plains and keeps jungle and desert;
widening the dry part (the third) eats jungle and grows the size less. So 3,200 does not need the 30 percent limit
loosened. The map test's `TYPICAL_MOST` (3,000) would rise; `COVERAGE_MOST` (0.30) can stay.

## 4. Why the planned bands do not fit: the rivers

Minecraft draws a river wherever its weirdness noise crosses zero, the same in every biome. In a savanna (shape 0.00,
0.60, 0.30, all four seeds):

| Measure | The plans' figure | Measured |
|---|---|---|
| River to river, at the middles between rivers (10 / 25 / 50 / 75 / 90 percent) | about 500 | 128 / 155 / 219 / 272 / 362 |
| River biome's share of a savanna | with the floodplain 10% | 22.4% |
| Floodplain's share | | 18.7% |
| Absolute weirdness over the savanna (10 / 25 / 50 / 75 / 90 / 99 percent) | | 0.04 / 0.11 / 0.24 / 0.41 / 0.57 / 0.88 |
| Humidity over the savanna (1 / 10 / 25 / 50 / 60 / 75 / 90 / 99 percent) | | -0.56 / -0.32 / -0.19 / -0.04 / 0.02 / 0.10 / 0.21 / 0.29 |

Share of a savanna at least this far from river water:

| Seed | 64 | 96 | 128 | 160 | 200 | 250 | 300 |
|---|---|---|---|---|---|---|---|
| -3635740773639857461 | 44.4% | 20.4% | 9.3% | 3.8% | 0.8% | 0.1% | 0.0% |
| 1 | 50.1% | 26.4% | 14.3% | 7.3% | 2.3% | 0.6% | 0.1% |
| 20261106 | 48.3% | 25.1% | 13.6% | 7.1% | 2.3% | 0.6% | 0.1% |
| 424242 | 48.1% | 25.2% | 13.5% | 6.9% | 2.0% | 0.5% | 0.2% |

The brief's own width check needs 550 blocks between woodland edges for two 200-block fades and a 150-block core, so
land at least 275 blocks from water. Under 1 percent of a savanna is that far.

**Today's rivers kept, the land sorted into bands** (`tune.js split 8`, woodland reaching further from the river where
the land is wetter): river 22.4, floodplain 18.7, woodland 32.0, open woodland 13.3, **dry 13.4 percent**; the dry land
64 to 181 blocks across at its widest (10 to 90 percent); the fade a median 32 blocks.
Picture: `references/drylands/step1_first_try_seed_1.png`. The most dry land this route can give, with no woodland at
all, is 59 percent, and it would still have water every 220 blocks.

## 5. The proposal: rivers end where the land turns dry

**The rule, one number per spot.** Wetness t runs from 0 to 1 across a band of humidity: 0 at humidity `dryAt - fade` or
less, 1 at `dryAt + fade` or more.
- t = 1, the wet side: river, floodplain and woodland as today (today's land is the woodland).
- 0 < t < 1, the fade: the river and floodplain are t times as wide, so they narrow to nothing; the land between is
  open woodland.
- t = 0, the dry side: dry savanna. No river, no floodplain, no channel: the land's river carving is switched off, so
  the ground is level plain.
- The dryness number every later step reads (trees, grass, soil) is 1 - t, from the same humidity.

**Why humidity:** it is the land's own wetness map, the land shaping can already read it
(`savanna_flatness` masks by the climate), and it varies over hundreds of blocks, so the dry land comes in big pieces.

**Tried offline** (`tune.js ends 8 dryAt=0.08 fade=0.06`: dry below humidity 0.02, fully wet above 0.14):

| Seed | River | Floodplain | Woodland | Open woodland | Dry | Typical dry stretch |
|---|---|---|---|---|---|---|
| -3635740773639857461 | 7.4% | 5.9% | 11.7% | 14.7% | 60.2% | 1,756 |
| 1 | 6.3% | 5.8% | 12.2% | 15.4% | 60.1% | 1,696 |
| 20261106 | 6.2% | 5.1% | 10.6% | 15.3% | 62.5% | 1,556 |
| 424242 | 6.7% | 5.3% | 11.4% | 17.2% | 59.0% | 1,454 |
| **All** | **6.6%** | **5.6%** | **11.5%** | **15.6%** | **60.4%** | |

- Against the owner's 60 / 30 / 10: dry 60.4, woodland with open woodland 27.1, river with floodplain 12.2.
- The fade, wet land to dry land (10 / 25 / 50 / 75 / 90 percent): 32 / 45 / 64 / 96 / 136 blocks.
- Dry land across at its widest places: 128 / 181 / 283 / 448 / 640 blocks.
- Pictures: `references/drylands/rivers_end_seed_<seed>.png` (gold dry, olive the fade, mid green the woodland with its
  rivers; dark green and pale green are forest and plains outside the savanna).

Other settings, all four seeds:

| dryAt, fade | River + floodplain | Woodland | Open | Dry | Fade, median | Typical dry stretch |
|---|---|---|---|---|---|---|
| -0.05, 0.06 | 21.9% | 24.2% | 17.0% | 36.7% | 64 | 867 to 1,103 |
| 0.00, 0.08 | 18.2% | 17.1% | 22.5% | 41.9% | 77 | 949 to 1,150 |
| 0.10, 0.10 | 11.1% | 6.5% | 25.4% | 56.8% | 91 | 1,337 to 1,696 |
| **0.08, 0.06** | 12.2% | 11.5% | 15.6% | 60.4% | 64 | 1,454 to 1,756 |

At today's width (shape 0) the same rule gives almost the same split (dry 60.5 percent), with dry stretches 1,359 to
1,540.

## 6. What I know is wrong or unknown about the proposal

- **The fade is a third of what the owner asked for.** Humidity changes too fast across the land: a 200 to 250 block
  fade would need a humidity band about 0.5 wide, which is the savanna's whole range. A longer fade costs dry land or
  woodland (the table above).
- **The green is on a flank.** Wet means high humidity, and high humidity is the side of a savanna next to forest and
  jungle. So the rivers and woodland lie along that edge and the dry land reaches the coast and the far side. The
  brief says "the river is the center of each corridor ... deep dry land between them" and "avoid dry ground confined
  to the outer biome border". This layout is closer to a wet flank and a dry heart. The owner was told this and shown the
  picture, and asked for this second opinion before answering.
- **A river from outside stops at the dry savanna** and may start again on the far side. Minecraft's rivers have no
  direction, so nothing breaks, but it may look odd where a forest river meets the savanna's dry edge.
- **River ends are not seen yet.** By the rule a river narrows and shallows over the fade (about 65 blocks at the
  median) and stops. Whether that reads as a river dying out or as a cut-off canal is the thing I most want judged on
  real land before the owner sees it.
- **It changes the land's shape.** `tools/flat_savannas/flat_offset.py` makes the river's channel and the floodplain's
  pull from "peaks and valleys" and continentalness; the proposal adds humidity to that. The brief's milestone 1 says
  "change only the land classification". Risks I know from this code: the sea beside savannas (BUGS 616), loading speed
  (BUGS 649, `docs/plans/savanna-loading-2.md`), the land fingerprint tests, and the biome changing in steps where the
  land changes smoothly (a little water in a land biome near a step, as with the wide rivers).
- **The river life loses about 70 percent of its water** (river biome 22.4 to 6.6 percent of a savanna): hippo pods,
  crocodile nests, river mud, fish, otters, monitors, the python's water spots, the floodplain's figs and doum palms,
  oxbows. Their spawn caps count round a player, so a player at a river sees the same life; a savanna as a whole holds
  less. Impala herds are laid near water and buffalo and lions at pans, so the dry side has them only at pans.
- **Termites and Matabele** are not touched by the rule, but the dry side has no floodplain (where mounds do not
  stand), so more land takes mounds. Mound placing is Astra's to redo; I have counted nothing here.
- **Not measured:** Large Biomes worlds, the spawn search on the new shape, how many pans the dry side gets (pans keep
  48 blocks from rivers today, so there may be more), cost in world making.

## 7. What I looked at and dropped

- **Dry sand riverbeds** (the 7 December plan's "later" idea): the channels stay as sand. The owner: real ones fill
  with sand and dirt, and an empty channel every 200 blocks would look weird in the game. Dropped.
- **Every river kept as a thin creek through the dry land:** still a line of water every 200 blocks, and still a
  land-shape change. Not picked.
- **Fewer rivers everywhere** (a different river pattern inside savannas): the biomes read the same weirdness noise as
  the land, world-wide, so it cannot be stretched in one biome without a seam. Not tried.
- **A second noise choosing which rivers are real:** the same land change as the proposal, but rivers would be cut into
  pieces all over a savanna, not along one wet-to-dry line. Not tried.

## 8. Questions for Astra

1. Do the measurements in section 4 hold up? Is there a fault in how the river spacing was measured that would rescue
   the corridor layout?
2. Is "wet flank, dry heart" acceptable against "the river is the heart of each corridor", or should the owner be asked
   that directly before anything is built?
3. The fade: 65 blocks against the owner's 200 to 250. Is there a way to a longer fade that I have missed, or is the
   shorter fade the honest answer?
4. Is there a third starting idea that keeps deep dry land without ending rivers?
5. For Termites 2.0: does a dry side with no rivers and no floodplain help or hurt what you plan for mound placing,
   food and Matabele raids?

## 9. Where things are

- Branch `claude/drylands-map` (on GitHub), from `claude/honey-badger-game` at `77fbe9e9`. Read without switching:
  `git show claude/drylands-map:docs/reviews/drylands-map-findings.md`.
- Code: `savanna/src/main/java/com/antcolonies/savanna/gametest/SavannaWorldTests.java`
  (`stressDrylandsClimateDump`), `tools/drylands/tune.js`, `tools/drylands/far.js`.
- Pictures: `references/drylands/`. Notes: the last section of `docs/plans/dry-savanna.md`.
- Game code and data: untouched. `C:\Ant Mod` is on `claude/honey-badger-game`.

## Built (2026-12-12, for Astra)

Step 1 is built on Astra's recommendation (today's outline, rivers ending, the limit read as 31 percent): typical 3,125, 29.9 percent of land, dry 59.3 / woodland 26.1 / river and floodplain 14.3. How, the numbers and what is not checked: `docs/plans/dry-savanna.md`, "Step 1, as built". For Termites 2.0: every savanna land biome is in `#minecraft:is_savanna`; `Drylands.dryness(level, pos)` is the one place to ask how dry a spot is (0 woodland, 1 driest).
