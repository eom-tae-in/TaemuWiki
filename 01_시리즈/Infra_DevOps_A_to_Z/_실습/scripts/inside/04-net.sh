# laptop(집) ── home(공유기) ── 인터넷 203.0.113.0/24 ── edge(회사 공유기) ── server, neighbor(회사 안)
# 이름공간(netns)은 네트워크만 따로 가진 작은 컴퓨터라고 보면 돼요
n() { ip netns exec "$@"; }
cable() { ip link add "$1-$3" type veth peer name "$3-$1"; for i in "$1 $1-$3 $2" "$3 $3-$1 $4"; do set -- $i; ip link set "$2" netns "$1"; n "$1" ip addr add "$3" dev "$2"; n "$1" ip link set "$2" up; done; }
for h in laptop home edge server neighbor; do ip netns add $h; n $h ip link set lo up; done
#region wires
cable laptop 192.168.0.10/24 home   192.168.0.1/24     # 집 안
cable home   203.0.113.10/24 edge   203.0.113.20/24    # 인터넷
cable server 10.0.1.20/24    edge   10.0.1.1/24        # 회사의 한 층
cable neighbor 10.0.2.30/24  edge   10.0.2.1/24        # 회사의 다른 층
n laptop   ip route add default via 192.168.0.1        # 모르는 주소는 공유기에게
n server   ip route add default via 10.0.1.1
n neighbor ip route add default via 10.0.2.1
#endregion wires
for h in home edge; do n $h sysctl -qw net.ipv4.ip_forward=1; done
#region nat
# 집에서 나갈 때: 보낸 사람을 공유기의 주소로 바꿔 적기
n home iptables -t nat -A POSTROUTING -o home-edge -j MASQUERADE
# 밖에서 80으로 오면: 받는 사람을 server의 8080으로 바꿔 적기
n edge iptables -t nat -A PREROUTING -i edge-home -p tcp --dport 80 -j DNAT --to 10.0.1.20:8080
#endregion nat
cat > /tmp/who.py <<'P'
import http.server, sys
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self): b = f'나는 {self.connection.getsockname()[0]}, 손님은 {self.client_address[0]}'.encode(); self.send_response(200); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def log_message(self, *a): pass
http.server.ThreadingHTTPServer((sys.argv[1], 8080), H).serve_forever()
P
cat > /tmp/ask.py <<'P'
import socket, sys, time
host, port = sys.argv[1].split(':'); t = time.time()
try:
    s = socket.create_connection((host, int(port)), 3); s.sendall(b'GET / HTTP/1.0\r\n\r\n'); s.settimeout(3); d = b''
    while (x := s.recv(4096)): d += x
    say = '✓ ' + d.split(b'\r\n\r\n')[1].decode()
except OSError as e: say = '✕ ' + (e.strerror or str(e))
print(f"{'바로' if time.time() - t < 1 else f'{time.time() - t:.0f}초 뒤'}\t{say}")
P
serve() { [ -n "$S" ] && kill "$S" && wait "$S" 2> /dev/null; ip netns exec server python3 /tmp/who.py "$1" & S=$!; sleep 0.7; }
try() { printf '%s에서\t%s\t%s\n' "$1" "$2" "$(n "$1" python3 /tmp/ask.py "$2")"; }
echo "[같은 프로그램, 여는 자리만 다르게]"
serve 127.0.0.1; echo "127.0.0.1:8080에 열었을 때"; try server 127.0.0.1:8080; try server 10.0.1.20:8080; try neighbor 10.0.1.20:8080
serve 0.0.0.0; echo "0.0.0.0:8080에 열었을 때"; try server 127.0.0.1:8080; try server 10.0.1.20:8080; try neighbor 10.0.1.20:8080
echo; echo "[남의 컴퓨터에서 localhost를 부르면]"; try neighbor 127.0.0.1:8080
echo; echo "[안 되는 방법이 저마다 달라요]"
try neighbor 10.0.1.20:9999
n server iptables -A INPUT -p tcp --dport 8080 -s 10.0.2.0/24 -j DROP;   echo "방화벽이 조용히 버림(DROP)"; try neighbor 10.0.1.20:8080
n server iptables -F INPUT; n server iptables -A INPUT -p tcp --dport 8080 -s 10.0.2.0/24 -j REJECT; echo "방화벽이 거절을 알림(REJECT)"; try neighbor 10.0.1.20:8080
n server iptables -F INPUT; n server ip route del default; echo "server가 돌려보낼 길을 모름"; try neighbor 10.0.1.20:8080; n server ip route add default via 10.0.1.1
n neighbor ip route del default; echo "neighbor가 보낼 길을 모름"; try neighbor 10.0.1.20:8080; n neighbor ip route add default via 10.0.2.1
echo; echo "[어느 길로 갈까]"
for d in 192.168.0.1 192.168.0.77 192.168.1.77 203.0.113.20; do echo "laptop에서 $d로: $(n laptop ip route get $d | head -1 | sed -E 's/ uid.*//; s/^[0-9.]+ //; s/ src / · 보내는 주소 /; s/^dev laptop-home/바로 건넴/; s/^via (.*) dev laptop-home/공유기 \1에게 맡김/')"; done
echo; echo "[집에서 회사로, 회사에서 집으로]"
try laptop 203.0.113.20:80
try laptop 10.0.1.20:8080
try server 192.168.0.10:22
echo "home이 적어 둔 바꿔치기: "; n home conntrack -L 2> /dev/null | grep dport=80 | head -1 | grep -oE "(src|dst|sport|dport)=[^ ]+" | paste -sd " " | sed -E "s/ (src=203.0.113.20)/\n  돌아올 때: \1/; s/^/  나갈 때:   /"
kill $S
