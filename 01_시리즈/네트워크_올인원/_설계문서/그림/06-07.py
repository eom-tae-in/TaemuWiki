"""06-07 피어링과 트랜짓. 경로는 _examples/06-06 실습의 결과이고 요금은 본문의 계산이에요."""
from importlib import import_module
from netfig import Net
asmap = import_module("06-06").asmap

f = Net("06-07", "대표", "서울에서 서울로, 도쿄를 거쳐", 0, "서울의 사용자가 제공자를 타고 도쿄에 갔다가 서울의 서버로 돌아와요. 두 회사가 서울에서 직접 이으면 바로 가요")
f.box(300, 68, 120, 48, "도쿄", tone="bad", size=18); f.panel(24, 154, 672, 106, "서울", "main")
f.box(44, 196, 150, 50, "사용자의 통신사", tone="main", size=16); f.box(526, 196, 150, 50, "서버의 회사", tone="good", size=16)
f.arrow(140, 192, 296, 100, "", tone="bad"); f.arrow(424, 100, 580, 192, "", tone="bad"); f.text(170, 130, "트랜짓", 16, "bad", True, "middle"); f.text(552, 130, "트랜짓", 16, "bad", True, "middle")
f.line(198, 221, 522, 221, "good", True, 3); f.text(360, 212, "피어링하면 바로", 16, "good", True, "middle")
f.done()

f = Net("06-07", "알리기", "배운 길을 다시 알려도 되나", 0, "손님에게 배운 길은 손님, 피어, 제공자 모두에게 알리고, 피어나 제공자에게 배운 길은 손님에게만 알려요")
f.grid(76, [("손님에게 배움", [("예", "good"), ("예", "good"), ("예", "good")]), ("피어에게 배움", [("예", "good"), ("아니요", "bad"), ("아니요", "bad")]), ("제공자에게 배움", [("예", "good"), ("아니요", "bad"), ("아니요", "bad")])], heads=("손님에게", "피어에게", "제공자에게"), x=160, w=530, h=42, size=17)
f.done()

f = Net("06-07", "산", "올라가고, 한 번 옆으로, 내려가요", 0, "손님에서 제공자로 올라가고 피어로 한 번 옆으로 간 뒤 다른 손님으로 내려가요")
f.box(24, 164, 120, 52, "손님", tone="main", size=18); f.box(190, 74, 130, 52, "제공자", tone="shared", size=18); f.box(400, 74, 130, 52, "제공자", tone="shared", size=18); f.box(576, 164, 120, 52, "손님", tone="main", size=18)
f.arrow(104, 160, 196, 130, "", tone="good"); f.arrow(324, 100, 396, 100, "", tone="good"); f.arrow(524, 130, 616, 160, "", tone="good"); f.text(360, 90, "피어", 15, "good", True, "middle")
f.done()

f = Net("06-07", "요금", "몰리는 시간이 한 달 36시간을 넘나", 0, "매일 70분이면 한 달 35시간이라 버려지고 1Gbit/s로 청구돼요. 매일 90분이면 45시간이라 8Gbit/s로 청구돼요")
k = 400 / 50
for y, n, v, t, w in ((78, "매일 70분", 35, "good", "1Gbit/s로 청구"), (134, "매일 90분", 45, "bad", "8Gbit/s로 청구")): f.text(24, y + 26, n, 16, "plain", True); f.box(130, y, v * k, 42, f"{v}시간", tone=t, size=16); f.text(130 + v * k + 18, y + 26, w, 16, t, True)
f.line(130 + 36 * k, 66, 130 + 36 * k, 192, "shared", True); f.text(130 + 36 * k, 210, "36시간까지 버림", 15, "shared", True, "middle")
f.done()

f = Net("06-07", "광장", "한 스위치에 모두 붙어요", 0, "A, B, C, 클라우드의 라우터가 IXP의 스위치 하나에 붙고, 라우트 서버도 같은 스위치에 붙어요. 트래픽은 스위치로 직접 가요")
for i, n in enumerate(("A", "B", "C", "클라우드")): f.box(24 + i * 174, 72, 150, 46, n, tone="main", size=17); f.line(99 + i * 174, 118, 99 + i * 174, 156, "rest")
f.box(24, 156, 672, 48, "IXP의 스위치 (같은 서브넷)", tone="shared", size=17); f.line(360, 204, 360, 236, "rest", True); f.box(260, 236, 200, 48, "라우트 서버", "경로만 나눠 줌", tone="plan", size=16)
f.done()

f = Net("06-07", "퍼짐", "203.0.113.0/24의 소식이 가는 길", 0, "다른 곳이 B에게 알리면 B는 피어 A와 손님 ISP, 서비스에게 알리고, A는 손님인 ISP와 서비스에게 알려요")
asmap(f, 72, hide=("pc",), flow={("B", "다른 곳"): ("good", -1), ("A", "B"): ("shared", -1), ("ISP", "B"): ("good", -1), ("B", "서비스"): ("good", 1), ("ISP", "A"): ("good", -1), ("A", "서비스"): ("good", 1)})
f.text(384, 176, "피어", 15, "shared", True); f.text(188, 218, "손님", 15, "good", True, "middle"); f.text(628, 104, "손님", 15, "good", True, "middle"); f.text(628, 288, "손님", 15, "good", True, "middle")
f.done()
