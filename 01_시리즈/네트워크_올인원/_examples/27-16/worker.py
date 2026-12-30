"""한 번에 받을 수 있는 일이 정해진 앱(톰캣의 스레드와 같아요).   worker.py 이름 포트 일꾼수 걸리는초 [줄의길이]
줄의 길이를 적으면, 그보다 많이 기다리고 있을 때 온 일은 바로 503으로 돌려보내요. 상태 확인도 같은 일꾼이 해요. 그래서 바쁘면 상태 확인도 늦어져요."""
import json, socketserver, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
NAME, PORT, SEATS, TAKES = sys.argv[1], int(sys.argv[2]), threading.Semaphore(int(sys.argv[3])), float(sys.argv[4])
LINE, waiting, lock = int(sys.argv[5]) if len(sys.argv) > 5 else 10**9, [0], threading.Lock()


class App(BaseHTTPRequestHandler):
    wbufsize = -1
    def log_message(self, *a): pass

    def do_GET(self):
        with lock:
            if waiting[0] >= LINE and self.path != "/health": return self.send_error(503)
            waiting[0] += 1
        with SEATS:                                                       # 빈 일꾼이 없으면 줄을 서요. 손님이 가 버려도 줄은 그대로예요
            with lock: waiting[0] -= 1
            time.sleep(TAKES if self.path != "/health" else 0.01)
        body = json.dumps({"answered_by": NAME}).encode()
        try: self.send_response(200); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
        except OSError: pass


class Server(ThreadingHTTPServer):
    request_queue_size, daemon_threads = 1024, True
    def server_bind(self): socketserver.TCPServer.server_bind(self); self.server_name, self.server_port = NAME, PORT
    def handle_error(self, *a): pass


Server(("0.0.0.0", PORT), App).serve_forever()
