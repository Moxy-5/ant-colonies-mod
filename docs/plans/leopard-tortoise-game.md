# The leopard tortoise in the game (planned and built 2026-12-10, `claude/leopard-tortoise`)

The user, 2026-12-10: "lets add the leopard tortoise to the game I honestly forgot to add them so its older but look to
neons handoffs". Neon's model, paint and 12 clips were approved by the user on 2026-11-22 (`docs/handoff/leopard_tortoise.md`,
`v3`) and merged long ago; nothing played them. Animals are fun first (the `CLAUDE.md` rule): inspired by the real leopard
tortoise (*Stigmochelys pardalis*), every number here is my pick, no source checking.

## What a player sees (my picks)

- **A slow, heavy plod:** its `walk` at about 0.24 blocks a second for a grown one (Neon's clip is made for 0.16 at its
  size; played about one and a half times as fast, its feet still planted), slower for a small one (its pace times its
  size). It climbs a one-block step without a hop (Minecraft's own step, as the buffalo and crocodile).
- **Its day, by the shared day clock** (`Colony.dayTimeAt`):
  - **Night (18:30 to 6:30):** it walks to cover within 12 blocks (tall grass, a fern, a dead bush, beside a bush's
    leaves, a trunk or a raisin bush: the hare's own cover rule, shared) and pulls into its shell there to sleep
    (`retract_in`, then `retract_hold`, eyes shut). Real tortoises shelter under bushes and in grass tussocks at night.
  - **Morning (6:30 to 9:00):** it comes out (`retract_out`), walks to open ground in the sun (no leaves over it) within
    8 blocks and basks (`bask_down`, `bask`) to warm up, then gets up (`bask_up`). Not under the world's rain clouds.
  - **Late morning (9:00 to 11:30) and afternoon (15:00 to 18:30):** it grazes: at a plant at its beak it grazes
    (`graze`), cropping tall grass to short now and then (a bite about every 8 s, 2 or 3 a patch; Minecraft's grass
    never grows back, so short grass is left, as the buffalo and warthog do); then it plods 2 to 6 blocks to the
    nearest grass it can see, back toward home when it is more than 16 blocks from where it first came.
  - **Midday heat (11:30 to 15:00):** it walks to shade under a tree within 24 blocks and lies there (`bask_down`,
    `bask`); with no shade near it lies where it is.
  - **A drink once a day** from 15:00, at water within 24 blocks (`drink`, 8 to 14 s at the bank). (Drinking the rain
    where it stands was dropped: Minecraft's savannas show no rain falling, so it would look like drinking nothing.)
- **Its shell, its only defence:** something it fears coming near makes it pull in with a hiss (`retract_in`, held in
  `retract_hold`): a player within 3 blocks (1.5 crouching; never a spectator), a lion, python, crocodile or monitor
  within 5, a buffalo, hippo, warthog or impala within 2. It stays in while any is within 4 blocks, and 5 s after the
  last one has gone (10 s after a hit), then peeks out and stands (`retract_out`) and carries on.
- **In its shell** it takes a quarter of any damage and no knockback, and nothing pushes it. Out, it is still a tough
  animal: 20 health (10 hearts) and 4 armour.
- **Struck in the face:** hit by a player standing in front of its head within 2.2 blocks while it is out on its feet,
  a grown one hisses and snaps back once (`bite`, half a heart to a survival player still in reach on the snap, tick 10)
  and then pulls in. Hit any other way, it pulls in at once. Its only bite, and only for a reason.
- **Where it looks:** standing calm, its neck and head turn toward what catches its eye (a player within 8, anything
  moving within 5), as the hare's.
- **Its life:** the animal life kit, two sexes; males 0.85 to 1.05 of a grown size (Neon's 0.62 drawn scale, 1.48 blocks
  long), females bigger, 0.9 to 1.16 (Neon's "giant old" size; real females are the bigger ones); one world spawn in six
  is a young one (0.45, about 0.66 blocks long), half grown (0.7) after 8 days, grown 8 days later. No breeding yet.
- **Its death:** the `death` clip, a second lying, then gone; killed by a player it drops a turtle scute one time in
  three (a plate of its shell).

## The Minecraft side

- `animal/LeopardTortoiseEntity` (doings and clips, the shell, the bite, its life), `animal/LeopardTortoiseGoals` (its day),
  `client/LeopardTortoiseModel` (its head turned), `client/LeopardTortoiseRenderer`; the body plan gets its `postures`
  (standing; `shell`: down `retract_in`, held `retract_hold`, up `retract_out`; `lying`: down `bask_down`, held `bask`, up
  `bask_up`), its one gait (`walk`) and its controller.
- **Box** 0.9 wide and 0.8 tall at size 1 (Neon's card: the shell 1.00 long, 0.80 wide, 0.77 tall; boxes are square, so
  it fits one-block gaps), eyes at 0.45; tracked 6 chunks; drawn as far as Minecraft draws a box its size (about 55).
- **Spawning by itself** (the spawning check list, `CLAUDE.md`): its own group `ANTCOLONIES_LEOPARD_TORTOISE`, cap 2 round a
  player (the land plan's "sometimes" step, one at a time), weight 10, alone, in `#minecraft:is_savanna`, through the
  quiet-savanna gate; on grass, coarse dirt or dirt at the ground's top, not mud, not in water; kept within 96 blocks of a
  player, removed past 128 (the hare's way). My pick, as the round-up plan says: from the spawner, not laid with new land
  (it is solitary, with no herd or home to keep). So, like the hare, none appear round a spectator.
- **Its plod kept up** (`animal/SlowWalk`, shared with the small creatures, 2026-12-10): Minecraft drops each part of a
  speed under 0.003 blocks a tick before an animal travels, and the plod carries less than that from tick to tick, so it
  walked 0.10 blocks a second where its plod is 0.23 (measured in its test). The cricket had the same fault, fixed in
  `SmallCreature` on 2026-12-03; that fix is now one shared part both use.
- Tests `gametest/LeopardTortoiseTests` (category `land`); film `tools/film/leopard_tortoise_frames.film` written, waiting
  for the user's go (no films till told).

## Steps

1. **The tortoise itself** and **spawning by itself** (above), built together (2026-12-10, `claude/leopard-tortoise`).
   **As built, measured in its tests:** the world's own spawner would put one on 437 of 2,646 spots of open grass (one
   height in six: a tortoise per group, alone); asleep in its shell in cover 508 ticks after 20:00; basking at 7:00; in
   the shade at midday after 694 ticks; drank 935 ticks after 16:00; grazing 2 tufts, its plod 0.21 blocks a second at
   size 0.88 (its designed 0.21); in its shell with a player walking up at 3.0 blocks, out 99 ticks after they left;
   struck in the face it snapped (half a heart off a survival player) and was in its shell 43 ticks after the blow, a
   blow of 4 there taking 0.86.
2. **Later (not built):** eggs and hatchlings (the round-up plan: a female digs a hole with her hind legs in the rains and
   lays; tiny hatchlings come up 8 days later and hide in grass; needs a dig clip from Neon), fallen fruit and flowers
   as food (kei apples, figs), the eagle taking hatchlings, gnawing an old bone.
