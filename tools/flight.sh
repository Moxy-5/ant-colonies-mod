#!/usr/bin/env bash
# The flight run (savanna loading, round 2, docs/plans/savanna-loading-2.md): how quickly new land loads and whether the
# game freezes while a player flies over it.
#
#   tools/flight.sh [seed] [seconds] [old]
#
# A headless server makes a new normal world from the seed (8675309 if not given) in run-flight/ (the savanna spawn
# search included), then a pretend player flies east from the spawn at creative flying speed for the seconds given (120)
# with view distance 12, as the user plays. "old" wires the land the old way (the same land, slower), for a before and
# after on the same land. The report: run-flight/flight-report.txt (stalls and where they were, how much of the land in
# view was made each second, the server's tick time); the spawn search's time is the "[savanna spawn]" line and the
# new-land work the "[perf]" lines in run-flight/logs/latest.log.
set -u
cd "$(dirname "$0")/.."
seed="${1:-8675309}"
seconds="${2:-120}"
old="${3:-}"
rm -rf run-flight
mkdir -p run-flight
# FLIGHT_WORLD=<folder>: start in a copy of this world (a run-flight/world kept from before) in place of making a new one,
# so that a before and an after have the same land and the same animals.
[ -n "${FLIGHT_WORLD:-}" ] && cp -r "$FLIGHT_WORLD" run-flight/world
echo "eula=true" > run-flight/eula.txt
cat > run-flight/server.properties <<PROPS
level-seed=$seed
level-type=minecraft\:normal
generate-structures=true
online-mode=false
server-port=${FLIGHT_PORT:-25690}
enable-query=false
enable-rcon=false
view-distance=12
simulation-distance=12
spawn-protection=0
max-tick-time=-1
sync-chunk-writes=false
motd=Ant colonies flight
PROPS
# FLIGHT_PORT=n: another door than 25690, for two flights at once (a land check does not mind company; a timing does)
extra=""
[ "$old" = "old" ] && extra="-PflightOld"
# "stand" (far colonies' speed, docs/plans/far-colonies-speed.md): in place of flying, the pretend player stands at the
# colony nearest the spawn for the seconds given once the land in view is made and the far colonies have gone over to
# numbers; the report is the stopwatch (/antcolonies perf) averaged over that time, split by near and far colonies.
[ "$old" = "stand" ] && extra="-PflightStand"
# "visits" (tick spikes, the coming-back tick): the stand, but while measuring the pretend player leaves the colony for
# 40 s and comes back for 20 s, over and over; each return's worst tick is a "[flight] visit" line in the log and report.
[ "$old" = "visits" ] && extra="-PflightVisits"
# The stand with FLIGHT_PLAYER=1: a real player (its screen thrown away) stands at the spawn, or at FLIGHT_FROM, view
# FLIGHT_VIEW, simulation 20: animals spawn, grass grows and everything is sent, as in a game. FLIGHT_PARTS=1: the report
# also says what the tick is made of (each kind of animal, the spawner...). FLIGHT_SETTLE=s: the wait before measuring (100).
[ -n "${FLIGHT_PLAYER:-}" ] && extra="$extra -PflightPlayer"
[ -n "${FLIGHT_PARTS:-}" ] && extra="$extra -PflightParts"
# FLIGHT_AB=1: the speed-ups of com.antcolonies.speed switched in and out in turn in one run, each one's mean tick in the report.
[ -n "${FLIGHT_AB:-}" ] && extra="$extra -PflightAb"
[ -n "${FLIGHT_SETTLE:-}" ] && extra="$extra -PflightSettle=$FLIGHT_SETTLE"
# FLIGHT_PROFILE=1: Java's flight recorder on (run-flight/flight.jfr; python tools/film_profile.py server).
[ -n "${FLIGHT_PROFILE:-}" ] && extra="$extra -PflightProfile"
# FLIGHT_FROM=x,z (or a land's name, as antcolonies:rocky_steppe, or a tag of structures, as #minecraft:village: the nearest one): fly east from there in place of the spawn (to look over a place a player reported; the world is
# kept in run-flight/world for tools that read its region files).
[ -n "${FLIGHT_FROM:-}" ] && extra="$extra -PflightFrom=$FLIGHT_FROM"
# FLIGHT_VIEW=16 FLIGHT_SPEED=22: the pretend player's view distance and speed (12 and 10.9); a view and speed the
# builder cannot keep up with measure how many chunks a second it makes ("New chunks made" in the report).
[ -n "${FLIGHT_VIEW:-}" ] && extra="$extra -PflightView=$FLIGHT_VIEW"
[ -n "${FLIGHT_SPEED:-}" ] && extra="$extra -PflightSpeed=$FLIGHT_SPEED"
# FLIGHT_MODS=, : the framework alone (Minecraft's own land), to compare with; FLIGHT_TICKETS=n: n chunks in the making at once in place of Minecraft's 4;
# FLIGHT_SURFACE=lane: the surface step on Minecraft's one lane again (worldgen/SurfaceAside), to compare
[ -n "${FLIGHT_MODS:-}" ] && extra="$extra -PspeciesMods=$FLIGHT_MODS"
[ -n "${FLIGHT_TICKETS:-}" ] && extra="$extra -PflightTickets=$FLIGHT_TICKETS"
[ -n "${FLIGHT_SURFACE:-}" ] && extra="$extra -PflightSurface=$FLIGHT_SURFACE"
# FLIGHT_SECTIONS=off: chunks saved Minecraft's own way; =check: both ways, compared, with the time of each in the log
# ("[sections]" lines; worldgen/QuickSections)
[ -n "${FLIGHT_SECTIONS:-}" ] && extra="$extra -PflightSections=$FLIGHT_SECTIONS"
# FLIGHT_SURFACE_CHECK=side: a square of side by side chunks made only to their surface and summed into
# run-flight/surface-check.txt (two runs' files compared prove the surface comes out the same block for block)
[ -n "${FLIGHT_SURFACE_CHECK:-}" ] && extra="$extra -PflightSurfaceCheck=$FLIGHT_SURFACE_CHECK"
# FLIGHT_LAND_CHECK=side: a square of side by side chunks from FLIGHT_FROM made whole in a fixed order and summed into
# run-flight/land-check.txt (two runs' files compared prove all of the land comes out the same); its cost a chunk is the
# "land check" line in run-flight/logs/latest.log
[ -n "${FLIGHT_LAND_CHECK:-}" ] && extra="$extra -PflightLandCheck=$FLIGHT_LAND_CHECK"
# (FLIGHT_LAND_OF=minecraft:the_nether: another dimension's land checked)
[ -n "${FLIGHT_LAND_OF:-}" ] && extra="$extra -PflightLandOf=$FLIGHT_LAND_OF"
echo "Flight: seed $seed, $seconds s${old:+, $old}; Gradle's output in run-flight/gradle.log"
./gradlew runFlight -PflightSeconds="$seconds" $extra > run-flight/gradle.log 2>&1
grep -h "\[savanna spawn\]\|land check:\|Preparing spawn area: 100\|Time elapsed\|Done (" run-flight/logs/latest.log | sed 's/^.*: \[/[/' | head -5
grep -v ' s: x ' run-flight/flight-report.txt 2>/dev/null || echo "no report: see run-flight/logs/latest.log"
