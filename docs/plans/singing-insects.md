# The singing insects: real cicadas and the field cricket (planned 2026-12-14; steps 1 to 3 built 2026-12-15, "As built" at the end)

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

## Where: all the savanna lands (the user's call, 2026-12-15)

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

## As built (steps 1 to 3, 2026-12-15, `claude/singing-insects`)

Neon's two insects (`docs/handoff/cicada.md`, `field_cricket.md`) taken as they are; every clip and every clip change the
game plays checked offline, none flagged. All numbers my picks.

- **The field cricket** (`animal/FieldCricketEntity`, a `PreyInsect`): in a plant by day; from 17:45 a male walks to the
  edge of the nearest plant within 6 and calls in bouts of 15 to 50 s; a female within 12 walks up beside him and stays half
  a minute. A player within 4 (crouching 1.5), the spider or a big animal moving within 2.5: silent, flat, head first into
  the plant, then 10 to 20 s later a look out. Touched or hit, one to three hops of a block; it hops over a 1-block step too
  (no block moves). Cleans a foot after a meal, a feeler after hiding. One in 3 the Ebony coat. The honey badger eats it.
- **The cicada** (`animal/CicadaEntity`, placed by its doings as the hawk moth): sits on real bark of living trees only
  (the tag `cicada_wood`; umbrella and camel thorn, baobab, fig, doum, mopane, shepherd's tree; flat wood under its feet, felt
  with short lines, so thin limbs work). Sings in bouts 9:00 to 17:30 when dry, climbs to fresh bark and drinks between.
  Hushes at 4 blocks (crouching 1.5), sidles round the trunk at 2.5 (1), squawks and flies to another tree 8 to 20 off at 1.2
  (0.5) or when hit. Leaves a tree that dies. One in 3 the Amber coat.
- **Keeping still** (`animal/Wariness`): a player who has not moved for 10 s is minded no more, by both, so whoever sits down
  hears them strike up again.
- **The voices** (`client/InsectVoices`, `animal/SingingInsect`, `SongHours`): one sound for each singing insect, following
  it, as long as it sings; the nearest 3 of a kind. The made-up singers are out of `GroveVoices` (the wind left as it is). The
  trill is the armored ground cricket's: a fed, calm male trills at night.
- **Kept round each player** (`animal/InsectStock`): up to 6 cicadas within 30 blocks (most at most 7 over the player's feet)
  and 8 crickets within 22, one in 3 a female, put out of sight, gone past 48, never saved; the savanna biomes that are lived
  in (`BigSavanna.lives`); not with `doMobSpawning` off.
- **Tests:** `SingingInsectTests` (`land`, 11). Film `tools/film/singing_insects_frames.film` waits for the user's word.
- **Left out for now:** cicadas on black thorns and bushes (no flat bark to sit on); the king baboon spider catching the field
  cricket (its catch is made offline for each prey's own body); the cricket fight and the cicada nymphs (step 4); the soak and
  the cost in a real world (step 5).

**Merged into the game folder's line (2026-12-18):** with the rocky steppe and the highland; the cicada also sits on the corkwood, the rock fig and the five river trees; the steppe's made-up cricket and cicada voices (its step 6) are out, its singers are the stocked insects.

**The spider catches the field cricket (2026-12-18):** built, as the armored cricket's catch on its own body (`tools/spider_cricket_duet.py game field_cricket`); a singing male is taken where he sits. Film `spider_field_cricket_frames` waits.
