# The spotted hyena

Neon's model, two coats (sandy ochre, and about one in three pale ash), the dark cub's coat, 22 clips and voice
(`docs/handoff/spotted_hyena.md`). Fun first: every number here is a pick. Code: `SpottedHyenaEntity` (its body, clan, fears),
`SpottedHyenaGoals` (what it does), `SpottedHyenaTug` (the tug of war), `SpottedHyenaHunt` (the hunt), `SpottedHyenaSearch` (the way
out to prey). Tests: `hyena`.

## What it does

- **The clan.** The world sends one hyena and it brings its clan: 3 to 5 grown and up to 2 cubs. It has its own spawn
  group; a new clan comes only when one or none is left round a player. Home land: the deadwood flats, one line in
  `biome_modifier/spotted_hyena_spawns.json`. A grown female leads; the others keep within about 10 blocks of her, cubs 6.
- **Cubs** are drawn at 0.55 and grow up in 6 days (4 in the dark coat, 2 as a small grown one).
- **Night and day.** They lie from 5:30 to 18:00, in shade if there is any within 20 blocks. By night the leader patrols at
  a walk or a trot; between legs they nose about, sit, laugh, and drink once a night (water within 16 blocks).
- **Hunger** ([real-hunger.md](real-hunger.md)). A full stomach is empty after 60,000 ticks; ten bites fill it from just hungry to
  full, and one that has begun a meal eats till it can take no more. A new clan comes somewhere between peckish and full, all about
  the same; one from an egg is hungry. The clan is as hungry as a third of its grown ones is. It never touches how they idle: it
  only says when they stop.
  - *Full:* its night of idling; prey and carcasses are let be.
  - *Peckish:* goes to a carcass it smells, and by night the clan hunts an impala in sight.
  - *Hungry:* the same by day too, and with nothing in sight the clan goes out (below).
  - *Starving:* hunts with whoever is there, and at a carcass two stand up to lions, as many as they are (else three, and more than
    the lions). Still a bluff.
- **Going out.** The leader, hungry herself or not, lopes to the nearest impala within 400 blocks and the rest get up and keep on her
  heels, the cubs a little behind; one 14 blocks behind and she walks till it is there. 24 blocks from the prey they gather, and
  the hunt begins as soon as they see it. A carcass smelt, a lion or a fright on the way ends it. A herd with no way to it is left
  out for two minutes. While out, hunting or eating they are not removed for being far from a player.
- **Food.** It smells a carcass (a lions' buffalo, a cheetah's impala) 48 blocks off, 24 by day unless it is hungry, and gets up for
  it. Each takes a place of its own round it. Bared bones are cracked (three rounds are a bite) and gone after twelve rounds. The
  land's own old bones within 12 blocks are gnawed now and then, never used up.
- **The tug of war** (`feed_tug`, [hyena-hunting-clips.md](hyena-hunting-clips.md)). When one cracks the loose leg bone off a
  body, the last of its three bones and so once a body, and another grown one of nearly its size (within 12%) eats there too, it takes the
  leg in its jaws, the two trot to the nearest flat open ring beside the body (4 blocks round, up to about 6 blocks farther
  than it must be) and play the scene. The bigger one, or the older, always wins and eats it (three bites of a meal). The leg is drawn on the
  scene's own clock. No partner, no room, a lion within 20 blocks or a player on the only spot: the bone is crunched. A
  hurt, a fright or a rival ends it for both at once, the leg in splinters.
- **The hunt.** Three or more grown ones together, no carcass they could have within 48 blocks: they lope to the nearest grown impala
  within 40 (any but a player's own, one in water or one already caught), and run from 18. A hungry clan of two, or one alone,
  hunts too, but wears its prey down less (6 hundredths of its gallop for each one short of three).
  An impala is faster but tires over the first ten seconds, down to 58 to 74 hundredths of its gallop, each its own share, so
  some are caught and many are not; after 40 seconds they give up. The one nearest to its right hind leg runs up level with it
  and bites on the run (`run_bite`, made for just that place); a bite takes two and a half hearts, about three bring it down,
  and the body is their meal. Prey that stands is bitten standing. The clan's next hunt: 3 minutes later at the soonest, hit or miss. The clip starts when the sprint comes round to its first frame, so its hind paws keep their stride; the
  prey's own stride is not matched.
- **Lions.** Three or more grown ones within 12 blocks, and more of them than of grown lions, stand up to a lion within 16
  blocks: hackles up, growling, laughing. It is a bluff: a nip of half a heart only if a lion comes within a bite, at most
  once in 30 seconds each, never at a lion at half its health. After 25 seconds they let it be for a minute (and eat on if
  there is a carcass, else move off). Fewer, and cubs, run. When a lion attacks one of them all scatter, and for a minute
  they do not stand again.
- **Cheetahs.** Even a lone hyena walks up to a cheetah near the carcass it is after and bluffs at it for five seconds.
- **Players.** It backs off at 7 blocks (3 when you crouch; it stops minding one who keeps still for ten seconds); a clan at
  its meal, on a hunt or in a tug of war lets you come to 3 and a half. It never attacks first. Hurt, three or more together snap back for eight seconds
  (2 hearts a bite on normal), then back off; fewer run.

## Not for now

Hunting other prey (the pack and the gemsbok has its own film, not approved yet), births, a den, leaving a carcass of its own (Neon's `spotted_hyena_carcass` clip is in the assets, ready),
carrying other bones off in its jaws (the model has the socket; only the tug's leg uses it).

## To see it in the game

- `/time set 14000`, then `/summon antcolonies:spotted_hyena` four times: they keep together, patrol, nose about, laugh. A cub:
  `/summon antcolonies:spotted_hyena ~ ~ ~ {young:true}`.
- `/summon antcolonies:remains ~10 ~ ~ {kind:"impala"}` (or `"buffalo"`): they come, eat it, and crack the bones.
- **The tug of war:** by night (`/time set 14000`) on flat open ground, `/summon antcolonies:remains ~12 ~ ~ {kind:"impala",bites:0,eaten:50331648}` (bare
  bones, the leg the next to come off), then two or three times `/summon antcolonies:spotted_hyena ~14 ~ ~`. Keep about 10 blocks off.
- **The hunt:** by night on open ground, `/summon antcolonies:impala ~30 ~ ~` eight times, then four times
  `/summon antcolonies:spotted_hyena`, and step back 10 blocks or more. They look for prey every three seconds.
- **Going out:** at any hour, `/summon antcolonies:impala` a few times, go 100 blocks off over open ground, then four times
  `/summon antcolonies:spotted_hyena`: within ten seconds they set out for them together.
- `/summon antcolonies:lioness` near one hyena, then near four.
- `/time set 6000`: they lie down.
- **Its idle moments**, and the cubs': `docs/plans/idle-moments.md`, "To see one at will".
