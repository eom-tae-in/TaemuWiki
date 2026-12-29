# 이용자 가까이에 둔 보관소(CDN)를 nginx로 흉내 내요. 모두 같은 답과 사람마다 다른 답을 함께 맡기면 어떻게 되나요?
. ./front.sh; . ./capstone.sh; trap 'front_down; cap_down' EXIT; O=$(free_port); W=$(free_port)
python3 - "$O" > .runtime/origin.log 2>&1 <<'P' &
import sys, http.server
class App(http.server.BaseHTTPRequestHandler):
    seen = 0
    def do_GET(self):
        who = {"Bearer u1": "U1", "Bearer u2": "U2"}.get(self.headers.get("Authorization"), "손님")
        if self.path == "/count": body = str(App.seen)
        else: App.seen += 1; body = "대여소 목록" if self.path == "/stations" else f"{who}의 대여 기록"
        self.send_response(200)
        if self.path == "/stations": self.send_header("Cache-Control", "public, max-age=30")
        if self.path == "/me/rides-private": self.send_header("Cache-Control", "private, no-store")
        data = body.encode(); self.send_header("Content-Length", str(len(data))); self.end_headers(); self.wfile.write(data)
    def log_message(self, *a): pass
http.server.ThreadingHTTPServer(("127.0.0.1", int(sys.argv[1])), App).serve_forever()
P
CAP_PIDS=$!; cap_wait "http://127.0.0.1:$O/count"
cat > .runtime/edge.conf <<C
events {}
http {
  proxy_cache_path /tmp/edge keys_zone=edge:1m;
  server {
    listen 127.0.0.1:$W;
    location / {
      proxy_pass http://127.0.0.1:$O;
      proxy_cache edge;
      proxy_cache_valid 200 1m;
      add_header X-Edge \$upstream_cache_status;
    }
  }
}
C
front_up nginx:1.28-alpine .runtime/edge.conf /etc/nginx/nginx.conf "$W"; cap_wait "http://127.0.0.1:$W/count"
see() { curl -s "http://127.0.0.1:$W$2" -H "Authorization: Bearer $1" -w '   (보관소: %header{x-edge})\n'; }
echo "[대여소 목록을 100번]"; n=$(curl -s "http://127.0.0.1:$O/count"); for _ in $(seq 100); do see u1 /stations > /dev/null; done
echo "  우리 서버까지 온 것 $(($(curl -s "http://127.0.0.1:$O/count") - n))번"
echo "[내 대여 기록, 아무 표시 없이]"; echo "  U1이 봄: $(see u1 /me/rides)"; echo "  U2가 봄: $(see u2 /me/rides)"
echo "[내 대여 기록, private 표시]"; echo "  U1이 봄: $(see u1 /me/rides-private)"; echo "  U2가 봄: $(see u2 /me/rides-private)"
