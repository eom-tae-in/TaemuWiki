# 22-07 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh와 22-06/more.sh를 먼저 읽어요
# hiccup "대여에 더할 설정"   초당 60번을 24초 보내요. 6초부터 3초 동안만 결제를 느리게 했다가 되돌려요. 결제는 초당 100번이 끝이에요
hiccup() { ( svc pay work=100 threads=10 & svc rental next=pay work=1 threads=9999 timeout=500 $1 & wait )
  load rental 20 2 3000 > /dev/null; stats rental pay > /dev/null
  ( (sleep 6; set_ pay work=1000; sleep 3; set_ pay work=100) & )
  load rental 60 24 3000 3; stats rental pay; }
