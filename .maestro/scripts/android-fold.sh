#!/bin/sh
# Opens, half opens and closes a foldable emulator while a song plays.
# Needs the app and the test songs. Leaves the device open and upright.
# Usage: android-fold.sh <serial> <output folder>
set -eu

serial=${1:?serial}
out=${2:?output folder}
. "$(dirname "$0")/lib.sh"

# check <name> <player|side_by_side>: only the player alone hides the status bar
check() {
  flow "$1" window_check.yaml -e NAME="$1" -e MODE="$2"
  bar=$(sh_ dumpsys window | grep -oE 'type=statusBars[^}]*visible=(true|false)' | head -1 | sed 's/.*visible=//')
  [ "$2" = player ] && expected=false || expected=true
  if [ "$bar" != $expected ]; then
    sh_ dumpsys window > "$out/$1-dumpsys-window.txt"
    fail "$1, status bar visible=$bar"
  fi
}

upright() { emu sensor set acceleration 0:9.81:0; }
wake() { sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard; }

rotation=$(sh_ settings get system accelerometer_rotation | tr -d '\r')
trap 'upright; emu unfold; sh_ settings put system accelerometer_rotation "$rotation"' EXIT

upright
emu fold
sleep 3
wake
flow start_closed window_start.yaml
emu unfold
sleep 4
check opened side_by_side
emu sensor set hinge-angle0 90
sleep 3
check half_open_book side_by_side
sh_ settings put system accelerometer_rotation 1
emu sensor set acceleration 9.81:0:0
sleep 4
check half_open_laptop side_by_side
upright
sleep 3
emu fold
sleep 3
wake
check closed player
emu unfold
sleep 4
check opened_again side_by_side
