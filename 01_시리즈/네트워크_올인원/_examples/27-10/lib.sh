# 27-10의 짧은 이름들.  cd _examples/27-10 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
D10="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
up() { docker image inspect netlab-v:1 >/dev/null 2>&1 || docker build -q -t netlab-v:1 "$D10/../27-01" >/dev/null
  docker rm -f net2710 >/dev/null 2>&1
  docker run -d --init --name net2710 --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN \
    --security-opt apparmor=unconfined --security-opt seccomp=unconfined -v "$D10/..:/ex:ro" netlab-v:1 python3 /ex/27-10/doors.py >/dev/null
  for i in $(seq 40); do on user curl -sk -m 2 -o /dev/null https://192.0.2.10/ 2>/dev/null && break; sleep 0.3; done
  for a in 198.51.100.20 198.51.100.120 192.0.2.20; do on user curl -sk -o /dev/null https://$a/; done; }
down() { docker rm -f net2710 >/dev/null 2>&1; }
on() { local h=$1; shift; docker exec -i net2710 ip netns exec "$h" "$@"; }        # on user curl …   그곳에서 명령을 돌려요
# door 주소 [길]   새 연결로 한 번 묻고, 연결(TCP), TLS까지, 첫 글자까지 걸린 시간을 적어요
door() { on user curl -sk -o /dev/null -w 'TCP %{time_connect}  TLS %{time_appconnect}  답 %{time_starttransfer}\n' "https://$1${2:-/}"; }
dead() { for x in user edge; do docker exec net2710 ip -n seoul link set to-$x down; done; }   # dead   서울을 통째로 멈춰요
