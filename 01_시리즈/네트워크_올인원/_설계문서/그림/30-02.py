"""30-02 장애 DNS 조회 실패. 값은 _examples/30-01에서 2026-12-25에 잰 것이에요."""
from netfig import Net

f = Net("30-02", "대표", "연결 제한 시간이 2초인데 앱이 기다린 시간", 0, "DNS가 거절하면 0.02초 만에 실패하고, 침묵하면 10초를 기다려요. 연결 제한 시간 2초는 소용이 없었어요")
f.bars(80, [("DNS가 거절", 21, "0.02초", "shared"), ("DNS가 침묵", 10035, "10.0초", "bad")], most=10035, x=130, w=440, h=38, gap=14)
x = 130 + 440 * 2000 / 10035
f.line(x, 72, x, 182, "main", width=3, dashed=True); f.text(x, 202, "정해 둔 2초", 14, "main", True, "middle")
f.done()

f = Net("30-02", "단서", "원인마다 남는 흔적", 0, "이름이 없으면 바로 끝나고, DNS가 꺼지면 거절, 길이 막히거나 위의 서버가 멈추면 10초 뒤 시간 초과예요")
f.grid(100, [("이름이 없음", [("0.02초", "plain"), ("not known", "main"), ("NXDOMAIN", "main")]),
             ("DNS가 꺼짐", [("0.02초", "plain"), ("Temporary failure", "shared"), ("refused", "shared")]),
             ("53번이 막힘", [("10초", "bad"), ("Temporary failure", "shared"), ("timed out", "bad")]),
             ("위 서버가 침묵", [("10초", "bad"), ("Temporary failure", "shared"), ("timed out", "bad")])],
       heads=["걸린 시간", "예외의 끝", "dig"], x=150, w=530, h=38, size=15)
f.done()
