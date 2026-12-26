# The African elephant

Neon's bull, cow, calf and rare old tusker on one rig, 20 clips each for grown and calf (`docs/handoff/african_elephant.md`).
Fun first: every number here is a pick. Code: `AfricanElephantEntity` (its body, herd, fears, births), `AfricanElephantGoals`
(what it does), `worldgen/ElephantHerds` (where new land lays them). Tests: `elephant`.

## What it does

- **Where.** Laid with new land in the woodland (Minecraft's savanna) and the open woodland, water within about 64 blocks, no
  two sites nearer than 384 blocks; kept for good, never spawned. One site in three is a bull alone (one of those in four an
  old tusker), the others a herd: the matriarch, 2 or 3 more cows, 1 or 2 calves and a bull who keeps about 18 blocks off.
- **The herd.** The elephants with one home. The matriarch (a grown cow; if none is left, a bull) picks each place and what
  is done there; each of the others goes to a spot of its own round it, a calf wherever its mother is.
- **Its day.** Feeding places within 56 blocks of home, one to two minutes at each: cropping grass (a tall one to a short one,
  the ground is never bared), tearing leaves from a crown over its head (the crown stays whole). At 10:00 to the water once
  a day (looked for within 72 blocks): three drinks, a shower over its own back, and a dust bath while it is wet. Midday in the shade, fanning its ears. From 20:00 to
  4:00 it lies asleep, one grown one on its feet at a time.
- **Its temper** (softened 2026-12-23 after the user's first play; every number a pick). It notices a player at 16 blocks (8 when they
  crouch) and stares, ears out. One who comes on it makes room for, after a second: the leader takes the herd's place 22 blocks off
  (`makeRoom`), once a minute; not at the water or asleep, there it holds its ground, and not for one it trusts (5 gifts). It warns only
  who earns it (`provokes`), and only while they come nearer: after a herd that made room, or running at it, within 9 blocks; within
  4.5 blocks at any time; within 6 of a calf. (Not in its first ten seconds in the world: it was just summoned.) Then the cows
  close round the calves and the nearest grown one slaps its ears, stomps, rushes and stops short, and trumpets. Whoever stops or
  backs off is let be after 3 seconds, with fruit held out after 1.5, and may feed it at once; whoever takes another step at it
  within 6 (7 with calves) is charged and tossed: 12 health points, on normal. It charges at 5 blocks a second; a sprinting player gets
  away. Whoever hurts one is charged at once, but one it cannot reach it leaves after six seconds. It minds only what it sees. Lions, and with calves about hyenas and crocodiles on land, are met the same
  way. A player who keeps still for ten seconds is minded no more. A creative player gets the warnings, never the charge.
- **Trees.** A grown bull pushes over a small acacia (0.45 to 0.7 grown) at most every 8 days, only where at least 6 such or
  bigger trees stand within 48 blocks, never one with an eagle's home or a hole, never with a survival player within 16
  blocks or `mobGriefing` off. It falls by the trees' own code (`Forest.pushOver`), its shapes worked out in the background
  first; the rain's seedlings fill the gap in about 30 days. A falling tree does not hurt an elephant.
- **Others make way**: lions, impala, gemsbok, warthogs, cheetahs, hyenas and vultures step off at 4 blocks from one that
  walks up, at 8 from one on its guard, at 12 from a charge. One that stands, feeds or sleeps bothers nobody.
  Nothing hunts an elephant.
- **Births.** A cow with a bull within 40 blocks carries 4 days, one calf, at most every 16 days, and only while fewer than 9
  elephants (calves on the way counted) live within 48 blocks. A calf is a teen after 8 days, grown after 16. A male calf
  has one chance in ten of growing into an old tusker.
- **Its body** stays as a carcass of 100 bites; hyenas and vultures eat it, and it rots away in a day like the others.

## Its trunk

- **A clip moves the body, the trunk is laid live over it** (`client/trunk/TrunkPlay`), so its tip meets the real water, up to about
  a block under the bank. Scenes are data: written and filmed in Python (`tools/elephant_trunk_scenes.py`, `tools/water_spray.py`),
  then `python tools/water_spray.py bake` writes the two clips, `assets/antcolonies/trunk/african_elephant.json` and the test's
  numbers. Change a scene there, never in the clip file. They are written for the bull and fitted to the cow and the tusker.
- **Adding a scene.** A file of its own, `tools/elephant_scenes_<name>.py`, with `GAME = {'clip': Scene}`; the bake gathers them all.
  Its tip can go to a live place (another elephant's mouth, a player's hand, a fruit): end the key with a mark's name
  (`client/trunk/TrunkMarks`), and on the server say whom or where with `aimAt`. Its doing's number goes in `DOING_CLIPS`.
- **The water** (`client/WaterJet`) knows no animal: `blow` once a client tick. Use it for every squirt and shower to come.
- **To look at one**: `/summon antcolonies:african_elephant ~ ~ ~ {Led:1b,Doing:6b}` drinks over and over, `Doing:14b` showers. In
  the running game: `tools/film/elephant_water.film`.
- **Fruit from your hand** (`tools/elephant_scenes_food.py`, `HandGoal`; every number a pick). Hold out anything in the item tag
  `antcolonies:fruit`: a calm grown one within 12 blocks walks up, takes one with its trunk's tip and eats it (it heals a little).
  Not one you hurt in the last half minute, nor if you run at it. One of a herd comes at a time.
  **Trust**: each gift counts, up to 10, saved with that elephant: it comes from farther (to 20 blocks) and from 5 gifts on faster,
  and notices, warns and charges you from nearer, down to half as far. Hurt one and its whole herd forgets your gifts.
  To look at it: `/summon antcolonies:african_elephant ~ ~ ~ {Led:1b,Doing:25b}` reaches for you over and over.
- **The calf and the mud** (`tools/elephant_scenes_calf_mud.py`; films approved by the user; every number and trigger a pick):
  - *The puzzle* (`Doing:20b`): a calf at ease by its mother, who stands still, every 2 to 4 minutes. Its trunk swings as a rope, worked
    out in Python and baked whole into the clip (`whole` in the scene), so no trunk scene is laid over it.
  - *The baby drink* (`Doing:21b`): with the herd at the water a calf goes to the nearest straight edge whose water is level with the
    bank, kneels and drinks with its mouth, once each visit. No such edge, no kneeling: its mouth would not meet the water. The user's
    word on it: the trunk rests on the water.
  - *The mud bath* (`Doing:22b`): at the midday rest, in the dry, a grown one with mud within 16 blocks goes and throws it over
    itself, once a day. Mud is the savanna's own while soft, and Minecraft's. The coat is the framework's `MudCoat`: it dries, flakes and
    washes off by itself. Its masks (from the back down) come from `python tools/mud_masks.py --steps --thrown --game <models>`.
  - A calf's are for calves, the bath for grown ones. An alarm or a hurt breaks them off at once. In the game: `tools/film/elephant_calf_mud.film`.
  - Mud flies as `WaterJet`'s second stuff (`Stuff.mud`), in the soil's own colour.
- **Picking fruit** (`FruitGoal`): while the herd feeds, a grown one looks every 10 to 20 seconds for ripe figs or waterberries within
  10 blocks that its trunk just reaches (a bull: 4.4 to 6.9 blocks up), stands so that it does, picks one bunch and eats it, then
  leaves fruit alone for 2 minutes. The bunch bears again as after a player's hand. Not with `mobGriefing` off. Doum nuts hang 7 blocks
  up and more, out of reach, so:
- **Doum nuts** (`NutGoal`): while the herd feeds, one looks every 15 to 30 seconds for a doum palm within 14 blocks. Nuts already on the ground
  it eats; else, if bunches are ripe, it shoves the stem (`tree_shove`), they all fall, and it eats up to 4 heaps, then rests from it 2 minutes.
- **The sniff** (`SniffGoal`): a player who stood in one spot for ten seconds within 16 blocks of a calm herd is smelled by one of it:
  face, hand, a huff. About every four minutes; walk off and it lets you be. In the running game, all of these:
  `tools/film/elephant_pick_sniff.film`, `tools/film/elephant_fruit.film`.
- **You jump or crouch while it smells you** (`SniffGoal`): jump or run and it gets a fright, walks back two blocks, shakes its head and asks
  (`flinch`); crouch and it steps nearer and pats your head three times (`pat`). The clip plants its feet and the server moves its body by
  the same sum (`StageWalk`, `back` in the trunk file): a new scene that walks needs `back(t)` and `STEPS` in `Moving`, no code. No room
  behind it: only a snort. In the running game: `tools/film/elephant_jump_pat_nuts.film`.
- **Agreed next** (the user, 2026-12-23). Family: hello (trunk to the other's mouth), mom's touch, trunk wrestling. Later:
  spraying other elephants, carrying branches.

## Its ears and tusks

The user, 2026-12-23: "the new ears are perfect".
- **The ears are heavy sheets** of four pieces that bend (`ear_l`, `ear_l_outer`, `ear_l_edge`, `ear_l_low`; the same for r). A clip
  or a scene only turns `ear_l` / `ear_r`: how far the elephant holds the ear out. `tools/ear_kit.py` adds the rest, for clips and
  scenes alike: lag, whip, the hop of each step, falling forward with the head, the slap on the neck where it stops. Big quick
  holds whip well (a fan: 54 to 58 degrees in 0.6 s). `still = True` on a scene leaves its ears alone.
- **After a change** to a clip or the shape: `python tools/african_elephant_models.py game` (or `anims`), then `water_spray.py bake`,
  then the mud pictures if there are any.
- **The tusks**: one smooth sweep of short eight-sided pieces to a sharp point, old ivory whose marks run only lengthwise. The old
  tusker's sweep ahead and up: turned down, they went into the ground whenever his head dipped. The cow's (2026-12-24, the user's pick) are slender,
  curve gently and keep their thickness till near the point, as real cows' do; a bull's are cones.
- Known: stepping up or down a block, the ear still sinks into the shoulder for a moment.

## How its size is handled

- Its box is under 3 blocks wide (Neon's card says 3.2 for a bull), so its routes need a gap of 3 blocks, not 4.
- The savanna trees' leaves are nothing to it, in its routes and to its body (`AfricanElephantEntity.asks`): a crown 4 blocks
  up would else be a wall. Wood stops it, and so do Minecraft's own leaves.
- Water more than a block deep: it wades no further and makes for the nearest shore (`SwimOutGoal`), and a herd picks its
  places on its own side of a river (a route never gets so big a body through deep water).
- Neon's slow step up and down a block plays where its whole body has room to land; on rough ground it takes the plain step.
- Cost: 0.04 to 0.08 ms an elephant a tick. Picking the herds' places adds at most about 0.3 s to 2,048 blocks of new land
  (the warthogs' and impala's take 0.7 to 3.6 s), on the background thread that makes land.

## Its sounds

Astra's edits of the owner's recordings (`docs/handoff/african_elephant.md`), as sent, none made louder:

- Grown ones: a low rumble at peace (each about every two minutes, so that a herd does not drone); a leader's soft greeting
  with its trunk up; the warning trumpet after the rush that stops short; one charge cry for each alarm, as it sets off in
  earnest, never on the bluff; its step; its ears fanned.
- A calf at peace hums, peeps or puffs softly about once a minute, sighs as it lies down and now and then asleep, and
  nuzzles (once a minute at most) when it has caught up with the grown one it goes to. These six are the relaxed calf takes of
  Astra's sound studio (`tools/sound-studio`), as they are.
- A calf's fright: one cry for the whole herd at a near threat, short, or a long call when the grown one
  it goes to is over 10 blocks off.
- Still Minecraft's ravager: being hurt, dying, and a calf's soft steps.

## Not for now

Hurt and death sounds of its own.
