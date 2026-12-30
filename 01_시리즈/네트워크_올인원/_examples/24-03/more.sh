# 24-03 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-03/more.sh && up
sea()   { town sh -c "echo '$1 $2' > /run/sea"; sleep 0.4; }        # sea 5 10    긴 선이 한쪽마다 5ms 늦추고 10%를 잃어요
limit() { for r in router isp cloud; do on $r sysctl -qw net.ipv4.icmp_ratelimit=$1; done; }   # limit 0   길의 기계들이 답을 안 아껴요(처음 값 1000)
narrow() { on isp ip link set up0 mtu $1; on cloud ip link set edge0 mtu $1; }                 # narrow 1400   긴 선이 이 크기까지만 받아요
odds()  { town bash -c 'z=0; for i in $(seq 100); do ip netns exec laptop ping -q -c '"$1"' -i 0.002 198.51.100.20 | grep -q " 0% packet" && z=$((z+1)); done
  echo "ping '"$1"'번을 100회 해 보니 손실이 0%로 보인 것 $z회"'; }
