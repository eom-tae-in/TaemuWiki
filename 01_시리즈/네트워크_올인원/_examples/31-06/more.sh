# 31-06의 실습에서 쓰는 이름들.  cd _examples/31-06 && . ./more.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
D6="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
dc()   { docker compose --progress quiet -f "$D6/compose.yaml" "$@"; }
me()   { dc exec -T me "$@"; }
get()  { me python3 /w/ask.py GET "$@"; }                    # get open:8080/actuator       상태 코드와 앞부분
post() { me python3 /w/ask.py POST "$@"; }                   # post open:8080/rentals/1
rent() { me python3 /w/rent.py "$@"; }                        # rent 5000                    손님 5,000명이 한 번씩 빌려요
size() { me python3 /w/size.py "$@"; }                        # size open:8080 rental_take   지표 글의 줄 수, 크기, 읽는 시간
up()   { RIDE_TAG="${1:-user}" RIDE_CAP="${2:-}" dc up -d --force-recreate -t 1; local n=0; until get safe:9001/actuator/health && get open:8080/actuator/health || [ $((n += 1)) -gt 60 ]; do sleep 1; done > /dev/null 2>&1; }      # up bike    open의 이름표를 자전거 번호로
down() { dc down -v -t 1; }
call() { me python3 /w/call.py "$@"; }                         # call glue 150              이어 붙인 주소로 150번(template이면 틀로)
