#!/usr/bin/env bash
# 요금 식을 한 번에 하나씩 틀리게 바꾸고, fee-lab의 JUnit 테스트가 어디서 멈추는지 봐요. fee-lab은 고치지 않아요.
cd "$(dirname "$0")/.." || exit 2
[ -f study-lab/build/show.path ] || (cd study-lab && ./gradlew -q showPath)
CP=$(cat study-lab/build/show.path); WORK=$(mktemp -d); trap 'rm -rf "$WORK"' EXIT; export LC_ALL=C.UTF-8
SRC=fee-lab/src/main/java/study/FeePolicy.java; TEST=fee-lab/src/test/java/study/FeePolicyTest.java
try() {
  rm -rf "$WORK"/*; mkdir -p "$WORK/study" "$WORK/out"
  sed "$2" $SRC > "$WORK/study/FeePolicy.java"
  [ "$3" = same ] || ! cmp -s $SRC "$WORK/study/FeePolicy.java" || { echo "바뀐 줄이 없어요: $1"; exit 1; }
  javac -cp "$CP" -d "$WORK/out" "$WORK/study/FeePolicy.java" $TEST 2>&1 | grep 'error:'
  java -Dstdout.encoding=UTF-8 -cp "$WORK/out:$CP" study.tool.Show study.FeePolicyTest > "$WORK/log" 2>/dev/null
  local eight; eight=$(grep -oE '^✕ chargesOnlyStartedBlocks.*초과 "[0-9]+"' "$WORK/log" | grep -oE '[0-9]+"$' | tr -d '"' | paste -sd' ')
  local wide; wide=$(grep -A1 '^✕ matches' "$WORK/log" | grep -oE 'overSeconds=[0-9]+' | cut -d= -f2)
  echo "$1 | 여덟 건 중 실패: ${eight:-없음} | 3,601번 비교의 첫 실패: ${wide:-없음}"
}
# #region mutants
try '그대로'                   ''                                         same
try 'M1 600초를 두 구간으로'   's|(overSeconds - 1) / 600|overSeconds / 600|'
try 'M2 채운 구간만 셈'        's|(1 + (overSeconds - 1) / 600)|(overSeconds / 600)|'
try 'M3 1초까지 무료'          's|overSeconds == 0|overSeconds <= 1|'
try 'M4 최소 200원'            's|== 0) return 0|== 0) return 200|'
try 'M5 최대 600원'            's|return 200 \* \(.*\);|return Math.min(600, 200 * \1);|'
# #endregion
