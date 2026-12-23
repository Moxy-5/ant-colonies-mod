# Driver ants against the king baboon spider

The film: `Blockbench/Driver-ant-films/films/fight_tarantula.mp4`. The storyboard it began from: `Blockbench/Driver-ant-films/boards/fight_tarantula_board.jpg` (the order changed since).
Film and tools only; nothing of this is in the game yet. All facts with their sources: [tarantula-facts.md](tarantula-facts.md).

## The idea

It does not lose because it is hurt. It loses because it runs out of legs to stand on. Ants take a foot, it lifts the leg and shakes them off, and it cannot put the leg down again, because open jaws wait
under it. Eight legs stand, seven, six, five; then the smallest ant pulls one foot away, and it falls.

## What happens

| Shot | What one sees |
|---|---|
| stream | Dusk. The raid; the young one (small, pale red) runs ahead, the old soldier with half a jaw and half a feeler (red head) walks beside |
| stick | The young one feels a stick, and another one. They are legs. She looks up |
| rear, strike | It rears before the moon and hisses; it comes down, ants fly |
| pinned | A foot stands on the young one; it is lifted for the next step and she runs |
| ring, dare | An empty ring round it, nobody dares. The young one goes back in, for that same foot |
| count_a, rider | They come for the feet. The first leg goes up and is shaken; one ant never lets go of it |
| under | From under its belly: the foot wants to come down, sees the ring of jaws, and is snatched away |
| count_b, count_c | The next two legs go up. Five stand; it sways |
| slip | The young one pulls her foot away. It falls |
| over, last | The old soldier climbs on its back and closes her jaws behind its front body |
| fold | It draws its legs in. The young one feels the foot again, as at the start |
| legs_home, fang | Its legs go home as long poles, the rider still on one of them. The young one carries a fang; the old soldier steps aside for her |

## Real, borrowed, invented

**Real (seen or measured by somebody)**
- The threat pose: folded at the waist, front body steep, belly level, front legs and palps up, fangs open; up in 0.3 to 0.4 s. The hiss is made by rubbing the roots of the front legs and palps.
- The strike: forward and down in 0.1 to 0.2 s, with seconds of pose between two strikes.
- Tarantulas under army ants lift one leg after another and shake the ants off (Rettenmeyer 1961).
- Big spiders stand and walk on seven or six legs, and spread the others to fill the gap.
- Spiders tire within a minute of fighting with all they have.
- A dying tarantula stays right side up and draws all its legs in under itself, slowly. It has no muscles that stretch the knees, only blood pressure.
- Driver ants carry pieces with a big ant in front and a small one behind, all facing forward, the piece beside or under them. One has been photographed with a spider's leg.
- They raid the dry savanna at night, where this spider comes out at night.

**Borrowed (true of a near relative)**
- Standing on fewer and fewer legs until it cannot any more: recorded for daddy-long-legs under army ants, not for tarantulas.
- How fast a leg is shaken: from the speed at which other tarantulas brush with a hind leg.

**Invented**
- The whole meeting. Nobody has reported driver ants beating, or even meeting, a king baboon spider. Army ants of America do take tarantulas now and then.
- The ring in which nobody dares; ants that wait under a lifted leg; one ant that tips it over; one soldier that ends it (in life it is many cuts, at the soft skin under the joints).
- A small ant with a fang. In life the fang would be about three times as long as she is.
- The three we know, and what they feel.

**Sizes.** The spider is drawn at 1.1, the largest it gets in the game. The ants are the game's ants, about eight times too big against it. So a few dozen do here what would take thousands.

## How it is made

- `tools/fight_tarantula.py`: the film tool (`list`, `film`, `stills`, `at`, `near`, `check`). `python tools/fight_tarantula.py` tells how.
- `tools/march_moments/_tarantula_shots.py`: the shots in order, their seconds, cameras, light and words. **Change the film's order or lengths here.**
- `_tarantula_spider.py` the spider's moves, `_tarantula_ants.py` the ants we know and the march home, `_tarantula_crowd.py` the many, `_tarantula_act.py` puts the three together.
- `_tarantula.py`: the kit. The spider's body whose feet stand where they are told, ants that can stand on anything, single legs and fangs to carry. In blocks, not in model units.
- `_tarantula_check.py`: the automatic look for bodies in each other, sliding feet, jumps.
- `_tarantula_board.py`, `_tarantula_board_shots.py`: the storyboard, and the poses the moves began from.
- The ants never use fixed numbers for the spider: they ask it where its foot is at that moment. Change the spider and they follow.
- One line changed in a shared file: `tools/moving_house_stage.js` can draw the moon larger (`moonBig`, 1 as before).

## If this comes into the game

Worth keeping: legs that stay up because ants wait under them, and a spider that gets slower and lower with every leg it loses. The number of standing legs is the boss's life bar, and one can see it without a bar.
