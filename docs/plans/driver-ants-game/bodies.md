# Driver ants, part 1: the bodies, as built

What stands in the game for `driver_ant_small`, `_medium`, `_soldier` and `_queen`, and what the next parts must know. The task is part 1 of `README.md`.

- **Models:** `python tools/driver_ant_models.py` writes every `geo/entity/driver_ant_*` and `textures/entity/driver_ant_*` from the chosen Blockbench files (`check` only checks). Never edit those files by hand. Brood and pale young are made too, but nothing uses them until the colony is in.
- **Sides:** the files' `leg_l1`, `antenna_l_1`, `mandible_l` lie on the ant's true right. Models and clips keep the files' names; the body plans swap them, so everything else in the game says left and means her left. Clip names (`turn_l`, `walk_lost_l1`) are true sides.
- **Sizes:** 1 block is 30 mm. Each ant rolls a length (`DriverAntEntity.Build`) and keeps it for life, saved as `BodyLength`. The builds overlap. The longest soldier is 11.6 mm because of the 8-pixel tunnels.
- **Speed:** give it in blocks a second (`DriverAnt.speedFor`). The pace goes with the square of the game's speed number, and a very low number does not move at all: the walker then calls the ant stuck. Small 0.65, medium 0.90, soldier 0.75, queen 0.35 (my picks).
- **Turning:** the shared walk snaps a body round to its new way at once. The driver ants' bodies come round at most so many degrees a tick (`quickestTurn`); only the drawing, not the route. The Matabele and termites still snap.
- **The queen's belly** has hit boxes of its own (`HitChain`), as her walking box covers only her front.
- **Hurt:** she runs off (`ScurryOffGoal`), told by `hurt()` itself: the game's hurt time is over before a struck ant lands and can think.
- **Dying:** the `death` clip lays her down. `tickDeath` never counts Minecraft's own `deathTime`, or the drawing would tip her over a second time.
- **Species file** `dorylus.json`: only the parts the reader demands, with the Matabele's numbers. No driver ant has a colony, so nothing reads them; the home's part replaces them.
- **For the fights later:** an ant with legs bitten off is slowed by the same speed number, so check she still moves (the square again). A bitten-off leg on the ground needs a `SpeciesBodies` entry, which the driver ants do not have.
- **Checks:** game tests `ANTCOLONIES_TESTS=driver_ants`; pictures `tools/film/driver_ants.film`; drawing cost `tools/film/perf/h_matabele100.film` against `i_driver100.film`.
- **Drawing cost** (23 December 2026, one launch on a computer in use): 100 mixed driver ants 8.0 ms a frame, 100 Matabele 11.4 ms, so 80 against 114 millionths of a second each.
