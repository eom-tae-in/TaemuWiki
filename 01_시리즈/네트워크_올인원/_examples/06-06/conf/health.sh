#!/bin/sh
# 06-11: 서비스가 실제로 답할 때만 주소를 알려요. svc에서 실행해요. 쓰는 법: sh /conf/health.sh
# 바꿀 값: check의 명령(DNS면 dig, HTTP면 curl), 확인 간격, 실패와 성공의 횟수
check() { nc -w 1 198.51.100.10 80 < /dev/null | grep -q AS; }
bgp() { vtysh -c 'conf t' -c 'router bgp 64499' -c 'address-family ipv4' -c "$1 198.51.100.0/24"; }
fail=0; ok=0; up=1
while sleep 1; do
  if check; then ok=$((ok + 1)); fail=0; else fail=$((fail + 1)); ok=0; fi
  if [ $up = 1 ] && [ $fail -ge 3 ]; then bgp 'no network'; up=0; echo "$(date +%T) 3번 실패: 광고를 거둠"; fi
  if [ $up = 0 ] && [ $ok -ge 12 ]; then bgp network; up=1; echo "$(date +%T) 12번 성공: 다시 알림"; fi
done
