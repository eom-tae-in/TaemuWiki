# 이름 서버 셋(뿌리, test, ride.test)과 대신 찾아 주는 서버(unbound) 하나를 127.0.x.x에 켜요
mkdir -p /dns /etc/unbound; cd /dns
#region zones
cat > root.zone <<'Z'
.                 3600 IN SOA root.example. admin.example. 1 60 60 60 60
.                 3600 IN NS  a.root.
a.root.           3600 IN A   127.0.1.1
test.             3600 IN NS  ns.test.       ; test로 끝나면 저쪽에 물어보세요
ns.test.          3600 IN A   127.0.1.2
Z
cat > test.zone <<'Z'
test.             3600 IN SOA ns.test. admin.test. 1 60 60 60 60
test.             3600 IN NS  ns.test.
ns.test.          3600 IN A   127.0.1.2
ride.test.        3600 IN NS  ns.ride.test.  ; ride.test는 저쪽이 맡아요
ns.ride.test.     3600 IN A   127.0.1.3
Z
ride() { cat > ride.zone <<Z
ride.test.        3600 IN SOA ns.ride.test. admin.ride.test. $2 60 60 60 5
ride.test.        3600 IN NS  ns.ride.test.
ns.ride.test.     3600 IN A   127.0.1.3
ride.test.        ${3:-8}   IN A   $1        ; 이용자가 찾는 주소
Z
}
#endregion zones
ride 127.0.9.1 1
one() { printf '%s:53 {\n  bind %s\n  file /dns/%s {\n    reload 1s\n  }\n}\n' "$1" "$2" "$3"; }
one . 127.0.1.1 root.zone > root.conf; one test 127.0.1.2 test.zone > test.conf; one ride.test 127.0.1.3 ride.zone > ride.conf
for z in root test ride; do coredns -conf $z.conf > $z.log 2>&1 & done
printf '. 3600 IN NS a.root.\na.root. 3600 IN A 127.0.1.1\n' > hints
cat > unbound.conf <<'U'
server:
  interface: 127.0.0.53
  do-not-query-localhost: no
  root-hints: /dns/hints
  module-config: "iterator"
  chroot: ""
  username: ""
  do-daemonize: no
  use-syslog: no
  prefetch: no
  local-zone: "test." transparent
U
unbound -d -c /dns/unbound.conf > unbound.log 2>&1 &
echo 'nameserver 127.0.0.53' > /etc/resolv.conf; sleep 2
ask() { dig +time=1 +tries=1 +noall +answer +authority @"$1" ride.test A +norecurse | awk '{print $1, $2, $4, $5}' | head -1; }
echo "[누구에게 물으면 무엇을 알려 주나]"
printf '물어본 곳\t이름\t남은 초\t종류\t값\n'
for s in "뿌리 127.0.1.1" "test 담당 127.0.1.2" "ride.test 담당 127.0.1.3"; do printf '%s\t%s\n' "${s% *}" "$(ask "${s##* }" | tr ' ' '\t')"; done
echo; echo "[주소를 새 서버로 바꾼 뒤]"
cat > /tmp/w.py <<'P'
import http.server, sys
class H(http.server.BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def do_GET(self): b = sys.argv[2].encode(); self.send_response(200); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def log_message(self, *a): pass
http.server.ThreadingHTTPServer((sys.argv[1], 8080), H).serve_forever()
P
python3 /tmp/w.py 127.0.9.1 "옛 서버" & OLD=$!; python3 /tmp/w.py 127.0.9.2 "새 서버" & sleep 0.5
dig +short ride.test > /dev/null; java /java/Names.java lookup 36 > lookup.txt & J1=$!
java -Dsun.net.inetaddr.ttl=0 /java/Names.java lookup 36 > lookup0.txt & J2=$!
java /java/Names.java keep 36 > keep.txt & J3=$!
java /java/Names.java held 36 > held.txt & J4=$!
sleep 4; ride 127.0.9.2 2; T0=$(date +%s); sleep 1.5
for i in 1 2 3 4 5 6; do printf '바꾼 지 %s초\t담당 서버: %s\t대신 찾는 서버: %s (남은 기억 %s초)\n' $(($(date +%s) - T0)) "$(dig +short @127.0.1.3 ride.test)" $(dig +noall +answer ride.test | awk '{print $5, $2}'); sleep 1.6; done
wait $J1 $J2 $J3 $J4
echo; echo "[자바 프로그램 넷. 켜고 4초쯤에 주소를 바꿨어요]"
echo "이름만 1초마다 다시 물음(기본 설정)"; cat lookup.txt; echo "기억하지 말라고 하고 물음(ttl=0)"; cat lookup0.txt; echo "HttpClient로 1초마다 요청"; cat keep.txt; echo "연결 하나를 쥐고 1초마다 요청(DB 풀처럼)"; cat held.txt
echo; echo "[없는 이름도 기억해요]"
dig +noall +comments +authority new.ride.test | grep -oE 'status: [A-Z]+' ; ride 127.0.9.2 3; echo "new.ride.test. 8 IN A 127.0.9.2" >> ride.zone; sleep 2.5
echo "담당 서버에 만든 직후: 담당은 $(dig +short @127.0.1.3 new.ride.test), 대신 찾는 서버는 $(dig new.ride.test | grep -oE 'status: [A-Z]+')"; sleep 4; echo "몇 초 뒤: 대신 찾는 서버도 $(dig +short new.ride.test)"
kill $(jobs -p) 2> /dev/null
