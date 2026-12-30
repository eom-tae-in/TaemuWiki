# 30-47에서 더 쓰는 짧은 이름들.  cd _examples/30-47 && . ./more.sh && ride_up && change base.yaml
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-11/more.sh"
D47="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
change() { with "../30-47/$1"; }                                               # change base.yaml   이 폴더의 설정을 더해요
reports() { k exec -i pay -- python3 - ride "$1" < "$D47/reports.py"; }
# exits    꺼지는 앱의 종료 코드를 나오는 대로 적어요
exits() { k get pods -l app=ride -w -o 'custom-columns=POD:.metadata.name,EXIT:.status.containerStatuses[0].state.terminated.exitCode' 2> /dev/null | awk '$2 ~ /^[0-9]+$/ { print $1, "종료 코드", $2; fflush() }'; }
# deploy47    30초 동안 손님을 보내며, 10초째에 새 판으로 바꿔요. 끝나면 꺼진 앱의 종료 코드와 마지막 로그를 보여요
deploy47() { local e l; : > /tmp/exits; : > /tmp/logs; exits > /tmp/exits & e=$!; k logs -l app=ride -f --tail 0 --max-log-requests 9 > /tmp/logs 2>&1 & l=$!
  { sleep 10; k rollout restart deploy/ride > /dev/null; } & reports 30; sort -u /tmp/exits; grep -hoE "(Commencing|Graceful|Shutdown phase) .*" /tmp/logs | sort | uniq -c; kill $e $l 2> /dev/null; }
