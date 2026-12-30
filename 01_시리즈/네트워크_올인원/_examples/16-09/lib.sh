# 여러 캐시 실습에서 더 쓰는 짧은 이름들.  cd _examples/14-01 && . ../16-09/lib.sh
. ../16-01/lib.sh; A=http://172.28.70.41:8080; B=http://172.28.70.42:8080
ready() { until cu -f -o /dev/null $A/one/price/0 && cu -f -o /dev/null $B/one/price/0; do sleep 1; done; }
# one 주소 [옵션]   nginx가 적중했는지, 답, 앱이 찾은 곳과 시간
one() { cu -o /tmp/b -D /tmp/h "$@"; $DC exec -T browser sh -c 'sed -n "s/^x-cache: //Ip" /tmp/h | tr -d "\r" | tr "\n" " "; cat /tmp/b'; }
evict() { cu -X POST "$A/evict/$1"; }                  # Redis와 모든 앱의 메모리를 비워요
