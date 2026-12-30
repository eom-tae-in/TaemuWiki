# 31-05의 실습에서만 쓰는 이름들.  cd _examples/31-05 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
Z="$D31/../31-05"
dc() { docker compose --progress quiet -f "$D31/compose.yaml" -f "$Z/board.yaml" "$@"; }     # Grafana까지 함께 켜요
M='application="rental",uri=~"/(rentals|bikes).*"'
each()     { q "histogram_quantile(0.95, sum by (le, uri) (rate(http_server_requests_seconds_bucket{$M}[12s])))" uri; }          # 주소마다의 P95
together() { q "histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{$M}[12s])))"; }                   # 칸을 모두 더한 뒤의 P95
averaged() { q "avg(histogram_quantile(0.95, sum by (le, uri) (rate(http_server_requests_seconds_bucket{$M}[12s]))))"; }         # P95끼리 평균 (잘못된 셈)
cut_off()  { q "histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{$M,le=~\"0.*|1.07.*|[+]Inf\"}[12s])))"; }     # 1.07초보다 큰 칸이 없다면
again()    { load 40 40 100 > /dev/null & sleep 14; dc restart -t 1 pay; wait; me python3 - < "$Z/around.py"; }                  # 부르는 동안 결제 앱을 다시 켜요
size()     { me python3 - < "$Z/size.py"; }                                                                                       # 시계열 수와 디스크 어림
