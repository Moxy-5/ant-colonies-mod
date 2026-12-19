# Test flakes

Tests that fail now and then, mostly beside other tests, and pass when run alone. As far as is known the
game is right and the test is not; each is looked into when its part of the game is worked on. Kept apart
from the list of bugs (`docs/OPEN-BUGS.md`) on purpose. **This file is written by
`python tools/open_bugs.py`; never edit it by hand.** Each number is an entry in `docs/BUGS.md` tagged
`[flake]`, one per test: a new failure of a listed test is a line on its entry.

**2 flaky tests.**

- **R5-47** The new-land tests set a static fence and read the world's "last" things, the leak BUGS 363 traced a flake to *(code review; not started)*
- **R9-39** The mid-climb tests fail now and then because the monitor's own idle goals take it off the test's route (BUGS 255, 290, 292) *(code review; half fixed)*
