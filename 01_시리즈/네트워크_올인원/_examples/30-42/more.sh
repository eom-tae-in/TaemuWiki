# 30-42에서 더 쓰는 짧은 이름들.  cd _examples/30-42 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
fw()     { node "${1:-2}" nft -f - < "$Q/../30-42/hostfw.nft"; }                 # fw 2      2번 노드에 서버 방화벽을 켜요
nofw()   { node "${1:-2}" nft delete table inet hostfw; }
# allow 2    Pod끼리 지나가는 것을 허락해요. 버리는 규칙보다 앞에 넣어요
allow()  { node "${1:-2}" nft insert rule inet hostfw passing ip saddr 10.42.0.0/16 ip daddr 10.42.0.0/16 accept; }
ok42()   { "$@" > /dev/null 2>&1 && echo 됨 || echo "안 됨"; }
ip42()   { k get pod "$1" -o jsonpath='{.status.podIP}'; }
# table42    어디서 어디로 되는지 표로 그려요
table42() { local a b x y; a=$(pods 1 bikes | head -1); b=$(pods 2 bikes | head -1); x=$(ip42 "$a"); y=$(ip42 "$(pods 2 bikes | tail -1)")
  echo "1번 노드의 Pod   -> 1번 노드의 Pod  $(ok42 k exec pay -- wget -qO- -T 2 "http://$x:8080/")"
  echo "1번 노드의 Pod   -> 2번 노드의 Pod  $(ok42 k exec pay -- wget -qO- -T 2 "http://$y:8080/")"
  echo "2번 노드의 Pod   -> 1번 노드의 Pod  $(ok42 k exec "$b" -- wget -qO- -T 2 "http://$x:8080/")"
  echo "2번 노드의 Pod   -> 2번 노드의 Pod  $(ok42 k exec "$b" -- wget -qO- -T 2 "http://$y:8080/")"
  echo "1번 노드 자신    -> 2번 노드의 Pod  $(ok42 node 1 curl -s -m 2 "http://$y:8080/")"
  echo "2번 노드 자신    -> 1번 노드의 Pod  $(ok42 node 2 curl -s -m 2 "http://$x:8080/")"
  echo "2번 노드 자신    -> 2번 노드의 Pod  $(ok42 node 2 curl -s -m 2 "http://$y:8080/")"
  echo "1번 노드 자신    -> 2번 노드 (ping) $(ok42 node 1 ping -c 1 -W 2 172.28.89.12)"; }
nine()   { local n; for n in 1 2 3 4 5 6 7 8 9; do ok42 k exec pay -- wget -qO- -T 2 http://bikes/; done | sort | uniq -c; }      # 서비스로 아홉 번 불러 세요
# trail 2    그 노드에 들어온 첫 패킷(SYN)이 어디까지 가는지. flannel.1은 노드 사이의 길, cni0은 Pod들의 다리예요
trail()  { local y; y=$(ip42 "$(pods "${1:-2}" bikes | tail -1)"); ( sleep 1; k exec pay -- wget -qO- -T 1 "http://$y:8080/" > /dev/null 2>&1 ) &
  node "${1:-2}" timeout 3 tcpdump -lnnq -i any "src host $(ip42 pay) and dst host $y and tcp[13] = 2" 2> /dev/null | cut -d' ' -f1-8; wait; }
