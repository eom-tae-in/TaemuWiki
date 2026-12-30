# PART 20 실습에서 함께 쓰는 짧은 이름들.  cd _examples/20-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
DC="docker compose -f $(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/compose.yaml"; EX="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")/.." && pwd)"
up() { $DC up -d "$@" 2>&1 | grep -i error; for _ in $(seq 60); do mina curl -s -m 1 -o /dev/null www.example.com/health && return; sleep 0.3; done; echo "서버가 답하지 않아요"; }
on() { $DC exec -T "$@"; }                              # on web1 명령   그 컴퓨터에서 실행해요
mina() { on mina "$@"; }; jun() { on jun "$@"; }; gate() { on gate "$@"; }
box() { docker run --rm --network container:net2001-mina-1 -v "$EX:/ex:ro" netlab-c:1 "$@"; }   # mina의 자리에서 JDK가 있는 상자로 실행해요
# at_gate 이름 [docker run 옵션] 이미지 [명령]   gate의 네트워크를 함께 쓰는 프록시를 켜요. 같은 이름은 갈아 끼워요
at_gate() { local n=$1; shift; docker rm -f "p-$n" >/dev/null 2>&1; docker run -d --name "p-$n" --network "container:net2001-gate-1" -v "$EX:/ex:ro" "$@" >/dev/null; sleep 1.2; docker ps -q --filter "name=^p-$n\$" | grep -q . || docker logs "p-$n" 2>&1 | tail -4; }     # 바로 꺼졌으면 까닭을 보여 줘요
front() { at_gate nginx -v "$EX/$1:/etc/nginx/nginx.conf:ro" "${@:2}" nginx:1.30; }                 # front 20-01/reverse.conf   문에 nginx를 켜요
squid() { at_gate squid -v "$EX/$1:/etc/squid/squid.conf:ro" ubuntu/squid:latest; }               # squid 20-01/forward.conf   문에 포워드 프록시를 켜요
haproxy() { at_gate haproxy --user root -v "$EX/$1:/usr/local/etc/haproxy/haproxy.cfg:ro" haproxy:3.4; }     # haproxy 20-05/haproxy.cfg
off() { for n in "$@"; do docker rm -f "p-$n" >/dev/null 2>&1; done; true; }       # off nginx squid
down() { docker ps -aq --filter name='^p-' | xargs -r docker rm -f >/dev/null 2>&1; $DC down 2>&1 | grep -i error; true; }
rule() { gate nft flush ruleset; [ -z "$1" ] || gate nft -f "/ex/$1"; }          # rule 20-01/nat.nft   문의 규칙을 갈아 끼워요. 빈칸이면 모두 지워요
# syns 명령…   명령이 도는 동안 문을 지난 SYN(연결의 첫 패킷)만 보여 줘요
syns() { gate sh -c 'timeout 2 tcpdump -nn -l -i any "tcp[13] == 2" 2>/dev/null' > /tmp/syns.txt & sleep 0.7; "$@" > /dev/null; wait $!
  sed -E 's/^\S+ (\S+) +(\S+) +IP (\S+)\.[0-9]+ > (\S+)\.([0-9]+): .* seq ([0-9]+),.*/\1 \2  \3 -> \4:\5  순서 번호 \6/' /tmp/syns.txt; }
ha() { gate bash -c "exec 3<>/dev/tcp/127.0.0.1/9999; echo '$1' >&3; cat <&3" | grep -v '^$'; true; }     # ha "명령"   HAProxy에 바로 시켜요
