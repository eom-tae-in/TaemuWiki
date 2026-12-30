#!/bin/sh
# 가상 회선 tun0을 만들고, 나가는 패킷을 UDP에 담아 link에게 보내요. 사용: host.sh <내 주소>
# 회선이 생기면 그 길에 쓸 혼잡 제어(기본 cubic)를 정해요. 컴퓨터의 기본값에 따라 결과가 달라지지 않게 하려는 거예요
(for i in $(seq 50); do
  ip route replace 10.99.0.0/24 dev tun0 src "$1" congctl "${CC:-cubic}" 2> /dev/null && break; sleep 0.1
done) &
exec socat -b 2048 "TUN:$1/24,up,iff-no-pi,tun-name=tun0" UDP4-DATAGRAM:172.28.60.2:9000,bind=:9000,sourceport=9000
