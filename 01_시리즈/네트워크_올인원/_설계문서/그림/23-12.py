"""23-12 세 저장소의 연결 방식 비교. 값은 _examples/23-12/three로 2026-12-24에 본 것이에요(왕복 6.5ms, 저장소마다 서버 한 대, 앱의 설정은 기본값)."""
from netfig import Net

f = Net("23-12", "대표", "100명이 한꺼번에 왔을 때 앱이 쓰는 연결", 0, "Redis는 연결 하나로 26ms, Kafka는 연결 둘로 20ms, DB는 연결 열 개로 86ms가 걸렸어요")
for i, (name, n, ms, tone) in enumerate([("Redis", 1, 26, "good"), ("Kafka", 2, 20, "main"), ("DB", 10, 86, "shared")]):
    x = 24 + i * 228; f.panel(x, 66, 216, 168, name, tone)
    for k in range(n): y = 158 + (k - (n - 1) / 2) * 9; f.line(x + 20, y, x + 196, y, tone, width=3)
    f.text(x + 16, 224, f"연결 {n}개", 14, tone, True); f.text(x + 200, 224, f"{ms}ms", 14, tone, True, "end")
f.done()

f = Net("23-12", "이어_보내기", "연결 하나에서 셋이 부르면", 0, "Redis에는 앞의 답을 기다리지 않고 이어 보내서 셋이 8ms쯤에 끝나요. DB의 거래는 앞이 끝나야 다음이 시작해서 78ms가 걸려요")
y = f.spans(76, [("Redis 첫째", [(0, 6.5, "", "good")]), ("Redis 둘째", [(0.7, 7.2, "", "good")]), ("Redis 셋째", [(1.4, 7.9, "", "good")]), ("DB 첫째", [(0, 26, "거래", "shared")]), ("DB 둘째", [(0, 26, "차례를 기다림", "wait"), (26, 52, "거래", "shared")]), ("DB 셋째", [(0, 52, "차례를 기다림", "wait"), (52, 78, "거래", "shared")])], 78, x=130, w=550, h=28, gap=8, ticks=[0, 26, 52, 78])
f.done()

f = Net("23-12", "조용히", "연결만 조용히 죽은 뒤, 다시 되기까지", 0, "기본 설정에서 Redis는 939초, Kafka는 61초, DB는 5초가 걸렸어요")
f.bars(74, [("Redis (Lettuce)", 939, "15분 39초", "bad"), ("Kafka", 61, "61초", "shared"), ("DB (HikariCP)", 5, "5초", "good")], 939, x=150, w=420)
f.done()
