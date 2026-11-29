# The scrub hare in the game (planned 2026-11-28; steps 1 and 2 built the same day)

The user, 2026-11-28: the hare goes into the game first, then the martial eagle right after; a linked session makes the hare's
remaining clips (`claude/hare-more-clips-2e904c`). Animals are fun first: every number here is my pick, inspired by the real
scrub hare (*Lepus saxatilis*), no source checking. Its model and clips: `tools/scrub_hare_models.py`; the eagle's swoop on
it: `tools/eagle_hare_duet.py`.

## What a player sees (my picks)

- **By day it lies up in a form:** soon after dawn (7:00) it finds a spot in cover within 16 blocks (in a grass tuft, a
  fern or a dead bush, or tucked beside a bush's leaves or a trunk; `#antcolonies:hare_cover`) and lies there in its `rest`
  clip till dusk, a few blocks from where it lay the day before.
- **Lying up, it sits tight:** something coming within 10 blocks (a player standing up, 5 crouching; a lion, a crocodile,
  a monitor, an otter) makes it press `flat`, ears down, trusting its coat. Only when the thing is within 3 blocks
  (2 crouching), or it is hit, does it burst out and run. That is the real hare's way, and the fun of it: you nearly step
  on one before it flies off.
- **From dusk (17:00) till dawn it is out:** it grazes (`graze`) for 10 to 30 seconds at a time, hops on (`hop`, about 1.6
  blocks a second) 2 to 6 blocks to the next patch, sits up and looks round (`idle`), washes its face (`wash`) now and
  then, and rests a minute (`rest`) once in a while.
- **Out in the open it watches first:** something within 12 blocks makes it stop and sit up (`idle`) with its head turned
  to watch it. Within 6 blocks, or a player sprinting within 12, or a lion within 16, it bolts.
- **The bolt:** its `run` at about 6.5 blocks a second (a sprinting player runs 5.6, so it gets away), 20 to 28 blocks
  straight away from the danger with one or two sharp swerves on the way (the real hare's zigzag); then it slows to a hop,
  sits up and looks back for a few seconds before it carries on. It never fights.
- **Its death:** the `death` clip (it rolls onto its side), then raw rabbit and sometimes a rabbit hide.
- **Its life:** the animal life kit, sexes two, sizes 0.9 to 1.05 (males a little smaller, as in real hares); one world
  spawn in seven is a half-grown leveret (0.55 of grown, grown in 4 days). No breeding yet.

## The Minecraft side

- **Built 2026-11-28 (steps 1 and 2):** `animal/ScrubHareEntity`, `animal/ScrubHareGoals`, `client/ScrubHareModel`,
  `client/ScrubHareRenderer`, `gametest/ScrubHareTests` (category `land`), `tools/film/scrub_hare_frames.film`. Measured in the
  game tests: pressed flat at 9.3 blocks, out at 2.7; out at night watched at 11.7, ran at 5.7, its run at 6.4 blocks a
  second at its fastest, stopping 33 blocks off; foraging hops at 1.57 blocks a second.
- **Box** 0.4 wide and 0.55 tall (the model is 0.8 long, 0.3 wide, its ears 0.86 up), eyes at 0.45; drawn out to 48
  blocks (Minecraft would draw a box this small only to about 30).
- **Health** 6 (3 hearts); no attack.
- **Clips** played by name from its clip file (`Clips`), its gaits from its body plan (`gaits`: `hop`, then `run`, with
  `GaitShift` changing on the stride), its doings synced as one byte, as the buffalo and the otter.
- **Appears from the spawner, kept near the player** (the land plan's small-life way, `docs/plans/land-animal-homes.md`):
  its own group `ANTCOLONIES_SCRUB_HARE`, cap 8 round a player, alone (groups of 1), weight 10, in `#minecraft:is_savanna`,
  through the quiet-savanna gate; on grass, coarse dirt or dirt open to the sky, not in water. Kept within 96 blocks of a
  player, removed past 128 (as the river's small life). The land plan's `LandPlaces` share is not built yet: the hare lives
  on all the open savanna, so it needs none (its row on the ladder: common).
- **Spectator:** Minecraft spawns nothing round a spectator, so new hares appear only round a player in creative or
  survival.

## Steps

1. **The hare itself:** `ScrubHareEntity` (doings, clips, gaits, its day), `ScrubHareGoals`, `ScrubHareModel` (its head
   turned to what it watches), `ScrubHareRenderer`, registration, the spawn egg, the life file, the loot table; frame
   films of every clip in the game (`tools/film/scrub_hare_frames.film`). Game tests: it lies up by day in cover, sits tight
   and bolts at the last moment, bolts from a player in the open, its run and hop paces.
2. **Spawning by itself:** the spawning check list (`CLAUDE.md`): its group, its spawn rule, the gate, the world's own
   checks in a game test, its row in `docs/LIVING-THINGS.md`.
3. **The eagle's swoop** (built 2026-11-29 with the martial eagle's own entity, `docs/plans/martial-eagle-game.md`): the
   hare as partner B of `eagle_snatch`, its duet player and the eagle's hunt ending on the duet's first spot; taken, it
   lies dead (its `dead` clip held, no loot) while the eagle feeds and is gone when eaten.

Later (not planned yet): breeding and leverets left alone in their forms (real hares visit them once a night), jackals and
lions hunting it, the linked session's new clips (a hop that stops on its hind feet landing, jinks, sitting up tall,
turns, a scratch) wired in as they are approved.
