"""26-14 Kubernetes 네트워크 장애 분석. 값은 _examples/26-14에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("26-14", "대표", "자리를 한 칸씩 넓혀 가며 불러요", 0, "앱 안에서 시작해 옆 Pod, 다른 노드, 서비스의 주소, 이름, 클러스터 밖으로 넓혀요. 자리마다 새로 지나는 것이 하나씩이에요")
f.text(24, 78, "부르는 자리", 14, "rest", True); f.text(24, 156, "새로 지나는 것", 14, "rest", True)
for i, (a, b) in enumerate([("앱 안", "앱"), ("옆 Pod", "여는 주소"), ("다른 노드", "노드 사이"), ("서비스", "Pod 목록"), ("이름", "DNS"), ("밖", "규칙")]):
    x = 24 + i * 116; f.box(x, 88, 92, 42, a, tone="main", size=14); f.box(x, 166, 92, 42, b, tone="shared", size=14)
    if i: f.arrow(x - 24, 109, x - 1, 109, tone="main")
f.done()

O, N, R, S = ("됨", "good"), ("이름 없음", "shared"), ("거절", "bad"), ("침묵", "plan")
f = Net("26-14", "무늬", "고장 여섯 가지를 여섯 자리에서", 0, "고장마다 처음으로 안 되기 시작한 자리나 안 되는 모습이 달라요")
f.grid(82, [("앱이 안에만 열림", [O, R, R, R, R, ("404", "bad")]), ("이름표가 틀림", [O, O, O, R, R, ("404", "bad")]), ("포트가 틀림", [O, O, O, R, R, ("502", "bad")]),
            ("봉투가 막힘", [O, O, S, S, S, S]), ("DNS가 멈춤", [O, O, O, O, N, O]), ("규칙이 틀림", [O, O, O, O, O, ("404", "bad")])],
       ["앱 안", "옆 Pod", "다른 노드", "서비스", "이름", "밖"], 150, 546, h=34, size=14)
f.done()

f = Net("26-14", "가끔", "앱 셋 가운데 하나가 멈췄을 때, 30번 부르면", 0, "포트가 열렸는지만 보면 멈춘 앱도 준비됨이라 요청의 일부가 침묵해요. 답을 받아 보는 확인이면 목록에서 빠져서 모두 돼요")
for y, name, tone, mark, ok, bad in [(66, "tcpSocket으로 확인", "bad", "준비됨", 17, 13), (176, "httpGet으로 확인", "good", "빠짐", 30, 0)]:
    f.panel(24, y, 672, 96, name, tone)
    for i in range(3): f.box(40 + i * 92, y + 36, 82, 46, "앱" if i else "멈춘 앱", sub="준비됨" if i else mark, tone="good" if i else "bad", size=14)
    w = 350; a = w * ok / 30
    f.box(330, y + 40, a, 38, f"됨 {ok}번", tone="good", size=14)
    if bad: f.box(330 + a, y + 40, w - a, 38, f"침묵 {bad}번", tone="plan", size=14)
f.done()
