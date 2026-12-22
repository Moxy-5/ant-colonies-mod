# The gemsbok (oryx): how it lives

Fun first, inspired by the real gemsbok; every number is Claude's pick. Models and 14 clips are Neon's
(`docs/handoff/gemsbok.md`). Code: `animal/GemsbokEntity` (life, herd, danger, births) and `animal/GemsbokGoals`
(its goals); numbers of its life in `data/antcolonies/animal_life/gemsbok.json`. Tests: category `gemsbok`.

## Built (2026-12-19, the user's picks: a herd's day, danger, calves; "runs, fights if cornered")

- **Herd.** The gemsbok within 32 blocks are one herd; a grown bull leads, else a cow. The others keep within 10 blocks
  of the leader (a calf within 5 of its mother).
- **Day** (`GemsbokGoals.DayGoal`, by the day clock). Morning and afternoon: grazing, a pause with the head up, a few
  steps on, then the nearest grass within 5 blocks (tall grass is cropped short, never bared). Afternoon, once a day:
  a drink at water within 16 blocks. 11:00 to 14:30: the leader walks to shade within 20 blocks, if any, and lies down;
  the others lie down when it does. 18:30 to 5:00: all sleep but one grown one on watch, a minute each in turn.
- **Danger** (`GemsbokEntity.mind`). It fears players (creative ones too; never spectators), grown lions and crocodiles
  out of the water. Noticed (a walking player at 20 blocks, crouching 8, sprinting 28; less when grazing, lying or
  asleep): it snorts, the herd stands up, watches and bunches. Within its flee reach (a player 10, crouching 4,
  sprinting 16): the herd gallops off and keeps running while the danger is within 28. A player who stands still ten
  seconds is minded no more.
- **Fight.** A grown one that is hurt turns on what hurt it (the others run); a hurt calf runs and every grown one within
  16 blocks turns on what did it; a grown one that has run 1.5 s and still has the danger within 3.5 blocks is cornered
  and fights. A fight is a moment's horn warning, then charges, for 12 s after the last hurt; then it makes off. Hurt by
  nothing alive (fire, a cactus, a fall), it gallops off from the spot, alone.
- **Paces** (`GemsbokGoals`). A calf steps and walks by its size (`walkSpeed`), so it walks in its walk clip; it trots and
  gallops as fast as the herd, to keep up. The clips' planted feet move, measured at play speed 1: walk 0.036 blocks a tick,
  trot 0.15, gallop 0.30, charge 0.28; `animate` divides by these. The walk clip is slow for the game's walk (0.083): its
  legs turn over about 2.3 times as fast as Neon drew them.
- **Calves.** On the animal life kit: a calf (the calf model) 4 days, a teen (the grown model, small) 3 days. A grown cow
  with a grown bull within 16 carries 2 days and drops one calf at the midday rest, only while fewer than 6 gemsbok live
  within 48 blocks (the spawn group's cap). The newborn lies hidden for 3,000 ticks, its mother keeping within 10 blocks.
  The calf of a cow a player keeps (named, or once on a lead) is kept as she is: never removed when the player is far.

## Its body, and the flats' toll (2026-12-21, the user: "Yes, add them")

- **A dead gemsbok leaves its body** (`RemainsEntity.Kind.GEMSBOK`), whatever killed it (one in deep water sinks away). 28
  bites at size 1, a calf fewer; the meat rots in a day, the bones crumble in another, as every carcass. A player still
  gets the leather and the beef.
- **The toll** (`GemsbokEntity.toll`): between 9:00 and 11:00, one morning in two, a herd of four or more grown ones on the
  deadwood flats loses its oldest to age and thirst: never the leader, a carrying cow only if there is no other, never a
  mother of a hidden calf, one a player keeps (named, or once on a lead, and their calves), or one under a tree. Smaller herds lose none, and births and the world's own
  spawning (cap 6) fill a herd up again. By day the vultures come down to it, at night the hyenas finish it.
- **The pose.** Neon's death clip fits the calf's small model; a grown one ended a third of a block in the air on one horn's
  tip. The game has its own `death_grown`, and `gemsbok_carcass.animation.json` holds the last frames of both.

## In the animation engine (2026-12-22)

- Body plans `gemsbok` (bull, cow) and `gemsbok_baby` (the calf, on its own model); no soft joints, nothing of its drawing
  or its 15 first clips is changed (`tools/gemsbok_anims.py check` holds their fingerprints). New clips are made by
  `tools/gemsbok_anims.py` with `tools/gemsbok_rig.py`; look at one with `tools/clip_look.py`.
- **Small faults the checker finds in the first 15 clips, left as they are** (1 px is 6 cm; none is seen at a glance):
  gallop and horn_charge: hind hooves up to 1.4 px in the ground, the front ones stop 0.4 to 1.4 px short of it (the calf's
  3.4), stifles 0.6 px into the belly; drink: hind hooves hang 1.7 px; horn_threat: hind hooves hang 1.5 to 2.1 px;
  horn_gore: front hooves lift 1.4 to 2.2 px; on the calf also walk (hind hooves 1.1 px over) and trot (2.2 px); rest_start
  and rest_end: a front hoof up to 2.2 px in the ground for a moment. Mend only when one of these clips is remade.
- **The twelve clips made for the engine** (names carry `animation.gemsbok.`; nothing in Java plays them yet). Each had three
  rival stories (a hunter's, the prey's, the weight's) and critics who saw only pictures. The user on the first calf's play,
  which landed sprawled and looked round: "a bit much ... something more minecrafty and clean". So for all of them: few clear
  poses, legs under the body, heads level, the ground answers.
  - `held_sink` 2.9 s, `held_down` 4.2 s (loop), `death_down` 2 s: the weight hangs low on the right haunch and that hip stops
    dead; it sits like a dog, two weakening heaves, the front gives; down, one foreleg stays stretched out in front (the leg that
    will not fold), one big heave, a smaller one; dying, the neck sinks first, then it rolls, the legs sliding over the ground.
    `calf_held_sink` 2 s, `calf_held_down` 3.8 s, `calf_death_down` 1.7 s: the calf's, on its own model: it runs on the spot,
    sits, calls twice, listens.
  - `mood_alert` 5.2 s (loop): the watchman: head high, horns up; it dips its head to measure what it sees, lifts a hoof and does
    not stamp, looks to the herd. `snort_alarm` 1.9 s: one blow, the recoil lifts the hoof, it stamps, a glance to the herd.
  - `stumble` 1.19 s: hit on the left haunch at a gallop. Start it at the gallop's 0.40 s, go on in the gallop at 0.21 s; it
    carries its own way (a `path root` note: 89 px, the gallop does 117 in that time).
  - `step_up_1000` 1.7 s, `step_down_1000` 1.65 s: grown ones, walking, one block; slower than the impala's 1.25 because heavier.
    Begin with the block's face 19 px (up) or 11 px (down) before its middle: `block_moves/gemsbok.json`.
  - `calf_play` 3 s: a little bow, two stiff bounces, one small kick, square on its feet, a tilt of the head.
- **Switches the checker still flags, meant so:** resting to `held_down` and `held_down` to `rest_end` (the calf's too): the
  folded foreleg shoots out, or comes in, within a quarter second. It was just grabbed, or just let go.

## Not built (not for now)

- Nothing hunts it in the game yet (lions do not take gemsbok); its held clips and spots are ready.
- Bulls sparring, lone bulls, teens leaving the herd.
- Clips it has none of: nursing; the calf's own block steps, watch and stumble (it has the grown one's timing only).
