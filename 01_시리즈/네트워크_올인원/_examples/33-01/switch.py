"""switch.py    스위치 쪽 심부름꾼. 선이 끊기고 이어지는 것을 제어기에 알리고, 받은 규칙을 커널에 넣어요. 길은 스스로 정하지 않아요"""
import json, os, socket, subprocess, threading, time
def ports(): return {p[3:]: open(f"/sys/class/net/{p}/operstate").read().strip() == "up" for p in os.listdir("/sys/class/net") if p.startswith("to-s") and p != "to-seoul"}
def serve(c):
    def tell():
        last = None
        while True:
            now = ports()
            if now != last: c.sendall((json.dumps({"ports": now}) + "\n").encode()); last = now
            time.sleep(0.1)
    threading.Thread(target=lambda: quiet(tell), daemon=True).start()
    for line in c.makefile():
        for to, via in json.loads(line)["routes"].items(): subprocess.run(["ip", "route", "replace", to, "via", via] if via else ["ip", "route", "del", to], capture_output=True)
def quiet(f):
    try: f()
    except OSError: pass
s = socket.create_server(("", 6653))
while True: c, _ = s.accept(); threading.Thread(target=lambda: quiet(lambda: serve(c)), daemon=True).start()
