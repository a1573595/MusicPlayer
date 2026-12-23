#!/bin/sh
# Puts the test songs on an Android device one by one, so that the app lists them in this order, or removes them.
# Usage: android-media.sh <serial> push <folder made by make-media.sh>
#        android-media.sh <serial> clean
set -eu

serial=${1:?serial}
action=${2:?push or clean}
folder=/sdcard/Music/MusicPlayerE2E
songs="E2E_01.mp3 E2E_02.mp3 E2E_03.mp3 E2E_04.m4a E2E_05.mp3 E2E_NoTag.mp3 E2E_Broken.mp3"

sh_() { adb -s "$serial" shell "$@"; }
sdk=$(sh_ getprop ro.build.version.sdk | tr -d '\r')
rows() { sh_ content query --uri content://media/external/audio/media --projection _display_name; }

# scan <file name>
scan() {
  if [ "$sdk" -ge 30 ]; then
    sh_ content call --uri content://media --method scan_volume --arg external_primary > /dev/null
  else
    sh_ am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file://$folder/$1" > /dev/null
  fi
}

# wait_for <file name> <listed|gone>
wait_for() {
  tries=0
  while :; do
    if rows | grep -q "=$1"; then state=listed; else state=gone; fi
    [ "$state" = "$2" ] && return
    tries=$((tries + 1))
    [ $tries -lt 30 ] || { echo "$1 is not $2 after 30 s" >&2; exit 1; }
    sleep 1
  done
}

case $action in
  push)
    sh_ mkdir -p $folder
    for song in $songs; do
      adb -s "$serial" push "$3/$song" $folder/ > /dev/null
      scan "$song"
      wait_for "$song" listed
    done
    ;;
  clean)
    sh_ rm -rf $folder
    for song in $songs E2E_New.mp3; do
      scan "$song"
      wait_for "$song" gone
    done
    ;;
  *) echo "push or clean" >&2; exit 1 ;;
esac
rows
