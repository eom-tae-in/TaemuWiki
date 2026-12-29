#!/bin/bash
# 같은 부하를 세 가지 GC로 돌리고, JVM이 실행을 멈춘 시간을 기록에서 모아요. 힙은 512MB로 같게 둬요
source_dir=$(cd "$(dirname "$0")" && pwd); T=$(mktemp -d); trap 'rm -rf $T' EXIT
javac -d $T $source_dir/Pause.java
for g in Serial G1 Z; do
  java -Xms512m -Xmx512m -XX:+Use${g}GC -Xlog:safepoint,gc:file=$T/$g.log -cp $T Pause > $T/$g.out
  grep -oE "Total: +[0-9]+ ns" $T/$g.log | grep -oE "[0-9]+" |
    awk -v g=$g '{n++; s+=$1; if($1>m) m=$1} END {printf "%-7s 멈춤 %4d번, 합계 %6.0f ms, 가장 긴 멈춤 %7.2f ms\n", g, n, s/1e6, m/1e6}'
  echo "        $(cat $T/$g.out)"
  grep -oE "Allocation Stall \(main\) [0-9.]+ms" $T/$g.log | grep -oE "[0-9.]+ms" |
    awk '{n++; if($1+0>m) m=$1+0} END {if(n) printf "        자리가 날 때까지 기다림(Allocation Stall) %d번, 가장 긴 것 %.1f ms\n", n, m}'
done
