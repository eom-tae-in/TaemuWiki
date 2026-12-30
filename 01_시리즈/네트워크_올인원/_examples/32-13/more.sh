# 32-13의 실습에서만 쓰는 이름들.  cd _examples/32-13 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
again() { local s="$1"; shift; export "$@"; dc up -d "$s"; ready; sleep 1; }              # again station REDIS_BREAKER=true    설정을 바꿔 그 앱을 다시 켜요
stuck() { docker pause "net32-$1-1" > /dev/null; }                                        # stuck redis    연결은 받지만 답을 안 해요
gone()  { dc stop -t 1 "$1"; }                                                            # gone kafka     꺼요. 바로 거절당해요
back()  { docker unpause "net32-$1-1" > /dev/null 2>&1; dc start "$1"; }                  # back redis     되돌려요
view()  { me python3 /ex/32-04/view.py "$@"; }                                            # view 200 10    1초에 200번씩 10초 보기
used()  { docker exec "net32-$1-1" sh -c 'cat /sys/fs/cgroup/cpu.stat 2> /dev/null || echo "usage_usec $(($(cat /sys/fs/cgroup/cpuacct/cpuacct.usage) / 1000))"' | sed -n 's/^usage_usec //p'; }
asks()  { me python3 -c 'import sys, urllib.request, urllib.error
for p in ("", "/readiness"):
    try: r = urllib.request.urlopen(f"http://{sys.argv[1]}:8080/actuator/health{p}", timeout=5)
    except urllib.error.HTTPError as e: r = e
    print(f"/actuator/health{p}", r.status, r.read().decode()[:60])' "$1"; }                # asks station   그 앱이 건강하다고 하는지
left()  { dc exec -T db mariadb -ubike -ppractice bike -N -e "SELECT count(*) FROM outbox WHERE sent IS NULL"; }        # 아직 Kafka에 안 보낸 이벤트의 수
drain() { local t=$(date +%s) n; n=$(left); echo "안 보낸 이벤트 ${n}개"; while [ "$(left)" != 0 ]; do sleep 1; done; echo "$(($(date +%s) - t))초 만에 다 보냈어요"; }
