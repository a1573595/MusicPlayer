#!/bin/sh
# Looks at the pictures of theme_and_orientation: the dark ones must be dark and the light ones light. The flow itself
# only sees the system's setting, which once said dark while the screen stayed light. Requires ffmpeg.
# Usage: check-theme.sh <folder with the pictures, searched in depth>
set -eu

folder=${1:?folder}
pictures=$(find "$folder" -name 'light_*.png' -o -name 'dark_*.png' | sort)
for look in light dark; do
  echo "$pictures" | grep -q "/${look}_[^/]*$" || { echo "FAILED: no $look pictures in $folder"; exit 1; }
done

result=0
# One path a line: a folder may have spaces in its name.
IFS='
'
set -f
for picture in $pictures; do
  brightness=$(ffmpeg -v error -i "$picture" -vf scale=1:1:flags=area -f rawvideo -pix_fmt gray - | od -An -tu1 | tr -d ' ')
  name=$(basename "$picture" .png)
  case $name in
    dark_*) [ "$brightness" -lt 80 ] && verdict=passed || verdict=FAILED ;;
    *) [ "$brightness" -gt 150 ] && verdict=passed || verdict=FAILED ;;
  esac
  [ $verdict = passed ] || result=1
  echo "$name brightness $brightness $verdict"
done
exit $result
