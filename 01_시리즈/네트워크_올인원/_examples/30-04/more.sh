# 30-04에서 더 쓰는 이름들
# two   막은 것을 풀고, 결제사가 옛 주소(77)와 새 주소(78)를 모두 갖고, 이름은 77을 가리켜요
two()  { heal; on pay ip addr flush dev eth0; for n in 77 78; do on pay ip addr add 198.51.100.$n/32 dev eth0; done
  on pay ip route replace 198.51.100.1 dev eth0; on pay ip route replace default via 198.51.100.1; name pay.example.com 198.51.100.77; }
# move  이름을 78로 바꾸고, 옛 주소로 가는 것은 말없이 버려요
move() { name pay.example.com 198.51.100.78; drop ip daddr 198.51.100.77 drop; echo "== 바꿨어요. dig의 답: $(on app dig +short pay.example.com)"; }
# stale 기억은 5초, DNS가 답을 못 하면 옛 주소를 60초까지 써요
stale() { docker exec net30 sh -c 'echo networkaddress.cache.stale.ttl=60 > /tmp/stale.sec'
  JOPT="-Dsun.net.inetaddr.ttl=5 -Djava.security.properties=/tmp/stale.sec" ask http://pay.example.com:8080/ n=5 every=2000; }
