# 22-06, 22-07, 22-14 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh를 먼저 읽어요
svc()  { local h=$1; shift; start "$h" 22-06/Svc.java "$@"; }                 # svc pay work=100 threads=10   그 상자에 서비스를 켜요
set_() { local h=$1 q; shift; q=$(IFS='&'; echo "$*"); me curl -s "http://$h:8080/set?$q" >/dev/null; }   # set_ pay work=3000   켠 채로 바꿔요
stats() { local h; for h; do printf '%-7s %s\n' "$h" "$(me curl -s http://$h:8080/stats)"; done; }   # 센 수를 보고 0으로 돌려요
load() { local h=$1; shift; me java /ex/22-06/Load.java "http://$h:8080/" "$@"; }   # load rental 100 10 1000   초당 100번씩 10초, 손님은 1초 기다림
# one "결제에 더할 설정" [대여에 더할 설정]   초당 100번이 끝인 결제에 초당 130번을 9초 보내요
one()  { svc pay work=100 threads=10 $1; svc rental next=pay work=1 threads=2000 timeout=5000 $2
  load rental 20 2 1000 > /dev/null; stats rental pay > /dev/null; load rental 130 9 1000 3; stats pay; }
