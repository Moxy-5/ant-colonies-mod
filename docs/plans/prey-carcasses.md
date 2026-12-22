# The prey's bodies: Neon's peelable carcasses in the game

Neon's card: `docs/handoff/prey_carcasses.md` (11 bodies of buffalo, impala, warthog and gemsbok, each in 23 pieces, and a
bare skeleton of each). The user, 2026-12-22: lions' prey should turn into them after the death clip, smoothly.
Code: `animal/RemainsEntity` (the body, `eaten`, `peel`), `animal/CarcassPieces` (Neon's piece lists),
`client/RemainsRenderer`, `client/LyingBody`. Every number is Claude's pick.

## Step 1, built (2026-12-22)

- **No swap at the death.** Neon's meaty body has a wound already open and the buffalo's hide another pattern, so changing to
  it as the death clip ends would pop. The body lies on as the animal that died, in its own coat and mud, in its death's
  last frame. The first bite changes it to Neon's body, under the eater's mouth and in the bite's puff of meat.
- **Bite by bite.** The bites a body holds are as before (buffalo 38, gemsbok 28, impala 16 at full size; warthog 18). As
  great a share of its pieces is gone as of its bites, each the nearest to the mouth of those with nothing left over them.
  Its meat gone it is the bare skeleton; a hyena cracks off a rib, the other, the leg bone, then all of it.
- **Untouched** it lies whole till a quarter of its meat has rotted, then opens by itself.
- **On the ground.** One death clip serves models of several sizes, so the dead sank: a boar 3 px of its model, a piglet 5,
  a fawn 3, a gemsbok calf 2. Each is now lifted by its own share as it falls. Measured from above and both sides, the
  dying animal's last frame against Neon's body: outlines 93 to 100% the same, the middle surface within 0.2 px.
- **Who leaves one.** The warthog now does too, and the impala whoever kills it (before: only a cheetah's). Not one in deep
  water, down its burrow, or held in a crocodile's jaws or a python's coils.
- **Mended in Neon's files on the way in:** the six impala models had `visible_bounds_offset` as a number (GeckoLib cannot
  read it: the mod would not load); the six gemsbok models had faces of the living gemsbok not turned for the game, some in
  boxes with cut sides that are. Exported again, they need both again (`ModelFilesTest` says so).

## Next

1. **Lions hunting more than buffalo.** Today they hunt only buffalo (`LionHunt`), so only a buffalo's body is ever a lion's
   kill. Impala, warthog and gemsbok each need: the pick of prey, a catch that fits their size, feeding spots on their
   bodies (`tools/spots.py`; the lions lie with their jaws on measured spots), and numbers the herds can bear beside the
   cheetah. After `claude/fix-lions-ac3590` and `claude/lion-hunts` are merged: both rework `LionHunt`.
2. **The bite in the mouth:** Neon's four morsels (`carcass_chunk_*`, in the game's files already) drawn at the eater's
   `carry` bone from the bite to the gulp.

## For Neon

- The buffalo's and the calf's meaty hide is painted in dark diagonal stripes, the living one is plain brown: at the first
  bite the whole hide changes. Paint it from the living coat, as the other three are.
- `tools/prey_carcasses.js`: the two mends above belong in the exporter.
