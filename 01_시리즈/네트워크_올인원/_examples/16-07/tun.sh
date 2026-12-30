# 가상 회선 tun0을 만들고, 나가는 패킷을 UDP에 담아 link에게 보내요. 사용: tun.sh <내 주소>
exec socat -b 2048 "TUN:$1/24,up,iff-no-pi,tun-name=tun0" UDP4-DATAGRAM:172.28.74.2:9000,bind=:9000,sourceport=9000
