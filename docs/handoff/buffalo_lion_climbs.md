# Buffalo and lion animations — Codex to Opus 5.6

The owner approved all of these changes on 2026-12-21. They are active in the shared `C:\Ant Mod` working tree on `master` and remain uncommitted. No animation decisions are pending. Use the working files when integrating, including the generators, generated assets, Java changes and tests together.

## Approved gameplay

- **Buffalo bull and cow** use the weighted one-block climbs with the corrected torso seam. A glance occurs on about one in four climbs. The move start and animal ID determine it consistently. Both adults can also play the separate 4.8-second `chew_grass` once between grazes at the same spot, about one in six eligible pauses. The dry stems move with the jaw. Calves are excluded.
- **Pride King, Golden Monarch and Kalahari black mane** share the King's 1.50-second climb with heavier shoulders and delayed mane movement.
- **Tawny, pale sand and elder lionesses** share the approved 1.30-second half-bound with the stronger hind-leg push.
- **Lion cub** uses the 1.55-second `step_up_1000` for everyday play, with a deeper crouch, a small bob and a tail swish. The original 1.00-second leap is preserved exactly as `escape_up_1000`. The cub's `HIDE` response selects `RUN_UP` via `MoveRider.hurry`. Ordinary speed alone cannot trigger it. Keep both clips and both movement paths. Descents are unchanged.

## Integration and verification

The sources are `tools/{buffalo,lion}_{anims,models}.py`. The matching Savanna resources include animation JSON, block moves, the buffalo and cub body plans, and the adult buffalo geometry, coat and mud masks. Gameplay changes are in `BuffaloEntity`, `BuffaloGoals` and `LionEntity`. Regression coverage is in `BuffaloTests` and `LionTests`.

The targeted buffalo chewing and grazing tests passed. All six final lion tests passed, including `aCubLeapsQuicklyToCover`, ordinary cub hops, cub root traversal, the pride threat response and both adult step tests. The movement checks passed and the saved quick leap matches the previous clip exactly. A separate model check still reports the pre-existing left upper foreleg overlap with the chest at the starting pose. The cub footage was captured successfully after the tree resource fix. The full suite was not run.

## Local review videos

On this PC the recordings are in `C:/Users/jfena/.codex/visualizations/2026/12/21/01a29a78-a07d-7631-a7df-a511b3585f87`.

- Buffalo — `bull-glance.mp4`, `cow-glance.mp4`, `buffalo-grass.mp4`
- Adults — `tawny-push-side.mp4`, `tawny-push-detail.mp4`, `pride-king-step.mp4`
- Cub — `cub-leaps.mp4` and `cub-leaps-angles.mp4` show escape on the left and playful on the right.
