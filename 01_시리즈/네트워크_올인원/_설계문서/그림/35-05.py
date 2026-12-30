"""35-05 명령어와 장애 확인 정리표"""
from netfig import Net

f = Net("35-05", "대표", "앞이 되면 뒤로 가요", 0, "이름은 dig, 연결은 nc나 curl, TLS는 openssl, 답은 curl로 확인해요. 앞 단계가 되면 그 아래는 의심에서 빼요")
f.match(76, [
    ("이름", "dig +short api.example.com", "주소가 나오나", "main"),
    ("연결", "nc -vz api.example.com 443", "바로 되나", "shared"),
    ("TLS", "openssl s_client -connect …:443", "날짜와 이름", "plan"),
    ("답", "curl -v https://api.example.com/bikes/123", "상태 코드", "good"),
], heads=("확인할 것", "명령", "볼 것"), widths=(90, 380, 150))
f.done()

f = Net("35-05", "걸린_시간", "얼마나 걸려 실패했는지가 단서예요", 0, "거절은 왕복 한 번 만에, 길 없음은 3초쯤, 연결 시간 초과는 정한 시간까지, 끊김은 쓰는 도중에 나요")
f.spans(76, [
    ("거절", [(0, 0.15, "", "bad")]),
    ("길 없음", [(0, 3, "ARP 답을 기다림", "wait")]),
    ("시간 초과", [(0, 10, "아무 답이 없음", "wait")]),
], 10, 130, 566, 36, 12, (0, 3, 10), "초")
f.text(144, 100, "닫혔다는 답이 바로 와요", 14, "bad", True)
f.done()

f = Net("35-05", "자리", "어디에서 보는 명령인가요", 0, "ping과 traceroute는 가는 길을, ss와 lsof는 내 컴퓨터의 소켓을, tcpdump는 카드를 지나는 패킷을, dig는 이름을 봐요")
f.panel(24, 70, 210, 206, "내 컴퓨터", "main")
for i, (c, t) in enumerate((("ss, lsof", "소켓"), ("ip", "주소와 길"), ("tcpdump", "지나는 패킷"))): f.box(42, 110 + i * 54, 174, 44, c, t, tone="main", size=16)
f.panel(260, 70, 200, 206, "길", "shared")
for i, (c, t) in enumerate((("ping, mtr", "늦음과 유실"), ("traceroute", "멈춘 라우터"), ("dig", "이름의 답"))): f.box(278, 110 + i * 54, 164, 44, c, t, tone="shared", size=16)
f.panel(486, 70, 210, 206, "상대 서버", "good")
for i, (c, t) in enumerate((("nc", "문이 열렸나"), ("openssl", "인증서"), ("curl", "답과 걸린 시간"))): f.box(504, 110 + i * 54, 174, 44, c, t, tone="good", size=16)
f.done()

f = Net("35-05", "묶음", "증상이 표를 골라 줘요", 0, "신고의 말에서 장애의 묶음을 골라요")
f.match(76, [
    ("처음부터 아예 안 돼요", "닿기 전에 멈춤", "8", "main"),
    ("되다가 끊겨요", "이어진 뒤에 끊김", "5", "shared"),
    ("한참 잘되다 점점 안 돼요", "자리가 바닥남", "7", "bad"),
    ("되는데 느려요", "느리거나 잃음", "5", "plan"),
    ("번호가 보여요", "HTTP가 번호로 말함", "12", "good"),
    ("저장소나 클러스터만 안 돼요", "저장소와 클라우드", "9", "rest"),
], heads=("신고", "볼 표", "장애 수"), widths=(270, 270, 80), mono=())
f.done()
