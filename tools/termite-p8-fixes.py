#!/usr/bin/env python3
"""Exact Phase 8B checks. Dry run by default. Every attempt uses an isolated world and test server."""
import argparse
from collections import Counter
import hashlib
import os
from pathlib import Path
import re
import shutil
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[1]
MODES = ("stock-one", "stock-two", "late-one", "late-two", "cohort-one", "cohort-two", "prepared-one", "prepared-two", "free-one", "free-two")
SINGLE = {
    "female": "phase8preparedlivearenausesnativedeparture",
    "late": "stressphase8bothsexeslatesupply",
    "both": "stressphase8bothsexessurvivelanding",
    "lost": "stressphase8lostfemaledoesnotpasssmoke",
    "status": "phase8flightstatusispassive",
    "negative": "stressphase8femaleonlyandlandingloss",
    "observe": "stressphase8observefullspell",
    "family": "stressphase8continuousfamily",
    "course": "phase8repeatthreeboundedcourse",
    "excavate": "stressphase8nativeexcavationfromcontact",
    "closure": "phase8observetwoparentlaunchandclosure",
    "workload": "phase8matchedflightworkload",
    "stimulus": "phase8nativeflightopeningrefusesadverseconditions",
    "midburst": "stressphase8interruptafterlaunch",
}
# Test, stage variable suffix, checkpoint stem and stage sequence. Blocked flight forks off the cruise copy.
REPLAY = {
    "royal-success": ("phase8restoredpairacrossrestart", "ROYAL", "royal",
                      ("success-loss", "success-raising", "success-settle", "success-again")),
    "royal-king": ("phase8royallineageacrossrestart", "ROYAL", "royal", ("loss", "attempt", "again")),
    "royal-queen": ("phase8royallineageacrossrestart", "ROYAL", "royal", ("loss", "attempt", "again")),
    "flight": ("phase8nativeflightacrossrestart", "FLIGHT", "flight", ("flight", "land", "blocked-landing", "dawn")),
    "daughter": ("phase8nativedaughteracrossrestart", "DAUGHTER", "daughter", ("bind", "king-loss", "confirm")),
    "brood": ("phase8daughtercarriedbroodacrossrestart", "BROOD", "daughter-brood", ("carry", "place", "hatch")),
    "comb": ("phase8firstcombacrossrestart", "COMB", "comb", ("dormant", "pack", "again")),
    "fence": ("stressphase8resetfenceacrossrestart", "FENCE", "fence", ("save", "restore")),
    "pickup": ("stressphase8pickupreplay", "PICKUP", "pickup", ("save", "reopen")),
    "claim": ("stressphase8claimacrossrestart", "CLAIM", "claim",
              ("contact", "dig", "seal", "replace", "death")),
    "history": ("stressphase8departurehistoryacrossrestart", "HISTORY", "history", ("31", "32", "33", "again")),
    "dawn": ("phase8dawnreturnsafterwrap", "DAWN_WRAP", "dawn", ("save", "resume")),
}

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def copy_checkpoint(source, shard, stem):
    if source.is_symlink() or not source.is_dir() or any(p.is_symlink() for p in source.rglob("*")):
        raise ValueError("Missing or unsafe disposable checkpoint")
    note = f"p8-{stem}-trace." + ("txt" if stem == "royal" else "nbt")
    prior = "p8-previous-level.dat" if stem == "royal" else f"p8-{stem}-previous-level.dat"
    if not (source / note).is_file() or not (source / "level.dat").is_file():
        raise ValueError("Stage wrote no valid world and trace")
    shard.mkdir(parents=True)
    shutil.copytree(source, shard / "world")
    shutil.copy2(source / note, shard / note)
    shutil.copy2(source / "level.dat", shard / prior)
    for p in source.rglob("*"):
        if p.is_file() and sha(p) != sha(shard / "world" / p.relative_to(source)):
            raise ValueError("Checkpoint changed on copy: " + p.name)
    print("disk handoff", note, sha(shard / note), "level.dat", sha(shard / prior), flush=True)


def invoke(args, dest, name, env_updates, source=None, stem=None):
    env = {k: v for k, v in os.environ.items() if not k.startswith(("TERMITE_P", "P8_FLIGHT_"))
           and k not in ("ANTCOLONIES_MODS", "ANTCOLONIES_TESTS")}
    env.update(env_updates, ANTCOLONIES_TESTS="=" + name)
    wrapper = [str(ROOT / "gradlew.bat")] if os.name == "nt" else ["sh", "gradlew"]
    if args.gradle:
        wrapper = [args.gradle]
    cmd = wrapper + (["--offline"] if args.offline else []) + [
        "--console=plain", "-PtestShards=1", "-PtestShardsFolder=" + dest.relative_to(ROOT).as_posix(),
        "runGameTestShard1"]
    print(f"ANTCOLONIES_TESTS='={name}'", env_updates, "from", source.name if source else "empty", cmd, flush=True)
    if not args.run:
        return True
    if dest.exists() or dest.is_symlink():
        raise ValueError("Never reuse a shard")
    if source:
        folder = "world" if stem == "fence" else "checkpoint"
        copy_checkpoint(source / "1" / folder, dest / "1", stem)
    log = dest.with_suffix(".log")
    with log.open("xb") as out:
        result = subprocess.run(cmd, cwd=ROOT, env=env, stdout=out, stderr=subprocess.STDOUT)
    data = log.read_text(encoding="utf-8", errors="replace")
    named = re.findall(r"\[test-time\] (\w+) (passed|failed)", data)
    summaries = re.findall(r"All (\d+) required tests passed", data)
    selected = re.findall(r"shard (\d+/\d+): running (\d+) of (\d+) game tests", data)
    ok = (result.returncode == 0 and named == [(name, "passed")] and summaries == ["1"]
          and selected == [("1/1", "1", "1")] and "running them all" not in data)
    print(log.relative_to(ROOT), "exit", result.returncode, "named", named, "verified", ok, flush=True)
    return ok


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("lane", choices=[*SINGLE, *REPLAY, "exact"])
    p.add_argument("--mode", choices=MODES, help="Explicit comparison for observe, family or workload")
    p.add_argument("--stimulus", choices=("renewed-rain", "alarm", "foreign-cover", "lost-royal"))
    p.add_argument("--after", choices=("clear", "alarm", "lost-royal"))
    p.add_argument("--test", help="For exact: single GameTest method name")
    p.add_argument("--runs", type=int, choices=range(1, 51), default=1, metavar="N")
    p.add_argument("--gradle", help="Use installed Gradle 9.2.1 executable instead of the wrapper, e.g. for CRLF")
    p.add_argument("--offline", action="store_true")
    p.add_argument("--run", action="store_true", help="Otherwise print commands only")
    args = p.parse_args()
    if bool(args.mode) != (args.lane in ("observe", "family", "workload")):
        p.error("--mode required only for observe, family or workload")
    if args.lane == "workload" and args.mode.startswith(("stock-", "late-", "cohort-")):
        p.error("Original workload accepts prepared or free only")
    if bool(args.stimulus) != (args.lane == "stimulus"):
        p.error("--stimulus required only for stimulus")
    if bool(args.after) != (args.lane == "midburst"):
        p.error("--after required only for midburst")
    if bool(args.test) != (args.lane == "exact") or args.test and not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]*", args.test):
        p.error("--test requires one exact method name and the exact lane")
    root = ROOT / "build" / ("p8fix-" + uuid.uuid4().hex[:12])
    if args.run and (ROOT not in root.resolve().parents or root.exists() or root.is_symlink()):
        p.error("A fresh disposable build directory inside the project is required")
    outcomes = Counter()
    for attempt in range(1, args.runs + 1):
        base = root / str(attempt)
        if args.run:
            base.mkdir(parents=True)
        if args.lane in REPLAY:
            name, suffix, stem, stages = REPLAY[args.lane]
            results = {}
            for i, stage in enumerate(stages):
                forks = {"blocked-landing": "flight", "dawn": "land", "replace": "dig", "death": "dig"}
                prior = forks.get(stage, stages[i - 1] if i else None)
                if prior and not results[prior]:
                    print("BLOCKED", stage, "no verified predecessor", prior)
                    outcomes["blocked"] += 1
                    results[stage] = False
                    continue
                updates = {"TERMITE_P8_" + suffix: stage}
                if stem == "royal":
                    updates["TERMITE_P8_FIRST_LOSS"] = "queen" if args.lane == "royal-queen" else "king"
                ok = invoke(args, base / stage, name, updates, base / prior if prior else None, stem)
                results[stage] = ok
                outcomes["verified" if ok else "failed"] += 1
        else:
            updates = {}
            if args.mode:
                updates["P8_FLIGHT_WORKLOAD" if args.lane == "workload" else "P8_FLIGHT_MODE"] = args.mode
            if args.stimulus:
                updates["P8_FLIGHT_STIMULUS"] = args.stimulus
            if args.after:
                updates["P8_FLIGHT_INTERRUPT"] = args.after
            name = args.test.lower() if args.test else SINGLE[args.lane]
            ok = invoke(args, base / args.lane, name, updates)
            outcomes["verified" if ok else "failed"] += 1
    if not args.run:
        print("Dry run only. Append --run to execute in fresh disposable shards.")
        return 0
    print("Harness results, not a claim of biological success:", dict(outcomes))
    return int(bool(outcomes["failed"] or outcomes["blocked"]))


if __name__ == "__main__":
    raise SystemExit(main())
