# 문과 서비스 사이의 인증 실습에서 쓰는 짧은 이름들.  cd _examples/15-04 && . ../15-10/lib.sh
. ./lib.sh; DC="docker compose -f compose.yaml -f ../15-10/more.yaml"
GATE=http://gate; BIKES=http://bikes:8080; STOCK=http://stock:8080; IN=http://inner:9100
up() { $DC up -d issuer inner bikes stock gate me; for u in $I/asked $IN/count $BIKES/up $STOCK/up $GATE/careless/up; do until me curl -sf -o /dev/null $u; do sleep 1; done; done; }
get() { me curl -s -w '  %{http_code}\n' "$@"; }                                # 본문과 상태 코드
inner() { me curl -s -o /dev/null -D - -H "Authorization: Bearer $1" $IN/check | tr -d '\r' | sed -n 's/^X-inner-token: //Ip'; }   # 바깥 토큰으로 받은 안쪽 토큰
body() { local b=$(echo "$1" | cut -d. -f2 | tr '_-' '/+'); while [ $((${#b} % 4)) -ne 0 ]; do b="$b="; done; echo "$b" | base64 -d; echo; }  # 토큰의 내용
# swap 토큰 이름 받을곳   이름의 비밀번호로 토큰을 바꿔 달라고 해요
swap() { me curl -s -u "$2:$2-secret" $IN/token -d grant_type=urn:ietf:params:oauth:grant-type:token-exchange -d subject_token_type=urn:ietf:params:oauth:token-type:access_token -d "subject_token=$1" -d "audience=$3"; }
