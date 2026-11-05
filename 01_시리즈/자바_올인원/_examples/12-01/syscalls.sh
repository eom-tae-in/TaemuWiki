#!/bin/sh
# 읽는 방식별로 그 파일에 대한 read 시스템 콜 횟수를 세요 (리눅스, strace 필요)
# 사용법: sh syscalls.sh   (먼저 javac -d out SysCount.java, 그리고 IoBasics 2로 data/4mb.bin 생성)
# strace가 시스템 콜마다 멈춰 기록해서 raw는 1분 넘게 걸려요
F=data/1mb.bin
[ -f $F ] || head -c 1048576 data/4mb.bin > $F
for m in ${MODES:-raw buffered bulk all}; do
  strace -f -y -e trace=read,pread64 -o trace.$m.txt java -cp out SysCount $m $F > /dev/null 2>&1
  n=$(grep -c "1mb.bin>" trace.$m.txt)
  sizes=$(grep "1mb.bin>" trace.$m.txt | grep -E ', [0-9]+\) += +-?[0-9]+' | sed -E 's/.*, ([0-9]+)\) *= *(-?[0-9]+).*/\1→\2/' | sort | uniq -c | sort -rn | head -3 | awk '{printf "%s×%s ", $2, $1}')
  echo "$m: 1mb.bin에 대한 read 시스템 콜 $n번  (요청 크기→받은 크기 × 횟수: $sizes)"
done
rm -f trace.*.txt
