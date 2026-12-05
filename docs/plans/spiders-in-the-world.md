# The spiders and their insects out in the world (planned 2026-12-05)

The user, 2026-12-05: "lets start putting the spiders into the game first lets plan it out". This is the tarantula
plan's step 3 (`docs/plans/tarantula-and-prey-game.md`, "In the world") and the hunt plan's part G
(`docs/plans/spider-hunt.md`), planned in full. Today the king baboon spider, the armored ground cricket, the Picasso
shield bug and the sun beetle come only from spawn eggs (`MobCategory.MISC`, kept for good). Animals are fun first: every
number here is my pick, inspired by the real animals.

## The idea in one line

Spiders are **laid with new land in their burrows and kept for good** (as the buffalo, lions, eagles and warthogs are);
the insects **come from Minecraft's own spawner, near the player, and come and go** (so the spiders can never empty
the grass, and there are always some round a player to watch).

Why the two are different: a real king baboon lives years in one burrow, and the burrow is blocks the world has to make,
so it is laid with the land. Insects are many, small and short-lived, and the hunt needs new ones every night, which is
what Minecraft's spawner does well.

## What a player sees

- **By day,** walking the savanna, now and then a small silk-ringed hole in the grass (about one to every 64 blocks).
  Stand by one a couple of seconds and the spider comes up the shaft and rears up at you (already built).
- **At dusk** the spiders come up and sit in their mouths; from 19:00 the hungry ones go out and stalk.
- **All day and night** insects in the grass round the player: crickets grazing at night, shield bugs on plants by day,
  sun beetles flying flower to flower on sunny days. Most hide in a plant in their off hours.

## Step 1: the insects spawn by themselves

- **Their own spawning group** (`antcolonies:savanna_insect`, in `META-INF/enumextensions.json` and
  `registry/SavannaMobCategories`): all three insects together (they are the same kind of thing, all come and go, none
  is rare beside a kept one, so the list's rule allows one group). **Cap 40** round a player (my pick: about 20
  crickets, 12 shield bugs and 8 beetles at a time), friendly, spawned every tick as the river's groups are.
- **Kept near the player, not far out (my pick, different from the other groups):** the group's removal distance is
  **64 blocks**, not 128. Minecraft then spawns them only 24 to 64 blocks from a player, so all 40 are where they can be
  seen and hunted, not spread thin out to 128 blocks. Past 32 blocks, after 30 seconds unseen, Minecraft takes one away
  now and then, and spawns new ones; within 32 they stay. Never removed while named, carried in a spider's fangs or in a
  catch.
- **Where:** in `#minecraft:is_savanna` biomes through the quiet-savanna gate (`BigSavanna`), crickets weight 50 in
  ones to threes, shield bugs 30 in twos to fours (they gather on the same plants), sun beetles 20 in ones and twos.
  Each spawns **inside a plant it hides in** (the insects' own cover: short or tall grass, a fern, a dead bush, a dry
  tuft) on firm ground, never in water. So they appear where they belong, already in cover.
- **The spawning check list** (CLAUDE.md): the group in the table in `docs/LIVING-THINGS.md`; the spawn rule fitted to
  the spawner (one height per try, the kind picked by weight first); a game test with the shared `worldWouldSpawn`
  (`RiverLifeTests`) on a grass scene at sea level: each kind passes in grass, none on bare ground, in water or outside a
  big savanna; and a test that a carried or caught insect is not removed far from a player.
- **Measured in the step:** the server's time a tick with 40 insects round a player (unknown today; the cap comes down if
  it costs too much).
- An insect from an old spawn egg now goes away when no player is near (test worlds are disposable).
- **As built (2026-12-05, `claude/spider-insects-spawn`):** the group `antcolonies:savanna_insect` (cap 40, friendly,
  spawned every tick, removed past 64 blocks); the three insects in it (`registry/SavannaEntities`), their spawn rule
  `PreyInsect.canSpawn` (a plant `SmallCreature.cover` takes, firm ground under it, no water in or under it) through the
  quiet-savanna gate (`SavannaEvents`), the spawn list `biome_modifier/savanna_insect_spawns.json`. **Changed from the
  plan (my pick, fewer rules):** kept within 64 and gone past 64 at once, one number (`PreyInsect.KEEP_NEAR`, the group's
  own removal distance), so Minecraft never takes one away now and then between 32 and 64 (a stalk takes a minute or
  two and would lose its cricket); kept too while named, led, in a catch or held in fangs. Tests (`land`):
  `SmallCreatureTests.savannaInsectsSpawnByThemselvesInTheGrass` (the group, every savanna biome's list, the world's own
  checks: each passes in short grass, a fern, a dead bush, a dry tuft, a poppy and tall grass's lower half at the
  plant's height only, never on bare grass, in a berry bush or over water; 189 of 1,134 draws over a grass field, one
  height in 6 of a column's, the same for all three), the hunt test's catch and carry kept far from a player.
  **Measured** (`stressFortyInsects`, alone, 40 on a field 7 times denser than the world's): **0.98 ms a tick at 22:00
  (crickets out) and 0.56 ms at 12:00**, 0.025 and 0.014 ms each (an ant's 0.02): about 2 % of a tick, so the cap stays.

## Step 2: the burrows laid with new land

- **`worldgen/SpiderBurrowFeature`** (and a `spider_burrows.json` biome modifier, as `warthog_families.json`): sites about
  one to every 64 blocks (the shared site spacing, `RiverSites`, as the warthogs'), in open savanna of a big savanna
  (not the floodplain, which floods, and not the river), at least 16 blocks from where a termite mound will stand (the
  warthogs' rule, shared, so a growing mound never buries one).
- **The spot:** up to 24 tries in the site's chunk for flat ground (the mouth and its 8 neighbours at one height, so the
  silk ring lies whole as on the approved page) where the burrow fits (`SpiderBurrow.unfit`: solid ground round the shaft
  and chamber, nothing standing on the mouth's place). The chamber's way picked at random.
- **The spider:** one grown spider (0.75 to 1.1 of its size, male or female by its life file; no spiderlings, since the
  mouth's footholds are made for grown ones) laid resting in its chamber (`KingBaboonSpiderEntity.inBurrow`, made to work
  while the world is made), never from the spawner, kept for good. Laid during the night, it comes up and sits at once.
- **Tests (`worldgen`, `land`):** a site lays a whole burrow with its spider in its den; none on a slope, in water or by a
  mound place; a spider laid at night comes up and sits.
- **To check in a new world** (only new land gets burrows, as with the warthogs).
- **As built (2026-12-05, `claude/spider-insects-spawn`):** `worldgen/SpiderBurrowFeature` (registered in
  `SavannaFeatures`, its configured and placed feature `spider_burrows`, the biome modifier `spider_burrows.json` at
  `top_layer_modification`, the warthogs' step); sites by `RiverSites` (64 apart) on open savanna (`MudSites.dryLandAt`)
  in a big savanna, never a warthog site's chunk; up to 24 tries in the chunk 2 blocks in from its edge, each a grass
  block with its 8 neighbours at one height and `SpiderBurrow.unfit` passing (the chamber's way the first of the four
  that fits, from a random start); a spot within a mound place's keep-off is skipped without costing a try (my pick, so a
  site half under a mound's keep-off still finds a spot); the spider by `KingBaboonSpiderEntity.inBurrow`, now for any
  level a spider can be added to (`MobSpawnType.CHUNK_GENERATION`), grown, resting, kept for good (`MISC`, never
  counted). Measured on the 3 ground seeds (`SavannaWorldTests.spiderBurrowSitesComeAbout64BlocksApart`, `worldgen`):
  7,568 chunks of open savanna, 415 sites, **one site to a square 68 blocks on a side**; 13 % have a mound place within
  16 of their middle. Laid in the arena (`SpiderBurrowTests.newLandLaysASpiderInItsBurrow`, `land`): whole burrows with
  all 8 silk threads and a grown spider on flat grass, none on stepped ground, under water or on coarse dirt; at 22:00
  each comes up and sits. **Not yet seen:** how often a site on real savanna ground finds no flat spot (the step 3 soak
  reads the feature's `[world animals] spider burrow site` lines).

## Step 3: the check and a soak (the hunt plan's part F folded in)

- `python tools/verify_animal.py` on the four.
- **A soak of 3 nights** on new savanna land with the burrows and insects laid by the world itself: how many spiders
  near a player catch something each night (the aim: most of those within 64 blocks of the player catch one a night),
  how many insects of each kind are round the player, what the insects and spiders cost the server. One tuning of the
  cap and the spacing from the numbers, not a series of tweaks.
- A full test run (step 3 of the plan), then the animation steps written as a hard rule (the hunt plan's last item).

## Later, the user's call: digging a new burrow

A spider whose burrow is broken (or one from a spawn egg) lives as today: it sits at its home spot with no hole and still
hunts. Real tarantulas dig a new burrow over a few nights, pushing the soil out in balls. In the game that would mean the
burrow appearing stage by stage at dusk with new digging clips made offline first (Neon's `dig_bulldoze` is for open
ground). Left out of this plan: it is a step of its own. *Planned 2026-12-05: `docs/plans/spider-dig.md`.*

## The game balancer's check

- **Insects against spiders:** 40 insects between 24 and 64 blocks of the player is about one to every 300 square
  blocks; a spider's 12-block search covers about 450, so a spider near the player meets one or two most nights (it
  needs one). Spiders out past 64 blocks find none: nobody is there to see, and they never starve.
- **Spiders near a player:** at one to 64 blocks, about 7 within 96 blocks and about 20 within the usual 10-chunk
  simulation reach. By day they are in their chambers looking round once a second, so they cost next to nothing; at
  night each looks for prey every 4 ticks.
- **A player watching one burrow all night:** Minecraft never spawns within 24 blocks of a player, so the insects round
  the burrow are the ones already there when the player came (they stay within 32) and the ones that walk in (crickets
  come to a bolus within 8 blocks). Enough for a hunt the first night; a second night in the same spot may be quiet.
  That is Minecraft's own rule and not worth fighting.
- **Against the other groups:** hares 8, pythons 2; 40 insects is many more, but each is a tenth to a third of a block
  and most sit still in a plant. The tick cost is measured in step 1 before the number stays.
- **Termites and ants:** they never meet the spiders (different scales, the tarantula plan's sizes); the 16 blocks from
  a mound place keeps burrows off the mounds.
