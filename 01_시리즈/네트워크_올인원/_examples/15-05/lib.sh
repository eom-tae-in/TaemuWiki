# 갱신 토큰 실습에서 더 쓰는 짧은 이름들.  cd _examples/15-04 && . ../15-05/lib.sh
. ./lib.sh; DC="docker compose -f compose.yaml -f ../15-05/more.yaml"
post() { me curl -s -w ' %{http_code}\n' "$I/$1" -d "$2"; }                 # 본문과 상태 코드
part() { sed -E "s/.*\"$1\":\"([^\"]*).*/\1/"; }                             # 답에서 토큰 하나를 꺼내요
refresh() { local r=$(post refresh "refresh_token=$1"); NEXT=$(echo "$r" | part refresh_token); echo "$r" | sed -E 's/("(access|refresh)_token":"[^"]{12})[^"]*/\1…/g'; }
ready() { until me curl -s -o /dev/null $I/jwks.json; do sleep 1; done; for u in $A/ $B/; do until me curl -s -o /dev/null $u; do sleep 1; done; done; }
