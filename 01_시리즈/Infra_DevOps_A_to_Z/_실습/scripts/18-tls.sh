# 18장: 암호는 어디서 풀까. 앞에서 풀면(ALB) 앱이 무엇을 못 보나, 그대로 넘기면(NLB) 무엇이 다른가
. "$(dirname "$0")/../common.sh"; docker pull -q haproxy:3.2-alpine > /dev/null; cd "$TMP"; N=if-18t-$$
openssl req -x509 -newkey rsa:2048 -nodes -days 2 -subj /CN=api.moduta.example -addext "subjectAltName=DNS:api.moduta.example" -keyout key.pem -out crt.pem 2> /dev/null; cat crt.pem key.pem > both.pem; chmod 644 *.pem; chmod 755 .
cat > app.py <<'P'
import http.server, os, ssl
TRUST = os.environ.get('TRUST') == 'yes'
class H(http.server.BaseHTTPRequestHandler):
    #region app
    def do_GET(self):
        proto = 'https' if TLS else 'http'                 # 내가 받은 연결은 무엇이었나
        if TRUST:                                          # 앞에서 알려 준 것을 믿나
            proto = self.headers.get('X-Forwarded-Proto', proto)
        if proto != 'https':                               # http면 https로 돌려보내요
            self.send_response(301)
            self.send_header('Location', f'https://{self.headers["Host"]}{self.path}')
            self.send_header('Content-Length', '0'); self.end_headers(); return
        #endregion app
        b = f'{proto}, 이어 온 곳 {self.client_address[0]}, 적힌 손님 {self.headers.get("X-Forwarded-For", "없음")}'.encode()
        self.send_response(200); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def log_message(self, *a): pass
TLS = os.environ.get('TLS') == 'yes'; s = http.server.ThreadingHTTPServer(('0.0.0.0', 8080), H)
if TLS: c = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain('/w/both.pem'); s.socket = c.wrap_socket(s.socket, server_side=True)
s.serve_forever()
P
cat > lb.cfg <<'C'
defaults
  timeout connect 2s
  timeout client 10s
  timeout server 10s
#region two
frontend l7                                     # ALB처럼: 여기서 암호를 풀고 앱에게는 http로
  mode http
  bind :8443 ssl crt /w/both.pem
  option forwardfor
  http-request set-header X-Forwarded-Proto https
  use_backend trust if { path_beg /trust }
  default_backend plain
frontend l4                                     # NLB의 TCP 리스너처럼: 풀지 않고 그대로 넘겨요
  mode tcp
  bind :9443
  default_backend tls
#endregion two
backend plain
  mode http
  server s plain:8080
backend trust
  mode http
  server s trust:8080
backend tls
  mode tcp
  server s tls:8080
C
docker network create $N > /dev/null; undo "docker network rm $N"; for h in plain trust tls lb; do undo "docker rm -fv $N-$h"; done
run() { docker run -d --name $N-$1 --network $N --network-alias $1 -v "$TMP:/w:ro" $2 python:3.12-alpine python /w/app.py > /dev/null; }
run plain; run trust "-e TRUST=yes"; run tls "-e TLS=yes"
docker run -d --name $N-lb --network $N -p 127.0.0.1::8443 -p 127.0.0.1::9443 -v "$TMP:/w:ro" haproxy:3.2-alpine haproxy -f /w/lb.cfg > /dev/null
A=$(docker port $N-lb 8443 | cut -d: -f2) B=$(docker port $N-lb 9443 | cut -d: -f2); n=api.moduta.example
ask() { curl -s --noproxy "*" --cacert crt.pem --connect-to $n:443:127.0.0.1:$1 -L --max-redirs 5 -w '%{errormsg}' "https://$n$2" 2>&1; }
until_ok 60 "[ -n \"\$(ask $A /trust)\" ] && [ -n \"\$(ask $B /)\" ]"
{ printf '앞에서\t앱이\t이용자가 본 것\n'; printf '%s\t%s\t%s\n' "암호를 풂" "앞이 알려 준 것을 안 믿음" "$(ask $A /)" "암호를 풂" "앞이 알려 준 것을 믿음" "$(ask $A /trust)" "그대로 넘김" "스스로 암호를 풂" "$(ask $B /)"; } | table
say; say "인증서를 가진 곳: 앞에서 풀면 앞문, 그대로 넘기면 앱마다"
