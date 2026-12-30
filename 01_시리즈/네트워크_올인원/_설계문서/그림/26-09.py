"""26-09 NetworkPolicy와 Egress. 값은 _examples/26-09에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("26-09", "대표", "대여를 부를 수 있는 Pod", 0, "규칙이 없으면 둘 다 되고, 정산만 허락한 규칙을 하나 넣으면 다른 Pod은 막혀요")
for x, t, tone, ok in [(24, "규칙이 없을 때", "rest", True), (372, "정산만 허락한 뒤", "plan", False)]:
    f.panel(x, 62, 324, 150, t, tone)
    f.box(x + 16, 100, 110, 42, "정산", tone="main", size=15); f.box(x + 16, 156, 110, 42, "다른 Pod", tone="shared", size=15)
    f.box(x + 214, 122, 94, 56, "대여", tone="good", size=15)
    f.arrow(x + 126, 121, x + 214, 142, tone="good")
    if ok: f.arrow(x + 126, 177, x + 214, 160, tone="good")
    else: f.line(x + 126, 177, x + 186, 166, "bad", width=2); f.text(x + 197, 171, "✕", 18, "bad", True, "middle")
f.done()

f = Net("26-09", "두_문", "연결 하나가 지나는 두 문", 0, "보내는 쪽의 나가는 규칙과 받는 쪽의 들어오는 규칙이 모두 허락해야 해요")
f.box(24, 72, 110, 60, "정산", tone="main", size=15); f.arrow(134, 102, 172, 102, tone="rest")
f.box(172, 72, 150, 60, "나가는 문", sub="Egress", tone="shared", size=15); f.arrow(322, 102, 398, 102, tone="rest")
f.box(398, 72, 150, 60, "들어오는 문", sub="Ingress", tone="plan", size=15); f.arrow(548, 102, 586, 102, tone="rest")
f.box(586, 72, 110, 60, "대여", tone="good", size=15)
f.done()

f = Net("26-09", "하던_연결", "모두 막는 규칙을 넣은 뒤의 정산", 0, "새 연결은 바로 막히지만 이미 맺은 연결은 k3s와 Calico에서 계속 통했어요")
f.spans(66, [("새 연결", [(0, 4, "됨", "good"), (4, 14, "막힘", "bad")]), ("하던 연결", [(0, 14, "계속 됨", "good")])], 14, x=130, w=560, h=40, gap=14, ticks=[0, 4, 8, 12], unit="초")
f.done()
