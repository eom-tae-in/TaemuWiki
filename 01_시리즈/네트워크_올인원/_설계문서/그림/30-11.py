"""30-11 장애 Address Already in Use. 값은 _examples/30-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-11", "대표", "포트를 잡고 있는 셋", 0, "듣는 프로그램은 LISTEN, 나가는 연결은 ESTAB, 방금 끊은 연결은 TIME-WAIT로 보여요")
f.grid(100, [("다른 프로그램", [("LISTEN", "main"), ("그것을 끌 때", "plain")]),
             ("나가는 연결", [("ESTAB", "shared"), ("그 연결이 끝날 때", "plain")]),
             ("방금 끊은 연결", [("TIME-WAIT", "rest"), ("60초 뒤", "plain")])],
       heads=["ss에 보이는 상태", "풀리는 때"], x=180, w=500, h=40, size=16)
f.done()

f = Net("30-11", "범위", "나가는 연결이 골라 쓰는 포트", 0, "32768에서 60999까지는 나가는 연결이 아무거나 골라 써요. 서버의 포트를 40000으로 정하면 겹쳐요")
x0, w = 40, 620; X = lambda p: x0 + w * p / 65535
f.box(x0, 104, w, 44, "", tone="plain"); f.box(X(32768), 104, X(60999) - X(32768), 44, "나가는 연결", tone="shared", size=16)
for p, t, c in ((8080, "8080", "good"), (40000, "40000", "bad")):
    f.line(X(p), 84, X(p), 166, c, width=4); f.text(X(p), 76, t, 15, c, True, "middle")
for p in (32768, 60999): f.text(X(p), 172, str(p), 14, "plain", False, "middle")
f.done()
