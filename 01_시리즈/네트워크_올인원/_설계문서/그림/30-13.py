"""30-13 장애 Too Many Open Files. 값은 _examples/30-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-13", "대표", "파일 번호가 바닥난 앱의 네 가지 글", 0, "같은 까닭인데 연결, 이름 찾기, 파일, 손님의 화면에서 저마다 다른 오류로 보여요")
rows = [("결제사에 연결", "SocketException: Too many open files", "bad"), ("이름 찾기", "UnknownHostException: … System error", "shared"), ("파일 열기", "FileNotFoundException: … (Too many open files)", "bad"), ("손님의 요청", "Read timed out", "shared")]
for k, (a, b, tone) in enumerate(rows):
    y = 76 + k * 48; f.box(24, y, 150, 38, a, tone="plain", size=15); f.arrow(180, y + 19, 220, y + 19, ""); f.box(226, y, 470, 38, b, tone=tone, size=15)
f.done()

f = Net("30-13", "줄", "파일 번호가 60개인 서버에 손님 100명", 0, "52명은 번호를 받았고, 48명은 연결된 채 줄에서 기다려요. 손님에게는 모두 연결 성공이에요")
x0, w = 40, 620; a = w * 52 / 100
f.box(x0, 84, a, 54, "번호를 받음 52", tone="good", size=17); f.box(x0 + a, 84, w - a, 54, "줄에서 기다림 48", tone="bad", size=17)
f.text(x0 + w / 2, 164, "손님 쪽에서는 100명 모두 연결 성공", 15, "plain", True, "middle")
f.done()
