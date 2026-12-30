"""dns.py    어떤 이름이든 tls 컨테이너의 주소로 답하는 작은 DNS. DELAY초를 기다렸다 답해요"""
import os, socket, struct, threading, time
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM); s.bind(("0.0.0.0", 53))
ip = socket.inet_aton(socket.gethostbyname("tls"))


def answer(q, who):
    end = q.index(0, 12) + 5; a = q[end - 4:end - 2] == b"\0\1"                                  # A를 물었을 때만 주소를 줘요
    time.sleep(float(os.environ["DELAY"]))
    s.sendto(q[:2] + b"\x81\x80\0\1" + struct.pack(">H", a) + b"\0\0\0\0" + q[12:end] + (b"\xc0\x0c\0\1\0\1\0\0\0\0\0\4" + ip if a else b""), who)


while True: threading.Thread(target=answer, args=s.recvfrom(512)).start()
