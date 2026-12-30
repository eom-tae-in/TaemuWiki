"""24-01 Linux 네트워크 구조. 값은 _examples/24-01의 작은 인터넷에서 2026-12-24에 본 것이에요(Ubuntu 24.04, curl 8.5)."""
from netfig import Net

f = Net("24-01", "대표", "인터넷이 되려면 넷이 모두 있어야 해요", 0, "카드가 켜져 있고, 주소가 있고, 길이 있고, 이름을 물어볼 곳이 있어야 해요. ip link, ip addr, ip route, getent로 하나씩 확인해요")
for i, (name, cmd, value) in enumerate([("카드", "ip link", "eth0 UP"), ("주소", "ip addr", "192.168.0.10"), ("길", "ip route", "192.168.0.1"), ("이름", "getent", "192.0.2.53")]):
    x = 24 + i * 172
    f.box(x, 74, 156, 48, name, tone="main", size=17)
    f.text(x + 78, 146, value, 14, "plain", anchor="middle", code=True); f.text(x + 78, 170, cmd, 14, "rest", anchor="middle", code=True)
    if i: f.arrow(x - 16, 98, x, 98)
f.done()

f = Net("24-01", "같은_오류", "망가진 곳은 달라도 curl은 같은 말을 해요", 0, "카드가 꺼지거나 길이 없으면 바로, 게이트웨이가 틀리면 4초, DNS가 틀리면 6초 뒤에 이름을 못 찾는다고 해요. 휴대전화와 서버 주소로 ping을 해 보면 어디인지 갈려요")
f.grid(82, [("카드 꺼짐", [("안 됨", "bad"), ("안 됨", "bad"), ("0초 만에", "bad")]), ("길 없음", [("됨", "good"), ("안 됨", "bad"), ("0초 만에", "bad")]), ("틀린 게이트웨이", [("됨", "good"), ("안 됨", "bad"), ("4초 뒤", "bad")]), ("틀린 DNS", [("됨", "good"), ("됨", "good"), ("6초 뒤", "bad")])],
       ["옆 기기 ping", "서버 주소 ping", "이름을 못 찾음"], 170, 526, h=36, size=14)
f.done()

f = Net("24-01", "카드들", "리눅스가 보는 카드의 종류", 0, "eth0은 바깥과 이어진 카드, lo는 자기 자신, docker0은 상자 안의 스위치, veth는 컨테이너와 이어진 선의 끝, tun은 VPN 프로그램과 이어진 카드예요")
for i, (name, what, tone) in enumerate([("lo", "나 자신", "good"), ("eth0", "바깥", "main"), ("docker0", "가상 스위치", "shared"), ("veth…", "컨테이너", "shared"), ("tun0", "VPN", "plan")]):
    x = 24 + i * 137; f.box(x, 74, 124, 44, name, tone=tone, size=16); f.text(x + 62, 142, what, 14, "plain", anchor="middle")
f.done()
