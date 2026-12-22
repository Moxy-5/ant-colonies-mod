# When a royal dies

Termites 2.0 • Design decision • 12 December 2026

**The surviving colony carries on.** Workers feed dependents, maintain the garden and finish raising existing brood. Soldiers keep their posts. As losses outpace births, fewer workers return with food and repairs take longer. Leave the empty mound for erosion and possible Matabele occupation.

| Loss | What happens next |
|---|---|
| King alone | A previously paired queen can produce viable eggs for one normal brood cycle, subject to food and laying limits. Existing eggs retain their viability. After that window no new offspring emerge from later eggs. Workers continue to care for her. No automatic new king. |
| Queen alone | Egg laying stops immediately. The king stays in the chamber and receives care. He cannot found another colony alone. No automatic new queen. |
| Both, together or in sequence | Give the colony one opportunity to raise a new pair from its own surviving young. The same colony and nest persist throughout. |
| Successful succession | A home-grown male and female settle in the chamber. The new queen starts small and resumes food-dependent laying gradually. Keep the workforce, gardens and colony history. No new founding clutch. |

## The attempt

On confirmed loss of the second royal, first look for reproductive offspring still in the nest. Under the [nursery rules](Nursery.md), only viable eggs and uncommitted first-stage larvae of the required sex can fill missing roles. Each candidate uses one existing individual. Adult workers and soldiers keep their castes for life.

Nurses must sustain the candidates until a male and female mature and settle. With no carers or insufficient young, the colony dwindles. If a chosen candidate dies, the attempt ends. Recovery should be uncommon. Track the first viable egg and the first new adult separately because the last workers can die between those events.

## Evidence and uncertainty

- [Bordereau's study of M. bellicosus](https://content.eurekamag.com/research/000/308/000308938.php) reports reproductive nymphs in eight of eleven colonies two months after removal of the pair. They lacked developing reproductives at removal. This supports a route from surviving young. The study does not give a success rate for restoring fertile pairs.
- [Sieber's review](https://www.sciencedirect.com/science/article/abs/pii/B9780080307831500197) discusses earlier M. bellicosus replacement reports and describes M. michaelseni queens continuing to lay after king removal without a new king. Limited fertility is an inference from a relative.
- [Experiments in M. michaelseni](https://www.cambridge.org/core/journals/international-journal-of-tropical-insect-science/article/abs/replacement-of-the-royal-pair-in-macrotermes-michaelseni/7112E301C577EDE5D01D27C7B03B4562) found replacements in five of 64 mounds. Do not transfer that rate directly to M. bellicosus.

The lone king's behavior, one brood cycle of fertility, candidate selection and one attempt per lost pair are game decisions. Evidence for single-royal losses in this species is limited.

## Checks for implementation

Keep the [king's pairing search](../../../savanna/src/main/java/com/antcolonies/savanna/entity/TermiteKingEntity.java) for new founders only. Distinguish a confirmed death from an unloaded royal. Save the fertility deadline, candidates and outcome. Neither reloading nor the two-egg founding rescue can restart the deadline or repeat an attempt.

Compare both death orders, simultaneous loss, no brood, loss of a candidate and successful succession. Repeat while away. Check for duplicate royals, extra eggs and premature abandonment.
