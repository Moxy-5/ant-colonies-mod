# Driver ants (siafu): the swarm

Planned 22 December 2026; the user said yes to the idea and to the big carpet look. **Nothing is built.** Colony insects are strictly
real, so what was read in a source and what is Claude's pick are kept apart below.

**Changed since, the same day:** the user found 2,000 ants far too many, and wants colony life first, as animations, before anything goes into the
game: `docs/plans/driver-ants-animations.md`. The crowd's size below (100 real, 600 drawn) is open again. The models are chosen (Astra's).
The facts are checked and longer in `docs/research/driver-ants.md`.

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

1. **The carpet, first, as a throwaway test.** 600 drawn ants and 100 real ones over a slope. Pass: at most 8 ms of the 16.7 ms a
   frame has, measured on the user's computer. A far Matabele costs about 48 microseconds today, so the drawn ant must cost about 5;
   that is a guess until measured. If it fails, the crowd's size goes back to the user.
2. **The looks:** small worker, medium worker, soldier, queen. The user picks from pictures before anything else is built on them.
3. **The raid:** the front, the catch, the trail home.
4. **The home and the march.**
5. **Away and over days:** save and load, land not loaded, the insects they eat not dying out.
6. **After the Matabele revision and Termites 2.0 are merged:** what they do to each other, planned with the user and Astra.

Game tests, category `driver_ants`, about five: a colony is laid by the world itself; it survives save and load; a raid ends with
every ant home or counted; a march ends in a new home; the prey insects hold over days.

## Digging by cubes (the user's idea, 22 December, after the digging film; not built)

Driver ants would be the first here to take a block apart cube by cube instead of the whole block going at the last bite. How it stands today: `DigGoal` counts bites (plain
dirt about 6) and the block vanishes at once; only the baboon spider's dig sinks in steps, 4 pixels at a time in one fixed shape (`SpiderDigBlock`).

Claude's proposal, to be agreed: cubes of 4 pixels, 64 to a block, taken from whichever side the ant stands at. A block becomes "being dug" at the first bite, remembers which
cubes are left, and turns into air at the last one, so only the few blocks being worked on are special. A cube is a little bigger than a medium worker and far bigger than the crumb in the film: several bites loosen
one cube, each bite carries out a crumb. The heap outside grows by the same cubes. Built into the shared framework as something a species turns on; the termites stay as they are.
Open: the pace (64 cubes against today's 6 bites), whether ants walk in half-dug blocks or wait, what a player gets from breaking one. Waits for Astra's shared nest changes to land.

**Half-size tunnels (the user's idea, 23 December; not decided, the user will pitch it to Astra).** Tunnels half a block wide and half a block tall (8 by 8 pixels, 16 cubes a block of
tunnel instead of 64). Seen in `tools/half_tunnels.py`. Measured mid-walk, legs out, in pixels wide: termite worker 1.7, minor soldier 2.1, major soldier 3.9, king 5.3, Matabele minor 3.0,
usual big Matabele 5.7 (3.1 tall), the biggest (18 mm) 6.8. So everybody but the grown termite queen fits as they are; two big Matabele ants cannot pass side by side. At 70 percent they
can (4.0 each), but then a big one is 5.6 long against the major soldier's 6.4. Claude's other way: keep their size and let one pass on the ceiling (3.1 + 3.1 is less than 8).

**The order (the user, 23 December).** Nobody is shrunk: the Matabeles stay full size and draw their legs in underground (the user: "I love that idea"). First that walk, which is Claude's (agreed with
Astra), then digging by cubes in today's tunnels, then the half-size tunnels. `Nest.java` and `DigGoal.java` wait until Claude and Astra have agreed on the shared methods. Nothing of it is in the game yet.
Numbers and the agreement: `docs/reviews/half-tunnels-answer-to-astra.md`.

## New order (the user, 22 December, after the six half-tunnel sessions): driver ants first

The half-size tunnels are for the driver ants first. Astra then takes the finished code for the termites and the Matabele and adjusts it. This replaces "The order" above; the join with
Termites 2.0 is no longer needed first. The legs-in walk, the termite bundle and the rescue wait on their branches for Astra.

How it stays out of Astra's files (Claude's proposal, not started; waits for the user's go): the driver ants dig with a goal of their own on the cube block's `dig`, and hand their finished rooms to the shared
nest with `Nest.settle`, as `MatabeleNest` does today. So `Nest.java` and `DigGoal.java` stay as they are.

1. Side by side: the ants in the game (small, medium, soldier, queen, brood: models, sizes, spawn eggs, walk); the ten films as game clips; walking in half-size tunnels (`half-tunnels-walking.md`, its steps 1 to 5);
   the home drawn out on paper (where, how deep, rooms, who digs what).
2. The home: a queen and her first workers dig in at the foot of a tree, cube by cube; eggs, grubs, feeding. About 100 to 120 ants when grown.
3. With the user: the raid, moving day, the living curtain, fights in tunnels.
