# The driver ant parts joined in the game

Branch `driver-ants-joined`: the bodies, the clips, the small tunnels and the papers of the home, on one branch from `master`.
Not here: the home, a colony, digging, the living curtain.

## Try it

| Command | What to see |
|---|---|
| `/summon antcolonies:driver_ant_small` (`_medium`, `_soldier`, `_queen`) | they stroll; a feeler gets cleaned now and then; hit one: she shrinks from the blow, then runs |
| `/antcolonies cubes bank` | the nearest small ant goes through the test tunnel and back. The queen is never picked: she does not fit |
| `/antcolonies cubes busy 24` | up to 60 small ants near you, from both ends at once. Summon them first |

## What she plays, and why

| Clip | Reason |
|---|---|
| walks, stand, turns, legs lost, death | as before: her pace, her legs, dying |
| `groom_antenna_l`, `_r`, `_both` | soil gathers on her feelers with every block walked, three times as fast in a tunnel: after 14 blocks she cleans one (left and right in turn), after 28 both. Only on a floor, never in a tunnel. Water washes it off |
| `look` | she lost her way, fell more than 0.4 blocks, or has just come out of a tunnel |
| `flinch_l`, `flinch_r` | a blow, by the side it came from; then she runs |
| `greet_pass` (head and feelers only) | another driver ant comes toward her close by: in the open neither stops; in a tunnel with nobody else near they stop for 10 ticks |

No random rolls. The numbers are Claude's picks.

Not played yet: `greet` and `greet_last` (the long standing greeting), `limp`, and everything for digging, loads, guarding, biting and
brood; they need a colony. Without one, every driver ant counts as a sister.

## How two pass in a small tunnel (`TunnelWalk`, `TunnelCrowd`)

- Each keeps to its own right, as far as the wall and its own width allow, and goes back to the middle afterwards. In a doorway and where
  the soil is close it keeps to the middle.
- One that goes the same way in front: she keeps to its pace. One that rests: past it on the left, when nobody comes.
- `TunnelCrowd` is the list of who is in a tunnel in this world, read one tick late, so all see the same thing.
- **No wait can last for ever:** one held up for 60 ticks goes on for 40, whoever is in the way. In the test it is hardly ever needed.
- It is shared code and knows no species: Matabele ants in a cube tunnel pass each other too, without the greeting
  (`greetInPassing` in `AbstractAntEntity`).

## Feet in small tunnels

The line runs through the middle of the tunnel. How far the soil lies under it is now measured along the whole line, and the body stands
on that, with a limit on how steeply it may rise before a step. So there is no gap of two pixels under her on slopes any more.

## Known, and left as it is

- **At a tunnel's door two that go opposite ways share the middle** for a quarter of a block, and can go through each other there.
- **On the outside of a wall, up to a high door,** two that climb close behind each other still overlap till they are in. There the usual
  legs carry them, and those keep no distance on a wall. Inside, the one behind keeps clear, also over a shaft's edge (filmed).
- **In a shaft with many ants legs cross,** and a small one may run between a big one and the wall. It reads as a tangle.
- **From floor to wall and back** the body tips over in one curve, so for up to a second some feet reach into nothing. Over a step's
  upper edge the jaws may dip into the soil. Both come from the line being cut round at corners; feet that find the soil themselves
  would be a piece of work of its own.
- The film: `Blockbench/Driver-ant-films/films/joined_in_game.mp4`, from `tools/film/driver_ants_joined.film` and `driver_ant_acts.film`.
