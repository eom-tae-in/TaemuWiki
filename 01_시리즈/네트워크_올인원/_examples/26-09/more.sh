# 26-09에서 더 쓰는 짧은 이름들.  cd _examples/26-09 && . ./more.sh && fence on
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-07/more.sh"
W=/ex/26-09
# fence on|off    규칙을 지키는 담당을 켜거나(on) 끄고(off) 클러스터를 새로 켜요
fence() { local off=false; [ "$1" = off ] && off=true; POLICY_OFF=$off up /ex/26-01/bikes.yaml $W/guest.yaml; k wait -n test --for=condition=Ready pod/pay --timeout=60s > /dev/null; }
# try pay bikes [이름 공간] [포트]    그 Pod에서 불러 보고, 결과와 걸린 시간을 한 줄로 적어요
try() { k exec -n "${3:-default}" -i "$1" -- python3 - "$2" "${4:-80}" < "$Q/../26-09/try.py"; }
put() { local f; for f in "$@"; do k apply -f "$W/$f.yaml" > /dev/null; done; sleep 3; }        # put deny    규칙을 넣고 3초 기다려요
gone() { k delete networkpolicy --all > /dev/null; sleep 3; }                                     # 규칙을 모두 지워요
