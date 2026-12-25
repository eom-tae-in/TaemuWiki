#!/bin/bash
# 60 파트의 실행 기록을 다시 만든다. 사용: bash record.sh
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
golden="$here/../golden"
gradle() { "$here/../gradlew" -p "$here" --console=plain -q "$@" </dev/null; }

{
    echo "# region origin"
    gradle :desktopApp:origin
    echo "# endregion"
} > "$golden/cmp-origin.txt"

# 창이 2초쯤 떴다가 닫힌다
{
    echo "# region interop"
    gradle :desktopApp:interop | sed 's/ : /\n  /'
    echo "# endregion"
} > "$golden/cmp-interop.txt"

gradle :desktopApp:createDistributable >/dev/null
{
    echo "# region package"
    cd "$here/desktopApp/build/compose/binaries/main/app/HanJanDeo.app/Contents"
    for part in runtime app; do
        printf '%-8s %3dMB\n' "$part" $(($(du -sk "$part" | cut -f1) / 1024))
    done
    sed -n 's/^MODULES="\(.*\)"/\1/p' runtime/Contents/Home/release | fold -s -w 60
    echo "# endregion"
} > "$golden/cmp-package.txt"

gradle :webApp:wasmJsBrowserDistribution >/dev/null 2>&1
{
    echo "# region web"
    cd "$here/webApp/build/dist/wasmJs/productionExecutable"
    for file in *.wasm webApp.js; do
        name="webApp.js"
        [[ "$file" == *.wasm ]] && name="skiko.wasm"
        [[ "$file" == *.wasm ]] && ! grep -aq "sk_paint_new\|SkCanvas\|harfbuzz" "$file" && name="webApp.wasm"
        printf '%-12s %5dKB, 압축하면 %4dKB\n' "$name" $(($(wc -c < "$file") / 1024)) $(($(gzip -9 -c "$file" | wc -c) / 1024))
    done
    echo "# endregion"
} > "$golden/cmp-web.txt"
