# The king baboon spider and its three prey insects in the game (planned 2026-12-03)

The user, 2026-12-03: "Lets get started on putting the tarantula and the 3 prey insects into the game look to neons
handoff". Neon's two cards: `docs/handoff/king_baboon_spider.md` (the King Baboon tarantula, v12, a 0.70-block legspan, 13
clips with a block up and a block down) and `docs/handoff/prey_batch1.md` (the armored ground cricket, the Picasso shield
bug with 8 coats and the African sun beetle that flies; 8, 8 and 10 clips, each with a block up and a block down). All
user-approved on `neon/studio`; taken from it file by file (not a merge: the branch also holds the python's newest clips,
which wait for the user). Animals are fun first: every number here is my pick, inspired by the real animals, no source
checking.

## The sizes (the user's, through Neon)

The engine's open call on small creatures ("each needs a size picked by eye", `docs/DESIGN.md`, "The animal kit") is
made by the user with Neon: the spider 0.70 blocks across its legs (lowered from 1.0 by the user), the cricket 0.30 long,
the shield bug 0.17, the sun beetle 0.23. That is about three to six times life at a block a metre, and much smaller than
life on the ants' scale (a real king baboon spider is about ten Matabele majors across). So the spider is not built to meet
the ants or termites (their scale is strict); it hunts the three insects only.

## What a player sees (my picks)

- **The king baboon spider** (`antcolonies:king_baboon_spider`). A night hunter. From 19:00 to 5:30 it sits low in ambush
  (`burrow_crouch`) at its home; by day it keeps still in cover (tall grass, a fern, a dead bush, a dry tuft) within 8
  blocks of its home. Its display, the real "king baboon" one: a player or anything as big as a warthog coming within 3
  blocks (a crouching player 1.5) makes it rear up, front legs and palps raised and its fangs out (`threat_in`, then
  `threat_hold`, rasping at the clip's ticks 4, 14 and 24); it holds the display while the threat stays within 5. A
  survival player within its reach for a second, or one who hits it, gets the downward fang strike (`threat_bite`, a
  heart and 4 s of poison at the clip's tick 5; real venom hurts but does not kill); then it holds again, and folds its
  fangs away (`threat_out`) once the threat is past 5. Below half health with the threat still near, it scuttles off
  (`walk_fast`) 6 blocks. Its walk is slow (`walk`, 0.31 blocks a second); it walks only home and to cover.
- **The armored ground cricket** (`antcolonies:armored_ground_cricket`). Out at dusk and night (17:00 to 7:00), by day
  still in cover: since 2026-12-09 up in a grown bush within 16 blocks, two to a bush at most, climbing to its roost
  (the user's ask; `block/bush/BushHides`, `animal/BushClimb`), else in grass. It eats grass (green or dry tufts) and, better, remains at a kill (real armored crickets swarm on dead
  things): `graze_chomp` at one until full (a bite every 2 s, full at 8 bites), then a rest, then on to another plant (one it
  has not eaten at in the last 5) 2 to 6 blocks off (`walk`, 0.22 b/s). Its defence: anything (a player, the spider, a big
  animal's feet) within 2 blocks (a crouching player 1) makes it hunker in its spiked saddle snapping its mandibles
  (`threat_hunker`); one that comes within 0.8 or hits it gets a squirt of yellow blood from its sides (the real
  armored cricket bleeds on purpose) and, a survival player, a nip (half a heart); hit, or the danger kept near 4 s, it
  scuttles off (`walk_fast`) 5 blocks.
- **The Picasso shield bug** (`antcolonies:picasso_shield_bug`). Out by day (7:00 to 18:00), at night still under a plant.
  It drinks sap from living plants (grass, ferns, flowers, saplings, berry bushes): `sap_sip` 20 s at a plant, then walks to
  another plant within 5 blocks, the one nearest another shield bug first (they gather on the same plants). Its defence:
  anything within 1.5 blocks (crouching 0.8) makes it flatten its dome (`stink_hunker`) with a puff of stink (yellow-green
  specks) when it starts and each second; touched or hit, it scuttles off 4 blocks. Each one wears one of Neon's 8 coats,
  picked when it is made: the four common 18 in 100 each, the two uncommon 10, the two rare 4 (Neon's card's rarities).
- **The African sun beetle** (`antcolonies:sun_beetle`). Out on sunny days (8:00 to 17:00, not in rain); at night and in
  rain it keeps still under a plant. It eats at flowers, berry bushes and the sap at the foot of a living acacia's trunk
  (`fruit_nibble`, 15 s), and goes to the next one by air when it is over 4 blocks off: the open-elytra takeoff
  (`buzz_takeoff`), its flight (`buzz_fly`, 2.5 blocks a second, 1.5 to 3 blocks over the ground and over anything in the
  way) and the landing (`buzz_land`); nearer, it walks. Anything within 2.5 blocks (crouching 1.2) and it takes off and flies
  8 to 12 blocks away (in rain or at night it scuttles off instead).
- **Every insect** steps up and down a block with Neon's crawl over the block's face (`step_up_1000`, `step_down_1000`),
  the spider too; dies with its own `death` clip (lying where it died, a second, then gone).

## The Minecraft side

- **One base for the four, their motion their own** (`animal/SmallCreature`): the plumbing the warthog has (its doing and
  clip, played-out one-shots, gaits from its body plan played at its stride, the life kit, block moves through the shared
  `MoveRider`, saving, the film camera's facts, death) written once; each kind its own clips, numbers and mind
  (`KingBaboonSpiderEntity` and the three insects' entities, each with its goals).
- **Drawn at Neon's scales** (spider 0.35, cricket 0.160, shield bug 0.125, beetle 0.145) by the shared `BoneMeshRenderer`;
  their gaits from their body plans (a `gaits` section added to each: `walk`, then `walk_fast`).
- **See-through bristles and wings:** the spider's 69 setae combs and the beetle's 6 wing panels have see-through pixels
  on boxes 0.04 and 0.12 px thick. The shared drawer (`client/BoneMesh`) took every box as solid. Now a box under 0.25 px
  thin on some side is a card: it hides no other face and both its sides are drawn (as GeckoLib draws them), and
  `BoneMeshTexturesTest` allows see-through pixels on cards only.
- **Boxes** (Neon's suggestions): spider 0.65 by 0.35, cricket 0.32 by 0.20, shield bug 0.24 by 0.16, beetle 0.28 by 0.18;
  each its own size from its life file (spider: females 0.9 to 1.1, males 0.75 to 0.9, one spawn in seven a spiderling of
  0.55, 0.75 at 4 days, grown 4 days later; insects 0.9 to 1.1, all grown).
- **Step 1 has no spawning:** spawn eggs only, `MobCategory.MISC`, kept for good (as the warthog's first step). Step 3
  gives them their spawning groups by the spawning check list.
- **The beetle's flight** is its own legs (`animal/BeetleFlight`): a flight planned once as a line from where it takes off
  to where it lands, its height over the ground read along the line (up over trees and steps), flown at a steady speed with
  no gravity; a line that hits a block is planned again higher, up to 6 blocks, else it walks.
- **Loot:** the spider 0 to 1 string (its burrow's silk); the insects nothing.

## The game balancer's check

- **Reaches against sizes:** the insects' danger reaches (1.5 to 2.5 blocks) are 6 to 10 body lengths, about a real
  insect's; the spider's display at 3 blocks is 4 legspans. A player walking through the grass sees insects hunker, stink
  and take off round their feet without chasing them across the map.
- **Speeds:** walks 0.19 to 0.31 b/s (Neon's clips' paces), the slowest animals in the mod, so they are seen at their
  plants, not crossing the savanna; the beetle's 2.5 b/s flight carries it plant to plant.
- **Food that exists:** grass is everywhere (the cricket and the bug never lack food); flowers are rare on the savanna, so
  the beetle's sure food is the acacias' sap: one living big acacia in about every 30 by 30 blocks (the acacias' balance
  check) is within the beetle's 16-block look in most places; with none it keeps to cover (no starving yet).
- **The server:** step 1 adds only what eggs make; the counts and their cost are step 3's (each insect a plain mob with one
  box, no hit beads; their minds look about every 4 ticks).

## Steps

1. **The four in the game** (this step): `SmallCreature`, the four entities and their minds as above, the card rule in
   `BoneMesh` and its test, models and renderers (the shield bug's coat by its pick), registration, spawn eggs and their
   item models, life files, the spider's loot, `gaits` in the four body plans; game tests (`land`): each walks at its
   clip's pace and steps up and down a block on its move, the spider's display and bite, the cricket's hunker and squirt,
   the bug's stink, the beetle's flight off and its landing; frame films in the game.
   **As built (2026-12-03, `claude/tarantula-game`):** all of the above; `SmallCreature` (the shared body: block moves,
   gaits, life, the doing and its clip, the day clock, cover), `PreyInsect` (the insects' shared day, watch and alarm),
   `KingBaboonSpiderEntity`, `ArmoredGroundCricketEntity`, `PicassoShieldBugEntity`, `SunBeetleEntity` with its flight
   (`BeetleFlight`: planned once as a line up at about 45 degrees to 1.5 blocks over the highest ground or crown under
   it, level, and down onto its spot; a line that hits a block is tried a block higher, up to 6); the client's
   `SmallCreatureModel` and `SmallCreatureRenderer`; `SmallCreatureTests` (`land`, 10 tests). Changes from the plan, found
   while testing: (1) the shared body keeps its own carried speed while it walks (Minecraft wipes a speed under 0.003
   blocks a tick, and the insects' walks carry less: they walked at 0.45 of their pace; BUGS 558); (2) it goes into its
   goal's block and walks the last of the way itself (Minecraft's route stopped 1.5 blocks short of an insect's food;
   BUGS 558); (3) its goals run every tick (their counts are ticks; BUGS 558); (4) my picks added: a startled beetle flies
   straight away from what came near (30 degrees to either side) 8 to 12 blocks, nearer where there is no ground to
   land on, rather than to a random spot; an insect scared off a spot gives it up for a while as if it had eaten there
   (one of its last 5), so the beetle does not fly straight back to the flower a player stands by; cover never counts a
   sweet berry bush (its thorns hurt anything moving in it). Measured paces (tests): spider 0.301 and 0.556 blocks a
   second (clips 0.306, 0.569), cricket 0.216 and 0.412 (0.220, 0.420), shield bug 0.184 and 0.351 (0.188, 0.359), sun
   beetle 0.196 and 0.356 (0.199, 0.362).
2. **The spider's burrow and its hunt** (to design with care): a silk-lined burrow it digs (`dig_bulldoze`), in by day,
   at its mouth by night (`burrow_crouch`); an insect walking within its reach is taken with the grounded lunge
   (`bite_lunge`) and carried down; the spider eats about one insect a night. The shield bug's stink makes it let go now and
   then. The spider's home in step 1 becomes its burrow.
   **Planned in full 2026-12-03: `docs/plans/spider-hunt.md`** (rewritten the same day: it goes out at night and stalks
   all three insects, the cricket grazing, the shield bug and sun beetle asleep under their plants; the shield bug spat
   out; the spider up at 18:00; the digging left for later).
3. **In the world:** the insects spawning by themselves (the spawning check list: their group or groups, caps, the
   quiet-savanna gate, the world's own checks in a test), the spiders' burrows laid with new land.
   **Planned in full 2026-12-05: `docs/plans/spiders-in-the-world.md`** (the insects from the spawner in their own group,
   kept within 64 blocks of a player; the burrows laid with new land with a grown spider, kept for good; a check and soak).
4. **Later (not planned):** the spider wasp hunting the spider (on the master list), the mantis and the other hunters of
   the insects, males wandering to find a female.
