# 원본이 "10초만 기억하세요"라고 적은 302를 nginx 엣지가 어떻게 넘기나요? 들고 있던 시간(Age)을 알려 주는지 봐요.
. ./front.sh; . ./capstone.sh; trap 'front_down; cap_down' EXIT; O=$(free_port); W=$(free_port)
python3 - "$O" > .runtime/origin52.log 2>&1 <<'P' &
import sys, http.server
class App(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        self.send_response(302); self.send_header("Location", "https://example.com/long")
        self.send_header("Cache-Control", "max-age=10"); self.send_header("Content-Length", "0"); self.end_headers()
    def log_message(self, *a): pass
http.server.ThreadingHTTPServer(("127.0.0.1", int(sys.argv[1])), App).serve_forever()
P
CAP_PIDS=$!; sleep 1
cat > .runtime/edge52.conf <<C
events {}
http {
  proxy_cache_path /tmp/edge keys_zone=edge:1m;
  server {
    listen 127.0.0.1:$W;
    location / { proxy_pass http://127.0.0.1:$O; proxy_cache edge; add_header X-Edge \$upstream_cache_status; }
  }
}
C
front_up nginx:1.28-alpine .runtime/edge52.conf /etc/nginx/nginx.conf "$W"; sleep 1
see() { curl -s -o /dev/null "http://127.0.0.1:$W/7Kd2Qx9" -w '%{http_code}  보관소 %header{x-edge}  Cache-Control: %header{cache-control}  Age: [%header{age}]\n'; }
echo "처음       $(see)"; sleep 8; echo "8초 뒤     $(see)"; sleep 3; echo "11초 뒤    $(see)"
