# Driver ants: what the real ones do, and what we already know how to make

Read 22 December 2026, before planning (the plan is `docs/plans/driver-ants.md`). Nothing here is a decision unless it says
the user made it. **Read** = the paper itself. **Summary** = a search summary or a page about the paper: check it before leaning on it.

## Which one is ours

*Dorylus burmeisteri*: the driver ant of West Africa that also lives in drier savanna; the others there keep to wet forest
(summary of Schöning and others 2026). *D. rubellus* was watched in savanna too (Schöning and Moffett 2007). "Pitchy black" with
"pitchy red" legs and thorax (the 1840 description, read): Astra's Black Cherry fits.

## Sizes, and the approved models beside them

1 block is 30 mm. A worker's head width follows its length almost perfectly (Braendle 2003, read), so each approved model's own
head gives its true length. Lengths are without jaws and feelers.

| | Real | The model's head gives | In blocks |
|---|---|---|---|
| Small worker, Reed + Rush | heads from 0.4 to 0.6 mm up | 3.9 mm at a 0.6 mm head | 0.13 |
| Medium worker, D Lesser Guard | heads about 1.4 to 2.3 mm | 5 to 8 mm | 0.17 to 0.28 |
| Soldier, B Round | heads to 3.7 mm | 11.3 mm (14.5 with jaws) | 0.38 (0.48) |
| Queen, B Nocturne | *burmeisteri* 37 mm, *nigricans* 41 mm, one of each | 42 mm, approved | 1.4 |

Which heads count as "medium" is Claude's cut. There are no true castes, only one run of sizes: about half of all workers have heads of 0.9 to 1.3 mm, heads over 2.8 mm are rare
(read). So the user's wish for sizes that overlap is exactly real.

## Who does what

- **The smallest** mostly tend the queen and stay in, except on a move (read, 2026 paper). Out on a raid small ones squeeze into gaps
  and flush things out (summary).
- **Bigger ants defend more, but every size does some** (read). Big ones are commonest near the nest and on open trail; covered
  trail holds the small ones. Guards stand along the edges, head up, jaws wide open.
- **Touch the trail and they climb whatever touched it** and bite into it (read: a string, 15 seconds).
- **Loads:** prey is cut up; prey and brood are slung under the body; about 4 in 10 loads go by team, one ahead and the rest behind
  (summary, *D. wilverthi*).
- They are blind. All of it is smell and touch.

## A colony's life

- **Home:** clusters of ants in partly dug hollows under the ground (read), 1 to 4 m deep in galleries and rooms (summary); a lot of
  soil is brought up, about 35 kg a stay (read). In the savanna case: at the foot of a tree, then partly under a rock.
- **Stay:** 3 to 111 days, half of them 17 or less (*D. molestus*, read). No fixed cycle: they leave when food runs out nearby, now
  and then after a pangolin breaks in (summary).
- **Move:** about 93 m; it can take several days (read). The queen walks or is helped along in the column. Workers can form a living
  arch over the trail (summary).
- **Brood:** no batches, so eggs, grubs and pupae of every age lie side by side (summary). That is what makes Astra's whole set usable at once.
- **Queen:** 3 to 4 million eggs a month (read, *D. wilverthi*). If she dies the colony dies, or joins a neighbour. No emergency queen.
- **A new colony:** one colony splits in two, each half with a queen (read). No founding pair, no mating flight for her.
- **Males:** big winged "sausage flies" that come by night to lights (read). Workers take one in and pull its wings off (Wikipedia).
- **Neighbours:** two colonies that meet turn away; they do not fight (summary).

## A raid

- A mass pours out, fans into a front, columns join behind it into one trail. It ends by thinning and drawing back (summary).
- About 20 m an hour (Wikipedia). Front 10 m wide on average on Mount Kenya (summary), 20 m and more elsewhere (read).
- Routes look half random; the same ground is seldom raided twice (interview).
- Prey: insects, spiders, worms, snails, millipedes, carcasses (read). Things jump and run ahead of it. Termites almost never.
- In the savanna: out from about 18:00 to 10:00. Colonies are 3 to 4 times rarer there than in forest (summary).

## Who lives off them

Rove beetles that feel like an ant and walk in the column; small flies over it; flies that rob the carriers (seen round the columns);
birds that follow the raid for what flees; chimpanzees and pangolins that eat the ants. Matabele pull driver ants off each other's legs.

## What we already decided that binds this

- **Everything near a player is real; no drawn-only insects** (the user, "Honest sizes", 2026-11-09, `docs/DESIGN.md`).
- **100 to 120 real ones for army ants** (the user, 2026-10-14). The user said yes to a carpet of drawn ants on 22 December, then
  that 2,000 is far too many.
- **From Termites 2.0** (`docs/plans/termites-2-review.md`): every feeling has a cause; one small gesture kept for a whole life; an
  accident gets one more try; rare stays rare; you can follow one piece of food to the end. Approved scenes are kept as they are.
- Driver ants are the smaller project of the two (the user, 22 December).

## What our code can and cannot do for them (master, 22 December 2026)

- **Ready to use:** walking on walls, slopes and ceilings; passing in a crowd; a species as a data file with its own special parts; a
  real size for each ant; biting off legs, clamping on and rescue (insect against insect); a colony kept as numbers when nobody is near;
  carcasses that can be eaten piece by piece (`RemainsEntity.bite`).
- **A colony cannot move.** `Colony.center` is final and about everything measures from it. Nothing carries a grub or a healthy queen.
  The honey bees keep their own book outside `Colony` (`bee/HiveBook`, `HiveSwarming`) and do move: the pattern to look at first.
- **There is no pupa stage:** egg, larva, adult. Astra's pupae and pale new adults need one.
- **Nothing hunts wild animals for a colony.** Catching, cutting up, carrying and storing them is new. Wild insects are few, so one raid
  could empty the view: a limit on the catch from the start.
- **Crickets and beetles do not run from ants** (`PreyInsect`: only from players, the spider and animals 0.8 blocks wide or more).
- **The raid follows one trail to one termite spot.** A wide front with no target is new; the shape of its stages (each with a deadline,
  none waiting on one ant) is worth keeping.
- **Another colony's insect counts as a foe** (`Fights.isFoe`), so driver ants near a mound would raise its alarm. Shared file, frozen until
  Termites 2.0 is in: keep them far from mounds.
- **Cost:** 100 real Matabele take 5.2 to 5.5 ms to draw of a frame's 16.7; 100 real ants about 2 to 4.5 ms of the server's 50 (worked out,
  not measured). Astra's soldier has more boxes than a Matabele, the small worker far fewer.

## Sources

- Braendle, Hockley, Brevig, Shingleton, Keller 2003, Naturwissenschaften 90: 277 to 281 (read)
- Kronauer 2009, Myrmecological News 12: 51 to 65 (read)
- Schöning and others 2026, ZooKeys 1290: 185 to 226, https://zookeys.pensoft.net/article/192534/ (part read, part summary)
- Schöning and Moffett 2007, Biotropica 39: 663 to 667 (the savanna colony; read for the first plan)
- Schöning, Njagi, Franks 2005, Ecological Entomology 30: 532 to 540 (summary)
- Franks, Sendova-Franks, Anderson 2001, Animal Behaviour 62: 635 to 642 (summary)
- **Not read yet, the best one:** Tercel and others 2026, "The ecological world of driver ants", https://ecoevorxiv.org/repository/view/15381/
