"""23-05 Kafka의 통신 구조. 값은 _examples/23-05에서 2026-12-24에 본 것이에요(Kafka 4.4, 서버 셋)."""
from netfig import Net

f = Net("23-05", "대표", "주소록을 먼저, 글은 맡은 서버로", 282, "앱은 적어 둔 주소로 한 번 물어 주소록을 받아요. 그다음에는 주소록을 보고 조각마다 맡은 서버로 직접 보내요")
f.box(24, 140, 110, 62, "앱", tone="main", size=17); f.panel(196, 66, 212, 196, "받은 주소록", tone="shared"); f.arrow(138, 171, 192, 171, tone="shared")
for i in range(3):
    y = 104 + i * 52; f.box(212, y, 180, 40, f"조각 {i}: kafka{i + 1}", tone="plain", size=15); f.arrow(396, y + 20, 526, y + 20, tone="main"); f.text(464, y + 13, f"조각 {i}의 글", 13, "main", anchor="middle")
    f.box(530, y, 166, 40, f"kafka{i + 1}", tone="plan", size=15)
f.done()

f = Net("23-05", "광고", "들어간 문은 맞는데 받은 주소가 틀리면", 250, "앱은 Kafka에 이어져 주소록을 받았어요. 그런데 주소록에 localhost라고 적혀 있어서 글을 자기 자신에게 보내려다 실패해요")
f.panel(24, 66, 260, 160, "앱의 컴퓨터"); f.box(48, 104, 212, 42, "앱", tone="main"); f.box(48, 176, 212, 38, "localhost:9094", tone="bad", size=15)
f.panel(456, 66, 240, 160, "Kafka의 컴퓨터"); f.box(480, 104, 192, 42, "10.0.20.51:9094", tone="good", size=15)
f.arrow(264, 116, 474, 116, tone="good"); f.text(370, 106, "주소록?", 14, "good", True, "middle")
f.arrow(474, 136, 264, 136, tone="shared"); f.text(370, 156, "localhost:9094", 14, "shared", True, "middle", code=True)
f.arrow(154, 148, 154, 174, tone="bad"); f.text(168, 166, "글 보내기: 거절됨", 14, "bad", True)
f.done()

f = Net("23-05", "글자", "요청 하나의 앞부분", 0, "맨 앞 네 바이트가 길이예요. 그 뒤에 부탁의 종류와 판, 짝을 맞추는 번호, 손님의 이름이 와요")
f.fields(84, [[("길이 13", 32, "00 00 00 0d", "rest")], [("종류 18", 16, "00 12", "main"), ("판 0", 16, "00 00", "main")], [("번호 7", 32, "00 00 00 07", "shared")], [("이름의 길이 3", 16, "00 03", "rest"), ("a, p", 16, "61 70", "plan")]])
f.done()
