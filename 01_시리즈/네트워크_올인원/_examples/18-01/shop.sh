# 말 없는 손님 둘(1초, 2초 뒤에 떠나요)이 먼저 들어오고, 그다음 mina가 물어봐요.  상자 안에서 bash shop.sh
for who in one pool each virtual; do
  java /ex/18-01/Shop.java $who > /dev/null & until ss -ltn | grep -q :8080; do sleep 0.1; done
  (sleep 1 | nc 127.0.0.1 8080 -N >/dev/null) & (sleep 2 | nc 127.0.0.1 8080 -N > /dev/null) & sleep 0.2
  printf '%-8s mina가 답을 받기까지 %s초\n' $who "$(curl -s -o /dev/null -w '%{time_total}' http://127.0.0.1:8080/bikes)"
  pkill -f Shop.java; wait 2>/dev/null
done
