# 무효화 실습에서 더 쓰는 짧은 이름들.  cd _examples/14-01 && . ../16-05/lib.sh
. ../16-01/lib.sh
one() { cu -o /tmp/b -D - "$@" | tr -d '\r' | sed -n 's/^x-cache: //p' | tr '\n' '\t'; $DC exec -T browser head -1 /tmp/b; }   # 적중했는지와 본문 한 줄
wipe() { $DC exec -T web find /tmp/cache -type f -delete; }                                                           # nginx가 저장한 파일을 지워요
