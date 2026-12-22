# Driver ants (siafu): the swarm

Planned 22 December 2026; the user said yes to the idea and to the big carpet look. **Only step 1, a test, is built.** Colony insects are strictly
real, so what was read in a source and what is Claude's pick are kept apart below.

## The first rule: stay out of the Matabele and the termites

The user and Astra are revising the Matabele (`docs/projects/termites-2/Matabele.md` in Astra's copy), and Termites 2.0 is not in
yet. Astra's Phase 4 copy changes about 30 shared files, among them `Colony`, `Population`, `Nest`, `AbstractAntEntity` and
`AntNavigator`. So until both are merged:

- Driver ants change **no** file of the Matabele or the termites, and none of the shared colony files.
- The swarm steers round every Matabele nest and termite mound. They neither fight nor flee each other.
- The swarm's mind is its own code in the savanna mod. If it needs something from the framework, it is a new file there, naming
  no species.

## What the real ants do

| Read in a source | Where |
|---|---|
| A savanna colony (*Dorylus rubellus*, Nigeria, dry season) nested at the foot of a tree and mostly foraged from 18:00 to 10:00, out of the heat | Schöning and Moffett 2007 |
| It moved to a new home 67.7 m away, a hollow partly under a rock, carrying its stored prey along; the brood was still going out at 9:00 | the same |
| Workers line the trail in defensive positions; two ants often hold one big load, though the second hardly helps | the same |
| Raids up to 20 m wide sweep up whatever cannot get away, from insect eggs to dead mammals | the same |
| Termites are rarely taken: mounds are hard to enter and the termites plug the ways | the same |
| *D. burmeisteri* also lives in drier savanna; the biggest workers defend, catch and cut up prey | Schöning and others, ZooKeys (PMC13535510) |
| Raid width 10.3 m on average on Mount Kenya, moves 92.7 m (*D. molestus*) | Schöning, Njagi and Franks 2005, read only as a search summary |
| The queen is 40 to 63 mm, the largest ant alive; a home is kept from a few days to three months; they cut and hardly ever sting | Wikipedia, "Dorylus" |

**Not found in a source yet:** the workers' body length (about 3 to 12 mm is from memory), how a swarm's front starts and ends,
soil walls along the columns. Check before the models.

**Matabele and driver ants, for later.** Seen in the field: Matabele attacked on a trail pull the driver ants off each other's legs
(Beck and Kunz 2007, by its abstract). That Matabele move house because of driver ants is only argued (Longhurst and Howse), not shown.

## In the game (Claude's picks)

- **Size:** the insects' scale, 1 block is 30 mm. Workers about 0.1 to 0.4 blocks, the queen 1.3 to 2.
- **The swarm:** a front about 12 blocks wide, columns joining behind it into one trail home. Out from dusk to mid morning, so a
  player sees it in daylight at both ends.
- **What it does to the land:** crickets, beetles, locusts and spiders run ahead of it. What is caught is covered, cut up and carried
  home. It cleans a carcass (`docs/plans/prey-carcasses.md`). Big animals step aside. A player standing in it is bitten.
- **The march:** every few days the colony moves about 60 blocks, at night into morning, brood and queen in the column, soldiers
  along both sides. The new home is under a tree or a boulder.
- **How many:** about 100 real ants that catch, bite and carry, and a carpet of about 600 that are only drawn. A setting turns the
  carpet down for weaker computers.
- **Away from the player** the swarm is one moving patch worked out from the clock, not ants.

## Steps

1. **The carpet, first, as a throwaway test. Built 22 December 2026; the drawn ants pass, the whole scene is on the limit.** The
   question: 600 drawn ants and 100 real insects over a slope in at most 8 ms of the 16.7 ms a frame has.

   | On this computer, 1920 by 1080 (two runs) | Milliseconds a frame |
   |---|---|
   | 600 drawn ants (about 0.9 to 1.3 microseconds each; the plan asked for 5) | 0.5 |
   | 3,000 drawn ants (one run) | 2.5 |
   | 100 real Matabele, drawn as in play | 5.2 to 5.5 |
   | Both: the game's work on the usual frame | 6.7 and 7.5 |
   | Both: the usual whole frame | 7.2 and 8.5 |
   | Both: 1 frame in 20 is slower than | 9.2 and 14.5 |

   So the drawn ants cost next to nothing; **the 100 real insects are the cost**. A second finding: 600 looks like a sprinkle, 3,000
   like a carpet (`references/driver_ants/carpet_600_and_3000.jpg`). Recommended: about 2,000 drawn, and the real driver ants drawn
   this same cheap way whenever they only walk.

   **What the numbers do not cover** (the user stopped the measuring here): the user plays with Sodium and Iris, and these runs had
   neither; no shader pack; the two runs were on different slopes and the second was not quite alone on the computer; the insects
   walked on the spot, so no thinking, biting or carrying; nothing on the server; the view from inside the swarm.
   Later runs with other programs working read two to four times higher and are left out.

   To look at it: `/antcolonies driver_carpet [ants]`, away with `/antcolonies driver_carpet off`. To measure again:
   `python tools/driver_carpet_scenes.py film` (its top says how). The code is `client/driver/` in the savanna mod.
2. **The looks:** small worker, medium worker, soldier, queen. The user picks from pictures before anything else is built on them.
3. **The raid:** the front, the catch, the trail home.
4. **The home and the march.**
5. **Away and over days:** save and load, land not loaded, the insects they eat not dying out.
6. **After the Matabele revision and Termites 2.0 are merged:** what they do to each other, planned with the user and Astra.

Game tests, category `driver_ants`, about five: a colony is laid by the world itself; it survives save and load; a raid ends with
every ant home or counted; a march ends in a new home; the prey insects hold over days.
