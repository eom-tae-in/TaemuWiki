"""18-02 Java NIO와 Selector. 값은 _examples/18-02 실습에서 2026-12-24에 본 것이에요(JDK 25, Linux 6.18)."""
from netfig import Net

f = Net("18-02", "대표", "스레드 하나가 셋을 지켜봐요", 262, "mina, jun, boss의 채널을 Selector 하나에 등록하면, 말한 jun만 골라 알려 줘서 스레드 하나가 jun의 데이터만 버퍼로 읽어요")
for i, (who, tone, sub) in enumerate((("mina", "rest", "조용함"), ("jun", "good", "말했음"), ("boss", "rest", "조용함"))):
    y = 70 + i * 60; f.box(24, y, 170, 48, f"{who}의 채널", sub=sub, tone=tone, size=15); f.arrow(196, y + 24, 266, 118 + i * 24, "", tone=tone)
f.box(270, 94, 160, 96, "Selector", sub="jun이 준비됨", tone="shared", size=18); f.box(520, 94, 176, 96, "스레드 하나", sub="jun만 버퍼로 읽기", tone="main", size=18); f.arrow(434, 142, 516, 142, "", tone="shared")
f.done()

f = Net("18-02", "버퍼", "bike12를 넣고 4칸을 꺼내요", 400, "10칸 버퍼에 6바이트를 넣으면 position이 6, limit이 10이고, flip하면 position 0, limit 6, 4바이트를 꺼내면 position 4, compact하면 남은 두 글자가 앞으로 가고 position 2, limit 10이에요")
x0, w = 150, 52
for i, (name, cells, p, l) in enumerate((("put", "bike12", 6, 10), ("flip()", "bike12", 0, 6), ("get 4칸", "bike12", 4, 6), ("compact()", "12", 2, 10))):
    y = 84 + i * 80; f.text(24, y + 26, name, 16, "ink" if False else "main", True)
    for c in range(10):
        inside = p <= c < l; has = c < len(cells)
        f.box(x0 + c * w, y, w - 4, 40, cells[c] if has else "", tone="good" if inside and i in (1, 2) else ("shared" if inside else "rest"), size=16)
    f.text(x0 + p * w + 2, y - 6, "position", 13, "main", True); f.text(x0 + l * w - 4, y + 56, "limit", 13, "bad", True, "end")
f.done()

f = Net("18-02", "헛돌기", "1초 동안 깨어난 횟수", 0, "제대로 만들면 11번, 보낼 것이 없는데 쓰기를 지켜보면 1,339,098번, 떠난 손님을 닫지 않으면 1,063,442번 깨어나요")
f.bars(72, [("제대로", 11, "11번", "good"), ("쓰기를 늘 지켜봄", 1339, "1,339,098번", "bad"), ("-1을 안 닫음", 1063, "1,063,442번", "bad")], 1339, x=160, w=330)
f.done()

f = Net("18-02", "나눠_쓰기", "10MB를 세 번 write했어요", 0, "안 막히는 소켓에 10,000,000바이트를 쓰면 첫 번째에 3,919,467, 두 번째에 333,312, 세 번째에 0바이트만 들어가요")
f.bars(72, [("첫 번째", 3919, "3,919,467바이트", "main"), ("두 번째", 333, "333,312바이트", "main"), ("세 번째", 20, "0바이트", "bad"), ("아직 남음", 5747, "5,747,221바이트", "rest")], 5747, x=110, w=400)
f.done()
