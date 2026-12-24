#!/usr/bin/env bash
# The wildlife count: how often the big animals hunt, kill, are born and die, over several game days of new land.
#
#   tools/wild_soak.sh [servers] [game days] [lands]      (3 servers and 6 game days if not given)
#
# lands: which the servers keep a patch of, in turn: plains (the gold plains: lions, a cheetah), woodland (lions), flats (the
# deadwood flats: hyenas, vultures); all three if not given. For one land alone: tools/wild_soak.sh 1 6 flats
#
# Each server is a headless Minecraft server in run-wild-soak/<i>/ on a new normal world; a land always gets the same seeds, so
# two counts of it are of the same place (savanna's watch/WildSoak, on with -Dantcolonies.wildSoak=<days>). At the end:
# run-wild-soak/wild-soak-report.txt, every server's report one after the other, and one table of all the hunters last.
set -u
cd "$(dirname "$0")/.."

servers="${1:-3}"
days="${2:-6}"
IFS=, read -r -a lands <<< "${3:-plains,woodland,flats}"
# each server's land and seed (a land's first server its first seed, its second the second)
LAND_IDS=() SEEDS=()
for i in $(seq 0 $((servers - 1))); do
    round=$((i / ${#lands[@]}))
    case "${lands[$((i % ${#lands[@]}))]}" in
        plains) id=antcolonies:dry_savanna; seeds=(8675309 1300) ;;
        woodland) id=minecraft:savanna; seeds=(20261105 77777) ;;
        flats) id=antcolonies:deadwood_flats; seeds=(424242 31415926) ;;
        *) echo "The lands are plains, woodland and flats."; exit 1 ;;
    esac
    if [ "$round" -ge "${#seeds[@]}" ]; then
        echo "At most ${#seeds[@]} servers a land (one per seed in its list)."
        exit 1
    fi
    LAND_IDS+=("$id")
    SEEDS+=("${seeds[$round]}")
done
# (each copy of the project its own ports, so two of them can count at the same time)
port=$((26000 + $(pwd | cksum | cut -d' ' -f1) % 2000 * 10))

start=$(date +%s)
rm -rf run-wild-soak
mkdir -p run-wild-soak
echo "Wildlife count: $servers servers, $days game day(s) each; building (Gradle's output in run-wild-soak/gradle.log)"
tasks="classes"
for i in $(seq 1 "$servers"); do
    tasks="$tasks createWildSoakShard${i}LaunchScript"
done
if ! ./gradlew $tasks -PwildSoakShards="$servers" -PwildSoakDays="$days" -PwildSoakLands="$(IFS=,; echo "${LAND_IDS[*]}")" > run-wild-soak/gradle.log 2>&1; then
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
server-port=$((port + i))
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

tools/hang_watch.sh run-wild-soak wildSoakShard "$servers" "${ANTCOLONIES_HANG_SECONDS:-1800}" &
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
minutes=$(( ($(date +%s) - start) / 60 ))
{
    echo "Wildlife count: $servers servers, $days game day(s) each, $(date), ${minutes} minutes in all; $(git log -1 --format='%h %s')"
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
    echo
    echo "=== ALL THE HUNTERS ==="
    echo "  land            hunter            hunts   a day   no kill  kills   a day   hunters, start -> end"
    for i in $(seq 1 "$servers"); do
        [ -f "run-wild-soak/$i/wild-soak-report.txt" ] || echo "  server $i STOPPED EARLY; as far as it came:"
        cat "run-wild-soak/$i/wild-soak-table.txt" 2>/dev/null || echo "  server $i: no table (not a day run)"
    done
    if [ -s run-wild-soak/hangs.txt ]; then
        echo
        echo "=== hangs ==="
        cat run-wild-soak/hangs.txt
    fi
} > "$report"

sed -n '/=== ALL THE HUNTERS ===/,$p' "$report"
echo "Wildlife count finished in ${minutes} minutes; the report: $report"
