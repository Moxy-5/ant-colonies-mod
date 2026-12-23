# Status

One screen. Rewrite in place; it never grows. The old long status is `docs/archive/STATUS-before-2026-12-19.md` and the
"Current status" part of `docs/archive/CLAUDE-before-2026-12-19.md`.

## In work

- **The hunting animations** (`docs/plans/hunt-animations.md`, made by `docs/ANIMATION-GUIDE.md`). In the game since 22 December, for
  the user to play (`docs/plans/hunt-clips-in-game.md`): the lioness ambushes impala, the hyenas' tug of war and their night hunt with
  the running bite, the cheetah's meal, panting and lookout, impala on the deadwood flats (new land only). Being made on their own
  branches: lioness and warthog, python and hare, cheetah and hare. Waits for the user: the hyena pack on the gemsbok (its film).
- **The gemsbok** (`docs/plans/gemsbok.md`) lives a herd's life: a day routine (grazing, a drink, the midday rest in
  shade, the night asleep with a watch), danger (alarm, flight, a fight when hurt or cornered or for a calf) and calves
  (born at midday, hidden, growing up). Not yet: anything hunting it, bulls sparring. Tests: `gemsbok`.
- **The cheetah** (`docs/plans/cheetah.md`) hunts the impala of the gold plains: the stalk, the sprint, the catch, the
  carcass, the rest. Not yet: cubs, an eating clip. Tests: `cheetah`.
- **The spotted hyena** (`docs/plans/spotted-hyena.md`) lives on the deadwood flats in clans, up by night, eating
  carcasses bones and all. Not yet: hunting, births, a den. Tests: `hyena`.
- **The vulture** (`docs/plans/vulture.md`) circles over the deadwood flats in flocks and comes down to carcasses: the
  gemsbok that die there (a big herd loses one about every other morning). Not yet: nests, young. Tests: `vulture`.
- **The African elephant** (`docs/plans/african-elephant.md`) lives in herds and as lone bulls in the two woodlands: its
  day, warnings and charges, calves, a carcass, a small tree pushed over now and then, its own sounds. Not yet: hurt and
  death sounds. Tests: `elephant`.
- **The prey's bodies** (`docs/plans/prey-carcasses.md`): a dead buffalo, impala, warthog or gemsbok lies whole, then is
  eaten piece by piece to the bones (Neon's models). Next: lions hunting more than buffalo, once the two lion branches are
  merged; the bite shown in the eater's mouth.
- **Which animal lives in which land** (`docs/plans/animal-lands.md`): steps 1 to 3 are in, so each land has its own cast.
  Next is step 4, the gaps (the steppe river's animals first). Tests: `lands`.
- **Code review rounds 20 and 21 (2026-12-21): done, on `master`.** 161 bugs found, 154 fixed, 6 half fixed, 1 open; 39
  bugs from older rounds fixed with them (`docs/reviews/full/`).
- **Termites 2.0** (Astra's; Claude has Phase 9): the full review `docs/plans/termites-2-review.md` and the plan
  `docs/plans/termites-2-phase-9.md`; its step 2 is done (the measuring tool, the trapped workers found, a first look at
  the new models on `claude/termite-first-look`). The user's rule: fix bugs, never change an idea or a behaviour; those go
  to the user. The bug search is done:
  43 bugs and 11 choices, `docs/reviews/termites-2-bugs-part-1.md` and `-part-2.md`, nothing mended. Next: Astra's
  double check (`docs/reviews/termites-2-bugs-for-astra.md`), then the user's yes for step 3, joining the games.
- **Code review round 22 (2026-12-21): read, not fixed yet.** 43 findings, `docs/reviews/full/round-22-unseen.md`; three wait for the
  user's call. Next: the fixes, on a branch of their own once the lion session has merged. Notes for Astra:
  `docs/reviews/round-22-notes-for-astra.md`.

## Next

- **Driver ants**: colony life as films first (`docs/plans/driver-ants-animations.md`), four batches of three scenes; next is the stage and
  batch 1, On the road. The game side (`docs/plans/driver-ants.md`) waits. They touch nothing of the Matabele or the termites until both
  revisions are merged.
- The drylands' last steps: the red thornveld's check (step 6), the rocky steppe's check (step 8), the dead forest's
  check (step 3).
- The honey badger's climb in the game (step B of `docs/plans/honey-badger-climb-game.md`).
- More young for the rock python to eat, with their eating clips: the scrub hare first, then the impala fawn (the user, with
  Neon; `docs/plans/python-hunt.md`).

## Waiting for the user

- The speed work of 2026-12-22 (`docs/plans/savanna-loading-3.md`) is in; the user's first play with it.
- The look back at the old bug fixes (`docs/reviews/look-back-2026-12-21.md`): round 1 (groups 1 to 4) is on `master`,
  waiting for the user's play. Round 2 (group 5, and prey in a crocodile's jaws set into a steep bank) is not started; three calls.
- Films: none are shot until the user asks. Many scenes are written and unfilmed.
- The raids: still the one grade A bug (`docs/BUGS.md` 306), waiting for the user's own watch; Astra's Termites 2.0
  redesigns them.
- Open calls on code review findings: listed in `docs/OPEN-BUGS.md`, "Waiting for your call".

## Branches kept beside `master`

- `claude/night-land`: its last commit only, chunks unloaded a few a tick; not proven to help.
- `claude/ground-under-crowns`: the fix for BUGS 639 (a moth cannot reach a far tree hole) and the moth under leaves by
  day; never merged, needs a check against today's code.
- `claude/hare-more-clips-2e904c`: eight more scrub hare clips the game does not play yet.
- `claude/badger-raid-tools`: the honey badger's hive raid tools, saved unchecked from an old copy.
- `claude/highland-small-plants`: the highland's small plants, looks turned down; the user rebuilds them later.
- `claude/park-termite-worker-model`, `claude/park-drylands-grass-v2`: probably Astra's; ask Astra.
- `claude/neon-spider-kit`: a hand-over branch for Neon; drop once Neon's branch is seen to hold it.

## Branch

`C:\Ant Mod` is on `master`, which holds everything. New work: a short-lived branch, merged back into `master` when it
is done, then deleted.
