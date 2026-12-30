# 25-02 실습에서 쓰는 이름들.  cd _examples/25-01 && . ./lib.sh && . ../25-02/more.sh && up
two() { server /ex/25-02/two.sh; }                                         # two                두 번째 서버(10.0.10.2)를 켜요
server2() { docker exec -i net2501 nsenter --net=/run/netns/s2 env DOCKER_HOST=unix:///run/two.sock "$@"; }   # server2 docker ps
join() { server docker swarm init --advertise-addr 10.0.10.1 > /dev/null    # join               두 서버를 한 무리(swarm)로 묶어요
  server2 docker swarm join --token "$(server docker swarm join-token -q worker)" 10.0.10.1:2377; }
inside() { local c=$1; shift; server sh -c 'p=$(docker inspect -f "{{.State.Pid}}" $1); shift; exec nsenter -t $p -n "$@"' sh "$c" "$@"; }   # inside web ss -ltn   서버의 명령을 그 컨테이너의 네트워크에서
rtt()  { inside "$1" ping -q -c 300 -i 0.002 203.0.113.10 | awk -F/ '/rtt/ {printf "왕복 %.0f마이크로초\n", $5 * 1000}'; }                      # rtt web            손님까지의 왕복
flow() { docker exec -d net2501 ip netns exec guest iperf3 -s -1 -B 203.0.113.10; sleep 0.3; inside "$1" iperf3 -c 203.0.113.10 -t 2 -f g | awk '/receiver/ {print "초당 " $7 "기가비트"}'; }   # flow web   손님에게 2초 동안 보내요
