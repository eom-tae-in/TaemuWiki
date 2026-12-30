# PART 28 실습에서 함께 쓰는 짧은 이름들.  . _examples/28-01/lib.sh; up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
# 상자의 네트워크는 바깥과 끊겨 있어요(--network none). 두드리고 막는 일은 모두 이 상자 안에서만 일어나요
BOX28="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
up() { docker image inspect netlab-s:1 >/dev/null 2>&1 || docker build -q -t netlab-s:1 "$BOX28" >/dev/null                    # up        작은 네트워크를 켜요
  docker rm -f net28 >/dev/null 2>&1
  docker run -d --init --name net28 --hostname floor --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN \
    --security-opt apparmor=unconfined --security-opt seccomp=unconfined --device /dev/net/tun -v "$BOX28/..:/ex:ro" netlab-s:1 python3 /ex/28-01/floor.py >/dev/null
  for i in $(seq 50); do docker exec net28 test -e /run/ready && sleep 0.5 && return; sleep 0.2; done; echo "안 켜졌어요. docker logs net28을 봐요"; return 1; }
down()  { docker rm -f net28 >/dev/null 2>&1; }
on()    { local h=$1; shift; docker exec -i net28 ip netns exec "$h" "$@"; }      # on web curl db:3306       그 컴퓨터에서 명령을 돌려요
rules() { on fw nft -f "/ex/$1"; }                                               # rules 28-01/layers.nft    방화벽에 규칙을 올려요
reach() { on "$1" python3 /ex/28-01/reach.py "$1"; }                             # reach web                 그 컴퓨터에서 닿는 문을 세요
