# PART 15 실습에서 함께 쓰는 짧은 이름들.  . ../15-01/lib.sh
DC="docker compose"; S=http://shop:8080
me() { $DC exec -T me "$@"; }                                          # curl을 돌리는 자리
ask() { me curl -s -w '  %{http_code}\n' "$@"; }                       # 본문 뒤에 상태 코드를 붙여요
ready() { until me curl -s -o /dev/null $S/; do sleep 1; done; }       # 앱이 켜질 때까지 기다려요
# spent 20 curl 인자…   같은 요청을 20번 보내 가운데 시간(ms)을 봐요
spent() { local n=$1; shift; me sh -c 'n=$1; shift; for i in $(seq $n); do curl -s -o /dev/null -w "%{time_total}\n" "$@"; done | sort -n | sed -n "$((n/2+1))p"' - "$n" "$@" | awk '{printf "%.0fms\n", $1*1000}'; }
