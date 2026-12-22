# Notes for Astra from review round 22 (2026-12-21)

Faults in code the termites and Matabele stand on. Each is in full in `docs/reviews/full/round-22-unseen.md` under its number.
Your `codex/termite-phase4` changes `FleeGoal`, `AbstractAntEntity`, `AwayLife`, `TermiteWorkerEntity` and `ModEvents`, so
the faults there are best mended in your work. In `FleeGoal` your line 82 (`firstContact ... colony.version() == 1`) mends the
overflow for version 1 colonies only: `now - Long.MIN_VALUE` still overflows for all others.

- **R22-1** (A) a torch left on the floor of a termite queen's room makes the colony count her as "not home", so nobody feeds her, she lays no more eggs, and she starves five game days later
- **R22-7** (B) a torch at the bottom of a termite nest's shaft stops all digging and makes the colony forget that its rooms are part of the nest
- **R22-8** (B) a termite worker never runs from the first danger it feels
- **R22-9** (B) the nurses round a termite queen still never clean themselves or each other (R3-12's repair does nothing)
- **R22-26** (C) one block the termites cannot dig, put into a gallery that leads to food, stops every new tunnel to food for as long as that food stands
- **R22-27** (C) with the daylight cycle switched off, each time the player walks away the colony gets a whole night's harvest at once
- **R22-28** (C) on a dedicated server stopped with a player at a nest, the workers that were out can all starve at once when somebody comes back much later
- **R22-29** (C) the check for runways and new tunnels still reads plants without asking whether their land is loaded
- **R22-30** (C) an ant or termite in wide water, more than 12 blocks from any bank, never moves again, and looks for a bank on every tick
- **R22-31** (C) a dirt path or farmland block with a drop on all sides is a trap: an ant on it never leaves, and none can climb up to it
- **R22-32** (C) an ant on top of leaves never walks again
- **R22-33** (C) an ant or termite the player named with a name tag, or put on a lead, vanishes into the colony's numbers, and the name, the tag and the lead are lost
- **R22-34** (C) a Matabele with a termite's jaws locked on its leg is whole again after the player walks away (R3-38 fixed by half)
- **R22-35** (C) the Matabele queen, "who never leaves her room", can be drawn out of it by the player she stings
- **R22-36** (C) one animal or armor stand beside a gallery stops all of a termite nest's digging

Also: every open finding of rounds 1 to 11 that lies in your redesign (108 of them) is marked "Astra's" in the tables of
`docs/reviews/full/round-22-readers/14-old-findings-1-to-5.md` and `15-old-findings-6-on.md`; the first has a short list of those a player sees.
Placing termite mounds in new land is the mod's largest slow moment left in the play logs (355 times, mostly 70 to 135 ms; reader 13).
