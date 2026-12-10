#!/usr/bin/env bash
# The tree holes' soak (docs/plans/tree-holes.md, step 6): new land counting the tree holes, the hives in them and the
# death's-head hawk moths in them, over a few game days.
#
#   tools/hole_soak.sh [servers] [game days]        (2 servers and 4 game days if not given)
#
# Each server is a headless Minecraft server in run-hole-soak/<i>/ on a new normal world made from the i-th seed of the
# list below (the raid soak's seeds, tools/soak.sh). The mod's driver (savanna's watch/HoleSoak, on with
# -Dantcolonies.holeSoak=<days>) keeps a patch of 25 by 25 chunks loaded round the savanna spawn (or the first of a few
# places east of it with trees holding holes), runs the game flat out with no player, puts moths down by their own
# spawn rule (no player, so Minecraft spawns none), and counts each game day at 12:00, after letting the land go at 14:00
# and loading it again, and at 01:00. At the end: run-hole-soak/hole-soak-report.txt, every server's report one after
# the other; the "Looks" part of each lists anything worth a look, with where.
#
# How long: about 5 to 10 minutes a game day, plus a few minutes finding the place.
set -u
cd "$(dirname "$0")/.."

servers="${1:-2}"
days="${2:-4}"
SEEDS=(8675309 20261105 424242 1300 77777 31415926)
if [ "$servers" -gt "${#SEEDS[@]}" ]; then
    echo "At most ${#SEEDS[@]} servers (one per seed in the list)."
    exit 1
fi

start=$(date +%s)
rm -rf run-hole-soak
mkdir -p run-hole-soak
echo "Tree holes soak: $servers servers, $days game day(s) each; building (Gradle's output in run-hole-soak/gradle.log)"
tasks="classes"
for i in $(seq 1 "$servers"); do
    tasks="$tasks createHoleSoakShard${i}LaunchScript"
done
if ! ./gradlew $tasks -PholeSoakShards="$servers" -PholeSoakDays="$days" > run-hole-soak/gradle.log 2>&1; then
    echo "The build failed: see run-hole-soak/gradle.log"
    exit 1
fi

for i in $(seq 1 "$servers"); do
    dir="run-hole-soak/$i"
    mkdir -p "$dir"
    echo "eula=true" > "$dir/eula.txt"
    cat > "$dir/server.properties" <<EOF
level-seed=${SEEDS[$((i - 1))]}
level-type=minecraft\:normal
generate-structures=true
online-mode=false
server-port=$((25650 + i))
enable-query=false
enable-rcon=false
view-distance=4
simulation-distance=4
spawn-protection=0
max-tick-time=-1
sync-chunk-writes=false
motd=Ant colonies tree holes soak $i
EOF
done

tools/hang_watch.sh run-hole-soak holeSoakShard "$servers" "${ANTCOLONIES_HANG_SECONDS:-600}" &
watch_pid=$!
runners=""
for i in $(seq 1 "$servers"); do
    (cmd //c "build\\moddev\\runHoleSoakShard$i.cmd" >> "run-hole-soak/$i/console.log" 2>&1 < /dev/null; echo "  server $i: stopped") &
    runners="$runners $!"
done
wait $runners
touch run-hole-soak/.watch-stop
wait $watch_pid 2>/dev/null

report="run-hole-soak/hole-soak-report.txt"
{
    echo "Tree holes soak: $servers servers, $days game day(s) each, $(date)"
    for i in $(seq 1 "$servers"); do
        echo
        echo "=== server $i (seed ${SEEDS[$((i - 1))]}) ==="
        if [ -f "run-hole-soak/$i/hole-soak-report.txt" ]; then
            cat "run-hole-soak/$i/hole-soak-report.txt"
        else
            echo "no report (see run-hole-soak/$i/logs/latest.log); its notes so far:"
            cat "run-hole-soak/$i/hole-soak.txt" 2>/dev/null
        fi
    done
    if [ -s run-hole-soak/hangs.txt ]; then
        echo
        echo "=== hangs ==="
        cat run-hole-soak/hangs.txt
    fi
} > "$report"

minutes=$(( ($(date +%s) - start) / 60 ))
echo "Tree holes soak finished in ${minutes} minutes; the report: $report"
