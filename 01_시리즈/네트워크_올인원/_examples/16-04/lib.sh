# 캐시 키 실습에서 더 쓰는 짧은 이름들.  cd _examples/14-01 && . ../16-04/lib.sh
. ../16-01/lib.sh
# try '이름' 주소 [curl 옵션]   적중했는지와 본문 한 줄
try() { local n=$1; shift; printf '%-6s %s   %s\n' "$(cu -o /tmp/b -D - "$@" | tr -d '\r' | sed -n 's/^x-cache: //p')" "$n" "$($DC exec -T browser head -1 /tmp/b)"; }
