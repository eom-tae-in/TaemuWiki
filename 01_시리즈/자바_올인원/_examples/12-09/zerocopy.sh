#!/bin/sh
# ⑦을 strace로: 보내는 쪽의 write·sendfile 시스템 콜 수 (리눅스, strace 필요)
for how in stream transfer; do
  strace -f -c -e trace=write,sendfile -o zc.$how.txt java -cp out MapDemo child send $how > /dev/null 2>&1
  echo "$how: $(awk '$NF=="write"{printf "write %s번 ", $4} $NF=="sendfile"{printf "sendfile %s번 ", $4}' zc.$how.txt)"
done
rm -f zc.*.txt
