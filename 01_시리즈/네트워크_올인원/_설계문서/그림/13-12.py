"""13-12 HTTPS에서 보이는 것과 보이지 않는 것. 값은 _examples/13-12 실습에서 2026-12-24에 본 것이에요(nginx 1.29.8, curl 8.18, tshark 4.6)."""
from netfig import Net

def grid(f, y, rows, heads, x=190, w=506, h=42):
    """줄마다 보임과 안 보임을 칸으로 놓아요."""
    n = len(heads); cw = (w - 10 * (n - 1)) / n
    for i, head in enumerate(heads): f.text(x + i * (cw + 10) + cw / 2, y, head, 14, "plain", True, "middle")
    for r, (name, cells) in enumerate(rows):
        yy = y + 14 + r * (h + 10); f.text(24, yy + h / 2 + 5, name, 15, "plain", True)
        for i, seen in enumerate(cells): f.box(x + i * (cw + 10), yy, cw, h, "보임" if seen else "안 보임", tone="bad" if seen else "good", size=15)

f = Net("13-12", "대표", "편지는 못 읽어도 봉투는 보여요", 0, "https로 검사 결과를 볼 때 길에서 보이는 것은 물어본 이름, 상대 주소, 받은 양이에요. 경로, 쿠키, 내용은 보이지 않아요")
f.panel(24, 66, 326, 178, "길에서 보임", tone="bad"); f.panel(370, 66, 326, 178, "보이지 않음", tone="good")
for i, (a, b) in enumerate((("이름", "api.example.com"), ("주소", "172.28.69.20:443"), ("받은 양", "5,264바이트"))): f.text(44, 124 + i * 40, a, 14, "plain"); f.text(118, 124 + i * 40, b, 15, "bad", True)
for i, (a, b) in enumerate((("경로", "/result/lee.html"), ("쿠키", "session=secret-42"), ("내용", "검사 결과: 다시 검사가…"))): f.text(390, 124 + i * 40, a, 14, "plain"); f.text(454, 124 + i * 40, b, 15, "good", True)
f.done()

f = Net("13-12", "http와_https", "https가 가리는 것은 내용이에요", 0, "http에서는 다 보여요. https에서는 경로, 쿠키, 내용이 가려지고 이름과 주소, 오간 양은 그대로 보여요")
grid(f, 76, [("경로, 쿠키, 내용", (True, False)), ("사이트의 이름", (True, True)), ("주소, 시각, 오간 양", (True, True))], ("http", "https"))
f.done()

f = Net("13-12", "크기로_짐작", "크기만으로도 어느 페이지인지 짐작해요", 0, "같은 사이트의 두 페이지예요. 정상 결과는 3,428바이트, 다시 검사 결과는 5,264바이트라 내용을 몰라도 구별돼요")
f.bars(76, [("정상", 3428, "3,428바이트", "good"), ("다시 검사", 5264, "5,264바이트", "bad")], 5264, x=130, w=440)
f.done()

f = Net("13-12", "양_끝", "암호는 양 끝에서 풀려요", 0, "길에서는 잠겨 있던 주소가 브라우저의 방문 기록과 서버의 기록에는 token까지 그대로 남아요")
f.box(24, 78, 210, 66, "브라우저의 방문 기록", sub="?token=abc123", tone="bad", size=15); f.arrow(238, 111, 300, 111, "", tone="good")
f.box(304, 78, 112, 66, "길", sub="암호문", tone="good", size=15); f.arrow(420, 111, 482, 111, "", tone="good")
f.box(486, 78, 210, 66, "서버의 기록", sub="?token=abc123", tone="bad", size=15)
f.done()

f = Net("13-12", "검사_장비", "회사 기기는 가운데를 믿게 해 두기도 해요", 0, "회사가 기기에 자기 루트를 넣어 두면 검사 장비가 만든 인증서도 통과해요. 장비는 풀어서 보고 다시 잠가 진짜 서버로 보내요")
f.box(24, 80, 150, 62, "회사 기기", sub="회사 루트를 믿음", tone="plain", size=15); f.arrow(178, 111, 272, 111, "잠김", tone="good")
f.box(276, 80, 168, 62, "검사 장비", sub="쿠키까지 모두 봄", tone="bad", size=15); f.arrow(448, 111, 542, 111, "잠김", tone="good"); f.box(546, 80, 150, 62, "진짜 서버", tone="plain", size=15)
f.text(98, 176, "issuer=O=Our Company, CN=Our Company Inspection", 13, "bad", True)
f.done()

f = Net("13-12", "합친_그림", "누가 무엇을 볼 수 있나", 0, "카페 공유기와 통신사는 이름까지, 로드밸런서와 회사 검사 장비와 서버는 내용까지 볼 수 있어요. DoH와 ECH를 쓰면 길에서는 주소만 남아요")
grid(f, 76, [("길 (DoH, ECH 사용)", (True, False, False)), ("길 (공유기, 통신사)", (True, True, False)), ("CDN, 로드밸런서", (True, True, True)), ("회사 검사 장비", (True, True, True)), ("서버", (True, True, True))], ("주소와 양", "사이트의 이름", "경로와 내용"), h=38)
f.done()
