# 31-04의 실습에서만 쓰는 이름들.  cd _examples/31-04 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../31-01/lib.sh"
V="$D31/../31-04"
dc()     { docker compose --progress quiet -f "$D31/compose.yaml" -f "$V/outside.yaml" "$@"; }     # 바깥의 탐침까지 함께 켜요
layers() { me python3 - "$@" < "$V/layers.py"; }       # layers 15      최근 15초를 층마다 적어요
# phases      바깥에서 한 번 불러 보고, 단계마다 걸린 시간을 적어요
phases() { me wget -qO- "http://probe:9115/probe?module=shop&target=https://shop.example/bikes/1" | awk -F'[ "{}=]+' '/^probe_http_duration_seconds/ {printf "%-12s %6.1fms\n", $3, $4 * 1000} /^probe_ssl_earliest/ {printf "%-12s %6.0f일 남음\n", "인증서", ($2 - systime()) / 86400} /^probe_success/ {print "성공         " $2}'; }
