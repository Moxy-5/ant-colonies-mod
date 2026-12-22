#!/usr/bin/env bash
# Build an exact new GameTest JVM per stage. Never point these tests at a player's world.
# Usage: bash tools/termite-p8-replay.sh daughter|flight [fresh-tag]
set -euo pipefail
cd "$(dirname "$0")/.."
lane="${1:-}"
name="${2:-$(date +%Y%m%d-%H%M%S)}"
[[ "$lane" =~ ^(daughter|flight)$ && "$name" =~ ^[A-Za-z0-9_-]+$ && "$#" -le 2 ]] || {
    echo "Usage: $0 daughter|flight [fresh-tag]" >&2; exit 2;
}
root="build/p8-$lane-replay/$name"
[[ ! -e "$root" && ! -L "$root" ]] || { echo "Choose a fresh replay tag." >&2; exit 2; }
mkdir -p "$root"
unset TERMITE_P8_DAUGHTER TERMITE_P8_FLIGHT TERMITE_P8_ROYAL TERMITE_P8_FIRST_LOSS
test="phase8native${lane}acrossrestart"
trace="p8-$lane-trace.nbt"
previousLevel="p8-$lane-previous-level.dat"
marker="[p8-$lane-replay]"
export ANTCOLONIES_TESTS="=$test"

run_stage() {
    local stage="$1" prior="${2:-}" dest="$root/$1" log="$root/$1.log"
    mkdir -p "$dest/1" || return 1
    if [[ -n "$prior" ]]; then
        [[ -s "$prior/level.dat" && -s "$prior/$trace" ]] || {
            echo "No actual world checkpoint at $prior" >&2; return 1;
        }
        cp -R "$prior" "$dest/1/world" &&
        cp "$prior/$trace" "$dest/1/$trace" &&
        cp "$prior/level.dat" "$dest/1/$previousLevel" &&
        cmp -s "$dest/1/world/level.dat" "$dest/1/$previousLevel" || return 1
    fi
    if [[ "$lane" == daughter ]]; then
        export TERMITE_P8_DAUGHTER="$stage"
    else
        export TERMITE_P8_FLIGHT="$stage"
    fi
    if ! sh ./gradlew --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 >"$log" 2>&1 ||
        ! grep -Fq "$test passed" "$log" || ! grep -Fq 'All 1 required tests passed' "$log" ||
        ! grep -F "$marker" "$log"; then
        echo "Stage $stage did not verify. Check $log" >&2
        return 1
    fi
}

if [[ "$lane" == daughter ]]; then
    run_stage bind
    run_stage king-loss "$root/bind/1/checkpoint"
    run_stage confirm "$root/king-loss/1/checkpoint"
else
    run_stage flight
    landing=0 blocked=0 dawn=0
    run_stage land "$root/flight/1/checkpoint" || landing=$?
    run_stage blocked-landing "$root/flight/1/checkpoint" || blocked=$?
    if [[ "$landing" == 0 ]]; then
        run_stage dawn "$root/land/1/checkpoint" || dawn=$?
    else
        echo "Dawn not run: no verified landing checkpoint." >&2
        dawn=1
    fi
    printf 'Ordinary landing exit=%s; blocked landing exit=%s; dawn exit=%s\n' "$landing" "$blocked" "$dawn"
    [[ "$landing" == 0 && "$blocked" == 0 && "$dawn" == 0 ]] || exit 1
fi
echo "Verified $lane replay. World checkpoints and logs: $root"
