# 길의 장애(30-16부터 30-20까지)에서 더 쓰는 짧은 이름.  cd _examples/30-01 && . ./lib.sh && . ../30-16/more.sh && up30 && long
long() { docker exec net30 bash /ex/30-16/road.sh; }                          # gw와 pay 사이를 먼 길로 바꿔요
road() { if [ $# -gt 0 ]; then docker exec net30 sh -c "echo '$*' > /run/road"; sleep 0.3; else docker exec net30 cat /run/road.stat; fi; }   # road delay=20 loss=1   길의 성질을 바꿔요. 인자가 없으면 센 것을 보여 줘요
# count 1000    app에서 pay로 ping을 그만큼 보내고, 지나간 다섯 곳에서 각각 몇 개를 봤는지 세요
count() { local x; docker exec net30 sh -c 'for x in "app eth0" "gw out0" "isp up0" "far eth0" "pay eth0"; do set -- $x; ip netns exec $1 tcpdump -nn -i $2 -w /run/field/$1.pcap "icmp[0]=8" 2>/dev/null & echo $! ; done > /run/field/count.pid; sleep 1.5; ip netns exec app ping -q -c '"$1"' -i 0.005 198.51.100.77 > /dev/null; sleep 1; kill $(cat /run/field/count.pid); sleep 0.5
  for h in app gw isp far pay; do echo "$h $(tcpdump -r /run/field/$h.pcap 2>/dev/null | wc -l)개"; done'; }
# lame   isp에서 나가는 길 네 갈래 가운데 하나가 고장 난 흉내예요. 보내는 포트를 4로 나눈 나머지가 1인 연결만 버려요.  whole 은 되돌려요
lame()  { on isp nft 'add table ip bad; add chain ip bad f { type filter hook forward priority 0; }; add rule ip bad f tcp sport & 3 == 1 drop'; }
whole() { on isp nft delete table ip bad; }
