# Driver ants and the armored ground cricket: "a lid can be lifted"

The film: `Blockbench/Driver-ant-films/films/fight_armored_cricket.mp4` (`python tools/moving_house.py armored_cricket`). Film and tools only; nothing of it is in the game yet.

## The story

1. **It stays.** An armored cricket stands in the way of the raid and does not run. It hunkers down, spines out, and snaps at the first two. A medium one tries the shield and pricks herself.
2. **It squirts.** Four small ones find its legs and pull. It leans to them, and yellow blood jets from its leg joints. They stagger back and wipe their feelers; one of them got most of it. A ring of ants stands off. The cricket cleans its own feeler, as if it had won.
3. **The soldier.** She looks at it, is snapped at, walks round behind it and climbs up where it cannot turn. It squirts again, but upwards that falls short. Her jaws close in the seam behind the shield.
4. **Down.** The small ones see their chance and are back on the legs. It sinks.
5. **The lid.** A medium one gets the big hind leg off and drags it away backwards. The soldier levers the shield up like a lid; it flies off, turns over once and lands on a small one who had only come to look. Stillness. Two feelers come out, and the shield walks off.
6. **Home.** Behind the walking shield goes the one who was sprayed, wiping herself as she walks, and one drop after another stays behind on the ground. There: clean. The shield slips over its bearer's eyes, she throws it back in its place, and the last drop flies off. It lands on the clean one. She wipes and wipes, and holds her head up: clean! A feeler feels for it: no. She lets her head sink, and then trots off home with a little yellow hat of her own.

## True of armored ground crickets

- **Two answers to two attacks** (Bateman & Fleming 2009, *Acanthoplus discoidalis*, https://zslpublications.onlinelibrary.wiley.com/doi/10.1111/j.1469-7998.2009.00582.x). Seized by the legs from the side: it can turn and bite, males shriek loudly, and in about 62 of 100 attacks it squirts blood about 4 cm far, from the joints of its legs and from under the shield. Seized from above: it could not turn and bite, shrieked less, squirted in about 86 of 100, but only about 1 cm far. (The squirt varies a lot; these are the middle values.)
- It leans towards the one who has its leg and crouches just before it squirts, and the jet goes at the attacker (Bateman, told to BBC Earth News, 28 July 2009, http://news.bbc.co.uk/earth/hi/earth_news/newsid_8172000/8172168.stm).
- Its blood tastes bad enough that lizards let go of it. Afterwards it cleans itself carefully, which is thought to keep others of its kind from eating it (the same two sources).

## Seen on driver ants

- Insects are among their main prey, cut into pieces that can be carried; the larger workers carry the pieces (Gotwald 1974, https://doi.org/10.1093/aesa/67.6.877). The soldiers have long, sharp jaws (Gotwald 1978, https://doi.org/10.2307/2387902).
- They carry with the piece slung under the body, alone or as a team facing the same way (Franks, Sendova-Franks & Anderson 2001, https://doi.org/10.1006/anbe.2001.1794). The leg carriers in the film do.

## Borrowed from other ants

- **Hit, stagger, wipe, and leave it alone for a while:** red wood ants that a hoverfly larva has smeared with its sticky spit walk jerkily, stop attacking and thoroughly clean their feelers (Iakovlev & Reznikova 2019, https://doi.org/10.3389/fpsyg.2019.00710). Not seen on driver ants with this cricket.
- **How they wipe:** the head goes down, a feeler is drawn through a notch on the front leg of the same side, and the leg then through the mouth (Hackmann and others 2015, https://doi.org/10.1098/rsos.150129, on *Camponotus*). The film uses the game's own wiping clips.

## Invented

- **How driver ants deal with this cricket at all.** We found nobody who has watched it. The ring, the soldier who goes round and up from behind, the bite in the seam, the small ones who come back just then: all ours, made from what the cricket can and cannot do.
- That so few ants are enough, and that it is over in half a minute. In truth it is a crowd, and slower.
- The shield that comes off in one piece, that it is levered up like a lid, and that somebody wears it. The slip, the last drop, that she wipes herself as she walks, and that she gives it up.
- The colour: the film's blood is yellow; Bateman calls it pale green. It is small clean cubes, no gore.
- Every timing.

## How it is built

- `tools/march_moments/_armored.py`: the game's own model as an actor, whole and in pieces, and the drops. The model itself is not changed; for the film its body is shared out into a trunk and a shield, so that the shield can come off.
- `tools/march_moments/_armored_ants.py`: the ants of the fight (runs, holds, wiping), feet on a body that moves (`Climb`), the blood (`Spray`).
- Scenes: `armored_fight` (five shots look at it), `armored_cut`, `armored_home`. The shots: `tools/fights/armored_cricket.js`. A shot's `house` has to be made anew for each shot: the march ticks its scenes off.
- A piece that comes off is laid into the whole one two pictures before the whole one loses it; the film knows only what lies between two pictures, and would show a gap otherwise.

## What is weak

- For about two seconds after the bite the soldier's near jaw goes through the cricket's thigh; the seam lies between its thighs.
- Behind the cricket the soldier's foot brushes the head of a small one (seen from afar).

## If it goes into the game

- **Every part goes home (the user, 23 December 2026: "we have to make sure they actually take each part of the armored cricket back to the nest").** The film shows only some of it; the game has to do all of it. The ten parts are there already as pieces of the game's own model (`PIECES` in `_armored.py`): the shield, the head, the chest, the belly, two big hind legs, four small legs. The ants stay at it until the last one is on its way, and a part is a real thing that somebody carries the whole way and lays down in the nest: it does not vanish at the cricket or at the door.
  - **It holds for every bug the driver ants cut up** (the user, the same day: "yes do that for every bug they cut up"). So it is built once, for all of them: each bug only brings its own list of parts.
  - How (proposals, not decided): a part whose carrier dies or is chased off lies there until another picks it up; the parts are saved with the world; the food counts when the part is laid down in the nest, not at the kill; small legs for a small one alone, hind legs and head for a medium one, chest and belly for a team or a soldier, the shield worn like a hat.
  - The test for it: kill one near a nest, and count ten parts in the nest and none outside.
- The two attacks are the game: who comes from the side is squirted and is out of the fight for some seconds, wiping; who comes from above is not. A cricket held off this way could win against a few ants and lose against a raid with a soldier.
