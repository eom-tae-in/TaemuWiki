# PART 16 실습에서 함께 쓰는 짧은 이름들.  cd _examples/14-01 && . ../16-01/lib.sh && cache
. ./lib.sh; W=https://www.example.com; P=https://api.example.com                 # 캐시가 있는 문, 없는 문
cache() { lab 16-01 "$@"; until cu -f -o /dev/null $P/__log?clear; do sleep 1; done; }   # 켜기
plus() { DC="$DC -f ../$1/more.yaml"; $DC up -d 2>&1 | grep -i error; }            # plus 16-03   그 장의 앱을 더 켜요
cu() { $DC exec -T browser curl -s --cacert /certs/root.crt "$@"; }             # 실습망 안에서 https로 불러요
# ask 주소 [curl 옵션]   캐시와 관련된 헤더, 본문, 걸린 시간만 봐요
ask() { cu -D - -w '걸린 시간 %{time_total}초\n' "$@" | tr -d '\r' | grep -iE '^(HTTP|cache-control|age|etag|last-mod|vary|x-cache|걸린|v[0-9])'; echo; }
now() { cu "$P/__set?$1"; }                                                     # now v=v2   원본의 내용을 바꿔요
made() { cu "$P/__log?clear"; }                                                 # 원본까지 온 요청을 보고 지워요
js() { $DC exec -T browser node /ex/"$@"; }                                     # js 16-02/fresh.mjs   크롬 각본
