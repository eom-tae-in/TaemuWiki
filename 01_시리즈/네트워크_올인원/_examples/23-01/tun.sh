# 가상 회선 tun0을 만들고, 나가는 패킷을 UDP에 담아 link에게 보내요. 사용: tun.sh <내 주소> [더 가질 주소…]
first=$1; shift
( until ip link show tun0 >/dev/null 2>&1; do sleep 0.1; done; for a; do ip addr add "$a/16" dev tun0; done ) &
exec socat -b 2048 "TUN:$first/16,up,iff-no-pi,tun-name=tun0" UDP4-DATAGRAM:172.28.87.2:9000,bind=:9000,sourceport=9000
