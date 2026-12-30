# 24-12 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-12/more.sh && up
. "$T/../24-09/more.sh"                                              # host 명령, net_all, in_ c1
serve() { host sh -c 'kill $(ss -ltnpH "sport = 9000" | grep -o "pid=[0-9]*" | cut -d= -f2) 2> /dev/null; true'; docker exec -d net2401 ip netns exec app python3 /ex/24-12/slow.py; sleep 0.4; }   # serve   느린 서버를 (다시) 켜요
line()  { host ss -ltnH 'sport = 9000' | awk '{print "줄의 길이 " $3}'; }                                       # line    지금 서버의 줄
burst() { host nstat -n; on lb python3 /ex/24-12/burst.py; host nstat -z TcpExtListenOverflows | awk 'NR > 1 {print "줄이 넘친 횟수 " $2}'; }   # burst   한꺼번에 200개
speed() { docker exec -d net2401 ip netns exec c2 iperf3 -s -1; sleep 0.3; in_ c1 iperf3 -c 172.18.0.3 -t 2 -f g | awk '/receiver/ {print "초당 " $7 "기가비트"}'; }   # speed   c1에서 c2로 2초 동안 보낸 속도
