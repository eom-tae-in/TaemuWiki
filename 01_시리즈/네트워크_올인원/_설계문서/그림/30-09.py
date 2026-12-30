"""30-09 장애 Broken Pipe. 값은 _examples/30-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-09", "대표", "손님은 1.5초에 떠나고, 서버는 3초에 알아요", 0, "서버가 1초마다 한 글자씩 써요. 떠난 뒤의 첫 쓰기는 성공하고 그다음 쓰기에서 Broken pipe가 나요")
x0, w = 110, 540; X = lambda t: x0 + w * t / 3.6
f.text(24, 104, "손님", 15, "plain", True); f.box(X(0), 80, X(1.5) - X(0), 38, "기다림", tone="main", size=16); f.box(X(1.53), 80, X(3.6) - X(1.53), 38, "떠남", tone="rest", size=16)
f.text(24, 168, "서버의 쓰기", 15, "plain", True)
for t, s, c in ((1, "됨", "good"), (2, "됨", "shared"), (3, "Broken pipe", "bad")):
    q = 122 if t == 3 else 62; f.box(X(t) - q / 2, 144, q, 38, s, tone=c, size=15)
for t in (0, 1, 2, 3): f.text(X(t), 208, f"{t}초" if t == 3 else str(t), 14, "plain", False, "middle")
f.done()

f = Net("30-09", "올리기", "20MB를 올리다가 64KB에서 멈췄어요", 0, "쓰기에서는 Broken pipe만 보이지만, 받은 것을 읽어 보면 413이라는 까닭이 와 있어요")
f.box(24, 84, 300, 54, "쓰기: Broken pipe", tone="bad", size=17); f.arrow(332, 111, 388, 111, ""); f.box(396, 84, 300, 54, "읽기: 413", tone="good", size=17, sub="Content Too Large")
f.done()
