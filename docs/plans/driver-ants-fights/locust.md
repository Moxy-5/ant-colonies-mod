# Driver ants and the savanna locust: "what holds still is missed"

The film: `Blockbench/Driver-ant-films/films/fight_locust.mp4` (`python tools/moving_house.py locust`). Film and tools only; nothing of it is in the game yet.

## The story

1. **It sits still.** The raid streams past a locust that does not stir. One ant brushes its face with a feeler. A small one climbs its hind leg, walks over its back and head, and down its feeler, which bends under her like a twig. Nobody notices.
2. **It gives itself away.** She steps off, the feeler springs back up. One ant stops and turns her head. A held breath: the locust slowly draws up its legs. Her feeler finds the leg, and it goes off. She flies head over heels, lands, shakes herself, cross. One of her feelers stays bent, so she is known again. The locust leaps, wings open.
3. **The wrong way.** It comes down in the middle of the column. Every head turns at once. They take the two hind legs first; its next leap ends where its legs end. It beats its wings, with a small one hanging on a wing's tip. The soldier ends it.
4. **Cut up.** The kicked ant has the very leg that kicked her. It is shorn off, she sits back with it, and shakes it. The yellow wing is snipped off, falls on the small one who pulled at it, and walks away.
5. **Home.** A wing upright like a sail, and a gust of wind (bits of dry grass show it). The parade. Last the leg: it kicks once more, all by itself, and the small one at its foot goes flying. Everybody freezes, just as the locust had. Nothing. One more bite, to be sure; the small one comes back for its foot, and on they go.

## Seen on driver ants

- They are blind and hunt in a crowd on the ground; what flees them "often run or jump the wrong way" into the swarm (Tercel and others 2026, a review, doi 10.32942/x2cm3c). Du Chaillu wrote in 1861 of grasshoppers that flee before them.
- Insects are among their prey, held by many, cut into pieces that can be carried (Gotwald 1974, doi 10.1093/aesa/67.6.877), and carried slung under the body by one or by a team that all face the way they go (Franks, Sendova-Franks & Anderson 2001).
- The largest workers have long shearing jaws and open the large prey (Kronauer 2020).

## True of locusts

- They kick with one hind leg at what touches them. First the shin is folded against the thigh and both muscles pull against each other for .3 to 1 s; then the leg is straight within a few thousandths of a second (Heitler & Burrows 1977, doi 10.1242/jeb.66.1.203; Burrows & Morris 2001, doi 10.1242/jeb.204.20.3471).
- The leap is the same with both legs (Bennet-Clark 1975, doi 10.1242/jeb.63.1.53; Heitler 1977, doi 10.1242/jeb.67.1.29). So a locust whose hind legs are held out straight cannot leap: this follows from the leap, nobody is quoted for it.
- The wings open 20 to 30 thousandths of a second after the feet have left the ground (Pond 1972, doi 10.1007/bf00696488).

## Borrowed

- **From the American army ant *Eciton burchelli*, not seen on driver ants:** prey that stayed motionless was often missed and was attacked as soon as it moved; what leapt away and came down in the column was killed within seconds (Rettenmeyer 1961, his thesis, https://biodiversity.uconn.edu/wp-content/uploads/sites/556/2017/10/Rettenmeyer%5Fdissertation%5FOCR.pdf).
- From leafcutter ants: a flat load carried upright over the head.

## Invented

- The ant who climbs over it and bends its feeler; that one ant alone notices; how far she flies; her bent feeler; that she gets that very leg.
- That the ants go for the hind legs first on purpose; how few ants it takes; the small one who rides the wing; that one bite ends it. (In truth it is a crowd and takes longer.)
- The parade carries more wings than one locust has: read it as a raid that caught several.
- The wing that walks off, the gust, the last kick (a cut leg can still twitch; that it does so just then, and hard enough to throw an ant, is ours), and every timing. The kick and the wingbeats are slowed down so that they can be seen.

## How it is built

- `tools/march_moments/_locust.py`: the game's own locust as an actor, whole, dead and in pieces. Its coat in the film is the emerald one.
- Scenes, one file each: `locust_still`, `locust_lands`, `locust_cut`, `locust_sail`, `locust_leg` in `tools/march_moments/`. The shots: `tools/fights/locust.js`.
- `locust_cut` starts from the pose in which `locust_lands` ends (`_locust.STILL`); the two right wings are gone by then. In the film this one shot is turned round, left for right (`mirror: true`), so that the locust's head stays on the same side of the picture.

## Weak in the film

- The bent feeler is too small to see: hardly anyone will notice that the kicked ant and the ant with the leg are the same one.
- Between the kill and the cutting up time jumps: the far wings are gone and a second soldier is there.
- The soldier's head hides the cut through the hind leg. What becomes of the body is not shown (the user: fine for the film; see the rule for the game below).

## If it goes into the game

**The user's rule (2026-12-23): in the game they really take each part of the locust back to the nest.** The film does not have to
show it; the game has to do it. Nothing of it fades away or is left lying.

The 13 parts: two big hind legs, four small legs, two green wing covers, two yellow wings, the head, the chest, the belly.

- `_locust.py` has a model for every part except the chest (`KINDS`; a small leg serves for the front and the middle one). The chest
  is still to be cut out.
- The game today (`DriverTrailGoal`): no prey is caught; each ant turns round at the trail's end with a crumb, and the food is one number.

How it could work (Claude's proposal, not built):

- The dead locust keeps a list of the parts still on it, saved with the world. A part cut off is gone from the body and is in
  somebody's jaws, or lies on the ground.
- Small parts go home with one ant; the big legs, the chest and the belly with two or more.
- The colony's food goes up when a part arrives, by what that part is worth, not at the kill.
- A carrier who dies or is stopped drops her part, and another ant picks it up. The hunt does not go home for good while a part is left.
- With no player near, the parts still left are counted in one by one, so none is lost and none counts twice.
- One game test: a locust is killed, and all 13 parts reach the nest, also when a carrier dies on the way and after save and load.

The moments from the film worth having:

- Holding still is a real defence: an ant's nose for prey could skip a locust that has not moved for a while, until something touches it.
- The kick (one ant thrown, unhurt) and the leap in a random direction, now and then into the column, are the two moments worth having; the hind legs held first is a third.
