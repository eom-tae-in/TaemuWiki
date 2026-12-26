# app(사설) ─┐
# alb(공개) ─┼─ vpc(경로표) ── nat ── 인터넷(out, 198.51.100.99)
#            └─ s3(엔드포인트)
n() { ip netns exec "$@"; }
cable() { ip link add "$1-$3" type veth peer name "$3-$1"; for i in "$1 $1-$3 $2" "$3 $3-$1 $4"; do set -- $i; ip link set "$2" netns "$1"; n "$1" ip addr add "$3" dev "$2"; n "$1" ip link set "$2" up; done; }
for h in app alb vpc nat out s3; do ip netns add $h; n $h ip link set lo up; n $h sysctl -qw net.ipv4.ip_forward=1; done
cable app 10.20.16.10/20 vpc 10.20.16.1/20; cable alb 10.20.0.30/24 vpc 10.20.0.1/24; cable nat 10.20.1.10/24 vpc 10.20.1.1/24; cable s3 10.20.2.10/24 vpc 10.20.2.1/24
cable nat 198.51.100.7/24 out 198.51.100.99/24
n s3 ip addr add 203.0.113.50/32 dev lo; n out ip addr add 203.0.113.50/32 dev lo             # 같은 S3 주소를 두 길로 갈 수 있어요
n app ip route add default via 10.20.16.1; n alb ip route add default via 10.20.0.1; n s3 ip route add default via 10.20.2.1; n nat ip route add 10.20.0.0/16 via 10.20.1.1
n nat ip route add 203.0.113.50 via 198.51.100.99
cat > /tmp/who.py <<'P'
import http.server, sys
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self): b = f'손님은 {self.client_address[0]}'.encode(); self.send_response(200); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def log_message(self, *a): pass
http.server.ThreadingHTTPServer(('0.0.0.0', int(sys.argv[1])), H).serve_forever()
P
cat > /tmp/ask.py <<'P'
import socket, sys, time
host, port = sys.argv[1].split(':'); t = time.time()
try:
    s = socket.create_connection((host, int(port)), 2); s.sendall(b'GET / HTTP/1.0\r\n\r\n'); s.settimeout(2); d = b''
    while (x := s.recv(4096)): d += x
    print('됨\t' + d.split(b'\r\n\r\n')[1].decode())
except OSError as e: print('막힘\t' + {'timed out': '2초를 기다려도 답이 없음'}.get(e.strerror or str(e), e.strerror or str(e)))
P
for i in "app 8080" "out 443" "s3 443"; do set -- $i; ip netns exec $1 python3 /tmp/who.py $2 & P="$P $!"; until n $1 python3 /tmp/ask.py 127.0.0.1:$2 | grep -q 됨; do sleep 0.2; done; done
try() { printf '%s\t%s\n' "$1" "$(n "$2" python3 /tmp/ask.py "$3")"; }
echo "[NAT]"
printf '한 일\t결과\t상대가 본 손님\n'
try "앱 → 인터넷. 경로표에 줄이 없음" app 198.51.100.99:443
#region nat
# 사설 경로표: 모르는 주소는 NAT로
n vpc ip route add default via 10.20.1.10
# NAT: 보낸 사람을 내 공인 주소로 바꿔 적기
n nat iptables -t nat -A POSTROUTING -o nat-out -j MASQUERADE
#endregion nat
try "앱 → 인터넷. NAT로 가는 줄을 더함" app 198.51.100.99:443
try "인터넷 → NAT의 공인 주소:8080" out 198.51.100.7:8080
try "인터넷 → 앱의 사설 주소:8080" out 10.20.16.10:8080
echo
echo "[보안 그룹과 NACL]"
printf '규칙\t앱 → 인터넷\tALB → 앱\n'
two() { printf '%s\t%s\t%s\n' "$1" "$(n app python3 /tmp/ask.py 198.51.100.99:443 | cut -f1)" "$(n alb python3 /tmp/ask.py 10.20.16.10:8080 | cut -f1)"; }
#region sg
n app iptables -A INPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT  # 내가 건 전화의 답은 통과
n app iptables -A INPUT -p tcp --dport 8080 -s 10.20.0.0/24 -j ACCEPT         # ALB에서 오는 8080만
n app iptables -A INPUT -j DROP
#endregion sg
two "보안 그룹처럼: 들어오는 8080만 허용"
n app iptables -F
#region nacl
n vpc iptables -A FORWARD -o vpc-app -p tcp --dport 8080 -j ACCEPT   # 들어오는 것
n vpc iptables -A FORWARD -i vpc-app -p tcp --dport 443 -j ACCEPT    # 나가는 것
n vpc iptables -A FORWARD -j DROP                                    # 나머지는 버림
#endregion nacl
two "NACL처럼: 들어오는 8080, 나가는 443만 허용"
echo "    버린 것: $(n vpc iptables -nvxL FORWARD | awk '/DROP/{print $1}')개. 그중 하나를 잡아 보면"
timeout 3 ip netns exec vpc tcpdump -nn -c 2 -i vpc-nat tcp 2> /dev/null > /tmp/cap & T=$!; sleep 1; n app python3 /tmp/ask.py 198.51.100.99:443 > /dev/null; wait $T 2> /dev/null
sed -E 's/^[0-9:.]+ IP /    /; s/, seq.*//; s/Flags //; s/\[S\]/[S] 가는 것/; s/\[S\.\]/[S.] 답: 앱의 임시 포트로 옴. 여기서 버려요/' /tmp/cap | head -2
n vpc iptables -I FORWARD 1 -o vpc-app -p tcp --dport 1024:65535 -j ACCEPT
n vpc iptables -I FORWARD 1 -i vpc-app -p tcp --dport 1024:65535 -j ACCEPT
two "NACL에 임시 포트 1024~65535를 두 방향 모두 더함"
n vpc iptables -F
echo
echo "[S3로 가는 두 길]"
printf '경로표\t결과\tS3가 본 손님\n'
try "0.0.0.0/0 → NAT뿐" app 203.0.113.50:443
n vpc ip route add 203.0.113.0/24 via 10.20.2.10                              # 더 좁은 줄이 이겨요
try "S3의 범위 → 엔드포인트를 더함" app 203.0.113.50:443
kill $P
