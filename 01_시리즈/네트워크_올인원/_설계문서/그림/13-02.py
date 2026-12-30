"""13-02 암호 기술 기초. 값은 _examples/13-02의 Crypto.java와 sign.sh 결과예요(키와 논스를 고정해서 누가 돌려도 같아요. 서명만 할 때마다 달라요)."""
from netfig import Net

f = Net("13-02", "대표", "price=2000을 세 가지로 바꾸면", 0,
        "인코딩은 누구나 되돌리고, 해시는 아무도 못 되돌리고, 암호화는 열쇠가 있는 사람만 되돌려요")
f.match(72, [("인코딩\nBase64", "cHJpY2U9MjAwMA==", "누구나 되돌림", "bad"), ("해시\nSHA-256", "2531e50b803f7404…", "아무도 못 되돌림", "plan"),
             ("암호화\nAES-GCM", "868fdfd1268ec7b1b074…", "열쇠가 있어야\n되돌림", "good")], ("한 일", "나온 값", "되돌리기"), (130, 330, 150))
f.done()

f = Net("13-02", "해시", "숫자 하나만 바꿔도 전부 달라져요", 0, "2000과 2001의 SHA-256은 256비트 가운데 123비트가 달라요. 길이는 늘 32바이트예요")
f.match(72, [("price=2000", "2531e50b 803f7404 ad5c4e99 …", "32바이트", "main"), ("price=2001", "cb923e07 6b2a77d6 fde1ac07 …", "32바이트", "shared")], ("글", "SHA-256", ""), (130, 370, 110))
f.done()

f = Net("13-02", "대칭키", "글자마다 비밀 숫자를 겹쳐요", 0, "price의 다섯 글자 70 72 69 63 65에 키에서 만든 f6 fd b6 b2 43을 XOR하면 암호문 86 8f df d1 26이 나와요. 한 번 더 겹치면 원래 글자예요")
rows = (("평문", ("p 70", "r 72", "i 69", "c 63", "e 65"), "main"), ("열쇠에서 만든 숫자", ("f6", "fd", "b6", "b2", "43"), "shared"), ("암호문", ("86", "8f", "df", "d1", "26"), "good"))
for i, (name, cells, tone) in enumerate(rows):
    y = 66 + i * 56 + (10 if i == 2 else 0)
    f.text(24, y + 27, name, 15, tone, True)
    for k, c in enumerate(cells): f.box(200 + k * 88, y, 80, 42, c, tone=tone, size=16)
f.text(660, 66 + 56 + 27, "XOR", 15, "rest", True, "middle"); f.line(200, 172, 632, 172, "rest", width=2)
f.done()

f = Net("13-02", "MAC", "고친 사람이 다시 계산할 수 있나", 0,
        "글을 price=9000으로 고친 사람은 해시는 다시 계산해 붙일 수 있지만, HMAC은 열쇠가 없어서 맞는 값을 못 만들어요")
f.match(72, [("해시만", "SHA-256(글)", "다시 계산해서\n붙이면 그만", "bad"), ("MAC", "HMAC-SHA256([[열쇠]], 글)", "열쇠를 몰라\n못 만듦", "good")], ("붙인 것", "만드는 방법", "고친 사람은"), (110, 330, 170))
f.done()

f = Net("13-02", "두_방향", "열쇠 한 쌍을 두 가지로 써요", 0,
        "감추기는 공개 키로 잠그고 개인 키로 열어서 누구나 보내고 나만 읽어요. 서명은 개인 키로 만들고 공개 키로 확인해서 나만 쓰고 누구나 확인해요")
for i, (name, a, b, why, tone) in enumerate((("감추기", "공개 키로 잠금", "개인 키로 엶", "나만 읽음", "main"), ("서명", "개인 키로 서명", "공개 키로 확인", "나만 만듦", "plan"))):
    y = 66 + i * 70
    f.text(24, y + 32, name, 16, tone, True)
    f.box(110, y, 180, 52, a, tone="shared" if "개인" in a else "plain", size=15); f.arrow(292, y + 26, 338, y + 26, "", tone="rest")
    f.box(340, y, 180, 52, b, tone="shared" if "개인" in b else "plain", size=15); f.text(608, y + 32, why, 15, tone, True, "middle")
f.done()

f = Net("13-02", "섞어_쓰기", "1MB를 푸는 데 걸리는 시간", 0, "RSA로 214바이트씩 나눠 풀면 2.3초, AES로는 0.09밀리초예요")
f.bars(66, [("RSA-2048로 전부", 2300, "2.3초", "bad"), ("AES-128로 전부", 3, "0.0001초", "good")], 2300, x=150, w=440)
f.done()

f = Net("13-02", "서명_안", "서명은 글이 아니라 해시에 해요", 0, "글을 32바이트 해시로 줄이고 개인 키로 서명해 70바이트쯤을 만들어요. 받는 쪽은 글을 다시 해시해 공개 키로 견줘요")
for y, name, cells in ((66, "보내는 쪽", (("price=2000", "글", "main"), ("2531e50b…", "해시 32바이트", "rest"), ("서명", "70바이트쯤", "plan"))), (150, "받는 쪽", (("price=2000", "받은 글", "main"), ("2531e50b…", "다시 해시", "rest"), ("맞음, 틀림", "공개 키로 확인", "good")))):
    f.text(24, y + 34, name, 15, "plain", True)
    for k, (t, s, c) in enumerate(cells):
        x = 126 + k * 198; f.box(x, y, 160, 56, t, sub=s, tone=c, size=15)
        if k < 2: f.arrow(x + 162, y + 28, x + 196, y + 28, "", tone="rest")
f.done()

f = Net("13-02", "논스", "같은 논스를 두 번 쓰면 열쇠 없이도 읽혀요", 0,
        "같은 열쇠와 같은 논스로 만든 두 암호문을 겹치고 아는 글 price=2000을 겹치면 모르던 글 price=9500이 나와요")
for i, (a, sub, tone) in enumerate((("암호문 하나", "엿봄", "rest"), ("암호문 둘", "엿봄", "rest"), ("price=2000", "이미 아는 글", "main"))):
    f.box(24 + i * 158, 70, 134, 58, a, sub=sub, tone=tone, size=15)
    if i < 2: f.text(170 + i * 158, 105, "+", 20, "rest", True, "middle")
f.arrow(476, 99, 536, 99, "겹침", tone="bad"); f.box(538, 70, 158, 58, "price=9500", sub="몰라야 할 글", tone="bad", size=15)
f.done()

f = Net("13-02", "TLS에서", "TLS는 이 도구를 이렇게 나눠 써요", 0, "처음에 서명으로 상대를 확인하고 비대칭키로 열쇠를 정한 뒤, 데이터는 대칭키와 태그로 지켜요")
f.text(180, 80, "처음 한 번, 느린 도구", 14, "shared", True, "middle"); f.text(540, 80, "데이터마다, 빠른 도구", 14, "good", True, "middle")
f.box(24, 94, 312, 50, "서명", sub="상대가 진짜인가", tone="shared", size=16); f.box(24, 152, 312, 50, "비대칭키", sub="둘만의 열쇠 정하기", tone="shared", size=16)
f.arrow(338, 148, 382, 148, "열쇠", tone="rest"); f.box(384, 94, 312, 50, "대칭키", sub="내용 감추기", tone="good", size=16); f.box(384, 152, 312, 50, "태그", sub="고쳤는지 확인", tone="good", size=16)
f.done()
