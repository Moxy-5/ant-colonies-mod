# Driver ants: the ten essential animations, one session each

Started 22 December 2026 on the user's word ("That's perfect, start the 10 sessions"). This page is the rules all ten share. The list with each one's little thing, the
feeling, and the line between alive and cartoon: `docs/plans/driver-ants-animations.md` (read it first). Real facts: `docs/research/driver-ants.md`. Craft:
`docs/ANIMATION-GUIDE.md`. The session that started you (the lead) gathers the films on the website and is the only one that merges.

## What the user wants, in their words

"Clean cute animation, it's the little things genuinely", strong imagination "but not too much where it gets cartoonish". Colony life only: nothing done to the player.
Fun in Minecraft before rare facts. No crowds: a handful of ants, each one real. The walk is approved as "perfect": do not change how it feels.

## The kit

- `tools/driver_ants.py`: `Ant`, `Grub`, `Body`, the pose words, `stage(...)`, sizes. `Ant.pose` turns are + nose up, + to HER LEFT; `Actor.yaw` and a path's heading
  are + to her RIGHT. Models: `Blockbench/Driver-ant-films/models/` (small, medium, soldier, queen, egg, three grubs, pupae, pale new adults).
- `tools/driver_ants_walk.py`: `Walk(ant, path, pace)`. The path is where she goes, `pace(t)` 0 to 1 lets her slow, stop with all feet down, and go on.
  `python tools/driver_ants_walk.py OUT check medium halt`. A hard bend: about 22 degrees a stride at most. Leaving and entering your own poses: start from
  `walk.pose(t)` at that moment and ease every bone from it, feet kept where they stand.
- `tools/driver_ants_road.py`: key poses the user has seen for always in a hurry, on guard and baby on board, and helpers (`jaw_point`, `held`, `feeler_tip`).
- `tools/coat_film.py`: `Stage.film`, `sheet`. `s.cams` may be set for every frame, for a camera that goes along (see `shoot` in the walk).

## Your files, and only yours

- `tools/driver_ants_<name>.py`: your animation. It has `scene()` giving `(actors, pose_at, seconds)`, so the lead can put it on the website in 3D, and it runs as
  `python tools/driver_ants_<name>.py OUT [check|sheet|film|slow]`.
- `Blockbench/Driver-ant-films/films/<name>.mp4`: the film, 6 to 12 seconds at real speed, then its best moment 3 or 4 times slower. Two views side by side, close up. Under 5 MB.
- `docs/plans/driver-ants-ten/<name>.md`: half a page: what happens, your picks, what makes it play in the game (a sensed reason, never a random roll), which pieces can be
  used again, what is unsure.

Never edit the shared tools above, the shared plans, the website, `savanna/`, `framework/`, Astra's files (`Blockbench/Driver-ants/`, anything termite) or Neon's. If a
shared tool has a fault or lacks something you truly need, work round it in your own file (a subclass is fine) and say so in your note.

## The way

1. Three to five key poses first, as pictures and as black shapes. Mend them until they read.
2. Then motion: body, weight, feet, feelers last. A foot that is down never slides. One little thing to love, shown once.
3. Measure (`check`): planted feet slide under 0.05, at least three feet down unless the scene lifts them on purpose, nothing under the ground, bodies not in each other,
   carried things stay in the grip, no joint snapping.
4. Look at frames of your own film close up before you call it done.

**Three helpers, each used once, none of them animates.** Give each only what its job needs, in a short brief: (1) the pose judge sees only the black shapes and says what
it thinks is happening; (2) the film judge sees only frames of the film: clean and cute, or cartoon, or dull? (3) the fault finder looks for sliding feet, bodies in each other,
stiff or snapping joints. You decide what to take from them. No other agents.

## Be kind to the computer

Ten sessions share it. No gradle, no game, no game tests: nothing here needs them. One render at a time in each session, each command done in about a minute: film the real
speed and the slow part as two files and join them with ffmpeg. Pictures you try things with go to your scratchpad, not the repository. Stop only programs you started. The
disk is nearly full: leave nothing big behind.

## When you are done

Look, then commit your own files on your own branch and push it. No merge into `master` or into another branch, no pull request. Show the film in your chat (SendUserFile, as a player). End with a few
plain sentences: what happens, the little thing, what you measured, what is unsure, your branch. Small choices are yours; do not stop to ask the user.

## Where the ten are (22 December: all finished, films on the website, none merged; the user has not judged them yet)

- walks: `claude/ants-walks-597fe8`
- standing: `claude/ants-standing-1a3e5d`
- greeting: `claude/ants-greeting-07f001`
- guard: `claude/ants-guard-d05e87`
- baby: `claude/ants-baby-81b689`
- feeding: `claude/ants-feeding-cd46d4`
- queen: `claude/ants-queen-18d0a3`
- digging: `claude/ants-digging-16fda5`
- bite: `claude/ants-bite-024793`
- hurt: `claude/ants-hurt-138c9d`

The small worker's and the soldier's numbers from `walks` are in `GAITS`. For the game: switch off Minecraft's own tipping over for these ants, or they fall twice (`hurt`).
