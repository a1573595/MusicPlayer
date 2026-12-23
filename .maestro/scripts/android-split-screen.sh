#!/bin/sh
# A large tablet shares its screen with another app while a song plays: narrow shows one screen, wide shows both.
# The divider between the apps belongs to the system and has no identifier, so it is dragged by position.
# Needs the app and the test songs, Android 14 or later, and a landscape tablet of 1280 dp or wider.
# Usage: android-split-screen.sh <serial> <output folder>
set -eu

serial=${1:?serial}
out=${2:?output folder}
. "$(dirname "$0")/lib.sh"
other=com.android.settings/.Settings

wm_shell() { sh_ dumpsys activity service SystemUIService WMShell "$@" > /dev/null; }
task() { sh_ am stack list | grep -oE "taskId=[0-9]+: $app" | grep -oE '[0-9]+' | head -1; }

size=$(sh_ dumpsys window displays | grep -oE 'cur=[0-9]+x[0-9]+' | head -1 | cut -d= -f2)
width=${size%x*}
y=$((${size#*x} / 2))

# divider <from> <to>, in sixths of the width
divider() {
  sh_ input swipe $((width * $1 / 6)) $y $((width * $2 / 6)) $y 800
  sleep 4
}
# Starting the app again is what a tap on its icon does: from then on, narrow shows the list.
split() {
  sh_ am start -n $other > /dev/null 2>&1
  sleep 2
  sh_ am start --windowingMode 6 -n "$component" > /dev/null 2>&1
  sleep 3
  wm_shell splitscreen moveToSideStage "$(task)" 0
  sleep 3
  sh_ am start --windowingMode 6 -n $other > /dev/null 2>&1
  sleep 4
}
leave_split() {
  wm_shell splitscreen exitSplitScreen "$(task)"
  sleep 4
}
trap leave_split EXIT

flow start_wide window_start.yaml
split
divider 3 2
flow narrow_list window_check.yaml -e NAME=narrow_list -e MODE=list
divider 2 4
flow two_thirds window_check.yaml -e NAME=two_thirds -e MODE=side_by_side
divider 4 2
flow narrow_player window_check.yaml -e NAME=narrow_player -e MODE=player
leave_split
flow wide window_check.yaml -e NAME=wide -e MODE=side_by_side
split
divider 3 2
flow narrow_after_icon window_check.yaml -e NAME=narrow_after_icon -e MODE=list
