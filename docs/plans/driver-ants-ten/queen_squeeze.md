# The queen squeezes into a small tunnel

A film to judge the idea by; nothing of it is in the game and nothing about the home is decided. `Blockbench/Driver-ant-films/films/queen_squeeze.mp4`: 26 seconds at
real speed, then the squeeze again 2.5 times slower. Made by `python tools/driver_ants_queen_squeeze.py OUT film=a-b` and `slow=a-b` in pieces, then `join=`; `check=a-b`
measures it, `at=` and `near=` give single pictures. Below, a pixel is a sixteenth of a block, and times are the tool's (the film starts at 0.6).

**What happens.** She waits at the foot of the tree with workers around her and riding on her. She lifts her head and feels the edge of the hole with her feelers, draws
her legs in close, and goes in head first. Two workers take her by the jaws and walk backwards, two put their heads to her tail. Plate by plate her belly goes flat under
the edge and swells out again behind it, and crumbs fall. The fattest plate sticks (from 11 s): her legs scrabble, two heaves, a wiggle, and at 12.9 she pops through, the
pushers stumble after her, and the one who rode on her tail has to jump off. Then the bend, roof off: her belly goes round joint by joint, like a train. **The little thing:** a tiny
worker sits on her shoulders the whole way and ducks for the edge; another stands in the corner of the bend and pats every plate that goes by.

**Why she has to squeeze.** She is 4.4 to 4.5 pixels high and 4.6 wide; in a tunnel of 8 by 8 she would simply walk. So **the door is one cube lower than the tunnel: 8 wide, 4 high**;
one row of cubes is left standing over it, one cube thick. It is on the 4 pixel cubes, it is easy to see, only her height is squeezed, and her legs keep their room at the sides.

**True.** Dug-out queens of *Dorylus laevigatus*, an Asian driver ant, could hardly walk by themselves; workers crowded round and dug the soil from under them, and the writers think such queens
*probably* need help to move (Berghoff's thesis, 2002, read). Army ant queens of America walk by themselves, with workers riding on them, never seen pulling or carrying
(Rettenmeyer 1961, read). One swollen queen may have had trouble at a hole just big enough. That workers drag a driver ant queen by the legs through narrow
galleries was guessed by Emery and doubted by Raignier (both second hand, not read).

**Invented.** We found no trustworthy description of a driver ant queen squeezing into a hole. The nearest is one traveller's tale from Tanzania, of workers
getting the queen into a tight hole after several tries. So ours are: plates going flat and swelling, sticking and popping, pulling at the jaws, pushing from
behind, the legs drawn in, the pat in the corner.

**My picks.** The low door. The plates go down to 0.91 of their height and at most 1.06 of their width, and slide up to half a pixel into each other; the third,
the fattest, is the one that sticks. 0.23 of a block a second going in, 0.22 in the bend. The bend is rounded for her: her line turns with a radius of about 6.5 pixels,
in a corner with nothing cut off.

**Measured** (30 pictures a second, the whole film, in pixels). Her planted feet slide 0.00. She is at most 0.10 in the soil (a leg in the bend). Joints in the bend, from the waist to
the tip, at most 23, 15, 24, 27, 25, 23 and 19 degrees. Her feet stand 8.5 apart outside, about 6 with the legs drawn in. The helpers: a pusher's hind foot hangs up to
0.40 short of the ground, a puller's 0.29; planted feet slide up to 0.19 while they strain; the jumping one brushes the queen's back by 0.22 with a foot; everything else in each
other or in the soil is under 0.16, mostly feet and feelers that touch.

**What the game would need.**
- **A way in for her.** By the notes on tunnels a walker needs 2 by 2 by 2 free cubes, and a body under 0.27 of a block wide and high. The low door has only one cube of height, so it would be closed to
  everyone. It needs a rule of its own: an entrance that is one cube high for one cube of length, and the queen's own tunnel size.
- **Her belly from the tunnel's line.** Each of the seven joints takes its place from how far along the line it is. Two joints are not enough: stiff, she jams in a flat right-angle bend.
  The line has to be rounded; the drawn walls need not be.
- **Plates that change size.** Height and width per plate, from how far it is from the door, undone in the next plate, plus a small slide. Bone sizes have not been tried by us in GeckoLib: **try this first**, alone.
- **Legs drawn in**, a second walk for her in tunnels.
- **The helpers** are places relative to her (two at the jaws, two at the tail, one on the shoulders); each must also look right missing. The squeeze has to work with her alone.
- **Sticking** is a stop in her pace at one plate, about 1.9 seconds, then a jump of the pace. Crumbs are ordinary particles.

**Unsure.** How it reads from a player's height: the queen is a block and a third long, the hole a quarter of a block high, and in a real wall nobody sees the plates behind the edge; what is left
outside is the belly going flat, the sticking and the pop. I judged from stills and numbers, not from watching it move, so the rhythm is the first thing to look at. The cut through the soil and the open roof are
the film's, a player never has them.

**The three helpers.** Facts: above. A viewer who was not told the story understood it; missed effort while she sticks, and got lost at the cut to the bend: she now scrabbles, and
that shot starts from the side we know. The fault hunter found a rider gliding through the air, a worker walking through another, a crowd that vanished at the cut, and legs in her belly: all mended
after them, so nobody but me has seen the last version.
