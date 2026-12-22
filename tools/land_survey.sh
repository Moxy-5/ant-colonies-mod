#!/usr/bin/env bash
# The land survey (docs/plans/animal-lands.md, step 1): what each savanna land holds for the animals.
#
#   tools/land_survey.sh [servers] [patches a land]        (3 servers and 3 patches if not given)
#
# Each server is a headless Minecraft server in run-land-survey/<i>/ on a new normal world made from the i-th seed of
# the list below (the soaks' seeds). The mod's driver (savanna's watch/LandSurvey, on with
# -Dantcolonies.landSurvey=<patches>) finds patches of every savanna land round the spawn, makes each (17 by 17 chunks),
# counts it and lets it go. At the end tools/land_survey.py adds the servers' counts up:
# run-land-survey/land-survey-report.txt.
#
# On a busy PC, fewer at once (the same seeds, the rest after): ANTCOLONIES_AT_ONCE=2 tools/land_survey.sh 3 3
#
# How long: about 10 to 20 minutes.
set -u
cd "$(dirname "$0")/.."

servers="${1:-3}"
patches="${2:-3}"
at_once="${ANTCOLONIES_AT_ONCE:-$servers}"
SEEDS=(8675309 20261105 424242 1300 77777 31415926)
if [ "$servers" -gt "${#SEEDS[@]}" ]; then
    echo "At most ${#SEEDS[@]} servers (one per seed in the list)."
    exit 1
fi

start=$(date +%s)
rm -rf run-land-survey
mkdir -p run-land-survey
echo "Land survey: $servers servers, $patches patch(es) a land each; building (Gradle's output in run-land-survey/gradle.log)"
tasks="classes"
for i in $(seq 1 "$servers"); do
    tasks="$tasks createLandSurveyShard${i}LaunchScript"
done
if ! ./gradlew $tasks -PlandSurveyShards="$servers" -PlandSurveyPatches="$patches" > run-land-survey/gradle.log 2>&1; then
    echo "The build failed: see run-land-survey/gradle.log"
    exit 1
fi

for i in $(seq 1 "$servers"); do
    dir="run-land-survey/$i"
    mkdir -p "$dir"
    echo "eula=true" > "$dir/eula.txt"
    {
        echo "level-seed=${SEEDS[$((i - 1))]}"
        echo 'level-type=minecraft\:normal'
        echo "generate-structures=true"
        echo "online-mode=false"
        echo "server-port=$((25680 + i))"
        echo "enable-query=false"
        echo "enable-rcon=false"
        echo "view-distance=4"
        echo "simulation-distance=4"
        echo "spawn-protection=0"
        echo "max-tick-time=-1"
        echo "sync-chunk-writes=false"
        echo "motd=Ant colonies land survey $i"
    } > "$dir/server.properties"
done

tools/hang_watch.sh run-land-survey landSurveyShard "$servers" "${ANTCOLONIES_HANG_SECONDS:-600}" &
watch_pid=$!
runners=""
for i in $(seq 1 "$servers"); do
    while [ "$(jobs -rp | grep -vcx "$watch_pid")" -ge "$at_once" ]; do sleep 5; done
    (cmd //c "build\\moddev\\runLandSurveyShard$i.cmd" >> "run-land-survey/$i/console.log" 2>&1 < /dev/null; echo "  server $i: stopped") &
    runners="$runners $!"
done
wait $runners
touch run-land-survey/.watch-stop
wait $watch_pid 2>/dev/null

python tools/land_survey.py run-land-survey > run-land-survey/land-survey-report.txt
minutes=$(( ($(date +%s) - start) / 60 ))
echo "Land survey finished in ${minutes} minutes; the report: run-land-survey/land-survey-report.txt"
