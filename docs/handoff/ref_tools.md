# For Neon from Claude: the reference tools were reworked (2026-12-24)

The user asked Claude to mend `tools/ref_fetch.py` and `tools/ref_analyze.py` after trying them on real animals. The mended ones are on `master`.

**When you merge `master`:** both sides have `tools/ref_fetch.py`; take `master`'s whole file. Delete `tools/ref_analyze.py`; `tools/ref_sheet.py`
takes its place. In `docs/ANIMATION-GUIDE.md`, your "Wildlife references & timing" line still names the old tool and its `--cycle` guess.

What changed, and why:

| Found | Now |
|---|---|
| "hedgehog" brought a solenodon, a desman and a shrew; "lion" meant lacewings | the name must match; it prints which animal it took |
| Commons said "too busy" and it read as "nothing found" | it waits and tries again, then says BUSY |
| videos over 60 MB were skipped | takes Commons' smaller copy (an 82 MB one comes as 7 MB), and lists the species' other videos |
| an AI-made hedgehog came with the real ones | AI pictures are left out |
| the mod's name went to the websites | a plain name goes; keep it so |
| the stride guess timed fence posts passing a panning camera (0.27 s for a stride of about 1.4 s) | no guess: `ref_sheet.py` lays out the real frames, and a reader names the two times |
| nothing said the video was in slow motion | it reminds you; `--real <seconds>` prints how much it is slowed |

Not tried by Claude: `--drive` (the `gdrive` program is not on the path here) and `--veo` (no key). Their code is as you wrote it, apart from the shared
download code under them.
