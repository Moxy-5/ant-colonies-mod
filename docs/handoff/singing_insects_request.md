# Request for Neon: the cicada and the field cricket (2026-12-14)

The user: "I want to add real cicadas to the game and a new type of cricket thats the less agressive and normal cricket
and I want the sounds to properly come from them ill have neon cook up some models". The plan is
`docs/plans/singing-insects.md`. Animals are fun first, inspired by real life (CLAUDE.md): the real behaviours below
are there to make the clips worth watching, not rules to obey. Sizes are my picks; the looks are yours and the user's.
Start from the user's inspiration pictures if the user gives some (`references/inspiration/<animal>.png`). Hand each
over as usual: a card `docs/handoff/<animal>.md`, listed under "Ready for Claude" in `docs/HANDOFF.md`.

For scale, the small creatures already in the game: armored ground cricket 0.30 blocks long, shield bug 0.17, sun
beetle 0.23, savanna locust, rhinoceros beetle, death's-head hawk moth 0.34, dragonfly 0.43. Both new insects sing, so
several are drawn near a player at once: keep the cubes modest (the honey bee worker and the locust are good guides).

## 1. The cicada (`antcolonies:cicada`)

**The look.** A generalized African bark cicada, about 0.30 blocks long with the wings folded: a broad blunt head with
wide-set eyes (three tiny jewel eyes between them), a stout body, clear veined wings held like a roof over the back and
reaching past the tail, the front legs a little thickened. Mottled grey-brown like bark, so that it is hard to see on a
trunk. Males and females: males have the two round sound plates under the body (the tymbal covers); females a slim
spike at the tail. One model with two coats is fine; a second colour (a green one for living leaves, or an orange-winged
one) only if you and the user like it.

**It sits on bark**, head up, on the side of a trunk or under a limb: the clips are made for a vertical surface, with
the bark plane through the feet (as the hawk moth's `idle_perch` on bark).

**Clips wanted** (names are suggestions):
- `perch`: the idle on bark, head up; a slow shift of a leg, a feeler twitch now and then. A loop.
- `sing`: the song pose, a loop: the body lifted a little off the bark, the belly pumping in and out fast, the wings
  slightly raised. With `sing_in` and `sing_out` (short) if that looks better than a blend.
- `sidle_left`, `sidle_right`: walking sideways round the trunk to hide (real), a loop each.
- `climb`: walking up or down the bark, a loop.
- `feed`: the beak pushed into the bark, drinking sap (a slow loop).
- `takeoff` (from bark), `fly` (a loop: fast, a little clumsy, legs tucked), `land` (onto a vertical trunk).
- `squawk`: grabbed or startled, wings buzzing and flailing (short), for the burst off the bark.
- `death`.
- **Later, not now, only if you like it:** the nymph (stout, brown, big digging front legs, no wings) with `nymph_walk`
  and `emerge` (the back splits, the adult pulls out pale and soft, its wings unfold and harden), and the empty skin it
  leaves clinging to the bark as a tiny block model. Real and lovely; the user decides later.

## 2. The field cricket (`antcolonies:field_cricket`)

**The look.** A generalized black field cricket, about 0.18 blocks long: shiny black, a big round head, very long
feelers (longer than the body), thick jumping hind legs, two pale yellow spots at the base of the wings, two short tail
feelers at the back. Females have a long straight egg-laying spike between the tail feelers and plainer wings. Calm and
ordinary, nothing spiky: it must read at once as not the armored ground cricket.

**Clips wanted** (names are suggestions):
- `idle`: feelers waving slowly, a loop. `groom`: a feeler pulled through the jaws (a real habit), short.
- `walk`, a loop. `hop`: one hop of about a block, short, with its kick-off and landing ticks marked.
- `call`: the male's song pose, a loop: the wings raised to about 45 degrees and rubbed fast, the body still.
  With `call_in` and `call_out` if they help.
- `hush`: freezing low, feelers back (short), then `slip_in`: into its cover, head first.
- `peek`: coming out of cover again, feelers first.
- `eat`: nibbling at grass or a bit of food, a loop.
- `in_fangs`: limp, as the spider carries it (as the armored cricket has).
- `death`.
- **Later, not now:** the fight of two males (feelers lashing, jaws open, a shove; one runs, the other gives a short
  victory song with a body jerk), made as a duet with the duet tools if you like it.

## For Java (Claude)

The sounds are Claude's (real recordings already in `sounds/ambient/thornveld/`). Each clip's useful moments as marks
if you can: the hop's kick-off and landing, the takeoff's lift, the `sing` and `call` loops' length (the sound is not
timed to them, so any length is fine).
