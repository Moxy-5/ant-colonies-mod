# Real hunger: the hunters go out and find their prey

The user, 23 December 2026: "in real life they dont care and when there hungry they should actively seek out prey ... this is far
to restrictive I want a working lively world". And of the ecosystem: "we can always make adjustments later". Every number is a pick.

## What was wrong (counted)

- Nobody searched. In the user's two newest worlds no cheetah or hyena had an impala in sight (48 and 40 blocks); the nearest it
  could take stood 77 to 176 off.
- 19 of 42 impala herds were protected by "a herd that can spare one" (six grown or more).
- Four places over 8 game days (`docs/soaks/wild-count-2026-12-21-lion-fix.txt`): 11 kills by lions, none by cheetahs.

## The rules

- **A stomach** (`Hunger`): 1 full to 0 empty, emptied by the world's time, filled by each real bite. A kill alone fills nobody.
  FULL above 0.6: lazes, ignores prey. PECKISH above 0.35: takes a chance in its sight at its usual hours. HUNGRY above 0.1: goes
  out to find prey, up to 400 blocks off, at any hour. STARVING: the same, bolder (grown and strong prey, others' kills). Nobody
  starves to death.
- **Hours** are what it likes, never a lock: FULL and PECKISH ones keep their day; HUNGRY ones do not.
- **No herd is protected.** Kept only: a player's own animals, those in water, those already caught.
- **The search** (`PreySearch`): it walks in legs to the nearest prey it may take, then its own hunt takes over.
- **A catch anywhere.** The two-animal scenes play where they fit; where they do not, a plain chase and bite, never waiting.
- **Hunts still fail often**, and after a failed one a hunter rests before the next.
- **Aim:** about one hunt tried near a player each game day.

| | a full stomach lasts | so it is hungry after | a full meal |
|---|---|---|---|
| Lion | 48,000 ticks | 1.3 days | its bites as before (male 6, lioness 4, cub 2) |
| Cheetah | 36,000 | 1 day | 8 bites |
| Hyena | 60,000 (at 30,000 a clan ate ten impala in six days) | 1.6 days | 10 bites |
| Vulture | 16,000 | half a day | 4 bites |

- **Put down by a player** (egg, `/summon`, dispenser) every hunter starts starving (`Hunger.byHand`; the user, for testing), the
  river's too (crocodile, monitor, otter, bull shark, catfish, bullfrog: hungry at once). `/summon` with `{...}` after it skips
  this: Minecraft then sets nothing up.
- **The edge of the running land** (`LiveLand`): the game runs only the land about a player, and an animal past it stands still.
  Chases carried the cheetah and whole hyena clans over it, so the land emptied of hunters. They begin on no prey within 24 blocks
  of it, break off a chase 16 from it, and one near it walks back in.
- **A beaten pride learns** (`LionHunt.beaten`): a buffalo herd that drove a lioness off badly hurt is let be for a day by her whole
  pride, unless it starves. Before, they went back for the same guarded calf every few hours.

## Later, not now

The lioness and impala scene still plays seldom: she must start before the impala, which mostly means beyond the herd. Letting her
steal round the herd first should bring it (next).


Newcomers for emptied herds (the user: later); more prey (warthog, hare, gemsbok); meat seen in the jaws; what full and hungry ones
look like at rest (with the idle moments).
