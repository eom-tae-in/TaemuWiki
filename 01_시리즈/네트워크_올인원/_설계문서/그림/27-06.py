"""27-06 Security Group과 Network ACL. 막힌 자리는 _examples/27-01에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-06", "대표", "들어오는 것만 열어 준 두 개의 문", 0, "보안 그룹은 답을 저절로 내보내지만, 네트워크 ACL은 나가는 것도 따로 허락해야 해요")
for y, name, sub, ok in ((74, "보안 그룹", "서버의 문", True), (154, "네트워크 ACL", "서브넷의 문", False)):
    f.box(262, y, 196, 60, name, sub=sub, tone="good" if ok else "bad", size=16)
    f.text(24, y + 23, "요청", 14, "main", True); f.arrow(66, y + 18, 258, y + 18, tone="main"); f.arrow(462, y + 18, 640, y + 18, tone="main")
    f.text(24, y + 47, "답", 14, "good" if ok else "bad", True)
    f.arrow(640, y + 42, 462, y + 42, tone="good" if ok else "bad", dashed=not ok)
    if ok: f.arrow(258, y + 42, 66, y + 42, tone="good")
    else: f.text(250, y + 47, "막힘", 14, "bad", True, "end")
    f.text(656, y + 35, "DB", 15, "plan", True)
f.done()

f = Net("27-06", "겹", "패킷이 지나는 문의 차례", 0, "들어올 때는 서브넷의 문을 먼저, 서버의 문을 나중에 지나요")
f.panel(24, 62, 672, 170, "VPC", "rest"); f.panel(70, 98, 600, 118, "서브넷  ·  네트워크 ACL", "shared"); f.panel(250, 134, 390, 66, "네트워크 카드  ·  보안 그룹", "good")
f.box(500, 146, 126, 42, "DB 3306", tone="plan", size=15); f.arrow(36, 176, 244, 176, tone="main"); f.arrow(256, 180, 494, 180, tone="main")
f.done()

f = Net("27-06", "이어_달리기", "앞사람의 그룹만 들여보내요", 0, "서버의 주소를 안 적어서, 서버가 늘거나 바뀌어도 규칙은 그대로예요")
for x, name, sub, tone in ((24, "lb-sg", "로드밸런서", "main"), (274, "app-sg", "앱 서버", "shared"), (524, "data-sg", "DB", "good")): f.box(x, 92, 172, 58, name, sub=sub, tone=tone, size=16)
for x, port in ((200, "8080"), (450, "3306")): f.arrow(x, 121, x + 70, 121, tone="main"); f.text(x + 35, 108, port, 14, "main", True, "middle")
f.done()

f = Net("27-06", "임시_포트", "답이 돌아가는 포트의 범위", 0, "앱이 직접 부를 때와 NAT Gateway나 로드밸런서를 거칠 때가 달라요")
f.spans(82, [("리눅스", [(32768, 61000, "32768~61000", "main")]), ("윈도우", [(49152, 65535, "49152~", "plan")]), ("NAT, ELB, Lambda", [(1024, 65535, "1024~65535", "shared")])],
        65535, x=170, w=510, h=34, gap=12, ticks=[1024, 32768, 65535], unit="")
f.done()
