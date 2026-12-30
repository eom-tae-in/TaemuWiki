# 24-09 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-09/more.sh && up
# 컨테이너를 올릴 서버는 app(10.0.10.87)이에요. 내 Linux에서 해 볼 때는 host를 sudo로 바꿔요
host() { docker exec -i net2401 nsenter --net=/run/netns/app "$@"; }                          # host 명령        서버에서
in_()  { local n=$1; shift; host ip netns exec "$n" "$@"; }                                   # in_ c1 명령      작은 네트워크 c1에서
web()  { docker exec -d net2401 ip netns exec "$1" python3 /ex/24-09/web.py "$1"; sleep 0.4; }          # web c1          80번 포트에서 자기 이름을 답하는 웹 서버
# can c1   c1에서 세 곳으로 ping을 한 번씩. 이웃(c2), 서버, 서버 밖(로드밸런서)
can()  { local a r; for a in "이웃 172.18.0.3" "서버 172.18.0.1" "바깥 10.0.0.50"; do
  r=$(in_ "$1" ping -c 1 -W 1 ${a#* } 2>&1); case $r in *" 0% packet"*) r=돼요;; *unreachable*) r='갈 길이 없어요';; *) r='답이 없어요';; esac; echo -n "${a% *}: $r   "; done; echo; }
# net_all   네 단계를 한꺼번에 만들어요(이미 만든 것이 없을 때만)
net_all() { host ip link add br0 type bridge; host ip addr add 172.18.0.1/24 dev br0; host ip link set br0 up; for i in 1 2; do host ip netns add c$i
    host ip link add v$i type veth peer name eth0 netns c$i; host ip link set v$i master br0 up; in_ c$i ip link set lo up; in_ c$i ip link set eth0 up
    in_ c$i ip addr add 172.18.0.$((i+1))/24 dev eth0; in_ c$i ip route add default via 172.18.0.1; done
  host sysctl -qw net.ipv4.ip_forward=1; host iptables -t nat -A POSTROUTING -s 172.18.0.0/24 -o eth0 -j MASQUERADE; }
