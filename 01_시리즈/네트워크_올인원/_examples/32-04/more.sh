# 32-04의 실습에서만 쓰는 이름들.  cd _examples/32-04 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
view()   { me python3 /ex/32-04/view.py "$@"; }             # view 200 10      1초에 200번씩 10초.   view 200 10 7  은 7번 대여소만
again()  { export "$@"; dc up -d station; ready; sleep 1; }        # again TTL=0     설정을 바꿔 대여소 서비스를 다시 켜요
used()   { docker exec "net32-$1-1" sh -c 'cat /sys/fs/cgroup/cpu.stat 2> /dev/null || echo "usage_usec $(($(cat /sys/fs/cgroup/cpuacct/cpuacct.usage) / 1000))"' | sed -n 's/^usage_usec //p'; }
# peak 1972   1초에 그만큼 10초 동안 부르고, 그동안 DB와 앱이 쓴 CPU를 적어요(100%가 CPU 하나)
peak()   { local d a; d=$(used db); a=$(used station)
           docker run --rm --network net32_default -v "$D32/../32-04/peak.js:/p.js:ro" -e RATE="$1" grafana/k6:2.4.0 run -q /p.js | grep -E "http_req_duration|http_reqs|dropped" | sed 's/\.\.*:/:/; s/^ */  /'
           echo "  CPU  DB $((($(used db) - d) / 100000))%  앱 $((($(used station) - a) / 100000))%"; }
stale()  { me python3 /ex/32-04/stale.py; }                 # 빌린 뒤 화면의 수가 언제 바뀌는지
