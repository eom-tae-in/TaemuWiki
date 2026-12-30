# 28-06에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-06/more.sh
front() { docker exec net28 sh /ex/28-06/front.sh "$@"; }                                        # front perip          앞문의 설정을 바꿔요 (open, perip, total, lanes, cache, cachekey, patient, strict)
load()  { on stranger sh -c 'i=0; while [ $i -lt '"$1"' ]; do ip addr add 203.0.113.$((100+i))/24 dev eth0 2>/dev/null; i=$((i+1)); done'; on stranger python3 /ex/28-06/load.py "$@"; }   # load 1 200 3   주소 1개가 1초에 200번씩 3초 동안
mina()  { on guest python3 /ex/28-06/mina.py "$@"; }                                             # mina [member]        보통 손님이 열 번 주문해요
both()  { load "$@" & sleep 0.6; mina $who; wait; }                                              # both 1 200 3         몰리는 동안 mina도 주문해요
slow()  { on stranger python3 /ex/28-06/slow.py "$@"; }                                          # slow 40 5            말을 멈춘 연결 40개를 5초 동안 둬요
count() { on web curl -s http://10.0.10.87:8080/count; }                                         # count                앱까지 닿은 요청 수를 보고 0으로 되돌려요
