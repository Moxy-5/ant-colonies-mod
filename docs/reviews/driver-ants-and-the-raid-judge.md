# For Astra: a Matabele raid takes driver ants for termites

Found by reading the code on 23 December 2026 (driver ants, part 1); not seen in the game, not mended, since `Raid.java` is yours.

- **Where:** `Raid.isPrey` in `savanna/src/main/java/com/antcolonies/savanna/colony/Raid.java`. Any living insect that is not a Matabele and not a termite soldier counts as "a termite a raid is for". The driver ants are the first insects that are neither.
- **What happens:** (1) `termitesThere` can report termites at an old find where only driver ants stand, so a raid marches there for nothing. (2) A raid running as numbers, with its find's land loaded and nobody watching, can "carry off" driver ants standing there: `takeHidden` calls `carriedOff`, and they vanish.
- **A small mend:** also ask for the termites' species, as `MatabeleScoutGoal` does: `SavannaSpecies.MACROTERMES.equals(insect.species())`.
