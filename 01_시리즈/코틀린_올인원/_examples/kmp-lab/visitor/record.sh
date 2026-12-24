#!/bin/bash
# 45-05가 읽는 기록(golden/kmp-publish.txt)을 다시 만든다. stamps를 연습용 폴더에 게시하고 이 프로젝트에서 받는다.
set -uo pipefail
cd "$(dirname "$0")"
gradle() { ../../gradlew --console=plain --refresh-dependencies "$@" </dev/null 2>&1; }

publish() {
    echo "## 게시: $*"
    gradle -p .. :stamps:clean "${@/#/:stamps:publish}" $OPTIONS > /dev/null || echo "게시 실패"
    find ../stamps/build/repo -type f ! -name "*.md5" ! -name "*.sha*" ! -name "maven-metadata.xml" \
        | sed "s|.*/1.0.0/||" | sort
}

receive() {
    echo "## 받기: $*"
    gradle -p . "$@" | grep -E "남았어요|무료예요|^e: |> Could not find|Couldn't resolve|platforms:|ABI version|^BUILD" \
        | sed -E "s|file://.*/visitor/||; s|/.*/([^/ ]+\.klib)|\1|; s| in [0-9]+m?s$||"
}

OPTIONS=""
publish AllPublicationsToPracticeRepository
receive :jvmRun
receive :jsNodeDevelopmentRun
receive :wasmJsNodeDevelopmentRun
receive :compileKotlinWasmWasi -Pextra
receive :compileKotlinJvm -PkotlinVersion=2.4.21
receive :compileKotlinJs -PkotlinVersion=2.4.21

OPTIONS="-Polder" publish AllPublicationsToPracticeRepository
receive :compileKotlinJs -PkotlinVersion=2.4.21

publish KotlinMultiplatformPublicationToPracticeRepository JvmPublicationToPracticeRepository
receive :compileKotlinJvm
receive :compileKotlinJs

OPTIONS="-Pkotlin.publicationFormat=KOTLIN_ARCHIVE" publish AllPublicationsToPracticeRepository
receive :jsNodeDevelopmentRun
