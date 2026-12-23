#!/bin/sh
# Files change while the app is open: a new song joins the list by itself, and tapping a song whose file is gone
# plays the next one from its start.
# Needs the app and the test songs. Puts the deleted song back at the end.
# Usage: android-library-changes.sh <serial> <output folder> <folder made by make-media.sh>
set -eu

serial=${1:?serial}
out=${2:?output folder}
media=${3:?media folder}
. "$(dirname "$0")/lib.sh"
folder=/sdcard/Music/MusicPlayerE2E

restore() {
  sh_ rm -f $folder/E2E_New.mp3
  scan $folder/E2E_New.mp3
  adb -s "$serial" push -q "$media/E2E_02.mp3" $folder/ > /dev/null
  scan $folder/E2E_02.mp3
}
trap restore EXIT

flow start launch.yaml
adb -s "$serial" push -q "$media/E2E_New.mp3" $folder/ > /dev/null
scan $folder/E2E_New.mp3
flow new_song_is_listed library_new_song.yaml
sh_ rm $folder/E2E_02.mp3
flow deleted_song_is_skipped library_deleted_song.yaml
