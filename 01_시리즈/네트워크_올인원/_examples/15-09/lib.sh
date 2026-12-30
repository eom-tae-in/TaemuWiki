# 세션 나누기 실습에서 쓰는 짧은 이름들.  . ./lib.sh
DC="docker compose"; TURN=http://proxy; STICK=http://proxy:81
me() { $DC exec -T me "$@"; }                                          # curl을 돌리는 자리
ready() { for h in shop1 shop2; do until me curl -sf -o /dev/null http://$h:8080/up; do sleep 1; done; done; }
login() { me curl -s -o /dev/null -w '로그인 %{http_code}\n' -c /tmp/j -b '' -d username=mina -d password=mina-pw ${1:-$TURN}/login; }
# many 20 주소   같은 쿠키로 여러 번 불러, 답의 종류를 세요
many() { me sh -c 'for i in $(seq $1); do curl -s -b /tmp/j -w " %{http_code}\n" $2; done | sort | uniq -c' - "$1" "$2"; }
# middle 주소   60번 불러 뒤쪽 31번의 가운데 시간(ms)을 봐요. 앞쪽은 앱이 데워지는 동안이라 빼요
middle() { me sh -c 'for i in $(seq 60); do curl -s -o /dev/null -b /tmp/j -w "%{time_total}\n" $1; done | tail -31 | sort -n | sed -n 16p' - $1 | awk '{printf "%.0fms\n", $1*1000}'; }
once() { me curl -s -o /dev/null -b /tmp/j -w '%{http_code}, %{time_total}초\n' --max-time ${2:-10} $1; }   # 한 번만, 상태와 시간
key() { $DC exec -T redis redis-cli --scan --pattern 'spring:session:sessions:*' | head -1 | tr -d '\r'; }      # 저장된 세션 하나의 이름
# crowd 220 주소   한꺼번에 불러 12초 동안 매달려요. 기다리지 않고 돌아와요
crowd() { $DC exec -d -T me sh -c "for i in \$(seq $1); do curl -s -o /dev/null --max-time 12 -b /tmp/j $2 & done; wait"; sleep 2; }
