#!/usr/bin/env bash
# 서비스의 약속을 진짜 MySQL과 Redis로 확인해요. 컨테이너는 Testcontainers가 띄웠다 지워요.
cd "$(dirname "$0")" || exit 2; export LC_ALL=C.UTF-8
../../gradlew test --rerun > build/test.log 2>&1; code=$?
grep -E '^ServiceTest > .* (PASSED|FAILED)$' build/test.log | sed 's/ServiceTest > //; s/()//; s/_/ /g; s/PASSED/통과/; s/FAILED/실패/' | sort
[ $code = 0 ] && echo "모두 통과" || echo "실패가 있어요. build/test.log를 봐요"
exit $code
