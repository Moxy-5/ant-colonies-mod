# The cube block (piece 3): hand-over
Branch `claude/cube-block-b1ca90`, pushed, not merged. It holds the first three commits of `claude/fit-rules-3ab1eb` as cherry-picks (CubeMask, CubeRules, CubeShape, Opening, Passages, unchanged). Any later fit-rules commit is not in it.
Everything is in `docs/plans/half-tunnels.md`, section "The cube block": the doors, the rules, what is known and left, the measured cost, what piece 7 must handle.
- Digging: `CubeDig.dig`. Ground for the cube rules: `CutSoils.ground(level)`. Is a job finished: `CubeJob.done` (ask it, do not rely on the news alone).
- Piece 5: the chunk hook calls `GroundVersions.mark` (its class comment says where). Until then a block a PLAYER places or breaks does not move the version.
- Piece 5: Minecraft's own "is this box free" costs 1.4 microseconds in a cut tunnel against 0.26 in a whole-block one. Measure with real walkers.
- Bench and raw numbers: C:/Users/jfena/AppData/Local/Temp/claude/s/817944223119/scratchpad/lag/ (temporary folder).
