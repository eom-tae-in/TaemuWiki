# 29-09 실습에서 쓰는 이름들.  cd _examples/17-01 && . ./lib.sh && . ../29-09/more.sh && two
# push 1000 1   손님 5,000명에게 1,000바이트를 1초에 한 번씩 보내고 세요.  GUESTS=2000 push 1000 1 처럼 손님 수를 바꿔요
push() { local n=${GUESTS:-5000}; box java /ex/29-09/Push.java serve "$n" "$1" "$2" > /tmp/push.txt 2>/dev/null &
  until box ss -Hltn 'sport = :9090' 2>/dev/null | grep -q 9090; do sleep 0.3; done
  mate java /ex/29-09/Push.java join 172.28.75.10 "$n" 2>/dev/null; wait; tail -n +2 /tmp/push.txt; }
