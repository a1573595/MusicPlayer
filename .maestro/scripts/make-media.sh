#!/bin/sh
# Makes the audio files the E2E flows need. Requires ffmpeg.
# Usage: make-media.sh <output folder>
set -eu

out=${1:?usage: make-media.sh <output folder>}
mkdir -p "$out"

# song <file> <frequency> <seconds> <title> <artist>
song() {
  file=$1
  case $file in
    *.m4a) codec=aac ;;
    *) codec=libmp3lame ;;
  esac
  ffmpeg -v error -y -f lavfi -i "sine=frequency=$2:sample_rate=44100:duration=$3" -af volume=0.05 \
    -ac 1 -c:a "$codec" -b:a 64k -metadata title="$4" -metadata artist="$5" "$out/$file"
}

song E2E_01.mp3 262 20 "E2E Alpha" "E2E Artist One"
song E2E_02.mp3 294 20 "E2E Bravo" "E2E Artist Two"
song E2E_03.mp3 330 180 "E2E Charlie" "E2E Artist One"
song E2E_04.m4a 349 180 "E2E Delta with a very long title that has to scroll in the bottom bar" "E2E Artist Two"
song E2E_05.mp3 392 180 "E2E 繁體歌名" "E2E 歌手"
song E2E_New.mp3 440 20 "E2E New" "E2E Artist One"

ffmpeg -v error -y -f lavfi -i "sine=frequency=494:sample_rate=44100:duration=20" -af volume=0.05 \
  -ac 1 -b:a 64k -map_metadata -1 "$out/E2E_NoTag.mp3"
head -c 20000 /dev/urandom > "$out/E2E_Broken.mp3"
