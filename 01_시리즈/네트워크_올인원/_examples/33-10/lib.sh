# 33-10 실습. 새 기술이 내 도구에 이미 들어와 있는지, 기본값이 되면 무엇이 달라지는지 봐요.  cd _examples/33-10 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
E10="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
java10() { docker run --rm --network net3310 -v "$E10":/ex:ro "eclipse-temurin:$1-jdk" java "${@:2}"; }
up() { docker image inspect netlab-v:1 > /dev/null 2>&1 || docker build -q -t netlab-v:1 "$E10/../27-01" > /dev/null; down; docker network create net3310 > /dev/null
  docker run -d --init --name net3310 --network net3310 --network-alias shop -v "$E10":/ex:ro netlab-v:1 python3 /ex/box.py > /dev/null; sleep 2; echo "서버와 옛 장비가 켜졌어요"; }
down() { docker rm -f net3310 > /dev/null 2>&1; docker network rm net3310 > /dev/null 2>&1; }
# has                 JDK 넷과 nginx, 커널에 새 기술이 들어 있는지
has() { for v in 21 25 26 27; do java10 $v /ex/Has.java; done
  docker run --rm nginx:1.30 nginx -V 2>&1 | grep -q http_v3_module && echo "nginx 1.30   HTTP/3 있음"
  docker run --rm netlab-v:1 sh -c 'echo "커널 $(uname -r | cut -d- -f1)   여러 길 TCP(MPTCP) $(cat /proc/sys/net/mptcp/enabled 2>/dev/null | sed "s/1/켜짐/;s/0/꺼짐/;s/^$/없음/")"'; }
# hello 25 443        그 JDK로 첫 인사를 보내요. 1443이면 옛 장비를 지나요.   hello 25 1443 x25519  은 보낼 방식을 옛것만으로
hello() { java10 $1 ${3:+-Djdk.tls.namedGroups=$3} /ex/Hello.java shop $2; docker logs --tail 3 net3310 2>&1 | tail -$([ "$2" = 1443 ] && [ -z "${3:-}" ] && [ "$1" != 21 ] && [ "$1" != 26 ] && echo 2 || echo 1) | sed 's/^/    /'; }
