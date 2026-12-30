"""누가 왔는지 적는 서버. 80번은 손님, 8080번은 사내용 관리 화면이에요. /limit은 1분에 10번까지 받아요.   python3 server.py 이름   세는 단위는 /run/unit(128이나 64)에서 읽어요"""
import collections, http.server, ipaddress, socket, sys, threading, time
seen = collections.defaultdict(list)
class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_GET(self):
        ip = ipaddress.ip_address(self.client_address[0].split("%")[0]); ip = getattr(ip, "ipv4_mapped", None) or ip; code = 200     # ::ffff:192.0.2.1처럼 온 IPv4는 IPv4로 되돌려요
        if self.path.startswith("/limit"):
            unit = int(open("/run/unit").read()) if ip.version == 6 else 32
            who = ipaddress.ip_network((ip, unit), strict=False); now = time.time(); seen[who] = [t for t in seen[who] if now - t < 60]
            code = 200 if len(seen[who]) < 10 else 429; seen[who].append(now)
        name = sys.argv[1] if self.server.server_port == 80 else "관리 화면"
        body = f"{name}: {ip}에서 왔어요\n".encode(); self.send_response(code); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
class S(http.server.ThreadingHTTPServer):
    address_family = socket.AF_INET6                                            # IPv6 소켓 하나로 IPv4 손님도 받아요
    def server_bind(self): self.socket.setsockopt(socket.IPPROTO_IPV6, socket.IPV6_V6ONLY, 0); super().server_bind()
threading.Thread(target=S(("::", 8080), H).serve_forever, daemon=True).start(); S(("::", 80), H).serve_forever()
