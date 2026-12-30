# 토큰 실습에서 쓰는 짧은 이름들.  . ./lib.sh
DC="docker compose"; A=http://api1:8080; B=http://api2:8080; I=http://issuer:9000
me() { $DC exec -T me "$@"; }                                          # curl을 돌리는 자리
token() { me curl -s "$I/token?$1"; }                                  # token 'sub=mina&seconds=5'
use() { local t=$1; shift; me curl -s -w '  %{http_code}\n' -H "Authorization: Bearer $t" "$@"; }   # 토큰으로 불러요
why() { local t=$1; shift; me curl -si -H "Authorization: Bearer $t" "$@" | grep -iE '^HTTP|www-auth'; } # 거절한 까닭을 봐요
ready() { for u in $I/asked $A/ $B/; do until me curl -s -o /dev/null $u; do sleep 1; done; done; }
