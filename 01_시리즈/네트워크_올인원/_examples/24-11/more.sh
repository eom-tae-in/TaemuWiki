# 24-11 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-11/more.sh && up
. "$T/../24-10/more.sh"                                              # ipt, try, hold, held
ct()   { on router conntrack "$@" 2> /dev/null; }                    # ct -L -p tcp        공유기의 표를 봐요
many() { on "$1" bash -c "for i in \$(seq $2); do curl -s -o /dev/null $3; done"; }      # many laptop 200 주소    그 수만큼 차례로 불러요
kinds() { ct -L | awk '{k = $1; if ($1 == "tcp") k = k " " $4; n[k]++} END {for (k in n) print n[k], k}' | sort -rn; }   # kinds   종류마다 몇 개인지
top()  { ct -L | grep -o 'src=192.168[^ ]*' | sort | uniq -c | sort -rn; }               # top     안쪽 주소마다 몇 개인지
# forget 손님|서버    연결을 맺은 뒤 공유기의 기록을 지우고, 그쪽이 먼저 말하게 해요
forget() { if [ "$1" = 손님 ]; then on laptop python3 /ex/24-11/late.py & else on laptop curl -s -m 3 -o /dev/null -w '서버가 먼저 보냄: %{http_code}\n' "$A/slow?ms=1000" & fi
  sleep 0.6; ct -D -d 198.51.100.20 -p tcp > /dev/null; wait; }
