# The spotted hyena

Neon's model, two coats (sandy ochre, and about one in three pale ash), the dark cub's coat, 22 clips and voice
(`docs/handoff/spotted_hyena.md`). Fun first: every number here is a pick. Code: `SpottedHyenaEntity` (its body, clan, fears),
`SpottedHyenaGoals` (what it does). Tests: `hyena`.

## What it does

- **The clan.** The world sends one hyena and it brings its clan: 3 to 5 grown and up to 2 cubs. It has its own spawn
  group; a new clan comes only when one or none is left round a player. Home land: the deadwood flats, one line in
  `biome_modifier/spotted_hyena_spawns.json`. A grown female leads; the others keep within about 10 blocks of her, cubs 6.
- **Cubs** are drawn at 0.55 and grow up in 6 days (4 in the dark coat, 2 as a small grown one).
- **Night and day.** They lie from 5:30 to 18:00, in shade if there is any within 20 blocks. By night the leader patrols at
  a walk or a trot; between legs they nose about, sit, laugh, and drink once a night (water within 16 blocks).
- **Food.** A hungry one smells a carcass (a lions' buffalo, a cheetah's impala) 48 blocks off, 24 by day, and gets up for
  it. Each takes a place of its own round it. A meal is 10 bites and lasts it 18 of the day clock's hours (15 minutes). Bared bones are
  cracked and gone after twelve rounds. The land's own old bones within 12 blocks are gnawed now and then, never used up.
- **Lions.** Three or more grown ones within 12 blocks, and more of them than of grown lions, stand up to a lion within 16
  blocks: hackles up, growling, laughing. It is a bluff: a nip of half a heart only if a lion comes within a bite, at most
  once in 30 seconds each, never at a lion at half its health. After 25 seconds they let it be for a minute (and eat on if
  there is a carcass, else move off). Fewer, and cubs, run. When a lion attacks one of them all scatter, and for a minute
  they do not stand again.
- **Cheetahs.** Even a lone hyena walks up to a cheetah near the carcass it is after and bluffs at it for five seconds.
- **Players.** It backs off at 7 blocks (3 when you crouch; it stops minding one who keeps still for ten seconds); a clan at
  its meal lets you come to 3 and a half. It never attacks first. Hurt, three or more together snap back for eight seconds
  (2 hearts a bite on normal), then back off; fewer run.

## Not for now

Hunting live prey, births, a den, leaving a carcass of its own (Neon's `spotted_hyena_carcass` clip is in the assets, ready),
carrying bones off in its jaws (the model has the socket).

## To see it in the game

- `/time set 14000`, then `/summon antcolonies:spotted_hyena` four times: they keep together, patrol, nose about, laugh. A cub:
  `/summon antcolonies:spotted_hyena ~ ~ ~ {young:true}`.
- `/summon antcolonies:remains ~10 ~ ~ {kind:"impala"}` (or `"buffalo"`): they come, eat it, and crack the bones.
- `/summon antcolonies:lioness` near one hyena, then near four.
- `/time set 6000`: they lie down.
