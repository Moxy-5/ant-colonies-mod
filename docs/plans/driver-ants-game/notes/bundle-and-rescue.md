# Bundle in the jaws, the rescue, "Still With Me?" (branch claude/bundle-rescue-399d6c)

For whoever joins this with other work:

- **Clips.** Made only by `python tools/matabele_anims.py rescue [clip ...]` (about 45 s; leaves every other clip alone). Without
  `rescue` that script remakes everything and rewrites the geo files. Clips: `carried` (changed), new `carry_hurt`, `hurt_down`,
  `hurt_ask`, `laid_answer_l`, `laid_answer_r`, `laid_up`, for the major and the minor. A new Matabele model (Astra's) needs the
  same seven names; `carried` must carry the note `held <up> <back>`: the point of her the jaws hold, in her model's units.
- **Shared numbers** (shares of a body's length): `RescueGoal` HEAD_AHEAD, ASK_AHEAD, ROUND, BACK and
  `AbstractAntEntity.heldAhead`, the same in `tools/rescue_look.py` and (ASK_AHEAD, HEAD_AHEAD) in `tools/matabele_anims.py`.
  Another model's proportions: change all three places, then `python tools/rescue_look.py x check`.
- **Files that may meet other branches:** `AbstractAntEntity` (activities 7 to 14, `tickLaid`, `isImmobile`, `holdsStill`),
  `AntNavigator.noteInCrowd` (now public), `AntRenderer.draw` and `applyRotations`, `Placement.DrawsRider.draws`,
  the `checks` line of `body_plans/matabele_major.json` and `_minor.json` (`feet_up_ok`; legs-in adds a line elsewhere in them).
- **Seen, not touched:** `FightGoal` lets an ant that carries a hurt nestmate fight with it still in its jaws (it was so before).
