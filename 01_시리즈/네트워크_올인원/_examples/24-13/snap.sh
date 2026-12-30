#!/bin/sh
# 고치기 전에 지금 모습을 폴더 하나에 남겨요.  sh snap.sh   (읽기만 해요)
d=/tmp/snap-$(date +%m%d-%H%M%S); mkdir -p "$d"; cd "$d" || exit 1
date              > when.txt
ss -s             > ss-sum.txt
ss -tanpoi        > ss-tcp.txt      # 연결마다의 상태, 줄, 재전송
ss -lntp          > ss-listen.txt   # 문과 그 줄
nstat -az         > nstat.txt       # 넘친 수. 1분 뒤에 한 번 더 떠서 견줘요
ip -s link        > link.txt
ip route          > route.txt
cat /etc/resolv.conf > dns.txt
conntrack -S      > conntrack.txt 2>&1
echo "$d"; ls "$d" | wc -l
