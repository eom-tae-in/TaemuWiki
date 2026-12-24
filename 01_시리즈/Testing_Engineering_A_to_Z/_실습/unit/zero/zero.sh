#!/usr/bin/env bash
# fee-lab을 임시 폴더에 베끼고 한 군데만 바꿔서, Gradle이 테스트를 몇 건 찾는지 세요.
#   ./zero.sh                     Wrapper에 적힌 Gradle로 test
#   GRADLE=9.4.1 ./zero.sh        다른 버전의 Gradle로
#   GUARD=1 ./zero.sh             사례 수를 세는 작업까지 붙여 check
cd "$(dirname "$0")" || exit 2
HERE=$PWD; WORK=$(mktemp -d); trap 'rm -rf "$WORK"' EXIT; export LC_ALL=C.UTF-8
cp -r ../fee-lab "$WORK/base"; rm -rf "$WORK/base/build" "$WORK/base/.gradle"
[ -n "$GRADLE" ] && sed -i "s/gradle-[0-9.]*-bin/gradle-$GRADLE-bin/" "$WORK/base/gradle/wrapper/gradle-wrapper.properties"
[ -n "$GUARD" ] && { cp count-tests.gradle.kts "$WORK/base/"; echo 'apply(from = "count-tests.gradle.kts")' >> "$WORK/base/build.gradle.kts"; }
B=build.gradle.kts; T=src/test/java/study/FeePolicyTest.java

# 이름, 바꾸는 일, 더 넣을 인자
try() {
  local name=$1 change=$2; shift 2
  cp -r "$WORK/base" "$WORK/now"; cd "$WORK/now" || exit 2; eval "$change"
  ./gradlew --console=plain test "$@" ${GUARD:+check} > out.txt 2>&1; local code=$?
  local n; n=$(cat build/test-results/test/*.xml 2>/dev/null | grep '<testcase ' | grep -vcE 'initializationError|failed to execute')
  local task; task=$(grep -oE '^> Task :test (NO-SOURCE|UP-TO-DATE|FAILED|SKIPPED)' out.txt | head -1 | sed 's/> Task //')
  printf '%s | %s | %s건%s\n' "$name" "$([ $code = 0 ] && echo 초록 || echo 빨강)" "$n" "${task:+ | $task}"
  { grep -E '^> (No tests|There are test sources|테스트 사례)' out.txt | cut -c1-110
    [ $code = 0 ] || cat build/test-results/test/*.xml 2>/dev/null | grep -ohE 'Cannot create Launcher[^&;]*' | head -1; } | sort -u | sed 's/^>* */    /'
  cd "$HERE" || exit 2; rm -rf "$WORK/now"
}

(cd "$WORK/base" && ./gradlew --version 2>/dev/null | grep -E '^Gradle ')
# #region cases
try '그대로' ':'
try 'useJUnitPlatform 빠짐' "sed -i 's/ *useJUnitPlatform()//' $B"
try '폴더 이름이 src/tests' 'mv src/test src/tests'
try '엔진 없이 도구만' "sed -i 's/jupiter:junit-jupiter\"/jupiter:junit-jupiter-params\"/' $B"
try '@Test만 JUnit 4 것' "sed -i '/junit-bom/a testImplementation(\"junit:junit:4.13.2\")' $B
                          sed -i 's/org.junit.jupiter.api.Test;/org.junit.Test;/' $T"
try '붙은 태그를 뺌' "sed -i 's/useJUnitPlatform()/useJUnitPlatform { excludeTags(\"slow\") }/' $B
                     sed -i 's/^class /@org.junit.jupiter.api.Tag(\"slow\") class /' $T"
try '없는 이름으로 거름' ':' --tests 'study.FeeTest'
try '한 번 더 실행' './gradlew -q test'
# #endregion
