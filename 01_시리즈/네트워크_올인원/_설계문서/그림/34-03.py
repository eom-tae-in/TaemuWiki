"""34-03 면접 Level 1 기초 개념 2"""
from netfig import Net

f = Net("34-03", "대표", "첫 요청의 네 걸음과 질문의 자리", 0, "이름 찾기에는 나뉜 DNS와 TTL, 연결에는 포트와 소켓과 세 번의 악수, 암호에는 두 가지 암호와 인증서, 대화에는 무상태와 상태 코드와 연결 재사용이 있어요")
for i, (name, tone, items) in enumerate((("이름 찾기", "plan", ["나뉜 DNS", "누가 누구에게", "DNS의 TTL"]), ("연결", "main", ["포트", "소켓", "세 번의 악수"]), ("암호", "good", ["지키는 것", "두 가지 암호", "인증서"]), ("대화", "shared", ["무상태", "상태 코드", "연결 재사용"]))):
    x = 24 + i * 172; f.panel(x, 72, 148, 146, name, tone)
    for j, t in enumerate(items): f.text(x + 14, 130 + j * 32, t, 16, "plain")
    if i < 3: f.arrow(x + 149, 145, x + 170, 145, "", tone="rest")
f.done()

f = Net("34-03", "포트", "주소는 하나, 받는 프로그램은 셋", 0, "198.51.100.20에 온 것을 443번은 nginx, 8080번은 앱, 3306번은 MariaDB가 받아요")
f.box(24, 122, 200, 60, "198.51.100.20", "", tone="rest", size=18)
for i, (p, n, tone) in enumerate((("443", "nginx", "main"), ("8080", "Spring Boot", "good"), ("3306", "MariaDB", "shared"))):
    y = 74 + i * 56; f.arrow(226, 152, 340, y + 23, "", tone="rest"); f.box(346, y, 90, 46, p, "", tone=tone, size=18); f.text(456, y + 29, n, 18, "plain")
f.done()

f = Net("34-03", "악수", "서로의 첫 번호를 알리고 확인해요", 0, "노트북이 SYN 1000을 보내고, 서버가 SYN 5000과 ACK 1001을 보내고, 노트북이 ACK 5001을 보내요. 두 번으로 끝내면 서버는 자기 번호가 닿았는지 몰라요")
f.lanes("노트북", "서버", 62, 262, 1)
f.send(24, 34, "SYN 1000", "shared"); f.send(72, 34, "SYN 5000, ACK 1001", "main", back=True); f.send(120, 34, "ACK 5001", "shared")
f.mark(106, "내 번호가 닿음", "left", "good", True); f.mark(154, "내 번호도 닿음", "right", "good", True)
f.done()
