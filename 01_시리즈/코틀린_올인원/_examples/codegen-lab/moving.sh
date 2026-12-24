#!/bin/bash
# 노트 62-01의 기록(golden/kapt-to-ksp.txt)을 다시 만든다. 복사본에서 kapt를 KSP로 한 걸음씩 옮기며 도는 태스크와 오류를 적는다.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
copy=$(mktemp -d "$PWD/build/moving.XXXXXX")
cp -R annotations java-processor processor old-app build.gradle.kts gradle.properties "$copy"
grep -v -e compiler-plugin -e official -e '"processor", "app"' settings.gradle.kts > "$copy/settings.gradle.kts"
echo 'include("processor")' >> "$copy/settings.gradle.kts"
module="$copy/old-app"
rm "$module/src/test/kotlin/cafe/StubTest.kt"

plugins() { printf 'plugins {\n'; printf '    %s\n' "$@"; printf '}\n'; }
dependencies() { printf 'dependencies {\n    compileOnly(project(":annotations"))\n    %s\n}\n' "$1"; }
kapt='kotlin("kapt")'
ksp='id("com.google.devtools.ksp")'

record() {
    echo "## $1"
    ../gradlew -p "$copy" "${@:2}" --console=plain </dev/null 2>&1 |
        grep -E '^> Task :old-app:(ksp|kapt|compile)|^e: |^BUILD' |
        grep -v -e NO-SOURCE -e SKIPPED | sed -e "s#file://.*/old-app/#old-app/#" -e 's/ in [0-9].*//' | head -8 || true
}

{
    record "kapt 그대로" :old-app:compileKotlin

    { plugins "$ksp"; dependencies 'ksp(project(":java-processor"))'; } > "$module/build.gradle.kts"
    record "낱말만 ksp로" :old-app:compileKotlin

    { plugins "$kapt" "$ksp"; dependencies 'ksp(project(":processor"))'; } > "$module/build.gradle.kts"
    record "KSP 프로세서로, 이어서 빌드" :old-app:compileKotlin
    record "KSP 프로세서로, 깨끗이 빌드" :old-app:clean :old-app:compileKotlin

    sed -i.bak 's/CoffeeMaps.toMap(coffee)/coffee.toMap()/' "$module/src/main/kotlin/cafe/Coffee.kt"
    record "부르는 곳을 고침" :old-app:clean :old-app:compileKotlin

    { plugins "$ksp"; dependencies 'ksp(project(":processor"))'; } > "$module/build.gradle.kts"
    record "kapt 플러그인을 지움" :old-app:clean :old-app:compileKotlin
} > ../golden/kapt-to-ksp.txt
