# The one they cannot beat: driver ants and the rhinoceros beetle

A film, not game code. `Blockbench/Driver-ant-films/films/fight_rhino_beetle.mp4`; make it again with `python tools/moving_house.py fight_rhino_beetle`.

## What happens

1. **It sits down.** A horned beetle walks up the column. Ants rush it with open jaws; it drops, legs and feelers in, eyes squeezed shut, and the jaws shut on nothing. The small one at its hind leg climbs up its side.
2. **Nothing to hold.** One bites at the shield and slides off, takes a run-up and gets her face against it. The small one pulls herself over the shoulder, bites at the shell under her own feet, slides down backwards, hangs on the edge a hair above the ground, kicks, looks down, and lets go.
3. **The horn.** A soldier clamps it, heaves, rests, heaves with everything, slips off the end and sits down on her own rear.
4. **Three pull three ways.** Nothing; then it turns slowly on the spot like a roundabout and takes them along. The soldier stands by and watches the horn come round to her.
5. **They give up,** one by one: a last tap, a pause, back into the stream. The column parts round it as round a stone. One small ant behind still pulls.
6. **It wakes:** one feeler, the other, the head; the eyes open half, then wide, and it blinks as it looks the other way; a leg, all legs. It gets up with her on it, shakes itself, strolls off.
7. **The stubborn one.** It stops. One comes back from the column, taps her: are you coming? Waits. No! (Her jaws are shut on it, so she shakes all of herself.) The other goes home. The beetle walks on and tows her away.

## Seen on real animals

- **Army ants attack nearly anything that moves and stop when it lies still.** Scarab beetles "retract their legs" and stay motionless. *Labidus praedator* went at scarabs and left them after a few minutes with little damage. Jaws find no hold on broad smooth parts such as wing cases. (Rettenmeyer 1961, thesis, University of Kansas.)
- **A beetle that got away dragged three workers along, still holding.** Before that, three pulled its legs to opposite sides and others pulled at the ridges of its thorax. It kept its feelers hidden. (A histerid beetle; Rettenmeyer 1961.) This is where the three-way pull and the stubborn one come from.
- **Some scarabs are armoured so well that *Eciton burchelli* cannot cut them up in hours.** (Rettenmeyer, Chadab-Crepet, Naumann and Morales, Comparative foraging by neotropical army ants.)
- **Dung beetles sat through an army ant swarm unharmed.** (Emlen 1996, Journal of the Kansas Entomological Society 69(4) suppl.: 405-406.)
- **Ants bit at the smooth top of a small beetle, could not grasp it and soon quit.** (Akre and Torgerson on *Vatesus*, doi 10.5281/zenodo.16468020.)
- **Beetles that feign death press legs and feelers to the body, and wake in an order:** feelers first, then the head a little to left and right, then the legs. (Saxena 1961, doi 10.21248/contrib.entomol.11.3-4.269-280; the *Aphodius* study, doi 10.1303/jjaez.8.305.)
- **Driver ants seldom bring home grown beetles.** (Tercel and others 2026, doi 10.32942/x2cm3c.)

## Borrowed

Nearly all of the fight was seen on **American army ants** (*Eciton*, *Labidus*), not on African driver ants (*Dorylus*). Nobody seems to have written down a driver ant colony at a rhinoceros beetle. That driver ants do the same is a fair guess, not a fact. The feigning is known from other scarabs and beetles.

## Left out

- **The ants can hurt it.** Army ants often pull off the feet (tarsi) of such beetles before they leave them, and some lose legs. In the film it goes away whole.
- **They do not always give up.** *Labidus coecus* killed two May beetles in a laboratory.

## Invented

The eyelids (a beetle has none; the user's wish, in the films only: the game's model is unchanged), the climb, the run-up and the face, the slide and the hanging on, the soldier tipping over, the turning on the spot, each one's goodbye, the beetle's shake, and the ant who comes back for her friend. Minutes are cut to seconds.

## For the game, if it comes to that

A rhinoceros beetle should be prey the raid tries and leaves: it sits, a few ants work at it, they give up, it walks on. It should cost the ants time, not lives, and give no food.

## How it is made

- `tools/march_moments/_rhino.py`: the game's own model with a pose kit (standing, walking, sitting as a box). `tuck` takes each leg and feeler away by itself; its `eyes` shuts the lids (they follow the head if nothing is said).
- `_rhino_ants.py`: `Goer` walks, stands and pulls with her jaws on a spot; `Loose` has lost the ground; `Clinger` hangs by her jaws and is swung about by whatever she holds.
- `_rhino_climb.py`: the climb up its side. The cut from the first to the second scene falls in the middle of it (the user's wish: nobody may stand somewhere new without having been seen going there).
- `rhino_*.py`: the scenes. `fight_rhino_beetle.film.js`: their order, light and cameras.
- The shared film tool now reads any `tools/march_moments/*.film.js`, so a film brings its own list of shots.
- The camera stands on the sunny side (stage +x). From the other side the shell is in its own shade and does not shine.
