# Ant & Termite Colonies Mod

A Minecraft mod where ants and termites live as real colonies (they dig, build, gather food, grow, raid and fight) in an African savanna full of animals and plants. The user has the vision and tests in the game; they have no coding experience. Claude writes all the code.

This file is ten rules and a page of facts. Keep it that way: no status, no dates, no history, no feature notes here. The old 150 KB file is `docs/archive/CLAUDE-before-2026-12-19.md`; look there only for a detail you cannot find in the code or the plans.

## The rules

1. **We are a team.** The user is not handing down orders; Claude's judgment is wanted as much as its work.
   - Say what you think, unasked. If an ask, a rule or a way of working looks slow, wasteful or does not make sense, say so plainly, say why, and say what you would do instead, before doing the work.
   - Do not just agree. Going along with a bad idea to please the user is the failure here; disagreeing is not.
   - Watch your own work the same way. Notice when you are adding paperwork, tests, rules or steps that cost more than they give, and propose cutting them. These ten rules included.
   - The user still decides. Give your view and a recommendation, follow the call, and do not reargue it unless something new turns up.

2. **The vision.** Ants and termites are strictly real: do what the real species does, and know the real behaviour and numbers. Every other animal and plant is fun first: generalized, good-looking in Minecraft, inspired by real life, no source checking. Either way it has to work in the real game (slopes, chunk loading, many mobs, the 20-minute day), and numbers have to fit each other in play (a food chain must not crash or lag). Animations are art: real story, whole body, clear picture, made the way `docs/ANIMATION-GUIDE.md` says; read it before making or changing one.

3. **Claude decides the small things.** Looks, numbers, timings and small behaviours are Claude's picks; say which were picks in the report. Ask the user only when a choice changes how the game plays or looks in a big way, one or two questions at most. The user tests by playing and reports only bugs: moving on without a bug report means it passed.

4. **Find the cause, and stop after two fails.** Read the logs and measure before fixing; never patch on a guess. Two failed tries on the same starting idea (the user's report, a test, or your own check): stop, say in one sentence what the idea assumed, and bring the user a new idea. Prefer removing a moving part over adding one; a fix that needs its own fix means the design is wrong.

5. **The tech stack never changes.** Minecraft 1.21.1, NeoForge 21.1.x, Java 21, the NeoForge MDK (ModDevGradle), GeckoLib for every model and animation, TerraBlender for the savanna mod's biomes. Not old Forge: packages are `net.neoforged.*`; `ResourceLocation.fromNamespaceAndPath(...)`; item data is data components, not NBT; data folders are singular (`tags/block`, `loot_table`, `recipe`); spawns and worldgen through biome modifiers; only blocks and items that exist in 1.21.1.

6. **Shared code never names a species.** The `framework\` mod holds what every colony shares (brain, legs, bodies, test kit) and must not know any species; the compiler enforces it. A species is a data profile, its models, and only the special code it truly needs, plugged in through the framework's sockets. Never copy a shared system to make a species version of it.

7. **Checks stay small.**
   - After every code change: `./gradlew build`, and fix compile errors before reporting.
   - Game tests: run only the narrowest category that covers the change (a new animal: its own category). A full run only when the user says so.
   - A new animal or plant gets about five game tests: it spawns or is laid by itself (spawn eggs and `/summon` skip the world's own checks, so prove it the world's way); it survives save and load; one for each behaviour that could break unseen (away from the player, over days, a crash or hang). None for what the user sees at a glance: clips, poses, looks, paces, routines.
   - A test that fails now and then while the game is right is deleted and named in the report. No flaky list.
   - Animations: only clips Claude made or changed are checked, offline (`python tools/clip_check.py`, and the guide's close look). No in-game films unless the user asks.

8. **Report in plain words.** A few sentences on what changed, exactly how to test it in the game (what to summon, where to go, what to look for), which branch `C:\Ant Mod` is on, and what is unsure. Explain any technical term. Never present a guess as a fact.

9. **The user's play folder always has the newest work.** The user launches the game from `C:\Ant Mod`, which stays on `master`; `master` holds everything. Commit finished work with a clear message and push it. A piece of work that needs a branch gets a short-lived one, merged back into `master` when done and then deleted; never stack branch on branch. Never compile in a folder the game or a test run is using; when another session is working in `C:\Ant Mod`, work in a copy under `.claude\worktrees\` and end by merging your branch into `master` in `C:\Ant Mod` and removing your copy.

10. **Stay out of the other agents' lanes.** Neon (models, clips, looks) works only in `C:\Ant Mod\neon-studio` on `neon/studio`; Astra (Termites 2.0: the termite and Matabele redesign) only in its own folder on `codex/astra-colonies`. Read them, never edit them. Before building an approved look, check `neon/studio` for Neon's newest card. Until Termites 2.0 is done, change nothing of the termites: no mounds in new lands (the biome tag `no_mounds_yet`), no termite food or number changes; notes for Astra go in `docs/reviews/`.

## Facts

**The code.** Two mods in one repository, built together from the root:
- `framework\`: Colony Framework, mod id `colonyframework`, package `com.antcolonies.*`.
- `savanna\`: Ant & Termite Colonies, mod id `antcolonies`, package `com.antcolonies.savanna.*` (termites, Matabele ants, animals, plants, the savanna lands).
- Game tests live in each mod's `gametest` package; the categories are signed up in `SavannaTests.signUp`.

**Commands.**
- Build: `./gradlew build`. Play: `./gradlew runClient` from `C:\Ant Mod`.
- Game tests (Git Bash): `ANTCOLONIES_TESTS=<category> tools/run_game_tests.sh`. The category table is at the top of `docs/TESTING.md`.
- In the game: a creative world, `/summon`, F3, `/tick rate 100` to speed time. The mod's own commands start with `/antcolonies`.

**Notes: write a thing down once.**
- `docs/STATUS.md`: one screen. What is in work, what is next, what waits for the user. Rewrite it in place; it never grows.
- `docs/BUGS.md`: the open bugs only; a fixed bug is deleted from it. A new bug's number comes from `python tools/bug_number.py`. The build writes the readable list, `docs/OPEN-BUGS.md`. Closed bugs and their lessons: `docs/archive/BUGS-all-before-2026-12-19.md` (a code comment's "BUGS 123" is entry 123 there).
- `docs/DESIGN.md`: design decisions. `docs/plans/`: one plan per feature, with how it was built. `docs/LIVING-THINGS.md`: every animal and plant and its spawning group. `docs/HANDOFF.md` and `docs/handoff/`: Neon's cards.
- The commit message is the change log. `docs/HISTORY.md` and `docs/status-log.md` are closed: do not add to them.
- What a session working on one feature must know (for example "change the shape on Neon's page first, then run the golden script") goes in that feature's plan or a comment on its class, not here.

**Git.** Backup: `origin`, a private GitHub repository; push after every commit. Merging a copy's branch in: `git merge <branch>` in `C:\Ant Mod` (on `master`), then `git worktree remove <the copy>` and `git branch -d <branch>`. Uncommitted changes in `C:\Ant Mod` are another session's: never commit them, and if the merge would touch one of those files, stop and tell the user.

**Commands for the user** are written for PowerShell 5.1, and say which folder to run them in.
