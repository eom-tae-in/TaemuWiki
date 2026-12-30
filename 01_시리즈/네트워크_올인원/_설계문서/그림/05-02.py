"""05-02 IPv4 주소와 이진수. 값은 IpBits.java의 출력이에요."""
from netfig import Net

def bits(f, y, text, tones, h=38):                      # 32자리를 여덟 칸씩 네 묶음으로
    w = 160
    for i, part in enumerate(text.split(".")):
        for j, b in enumerate(part):
            t = tones(i * 8 + j, b)
            f.box(24 + i * (w + 10.6) + j * 20, y, 19, h, b, tone=t, size=15)

f = Net("05-02", "대표", "192.168.0.10은 32자리 숫자예요", 0, "192, 168, 0, 10을 각각 여덟 자리 이진수로 적으면 32자리예요")
for i, v in enumerate(("192", "168", "0", "10")): f.text(24 + i * 170.6 + 80, 84, v, 20, "main", True, "middle")
bits(f, 98, "11000000.10101000.00000000.00001010", lambda k, b: "main" if b == "1" else "plain")
f.done()

f = Net("05-02", "자릿값", "10 = 8 + 2", 0, "자릿값은 128, 64, 32, 16, 8, 4, 2, 1이고 10은 8과 2의 자리가 1이에요")
for i, (v, b) in enumerate(zip((128, 64, 32, 16, 8, 4, 2, 1), "00001010")):
    f.text(24 + i * 84 + 40, 86, str(v), 17, "shared" if b == "1" else "rest", b == "1", "middle"); f.box(24 + i * 84, 98, 80, 46, b, tone="shared" if b == "1" else "plain", size=19)
f.done()

f = Net("05-02", "경계", "앞 24자리가 네트워크일 때", 0, "앞 24비트는 네트워크 부분, 뒤 8비트는 호스트 부분이에요")
bits(f, 76, "11000000.10101000.00000000.00001010", lambda k, b: "main" if k < 24 else "shared")
f.box(24, 126, 501, 42, "네트워크 192.168.0", tone="main", size=16); f.box(536, 126, 159, 42, "호스트 10", tone="shared", size=16)
f.done()

f = Net("05-02", "전체", "같은 값, 다른 표기", 0, "십진수, 이진수, 16진수로 적은 같은 주소와 하나의 정수예요")
for y, n, vals, t in ((76, "십진수", ("192", "168", "0", "10"), "main"), (124, "이진수", ("11000000", "10101000", "00000000", "00001010"), "plain"), (172, "16진수", ("c0", "a8", "00", "0a"), "plan")):
    f.text(24, y + 27, n, 15, "plain", True)
    for i, v in enumerate(vals): f.box(110 + i * 147, y, 142, 42, v, tone=t, size=16)
f.text(24, 247, "정수", 15, "plain", True); f.box(110, 220, 583, 42, "3,232,235,530", tone="good", size=17)
f.done()

f = Net("05-02", "계산", "마스크의 1만 남겨요", 0, "주소 192.168.0.10과 마스크 255.255.255.0을 AND하면 네트워크 주소 192.168.0.0이에요")
f.text(24, 76, "주소", 14, "main", True); bits(f, 82, "11000000.10101000.00000000.00001010", lambda k, b: "main", 34)
f.text(24, 136, "마스크", 14, "rest", True); bits(f, 142, "11111111.11111111.11111111.00000000", lambda k, b: "rest" if b == "1" else "plain", 34)
f.text(24, 196, "AND = 192.168.0.0", 14, "good", True); bits(f, 202, "11000000.10101000.00000000.00000000", lambda k, b: "good" if k < 24 else "plain", 34)
f.done()
