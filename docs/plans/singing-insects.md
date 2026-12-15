# The singing insects: real cicadas and the field cricket (planned 2026-12-14)

The user, after hearing the thornveld's new wind and voices: "I want to add real cicadas to the game and a new type of
cricket thats the less agressive and normal cricket and I want the sounds to properly come from them ill have neon cook
up some models".

Today the cicadas and crickets of `docs/plans/red-thornveld.md` (step 5) are voices only: `client/dust/GroveVoices`
makes up a place on a crown or the ground, plays a loop there, and nothing is there to find. This plan puts a real insect
at every voice. Animals are fun first, inspired by real life (CLAUDE.md): every number here is my pick unless it says
otherwise.

## The two insects

**The cicada** (`antcolonies:cicada`, a generalized African bark cicada). About 0.30 blocks long with its wings folded,
mottled grey-brown like the bark it sits on, clear veined wings held like a roof (Neon's look). It lives up in living
trees and big bushes, sucking sap.
- **By day (9:00 to 17:30, the voices' own hours, `GroveAir.cicadas`):** males sit on a trunk or limb, head up, and sing,
  in bouts, one striking up after another. Only males sing (real): about half are silent females.
- **It hushes as you come:** walking within 4 blocks stops its song (as today); crouching you get to 1.5. Close it
  **sidles round the trunk** away from you (real bark insects do this), and if you keep coming or touch it, it bursts off
  with a buzzing squawk and flies to another tree 8 to 20 blocks off, where it starts again after a while. So finding one
  is a little game: follow the sound, creep the last blocks, look for the bark that moves.
- **At night** it sits still and silent where it was.
- **Where:** living mopanes, umbrella and camel thorns, shepherd's trees, black thorns and the big bushes; never dead
  wood (no sap).

**The field cricket** (`antcolonies:field_cricket`, a generalized black field cricket). About 0.18 blocks long: shiny
black, two pale spots at the base of the wings, long feelers (Neon's look). Calm: it never nips or squirts like the armored
ground cricket; it hops away.
- **By day** it hides in cover: the base of a grass tuft, under a bush, a log, a stone's edge (the crack of
  `docs/plans/stones-and-boulders.md` when that is built).
- **From dusk (17:45, `GroveAir.crickets`)** males sit at the edge of their cover and call, wings raised. Females walk
  towards the nearest calling male (real: they find mates by ear), which is something you can watch.
- **It hushes at a footstep:** within 4 blocks walking, 1.5 crouching, it stops and slips back into its cover, and comes
  out to call again 10 to 20 seconds after you are still or gone. Touched, it hops away 1 to 3 blocks.
- **Two males close together fight** (real, the famous cricket fights): feelers lashing, jaws open, a shove; the loser
  runs, the winner gives a short victory song. A later step, if Neon makes the clips.
- Prey for the king baboon spider, as the armored cricket is; the honey badger snaps it up as he snaps up insects.

## The sounds come from them

Every cicada or cricket voice comes from an insect that is there: the sound follows the singing insect, one sound for
each, and stops when it hushes or flies off. The loops are today's real recordings (two cicadas; for the field cricket
`cricket1` and `cricket3`, the chirps). Today's third cricket, the Botswana trill (`cricket2`), goes to the **armored
ground cricket**, whose real males do call at night (my pick): two voices of the night you can tell apart. The wind
stays as it is.

The voices' rules stay: their hours, singing in bouts, at most a few voices near a player, gone by 28 blocks. What
changes is who sings: a real insect instead of a made-up place.

## Kept near the player (the Minecraft side)

Minecraft's own spawner puts animals on the ground and shares a cap among a whole group, so it cannot keep a cicada on
the bark of the tree beside you at noon. So the singers are **kept stocked round each player**, as the tumbleweeds and
the bees' real bees are (`DrylandsWeather.stock`, `bee/HiveBees`): up to 6 cicadas on the trees within 32 blocks and up
to 8 crickets in the cover within 24 (my picks), each placed out of the player's sight, taken away past 48 blocks, and
not saved with the world (the world remembers nothing; it simply has insects where you are). That is at most about 14
small insects a player, a few hundredths of a millisecond a tick.

Spawn eggs for both, as always.

## Where: the open call

The voices are only in the red thornveld's groves today. Real cicadas and field crickets live all over the savanna. My
pick: **all the savanna lands**, cicadas wherever there are living trees, crickets in grass everywhere at night; the
thornveld's mopane groves stay the loudest, as they have the most trees. This changes how every savanna sounds, so it
waits for the user's word.

## Steps

0. **Neon's models and clips** (requested in `docs/HANDOFF.md`, the list below). Nothing is built before them.
1. **The field cricket in the game** (spawn egg): its day cover, its night calling with its sound, hushing and slipping
   in, hopping off, females walking to a singer, prey for the spider. Tests in `land`.
2. **The cicada in the game** (spawn egg): perching, singing in bouts with its sound, hushing, sidling round, the
   squawk and the flight to another tree, still at night. Tests in `land`.
3. **The voices move to them:** the stock round each player; `GroveVoices`' made-up singers taken out; the trill to the
   armored ground cricket; in the lands the user picks.
4. **Extras, each if the user wants it:** the cricket fight; cicada nymphs crawling out of the ground at dusk at a tree's
   foot, climbing and splitting out of their skins, and the empty shells left clinging to the bark (a tiny block).
5. **The check:** soak, cost, the user's ear.

## Asked of Neon (the full request is `docs/handoff/singing_insects_request.md`)

The cicada (male and female, one or two coats) and the field cricket (male and female), with the clips their lives above
need. The looks are Neon's and the user's.
