"""The land survey's tables (docs/plans/animal-lands.md, step 1).

    python tools/land_survey.py run-land-survey

Adds up every server's land-survey.tsv (written by savanna's watch/LandSurvey; tools/land_survey.sh runs both) and
prints, a land a column: how much of it was counted, its ground, grass, cover, shade and water, the bees' flowers, every
structure start and every laid animal to a square of 1,000 by 1,000 blocks, the share of its ground each kind of the land
spawner's may spawn on, and the flowers and the next tree round its trees and hives.
"""
import glob
import os
import statistics
import sys

LANDS = [("minecraft:savanna", "woodland"), ("antcolonies:open_woodland", "open wood"), ("antcolonies:savanna_floodplain", "floodplain"),
         ("antcolonies:dry_savanna", "gold plains"), ("antcolonies:deadwood_flats", "flats"), ("antcolonies:red_thornveld", "thornveld"),
         ("antcolonies:rocky_steppe", "steppe"), ("antcolonies:savanna_river", "river"), ("antcolonies:steppe_river", "steppe river")]


def main(folder):
    sums, lists, files = {}, {}, sorted(glob.glob(os.path.join(folder, "*", "land-survey.tsv")))
    for f in files:
        for line in open(f, encoding="utf-8"):
            land, what, value = line.rstrip("\n").split("\t")
            if " " in value or what.startswith(("flower points round", "next tree", "hive flower")):
                lists.setdefault((land, what), []).extend(int(v) for v in value.split())
            else:
                sums[(land, what)] = sums.get((land, what), 0) + int(value)
    lands = [(k, n) for k, n in LANDS if sums.get((k, "columns"), 0) > 0]
    if not lands:
        print("No counts in", folder)
        return
    done = len(glob.glob(os.path.join(folder, "*", "land-survey-done")))
    print("Land survey: %d of %d servers finished" % (done, len(files)))
    width = 13

    def row(name, cells):
        print("%-34s" % name[:34] + "".join("%*s" % (width, c) for c in cells))

    def n(land, what):
        return sums.get((land, what), 0)

    def share(what, of="land"):
        cells = []
        for k, _ in lands:
            base = n(k, "columns") - n(k, "water") if of == "land" else n(k, of)
            cells.append("-" if base == 0 else "%.1f%%" % (100.0 * n(k, what) / base))
        return cells

    def per_km(what):
        return ["-" if n(k, "columns") == 0 else ("%.1f" % (1e6 * n(k, what) / n(k, "columns"))) for k, _ in lands]

    row("", [name for _, name in lands])
    row("patches", [str(n(k, "patches")) if n(k, "patches") else "-" for k, _ in lands])
    row("counted, in 1,000 x 1,000 squares", ["%.2f" % (n(k, "columns") / 1e6) for k, _ in lands])
    print("\nGround (share of the land; water: of everything)")
    row("water", ["%.1f%%" % (100.0 * n(k, "water") / n(k, "columns")) for k, _ in lands])
    for what in ("turf", "earth", "mud", "sand"):
        row(what + (" a land animal may spawn on" if what == "earth" else ""), share(what))
    print("\nGrass, cover and shade (share of the land)")
    for what in ("fresh grass", "gold grass", "insect cover", "hare cover", "shade"):
        row(what, share(what))
    print("\nHow far the land lies from water (share of the land asked)")
    for what in ("water within 32", "water within 64", "water within 96", "water further than 96"):
        row(what, share(what, "water asked"))
    print("\nTo a square of 1,000 by 1,000 blocks")
    for what in ("flower points", "fruit", "rotting wood", "hives"):
        row(what, per_km(what))
    for prefix, title in (("structure: ", "Structure starts"), ("animal: ", "Animals laid with the land")):
        print("\n" + title + " to a square of 1,000 by 1,000 blocks")
        for what in sorted({w for (_, w) in sums if w.startswith(prefix)}):
            row(what[len(prefix):], per_km(what))
    print("\nGround the land spawner may use (share of the spots asked; the animal's own rule, in the morning)")
    for what in sorted({w for (_, w) in sums if w.startswith("spots: ")}):
        row(what[7:], share(what, "spots asked"))
    print("\nRound the trees and the hives (lowest / middle / highest, and how many; next tree 999: none within 120)")
    for what in sorted({w for (_, w) in lists}):
        cells = []
        for k, _ in lands:
            v = sorted(lists.get((k, what), []))
            cells.append("-" if not v else "%d/%d/%d n%d" % (v[0], statistics.median(v), v[-1], len(v)))
        print("%-34s" % what[:34] + "".join("%*s" % (width + 4, c) for c in cells))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "run-land-survey")
