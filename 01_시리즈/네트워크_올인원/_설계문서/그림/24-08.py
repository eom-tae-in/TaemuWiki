"""24-08 tcpdump와 Wireshark. 값은 _examples/24-08에서 2026-12-24에 본 것이에요(tcpdump 4.99.4)."""
from netfig import Net

f = Net("24-08", "대표", "노트북에서는 똑같이 보이는 두 고장", 0, "SYN이 가는 길에서 사라져도, SYN-ACK이 오는 길에서 사라져도 노트북에는 SYN만 보여요. 서버에서는 앞의 것은 아무것도 안 보이고 뒤의 것은 둘 다 보여요")
for y, back in [(74, False), (176, True)]:
    f.box(24, y, 150, 62, "노트북", sub="SYN만 보여요", tone="rest", size=16)
    f.box(546, y, 150, 62, "서버", sub="둘 다 보여요" if back else "안 보여요", tone="good" if back else "bad", size=16)
    if back:
        f.arrow(174, y + 18, 546, y + 18, tone="main"); f.text(240, y + 10, "SYN", 14, "main", True, "middle")
        f.arrow(546, y + 46, 384, y + 46, tone="bad"); f.text(470, y + 38, "SYN-ACK", 14, "bad", True, "middle"); f.text(374, y + 51, "사라짐", 14, "bad", True, "end")
    else:
        f.arrow(174, y + 31, 336, y + 31, tone="bad"); f.text(240, y + 23, "SYN", 14, "bad", True, "middle"); f.text(346, y + 36, "사라짐", 14, "bad", True)
f.done()

f = Net("24-08", "네_자리", "요청 하나를 네 자리에서 떴을 때", 0, "노트북과 공유기 바깥과 로드밸런서 앞에서는 순서 번호가 337654453으로 같고 주소만 바뀌어요. 앱 앞에서는 로드밸런서가 새로 만든 다른 연결이에요")
f.grid(82, [("노트북", [("192.168.0.10:35874", "main"), ("337654453", "good")]), ("공유기 바깥", [("203.0.113.10:35874", "shared"), ("337654453", "good")]),
            ("로드밸런서 앞", [("203.0.113.10:35874", "shared"), ("337654453", "good")]), ("앱 앞", [("10.0.0.50:39030", "plan"), ("다른 연결", "rest")])],
       ["보낸 쪽", "순서 번호"], 150, 546, h=40)
f.done()

f = Net("24-08", "방화벽", "tcpdump는 카드 바로 옆에 있어요", 0, "들어올 때는 카드, tcpdump, 방화벽, 앱의 차례이고 나갈 때는 앱, 방화벽, tcpdump, 카드의 차례예요")
for y, name, order in [(72, "들어올 때", ["카드", "tcpdump", "방화벽", "앱"]), (134, "나갈 때", ["앱", "방화벽", "tcpdump", "카드"])]:
    f.text(24, y + 27, name, 15, "rest", True)
    for i, t in enumerate(order):
        x = 116 + i * 150; f.box(x, y, 120, 42, t, tone={"tcpdump": "main", "방화벽": "bad"}.get(t, "rest"), size=16)
        if i: f.arrow(x - 30, y + 21, x, y + 21, tone="rest")
f.done()
