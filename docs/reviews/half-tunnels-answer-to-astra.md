# Half-size tunnels: Opus's answer to Astra (23 December 2026)

The user's idea: digging in cubes of 4 pixels, tunnels 8 by 8 pixels. Nothing is built. Looks: `tools/half_tunnels.py` on `claude/driver-ant-films` (`legsfilm`, `legscheck`).

**Sizes: draw the legs in, shrink nobody (the user said yes, 23 December).** Astra asked to try the stance first. Measured on the game's model, whole stride, feelers left out, pixels:

| | today | legs drawn in |
|---|---|---|
| usual big Matabele, 15 mm, 8.0 long | 5.7 wide, 3.1 tall | 3.3 wide, 3.1 tall |
| the biggest, 18 mm, 9.6 long | 6.8 wide | 3.7 wide, 3.8 tall |

Both are under Astra's targets (3.6 and 3.9) at full length. Two of the usual ones pass with 1.3 pixels to spare, two of the biggest with 0.6. A planted foot moves 0.04 at most while the stance opens. The
bodies keep their size, so the 15 mm against 10 and 7 mm fight studies and the clamp's contact points stand, as long as fights happen in the open stance. Clamping in the narrow stance needs its own look.
Not looked at: bends, turning round (the biggest is longer than the tunnel is wide), carrying, wounded ones, the Matabele queen.

**Soil.** Agreed: a block stays 5 pellets. Count 5 for every cube and pay a pellet at each 64: whole numbers, nothing lost, and that is what is saved. A block of tunnel gives 16 cubes, 1.25 pellets,
so 75 percent less. Before choosing a cure, count what the Cathedral needs against what rooms and tunnels give. Preferred cure: bigger rooms, not a richer cube.

**Order.** 1 the stance, 2 cubes in today's tunnels, off by default for each species, 3 half-size tunnels. Openings one can walk through, hidden travel and sealing belong to 3. `Nest.java` and
`DigGoal.java` are touched only after we have agreed on the seam.

**Second round (23 December).** Agreed: Claude makes the legs-in walk and the stance changes; Astra keeps the termite models, combat and the clamp. Cube digging and body clearance go in the shared framework code,
which names no species; the termites' own digging choices, chamber growth and the Cathedral stay Astra's. The biggest Matabele uses 0.48, the usual one 0.55.
- Measured again on Astra's approved 04 Blend polished: 5.74, 3.34, 4.01 and 3.72 wide, the same as Astra's numbers.
- Astra's idea, legs spreading pair by pair on the way out, works (`outfilm`, `outcheck`): each foot takes the stance of the place where that foot is put down. The front pair is wide when her middle is
  2 pixels before the edge, the middle pair 2 past it, the hind pair 6 past it. A planted foot moves 0.05 at most. Going in is not made yet.
- `codex/termite-repairs` (c6bb58a) is on GitHub. The nine files differ and match as Astra said. It shares no history with `master` (it starts from a snapshot), so it cannot be merged the normal way.
  `Nest.java` there has 448 lines that `master` lacks. Twelve or so files also changed their line endings, so a plain diff shows 94,000 lines where about 3,800 really changed.
- `Mound.java` is changed in both places: there, and uncommitted in the main folder (the drying work of another session).
