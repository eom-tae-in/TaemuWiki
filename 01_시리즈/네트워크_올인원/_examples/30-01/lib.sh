# PART 30 실습에서 함께 쓰는 짧은 이름들.  cd _examples/30-01 && . ./lib.sh && up30
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
F30="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# up30   바깥과 끊긴 상자를 켜고 그 안에 app, app2, dns, db, pay를 만들어요
up30() { docker image inspect netlab-t:1 >/dev/null 2>&1 || docker build -q -t netlab-t:1 "$F30/../24-01" >/dev/null
  docker image inspect netlab-f:1 >/dev/null 2>&1 || docker build -q -t netlab-f:1 "$F30" >/dev/null
  down30; docker run -d --init --name net30 --hostname field --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN --cap-add SYS_PTRACE \
    --security-opt apparmor=unconfined --security-opt seccomp=unconfined -v "$F30:/field:ro" -v "$F30/..:/ex:ro" netlab-f:1 >/dev/null
  docker exec net30 bash /field/field.sh; }
down30() { docker rm -f net30 >/dev/null 2>&1; true; }
on()   { local h=$1; shift; docker exec -i net30 ip netns exec "$h" "$@"; }        # on app ss -tn         그 컴퓨터에서 명령을 돌려요
bg()   { local h=$1; shift; docker exec -d net30 ip netns exec "$h" sh -c 'exec "$@" >> /run/field/$0.log 2>&1' "$h" "$@"; }   # 뒤에서 돌려요. 글은 /run/field/컴퓨터.log
door() { local h=$1 p=${2:-8080}; bg "$h" java -cp /tmp/c Door "$p" ${3:-}; until [ -n "$(on "$h" ss -Hltn "sport = :$p")" ]; do sleep 0.1; done; }   # door pay 8080   그 컴퓨터에서 문을 열어요
shut() { on "$1" sh -c "ss -Hltnp 'sport = :${2:-8080}' | grep -o 'pid=[0-9]*' | cut -d= -f2 | sort -u | xargs -r kill; while [ -n \"\$(ss -Hltn 'sport = :${2:-8080}')\" ]; do sleep 0.05; done"; }         # shut pay 8080   그 문의 프로그램을 꺼요
ask()  { on app java -Djava.net.preferIPv4Stack=true ${JOPT:-} -cp /tmp/c Ask "$@"; }        # ask http://pay.example.com:8080/ n=3 every=1000   JOPT=-D... 를 앞에 두면 자바의 옵션이 돼요
name() { docker exec net30 sh -c "sed -i '/^host-record=$1,/d' /run/field/names.conf; [ -z '${2:-}' ] || echo 'host-record=$1,${2:-}' >> /run/field/names.conf"; dnsoff; dnson; }   # name pay.example.com 198.51.100.78   이름의 주소를 바꿔요. 주소가 없으면 지워요
dnsoff() { on dns sh -c 'kill $(cat /run/field/dns.pid) 2>/dev/null; while pgrep -F /run/field/dns.pid >/dev/null 2>&1; do sleep 0.05; done'; }                       # DNS 서버를 꺼요
dnson()  { on dns dnsmasq --conf-file=/run/field/names.conf --log-facility=/run/field/dns.log --pid-file=/run/field/dns.pid; }                                        # 다시 켜요
drop() { on gw nft "add table ip cut; add chain ip cut f { type filter hook forward priority 0; }; add rule ip cut f $*"; }   # drop tcp dport 8080 drop    gw에서 규칙을 더해요
heal() { on gw nft delete table ip cut 2>/dev/null; true; }                                                                  # gw의 규칙을 모두 지워요
order() { bg app java -Xmx256m -cp /tmp/c Order "$@"; until [ -n "$(on app ss -Hltn 'sport = :8080')" ]; do sleep 0.1; done; }                                      # order threads=20 read=2000    app에서 주문 서비스를 켜요
crowd() { on app2 java -Xmx512m -cp /tmp/c Crowd http://10.0.10.87:8080/ "$@"; }                                                                                  # crowd rate=100 sec=20    app2에서 손님을 보내요
sheet() { docker exec net30 tail -n "${1:-20}" /run/field/app.log; }                                                                                              # 주문 서비스가 적은 숫자
late()  { on "$1" python3 -c "import urllib.request as u; u.urlopen('http://127.0.0.1:${3:-8080}/set?ms=$2').read()"; }                                            # late pay 3000    그 서버의 모든 답을 늦춰요
