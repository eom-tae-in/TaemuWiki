# 한꺼번에 몰리는 실습에서 더 쓰는 짧은 이름들.  cd _examples/14-01 && . ../16-06/lib.sh
. ../16-01/lib.sh; S=http://shop:8080
# crowd 주소 [몇 명]   한꺼번에 부르고, 원본이 몇 번 만들었는지 세요
crowd() { made >/dev/null; js 16-06/crowd.mjs "$@"; sleep ${LATE:-0}; echo "   원본이 만든 횟수: $(made | grep -c 200)"; }
# many plain|sync|refresh   스프링 앱을 100명이 한꺼번에 부르고, 조회한 횟수를 세요
many() { cu $S/__count >/dev/null; js 16-06/crowd.mjs $S/$1/123 100; sleep 0.5; echo "   조회한 횟수: $(cu $S/__count)"; }
