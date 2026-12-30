"""30-36 장애 Redis 연결 실패. 오류 글과 시각은 _examples/30-36에서 2026-12-25에 본 것이에요(Redis 8.4, Lettuce 7.8, 제한 3초)."""
from netfig import Net

f = Net("30-36", "대표", "연결은 다섯 계단이에요", 408, "이름, 포트, 암호, 비밀번호, 준비를 차례로 지나고, 막힌 계단마다 오류 글이 달라요")
f.text(24, 84, "계단", 15, "rest", True); f.text(270, 84, "막히면 보이는 글", 15, "rest", True)
rows = [("이름 찾기", "UnknownHostException", "main"), ("포트에 닿기", "Connection refused", "main"), ("암호 맞추기(TLS)", "Connection reset by peer", "shared"),
        ("비밀번호", "NOAUTH, WRONGPASS", "plan"), ("일할 준비", "LOADING", "good")]
for i, (name, words, tone) in enumerate(rows):
    y = 98 + i * 60
    f.box(24 + i * 8, y, 208, 48, name, tone=tone, size=17); f.text(286, y + 30, words, 17, "bad", code=True)
f.done()

f = Net("30-36", "서로_기다림", "TLS로 말을 건 앱, 평문만 아는 Redis", 340, "Redis는 평문 명령의 줄 끝을 기다리고, 앱은 TLS의 답을 기다려요. 3초 뒤 앱이 포기해요")
f.lanes("앱", "Redis", 72, 316, 0.045)
f.send(100, 300, "TLS 인사, 1,534바이트")
f.hold(500, 3400, "답을 기다림", "left"); f.hold(500, 3400, "줄 끝을 기다림", "right")
f.send(3500, 300, "3초 뒤 끊음", tone="bad")
f.done()
