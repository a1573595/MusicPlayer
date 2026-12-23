#!/bin/sh
# Installs the new version over the old one: the permission stays granted, the old launcher component opens,
# the same songs are listed, and the package asks for no new permission.
# Both APKs must be signed with the same key. Needs the test songs on the device.
# Usage: android-upgrade.sh <serial> <old apk> <new apk> <folder of aapt2>
set -eu

serial=${1:?serial}
old=${2:?old apk}
new=${3:?new apk}
aapt2=${4:?folder of aapt2}/aapt2
app=com.a1573595.musicplayer
component=$app/$app.ui.page.songlist.SongListActivity
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

sh_() { adb -s "$serial" shell "$@"; }
fail() { echo "FAILED: $1"; exit 1; }

# songs <file>: the test songs on the screen, whatever attribute holds the name
songs() {
  sh_ am start -n $component > /dev/null 2>&1
  sleep 6
  maestro --device "$serial" hierarchy 2> /dev/null | grep -oE '"[^"]*" : "[^"]*E2E[^"]*"' |
    grep -oE 'E2E[^"]*' | grep -v 'Artist\|歌手' | sort -u > "$1"
}

[ "$(sh_ getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ] && permission=READ_MEDIA_AUDIO || permission=READ_EXTERNAL_STORAGE

adb -s "$serial" uninstall $app > /dev/null 2>&1 || true
adb -s "$serial" install "$old" > /dev/null
sh_ pm grant $app android.permission.$permission
[ $permission = READ_EXTERNAL_STORAGE ] || sh_ pm grant $app android.permission.POST_NOTIFICATIONS
songs "$tmp/old"
[ -s "$tmp/old" ] || fail "the old version lists no test song"

adb -s "$serial" install -r "$new" > /dev/null || fail "the new version does not install over the old one"
sh_ dumpsys package $app | grep -q "$permission: granted=true" || fail "the permission was lost"
songs "$tmp/new"
sh_ dumpsys activity activities | grep -qE "(mResumedActivity|topResumedActivity).*$app/" || fail "the old component does not open the app"
diff "$tmp/old" "$tmp/new" || fail "the lists differ"
echo "songs: $(wc -l < "$tmp/new" | tr -d ' '), the same in both versions"

for version in old new; do
  eval "apk=\$$version"
  "$aapt2" dump permissions "$apk" | grep -oE "name='[^']*'" | sort -u > "$tmp/$version.permissions"
  "$aapt2" dump badging "$apk" | grep -oE "^package: name='[^']*'|targetSdkVersion:'[^']*'|launchable-activity: name='$app[^']*'" > "$tmp/$version.badging"
done
diff "$tmp/old.badging" "$tmp/new.badging" || fail "the package name, the target SDK or the launcher component changed"
added=$(comm -13 "$tmp/old.permissions" "$tmp/new.permissions")
[ -z "$added" ] || fail "new permissions: $added"
echo "permissions removed: $(comm -23 "$tmp/old.permissions" "$tmp/new.permissions" | tr '\n' ' ')"
echo "upgrade passed"
