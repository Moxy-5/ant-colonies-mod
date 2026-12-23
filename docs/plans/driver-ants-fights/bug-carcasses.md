# Carcass models for the bugs driver ants cut up

The user offered to make one for each bug, as for the big prey (23 December 2026). This is what such a model needs. Proposal by Claude; nothing of it is built in the game.

## What is different from the big prey

`docs/handoff/prey_carcasses.md`: a big animal is **eaten where it lies**. A bitten piece is hidden, the eater has one of four common morsels in its mouth, and bones stay behind.
A bug is **taken apart and carried off**. So:

1. **Every piece is seen by itself**, in an ant's jaws, from all sides. It needs a closed end where it was cut: pale flesh, no blood, no hole to look into.
2. **No common morsels.** What she carries is the piece itself.
3. **No bones stage.** When the last piece is gone, nothing is left.
4. **The body has to look right with any piece missing**, in any order that makes sense: under a wing cover or a shield there is a body, not a gap.

## One model for each bug

- `remains_<bug>.geo.json` with its texture, in the pose in which it lies dead, lowest point on the ground. With all pieces on, it is the living bug: same boxes, same colours.
- The living model's bone names stay. Each piece is one bone `piece_<name>` with everything of that piece under it. The game draws the body by hiding the pieces that are gone, and a carried piece by hiding all the others: one model does both.
- The list beside it, `carcasses/remains_<bug>.json`, as for the big prey (`id`, `bit`, `bones`, `requires`), and for each piece two things more: `grip`, the point where the jaws close, and `carriers`: `small`, `medium` or `team`.

| Bug | Pieces |
|---|---|
| Armored ground cricket, 10 | shield, head, chest, belly, 2 big hind legs, 4 small legs |
| Field cricket, 9 (male and female) | head, chest, belly, 2 big hind legs, 4 small legs |
| Savanna locust, 13 | head, chest, belly, 2 green wing covers, 2 yellow wings, 2 big hind legs, 4 small legs |
| King baboon spider, 12 (pick) | 8 legs, 2 feelers (pedipalps), front body with the fangs, belly |
| Rhinoceros beetle | none: the ants give up and it walks away whole |

Order (`requires`): the shield or the wing covers before the chest; legs and head before chest and belly.

## Which first

The armored cricket: it has the hardest piece, the shield, which must look right on the body, lying alone, and worn by an ant. If that one works in the game, the others follow its form.
The films cut their pieces out of the living models by program (`_armored.py`, `_cricket.py`, `_locust.py`): good to look at for the cuts and for the pale flesh.
