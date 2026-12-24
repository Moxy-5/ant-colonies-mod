# The vulture: how it lives

Fun first, inspired by the real birds; every number is Claude's pick. Model, three coats and 18 clips are Neon's
(`docs/handoff/vulture.md`). Code: `animal/VultureEntity` (body, whom it gives way to, saving), `VultureFlight` (all of it
in the air), `VultureGoals` (on its feet). Tests: category `vulture`.

## What it does

- **Spawns** in flocks of 2 to 4 on the deadwood flats, in its own spawn group with a cap of 2: a new flock comes only
  when one bird or none is left near a player. Its home land is one line, `biomes` in
  `neoforge/biome_modifier/vulture_spawns.json`. It is removed only past 112 blocks from a player. Coats: crimson
  90 in 100, bleached 5, griffon 5.
- **The kettle.** By day the flock (all within 72 blocks) circles round one middle within 48 blocks of its home, on held
  wings: rings of 12 blocks and up, 28 blocks and up over the ground, 5 blocks a second. The middle moves every 1 to 2
  minutes. One bird (the lowest entity id) chooses the middle and looks for carcasses, once in two seconds; the others copy it.
- **Perching.** After 2 to 4 minutes in the air it comes down on the highest spot near (a tree's top, a boulder, else the
  ground) for about a minute, a full one for two. From 18:30 all perch for the night. In the morning they spread their wings to the sun
  again and again, and go up one by one between 7:30 and 8:30. A perched one stays down in the rain.
- **A carcass** (gemsbok, buffalo or impala, with meat left, under the open sky, within 96 blocks): the kettle moves over it. After
  15 seconds the first that wants food spirals down, the next every 6 seconds; they land 3 to 6 blocks off, hop up and feed. One crowded at its meal spreads its wings and hisses; the other bird steps back.
  Bare bones are nothing to them.
- **Its hunger** (`Hunger`, `docs/plans/real-hunger.md`): a full stomach is empty after 16,000 ticks (it is hungry after
  half a day), 4 bites fill a hungry one. FULL: leaves carcasses alone and sits twice as long on its perch. PECKISH and
  HUNGRY: come down to a carcass as above. STARVING: comes down to it at once, and when a hunter is at it, lands 2.5 blocks
  farther off than it gives way to that hunter and waits there on foot. If the hunter comes at it, it flies up and is back
  after 5 seconds, not 20. The hunter gone, it goes in first; the others stay up 7 seconds more. It never hunts.
- **It leaves** for a grown lion within 10 blocks (one lying at rest: 3.5), a grown hyena 8 (one
  lying down, or a cub: 3.5), a cheetah at its meal 8, a player 8 (crouching
  4; one who has kept still for ten seconds 2.5), and when it is hurt. It then circles for 20 seconds at least (a starving one 5).
  `VultureEntity.givesWayTo` is the one place to add another animal.
- **In the air** there is no physics and no pathfinder: it is placed each tick, never lower than the top of the land it flies
  over, and turns back before land that is not loaded. It takes no fall damage.
- Sounds are quiet vanilla ones (a low cat's hiss, a parrot's wings and eating). It drops 0 to 2 feathers.

## How often is there a carcass?

About every other morning, where a herd of four or more grown gemsbok lives: one dies between 9:00 and 11:00 and its body stays
(`docs/plans/gemsbok.md`). Before that (estimates from the rules, not measured in play) a few minutes in a hundred. On the gold grass plains at most about 10 minutes in 60
(what a cheetah leaves). So most of the time a player sees the vultures without one: the kettle high in the sky, the birds
on the dead trees, the morning's spread wings.

**The user's call (2026-12-21): only the deadwood flats**, not the gold plains too: "I did want them to be iconic to the dead
wood flats ... because it really fits the region". So more carcasses have to come to the flats, not the vultures to the
carcasses: the gemsbok's toll, built the same day. Every buffalo or gemsbok a player kills also leaves one.

## Not for now

Young and nests; a kettle following a hunt; stealing from lions; a carcass of its own (Neon's `vulture_carcass` clips
are in the assets, unused); circling over bees, fires or other signs.

## To see it in the game

1. By day in the open: `/summon antcolonies:vulture` three times. After some seconds they take off and gather in one kettle.
2. Kill a gemsbok under them (`/summon antcolonies:gemsbok`, a sword), then stand 15 blocks off. In under a
   minute or two they circle over it and come down one by one. Walk up to them: they leave. Sit still near the carcass and
   they come down beside you.
3. `/time set 12500` near trees: they come down to roost. `/time set 0`: spread wings, then up.
