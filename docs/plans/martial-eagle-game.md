# The martial eagle in the game (planned and built 2026-11-29)

**Built 2026-11-29** (all five steps, `claude/eagle-game-dd1a00`); what was built and found is in `docs/HISTORY.md`.

The user, 2026-11-28: the scrub hare first, then the martial eagle right after, with its approved swoop on the hare (the duet
`eagle_snatch`, `tools/eagle_hare_duet.py`: "yes thats perfect"). Animals are fun first: every number here is my pick,
inspired by the real martial eagle (*Polemaetus bellicosus*), no source checking. Its model and clips:
`tools/martial_eagle_models.py`, `tools/martial_eagle_anims.py`, the card `docs/handoff/martial_eagle.md`; the hare's side:
`docs/plans/scrub-hare-game.md` step 3.

## What a player sees (my picks)

- **Where it lives:** one giant tree in four has an eagle (`worldgen/EagleHomes`, a dice roll from the tree's foot), laid
  with the land when the tree is (the land plan's big-animal way, `docs/plans/land-animal-homes.md`: kept for good, never
  from the spawner, so it is there in spectator too and only in new land). Giant trees are about every 96 blocks, so an
  eagle about every 190 blocks of big savanna. Its tree is its home: it perches on the highest bare branch top of the
  crown open to the sky (a log top, else the highest leaves), at least 5 blocks up; it finds the spot again if the tree
  grows or sheds the branch. An eagle from an egg takes the nearest tall tree within 32 blocks, or none (then it rests on
  the ground).
- **Its day:** it roosts on its perch from 18:30 to 6:30. By day it soars over its range (within 64 blocks of its tree, 24
  to 36 blocks over the ground) for one or two minutes at a time, circling in thermals (`soar_glide`, banking into its
  turns), then glides home to sit a while (`perch_idle`, now and then preening, rousing its feathers or calling).
- **Its hunt:** it hunts whenever it is awake and a hare grazes; hares lie up by day and graze from 17:00 to 7:00, and
  the eagle roosts from 18:30, so its hunts fall from 17:00 to 18:30 and from 6:30 to 7:00 by themselves (the real
  eagle's dawn and dusk kills, fun as a sight at sunset; no hunting hours of its own: one rule fewer). From the soar or
  its perch it picks a grazing hare within 40
  blocks, out in the open, on flat dry ground (the duet's arena), and comes round to a point 18 blocks behind and 10 over
  it (2026-12-21; it also looks as it climbs and glides home); as soon as a clear stoop fits, it folds into it
  (`stoop_dive`) and dives along one smooth curve that ends behind the hare at the duet's first spot, at its height and at
  the duet's own speed. A hare hears a stoop that starts more than 50 degrees off its back, or one that comes while it is
  still jumpy from its last fright, and bolts: the eagle strikes the empty ground (`stoop_strike`) and climbs away.
  Measured 2026-12-21 (BUGS 538's fix; a pair at its tree, 6 hares kept grazing, the clock held at 17:30, both kept
  hungry, 6 runs of 4 minutes): 46 stoops, 19 hares, so about 1.3 hares in the 2,000 ticks a day when eagles and hares are
  both up (0.25 before). Not soaked over real days with the hares' own spawning. Fed, it hunts no more till the next day.
- **The kill:** the approved duet (5 s): the hare hears, bolts one bound, is struck and pinned, kicks and goes still; the
  eagle mantles over it. Then it mantles a few seconds more, tears at the hare for 40 s (`eat_tear` over and over) and
  flies home; the hare's body is gone (eaten). Nothing drops from a hare an eagle took.
- **Shy of people:** perched, mantling or eating, a player within 10 blocks (5 crouching) or a hit sends it off (an eating
  eagle leaves its kill). It never attacks. In the air it pays players no heed.
- **Its death:** the `death` clip on the ground (one in the air falls first); it drops 1 to 3 feathers.
- **Its life:** the animal life kit, sexes two, females about 10 percent bigger (sizes 0.95 to 1.0 male, 1.05 to 1.1
  female, of the model drawn at 0.5); no young or breeding yet.

## The Minecraft side

- **Box** 0.7 wide and 1.1 tall at size 1 (perched it stands 1.25; flying its wings overhang the box, as the card
  suggests), health 16; drawn and tracked to 160 blocks (it soars high), positions sent every 2 ticks (smooth flight).
- **Flight is the game's own placing, not Minecraft's physics** (the legs, `animal/EagleFlight`): no gravity and no
  pathfinder in the air; each tick it moves where its flight puts it. Soaring steers toward a point ahead on its
  thermal's circle (turns at most 3 degrees a tick, height eased to its height over the ground under it and ahead). Its
  planned flights (the stoop, the glide in to land) are one smooth curve from where it is, going its way, to where it must
  be, going the way it must go there, flown at a speed that eases from its own to the end's, checked clear of blocks
  before it starts. On the ground (the kill, eating, an egg's) it is an ordinary mob with gravity.
- **The duet's entry** (the framework's `Duets`, a new socket: a part that flies in, `lift_a` in the baked table, written
  by `tools/duets.py` from the plan's `entry_lift_a`): the stoop ends 8 ticks (the blend) short of the first spot, at the
  first spot's height plus its root's lift plus 8 ticks of the clip's own drop. Over those 8 ticks the duet eases it
  straight onto the stage, its height down to the ground's at the same even rate as its clip player blends its root up
  to the lift, so the bird drawn keeps flying one straight line at the duet's speed; from then the clip's root carries
  the height. Both partners are placed from one synced clock (as the otters'); the hare is partner B with the eagle's
  table.
- **What it does** is synced as one byte; the clips are played by name, blended 8 ticks (the card's verified blend).
- **Spectator:** eagles are laid with the land, so they are there in spectator; hares come only round a player in
  creative or survival, so to see a hunt, stand (not spectate) near an eagle's tree at 17:00.

## Steps

1. The eagle itself: `MartialEagleEntity`, `EagleFlight`, `EagleMind`, `MartialEagleModel`, `MartialEagleRenderer`,
   registration, the spawn egg, the life file, the loot table.
2. Laid with the land: `worldgen/EagleHomes` from the giant tree's piece.
3. The hunt and the duet: the framework's lifted entry; the hare as partner B (its duet player, its `dead` exit, its body
   kept while the eagle eats).
4. Game tests (`land`, `MartialEagleTests`): perching on a tree's top, roosting at night, flying off from a player, the
   soar's height, the stoop reaching the duet's first spot, the duet played to its end with the hare dead and eaten.
5. Frame films of every clip in the game from three sides, and the hunt stepped a tick a picture
   (`tools/film/martial_eagle_frames.film`).

Later (not planned yet): other prey (monitors, guineafowl, young antelope: each needs its own duet), carrying a kill up
into its tree, a pair at one tree, breeding and the pale juvenile.
