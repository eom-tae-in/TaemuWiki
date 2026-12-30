"""27-02 VPC와 서브넷 설계. 주소는 00-03의 공통 예시, 나간 주소와 거절은 _examples/27-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-02", "대표", "서브넷의 종류는 바깥으로 가는 길이 정해요", 0, "퍼블릭은 인터넷 게이트웨이로, 프라이빗은 NAT를 거쳐 나가기만, 격리 서브넷은 바깥으로 가는 길이 없어요")
f.panel(24, 62, 672, 196, "VPC 10.0.0.0/16", "main")
for i, (name, who, tone, come, go) in enumerate((("퍼블릭 서브넷", "로드밸런서", "shared", 1, 1), ("프라이빗 서브넷", "앱", "good", 0, 1), ("격리 서브넷", "DB", "plan", 0, 0))):
    x = 40 + i * 218; f.panel(x, 94, 204, 150, name, tone); f.box(x + 14, 130, 176, 44, who, tone=tone, size=15)
    f.text(x + 16, 200, "인터넷에서 들어오기", 13); f.text(x + 188, 200, "됨" if come else "안 됨", 13, "good" if come else "bad", True, "end")
    f.text(x + 16, 226, "인터넷으로 나가기", 13); f.text(x + 188, 226, "됨" if go else "안 됨", 13, "good" if go else "bad", True, "end")
f.done()

f = Net("27-02", "열여섯_칸", "10.0.30.0/28의 주소 16개", 0, "앞의 넷과 맨 끝은 AWS가 써요. 내가 쓸 수 있는 것은 11개예요")
for n in range(16): f.box(24 + (n % 8) * 84.5, 74 + (n // 8) * 50, 78, 42, f".{n}", tone="bad" if n in (0, 1, 2, 3, 15) else "good", size=15)
f.text(24, 194, "빨강은 AWS의 몫", 13, "bad", True)
f.done()

f = Net("27-02", "나누기", "65,536개를 처음부터 다 나누지 않아요", 0, "앱에 큰 덩어리를 주고, 절반 넘게 비워 둬요")
f.spans(76, [("10.0.0.0/16", [(0, 3, "", "shared"), (8, 16, "앱 a", "good"), (16, 24, "앱 b", "good"), (24, 32, "앱 c", "good"), (32, 64, "비워 둠", "rest")])], 64, 130, 560, h=52, gap=10, ticks=[0, 8, 16, 24, 32, 64], unit="K개")
f.text(24, 178, "주황은 공개와 데이터 서브넷", 13, "shared", True)
f.done()

f = Net("27-02", "겹침", "같은 주소를 쓰는 두 VPC는 못 이어요", 0, "대여의 VPC와 협력사의 VPC가 같은 10.0.0.0/16이면 10.0.10.87이 어느 쪽인지 알 수 없어요")
for y, right, tone, word in ((72, "10.0.0.0/16", "bad", "이을 수 없음"), (138, "10.1.0.0/16", "good", "이을 수 있음")):
    f.box(24, y, 210, 50, "10.0.0.0/16", sub="우리", tone="main", size=15); f.box(486, y, 210, 50, right, sub="협력사", tone=tone, size=15)
    f.line(238, y + 25, 482, y + 25, tone, dashed=(tone == "bad")); f.text(360, y + 17, word, 14, tone, True, "middle")
f.done()
