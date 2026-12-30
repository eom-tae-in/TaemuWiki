# 22-08 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh와 22-06/more.sh를 먼저 읽어요
shop() { ( svc point work=20 threads=200 & app rental 22-08/shop "$@" & wait ); for p in plain breaker bulkhead both bikes; do
  for i in 1 2 3 4 5; do get rental/$p > /dev/null; done; done; get rental/calls > /dev/null; stats point > /dev/null; }
# two plain   적립을 부르는 화면(초당 40번)과 상관없는 자전거 목록(초당 20번)을 12초 함께 불러요. 4초부터 적립 서비스가 멈춰요
two() { ( (sleep 4.5; set_ point work=${2:-20000}) & )
  ( me java /ex/22-06/Load.java http://rental:8080/$1 40 12 3000 4 > /tmp/two-a.txt &
    me java /ex/22-06/Load.java http://rental:8080/bikes 20 12 3000 4 > /tmp/two-b.txt; wait )
  echo "적립 화면"; cat /tmp/two-a.txt; echo "자전거 목록"; cat /tmp/two-b.txt; echo "적립 서비스를 부른 수: $(get rental/calls | head -1)"; }
