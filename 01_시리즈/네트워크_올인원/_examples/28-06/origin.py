"""앱 층의 가게. 한 번에 네 요청만 처리하고 하나에 50밀리초가 걸려요. /count는 지금까지 받은 요청의 수를 답하고 다시 0으로 만들어요."""
import concurrent.futures, http.server, socketserver, time

desk, count = concurrent.futures.ThreadPoolExecutor(4), 0


class Shop(http.server.BaseHTTPRequestHandler):
    protocol_version, disable_nagle_algorithm, wbufsize = "HTTP/1.1", True, -1

    def do_GET(self):
        global count
        if self.path == "/count": body, count = f"{count}\n".encode(), 0
        else:
            count += 1; body = b"ok\n"
            desk.submit(time.sleep, 0.05).result()          # 먼저 온 순서대로 기다려요
        self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)

    def log_message(self, *a): pass


class Server(http.server.ThreadingHTTPServer):
    request_queue_size = 512

    def server_bind(self): socketserver.TCPServer.server_bind(self); self.server_name, self.server_port = "app", 8080


Server(("0.0.0.0", 8080), Shop).serve_forever()
