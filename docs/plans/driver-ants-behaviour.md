# Driver ants: behaviour from the ground up

Agreed with the user on 23 December 2026. The bodies, the walking, the digging, the nest and the curtain are kept. What was missing
is what lies between them: the ants sensed next to nothing, so the clips had no reason to play. The older films stay as inspiration.

## The rules every ant lives by

She is blind and nobody is in charge. Each ant only knows what her feelers tell her where she stands.

| She senses | She does | Step |
|---|---|---|
| smell on the ground | follows it | 1 |
| a sister | a touch of the feelers, walking on | 1 |
| a sister with a load | leaves her the middle | 1 |
| something new in her way, or the smell gone | stops, feels about, looks for it close by | 1 |
| prey or a foe | bites, holds on, gives off an alarm smell | 2 |
| an alarm smell | runs there and joins in | 2 |
| dead prey | cuts off a part or takes one up, and carries it home | 3 |

**A clip for the game** is short or a quiet loop, can be broken off at any moment, needs no partner on an exact spot, and looks right when a
hundred ants do it. Small idle moments may come by chance; the big things never do.

## The steps, each played by the user before the next

1. **Plain ants.** They walk, make and follow a trail, meet, and find their way again.
2. **One cricket.** Found, called for, piled on, held down. (Take in the "calls for help" of `claude/swipe-real-bits-8f1cf0`, do not build it twice.)
3. **Every part goes home**, alone or by two. Food counts when it arrives, not at the kill.
4. **The dusk raid** in place of `DriverHunt` and `DriverTrailGoal`, whose crumbs are made from nothing. A limit on the catch.
5. **The other bugs**, each with its own defence: locust, armored cricket, tarantula. The rhinoceros beetle wins.
6. **Into the normal game:** colonies that appear by themselves; then `master`.

Later, a piece of its own: moving house. Beside this: soldiers round the waiting queen, `driver-ants-queen-guard`.

## Step 1, how it is built

- `driver/trail/SmellTrail`: smell by block. An ant leaves 1 in every block she comes through, at most 100 lie there, and half is gone in
  40 seconds. A block that is built over or dug away loses it. From the blocks that smell it is counted how far each is from home.
- `driver/trail/SmellTrailGoal`: one trip. Out as far as it smells, 2 to 4 blocks on into new land, home, a rest of 2 to 10 seconds.
  Nobody goes on from more than 24 blocks out. At a fork she mostly takes the stronger smell. So the trail grows and forks by itself.
  Turning back where it led nowhere she halves the smell of the last blocks instead of adding to it, or a dead end would call
  them for ever (Pharaoh's ants mark such a branch: Robinson and others, Nature 438, 2005; that driver ants do is not known to us).
  Cut by a wall or a hole, she looks once a trip for the way round to where it smells again. Far out with no smell left at all
  she heads straight for home. At home she stands and rests; only one who has given up looking strolls about.
- `AbstractAntEntity.lane`: an insect may say which side of its way it walks on. Driver ants on a trail keep to their right.
- Clips: `feel` and `feel_r` (1.4 s, for `look`, 3.6 s), `clean_l` and `clean_r` (2.5 s; one cleaning in five is still the long one, 5.7 s).
- `driver/trail/PlainAnts` and `/antcolonies driver plain [ants]`: ants with no nest, to watch.
- All numbers are Claude's picks. That a trail grows because each ant goes a little past its end and turns back is how army ant
  raids are described; that they keep to the right is a pick, for the look of two streams.
- **Colonies with a nest do not use it yet:** their dusk trail is the old one until step 4.
