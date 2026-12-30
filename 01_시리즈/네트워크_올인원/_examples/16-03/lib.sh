# 조건부 요청 실습에서 더 쓰는 짧은 이름들.  cd _examples/14-01 && . ../16-03/lib.sh
. ../16-01/lib.sh; S=http://shop:8080; IMG=https://img.example.com
file() { $DC exec -T web sh -c "mkdir -p /tmp/files; printf '%s' '$2' > /tmp/files/$1; touch -d '$3' /tmp/files/$1"; }   # file 이름 내용 '고친 시각'
head1() { cu -D - -o /dev/null "$@" | tr -d '\r' | grep -iE '^(HTTP|etag|last-mod)'; }                                 # 상태와 지문만
# timed 주소 [curl 옵션]   상태, 받은 양(헤더와 본문), 걸린 시간
timed() { cu -o /dev/null -w '%{http_code}  헤더 %{size_header} + 본문 %{size_download}바이트  %{time_total}초\n' "$@"; }
