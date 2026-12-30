# 22-13 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh를 먼저 읽어요
jaeger_on() { docker run -d --name net2201-jaeger --network net2201_lab --ip 172.28.86.73 --network-alias jaeger jaegertracing/jaeger:2.23.0 >/dev/null
  until me curl -s -o /dev/null http://jaeger:16686/; do sleep 0.3; done; }
all13() { local h; for h in rental bike pay point; do app $h 22-13/shop --role=$h "$@" & done; wait; get rental/rent/0 >/dev/null; sleep 6; }   # 네 서비스를 켜고 한 번 불러 데워요
tree() { sleep 6; me java /ex/22-13/Tree.java "$@"; }        # tree rental        가장 최근 추적을 나무로
# lines '대여 7'   네 서비스의 기록에서 그 글이 든 줄을 찾아 [추적 번호 앞 8자리]와 함께 보여 줘요
lines() { local h; for h in rental bike pay point; do log $h | grep -a 'lab.app .*: ' | grep -a "$1" | sed -E 's/^[^T]*T([0-9:.]*)Z? .*\[([0-9a-f]{8}| {8})[^]]*\] lab.app *: (.*)/\1 [\2] \3/' | sed "s/^/$h /"; done | sort -k2; }
