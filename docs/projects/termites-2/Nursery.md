# Nursery and caste development

Termites 2.0 • 12 December 2026 • Design decisions

**Follow one egg from the queen to its first job.** The player should see a nurse collect it, care for the hatchling and return to feed it through several molts. A future soldier spends a visible period as a pale presoldier before it can guard anything.

## Inside the nursery

The founders tend their first clutch in the sealed royal chamber. Once workers have opened a protected route, young minor workers gather later eggs in small clusters in a neighboring nursery with a short path to the garden. Keep a clear approach for feeding. A blocked route leaves the eggs under care where they are. Never teleport a whole clutch to a newly dug room.

Nurses inspect and groom the clusters. Eggs hatch into small, pale, six-legged young. Show growth in steps at molts. Use the existing mouth-to-mouth feeding behavior for dependent young. Give nurses a reason to return to the garden when their food runs out. During a local breach, move exposed brood one at a time to a reachable sheltered spot. Nurses in unaffected rooms continue working.

## Which young become which adults?

Keep sex and developmental path with the individual. Use female minor workers, male major workers and female soldiers of both sizes. Set sex at laying. Reserve the reproductive path by the first larval stage. For the remaining young, use colony demand to select among biologically compatible paths early in development. This is a game approximation of caste determination. Meals support growth along that path. An extra meal cannot turn a worker into a soldier.

| Path | Visible development | First activity |
|---|---|---|
| Minor worker | Three larval stages, then a small worker | Tends nearby brood or helps open the first exit |
| Major worker | Three larval stages, then a broader worker | Processes plant material, or helps collect it in a small colony |
| Minor soldier | Three larval stages, then a pale minor presoldier and a final molt | Takes a nearby post once hardened |
| Major soldier | An additional bulky, soft stage resembling a minor worker, then a major presoldier and a final molt | Guards an inner doorway once hardened |
| Future reproductive | Male or female young branch early into a series of nymphal stages with developing wing pads | Remains in the nest until mature. Flight is a later milestone |

Use **larva** for early young and **nymph** for the developing winged line in player-facing text. There is no pupal stage. A presoldier still needs care. Count it toward planned recruitment and exclude it from available guards. A minor soldier never upgrades into a major.

## First generation and growth

1. Keep the five founding eggs. Aim for a minor worker first, then a major, with three minors and two majors if all five survive. The existing two-egg recovery aims for one of each. Losses matter and do not change a sibling's sex or path.
2. Raise the first minor soldier from the next eligible brood once both worker forms are present and the garden has supplied a meal to brood. Preserve worker production if the garden is failing. Delay the first major until a minor is on duty and the growing colony can support the longer development.
3. Gradually approach the agreed **20% soldiers** among workers and soldiers. At 200 workers aim for 50 soldiers. Use 38 minors and 12 majors for the initial test. Deduct living soldiers and committed young of each rank before allocating more. A raid creates a shortage that takes time to replace.
4. After [both royals die](Royal-succession.md), consider retained reproductive offspring, viable eggs and uncommitted first-stage larvae only. Require one of each sex. Later worker and soldier young finish their existing paths. Without a suitable pair the colony dwindles.

## What comes from biology

- The [review of termite division of labor](https://pmc.ncbi.nlm.nih.gov/articles/PMC11923608/) describes the sex of the four sterile forms and the role of minor workers in care.
- A [comparative study reporting earlier observations of M. bellicosus](https://academic.oup.com/aesa/article/102/6/1091/33382) describes the unusual worker-like precursor of the major presoldier.
- The detailed sequence uses [development in M. michaelseni](https://thehive.icipe.org/all-prp/3815/) and [observations of its first generation](https://www.cambridge.org/core/journals/international-journal-of-tropical-insect-science/article/abs/polymorphism-and-the-development-of-the-first-progeny-in-incipient-colonies-of-macrotermes-michaelseni-isoptera-macrotermitinae/9A13440F46AC95AA3F69DCE9D4D0FFD1). Minor workers generally appeared first, then majors and minor soldiers. The study found no major soldier precursors or reproductive nymphs in that first group.
- Room layout, nursery rescue, the five-worker guarantee under full survival, timing of recruitment and the cutoff for succession are game choices. The related species provides a model for the order of events. Keep game timing independent of real incubation days.

## First checks when implemented

The [current profile](../../../savanna/src/main/resources/data/antcolonies/species/macrotermes.json) allows ten young. Keep that limit for the first comparison. Split the existing growth period into visible stages before adding time or food costs. Review [NestLife](../../../framework/src/main/java/com/antcolonies/colony/NestLife.java) and visible brood together so a full worker population cannot redirect a committed young worker into a soldier.

Watch the five-worker start, two-egg recovery and first minor soldier. Interrupt an egg transfer, reload during a molt and compare a colony left alone with one under observation. Verify that an individual keeps its identity, age, sex, food progress and path. Count carried brood once. At ten young confirm that the last free nursery place cannot be promised twice. Test both royal deaths with eligible young of both sexes, a single sex and only late larvae.
