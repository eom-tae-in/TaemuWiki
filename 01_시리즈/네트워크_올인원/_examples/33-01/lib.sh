# 33-01의 실습에서 쓰는 이름들.  cd _examples/33-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
S1="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
box() { docker exec -i net3301 "$@"; }
on()  { local h=$1; shift; box ip netns exec "$h" "$@"; }                       # on seoul ping 10.2.0.10
# up        스위치 셋과 컴퓨터 둘을 만들어요. 스위치에는 아직 길이 하나도 없어요
up()  { docker image inspect netlab-t:1 > /dev/null 2>&1 || docker build -q -t netlab-t:1 "$S1/../24-01" > /dev/null
        docker rm -f net3301 > /dev/null 2>&1
        docker run -d --init --name net3301 --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN --security-opt apparmor=unconfined --security-opt seccomp=unconfined \
          -v "$S1:/w:ro" netlab-t:1 > /dev/null && box bash /w/town.sh; }
down() { docker rm -f net3301 > /dev/null 2>&1; }
# brain split    제어기를 켜요. short는 모두 가장 짧은 길로, split은 양을 보고 나눠요
brain() { stop; docker exec -d net3301 sh -c "ip netns exec brain python3 -u /w/brain.py $1 > /tmp/brain.log 2>&1"; sleep "${2:-1.5}"; }
stop()  { box pkill -f brain.py; sleep 0.3; }                                   # 제어기만 꺼요. 스위치는 그대로예요
told()  { box cat /tmp/brain.log; }                                             # 제어기가 한 말
routes() { local s; for s in s1 s2 s3; do echo "$s: $(on $s ip route | grep '^10\.[12]\.0\.' | grep via | tr -s ' ' | sed 's/ $//' | tr '\n' ',' )"; done; }
reach() { on seoul ping -i 0.2 -c "${2:-5}" -W 1 "$1" | tail -2 | head -1; }     # reach 10.2.0.10
cut()   { on s1 ip link set to-s2 down; }                                       # 서울과 부산을 바로 잇는 선을 끊어요
mend()  { on s1 ip link set to-s2 up; }
# both 8 5  두 컴퓨터로 8Mbps씩 5초 동안 함께 보내고, 받은 양과 잃은 비율을 봐요
both()  { local a; for a in 10 20; do on busan iperf3 -s -1 -D -B 10.2.0.$a > /dev/null; done; sleep 0.5
          ( for a in 10 20; do on seoul iperf3 -u -b "$1M" -t "$2" -l 1200 -c 10.2.0.$a -J > /tmp/i3301.$a & done; wait )
          for a in 10 20; do python3 -c "import json,sys; e=json.load(open(sys.argv[1]))['end']; r=e.get('sum_received') or e['sum']; print(f'10.2.0.{sys.argv[2]}  받음 {r[\"bits_per_second\"]/1e6:.1f}Mbps  잃음 {e[\"sum\"][\"lost_percent\"]:.0f}%')" /tmp/i3301.$a $a; done; }
# hold 12   그 초만큼 0.1초마다 하나씩 보내고, 답이 없던 때가 얼마나 길었는지 봐요
hold()  { on seoul ping -D -i 0.1 -c "$(($1 * 10))" -W 1 10.2.0.10 | python3 -c "
import re,sys; t=[float(m) for m in re.findall(r'\[(\d+\.\d+)\].*time=', sys.stdin.read())]; g=max([b-a for a,b in zip(t,t[1:])] or [0]); print(f'답 {len(t)}/$(($1 * 10)), 가장 오래 끊긴 시간 {g:.1f}초')"; }
later() { ( sleep "$1"; shift; "$@" ) > /dev/null 2>&1 & }                      # later 3 cut    3초 뒤에 해요
# guard     대전 스위치(s3)에 작은 방화벽 프로그램을 켜요. 22번 포트만 버려요
guard() { on s3 nft "add table ip fw; add chain ip fw f { type filter hook forward priority 0; }; add rule ip fw f tcp dport 22 counter drop; add rule ip fw f counter accept"; }
# door 10.2.0.20 22    그 문이 열리는지 봐요
door()  { on busan sh -c "ss -ltn | grep -q '$1:$2 ' || (socat TCP-LISTEN:$2,bind=$1,fork,reuseaddr EXEC:true &) ; sleep 0.2" > /dev/null; on seoul nc -z -w 1 "$1" "$2" 2> /dev/null && echo "$1:$2 열림" || echo "$1:$2 답 없음"; }
