#!/bin/sh
# Every kind of Chinese shows Traditional Chinese, every other language shows English.
# Needs Android 13 or later (language per app), the app and the test songs. Clears the app's data.
# The expected texts are written here by hand on purpose: copied from the app they could not find a wrong one.
# Usage: android-language.sh <serial> <output folder> [language ...]
set -eu

serial=${1:?serial}
out=${2:?output folder}
shift 2
[ $# -gt 0 ] || set -- zh-Hant-TW zh-Hant-HK zh-Hans-CN ja-JP en-US
. "$(dirname "$0")/lib.sh"

trap 'sh_ cmd locale set-app-locales $app --locales' EXIT

# in_chinese or in_english <flow name> <file>
in_chinese() {
  flow "$1" "$2" -e NAME="$1" -e HINT=搜尋音樂 -e INFO=資訊 -e PROJECT=開啟專案頁面 -e PRIVACY=隱私權政策 \
    -e PLAY=播放 -e PAUSE=暫停 -e NEXT=下一首 -e UNKNOWN='< ?未知 ?>' -e NO_MATCH=找不到符合的歌曲 \
    -e PERMISSION=需要權限存取音樂
}
in_english() {
  flow "$1" "$2" -e NAME="$1" -e HINT="Search song" -e INFO=Information -e PROJECT="Open project page" \
    -e PRIVACY="Privacy policy" -e PLAY=Play -e PAUSE=Pause -e NEXT=Next -e UNKNOWN='< ?unknown ?>' \
    -e NO_MATCH="No matching songs" -e PERMISSION="Need permission to access music."
}

for language in "$@"; do
  case $language in
    zh*) texts=in_chinese channel=音樂 ;;
    *) texts=in_english channel=Music ;;
  esac
  sh_ pm clear $app > /dev/null
  sh_ cmd locale set-app-locales $app --locales "$language"
  $texts "$language-permission" language_permission.yaml
  $texts "$language" language_check.yaml
  # The channel of the notification on show: the database also keeps those of earlier installs.
  name=$(sh_ dumpsys notification --noredact |
    grep -oE "effectiveNotificationChannel=NotificationChannel\{mId='app.MUSIC', mName=[^,]*" | sed 's/.*mName=//' | sort -u)
  [ "$name" = "$channel" ] || fail "$language channel: $name"
  echo "$language channel $channel passed"
done
