# PART 17 실습에서 함께 쓰는 짧은 이름들.  cd _examples/17-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
BOX17="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# up [docker run 옵션]   상자를 하나 켜요. 예제 폴더는 /ex, 만든 것은 /tmp에 둬요
up() { docker image inspect netlab-c:1 >/dev/null 2>&1 || docker build -q -t netlab-c:1 "$BOX17" >/dev/null
  docker rm -f soclab >/dev/null 2>&1; docker run -d --init --name soclab --cap-add SYS_PTRACE -v "$(cd "$BOX17/.." && pwd):/ex:ro" -w /tmp "$@" netlab-c:1 sleep infinity >/dev/null; }
# two [옵션]   컴퓨터 두 대가 필요한 실습: 172.28.75.10(soclab)과 172.28.75.20(socmate)을 선 하나로 이어요
two() { docker image inspect netlab-c:1 >/dev/null 2>&1 || docker build -q -t netlab-c:1 "$BOX17" >/dev/null
  down; docker network create --subnet 172.28.75.0/24 socnet >/dev/null
  up --network socnet --ip 172.28.75.10 --cap-add NET_ADMIN "$@"
  docker run -d --init --name socmate --network socnet --ip 172.28.75.20 --cap-add NET_ADMIN -v "$(cd "$BOX17/.." && pwd):/ex:ro" -w /tmp "$@" netlab-c:1 sleep infinity >/dev/null; }
mate() { docker exec -i socmate "$@"; }                                # mate 명령  둘째 상자에서 실행해요
down() { docker rm -f soclab socmate >/dev/null 2>&1; docker network rm socnet >/dev/null 2>&1; true; }
box() { docker exec -i soclab "$@"; }                                  # box 명령   상자 안에서 실행해요
cc() { box gcc -O2 -Wall -o "/tmp/$(basename "$1" .c)" "/ex/$1" "${@:2}"; }   # cc 17-01/cost.c   컴파일해서 /tmp/cost로
