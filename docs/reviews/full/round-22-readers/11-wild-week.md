# Reader 11: the animals meeting each other, and a week near one player

Paths: `A/` is `savanna/src/main/java/com/antcolonies/savanna/animal/`.

**Read whole** (imports skipped): `docs/plans/animal-lands.md`, `docs/plans/african-elephant.md`; in `A/`: `Anger`, `GivenUp`, `WarnMemory`,
`Wariness`, `HomeGroup`, `RemainsEntity`, `LandShares`, `SpottedHyenaEntity`, `SpottedHyenaGoals`, `VultureEntity` (from about line 65), `VultureGoals`,
`VultureFlight`, `CheetahEntity` (from line 71), `CheetahGoals`, `CheetahHunt`, `AfricanElephantEntity` (87 to about 1197),
`AfricanElephantGoals`, `GemsbokGoals`, `SwimOutGoal`; `framework/.../animal/PlayersOwn`, `framework/.../entity/body/Placement`; `worldgen/ElephantHerds`,
`worldgen/LandAnimalsModifier`; the life files of the elephant, hyena, gemsbok, impala, warthog, buffalo, lion, hare and crocodile.

**Read in part:** `CrocodileEntity` (85-180, 735-800, 880-1130, 2045-2850), `GemsbokEntity` (290-420, 485-910), `ImpalaEntity` (690-1420),
`ImpalaGoals` (`look`), `WarthogEntity` (685-970), `WarthogGoals` (`look`), `ScrubHareEntity` (395-600), `ScrubHareGoals` (`look`), `BuffaloEntity` (400-570,
840-960, 1155-1215), `BuffaloGoals` (1130-1735), `LionEntity` (260-332, 735-830), `LionGoals` (25-140, the start of `TemperGoal`), `LionHunt` (465-540,
625-800, 895-915, 1325-1500, only to follow a meeting), `HoneyBadgerGoals` (75-215), `MonitorEntity` (955-990, 1395-1530), `HippoEntity` (795-855, 1465-1615),
`EagleMind` (1225-1320), `Duets` (340-921), `TrueFloors`, `ElephantTests` (125-215), `SavannaMobCategories`, `SavannaEntities` (the groups), the land animals' biome
modifiers, `docs/LIVING-THINGS.md` (rules, group table), `docs/plans/vulture.md` (24-54), `docs/OPEN-BUGS.md` (by search); in Minecraft's source `Entity` (water at the
eyes), `Wolf` and `IronGolem` (whom they attack).

---

### 1 (B, proven): lions at their kill never get out of an elephant's way, and the elephant gores them to death one after another while they go on eating
**In play:** in the woodland or the open wood a pride has pulled down a buffalo at dusk or dawn, and an elephant herd, feeding or on its way to the water, comes
within about 12 blocks (10 for a lone bull). An elephant flares, rushes up and tosses the first lion. That lion does not get up, run or look round: it lies there chewing until it is dead, in
about ten seconds. Then the elephant turns on the next one that is eating. A lioness has 40 health and a male 50; each blow is 12. The dead are not replaced (lions do not
breed and are laid only with new land), so the pride can be gone after one evening. Lions that lie elsewhere do get up and trot off, as the plan says.
**Where:** `A/LionGoals.java:76` (`mayGo`), `A/LionHunt.java:1434`, `A/AfricanElephantGoals.java:249-300`, `A/AfricanElephantEntity.java:687-745`, `A/Anger.java` (`canBeFoe`).
**Proof:**
1. A lion's one answer to an elephant is `GiveWayGoal`. It may start only while `!l.placement.placed()` (`LionGoals:76-78`). Its comment means "anything but a hold on its prey".
2. A feeding lion is placed too: `feedLying` calls `l.placement.place(...)` every tick of the meal (`LionHunt:1434`), and `placed()` is true for a place set this tick or the last. So
   the goal cannot start for the whole meal: a bite every 200 ticks (`LionHunt:105`), 4 for a lioness and 6 for a male, 40 to 60 seconds.
3. The elephant minds every grown lion that is not frozen flat, eating or not (`AfricanElephantEntity:687`), warns at 10 blocks (12 with calves) and charges at 8 (9).
   Its rush ends 5 blocks from the lion (`RUSH_STOP`), so the next step, `HOLD`, is already inside the charge's reach: after 15 ticks it charges.
4. After a blow it goes back to `HOLD`, and 15 ticks later charges again. The 200 ticks after which it would let the lion be never run out while the lion stays. One round is the gore clip's 1.45 s and those
   15 ticks: a blow about every 2.3 s. A lioness is dead after 4, a male after 5 (their armour takes off about 2 in a hundred).
5. Being hit changes nothing for the lion: `Anger.canBeFoe` is false for an elephant, so neither it nor its mates get angry; the stagger is for buffalo only (`LionEntity.hurt`, 750); no line of the feast
   looks at a hurt; and the shove is undone, for its place is set again at the end of the tick (`Placement.afterTick`).
6. That lion dead, the elephant's next look finds the next grown lion within 18 blocks. Those not eating trot off, stand off 15 seconds and go back to the carcass, where the same can happen to them.
How often: not measured. They share both lands; an elephant site has water within 64 blocks and the elephants roam 56 round it, and prides live by the pans. An uncommon meeting, but it ends badly each time.
A lion holding on to a buffalo cannot leave either, but that one is meant and short.
**Tried to refute:** the elephants' test (`aHerdDrivesALionFromItsCalf`) shows a lion making off, but that lion has no kill. `HuntGoal.canUse` and `feastGoesOn` have no elephant or hurt in them (searched `LionHunt` for both).
Cubs are safe (`minds` leaves them out). Not in `OPEN-BUGS`.
**Fix:** in `GiveWayGoal.mayGo`, ask for a hold on prey (carried by it) instead of any placing, so a feeding lion gets up and gives way like the others; its hunt keeps the feast, so it comes back by itself. One line in
`LionGoals`; back at the carcass, `feast` clears `lyingAt` and looks for a spot anew, so nothing there needs to change. It changes play only in that lions leave a kill to elephants, as the plan has it.
`LionHunt` itself, which two sessions are changing, need not be touched.

### 2 (B, proven; how often is not measured): an elephant strolling by sets off a whole impala herd as if a lion had jumped out
**In play:** stand in the woodland and watch elephants feed near impala. Each time an elephant's short walk takes it to within 4 blocks of one impala, every impala within 24 blocks of that one explodes: high bounds
each its own way, a gallop, then the herd gathers 40 blocks on and stands watching for 20 seconds. The elephant did nothing but walk, or only turn round on the spot.
The plan says the others "step off at 4 blocks from one that walks up", and the elephant's own code calls it "a step aside as it walks up". The hyenas and lions do just that. Warthogs do the same as the impala: the whole
family within 16 blocks runs, up to 8 seconds, toward its burrow.
**Where:** `A/AfricanElephantEntity.java:682` (`scareReach`), `A/ImpalaEntity.java:790-796, 829, 857-885`, `A/ImpalaGoals.java:153`, `A/WarthogEntity.java:712-718, 745, 758`, `A/WarthogGoals.java:134`.
**Proof:**
1. `scareReach` is 4 for a calm elephant that walks (8 on its guard, 12 in a charge). `walking()` counts a turn on the spot too: the elephant's `tick` sets `movedTick` for a turn of over 1 degree.
2. The impala's `fleeReach` gives that number back, and `ImpalaGoals.look` calls `i.flee(runFrom, null)` for anything inside it, the same call as for a lion or a cheetah.
3. `flee` takes every herd mate within `EXPLODE_REACH` (24) along, sets `FLEE_TICKS` (600) and a meeting place `MEET_FAR` (40) beyond. There is no smaller answer for an elephant.
4. The distance is middle to middle and an elephant is 2.9 wide, so the impala is a good 2 blocks from its side: easily reached by a herd of 4 to 7 elephants walking to a new spot every minute or two in the impala's own pasture, or at the same pan at 10:00.
**Tried to refute:** looked for a gentler branch for elephants in `look`, `flee`, `startFleeing` and `FleeGoal`: none. No test covers it. The two share both of the elephant's lands at full share (`LandShares`), and an elephant site may even
share a chunk with an impala site (`ElephantHerds`, its class comment). The gemsbok has the same rule, but never shares a land with elephants.
**Fix:** for a calm elephant (`scareReach` of 4) only the impala or warthog that is too near walks 6 to 8 blocks aside and goes on grazing; the explosion and the run for the burrow stay for one on its guard or charging. A small new step in each, and
it changes how it looks: elephants and impala would graze side by side.

---

## Sound
Read from both sides and found to hold:
- **A crocodile and drinking elephants with calves.** It looked as if the herd would charge every crocodile afloat. It does not: resting afloat, a crocodile's eyes are just under the surface (feet 0.513 down, eyes 0.5 up, times its size), so it counts as under water and is not minded. One on
  the bank is charged, is startled into the water, and is then let be.
- **Two hunters on one prey.** A crocodile does not take a prey in a duet; if a crocodile grabs what a cheetah has, or the other way round, the duet is cut and both let go cleanly. The crocodile's hunt ends when its prey is ridden, dead, gone or taken from its jaws.
- **A hunter hurt while it holds prey.** The crocodile lets go after 8 damage and sinks away; one bite of a hippo is enough, and he then lets crocodiles be a while.
- **Revenge ends.** Elephant 300 ticks; hyenas 160, then they back off; hippo 400 ticks or 32 blocks; warthog 100 ticks; buffalo when the hurt calf is dead or the time is up. Nobody can be angry at an elephant, and a creative player is never a foe.
- **Hyenas and vultures at one carcass:** the vultures give way and circle, then come back; the carcass goes when its bones are cracked, and nobody is left walking to it.
- **A cheetah put off its kill** runs till it is 24 blocks from what scared it, nearly always still within reach of the carcass, and comes back to it, by a player who sits still too.
- **Wolves, golems and stock.** Wild wolves hunt sheep, rabbits and foxes by kind; golems attack only what Minecraft marks as an enemy, and none of our animals is. Tamed, named, leashed or saddled animals are spared by crocodiles and cheetahs. Our land hunters look for no villager.
- **Spawning room.** Every land animal that comes and goes has a group of its own, so none fills another's places. Impala, warthogs, buffalo, lions and elephants are laid with the land and counted in no group.
- **A week's numbers, worked out from the rules, not measured.** *Elephants:* a herd of up to 7 grows to 9 and stops; nothing hunts them. *Impala:* at most 11 round one place; a cheetah takes no more than one in three days and only from 6 or more grown, and crocodiles never go below 3
  other grown ones, so a herd shrinks but does not die out (the young are always fair prey at the water, so by a river with several crocodiles it may stay at about 4 grown). *Warthogs:* a family of up to 3 grown is spared by the same rule. *Gemsbok:* one in two mornings takes a grown one from a herd of 4 or more, births
  bring about one in three days for a herd, so the flats have a carcass about every other day, as the vultures' plan says; hyenas and vultures do not starve without one. *Lions* do not breed: only finding 1 and players make them fewer.

## Not reached
- The rest of `LionGoals.TemperGoal`, the tortoise, otter and python beyond their lists of fears, `RiverZones` (how many crocodiles a stretch of river really gets), the full plans of the cheetah, hyena and gemsbok.
- How often elephants really meet a pride at its kill, or a herd of impala: a count in the wildlife soak would tell.

## The table: who does what to whom

Lands (share; `LandShares`): W woodland, O open wood, F floodplain, G gold plains, D deadwood flats, T thornveld, S rocky steppe. "Laid" is with new land, kept for good; the others come and go round a player (cap in brackets).

| Animal | Where, how many | Hunts | Flees or gives way to (blocks) | Fights | Eats dead | Decided by |
|---|---|---|---|---|---|---|
| African elephant | W O; laid: 3-4 cows, 1-2 calves, a bull; one site in 3 a lone bull | nothing | nobody | players and grown lions (warns 9-10, charges 6-8; with calves 2 and 1 more); with calves also hyenas and crocodiles out of the water; who hurt it, 300 ticks | no | `minds`, `watch`, `hurt`, `GuardGoal`; others ask `scareReach` (4 walking, 8 on guard, 12 charging) |
| Lion | W O G T S; laid, by one pan in 3 | buffalo | elephant (its `scareReach` + 1.5; not while eating, finding 1) | players; who hurt it, but not buffalo or elephant | its pride's own buffalo only | `GiveWayGoal`, `TemperGoal`, `LionHunt` |
| Cheetah | G (1) | grown impala of a herd of 6 or more grown | lion 16, hyena 6, elephant, player 7 (3), who hurt it, 200 ticks | nobody | impala | `watch`, `CheetahHunt.mayTake`, `FeedGoal` |
| Spotted hyena | D (2; a clan of 3-5 and cubs) | nothing | lion 16 when fewer, elephant, player 7 (3) | bluffs at lions as a clan of 3 or more; who hurt it, 160 ticks | any land carcass, and bones (48 by night, 24 by day) | `watch`, `hurt`, feeding goal |
| Vulture | D (2; flocks of 2-4) | nothing | lion 10, hyena 8, cheetah at its meal 8, elephant, player 8 (4) | nobody | gemsbok, buffalo, impala under open sky within 96, by day | `givesWayTo`, `VultureFlight.findCarcass` |
| Gemsbok | D (6; herds of 2-4) | nothing | player 10, lion 16, crocodile 5, elephant; not hyenas | who hurt it or its calf, or when cornered | no | `danger`, `fight`; `toll` leaves the flats' carcasses |
| Impala | W O G T S, half on F; laid | nothing | player 8, lion 16 (24 at a gallop), cheetah 5-24, crocodile not under water 6, python 4, elephant (finding 2) | nobody | no | `danger`, `fleeReach` |
| Warthog | O T S, half on W F G; laid | nothing | player 7, lion 16, crocodile and monitor 5, python moving 4, elephant (finding 2) | players who hurt it or a piglet, 100 ticks | no | `danger`, `fleeReach`, `hurt` |
| Buffalo | W O T S, half on G; laid by pans | nothing | hunting lions; takes no notice of elephant, cheetah, hyena | who hurt it; bull and mother for a hurt calf; players too near | no | `BuffaloGoals` (temper) |
| Crocodile | the savanna's rivers (5) | at 4 blocks from water or in it: players, Minecraft's animals, impala, warthogs, hares, young buffalo; fish; others' hatchlings. Takes no grown impala or warthog with fewer than 3 other grown within 48, unless quite alone | hippo; startled by players and blows | a nest mother; else lets go and sinks | no | `isPrey`, `landPrey`, `spared`, `KeepClearGoal` |
| Hippo | rivers; pods | nothing | nobody | crocodiles near it, players in reach, who hurt it, 400 ticks | no | its charge goal (`nearestCroc`) |
| Scrub hare | W O F G T S (8) | nothing | player 6, lion 16, crocodile and monitor 6 (3 when lying up) | nobody | no | `danger`, `boltReach` |
| Rock python | W O F G T S (2) | small warthogs and the like | player, lion, crocodile | bites | no | `danger`, `RockPythonHunt` |
| Leopard tortoise | W O G T S (2) | nothing | player, lion, python, crocodile, monitor (into its shell); steps aside for buffalo, hippo, warthog, impala | nobody | no | its `danger` |
| Honey badger | all but D (1) | insects, hives | nobody: snarls at anything 0.8 wide or more that walks near | who hurt it, never an elephant | no | `HoneyBadgerGoals.look`, `FightGoal` |
| Water monitor | river banks (2) | crabs, snails, bullfrogs | crocodile 8, whoever hurts it | bites back 6 times in 10 | any remains near it, 3 bites | `HuntGoal.nearest` |
| Martial eagle | W O G T S; laid, by nest trees | hares grazing in the open | players at its prey | nobody | no | `EagleMind.findQuarry` |

Cheetah; hyena, vulture and gemsbok; and elephant live in three different sets of lands: they meet only at a border or by a spawn egg. A dead elephant, and what a cheetah leaves, is eaten by neither hyenas nor vultures in the world's own lands.
Minecraft's own animals are taken out of the savanna (`no_vanilla_mobs.json`) and come only with the player.
