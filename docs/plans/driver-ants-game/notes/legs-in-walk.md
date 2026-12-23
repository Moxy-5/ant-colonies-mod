# Legs-in walk: hand-over (branch claude/legs-in-02c7c5, not merged)
- Switched on by one line in a model's body plan: `"legs_in": {"least": 0.48, "beside": 0.98, "spread": 0.8}`. Any new model
  (Astra's Matabele too) must keep that line, and have six legs of three bones under the usual role names. No other change needed.
- Termites have no such line (Astra's lane), so they do not draw their legs in.
- Drawing only (client): LegsIn, LegStance, LegBend, SideRoom; one call in InsectModel. AntRenderer untouched.
- The room is read from real block shapes (SideRoom.gather). Half-tunnel cubes work by themselves if their collision shape is the real hole.
- The route planner sees no way through half a stair: ants go through the show passage only because the command leads them. Piece 3 needs that.
- Steering an ant onto an exact point makes it circle; lead it along a line and aim ahead (NarrowPassage.onTick).
- The body box of the 18 mm ant is 4.08 px wide: two of them do not fit side by side in 8 px (their boxes may overlap, ants do not push).
