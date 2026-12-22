#!/usr/bin/env bash
# Exact one-test process replay. Fresh disposable directories; never use the owner's sandbox save.
set -euo pipefail
cd "$(dirname "$0")/.."
name="${1:-royal-$(date +%Y%m%d-%H%M%S)}"
order="${2:-king}"
route="${3:-decline}"
[[ "$name" =~ ^[A-Za-z0-9_-]+$ && "$order" =~ ^(king|queen)$ && "$route" =~ ^(decline|success)$ ]]     || { echo "Usage: $0 [fresh-tag] [king|queen] [decline|success (king-first)]" >&2; exit 2; }
if [[ "$route" == success ]]; then
    [[ "$order" == king ]] || { echo "The controlled success lane is king-first." >&2; exit 2; }
    test=phase8restoredpairacrossrestart
    stages=(success-loss success-raising success-settle success-again)
else
    test=phase8royallineageacrossrestart
    stages=(loss attempt again)
fi
root="build/p8-royal-replay/$name"
[[ ! -e "$root" ]] || { echo "Choose a fresh replay tag" >&2; exit 2; }
mkdir -p "$root"
export ANTCOLONIES_TESTS="=$test" TERMITE_P8_FIRST_LOSS="$order"
previous=""
for stage in "${stages[@]}"; do
    export TERMITE_P8_ROYAL="$stage"
    dest="$root/$stage"
    log="$root/$stage.log"
    if [[ -n "$previous" ]]; then
        mkdir -p "$dest/1"
        cp -R "$previous/1/checkpoint" "$dest/1/world"
        cp "$previous/1/checkpoint/p8-royal-trace.txt" "$dest/1/p8-royal-trace.txt"
        cp "$previous/1/checkpoint/level.dat" "$dest/1/p8-previous-level.dat"
    fi
    sh ./gradlew --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 >"$log" 2>&1 || { echo "Check $log" >&2; exit 1; }
    grep -q "$test passed" "$log"
    grep -q 'All 1 required tests passed' "$log"
    grep -F '[p8-royal]' "$log"
    previous="$dest"
done
