#!/usr/bin/env bash
# 보조 검증 (ADR-0004): 기준선 Gradle 빌드를 돌릴 수 없는 환경에서 JVM 동작만 확인한다.
# Gradle 배포판에 들어 있는 Kotlin 컴파일러를 그대로 사용한다. 기준선 검증을 대신하지 않는다.
#
# ⚠️ 2026-12-23부터 쓰지 않는다. 예제가 Kotlin 2.5.0 문법과 kotlinx.coroutines-test를 쓰고, kotlin.test 대체 구현이
#    예제 테스트를 따라가지 못해 컴파일되지 않는다. 확인은 Gradle로 한다: _examples/gradlew -p _examples verifyAll
#
# 사용 (시리즈 폴더에서): .tools/scripts/offline/verify-jvm.sh [--write]
#   기본(--check): 테스트 실행, 컴파일 실패 기대 검사, 스냅숏·실행 기록 비교
#   --write      : 스냅숏·실행 기록·기대 출력을 다시 만든다
#
# 환경 변수: GRADLE_LIB (기본 /opt/gradle/lib) — kotlin-compiler-embeddable-*.jar가 있는 폴더
set -euo pipefail
echo "이 보조 검증은 2026-12-23부터 쓰지 않아요. _examples/gradlew -p _examples verifyAll 을 실행하세요." >&2
[[ "${OFFLINE_FORCE:-}" == "1" ]] || exit 2

ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"   # 시리즈 폴더 (01_시리즈/코틀린_올인원)
MODE="--check"; [[ "${1:-}" == "--write" ]] && MODE="--write"
L="${GRADLE_LIB:-/opt/gradle/lib}"

jar() { ls "$L"/"$1"-[0-9]*.jar | head -1; }
STDLIB="$(jar kotlin-stdlib)"
KVER="$(basename "$STDLIB" .jar | sed 's/kotlin-stdlib-//')"
COMPILER_CP="$(jar kotlin-compiler-embeddable):$STDLIB:$(jar kotlin-script-runtime):$(jar kotlin-reflect):$(jar kotlin-daemon-embeddable):$(jar trove4j):$(jar annotations):$(jar kotlinx-coroutines-core-jvm)"

OUT="$ROOT/.tools/build/offline"
rm -rf "$OUT"; mkdir -p "$OUT"
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8"
# 시리즈 경로에 한글이 있으므로 JVM이 파일 이름을 UTF-8로 다루게 한다 (sun.jnu.encoding은 로캘을 따름)
export LC_ALL="${LC_ALL:-C.UTF-8}" LANG="${LANG:-C.UTF-8}"

kotlinc() {
  java -cp "$COMPILER_CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 21 "$@" 2>&1 \
    | grep -v '^Picked up JAVA_TOOL_OPTIONS' || true
}
run() { java -cp "$1" "${@:2}" 2>&1 | grep -v '^Picked up JAVA_TOOL_OPTIONS'; return "${PIPESTATUS[0]}"; }
srcs() { find "$@" -name '*.kt' 2>/dev/null | sort; }

E="$ROOT/_examples"
echo "== Kotlin $KVER (보조 검증, JVM) =="

echo "-- 컴파일: 예제"
kotlinc -classpath "$STDLIB" -d "$OUT/core" $(srcs "$E/core/src/commonMain/kotlin")
kotlinc -classpath "$STDLIB" -d "$OUT/conc" $(srcs "$E/concurrency/src/commonMain/kotlin/conc/internals" "$E/concurrency/src/jvmMain/kotlin")
kotlinc -classpath "$STDLIB" -Xlambdas=class -d "$OUT/legacy" $(srcs "$E/core/src/commonMain/kotlin/core/functions")

echo "-- 컴파일: kotlin.test 대체 구현, 테스트, 실행기, 검사 도구"
kotlinc -classpath "$STDLIB" -Xallow-kotlin-package -d "$OUT/shim" "$ROOT/.tools/scripts/offline/kotlin-test-shim/KotlinTestShim.kt"
TEST_CP="$STDLIB:$OUT/core:$OUT/conc:$OUT/shim"
kotlinc -classpath "$TEST_CP" -d "$OUT/tests" $(srcs "$E/core/src/commonTest/kotlin" "$E/core/src/jvmTest/kotlin" "$E/concurrency/src/commonTest/kotlin/conc/internals")
kotlinc -classpath "$STDLIB" -d "$OUT/runner" "$ROOT/.tools/scripts/offline/TestRunner.kt"
kotlinc -classpath "$COMPILER_CP" -d "$OUT/verifier" $(srcs "$E/verifier/src/main/kotlin")

for d in core conc legacy shim tests runner verifier; do
  [[ -d "$OUT/$d" ]] || { echo "컴파일 실패: $d"; exit 1; }
done

echo "-- 예제 테스트 (commonTest + jvmTest)"
run "$TEST_CP:$OUT/tests:$OUT/runner" kai.offline.TestRunnerKt "$OUT/tests"

echo "-- 컴파일 실패 기대 검사"
REPORT=(); [[ "$MODE" == "--write" ]] && REPORT=(--report "$E/golden/compile-errors.json" --root "$ROOT")
run "$COMPILER_CP:$OUT/verifier" kai.verifier.CompileErrorsKt --dir "$E/core/src/compileErrors/kotlin" --dir "$E/concurrency/src/compileErrors/kotlin" --stdlib "$STDLIB" "${REPORT[@]}"

echo "-- 바이트코드 스냅숏 ($MODE)"
run "$STDLIB:$OUT/verifier" kai.verifier.BytecodeSnapshotsKt \
  --spec "$E/platform-jvm/bytecode-snapshots/snapshots.txt" \
  --out "$E/platform-jvm/bytecode-snapshots/$KVER" --kotlin "$KVER" \
  --set "default=$OUT/core:$OUT/conc" --set "legacy=$OUT/legacy" "$MODE"

echo "-- 실행 기록·기대 출력 ($MODE)"
run "$STDLIB:$OUT/conc" conc.trace.TraceMainKt --root "$ROOT" "$MODE"

if [[ -d "$ROOT/_실습/exercises" ]]; then
  echo "-- 실습: 스텁 컴파일, 정답 테스트"
  for ex in "$ROOT"/_실습/exercises/*/; do
    name="$(basename "$ex")"; [[ -d "$ex/src/main/kotlin" ]] || continue
    sol="$ROOT/_실습/solutions/$name"
    kotlinc -classpath "$STDLIB" -d "$OUT/ex/$name/stub" $(srcs "$ex/src/main/kotlin")
    [[ -d "$OUT/ex/$name/stub" ]] || { echo "스텁 컴파일 실패: $name"; exit 1; }
    kotlinc -classpath "$STDLIB:$OUT/shim:$OUT/ex/$name/stub" -d "$OUT/ex/$name/stub-test" $(srcs "$ex/src/test/kotlin")
    [[ -d "$OUT/ex/$name/stub-test" ]] || { echo "테스트가 스텁 시그니처와 맞지 않음: $name"; exit 1; }
    kotlinc -classpath "$STDLIB" -d "$OUT/ex/$name/sol" $(srcs "$sol/src/main/kotlin")
    kotlinc -classpath "$STDLIB:$OUT/shim:$OUT/ex/$name/sol" -d "$OUT/ex/$name/test" $(srcs "$ex/src/test/kotlin")
    run "$STDLIB:$OUT/shim:$OUT/ex/$name/sol:$OUT/ex/$name/test:$OUT/runner" kai.offline.TestRunnerKt "$OUT/ex/$name/test"
  done
fi

echo "== 보조 검증 완료 (Kotlin $KVER, JVM 전용) =="
