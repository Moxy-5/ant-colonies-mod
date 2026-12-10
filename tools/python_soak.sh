#!/usr/bin/env bash
# The python hunt's soak (docs/plans/python-hunt.md, step 4): new land with warthog families in their burrows, a rock
# python put down near each of a few of them, counting how often a python finds an ambush spot on a family's way home
# and how many young it takes, over a few game days.
#
#   tools/python_soak.sh [servers] [game days]      (2 servers and 4 game days if not given)
#
# Each server is a headless Minecraft server in run-python-soak/<i>/ on a new normal world made from the i-th seed of
# the list below (the raid soak's seeds, tools/soak.sh). The mod's driver (savanna's watch/PythonSoak, on with
# -Dantcolonies.pythonSoak=<days>) counts a patch of 17 by 17 chunks (23 by 23 kept loaded, BUGS 646) round the first of a few places east of the
# spawn with warthog families, puts a python down by its own spawn rule near each of the first 4 families (no player, so
# Minecraft spawns none), runs the game flat out and counts at 6:00 and 19:00 each game day. At the end:
# run-python-soak/python-soak-report.txt, every server's report one after the other.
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
rm -rf run-python-soak
mkdir -p run-python-soak
echo "Python hunt soak: $servers servers, $days game day(s) each; building (Gradle's output in run-python-soak/gradle.log)"
tasks="classes"
for i in $(seq 1 "$servers"); do
    tasks="$tasks createPythonSoakShard${i}LaunchScript"
done
if ! ./gradlew $tasks -PpythonSoakShards="$servers" -PpythonSoakDays="$days" > run-python-soak/gradle.log 2>&1; then
    echo "The build failed: see run-python-soak/gradle.log"
    exit 1
fi

for i in $(seq 1 "$servers"); do
    dir="run-python-soak/$i"
    mkdir -p "$dir"
    echo "eula=true" > "$dir/eula.txt"
    cat > "$dir/server.properties" <<EOF
level-seed=${SEEDS[$((i - 1))]}
level-type=minecraft\:normal
generate-structures=true
online-mode=false
server-port=$((25670 + i))
enable-query=false
enable-rcon=false
view-distance=4
simulation-distance=4
spawn-protection=0
max-tick-time=-1
sync-chunk-writes=false
motd=Ant colonies python hunt soak $i
EOF
done

tools/hang_watch.sh run-python-soak pythonSoakShard "$servers" "${ANTCOLONIES_HANG_SECONDS:-600}" &
watch_pid=$!
runners=""
for i in $(seq 1 "$servers"); do
    (cmd //c "build\\moddev\\runPythonSoakShard$i.cmd" >> "run-python-soak/$i/console.log" 2>&1 < /dev/null; echo "  server $i: stopped") &
    runners="$runners $!"
done
wait $runners
touch run-python-soak/.watch-stop
wait $watch_pid 2>/dev/null

report="run-python-soak/python-soak-report.txt"
{
    echo "Python hunt soak: $servers servers, $days game day(s) each, $(date)"
    for i in $(seq 1 "$servers"); do
        echo
        echo "=== server $i (seed ${SEEDS[$((i - 1))]}) ==="
        if [ -f "run-python-soak/$i/python-soak-report.txt" ]; then
            cat "run-python-soak/$i/python-soak-report.txt"
        else
            echo "no report (see run-python-soak/$i/logs/latest.log); its notes so far:"
            cat "run-python-soak/$i/python-soak.txt" 2>/dev/null
        fi
    done
    if [ -s run-python-soak/hangs.txt ]; then
        echo
        echo "=== hangs ==="
        cat run-python-soak/hangs.txt
    fi
} > "$report"

minutes=$(( ($(date +%s) - start) / 60 ))
echo "Python hunt soak finished in ${minutes} minutes; the report: $report"
