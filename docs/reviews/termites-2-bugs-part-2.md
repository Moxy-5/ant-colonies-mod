# Termites 2.0 bug search, part 2: the life

21 December 2026, by Claude with 12 agents, reading only. Nothing was changed. Covered: the young, finding food, the garden, caring for each other, alarms, and the wedding flight from the exit to the new nest. Part 1 is [the bones](termites-2-bugs-part-1.md).

All of this is in the two Termites 2.0 test games. None of it is in the normal game.

The agents reported 32 finds. The checkers were stricter this time: they threw one out, found one already known, and marked two as not proven. Without the doubles, **20 bugs** and **5 choices for you** are left. Claude read the code of 1 to 8 again. Full details: [termites-2-part-2.md](full/termites-2-part-2.md), under the names in brackets.

## What works

The agents were also asked which promises the code keeps. By reading, these hold:

- The first five are always three small workers and two big ones.
- One piece of grass makes exactly one layer in the garden, and a handoff never waits for ever for a partner who has gone.
- One winged adult leaves once and only once. A flight cannot make a colony twice.
- An egg always has exactly one owner, also when its carrier dies.
- Alarms end by themselves, and nobody is buried by the plug.
- A nurse who is interrupted loses no food.

## The bugs you would notice

1. **Colonies with the old mound also starve beside their garden when you are away.** This is a second cause, next to number 2 of part 1. Once a few layers of old comb are eaten, the game counts all the fungus as gone. Daughter colonies have the old mound, so it hits them. The two must be mended together. *(garden-1)*
2. **The king's daily meal cancels the wedding flight.** He asks for food after exactly one day, and the flight rule says he must have eaten less than one day ago. So he counts as neglected every day, and the colony has to earn its readiness again. At the wrong hour that costs the whole dusk. *(care-2, flight-start-1)*
3. **Closing and opening the world cancels the coming flight.** The colony must see the weather on every single tick, and loading always misses a few. *(flight-start-2)*
4. **In a daughter colony, a small worker can starve with grass in her jaws.** Only a young big worker may take it from her. If there is none, she never puts it down, and with full jaws she cannot eat. *(garden-2, grass-story-1)*
5. **A pair walking to its new home stops for good in front of something wide,** like the mother's own Cathedral. *(flight-land-2)*
6. **Standing close to watch a pair dig stops them.** After about two minutes they give up. Animals do it too. *(flight-land-4)*
7. **By day, grass grows into the nest a pair is digging,** and they give it up because the ground has changed. *(flight-land-1)*
8. **When one pair closes its nest, the pair digging next door is thrown out.** *(flight-land-3)*

## Rare or small

9. Before a daughter colony has its first comb, a dead termite is carried from bed to bed without end. *(life-story-1, garden-3)*
10. A daughter colony cuts grass 11 to 15 blocks away for its first comb, but only accepts grass from within 10. *(forage-2)*
11. If a daughter colony fails before its first garden, the queen starves but the king lives on alone for ever. *(care-3)*
12. A flier that fails over water or leaves hangs in the air for good. *(flight-land-6)*
13. An open flight exit cannot be closed when the colony has no soldier left. *(alarm-4)*
14. The colony remembers 32 plants and never drops useless ones, so a full list blocks new finds. *(forage-1)*
15. A piece of grass dropped lower than the nest entrance is never picked up. *(grass-story-2)*
16. While you watch the garden, hungry older workers can keep walking to comb they may not eat yet. *(forage-3)*
17. Eggs and young winged ones of a colony that died out stay in the old nest for ever. *(young-3)*
18. Phase 8 lacks three alarm repairs that Phase 7.1 already has. *(alarm-3)*
19. A second bite nearer the nest can put the seal on the wrong side of the hole. Not proven. *(alarm-2)*
20. For the joining: the flight only knows the test scene's own weather. With the real sky, landed adults could freeze. Not proven. *(flight-start-4)*

## Your call

These touch how the termites live, so they stay as they are until you decide, with Astra where it is their design. A to F are in part 1.

- **G. A daughter colony never gets more than one soldier, and never a big one.** So it can never send out a flight of its own, and the family line ends with it. *(young-2, alarm-5)*
- **H. A full colony of 200 workers almost stops raising young.** Finished workers wait in the nursery until somebody dies, and fill all ten places. Then there are no eggs, few new soldiers and hardly any flights. *(care-1, young-1)*
- **I. One second without spare food in the garden cancels the right to fly.** In the long tests the garden was empty in about 9 of 10 looks. *(flight-start-3)*
- **J. A pair that finds no free place for a nest stays for ever.** Enough of them block all later flights. *(flight-land-5)*
- **K. The finished Phase 7 defense is not switched on in the colonies that grow and fly.** They still use the older closing up, which gives up when its one worker dies. *(alarm-1)*
