# PART 24 실습에서 함께 쓰는 짧은 이름들.  cd _examples/24-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
T="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# up            작은 인터넷을 만들어요. 상자의 네트워크는 바깥과 끊겨 있어서(--network none) 진짜 인터넷에는 아무것도 안 나가요
up() { docker image inspect netlab-t:1 >/dev/null 2>&1 || docker build -q -t netlab-t:1 "$T" >/dev/null
  docker rm -f net2401 >/dev/null 2>&1
  docker run -d --init --name net2401 --hostname town --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN --cap-add SYS_PTRACE \
    --security-opt apparmor=unconfined --security-opt seccomp=unconfined --sysctl net.ipv4.ip_forward=0 -v "$T:/town:ro" -v "$T/..:/ex:ro" netlab-t:1 >/dev/null
  town town.sh; }
town() { docker exec -i net2401 "$@"; }                 # town 명령            상자에서(어느 컴퓨터도 아닌 바깥에서)
on()   { local h=$1; shift; docker exec -i net2401 ip netns exec "$h" "$@"; }   # on laptop ip addr    그 컴퓨터에서 명령을 돌려요
down() { docker rm -f net2401 >/dev/null 2>&1; }
# quiet dns udp 53   그 컴퓨터가 그 포트로 온 것을 말없이 버리게 해요(방화벽의 DROP).  loud dns 는 되돌려요
quiet() { on "$1" nft "add table inet hush; add chain inet hush in { type filter hook input priority 0; }; add rule inet hush in $2 dport $3 drop"; }
loud()  { on "$1" nft delete table inet hush; }
