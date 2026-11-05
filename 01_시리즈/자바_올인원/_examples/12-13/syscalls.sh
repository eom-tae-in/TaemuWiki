#!/bin/sh
# ①의 write 시스템 콜 횟수를 strace로 세요 (리눅스, strace 필요)
cd "$(dirname "$0")"
[ -d out ] || javac -d out ProcDemo.java
for mode in println print buffered err; do
  strace -f -qq -e trace=write -o /tmp/strace.$$ java -cp out ProcDemo spam $mode 10000 >/dev/null 2>/dev/null
  fd=1; [ $mode = err ] && fd=2
  n=$(grep -c "write($fd," /tmp/strace.$$)
  echo "$mode × 10,000 → fd $fd 에 write $n 번"
done
rm -f /tmp/strace.$$
