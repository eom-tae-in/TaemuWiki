#!/bin/bash
# 커밋 32개 중 어디서 요금 계산이 깨졌는지 이진 탐색으로 찾아요
T=$(mktemp -d); trap 'rm -rf $T' EXIT; cd $T; export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null
git init -q -b main; git config user.name lab; git config user.email lab@example.com
for i in $(seq 1 32); do
  [ $i -lt 21 ] && f='echo $(( $1 * 100 ))' || f='echo $(( ($1 - 1) * 100 ))'      # 21번째에서 실수
  printf '#!/bin/bash\n# 변경 %s\n%s\n' $i "$f" > fee.sh; git add .; git commit -qm "변경 $i"
done
git bisect start HEAD HEAD~31 > /dev/null
git bisect run bash -c '[ "$(bash fee.sh 12)" = 1200 ]' > log 2>&1
echo "시험한 횟수: $(grep -c "^running" log)"; echo "처음 나빠진 커밋: $(git log -1 --format=%s refs/bisect/bad)"
