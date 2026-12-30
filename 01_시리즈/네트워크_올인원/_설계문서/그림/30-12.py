"""30-12 장애 Cannot Assign Requested Address. 값은 _examples/30-01에서 2026-12-25에 잰 것이에요."""
from netfig import Net

f = Net("30-12", "대표", "1초에 500번, 매번 새로 연결하면", 0, "57초 만에 28,408번째에서 막혀요. 포트 하나는 60초 뒤에야 돌아와요")
x0, y0, w, h = 70, 210, 560, 130; X = lambda t: x0 + w * t / 70; Y = lambda n: y0 - h * n / 28408
f.line(x0, y0, x0 + w, y0, "rest", width=2); f.line(x0, y0, X(56.8), Y(28408), "main", width=4)
f.line(x0, Y(28408), x0 + w, Y(28408), "bad", width=2, dashed=True); f.text(x0 + 6, Y(28408) - 8, "포트가 모두 찼어요 (28,232개)", 14, "bad", True, "start")
f.line(X(56.8), Y(28408), X(56.8), y0, "bad", width=2, dashed=True)
f.text(X(56.8), y0 + 22, "57초", 15, "bad", True, "middle"); f.text(x0, y0 + 22, "0", 14, "plain", False, "middle"); f.text(X(27), Y(18000), "기다리는 포트", 14, "main", True, "middle")
f.done()

f = Net("30-12", "목적지", "포트가 100개일 때 상대마다 쓴 것", 0, "8080으로 가는 100개가 모두 찼어도 8081로는 새로 맺을 수 있어요")
f.bars(80, [("결제사:8080", 100, "100/100", "bad"), ("결제사:8081", 5, "5/100", "good")], most=100, x=150, w=430, h=34, gap=12)
f.done()
