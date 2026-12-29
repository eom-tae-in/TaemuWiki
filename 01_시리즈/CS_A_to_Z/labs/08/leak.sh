#!/bin/bash
# 힙 64MB로 돌리고, GC가 끝난 직후의 사용량이 어떻게 변하는지 봐요
D=$(cd "$(dirname "$0")" && pwd); T=$(mktemp -d); trap 'rm -rf $T' EXIT; javac -d $T $D/Leak.java
one() { java -Xmx64m -XX:+UseG1GC -Xlog:gc:file=$T/$1.log -cp $T Leak $2 > $T/$1.out 2>&1; }
( one leak & P=$!; sleep 2.5; J=$(pgrep -P $P -f "Leak"); jcmd ${J:-$P} GC.class_histogram | sed -n '3,8p' > $T/histo; wait ) & one limited 2000 & wait
for n in leak limited; do
  [ $n = leak ] && echo "[그냥 쌓기]" || echo "[2,000개만 남기기]"
  echo "  GC 직후 사용량(MB): $(grep -oE "Pause.*->[0-9]+M" $T/$n.log | grep -oE "[0-9]+M$" | tr -d M | awk '{a[NR]=$1} END {s=NR>10?NR/10:1; for(i=1;i<=NR;i+=s) printf "%s ", a[int(i)]}')"
  echo "  Full GC $(grep -c "Pause Full" $T/$n.log)번"; grep -E "OutOfMemory|끝까지" $T/$n.out | head -1
done
echo "[2.5초 뒤, 그냥 쌓는 쪽의 객체 순위]"; cat $T/histo
