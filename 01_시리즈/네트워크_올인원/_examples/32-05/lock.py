"""자물쇠 흉내. 서버가 만든 열쇠(16바이트)를 휴대폰이 무선으로 건네면, 자물쇠가 인터넷 없이 스스로 확인해요"""
import hashlib, hmac, struct, time
SECRET = {7: b"seven-lock-secret-32-bytes-long!"}               # 자물쇠를 달 때 서버와 자물쇠에만 넣은 비밀

def sign(bike, body):
    mac = hmac.new(SECRET[bike], bytes([bike]) + body, hashlib.sha256)
    return mac.digest()[:8]

def issue(bike, rental, seconds): body = struct.pack(">II", rental, int(time.time()) + seconds); return body + sign(bike, body)

class Lock:
    def __init__(self, bike): self.bike, self.last = bike, 0
    def hear(self, key):
        rental, until = struct.unpack(">II", key[:8])
        if not hmac.compare_digest(key[8:], sign(self.bike, key[:8])): return "거절: 서명이 달라요"
        if time.time() > until: return "거절: 시간이 지났어요"
        if rental <= self.last: return "거절: 이미 쓴 열쇠예요"
        self.last = rental; return "열림"

lock, key = Lock(7), issue(7, 1201, 30)
print(f"열쇠 {len(key)}바이트: {key.hex(' ')}")
print("받은 열쇠 그대로    ", lock.hear(key))
print("엿들은 것을 또 보냄 ", lock.hear(key))
print("대여 번호를 고침    ", lock.hear(struct.pack(">I", 1300) + key[4:]))
print("1초짜리를 2초 뒤에  ", (lambda k: (time.sleep(2.1), lock.hear(k))[1])(issue(7, 1202, 1)))
