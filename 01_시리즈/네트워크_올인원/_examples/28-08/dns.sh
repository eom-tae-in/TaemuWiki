# 바깥 DNS와 회사 리졸버를 켜요.  dns.sh open|guard
mkdir -p /run/dns; for p in outside inside; do [ -f /run/dns/$p.pid ] && kill $(cat /run/dns/$p.pid) 2>/dev/null; done; sleep 0.4; rm -f /run/dns/inside.log
ip netns exec mystery unbound -c /ex/28-08/outside.conf; ip netns exec fw unbound -c /ex/28-08/$1.conf; sleep 0.6
