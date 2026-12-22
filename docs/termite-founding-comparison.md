# First workers: what happens when the cutter dies?

The ten `trialFoundingMix` GameTests are **controlled comparisons**, not a recording of natural births or a new production mix. They run in disposable arenas. The normal founding cohort remains three minors and two majors.

## Replay

From the full kit with Java 21, use a fresh shard. In PowerShell:

```powershell
$env:ANTCOLONIES_TESTS='trialfoundingmix'
.\gradlew.bat --console=plain -PtestShards=1 "-PtestShardsFolder=build/mix-$(Get-Date -Format yyyyMMdd-HHmmss)" runGameTestShard1
Remove-Item Env:ANTCOLONIES_TESTS
```

Confirm ten selections and ten `[mix]` lines. Run once on the comparison-only patch and again on the merged candidate. The log gives full worker UUIDs; no timing equality is expected. The GameTest kit seeds colony rolls, not every mob's RNG. These single observations cannot rank the mixes by speed.

## What is held constant?

* Dry, fixed midnight; pre-dug chamber and first garden; plugged central exit; living royal pair; zero initial comb, nodules, or queen food. A four-piece short dry grass tuft is five blocks south. Scouting is restricted to the vicinity of that tuft. No plant knowledge or worker assignments are injected. Garden ageing is frozen to keep accepted layers countable.
* The test loads an **already laid** cohort, assigning a commitment once per new egg. It then calls the actual hatch and worker creation paths with a full test meal at ticks 0, 400, 440, 480 and 520 as applicable. Those scripted meals and timings are not evidence of natural feeding, spawning, or handoff. The matching pairs swap only the first two forms. `m` = minor, `M` = major. A first opening before tick 400 happens with only the first adult present.
* RECOVERY represents one of each after the one-time second batch (seven cumulative eggs). The separate `trialFirstFiveRecoveryOnlyOnce` tests the trigger itself. BEFORE kills the only major as soon as it claims the untouched plant. CARRYING kills it immediately after a real cut outside. The loss tests require the intervention to actually happen. LOOSE is a separate two-minor survivor control: one loose forage item instead of any plant.
* Each tick the fixture reconciles cuts plus starting loose stock against held pieces, loose items and accepted deposits, and checks plant stock. It rejects minor claims, a cut not held by the claiming major, a false patch confirmation, an unexpected egg or adult, and multiple credits for one piece. Final layers must equal forage deposits plus any independently observed body deposit. A minor can recycle a dead nestmate into a layer through `Refuse.setDown`. That transition is measured separately and cannot count as a retrieved piece or a returned cutter. Route confirmation is separate from delivery: the fourth cut exhausts the tuft and retires its report. No new adult can be paid for from this supply: even before competing meals the profile requires two nodules for the egg and five for the larva; at most four harvestable pieces (plus a possible single body layer after a death) are on offer here, and this fixture does not ripen them. No new egg or adult was expected. This is not a claim that a surviving colony cannot recover with additional food and time.

## Observations

Ticks are relative to the test start; cutoff 3,000. A dash means not observed before cutoff, not impossible. Nurse is the first minor assigned that role, contact the recorded king-to-nurse handoff, not a food transfer. IDs below are prefixes of the first claimant and first cutter. Returns are the peak confirmed count before source exhaustion. A stall is recorded, not hidden by creating another worker.

### Comparison-only snapshot

The first exploratory nine-case run had no eligible claim by tick 3,000 in three minor-first pair trials. Two attempts to inject a death therefore **failed their precondition**, not a claim of a successful loss. The final ten-case selection retains minor-first recovery and adds its major-first counterpart; both death checks use the major-first order. An age-only split makes the older minor a forager and the younger major a builder. Test a small-cohort preference for an available major before changing abilities, food supply, or founding order.

### Before job changes: 10 / 10 checks passed

| Fixture | Exit | Minor nurse / contact | Claim / ID | Cut / ID | Loss / dropped | First deposit | Cuts / returns / deposits | Held / loose at cutoff | Body layers |
|---|---:|---|---|---|---|---:|---|---|---:|
| BEFORE Mm | 334 | – / – | 994 / 36b0d9ea | – / – | 994 / 0 | – | 0 / 0 / 0 | 0 / 0 | 1 |
| CARRYING Mm | 308 | – / – | 988 / 308b9040 | 1136 / 308b9040 | 1136 / 1 | – | 1 / 0 / 0 | 0 / 1 | 1 |
| GROUP MMMMM | 348 | – / – | 798 / 0be2faea | 916 / 0be2faea | – / 0 | 1136 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP MmMMm | 325 | 521 / – | 755 / 8e4d0c50 | 879 / 8e4d0c50 | – / 0 | 1067 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP MmmMm | 316 | 441 / 486 | 834 / 8c5b28d0 | 962 / 8c5b28d0 | – / 0 | 1184 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP mMMMm | 353 | 521 / – | 796 / 93e57fc3 | 966 / 93e57fc3 | – / 0 | 1182 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP mMmMm | 350 | 441 / 470 | 788 / dd4e9ef2 | 964 / dd4e9ef2 | – / 0 | 1160 | 4 / 3 / 4 | 0 / 0 | 0 |
| LOOSE mm | 339 | – / – | – / – | – / – | – / 0 | 851 | 0 / 0 / 1 | 0 / 0 | 0 |
| RECOVERY Mm | 318 | – / – | 760 / 07d84b32 | 902 / 07d84b32 | – / 0 | 1112 | 4 / 3 / 4 | 0 / 0 | 0 |
| RECOVERY mM | 304 | – / – | – / – | – / – | – / 0 | – | 0 / 0 / 0 | 0 / 0 | 0 |

In this comparison-only run all five-worker groups cut and deposited four intact-plant pieces. Both reverse groups had their first minor nurse assignment at 521, after the last scripted emergence at 520: **no handoff opportunity remained** for that assigned nurse. Both standard groups recorded handoff before 520. The minor-first recovery pair opened but did not cut, unlike its major-first counterpart. In the two losses the surviving minor recycled the fresh body. The dropped fragment stayed on the ground through cutoff, whereas two minors deposited the separate loose control. A new comb layer alone is therefore not proof that someone retrieved the cutter’s load. A lone survivor failing to fetch this fragment is a measured stall, not evidence the minor cannot pick up loose forage.

### After job changes: 10 / 10 comparison checks passed

| Fixture | Exit | Minor nurse / contact | Claim / ID | Cut / ID | Loss / dropped | First deposit | Cuts / returns / deposits | Held / loose at cutoff | Body layers |
|---|---:|---|---|---|---|---:|---|---|---:|
| BEFORE Mm | 347 | – / – | 571 / 1e2efa6d | – / – | 571 / 0 | – | 0 / 0 / 0 | 0 / 0 | 1 |
| CARRYING Mm | 335 | – / – | 517 / d5bc114b | 649 / d5bc114b | 649 / 1 | – | 1 / 0 / 0 | 0 / 1 | 0 |
| GROUP MMMMM | 339 | – / – | 607 / 62333c3e | 731 / 62333c3e | – / 0 | 953 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP MmMMm | 345 | 401 / 454 | 619 / 34c5d9c3 | 759 / 34c5d9c3 | – / 0 | 957 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP MmmMm | 332 | 401 / 454 | 602 / 8599c867 | 732 / 8599c867 | – / 0 | 948 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP mMMMm | 379 | 521 / – | 828 / 131fd836 | 972 / 131fd836 | – / 0 | 1182 | 4 / 3 / 4 | 0 / 0 | 0 |
| GROUP mMmMm | 285 | 441 / 484 | 688 / 3055c239 | 820 / 3055c239 | – / 0 | 1036 | 4 / 3 / 3 | 1 / 0 | 0 |
| LOOSE mm | 337 | – / – | – / – | – / – | – / 0 | 869 | 0 / 0 / 1 | 0 / 0 | 0 |
| RECOVERY Mm | 327 | – / – | 581 / 46ea5f84 | 727 / 46ea5f84 | – / 0 | 937 | 4 / 3 / 4 | 0 / 0 | 0 |
| RECOVERY mM | 317 | – / – | 764 / 74937b41 | 898 / 74937b41 | – / 0 | 1122 | 4 / 3 / 3 | 1 / 0 | 0 |

With the job changes, the minor-first recovery pair went from no claim to a major cutting at tick 898 and a first forage deposit at 1,122. It had three deposits and one piece still held at cutoff, as did the minor-first standard group. All other intact groups with a surviving major deposited four. The reverse, major-first group now recorded a handoff at 454, but the reverse, minor-first group still had no assigned minor nurse until tick 521. Handoff is not guaranteed before the scripted last emergence.

**What to look for:** If the only major dies, a standing tuft is not available to a minor. Neither loss produced a new cut or a false return. The pre-cut death gave a body layer, not forage. After the loaded death, one fragment remained loose and no body layer was credited by cutoff. Two minors did retrieve the separate loose control. Watch the fragment and the surviving workers, not just the height of the comb. These observations support preferring an available major for cutting, not changing the default mix or giving minors new cutting abilities.
