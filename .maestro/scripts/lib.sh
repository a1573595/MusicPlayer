# Sourced by the scripts for a device after they set $serial, and $out when they run flows.
app=com.a1573595.musicplayer
component=$app/$app.ui.page.songlist.SongListActivity
subflows=$(cd "$(dirname "$0")/../subflows" && pwd)

emu() { adb -s "$serial" emu "$@" > /dev/null; }
sh_() { adb -s "$serial" shell "$@"; }
fail() { echo "FAILED: $1"; exit 1; }

# With several emulators running Maestro sometimes misses the device and stops before the first step.
# Only then this returns 1; a flow that ran and failed ends the script.
run_flow() {
  log="$out/$1.log"
  name=$1
  file=$2
  shift 2
  mkdir -p "$out"
  maestro --device "$serial" test --no-ansi --test-output-dir "$out/$name" "$@" "$subflows/$file" > "$log" 2>&1 && return 0
  grep -q 'is not connected' "$log" || fail "$name, see $log"
  sleep 5
  return 1
}

# flow <name> <file in subflows> [maestro option ...]
flow() {
  name=$1
  file=$2
  shift 2
  run_flow "$name" "$file" "$@" || run_flow "$name" "$file" "$@" || fail "$name, see $out/$name.log"
  echo "$name passed"
}

# scan [file]: makes the media database look at the files again
scan() {
  if [ "$(sh_ getprop ro.build.version.sdk | tr -d '\r')" -ge 30 ]; then
    sh_ content call --uri content://media --method scan_volume --arg external_primary > /dev/null
  else
    sh_ am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file://$1" > /dev/null
  fi
}
