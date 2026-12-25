#!/bin/sh
# The system back gesture on the player, on Android 15 or later with gesture navigation: held half way it shows
# both screens, given up it stays on the player, completed it goes back to the list.
# The gesture starts at the screen edge, which has no identifier.
# Needs the app installed with its permissions, and songs. Leaves a picture of the held gesture in the folder.
# Usage: [DISPLAY_ID=<id>] android-back-gesture.sh <serial> <output folder> [times]
# A foldable needs DISPLAY_ID, see `adb shell dumpsys SurfaceFlinger --display-id`.
set -eu

serial=${1:?serial}
out=${2:?output folder}
times=${3:-5}
. "$(dirname "$0")/lib.sh"

[ "$(sh_ settings get secure navigation_mode | tr -d '\r')" = 2 ] || { echo "gesture navigation is off" >&2; exit 1; }

size=$(sh_ dumpsys window displays | grep -oE 'cur=[0-9]+x[0-9]+' | head -1 | cut -d= -f2)
width=${size%x*}
y=$((${size#*x} / 2))
trap 'sh_ "input motionevent UP 1 $y"' EXIT

read_screen() { maestro --device "$serial" hierarchy 2> /dev/null; }

# expect <identifier on the screen> <identifier not on it> <when>
expect() {
  # Read again once: Maestro sometimes misses the device, see lib.sh.
  screen=$(read_screen) || { sleep 5; screen=$(read_screen); } || fail "could not read the screen $3"
  case $screen in
    *"\"$2\""*) ;;
    *"\"$1\""*) return ;;
  esac
  fail "expected $1 without $2 $3"
}

# drag <from %> <to %>: the finger is already down
drag() {
  steps=""
  i=1
  while [ $i -le 10 ]; do
    steps="$steps input motionevent MOVE $((width * ($1 * (10 - i) + $2 * i) / 1000)) $y;"
    i=$((i + 1))
  done
  sh_ "$steps"
}

round=1
while [ "$round" -le "$times" ]; do
  flow "open-$round" open_player.yaml

  sh_ "input motionevent DOWN 1 $y"
  drag 0 50
  sleep 1
  sh_ screencap ${DISPLAY_ID:+-d "$DISPLAY_ID"} -p /data/local/tmp/held.png > /dev/null 2>&1 &&
    adb -s "$serial" pull -q /data/local/tmp/held.png "$out/back-gesture-held-$round.png" > /dev/null ||
    fail "no picture of the held gesture, round $round"
  drag 50 1
  sh_ "input motionevent UP 1 $y"
  sleep 2
  expect play_song_back_button bottom_mini_player_content "after giving up, round $round"

  sh_ "input motionevent DOWN 1 $y"
  drag 0 60
  sh_ "input motionevent UP $((width * 60 / 100)) $y"
  sleep 2
  expect bottom_mini_player_content play_song_back_button "after completing, round $round"
  sh_ dumpsys activity activities | grep -q "topResumedActivity.*$app" || fail "the app was left"
  echo "round $round passed"
  round=$((round + 1))
done
