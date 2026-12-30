# 24-06 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-06/more.sh && up
resolv() { town sh -c 'n=$1; shift; printf "%s\n" "$@" > /etc/netns/$n/resolv.conf' sh "$@"; }   # resolv laptop "줄" "줄"   그 컴퓨터의 resolv.conf를 새로 써요
cache() { docker exec -d net2401 ip netns exec isp dnsmasq --no-daemon --conf-file=/dev/null --no-resolv --no-hosts --listen-address=192.0.2.1 \
  --bind-interfaces --server=192.0.2.53; sleep 0.3; }                 # 사업자(192.0.2.1)에 답을 기억해 두는 리졸버를 하나 켜요. 모르는 것은 192.0.2.53에 물어요
change() { town sh -c "sed 's/^host-record=api.*/host-record=api.example.com,$1/' /town/dns.conf > /run/town/dns2.conf; kill \$(ip netns pids dns); sleep 0.3
  ip netns exec dns dnsmasq --conf-file=/run/town/dns2.conf --log-facility=/run/town/dns.log"; sleep 0.3; }                     # change 198.51.100.21   원본의 주소를 바꿔요
