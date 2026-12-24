#!/bin/bash
# 한 파일 프로그램을 실행하고 결과를 _실습/기록/java/에 남겨요.
#   ./run.sh                모두 실행
#   ./run.sh OneBike        이름이 맞는 것만
# 넣을 것: JDK 21. 다른 준비물은 없어요.
cd "$(dirname "$0")"; export LC_ALL=${LC_ALL:-C.UTF-8}; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
OUT=../기록/java; mkdir -p $OUT; want=${1:-}
go() { name=$1; shift; [[ -n $want && $name != $want* ]] && return
  if "$@" > $OUT/$name.txt 2>&1; then echo "통과 $name"; else echo "실패 $name"; cat $OUT/$name.txt; fi; }
# 00장
go OneBike-1 java OneBike.java
go OneBike-100 java OneBike.java 100
go SixOrders java SixOrders.java
go LastStateOnly java LastStateOnly.java
go NoGate java NoGate.java
go Generation java Generation.java
# 01장. taskset은 리눅스 명령이에요. 없으면 코어 하나 실험은 건너뛰어요
if command -v taskset >/dev/null; then
  go OneCore-1 bash -c 'for i in 1 2 3; do taskset -c 0 java OneCore.java; done'
  go Switching-1 taskset -c 0 java Switching.java
  go Switching-1-raw taskset -c 0 java Switching.java raw
fi
go OneCore-4 java OneCore.java
go Switching-4 java Switching.java
go Switching-4-raw java Switching.java raw
go FourWays java FourWays.java
# 02장
go LostUpdate java LostUpdate.java
go TwoRows java TwoRows.java
# 03장
go Judge java Judge.java
# 1부 연습문제의 답
go Answers1-4 java Answers1.java
if command -v taskset >/dev/null; then
  go Answers1-1 taskset -c 0 java Answers1.java
  go Answers1-1-C1 taskset -c 0 java -XX:TieredStopAtLevel=1 Answers1.java
fi
# 04장
go StopFlag java StopFlag.java
go StopFlag-Xint java -Xint StopFlag.java
# 05장
go VolatileCount java VolatileCount.java
go Aba java Aba.java
go LastStock java LastStock.java
go Counters java Counters.java
# 06장
go TwoServices java TwoServices.java
go LockTools java LockTools.java
go LockScope java LockScope.java
# 07장
go WaitForBike java WaitForBike.java
go SwapBikes java SwapBikes.java
go GiveWay java GiveWay.java
go Gates java Gates.java
# 2부 연습문제의 답
go Answers2 java Answers2.java
# 08장
go MapSteps java MapSteps.java
go Snapshot java Snapshot.java
go OneWriter java OneWriter.java
# 09장
go PoolOrder java PoolOrder.java
go EndlessQueue java EndlessQueue.java
go PoolInPool java PoolInPool.java
go PoolSize java PoolSize.java
# 3부 연습문제의 답
go Answers3 java Answers3.java
# 10장
go StillRunning java StillRunning.java
go WhoRuns java WhoRuns.java
go AllTogether java AllTogether.java
go TimeBudget java TimeBudget.java
go WhoAmI java WhoAmI.java
# 11장. Java 25와 비교하려면 docker가 있어야 해요
go ManyVirtual java ManyVirtual.java
go Pinned-21 java Pinned.java
if command -v docker >/dev/null; then
  go Pinned-25 docker run --rm -v "$PWD":/w:ro -w /w eclipse-temurin:25 java Pinned.java
fi
# 29장
go RewardReplay java RewardReplay.java
go TwoMaps java TwoMaps.java
