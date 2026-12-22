#!/usr/bin/env bash
# The wildlife count: how often the big animals hunt, kill, are born and die, over several game days of new land.
#
#   tools/wild_soak.sh [servers] [game days] [hungry]      (4 servers and 6 game days if not given)
#
# "hungry": the prides are kept hungry, so every dusk and dawn is a hunt to be timed (a day or two is enough).
#
# Each server is a headless Minecraft server in run-wild-soak/<i>/ on a new normal world made from the i-th seed below; odd
# ones keep a patch of the gold plains, even ones of the woodland (savanna's watch/WildSoak, on with
# -Dantcolonies.wildSoak=<days>). At the end: run-wild-soak/wild-soak-report.txt, every server's report one after the other.
set -u
cd "$(dirname "$0")/.."

servers="${1:-4}"
days="${2:-6}"
hungry=false
[ "${3:-}" = hungry ] && hungry=true
SEEDS=(8675309 20261105 424242 1300 77777 31415926)
if [ "$servers" -gt "${#SEEDS[@]}" ]; then
    echo "At most ${#SEEDS[@]} servers (one per seed in the list)."
    exit 1
fi

start=$(date +%s)
rm -rf run-wild-soak
mkdir -p run-wild-soak
echo "Wildlife count: $servers servers, $days game day(s) each; building (Gradle's output in run-wild-soak/gradle.log)"
tasks="classes"
for i in $(seq 1 "$servers"); do
    tasks="$tasks createWildSoakShard${i}LaunchScript"
done
if ! ./gradlew $tasks -PwildSoakShards="$servers" -PwildSoakDays="$days" -PwildSoakHungry="$hungry" > run-wild-soak/gradle.log 2>&1; then
    echo "The build failed: see run-wild-soak/gradle.log"
    exit 1
fi

for i in $(seq 1 "$servers"); do
    dir="run-wild-soak/$i"
    mkdir -p "$dir"
    echo "eula=true" > "$dir/eula.txt"
    cat > "$dir/server.properties" <<EOF
level-seed=${SEEDS[$((i - 1))]}
level-type=minecraft\:normal
generate-structures=true
online-mode=false
server-port=$((25690 + i))
enable-query=false
enable-rcon=false
view-distance=4
simulation-distance=4
spawn-protection=0
max-tick-time=-1
sync-chunk-writes=false
motd=Ant colonies wildlife count $i
EOF
done

tools/hang_watch.sh run-wild-soak wildSoakShard "$servers" "${ANTCOLONIES_HANG_SECONDS:-600}" &
watch_pid=$!
runners=""
for i in $(seq 1 "$servers"); do
    (cmd //c "build\\moddev\\runWildSoakShard$i.cmd" >> "run-wild-soak/$i/console.log" 2>&1 < /dev/null; echo "  server $i: stopped") &
    runners="$runners $!"
done
wait $runners
touch run-wild-soak/.watch-stop
wait $watch_pid 2>/dev/null

report="run-wild-soak/wild-soak-report.txt"
{
    echo "Wildlife count: $servers servers, $days game day(s) each, $(date)"
    for i in $(seq 1 "$servers"); do
        echo
        echo "=== server $i (seed ${SEEDS[$((i - 1))]}) ==="
        if [ -f "run-wild-soak/$i/wild-soak-report.txt" ]; then
            cat "run-wild-soak/$i/wild-soak-report.txt"
        else
            echo "no report (see run-wild-soak/$i/logs/latest.log); its notes so far:"
            cat "run-wild-soak/$i/wild-soak.txt" 2>/dev/null
        fi
    done
    if [ -s run-wild-soak/hangs.txt ]; then
        echo
        echo "=== hangs ==="
        cat run-wild-soak/hangs.txt
    fi
} > "$report"

minutes=$(( ($(date +%s) - start) / 60 ))
echo "Wildlife count finished in ${minutes} minutes; the report: $report"
