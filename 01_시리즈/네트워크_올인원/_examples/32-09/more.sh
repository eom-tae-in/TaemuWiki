# 32-09의 실습에서만 쓰는 이름들.  cd _examples/32-09 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
again()   { export "$@"; dc up -d after; ready; load 20 3 > /dev/null; }        # again AREA=true    설정을 바꿔 뒷일 서비스를 다시 켜요
used()    { docker exec "net32-$1-1" sh -c 'cat /sys/fs/cgroup/cpu.stat 2> /dev/null || echo "usage_usec $(($(cat /sys/fs/cgroup/cpuacct/cpuacct.usage) / 1000))"' | sed -n 's/^usage_usec //p'; }
# screens 500 [area]    화면 500개를 붙이고, 10초 동안 1초에 20명씩 빌리고 반납해요. 지도 서버가 쓴 CPU도 적어요(100%가 CPU 하나)
screens() { local u; ( sleep 3; load 20 12 100 > /dev/null ) & sleep 1; u=$(used live); me python3 /ex/32-09/screens.py "$1" 10 $2; echo "지도 서버의 CPU $((($(used live) - u) / 130000))%"; wait; }
# lag       소비자 그룹마다 아직 안 읽은 이벤트의 수
lag()     { dc exec -T kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --all-groups 2> /dev/null | awk '$6 ~ /^[0-9]+$/ { n[$1] += $6 } END { for (g in n) print g "\t" n[g] }' | sort; }
