# 4 of 10: On guard

Made 22 December 2026 with the soldier. `tools/driver_ants_guard.py`; film: `Blockbench/Driver-ant-films/films/guard.mp4`. The user has not seen it in motion yet.

**What happens (12 seconds).** She stands at the trail's edge, head low, each feeler looking about for itself. Both feelers stop dead; half a second of nothing.
Her front feet step apart, she dips a little, the body tips up from the waist, the heavy head comes a beat later, the jaws open last. She holds on four feet: her back
end breathes, one middle foot takes its weight again. A small worker runs into her back leg, is put off for a moment, and goes round to the front.
Then she comes down: jaws first, body, head last with a small sink, front feet home.

**The little thing.** The guard's body, head and jaws do not move at all (measured: 0.00 degrees). Only her left feeler comes down, waits, and touches the
little one's forehead twice as she stretches up to it. The little one is off already; the feeler hangs there a moment, then goes back up, lower and further out than before.

**My picks.** The little one stretches up on four feet: in the hold the feeler ends well above a small worker's head, so they have to meet halfway. The hold
is a few degrees flatter than the key pose the user saw, for the same reason. The nearer front leg hangs down, so it shows. The trail behind is calm during the touch.

**In the game.** She rears up when she senses something that is not family near her post (a strange animal or a player close by, or a sister's alarm), stays up while it is
there, and comes down a few seconds after it has gone. The asking plays only when a colony ant really bumps into or passes close by a guard who is up. Never a random roll.

**Pieces to use again.** Standing loop (3.6 s, closes exactly) · rear up (1.4 s) · hold, breathing (loops at 1.8 s) · one foot takes its weight · ask with one feeler
(on top of the hold, nothing else moves) · come down (1.9 s) · for the small worker: bump, and stretch up to be touched. `Guard.reach` finds the feeler's angles for any spot,
once per moment and eased between, so it cannot snap. `Timed` starts the shared walk at another point of the stride, so she stops with her feet under her.

**Measured.** `check` (parts can run side by side: `check:0:4 check:4:8 check:8:12`): planted feet slide at most 0.034 a frame, three feet always down, the tip of the feeler 0.08 and 0.24 from
the middle of the spot it touches, nobody stands on anybody.

**Unsure.**
- The little one turns harder than the walk's rule for a moment (43 degrees a stride instead of 22, as she comes round to the front), and her thin legs brush the guard's by up to 0.15.
- The feeler tip sinks about its own thickness into the little one's forehead. The shared walk's tapping feelers dip 0.06 under the ground; not touched here.
- From a standing player's height the rearing up shows; the feeler does not. That is for a player who crouches.
- In the game the bumping ant has to be led to the right spot in front of the guard, or the asking feeler finds only air.
