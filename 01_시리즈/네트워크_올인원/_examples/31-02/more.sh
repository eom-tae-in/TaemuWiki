# 31-02의 실습에서만 쓰는 이름들.  cd _examples/31-02 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
X="$D31/../31-02"
# counted 명령 …      명령을 돌리는 동안 대여 서버에서 늘어난 "버림, 오류, 재전송" 숫자를 적어요
counted() { me python3 - save < "$X/moved.py"; "$@" > /dev/null 2>&1; me python3 - < "$X/moved.py"; }
narrow() { in_app rental tc qdisc add dev eth0 root tbf rate "$1mbit" burst 16k latency 20ms; }            # narrow 10          나가는 길을 1초 10Mb로 좁혀요
wide()   { in_app rental tc qdisc del dev eth0 root; }
big()    { me sh -c 'end=$(($(date +%s) + '"$1"')); for i in 1 2 3 4 5 6 7 8; do (while [ $(date +%s) -lt $end ]; do wget -T 5 -qO /dev/null http://rental:8080/actuator/prometheus; done) & done; wait'; }     # big 8     큰 답을 8초 동안 여덟이서 받아요
lazy()   { in_app rental timeout 4 python3 -c 'import socket, time
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.bind(("0.0.0.0", 9999)); time.sleep(9)' & sleep 1.5
           me python3 -c 'import socket
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
for i in range(1000): s.sendto(b"x" * 200, ("rental", 9999))'; wait; }                                                # UDP 1,000개를 안 읽는 앱에 보내요
deaf()   { in_app rental timeout 9 python3 -c 'import socket, time
s = socket.socket(); s.bind(("0.0.0.0", 9998)); s.listen(4); time.sleep(9)' & sleep 1.5
           me sh -c 'for i in $(seq 30); do nc -w 5 rental 9998 < /dev/null & done; wait'; wait; }                    # 받지 않는 앱에 30개가 연결해요
wall()   { in_app rental iptables -I INPUT -p tcp --dport 8080 -m statistic --mode random --probability 0.05 -j DROP; load 40 8; in_app rental iptables -vnL INPUT; in_app rental iptables -F INPUT; }   # 방화벽이 5%를 버려요
