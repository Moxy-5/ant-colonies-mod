# Phase 2.1 | How a Macrotermes colony divides its work

Astra • 12 December 2026 • Design proposal for discussion. No decisions here have changed gameplay.

## The first decision

Recommend using Macrotermes bellicosus as the reference for worker behavior. Keep the current Macrotermes name, world identifiers, founding pair, brood, gardens and existing soldier castes. Give workers two permanent forms, minor and major. Age changes work preferences within each form. A minor worker does not grow into a major worker. A minor worker and a minor soldier have different lives.

This choice matters because the colony can become short of particular skills. After a raid the player might see plenty of repair work while little grass comes back. That would be interesting if the colony can recover and if the player can tell what happened.

### Research behind the choice

[Collective behaviour in Macrotermes, a review, page 33](https://uieis.univ-tours.fr/colloques/2000_UIEIS_Dijon/2000_UIEIS_Dijon_actes.pdf#page=33) compares M. bellicosus and M. subhyalinus. In both, younger workers tend to stay inside. In M. bellicosus, the division between explorers, builders and food cutters is particularly pronounced. Both forms transport food and can feed the queen. In M. subhyalinus major workers dominate a wider range of outside activities. Mixing the two descriptions would blur a meaningful species difference.

The [study of division of labour in M. bellicosus](https://doi.org/10.1038/s41598-021-97515-w) examines minor workers in particular. The [comparative review of termite division of labour](https://pmc.ncbi.nlm.nih.gov/articles/PMC11923608/) puts age and worker form in context. These sources support broad tendencies. They do not establish the right age thresholds, caste percentages, emergency exceptions or response times for this game.

| Worker | Earlier adult life | Later adult life |
|---|---|---|
| Minor | Move eggs, feed young, attend the royal chamber | Explore, dig, maintain covered routes, repair breaches and help carry food |
| Major | Process returned plant material and tend the fungus comb | Cut plant material and carry it back |
| Both | Can contribute to queen feeding | Can transport food |

The table describes preferences for the proposed game. It does not require four entity classes or a separate brain per age group.

## Where the current game starts

The [species profile](../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) has one worker type, a 200-worker ceiling and a real_cap of 50. Its age boundaries are 72,000 and 192,000 ticks, or 3 and 8 normal game days. [Colony.workOutRoles and shareOut](../../framework/src/main/java/com/antcolonies/colony/Colony.java#L902) sort known bodies by age and protect minimum job counts. [AbstractAntEntity.mayDo](../../framework/src/main/java/com/antcolonies/entity/AbstractAntEntity.java#L661) lets idle workers help elsewhere. A preferred role is not proof that an insect is currently doing that work.

[Real sizes](real-sizes.md) already mentions two worker size ranges and uses one representative in-game size. Start design with that same footprint. A visual distinction would need its own later test for leg contact, tunnel clearance, carrying, visibility and reach. No new assets or geometry are assumed here.

## How a worker should choose

1. **React to immediate danger it can perceive.** A worker near a breach retreats or follows a specific sealing assignment. A nurse deep in a safe chamber keeps tending brood. A raid across the mound needs a local signal to affect her.
2. **Account for what it already carries.** An interrupted carrier retains the item unless it visibly drops it or transfers it. Do not count food from an assignment or a pickup as food already in the garden.
3. **Finish a safe, useful task.** A birthday or a new worker emerging should not make a builder abandon a pellet halfway to a wall. Reconsider at a natural stopping point, when a target disappears or when progress fails.
4. **Find appropriate local work.** Use existing colony knowledge to narrow choices. A known feeding site still requires a usable opening and a way there. Prefer nearby suitable work with space for another worker. A reservation belongs to one worker and one job.
5. **Handle failure explicitly.** A blocked worker releases its place at that task. Remember which approach failed. Another worker on the other side may still be able to help. Rest or groom if nothing useful is available. Avoid making all workers search the whole nest every tick.

A worker that retreated from a breach should resume only if its old task still exists and is safe. A retreat must distinguish reached safety, blocked, incapacitated and breach already closed. Closing one breach must not erase an unrelated order at another.

## What the player should see

**Founding pair and first five workers.** Keep the established founding sequence. A handful of workers must be able to open the first way out, acquire food, start comb and care for brood. Test the existing young-worker flexibility before adding a new emergency rule. If the first brood lacks a necessary form, compare ensuring both forms in that brood against allowing narrowly limited substitution. This is an open game decision. The mature-colony research does not settle founding behavior.

**A busy feeding site.** An older minor investigates a promising route. Other minors maintain the cover. An older major cuts the plant. A worker of either form can carry a piece. Younger majors process returned material. Each piece belongs in one place at a time. A carrier may take it to a receiving area without waiting for a perfectly timed meeting. The receiving area is a proposal for the food-design discussion, not a committed new block.

**A raid at one gallery.** Nearby exposed workers pull back, local soldiers respond and a worker with a reachable position can seal the opening. Workers elsewhere continue if safe. Watch a single loaded worker through this interruption. At the end its piece must be carried, dropped, transferred or accounted for as a loss.

**A mature colony after heavy losses.** Compare losing experienced cutters with losing the same number of builders. Look for different recoveries. Do not fix a shortage by changing adult caste when the player walks away. Observe whether remaining workers can keep food and brood viable until a new generation matures. No fixed caste ratio is proposed yet.

## Constraints before implementation

- Keep caste, age and current action separate. Preserve adult identity through hidden travel and saves. For simulated groups preserve numbers by form and age. Materializing workers should not randomly redesign the workforce.
- For old saves without a worker form, plan a stable one-time assignment that keeps existing ages, cargo, total counts and jobs in progress. Test repeated loading on copies. Keep the shared framework usable by the Matabele.
- Start from the same population and visible-body limits. When only part of the workforce has bodies, a local shortage of visible specialists must not silently turn into colony-wide starvation or free production.
- Compare five-worker, growing and mature colonies. Include return from absence, loss of one form, blocked access, identical alarm interrupted at two different moments, and a colony with no useful work. Check visible behavior, completed work, food balance and path-search cost together.

## Choice for the project owner

A. Two permanent worker forms, with age shaping their tasks. Recommended for distinct behavior at a feeding site. More work in colony simulation, save migration and balancing.

B. One worker form with age and local job preferences. Smaller change and closer to the existing mod. It cannot express a shortage of one physical worker caste.

If A is chosen, settle the founding colony next. Leave numerical ratios, worker appearance, food handoff details and soldier behavior for their own discussions.

## Discussion update • 12 December 2026

**Confirmed by the project owner.** Option A, permanent minor and major workers alongside the existing soldiers. The original design represented Macrotermes generally. No species has been selected. The intended destination is the drylands, planned as the largest savanna region alongside woodlands and river floodplains. The new mound height target is a maximum of 13 blocks. The owner wants a full termite model remake. Timing, exact silhouettes and any changes to old worlds remain open.

This supersedes the earlier suggestion to keep the current worker artwork long term. Existing assets can stand in during design. No gameplay, generation or asset changes in this discussion.

### Species shortlist

- M. bellicosus is the first choice for open grass and scattered trees. [Habitat comparison](https://documents.epfl.ch/users/m/mp/mpottera/public/SuperS09/CS5_Termites_Mounds/Thermoregulation%20and%20ventillation.pdf#page=2) documents ridged open-savanna cathedrals and rounder forest forms. It also fits the proposed worker roles above.
- M. michaelseni is an alternative for thorn scrub and a single slanting spire. [Northern Namibian field description](https://the-eis.com/elibrary/search/34821) records a cone and a northward lean. Do not generalize that compass direction to every habitat.
- M. subhyalinus is an alternative for visibly open vents. The [Tsavo study](https://pmc.ncbi.nlm.nih.gov/articles/PMC6339472/) distinguishes open ventilation from the closed system in M. michaelseni. Ventilation alone does not make a live nest accessible to ants.

### Proposed sequence, awaiting discussion

1. Decide landscape, species reference and a height convention. Suggest measuring from the original ground at the main shaft to the highest placed tip, including decorative pieces. Check slopes separately. Keep the underground nest size independent.
2. Test a low broad juvenile and several mature silhouettes. The current profile sets max_height to 32. MoundPlan uses it for growth stages as well as shape. Mound uses the stage count for construction progress. Validate the actual finished height, growth time, chamber access and old plans. MatabeleNest relies on a dead mound opening after erosion. Verify a full life cycle before switching generation.
3. Establish rough model sizes, pivots and carrying points early, using one worker of each form and a soldier in the same gallery. Check passing, turning, climbing, feeding, transporting and interaction with Matabele. Finish models and movement clips once dimensions hold up, before final behavior polish.
4. Prototype on representative dryland terrain ahead of moving natural generation. Compare food near galleries, access to dead mounds and raid distances. Keep placement of new colonies separate from any decision about existing saves.
