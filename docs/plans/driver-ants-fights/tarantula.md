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
| under | From under its belly: the foot comes down to stand again, in the middle of a ring of open jaws. They bite; it is snatched up, one ant hangs on and drops off |
| count_b, count_c | The next two legs go up. Five stand; it sways |
| slip | The young one pulls three times, the foot slides, and it falls over backwards |
| over, last | The old soldier climbs on its back and closes her jaws behind its front body |
| fold | The many let go, climb down and stand back. It draws its legs in. The young one feels the foot again, as at the start; the old soldier lowers her head |
| legs_home, fang | Its legs go home as long poles, the rider still on one of them; the small ant behind loses her end and runs after it. The young one carries a fang; the old soldier steps aside for her |

## Real, borrowed, invented

**Real (seen or measured by somebody)**
- The threat pose: folded at the waist, front body steep, belly level, front legs and palps up, fangs open; up in 0.3 to 0.4 s. The hiss is made by rubbing the roots of the front legs and palps.
- The strike: forward and down in 0.1 to 0.2 s, with seconds of pose between two strikes.
- Tarantulas under army ants lift one leg after another and shake the ants off (Rettenmeyer 1961).
- Young tarantulas run on six legs and spread the others to fill the gap (Kane and others 2025); wolf spiders that lost two legs limp, and stand on four most of the time (Wilshin and others 2018).
- A dying tarantula stays right side up and draws all its legs in under itself, slowly. It has no muscles that stretch the knees, only blood pressure.
- Driver ants carry big pieces with a big ant in front and a small one behind, all facing forward, the piece slung under their bodies (Franks and others 2001). One has been photographed with a spider's leg (Tercel and others 2026).
- An ant that rides home on the prey without helping has been photographed in driver ants (Schoening and Moffett 2007). Their soldiers' jaws hold so fast that people close wounds with them (told in Mahar 2016).
- In the dry savanna they raid at night (Schoening 2006), one colony from soon after sunset on (Schoening and Moffett 2007), and this spider waits at the mouth of its burrow at night. Our raid starts a little early, in the last sun, for the picture. That the two meet is a guess.

**Borrowed (true of a near relative)**
- Standing on fewer and fewer legs: recorded for daddy-long-legs under army ants. They go down to three legs and then run away; they do not fall.
- How fast it tires: other spiders lose two thirds of their speed in 20 to 30 s of all-out effort and hardly move after two minutes (Prestwich 1982). Not measured in tarantulas.
- The raised head with wide open jaws: so driver ants stand guard beside their trails (Gotwald 1995, in Braendle and others 2003). Under a lifted foot nobody has seen it.
- How fast a leg is shaken: from the speed at which other tarantulas brush with a hind leg.

**Invented**
- The whole meeting. Nobody has reported driver ants beating, or even meeting, a king baboon spider. Army ants of America do take tarantulas now and then.
- That it rears, hisses and strikes at ants: this was seen against people and sticks. Against army ants tarantulas were seen to sit still with their legs pulled in, to shake their legs, or to back into the burrow. Ours stays out, with its burrow open behind it. That the blow throws ants into the air and breaks the first wave.
- The ring in which nobody dares; ants that wait under a lifted leg, so that it stays up; that the three legs are all on one side (so that one can count them).
- That it falls when one of five feet is pulled away. A real one would stand on four.
- One soldier who ends it with one bite in the gap between front and back body, and how it jolts and shows its fangs once more. In life it is many cuts, at the soft skin under the joints. The place is a guess that makes sense: the great blood vessel goes through this waist to the front body (Huckstorf and Wirkner 2019), and without blood pressure the legs fold.
- That they all let go and stand back while it dies; in life they would go on cutting. How long the legs take to fold (about 3 s): nobody has measured it.
- The legs held up high like poles. In life the piece hangs under the ants, and a leg this long would be cut at the joints first. That it is the same rider, from the first lifted leg to the march home.
- A small ant with a fang, as a trophy. In life the fang would be about three times as long as she is, and there is little on it to eat.
- The time. Sunset to night, the fight and the cutting up pass in a little over a minute. How long driver ants need for a tarantula is not known. The cutting of the legs is not shown: it happens between `fold` and `legs_home`.
- The three we know, and what they feel. A pale young one would in life stay at home: they go raiding when they are older; only in one very big raid pale ones were seen on the trail (Schoening and Moffett 2007).

**Sizes.** The spider is drawn at 1.1, the largest it gets in the game: .88 blocks from foot to foot. The ants are the game's ants, about seven times too big against it. So about 150 do here what would take thousands.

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
