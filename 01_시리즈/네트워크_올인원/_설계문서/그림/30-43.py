"""30-43 장애 Security Group 설정 오류. 흐름 로그의 결과는 _examples/30-43의 작은 AWS(moto와 nftables)에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-43", "대표", "DB는 app-sg를 단 서버만 받아요", 300, "새로 늘어난 서버에는 이름이 비슷한 다른 그룹이 붙어 있어서 DB가 받지 않아요")
for i, (n, g, t) in enumerate((("앱 1", "app-sg", "good"), ("앱 2", "app-sg", "good"), ("새 앱", "app-base-sg", "bad"))):
    y = 70 + i * 74; f.box(24, y, 170, 58, n, sub=g, tone=t, size=17)
    f.arrow(198, y + 29, 404 if i < 2 else 330, 144 + (i - 1) * 14 + 27 if i < 2 else 232, "")
f.shapes.append('<path d="M342 222 l20 20 m0 -20 l-20 20" stroke="#c92a2a" stroke-width="4" fill="none"/>')
f.box(410, 118, 276, 106, "DB", sub="3306: app-sg에서 온 것만", tone="main", size=19)
f.done()

f = Net("30-43", "문", "새 앱에서 DB로 가는 요청이 지나는 문", 250, "문은 둘이에요. 보내는 카드의 나가기와 받는 카드의 들어오기예요. 새 앱의 들어오기는 이 요청과 상관없어요")
f.panel(24, 66, 292, 164, "새 앱의 카드", "rest"); f.panel(404, 66, 292, 164, "DB의 카드", "rest")
f.box(44, 104, 252, 46, "들어오기", sub="상관없음", tone="plain", size=16)
f.box(44, 168, 252, 46, "나가기", sub="ACCEPT", tone="good", size=16)
f.box(424, 168, 252, 46, "들어오기", sub="REJECT", tone="bad", size=16)
f.box(424, 104, 252, 46, "나가기", sub="상관없음", tone="plain", size=16)
f.arrow(300, 191, 418, 191, "3306")
f.done()
