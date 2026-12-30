# 33-02의 실습에서 쓰는 이름들.  cd _examples/33-02 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
S2="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
box() { docker exec -i net3302 "$@"; }
on()  { local h=$1; shift; box ip netns exec "$h" "$@"; }
# up        컴퓨터 둘(phone 10.0.0.1, shop 10.0.0.2)을 상자 안에 만들어요. 바깥과는 끊겨 있어요
up() { docker image inspect netlab-bpf:1 > /dev/null 2>&1 || docker build -q -t netlab-bpf:1 "$S2" > /dev/null
       docker rm -f net3302 > /dev/null 2>&1; docker run -d --init --name net3302 --network none --privileged -v "$S2:/w:ro" netlab-bpf:1 > /dev/null
       box sh -ec 'ip netns add phone; ip netns add shop; ip link add eth0 netns phone type veth peer name eth0 netns shop
         for x in "phone 1" "shop 2"; do set -- $x; ip -n $1 addr add 10.0.0.$2/24 dev eth0; ip -n $1 link set lo up; ip -n $1 link set eth0 up; ip netns exec $1 ethtool -K eth0 tx off > /dev/null; done
         mount -t bpf bpf /sys/fs/bpf 2> /dev/null || true; mount -t tracefs t /sys/kernel/tracing 2> /dev/null || true
         gcc=clang; I="-I/usr/include/$(uname -m)-linux-gnu"; $gcc -O2 -g -target bpf $I -c /w/door.c -o /tmp/door.o; $gcc -O2 -g -target bpf $I -DCARELESS -c /w/door.c -o /tmp/careless.o; $gcc -O2 /w/send.c -o /tmp/send'
       docker exec -d net3302 ip netns exec shop python3 -m http.server 80 > /dev/null; on shop nft "add table ip f; add chain ip f i { type filter hook input priority 0; }; add rule ip f i tcp dport 82 drop"
       echo "컴퓨터 둘과 프로그램이 준비됐어요"; }
down() { docker rm -f net3302 > /dev/null 2>&1; }
hang()  { on shop ip link set dev eth0 xdpdrv obj /tmp/door.o sec xdp; }            # 문턱(XDP)에 프로그램을 걸어요
take()  { on shop ip link set dev eth0 xdpdrv off; }                                # 떼요
key()   { printf '%d %d' $(($1 % 256)) $(($1 / 256)); }
block() { box bpftool map update name blocked key $(key $1) value 0 0 0 0 0 0 0 0; }  # block 9999    목록에 더해요. 프로그램은 그대로예요
allow() { box bpftool map delete name blocked key $(key $1); }
# ask 9999      phone이 그 포트로 세 번 묻고, shop의 tcpdump에 몇 개 보였는지와 앱이 몇 개 받았는지 말해요
ask()   { box sh -c "ip netns exec shop timeout 4 socat -u UDP-RECV:$1 - > /tmp/app 2> /dev/null & ip netns exec shop timeout 4 tcpdump --immediate-mode -lnni eth0 udp port $1 2> /dev/null > /tmp/dump & sleep 1.5
          for i in 1 2 3; do echo hi | ip netns exec phone socat - UDP-SENDTO:10.0.0.2:$1; done; wait
          echo \"$1번: tcpdump에 \$(grep -c IP /tmp/dump)개, 앱에 \$(wc -l < /tmp/app)개\""; }
seen()  { box bpftool map dump name blocked | python3 -c "import json,sys; [print(f\"{e['key']}번에서 버린 것 {e['value']}개\") for e in json.load(sys.stdin)]"; }
# watch 8 visit   그 초 동안 연결을 지켜보면서 뒤의 일을 해요. 이 상자의 것만 보여 줘요
watch() { local n=$1; shift; ( box sh -c "timeout $n bpftrace /w/who.bt 2> /dev/null | grep '10\.0\.0\.'" & sleep 3; "$@" > /dev/null 2>&1; wait ); }
# host 5     이 컴퓨터(커널)에서 그동안 맺어진 연결을 프로그램마다 세요. 다른 컨테이너의 것도 나와요
host()  { box sh -c "timeout $1 bpftrace -e 'tracepoint:sock:inet_sock_set_state /args->newstate == 2/ { @[comm] = count(); }' 2> /dev/null | grep '^@'"; }
# visit      phone이 shop의 문 셋을 두드려요. 80은 열려 있고, 81은 닫혀 있고, 82는 말없이 버려요
visit() { local p; for p in 80 81 82; do on phone curl -s -o /dev/null -m 2 http://10.0.0.2:$p/; done; }
# rate 이름   phone이 3초 동안 작은 UDP를 쏟을 때 1초에 몇 개를 처리하는지 재요. 바깥으로는 안 나가요
rate()  { printf '%-14s ' "$1"; on phone /tmp/send 10.0.0.2 9999 3; }
hear()  { docker exec -d net3302 ip netns exec shop socat -u UDP-RECV:9999 /dev/null; sleep 0.3; }                    # 앱이 받아서 버려요
hush()  { box pkill socat; on shop nft "add rule ip f i udp dport 9999 drop"; }                                      # 방화벽이 버려요
