#!/usr/bin/env bash
# Three separate disposable JVM runs of the same world. Never starts the player's Termites save.
set -euo pipefail
cd "$(dirname "$0")/.."
tag="${1:-comb-$(date +%Y%m%d-%H%M%S)}"
[[ "$tag" =~ ^[A-Za-z0-9_-]+$ ]] || { echo 'Choose an alphanumeric replay tag' >&2; exit 2; }
root="build/p8-comb-replay/$tag"
[[ ! -e "$root" ]] || { echo 'Choose a fresh replay tag' >&2; exit 2; }
mkdir -p "$root"
export ANTCOLONIES_TESTS='=phase8firstcombacrossrestart'
previous=''
for stage in dormant pack again; do
    export TERMITE_P8_COMB="$stage"
    dest="$root/$stage"
    log="$root/$stage.log"
    if [[ -n "$previous" ]]; then
        mkdir -p "$dest/1"
        cp -R "$previous/1/checkpoint" "$dest/1/world"
        cp "$previous/1/checkpoint/p8-comb-trace.nbt" "$dest/1/p8-comb-trace.nbt"
        cp "$previous/1/checkpoint/level.dat" "$dest/1/p8-comb-previous-level.dat"
    fi
    sh ./gradlew --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 >"$log" 2>&1 || { echo "Check $log" >&2; exit 1; }
    grep -q 'All 1 required tests passed' "$log"
    grep -F '[p8-comb-replay]' "$log"
    previous="$dest"
done
