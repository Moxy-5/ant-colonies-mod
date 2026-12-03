# Living things: the master list

(Moved out of CLAUDE.md on 2026-11-19; CLAUDE.md keeps the spawning rule in short. Add new living things here.)

Every living thing in the mod, built or planned, plants and fungi included, in one place. **Add new ones here as they are thought of** (status, then a pointer to where the detail lives); detail stays in `docs/DESIGN.md`. Status words: **BUILT** (in the game), **LOOKS** (in the model viewer only), **PLANNED** (agreed, not built), **IDEA** (talked about, not decided), **HELD** (set aside by the user), **DROPPED**. Realism rule: colony insects strict; everything else fun first, inspired by real life.

**Rule: every animal that should spawn by itself gets the spawning check list (user, 2026-11-16, "this spawning group glitch keeps happening ... make a rule for all future sessions").** Three animals in a row looked fine with spawn eggs and never spawned in the world (the crocodile twice, BUGS 218, then the crab and snail, BUGS 224), because eggs, `/summon` and a test's `helper.spawn` skip every check the world's own spawner makes. So, for every new animal (or any change to one's spawning), before calling it built:
1. **Pick its spawning group on purpose and write it in the table below.** A group's cap is shared by every kind in it, and kinds kept near the player (the river groups keep theirs within 96 blocks) fill it for good. A rare kind never shares a group with a common kept one; a kind gets its own group when it would. New groups go in `META-INF/enumextensions.json` and `registry/SavannaMobCategories`.
2. **Make its spawn check fit Minecraft's spawner**, which: draws **one random height** for a try and keeps it for the whole group (members only move sideways, so a check that passes at one exact height, such as "the block over the bed", almost never passes and spawns groups of one: allow any height in its column and set the animal down after, as `animal/RiverBed` does); picks the kind by weight **before** checking the spot suits it; then checks the placement type, the animal's own spawn rule, room for its box, and last `checkSpawnObstruction` (a land-mob base, `PathfinderMob`, refuses any water in its box: a land animal that spawns in water needs the water animals' answer, BUGS 218).
3. **Keep the quiet-savanna gate** (`worldgen/BigSavanna`: wrap its placement in the gate in `SavannaEvents`).
4. **Prove it with the world's own checks in a game test**, never an egg: count the spots each kind in its group passes on a scene built at a real height (the test arena lies at about y -42, below the sea-level bands; build at `level.getSeaLevel()` with absolute positions, as `crabsAndSnailsSpawnOnShallowBedsByThemselves` does), using the shared `worldWouldSpawn` helper in `RiverLifeTests`; check the animal is in its group's spawn list in its biomes; and say in the report how its spots and weight compare with its group mates'.
5. **Tell the user to check it in a new world** (spawns happen only in new or reloaded land and round a player who is not a spectator).

**Spawning groups (keep this table current):**
| Group | Cap round a player | Kept | Members |
|---|---|---|---|
| `antcolonies:river_fish` | 45 | within 96, gone past 128 | tilapia (groups of 2 to 5), catfish |
| `antcolonies:river_hunter` | 5 | within 96, gone past 128 | crocodile |
| `antcolonies:bull_shark` | 2 | within 96, gone past 128 | bull shark (alone, 80 apart, in water 4 or more deep; river zones: the coast's whole cap, one near inland, none elsewhere; 2026-11-22) |
| `antcolonies:river_bed` | 24 | within 96, gone past 128 | crab, snail |
| `antcolonies:river_bank` | 2 | within 96, gone past 128 | Nile monitor (alone, 80 apart) |
| `antcolonies:river_school` | 40 | within 96, gone past 128 | river barb (schools of 8 to 14) |
| `antcolonies:river_grazer` | 8 | within 96, gone past 128 | six-banded distichodus (groups of 2 to 4 in water 2 to 4 deep; its own group so it never shares a cap with the common tilapia or barbs; river zones near, mid and oxbow only; 2026-11-23) |
| `antcolonies:bullfrog` | 4 | within 96, gone past 128 | African bullfrog (ones and twos; its tadpoles later; was cap 12 in groups of 1 to 3: the user found too many, 2026-11-20) |
| `antcolonies:tadpole` | 16 | within 96, gone past 128 | bullfrog tadpole (schools of 6 to 10 in water 1 or 2 deep; its own group so its schools never fill the bullfrogs' 4 or the barbs' 40; 2026-11-23) |
| `antcolonies:hippo_pod` | 6 | kept for good | hippo: no spawn list since 2026-11-21 (BUGS 271): pods of 1 to 3 are laid with new land at pod sites about every 250 blocks of the near and mid-inland rivers (`worldgen/HippoPodFeature`, `PodSites`) and never removed; the group only keeps hippos counted apart; since 2026-11-24 the spawner tries it only once every 20 seconds (it has nothing to spawn: review R8-12) |
| `minecraft:misc` (vanilla) | none | kept for good | Cape buffalo (2026-11-25, my pick from the plan's fewer-rules check): never spawned by the world and never counted (the spawner never tries MISC, unlike a group with no spawn list, review R8-12); herds of 3 to 5 are laid with each new pan (`worldgen/BuffaloHerds`, called by `PanFeature`, about one pan to 192 x 192 blocks) and never removed; a spawn egg's buffalo joins the nearest herd within 16. African lion (2026-11-25, the same way): a pride laid with one pan in three (`worldgen/LionPrides`), never removed; a spawn egg's lion joins the nearest pride within 16. Martial eagle (2026-11-29, the same way): one laid with one giant tree in four (`worldgen/EagleHomes`, called by `GiantTreePiece`, about one eagle to 190 blocks of big savanna), never removed; a spawn egg's eagle takes the nearest tall tree within 32 as its home. Martial eagle chick (2026-11-30, the same way): laid only with a nest (`worldgen/EagleNests`, a third of new nests) or hatched from its egg there, never spawned; it fledges into an eagle that flies off and is gone once nobody is near (not kept), so eagles never pile up. |
| `antcolonies:river_otter` | 2 | within 96, gone past 128 | African clawless otter (ones and twos, often a mother and her pup, a quarter of them pups; was cap 6 in families of 2 to 4: the user found too many, 2026-11-22; near, mid and far inland rivers and oxbows, none at the coast or in the pans) |
| `antcolonies:fly_cloud` | 18 | within 96, gone past 128 | fly cloud (one or two at a spot, 4 to 12 flies; was cap 6, one at a time, kept within 64: tripled 2026-11-20, the user asked for more flies) |
| `antcolonies:scrub_hare` | 8 | within 96, gone past 128 | scrub hare (alone, weight 10, in every `#minecraft:is_savanna` biome through the quiet-savanna gate; on grass, coarse dirt or dirt at the ground's top with nothing over it but leaves, never in water or on mud; the first land kind from the spawner, kept near the player as the land plan's small life; the land plan's `LandPlaces` share not built yet: it lives on all the open savanna; 2026-11-28) |
| `antcolonies:rock_python` | 2 | within 96, gone past 128 | African rock python (alone, weight 10, 48 apart, in every `#minecraft:is_savanna` biome through the quiet-savanna gate; on grass, dirt, coarse dirt or sand at the ground's top with nothing over it but leaves, never in water or on mud; its own group, so the hares' 8 never crowd it out; one in 15 an old river giant of 10 to 12 blocks; 2026-12-02) |

(2026-11-21, river zones, built: every river animal's spawns also ask `worldgen/RiverZones`: none in water shut off from the sky, and each kind only up to its zone's share of its group's cap within 64 blocks, by coast, near, mid and far inland river and the still waters; the table of shares is in `RiverZones.SHARES` and `docs/DESIGN.md`, "River zones".)

(2026-11-22, oxbows and pans step 5, built: the still waters zone split in two, `OXBOW` (floodplain water: the old still waters' shares) and `PAN` (open savanna water: snails, bullfrogs and fly clouds only, which spawn there up to 24 over sea level; none of the river's fish, crocodiles, crabs or monitors); 1 in 3 deep oxbows on the hippos' rivers get a hippo pod laid with the land. Groups and caps unchanged; proved by `RiverLifeTests.pansKeepSnailsFrogsAndFliesOxbowsTheRiversAnimals`. Check in a new world.)

(2026-11-20 with the barb, built: `river_fish` cap 60 -> 45 (the user's number) and tilapia groups 2 to 5, to make room for the barbs; `docs/plans/prey-fish-and-frogs.md`.)

**1. Colony insects (strict realism; each a species profile on the framework)**
- Macrotermes (mound termite): workers, minor and major soldiers, king, queen BUILT; alates (winged) PLANNED (M9.5). Savanna mod.
- Matabele ant (Megaponera analis): majors, minors, ergatoid queen BUILT; colony splitting PLANNED (M9.5); moving house PLANNED (M8 step 6). Savanna mod.
- Red harvester ant (Pogonomyrmex): DROPPED (taken out 2026-11-23 with its desert mod; kept at the git tag `harvester-last`, design in `docs/archive/harvester.md`; maybe its own desert mod later).
- Leafcutter ants (Atta, Acromyrmex): IDEA (jungle mod).
- Army ants (Nomamyrmex, raiding leafcutters; savanna driver ants named only as a reason Matabele move): IDEA (jungle).
- Honeypot ants (Myrmecocystus, neighbours of the harvester): IDEA (desert).
- Driver ants (Dorylus, the savanna's army ants: huge nomadic swarms, one of the real reasons Matabele colonies move house; a real enemy of both our species): IDEA (user's list 2026-11-16). Savanna mod; strict realism as a colony insect. **Size of the job (talked over 2026-11-16):** likely well under the Matabele's, as the legs, bodies, fight system, prey pile, scent trails, the brain's away raids and moving house (M8 step 6, still to build, so it serves both) carry over; new are the swarm raid (a wide front sweeping all prey, no scouts or target, a new mind), the temporary underground nest, the carpet-of-ants look within the real-mob cap, and away swarms kept cheap (a moving patch worked out from the clock, as away raids are).
- Magnetic termites (Australian outback): HELD.

**2. Fungi and microbes tied to colonies**
- Termitomyces (the termites' garden fungus, comb and mushrooms on the mound): BUILT.
- Xylaria (takes a dead mound's garden, look B "antler forest"): BUILT.
- Escovopsis (garden mould of leafcutters): IDEA (jungle).

**3. Nest guests, parasites and insect enemies of colonies**
- Rove beetles in Matabele nests: PLANNED (no step yet).
- Snake-necked frog (lives in Matabele nests, breeds in pans): PLANNED with the guests.
- Phorid flies (lay eggs in leafcutter heads), guest ants Megalomyrmex, parasite ant Acromyrmex insinuator: IDEA (jungle).
- Seed-stealing guests of the harvester: IDEA (M6.5 backlog).

**4. River animals (savanna rivers, pans, oxbows; food chain algae -> tilapia -> catfish -> crocodile, side chain algae -> snail -> crab)**
- Nile tilapia (grazing schooling fish, 3 looks): BUILT; breeding (nest pit, mouthbrooding, fry) BUILT 2026-11-19.
- River catfish (eats tilapia, bites it in half): BUILT; breeding (rainy-night spawning in the shallows, eggs on the algae, dark young) BUILT 2026-11-19.
- Nile crocodile (basking, ambush, death roll, fishing, bank hauls): BUILT; males and females, courtship (head slaps, the water dancing on his back, the roll), nests in sand banks guarded by the mother, hatchlings carried to the water in her mouth, the crèche, banded young and teens: BUILT 2026-11-20 (animal life cycle step 4, not yet tried in-game); old giants (only 1 or 2 in a whole river system, huge and worn, the river's boss) PLANNED (`docs/plans/animal-life-cycle.md`).
- River crab (eats remains, scraps, algae, snails, and eggs since 2026-11-19): BUILT; breeding (big-clawed males, eggs under the female's flap, babies riding on her back) BUILT 2026-11-19; burrow with shells outside PLANNED.
- River snail (Garden spiral look): BUILT; breeding (clutches at the waterline) BUILT 2026-11-19.
- Helmeted terrapin (tears remains in groups, basks on crocodiles): PLANNED (next after the snail in the clean-up order).
- Nile monitor (eats crabs, snails and remains on the banks, hisses at players, basks; later raids crocodile nests and lays eggs in living termite mounds): BUILT 2026-11-17 (before the crocodile nests, the user's ask).
  - **For later (found by the viewer's Compare, 2026-11-19, the user: "save those for later"):** against its approved outline the 3D monitor covers 91 / 91 / 93 percent of the outline (side / top / front) with 84 / 84 / 82 percent of the model inside it: its tail curves lower than the outline's (side view), its legs splay a little wider than the outline's seen from the front, and its toes and claws stick out (the outline had none, so those are fine). Also 665 boxes, the most of any model (the crab 248, the Matabele 227). Look again with the user's picture in Compare before changing anything. (A first look also blamed a low-hanging belly in the front view: that was the tail lying behind, which the old outline picture had left out; fixed.)
- African tigerfish (fast pack hunter with big teeth, leaps at the surface, even at birds; was held back as a third hunter of the tilapia, now on the user's list; balance it against the catfish and crocodile): IDEA (user's list 2026-11-16).
- Electric catfish (slow, chunky, stuns fish and anything that touches it with a shock): IDEA (user's list 2026-11-16).
- Hippo (floodplain grazing at night, paths, hippo lawns; pods in the deep pools of the near and mid-inland rivers and oxbows, territorial, charging crocodiles that come near): BUILT 2026-11-21, not tried in-game yet (model v8 by Neon, approved; `HippoEntity`: pods in pools, afloat or on the bed by day, grazing on land at night, a warning yawn then a charge and bite, crocodiles keep clear, its own block moves). Pods rework BUILT 2026-11-21 (the user's first look: doubling, in the ground, vanishing, a barricade killing crocodiles; BUGS 271, 272): pods of 1 to 3 (a bull and his cows) laid with new land in the near and mid-inland rivers and kept for good, sharing the bull's pool; only bulls mind crocodiles, with a yawn and a bluff. Dung in its pool (afloat or standing) that barbs and tilapia crowd round BUILT 2026-11-23 (the food web's step 6). Calves and breeding, hippo paths and lawns, deep oxbows (the oxbow rework) and resting on banks by day PLANNED.
- Bull shark (*Carcharhinus leucas*, comes up wide rivers from the sea; coast and near-inland deep middle channel, alone and rare; `5.5` blocks base scaling `5.0–7.5` blocks in half-block steps with Look A Clean + Look B Scarred Old Bull, smooth fins, hollow mouth + serrated apex fangs, 12 custom clips): BUILT 2026-11-22 (branch `claude/bull-shark-e387b8`; `animal/BullSharkEntity`, `BullSharkGoals`: patrols the deep channel, hunts at dusk and night with the fin out, swallows barbs and tilapia, shakes catfish apart, breaches, bumps then warns then bites a swimmer, warns off crocodiles, keeps clear of hippos, spy hops; its own spawning group; `docs/HISTORY.md`; model and clips Neon's v14, `docs/handoff/bull_shark.md`; river zones, `docs/DESIGN.md`, "River zones").
- African lungfish (seals itself in a slime cocoon in drying mud, found by digging), annual killifish (eggs wait in dry mud, hatch when it rains): IDEA (mud pits, 2026-11-17; `docs/DESIGN.md`, "Mud pits and wallows").
- African river otter / clawless otter (*Aonyx capensis*, 2.6 blocks long; playful family groups, eats crabs by feeling under stones, fish and frogs; swims, dives, plays in shallows, rests on banks): BUILT 2026-11-22, step 1 (moves, swimming, diving, resting, shaking dry, fleeing, families; `docs/plans/otter-and-bull-shark.md`); hunting BUILT (step 2); moods and faces BUILT 2026-11-22 (seven moods, live face and tail, standing stances, ears A; `docs/plans/otter-play-and-fish.md`); play, the fish begging and the pet PLANNED (workshop `references/workshop/otter/versions.html`, faces `references/workshop/otter/faces.html`).
- River barb (small silver schooling prey fish, shallow water, flashes as it turns, bursts from a strike; food for young crocodiles and catfish; the tilapia cut back to make room): BUILT 2026-11-20 (designed by Claude, `docs/plans/prey-fish-and-frogs.md`); breeding PLANNED.
- Six-banded distichodus (the river's big plant-eating fish: grazes hippo grass mats and young reed shoots, groups of 2 to 4, bright peach-gold with six straight dark bands and red fins, 0.8 blocks; bolts into the reeds, leaps when scared; eaten by grown crocodiles and the bull shark): BUILT 2026-11-23 (the river food web's step 5; `animal/DistichodusEntity`, `DistichodusGrazeGoal`; the user's photo, Claude's design sheet from straight lines, shape and paint approved; `docs/plans/distichodus.md`, `docs/HISTORY.md`).
- African bullfrog and tadpoles (big ambush frog of pans and slow edges, half dug into the mud by day, bites a player who keeps coming, deep calling and wrestling males, the father guarding his tadpole school; tadpoles graze the algae; food for young crocodiles, the monitor and catfish): BUILT 2026-11-20 (the user's pick and picture, `references/inspiration/bullfrog.png`; same plan; was "river frog"); tadpoles BUILT 2026-11-23 (the river tie-up: schools spawning in the shallows, grazing algae, eaten by bullfrogs, hatchling crocodiles and catfish, froglets at the end of day 3 while fewer than 4 bullfrogs are near); breeding BUILT 2026-11-23 (part B: in the rain a female comes to a calling male, he clasps her, she lays a floating egg mat in the shallows that hatches into a school; the father guards eggs and school 3 days and never eats his own). Was on the land list as "Giant African bullfrog".
- Fly clouds (a cloud of 4 to 12 darting, buzzing flies drawn by one mob; bottle fly and house fly looks; food for the bullfrog's tongue, later barbs and young crocodiles; later on remains, dung and termite flights): BUILT 2026-11-20 (the user, "go for it"; `docs/plans/fly-clouds.md`); eaten by the bullfrog's tongue.
- Minecraft's cod, salmon, squid: kept out of savanna rivers (BUILT).

**5. Savanna land animals** (fun first; all IDEA unless marked; where each lives and how common it is: `docs/plans/land-animal-homes.md`, read it before building any of them)
- *5a. Bugs, spiders and other small creatures* (sizes beside the insects to pick by eye):
  - Giant African millipede (dead-wood and leaf-litter eater, curls up when touched): user's list 2026-11-16.
  - Giant African land snail (eats plants and rotting matter): user's list 2026-11-16.
  - King baboon spider (big burrowing tarantula): user's list 2026-11-16.
  - Giant devil's flower mantis (sits on plants, catches flying insects): user's list 2026-11-16.
  - East African lowland honey bee (wild hives in hollow trees, swarms; ties to the honey badger and honeyguide; fun first, not a colony insect): user's list 2026-11-16.
  - African spider wasp (big wasp that paralyses spiders, such as the king baboon spider, and drags them to its burrow; the user meant this, not the American tarantula hawk): user's list 2026-11-16.
  - Savanna whipspider (flat, crab-like, long whip legs, hunts at night under bark and stones; harmless): user's list 2026-11-16.
  - Sun spider (solifuge: fast, huge jaws, night hunter): user's list 2026-11-16.
  - Transvaal thick-tailed scorpion (dry savanna, sprays venom): user's list 2026-11-16.
  - Emperor scorpion (big glossy black scorpion; real home the wetter West African forest and savanna edges, a stretch for dry savanna, fine fun first): user's list 2026-11-16.
  - Antlions (larvae in sand pits that trap ants; a real link to the colony insects, pits in loose sand such as the coming sand banks): user's list 2026-11-16.
  - Dead-wood tenants, centipedes, scorpions.
  - African dung beetle (rolls dung balls away and buries them; an animal-kit proof pick; ties to the big plant eaters' dung and dung spreading acacia seed): user's list 2026-11-18.
  - Tadpole shrimp (eggs wait in dry mud), butterflies sipping at wet mud (mud-puddling, drawn as particles), mud wasps collecting mud balls: IDEA (mud pits, 2026-11-17).
  - Dragonflies (cheap cloud/ambient flyer over pans and oxbows; darts over hippo grass, feeds foam-nest tree frogs, bullfrogs, bee-eaters, chameleons, mantises): user's list 2026-11-26.
  - Savanna fireflies (cheap glowing cloud near damp grass and pans at night; night-time savanna life and food for bushbabies): user's list 2026-11-26.
- *5b. Reptiles and amphibians:*
  - African leopard tortoise (*Stigmochelys pardalis*, large dry-savanna grazer `~1.48` blocks at `0.62×`, domed chocolate-and-gold mosaic carapace, curved 3D beak, straight-back Cryptodira retraction with armored forearm shield, sunny basking sploot, 12 clips): LOOKS (ready for Java, `docs/handoff/leopard_tortoise.md`, workshop `references/workshop/leopard_tortoise/versions.html`, 2026-11-22).
  - Black mamba (fast snake, hunted by the secretarybird): user's list 2026-11-16.
  - Puff adder (slow, camouflaged ambush viper in dry grass; everyday snake prey for secretarybirds and honey badgers, and a watch-your-step hazard in tall grass): user's list 2026-11-26.
  - Giant African bullfrog: moved to the river animals (PLANNED 2026-11-20).
  - African rock python (*Python sebae*, floodplain & savanna giant constrictor; `8.0` blocks base scaling `4.0–12.0` blocks with Look A Savanna Adult + Look B Ancient River Giant `>= 10b`, 28-segment legless rig, lidless golden cat-slit eyes, fang-free 6-row Deep Crimson Vault mouth, 4-bone obsidian forked tongue, 21 clips incl. Hirose serpenoid slithers, swim, basking coil, open hiss-feint, coiled fortress turret, strike, constriction & gape yawn): **in the game since 2026-12-02** (`docs/plans/rock-python-game.md`: `animal/RockPythonEntity`, `RockPythonMind`; basks coiled 7:00 to 10:00, lies up coiled in shade to 16:00, then slithers to ambush spots, often by the water, creeps the last stretch and lies coiled there a few minutes; tastes the air as it stops or notices something, yawns after a long rest; hisses at a player within 5 and strikes within its lunge, two strikes and away; coiled, rears into its fortress and retreats watching; swims afloat; its body lies along the way its head went; no prey yet, so the constriction clips wait). BUILT.
  - Flap-necked chameleon (slow swaying walk, eyes turning on their own, colour changes, shoots its tongue at insects from bushes and acacias): user's list 2026-11-18.
  - Southern foam-nest tree frog (whips up white foam nests on branches over pans and the river; the tadpoles drop into the water below; a link to the pans): user's list 2026-11-18.
- *5c. Birds:*
  - Sociable weaver (giant shared nests built in trees; in real life often in camel thorns, so ours can use the giant trees): user's list 2026-11-16.
  - Greater honeyguide (leads honey eaters to bee hives): user's list 2026-11-16.
  - Secretarybird (walks the grass, stamps on snakes): user's list 2026-11-16.
  - Ostrich (biggest bird, runs fast, kicks, grazes the open grass; lays huge eggs): user's list 2026-11-16.
  - Red-billed oxpecker (rides rhinos, giraffes, zebras, picking ticks): user's list 2026-11-16.
  - Martial eagle (Africa's biggest eagle; soars high, stoops on monitor lizards, small antelope and game birds; a link to our Nile monitor): user's list 2026-11-18. Model and clips by Neon (`docs/handoff/martial_eagle.md`), its swoop on the scrub hare approved (the duet `eagle_snatch`); **in the game since 2026-11-29** (`docs/plans/martial-eagle-game.md`: `animal/MartialEagleEntity`, `EagleFlight`, `EagleMind`): one giant tree in four has an eagle, laid with the land 40 blocks over the tree's foot and kept for good; it perches on the crown's highest open branch top, roosts there 18:30 to 6:30, soars in thermals 24 to 36 blocks up within 64 blocks of its tree, stoops on grazing scrub hares from behind (one in three hears it and bolts: a strike at empty ground), takes one with the duet, mantles, eats it for 40 s and flies home; shy of players within 10 blocks (5 crouching); hares only so far. BUILT. **Its nest, egg and chick (2026-11-30, `docs/plans/eagle-nest.md`, Neon's eyrie, eggs and chicks):** a living eagle tree gets a nest in its main fork under the crown with the land (stage 2, one in three an old stage 3) and a pair; the nest holds an egg, a chick or nothing (a third each). She lays one egg every 20 days in her lined nest, keeps to it while it holds her egg or chick, flies in and out under the crown along its open side (`animal/NestLane`); the egg pips its last fifth and hatches after 4 days when someone is near; the chick (`antcolonies:martial_eagle_chick`, Neon's hatchling 3 days, brancher 3 days) plays its hatching, begs when a parent lands, sleeps at night and at midday, the brancher flaps its wings in bouts, and grown it fledges and flies away. Waiting for Neon: brooding, carrying food and sticks, feeding the chick, the juvenile coat. BUILT.
  - White-backed vulture (sky scavenger circling high in thermals over lion/hyena/wild-dog kills; living beacon for carcasses, squabbles with hyenas and jackals, cleans up big remains): user's list 2026-11-26.
  - Red-billed quelea flocks (cheap cloud mob like `fly_cloud` drawing a swirling flock of 8 to 12 tiny finches dipping at pans and roosting in camel thorns; sky life and prey for black mambas and raptors): user's list 2026-11-26.
  - Birds eating ants and termite flights; floodplain birds: carmine bee-eater (needs steep banks), herons, cranes, jacanas, flamingos, hornbills.
- *5d. Termite eaters:* aardvark (the user's earlier pick as first land animal; burrows reused by Matabele), aardwolf, pangolin (M9 savanna life; wear termite colonies down).
- *5e. Big plant eaters:*
  - African savanna elephant (tree shaper: knocks down and strips trees): user's list 2026-11-16.
  - Giraffe (browses the acacia crowns): user's list 2026-11-16.
  - Black rhinoceros (browser of bushes): user's list 2026-11-16.
  - Plains zebra (grazer, crocodile prey at crossings): user's list 2026-11-16.
  - Warthog (the king of mud wallowing: kneels and slides on its face; rubs on termite mounds after): IDEA (mud pits, 2026-11-17). The user's pick 2026-12-02 as prey in place of the dropped guineafowl: families of a sow and her piglets (4 to 6, the males alone), sleeping in old burrows backed in tusks out, kneeling to graze, running tail up, drinking and wallowing at the pan each day; piglets for the python and the martial eagle, adults for the lions. PLANNED (after Neon's impala).
  - Cape buffalo: BUILT 2026-11-25 (step 1, `docs/plans/buffalo.md`: herds laid with pans, graze, drink, lie down, the temper; Neon's model v12, the user: "perfect"). Calves BUILT 2026-11-25 with lion step 2 (`docs/plans/lion-hunt.md`: born to a cow with her bull, one at a time up to 7 buffalo near, at her side, grown in 6 days; the grown look made small until Neon's calf model). Step 2 (block moves, wallowing, river herds) PLANNED.
  - Olive baboon (bold social troops moving between sycamore figs and pans, flipping logs/stones for scorpions and bugs, raiding fallen fruit, standing up to leopards; also primate prey for leopards, martial eagles, pythons and lions): user's list 2026-11-26.
  - Antelope, wildebeest; floodplain grazers lechwe, puku, waterbuck, sitatunga, bushbuck; monkeys; dung spreading acacia seed.
- *5f. Big hunters and scavengers:*
  - African lion (prides): BUILT 2026-11-25 (step 1, `docs/plans/lion.md`: the pride laid with one pan in three, its den in a tree's shade, its day and roar chorus, the temper; Neon's models, coats and clips, `docs/handoff/lion.md`). Step 2, the hunt, BUILT 2026-11-25 (`docs/plans/lion-hunt.md`: dusk and dawn tries, spread, stalk and freeze, the rush and the grip, the carcass and the feast). Step 3 (cubs growing) PLANNED.
  - Cheetah (sprints), spotted hyena (clans, scavenge and hunt), African wild dog (packs): user's list 2026-11-16.
  - Black-backed jackal (nimble mid-size scavenger and hunter between meerkat and hyena; follows lion kills to snatch scraps, hunts small prey and dung beetles, yips at dusk): user's list 2026-11-26.
  - Honey badger (digs, raids bee hives, fights snakes): user's list 2026-11-16.
  - Leopard (gallery forest).
- *5g. Small mammals:*
  - Meerkat (mobs on dry open ground, a sentinel standing guard, digging burrows; eats scorpions, beetles and termites; real home the dry southern savanna, a stretch here, fine fun first): user's list 2026-11-18.
  - Lesser bushbaby / galago (nocturnal leaping tree mammal in acacia and sycamore crowns; glowing eyes at night, eats tree gum, fallen figs and night bugs/fireflies): user's list 2026-11-26.
  - Scrub hare (*Lepus saxatilis*; the first hare: lies up by day pressed flat in a scrape under a bush, grazes at dusk and night, bolts at the last moment and zigzags; prey for the martial eagle, jackals and lions): the user's pick 2026-11-28; its first model was deleted for a restart the same day (the 3D shape failed); the restart's brief, 3D shape and detail (approved) and paint are built from the one picture (`tools/scrub_hare_models.py`, `references/workshop/scrub_hare/angles.png` and `versions.html`), all its clips (idle, rest, hop, run, graze, wash, flat, death) are made and the martial eagle's swoop on it (a two-animal duet, `tools/eagle_hare_duet.py`) is approved; **in the game since 2026-11-28** (`docs/plans/scrub-hare-game.md` step 1 and 2: `animal/ScrubHareEntity`, `ScrubHareGoals`; lies up by day in a form in cover and sits tight till about 3 blocks, out from 17:00 to 7:00 grazing and hopping, sits up to watch at 12 blocks and bolts at 6 in a zigzag run of about 6.5 blocks a second; from the spawner, alone, its own group; the eagle's swoop waits for the eagle's entity). BUILT.
  - Helmeted guineafowl (*Numida meleagris*; flocks that roost in giant trees, walk the same path to the pan morning and evening, peck and scratch in the open by day, mob snakes with rattling alarm calls, run rather than fly and burst up into a tree; the rock python's first prey, waiting beside the path, and daytime prey for the martial eagle, whose hares come out only at 17:00): the user's pick 2026-11-30, to add before the python (hares bolt far too fast for an ambush snake). Model made by Claude (the user: "I'm actually gonna have you make this one"), remade from scratch from the user's AI sheet (2026-11-30): built cube by cube at a third of a pixel, v1 in the workshop (up to v20 by 2026-12-02). DROPPED (the user, 2026-12-02: "its hard to give them that unique detail to look good while at the same time 20-30 being loaded in a pack"; the model maker, `tools/helmeted_guineafowl_models.py`, its versions and draft game files kept, in git at branch `claude/guineafowl-still-pupils`).

**6. Desert and jungle animals (their own mods, later)**
- Desert: horned lizard (eats harvester ants), kangaroo rat, antlion, ant-eating spiders: IDEA.
- Jungle: armadillo, giant anteater, tamandua; frogs, birds, lizards eating flying queens: IDEA.

**7. Trees**
- Giant savanna trees, baobab, every age, dead stages, falls, heart rot: BUILT (M7.5). The umbrella thorn and camel thorn are Neon's remade
  acacias since 2026-12-01 (`docs/plans/acacia-remake.md`, forms A and B each, every age, dead stages, falls, fire, heart rot with no hollow,
  termite food): BUILT and in new land (step 8); today's umbrella thorn (N4) and camel thorn: DROPPED (new worlds only, in git at `78be698c`).
- Floodplain trees, sycamore fig (with fruit) and doum palm (with nuts), every age, dead stages: BUILT in new land; growing and dying in play PLANNED (floodplain trees step 8).
- Fever tree: DROPPED (the user, 2026-11-13).
- Whistling thorn with its ants: IDEA.
- Gallery forest trees (mahogany, ebony, sausage tree): IDEA (big floodplains).

**8. Small plants, grasses and water plants**
- River algae (look C, strands bitten off): BUILT.
- Blue and black grama grass (harvester seed food, plains and badlands): DROPPED with the harvester ant (2026-11-23; `docs/archive/harvester.md`).
- Dry savanna grass ("Dry Grass" block, termite food, bare patches regrowing): BUILT.
- Papyrus (stands 3 to 5 tall in shallow still water: oxbows and slow river stretches) and hippo grass (a floating fringe along slow banks and oxbows; hippos nibble it): PLANNED (the user, 2026-11-22; `docs/plans/papyrus-and-hippo-grass.md`). Reeds: IDEA.
- Elephant grass (very tall grass, 2 to 4 m, of the wetter savanna and floodplain; cover for animals): IDEA (user's list 2026-11-16).
- Water lilies on lagoons and oxbows: IDEA (big floodplains).
- Desert wildflower, refuse-pile gardens round ant nests: IDEA (custom plants list).
- Savanna colour plants (talked over 2026-12-02; the user wants plants that add beauty without turning the gold savanna green: green belongs by water, colour in the dry season comes from flowers): IDEA.
  - Dry open savanna: aloes (orange-red spikes in the dry season, sunbirds and bees), impala lily (fat-trunked succulent, pink flowers on bare stems), sickle bush (pink-and-yellow lantern flowers), devil's claw (hooked seed pods that catch on feet and drop off elsewhere, maybe the player's), resurrection plant (dead-brown till rain, green in hours; with seasons and rain).
  - After the first rains: fireball lily (red flower ball on a bare stem), flame lily (red-and-yellow climbing vine on bushes and small trees; flowers open green-yellow and age to crimson; poisonous, grazers leave it; big butterflies its main visitors, sunbirds sometimes). **Wait for seasons (the user, 2026-12-02):** these two and the resurrection plant are built with Serene Seasons, since appearing with the rains is their whole show; the flame lily first then (the user's favourite). Essential plants come first.
  - Rocky outcrops: candelabra euphorbia (tree-sized candelabra succulent).
  - Old termite mounds: a small greener thicket growing out of dead Macrotermes mounds (real: old mounds are fertile islands).
  - Carnivorous, wet spots: bladderworts (floating in pans and still pools, small yellow or purple flowers above, traps that catch larvae and new tadpoles), sundews (red sticky rosettes on wet pan edges, catch small insects). No flytraps or pitcher plants on African savannas.

**9. Fungi on wood and ground**
- Bracket fungi of heart rot (knob, young, grown, old, tiers): BUILT.

**10. What life leaves behind (not alive, but part of the food web)**
- Prey pile and termite remains in Matabele nests: BUILT.
- Fish remains (catfish, torn catfish, tilapia, tilapia half; 4 stages): BUILT.
- Scraps film, crocodile droppings, broken snail shells: BUILT.
- Dead wood, pulp heaps, baobab fibre, frass (termite food): BUILT.
- Fallen figs and doum nuts: BUILT.
- Remains of big land animals (our own only, never vanilla mobs): PLANNED with those animals.
- Mud pits and wallows (spawn near water, some made after rain, dry and crack; animals roll in them, mud on their bodies, rubbing posts on trees and termite mounds, life waiting in the mud): IDEA (the user, 2026-11-17; `docs/DESIGN.md`, "Mud pits and wallows").
