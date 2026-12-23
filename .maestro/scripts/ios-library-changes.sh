#!/bin/sh
# Files change: new and deleted songs are noticed when the app comes back from the background, what is playing goes on,
# and a song whose file is gone is skipped.
# Needs a booted iPhone simulator, the app and the test songs in its Documents folder. Puts the songs back at the end.
# Usage: ios-library-changes.sh <udid> <output folder> <folder made by make-media.sh>
set -eu

serial=${1:?udid}
out=${2:?output folder}
media=${3:?media folder}
. "$(dirname "$0")/lib.sh"
documents=$(xcrun simctl get_app_container "$serial" $app data)/Documents

restore() {
  rm -f "$documents/E2E_New.mp3"
  for file in E2E_01.mp3 E2E_02.mp3 E2E_03.mp3 E2E_04.m4a E2E_05.mp3 E2E_NoTag.mp3; do
    rm -f "$documents/$file"
    cp "$media/$file" "$documents/"
  done
}
trap restore EXIT

to_background() {
  xcrun simctl launch "$serial" com.apple.Preferences > /dev/null
  sleep 2
}
to_foreground() { xcrun simctl launch "$serial" $app > /dev/null; }

flow start launch.yaml
flow play_third library_play_third.yaml
to_background
rm "$documents/E2E_01.mp3"
to_foreground
flow first_deleted library_first_deleted.yaml
to_background
rm "$documents/E2E_04.m4a"
to_foreground
flow playing_deleted library_playing_deleted.yaml

restore
to_background
cp "$media/E2E_New.mp3" "$documents/"
to_foreground
flow new_song_is_listed library_new_song.yaml
rm "$documents/E2E_02.mp3"
flow deleted_song_is_skipped library_deleted_song.yaml
