#!/usr/bin/env bash
# 노트: 60-08. 켜 둔 앱의 코드를 고쳐 다시 읽히고, 앱이 출력한 줄을 기록한다
# JBR은 JetBrains IDE에 들어 있는 java의 경로. 예: JBR=".../jbr/Contents/Home/bin/java" ./hot.sh
set -euo pipefail
: "${JBR:?JetBrains Runtime의 java 경로를 JBR에 넣어 주세요}"

here="$(cd "$(dirname "$0")" && pwd)"
golden="$here/../golden/cmp-hot.txt"
source_file="$here/desktopApp/src/main/kotlin/HotBoard.kt"
printed="$here/desktopApp/build/run/main/hotRun.stdout.txt"
original="$(cat "$source_file")"
app=""

gradle() {
    "$here/../gradlew" -p "$here" --console=plain -q "-Pcompose.reload.jbr.binary=$JBR" \
        -Pcompose.reload.devToolsEnabled=false "$@" </dev/null
}

clean_up() {
    printf '%s\n' "$original" > "$source_file"
    [[ -z "$app" ]] || kill "$app"
}
trap clean_up EXIT

change_and_reload() {
    local before
    before=$(wc -l < "$printed")
    sed "$1" "$source_file" > "$source_file.new" && mv "$source_file.new" "$source_file"
    gradle :desktopApp:reload >/dev/null
    sleep 2
    tail -n "+$((before + 1))" "$printed"
}

app=$(gradle :desktopApp:hotRunAsync --mainClass HotBoardKt | sed -n 's/.*(\([0-9]*\)).*/\1/p')
sleep 4
{
    echo "# region start"
    cat "$printed"
    echo "# endregion"
    echo "# region label"
    change_and_reload 's/잔 남음/잔 있어요/'
    echo "# endregion"
    echo "# region top"
    change_and_reload 's/"한 잔 더"/"두 잔 더"/'
    echo "# endregion"
    echo "# region effect"
    change_and_reload 's/cups += 3/cups += 5/'
    echo "# endregion"
    echo "# region board"
    change_and_reload 's/Label(cups)$/Label(cups * 10)/'
    echo "# endregion"
} > "$golden"
