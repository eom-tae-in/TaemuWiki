"""17-09 Unix Domain Socket. 값은 _examples/17-09 실습에서 2026-12-24에 본 것이에요(Linux 6.18, JDK 25)."""
from netfig import Net

f = Net("17-09", "대표", "같은 컴퓨터 안에서 말하는 두 길", 250, "127.0.0.1로 말하면 TCP와 IP를 내려갔다가 다시 올라와 35us가 걸려요. Unix 소켓은 상대의 소켓 버퍼에 바로 넣어 28us가 걸려요")
for y, name, path, tone in ((76, "127.0.0.1:8080", ("TCP", "IP", "lo", "IP", "TCP"), "shared"), (168, "/tmp/shop.sock", ("상대의 소켓 버퍼",), "good")):
    f.text(24, y + 4, name, 15, tone, True); f.box(24, y + 14, 70, 44, "앱", tone="main"); f.box(530, y + 14, 70, 44, "앱", tone="main")
    w = 400 // len(path)
    for i, p in enumerate(path): f.box(112 + i * w, y + 14, w - 8 if len(path) > 1 else 392, 44, p, tone=tone, size=15)
f.text(612, 118, "35us", 18, "shared", True); f.text(612, 210, "28us", 18, "good", True)
f.done()

f = Net("17-09", "문의_권한", "srw-rw---- root root shop.sock", 0, "소켓 파일의 권한이 주인과 그룹에게만 열려 있어요. mina는 Permission denied, root는 들어가고 서버는 커널에게 물어 root라는 것을 알아요")
f.grid(72, [("mina", [("권한 없음", "bad"), ("Permission denied", "bad"), ("두드린 것도 모름", "rest")]), ("root", [("주인", "good"), ("들어감", "good"), ("root (root)", "good")])], ("파일 권한", "connect", "서버가 물어본 이름"), 90, 606, h=48, size=15)
f.done()

f = Net("17-09", "남은_파일", "서버가 죽어도 파일은 남아요", 0, "강제로 끝낸 뒤에도 파일이 남아서 connect는 Connection refused, 다시 bind하면 Address already in use예요. 파일을 지우면 다시 열려요")
f.grid(72, [("shop.sock", [("있음", "good"), ("있음", "bad"), ("없음", "rest")]), ("connect", [("들어감", "good"), ("refused", "bad"), ("No such file", "bad")]), ("새로 bind", [("already in use", "rest"), ("already in use", "bad"), ("열림", "good")])], ("서버가 켜짐", "강제로 끝낸 뒤", "파일을 지운 뒤"), 110, 586, h=44, size=15)
f.done()
