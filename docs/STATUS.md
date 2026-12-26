# Status

One screen. Rewrite in place; it never grows. Rounded up from the code on 23 December 2026. Older status:
`docs/archive/STATUS-before-2026-12-19.md`.

## Two games to play

- **The normal game**, `C:\Ant Mod`, on `master`: everything except the driver ants.
- **The driver ants' copy**, `.claude\worktrees\driver-ants-play`, branch `driver-ants-play`: the driver ant nest, with older
  elephants. Not in `master`; ask the user before merging it.

The play folder's logs show no start after 19 December, and more than 400 commits came in since. "Approved" below means a
film was approved, not that the user played it. **Playing comes before new features.**

## In the normal game, waiting for the user's play

- **Elephants** (`docs/plans/african-elephant.md`): herds, day routine, charges, trunk and water, fruit from the hand, fruit
  picking, the sniff with the jump and the head pat, doum nuts, the calf's scenes, the mud bath. Not yet: own hurt and death
  sounds; the speed with a whole herd was never measured. Tests: `elephant`.
- **Hunts** (`docs/plans/hunt-clips-in-game.md`, with how to summon each): lioness and impala, the hyenas' tug of war and
  night hunt, the cheetah's meal, panting and lookout. Since 23 December hunters get hungry and go out to find prey
  (`docs/plans/real-hunger.md`), so hunts are met in the wild; the counts are in `docs/soaks/`. The lioness
  steals round the herd first, so the big impala scene is how most of her hunts on impala end. Her family watches, and now
  and then a cub copies her under a lioness's paw (`lioness-hunts.md`).
- **Idle moments** (`docs/plans/idle-moments.md`, with how to summon each): sixteen small things hyenas, their cubs and gemsbok do by
  chance while calm, and the hyena's mended model, whose back and mane bend. Lions at rest lick a paw, shoo flies, yawn and roll over
  every 30 to 70 s, and the cubs' three games are made anew.
- **Run-ups** (`RunUp`, `StrideFade`): the buffalo, lions, cheetah, hyena, impala, warthog, honey badger, elephant, gemsbok and
  hippo build up to a run and slow out of it, their legs never stopping. Chase one on foot, or hit a buffalo, and watch.
  Every four-legged animal now walks with its feet in the real order (`python tools/real_strides.py --order`).
- **Cheetah, hyena, vulture, gemsbok** (one plan each), **prey bodies** (`prey-carcasses.md`), **a land for each animal**
  (`animal-lands.md`; next is step 4, the steppe river's animals). Lands and herds show in a new world.
- **Speed work** (`savanna-loading-3.md`) and **look-back fixes, round 1** (`docs/reviews/look-back-2026-12-21.md`). Round 2
  starts after the play.

## Driver ants, in their own copy

- Works after a command (`/antcolonies driver show 0 5`, then `/antcolonies driver hurry`): digging, soil heap, queen,
  curtain, brood, growth to 150 (80 real ants), a trail at dusk.
- Missing: colonies that appear by themselves, and any real hunt. The food carried home is made from nothing.
- The user, 23 December: the animations got too creative and not logical, but are good inspiration. Ask which moments.
  Proposed rule: a game clip is short, caused by touch or smell, and right when 100 ants do it at once; stories stay films.
- Proposed order: the user plays it; one real cricket hunt with every part carried home; colonies by themselves; the other bugs.
- In work on `claude/swipe-real-bits-8f1cf0`: scooping up the loose soil, and calling for help.
- Films only: five bug fights, the march, the queen's squeeze.
- Before merging: run the termite and Matabele tests too, since shared legs, bodies and path finding changed.

## Films waiting for the user's verdict

Lioness and warthog; lioness and gemsbok (needs lions on the flats); python and hare; cheetah and hare; the hyena pack on the
gemsbok. No game code until approved. `claude/lioness-hunts-081210` holds all of `claude/gemsbok-moves-7acd28`. In the making:
the elephant family scenes (`claude/elephant-family-867d4c`). Black rhino: drawings A, B or C, not picked.

## Termites 2.0 (Astra's)

- Not in the normal game. A trial join passed; the steps are on `claude/join-rehearsal-874254`. Never merge Astra's branch
  plainly: it shares no history with `master`. Five questions wait for Astra, two for the user.
- **The mound drying timer** is parked on `claude/mound-drying-timer`, taken out of the normal game on 23 December. Next:
  Astra reads its report, then the user says yes or no to the 30-day test runs.
- The bug search is done (`docs/reviews/termites-2-bugs-part-1.md`, `-part-2.md`). Fix bugs only; ideas go to the user.

## Bugs first in line

- R22-1: a torch or block on the floor of the termite queen's room starves the colony. R22-10: big animals hit through walls. All round 22 findings: `docs/reviews/full/round-22-unseen.md`.
- 306, the raids: waits for the user to watch one. Open calls: `docs/OPEN-BUGS.md`, "Waiting for your call".

## Later

The drylands' last checks (red thornveld, rocky steppe, dead forest); the honey badger's climb; more young for the python.

## Branches kept beside `master`

- Finished, not merged: `claude/bundle-rescue-399d6c` (Matabele rescue; watch it first), `claude/legs-in-02c7c5`.
- Films and tools found nowhere else: `claude/fight-*`, `claude/ants-*`, `claude/driver-ants-march-c3658a`,
  `driver-ants-queen-squeeze`, `driver-ants-swipe`, `claude/driver-ants-carpet-e812ae`, `claude/python-hare-64a1a8`,
  `claude/cheetah-hare-4bf6f8`, `claude/hare-more-clips-2e904c`, `claude/badger-raid-tools`, `claude/termite-first-look`.
- Unproven or parked: `claude/night-land`, `claude/ground-under-crowns` (BUGS 639), `claude/highland-small-plants`,
  `claude/park-*` (ask Astra), `claude/neon-spider-kit`. Do not merge `claude/fix-freezes-6883be`: `master` has it another way.
