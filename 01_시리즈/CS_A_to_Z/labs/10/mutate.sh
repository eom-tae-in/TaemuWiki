#!/bin/bash
# 코드를 일부러 한 곳씩 망가뜨리고, 테스트가 알아채는지 봐요. 원본은 건드리지 않아요
# 사용법: bash mutate.sh <junit-platform-console-standalone.jar>
D=$(cd "$(dirname "$0")" && pwd); JAR=$1; T=$(mktemp -d); trap 'rm -rf $T' EXIT
try() {  # 이름, 고치는 sed 명령, 돌릴 테스트 클래스...
  local name=$1 edit=$2; shift 2; local d=$(mktemp -d -p $T)
  sed "$edit" $D/Rental.java > $d/Rental.java
  [ -n "$edit" ] && cmp -s $d/Rental.java $D/Rental.java && { echo "  고칠 줄을 못 찾음: $name"; return; }
  javac -cp $JAR -d $d/out $d/Rental.java $D/RentalTest.java $D/SoldOutTest.java || return
  local out=$(java -jar $JAR execute -cp $d/out $(printf -- '--select-class %s ' "$@") --details=tree --disable-banner --disable-ansi-colors 2>&1)
  local n=$(echo "$out" | grep -oE "[0-9]+ tests failed" | grep -oE "^[0-9]+")
  local who=$(echo "$out" | grep '✘' | grep -oE "(T[0-9]|이미 확보|두 사람)" | sort -u | tr '\n' ' ')
  [ "$n" = 0 ] && echo "  통과  $name" || echo "  실패  $name   ← 알아챈 테스트: $who"
}
all() {
  local i=0 o=$(mktemp -d -p $T)
  one() { i=$((i+1)); try "$@" > $o/$i & [ $((i % 4)) = 0 ] && wait; }      # 네 개씩 함께 돌려요
  one "원본" "" "$@"
  one "가능한 자전거인지 안 봄" '/BIKE_UNAVAILABLE/d' "$@"
  one "같은 키의 내용을 안 비교함" '/KEY_REUSED/d' "$@"
  one "지역 권한을 안 봄" '/FORBIDDEN/d' "$@"
  one "고장 뒤에 안 되돌림" '/bikes.put(target, "AVAILABLE")/d' "$@"
  one "멱등 결과를 안 저장함" '/saved.put/d' "$@"
  one "키의 범위에서 회원을 뺌" 's|region + "/" + user + "/" + key|region + "/" + key|' "$@"
  wait; cat $o/*
}
echo "[1] RentalTest만"; all RentalTest
echo "[2] SoldOutTest를 더하면"; all RentalTest SoldOutTest
