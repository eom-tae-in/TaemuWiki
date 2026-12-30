# 20-11에서 더 쓰는 짧은 이름들.  20-01/lib.sh 다음에 . ../20-11/more.sh
A=http://api.example.com
app()   { on web2 pkill -f "web.py 8090"; [ "$1" = off ] || { $DC exec -d web2 python3 /ex/20-01/web.py 8090; sleep 0.6; }; }      # web2의 앱을 켜고 꺼요. 컴퓨터는 켜져 있어요
zones() { $DC exec -d web1 python3 /ex/20-11/zone.py 9001 9002; $DC exec -d web2 python3 /ex/20-11/zone.py $(seq 9001 9008); sleep 0.8; }  # A에 서버 2대, B에 서버 8대
# split 9001 9002   두 입구에 500번씩 묻고 서버마다 받은 수를 보여 줘요
split() { mina sh -c "for i in \$(seq 500); do for p in $1 $2; do echo url=$A:\$p/; echo output=/dev/null; done; done | curl -s -K -"
  echo "A의 서버 2대: $(on web1 curl -s localhost:9001/count)"; echo "B의 서버 8대: $(on web2 curl -s localhost:9001/count)"; }
# memory 3   문이 조용한 연결을 3초만 기억하고, 모르는 연결의 패킷은 옮기지 않아요
memory() { docker run --rm --privileged --network container:net2001-gate-1 netlab-nat:1 sysctl -qw net.netfilter.nf_conntrack_tcp_loose=0 net.netfilter.nf_conntrack_tcp_timeout_established="$1"; }
