# 30-06에서 더 쓰는 이름들
# see   앱(app)과 결제사(pay)에서 동시에 패킷을 떠서, 어디까지 갔는지 봐요
see() { local h; for h in app pay; do docker exec net30 sh -c ": > /run/field/$h.log"; bg $h timeout 4 tcpdump -nn -i eth0 -l "tcp port 8080"; done; sleep 1
  on app timeout 2.5 curl -s http://198.51.100.77:8080/ >/dev/null; sleep 1.5
  for h in app pay; do echo "[$h]"; docker exec net30 grep Flags /run/field/$h.log | sed -E 's/, (seq|ack|win).*//; s/^([0-9:]*)\.[0-9]*/\1/'; done; }
# full  줄이 다섯 칸이고 받지 않는 서버를 9000에 열어요. 멈춘 앱의 흉내예요
full() { bg pay python3 -c "import socket,time; s=socket.socket(); s.bind(('0.0.0.0',9000)); s.listen(5); time.sleep(600)"; sleep 0.5; }
