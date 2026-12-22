# Who opens the first tunnel?

Termites 2.0 • 12 December 2026 • Species and caste proposal for discussion

**Use Macrotermes bellicosus as the behavioral reference.** A player who watches the first feeding site should see a small worker arrive, inspect the grass and return along the passage. A larger worker follows the route and cuts a piece. Either can take it home. Later, the smaller workers extend the mud cover while the larger ones keep cutting. The player can recognize a job change without opening a menu.

## Why this species

The [comparative review, section 3(c)](https://pmc.ncbi.nlm.nih.gov/articles/PMC11923608/) describes distinct worker forms and changes in their work with age. The [comparison of two Macrotermes species, page 33](https://uieis.univ-tours.fr/colloques/2000_UIEIS_Dijon/2000_UIEIS_Dijon_actes.pdf#page=33) gives us a useful design choice. In M. bellicosus, smaller workers have a distinct role in exploration and building, while larger ones cut food. M. subhyalinus gives major workers a broader share of outdoor work. I favor the first arrangement because a player following the small explorer gets to see how the colony discovers a new food source.

Keep the existing Macrotermes identifier. This recommendation leaves the final mound silhouette, art and geographic range open. See the [species shortlist](../../plans/astra-macrotermes-work.md#species-shortlist) for alternatives.

The review reports roughly 75 minor workers, 20 major workers, 3.5 minor soldiers and 1.5 major soldiers per hundred individuals, excluding royals. That gives a sense of how common each form can be in an established colony. It tells us little about the first five eggs. Treat the founding mixes below as gameplay trials.

## Balancing a small colony

**Confirmed, 12 December 2026.** Soldiers are 20% of workers and soldiers combined at maturity. Keep the existing efficiency of the workers. With 200 workers the target is 50 soldiers, or 250 individuals before counting royalty and brood. The proposed worker mix is 140 minors and 60 majors.

The [current profile](../../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) and [soldier calculation](../../../savanna/src/main/java/com/antcolonies/savanna/species/SavannaNumbers.java) target 15 minor and 5 major soldiers at 200 workers. Compare that baseline with **38 minor and 12 major soldiers** as a proposed split close to the existing three-to-one preference. The overall 20% target is settled. The rank split can change.

For implementation, calculate the soldier total first (one per four workers at maturity), round the minor share once and assign the remainder to majors. Rounding 37.5 and 12.5 separately would produce 51. Preserve the five-worker start and two-egg recovery. Follow the [nursery rules](Nursery.md) for recruitment.

Watch two feeding sites and a damaged gallery. Measure guard coverage, worker losses, delivered meals and time to resume foraging. Check the same counts after time away. Tune guard placement and nursing access while holding the mature share steady.

## Six adults the player can recognize

The worker tendencies follow the research above. The poses, task order and emergency choices below are design proposals. Soldier posts follow the [current soldier behavior](../../../savanna/src/main/java/com/antcolonies/savanna/entity/TermiteSoldierEntity.java). Keep the existing scale for the first movement tests.

| Adult | What catches the eye | What to watch for |
|---|---|---|
| Queen | A mobile founder at first, with a gradually expanding abdomen as the colony grows | Lays the first eggs. Later, a nurse approaches her head to feed her while another collects an egg. |
| King | A compact royal who stays mobile beside the growing queen | Helps establish the chamber. Give him a visible brood-care action during founding, then show him receiving food from a nurse. |
| Minor worker | Small pale body, narrow head, frequent antenna contact with surfaces | Early in life she moves eggs and feeds dependents. Later she packs soil, opens passages, explores and covers exposed food. |
| Major worker | Broader head and body, with room to see the grass fragment at his mouth | Early in life he processes material for the comb. Later he cuts grass. Both worker forms can carry pieces home. |
| Minor soldier | A darker, prominent head on a small frame | Walks out with the foragers, faces away from the trail at a post and returns after the carriers. |
| Major soldier | The broadest head, visible even when the body is inside a passage | Guards an inner doorway. A nearby alarm draws it toward the damaged gallery while workers move back. |

The [review](https://pmc.ncbi.nlm.nih.gov/articles/PMC11923608/) identifies female minor workers, male major workers and female soldiers in this group. Keep that detail in the natural history notes. The simulation can choose work from caste, age, local conditions and current cargo. A worker retains its form throughout adult life.

## First playable scene to prototype

Start with the [existing five eggs](../../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json). Record which adults actually emerge under today's rules before imposing any mix. For a controlled scene, use **three minors and two majors**. Place reachable dry grass near the original opening during a valid foraging period.

1. **First emergence.** A lone minor can begin opening the exit. If a major emerges first, let him help with brood or carry loose material while a minor develops. Observe both orders. If the second egg needs food the first adult cannot obtain, record the dependency before adding an exception.
2. **Discovery.** One minor tends brood, one excavates and one explores. A cutter learns the site only after the explorer returns. Remove the plant on a repeat run and watch the workers give up the empty site.
3. **First harvest.** One major cuts and can carry the piece himself. If a minor takes it, the cutter releases it in the same transfer. The other major works at the garden. A single major must be able to cut, return and process in sequence when working alone.
4. **First meal.** Follow the material into a new comb layer, wait for a nodule, then follow a nurse to a dependent. Record the actual feeding. Repeat until a new worker matures. Track any food already present separately.
5. **Growing colony.** As additional workers emerge, look for young minors taking over care and young majors taking over processing. Let older workers finish the trip they started before changing duties.

Compare **four minors and one major** to see whether a lone major can alternate cutting and processing. Then run the [two-minor comparison and interruption checks](First-workers.md). Record time to first comb, first feeding and next adult, plus the longest stalled task and its cause.

## The two-egg recovery

The [queen's existing recovery rule](../../../framework/src/main/java/com/antcolonies/colony/QueenCare.java) permits one smaller batch if she has laid exactly her founding batch, the colony is back in founding state and no brood remains. The species profile gives her two more eggs. Preserve those conditions.

**Try one minor and one major if both survive to adulthood.** The minor opens the way and later nurses. The major cuts, carries and processes a piece in successive trips. Either can carry. If both stay inside because they are young, relax the age preference for an essential task. If one dies, record what the survivor can finish using existing supplies before considering a new fallback. Preserve the possibility of colony failure.

Check the same recovery after a reload between eggs. The queen should have one chance at recovery, the first adult should keep its form, and the second egg should retain its intended form. A guard against a third batch matters as much as a successful second one.

## Scope of the first decision

Recommended for the first trial — M. bellicosus behavior, a mixed founding group, and age preferences that yield when the colony has no older worker available. Leave the split between soldier ranks, worker dimensions and any exceptions for missing castes open. Start by observing current founding in isolation. No terrain changes are needed.
