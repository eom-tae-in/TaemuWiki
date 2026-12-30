#!/bin/sh
# a에서 b로 데이터를 보내며 혼잡 창(cwnd)이 자라는 모습을 적어요.
# 사용: cwnd.sh <혼잡 제어: cubic|reno|bbr> <보낼 MB> <적는 간격(초)> [처음 cwnd]
ip route change 10.99.0.0/24 dev tun0 src 10.99.0.10 congctl "$1" ${4:+initcwnd $4}   # 이 경로에만 혼잡 제어를 지정해요
ip tcp_metrics flush all >/dev/null 2>&1                                                # 지난 연결에서 배운 값을 지워요
start=$(date +%s%N)
socat -u -b 65536 OPEN:/dev/zero,readbytes=$(($2 * 1000000)) TCP4:10.99.0.80:9000 & pid=$!
echo "시각(ms) cwnd ssthresh rtt(ms) 재전송누적"
while kill -0 $pid 2>/dev/null; do
  line=$(ss -Htin state established 'dport = :9000' | tail -1)
  case "$line" in *cwnd:*) echo "$line" | tr ' ' '\n' | awk -F: -v t=$((($(date +%s%N) - start) / 1000000)) '
    $1=="cwnd"{c=$2} $1=="ssthresh"{s=$2} $1=="rtt"{split($2,r,"/")} $1=="retrans"{split($2,q,"/")}
    END{printf "%6d %5d %8s %7.1f %4d\n", t, c, (s==""?"-":s), r[1], q[2]}';; esac
  sleep "$3"
done
ms=$((($(date +%s%N) - start) / 1000000))
echo "끝: ${ms}ms, 평균 $(($2 * 8000 / ms))Mbit/s"
