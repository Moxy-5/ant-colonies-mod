# Phase 8A sandbox: a household after one loss

Snapshot: Termites 2.0 Phase 8, Java 21, Minecraft 1.21.1, NeoForge 21.1.256. Use the mod's existing disposable single-player **Termite Sandbox** development launcher. This is not for an established world, a shared server, or a replacement for any existing trial. The command uses the single-player owner and existing sandbox-path checks.

## Before anything happens

1. Start a **fresh disposable copy** or use the explicit reset if you intend to remove the existing sandbox experiment. Run `/termites trial lineage` for a first household or `/termites trial lineage-pair` for two separated parents. Wait for the area to load if placement is refused. Do not move existing builds to make an unsafe refusal pass.
2. Run `/termites trial lookout parent` or `/termites trial lookout second`. Look through the glass toward the underground chamber. The ready shaft, two incumbent bodies, mixed worker roles, and unmarked comb stock are **prepared**. Nurses still perform ordinary work. No new food receipt is implied by the starting stock. The rest of the arena is for later stages.
3. Observe without labels first and use `/termites trial status` to confirm identities; `-1` means no event is recorded. The camera and visit commands do not make either household advance, feed, die, or select a candidate. There are no departures in this checkpoint.

## Two ways to observe

**Hands-off.** Leave the arena untouched; never run a prepare or loss command. Follow care around the chamber and compare the two parent IDs. This small group is not above the mature reproductive threshold, so a quiet run is not a failed adult launch nor proof of the entire game cycle. Record actual visible transitions only.

**Controlled.** Before the first loss, optionally run `/termites trial lineage-prepare parent confirm`. This physically seeds one retained female and one retained male into the same verified home; it is **not** proof of paid reproductive development. Do not prepare adults for the no-suitable-pair comparison. Use `/termites trial lineage-loss parent king confirm`, or replace `king` with `queen` for the other order. Only the exact loaded incumbent receives the real loss stimulus. Allow a normal care interval to observe a survivor. Check the confirmed loss and absolute fertility deadline in status before and after saving. Then use the other role's loss command. Look for the same household with a new generation versus irreversible decline. No command guarantees successful bonding, supplies a meal, replaces a failed candidate, or chooses the outcome. Substitute `second` for `parent` only in a two-household scene.

The legacy time command never changes this scene's weather, and setup does not move global time. The plot views (`plots`, `plot-west`, `plot-east`) show only the future settlement terrain, not a flight.

## Save, reopen, reset

Save and quit normally, reopen the **same** world, and use `/termites trial visit`. Compare status with the prior snapshot; do not run setup again. Reset is destructive only within the verified disposable arena. Leave the site clear of visitors. If unknown changes, unread owners or an unloaded yard cause a refusal, keep the world for diagnosis or open a fresh copy. A household that has died out may also refuse reset if its retained-adult roster is unavailable. Reset does not preserve the active experiment. For automated fresh-process replay on **separate disposable** shards use `tools/termite-p8-royal.sh` or `tools/termite-p8-royal.ps1` with the same Gradle dependencies as the supplied handoff. The replay deliberately prepares a single unfed, already committed female young body and re-finds its exact identity across actual loss/decline, not a replacement success; the prepared-retained GameTest is a separate controlled comparison.

To replay the separate prepared-success lane, pass `king success` after a fresh run name on Unix, or `-FirstLoss king -Route success` on PowerShell. The four fresh processes record first loss, the actual pending pair, native settlement after releasing one staged hold, and a later reload of the exact living successor bodies. This checks the prepared succession handoff and persistence, not paid development or naturally occurring royal loss.
