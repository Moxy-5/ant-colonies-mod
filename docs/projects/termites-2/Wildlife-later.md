# Wildlife distribution | Parked draft

Owner decision, 12 December 2026. Save these ideas for later. No distribution work is requested or agreed. Resume only when the owner asks. [Return to landscape](Drylands.md).

Earlier suggestions follow.

Apply preferences to otherwise valid sites and roaming choices. Preserve hard requirements for water, shade, nesting, safety and existing homes. A preference breaks ties among suitable options. Never turn an edge into an invisible barrier or override escape, drinking or returning home. Check for a newer shared habitat implementation before adding one. The December notes describe it, but this checkout does not establish that it is active.

| Place | Existing animals to check first | Habitat decision |
|---|---|---|
| River, oxbows and floodplain | Hippos, crocodiles, otters, monitors, rock pythons | Keep existing water and bank rules. A dryland label near a bend must not evict them. |
| Woodland and open edge | Impala, martial eagles | Impala favor reachable water and open feeding lanes. Preserve viable nest forks in large trees. |
| Pans in either landscape | Buffalo, lions, warthogs | Keep buffalo homes tied to pans. Check lion den shade and routes to cover before thinning trees. Keep wallows and burrow mouths accessible. |
| Open gold and low cover | Scrub hares, warthogs, impala where water permits | Give grazers open ground beside escape cover. Expect quiet stretches away from water. |
| Thorn patches and bare margins | King baboon spiders, existing insect prey, leopard tortoises | Keep valid burrow soil and reachable food. Confirm prey is available before shifting spider sites. Check tortoise movement through gaps. |
| Kopjes | Existing passers-by | No required resident, guaranteed den or new spawn bonus. First check movement and shade. |

[PanSites](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/PanSites.java) sets a 160-block minimum separation for sites and a 48-block river exclusion. The estimate of one pan per 192 × 192 blocks accounts for failed sites. Neither guarantees maximum distance to water. [LionPrides](../../../savanna/src/main/java/com/antcolonies/savanna/worldgen/LionPrides.java) already rolls for a pride at a pan. Avoid a second independent lion spawn system. Check actual water, tree and den locations rather than inferring them from candidate density.

**Later wish list only.** Consider ostrich or oryx for open country, a secretarybird at the edge, and a rock hyrax group as a possible reward for discovering a large kopje. No new animal is a dependency of the drylands. No termite-eating additions in this work.
