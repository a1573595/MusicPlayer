#!/bin/sh
# The system ends the process while the player is in the background; coming back through the recent apps
# restores the player, and the songs load again.
# Needs the app and the test songs.
# Usage: android-process-death.sh <serial> <output folder>
set -eu

serial=${1:?serial}
out=${2:?output folder}
. "$(dirname "$0")/lib.sh"

flow start process_death_start.yaml
before=$(sh_ pidof $app | tr -d '\r')
sh_ input keyevent KEYCODE_HOME
sleep 3
sh_ am kill $app
sleep 1
[ -z "$(sh_ pidof $app | tr -d '\r')" ] || fail "the process is still alive"
# Twice: opens the recent apps, then the last one of them.
sh_ input keyevent KEYCODE_APP_SWITCH
sleep 2
sh_ input keyevent KEYCODE_APP_SWITCH
flow restored process_death_check.yaml
after=$(sh_ pidof $app | tr -d '\r')
[ -n "$after" ] && [ "$after" != "$before" ] || fail "no new process"
echo "process $before -> $after"
