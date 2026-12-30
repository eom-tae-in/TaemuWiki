"""11-01 도메인 이름과 URL. 바이트는 _examples/11-01/Names.java와 dig가 보낸 실제 질문에서 확인한 값이에요."""
from netfig import Net

# 대표
f = Net("11-01", "대표", "주소 한 줄은 조각마다 쓰는 곳이 달라요", 0,
        "https, api.example.com, 443, /bikes/123?lang=ko, #price로 나뉘고, 호스트 이름만 DNS에 물어요")
parts = (("https://", 92, "어떻게 말할지", "plan"), ("api.example.com", 190, "DNS에 물어요", "main"), (":443", 66, "포트", "shared"),
         ("/bikes/123?lang=ko", 214, "서버에 말해요", "good"), ("#price", 90, "안 보내요", "rest"))
x = 24
for value, w, use, tone in parts:
    f.box(x, 62, w, 46, value, tone=tone, size=15)
    f.line(x + w / 2, 110, x + w / 2, 128, tone)
    f.text(x + w / 2, 147, use, 14, tone, True, "middle")
    x += w + 5
f.done()

# 4.1 URI, URL, URN
f = Net("11-01", "포함", "URI 안에 URL과 URN이 있어요", 0,
        "URI라는 큰 상자 안에 위치로 찾는 URL과 이름으로 부르는 URN이 들어 있어요")
f.panel(24, 56, 672, 150, "URI: 무엇인지 가리키는 글자", tone="rest")
f.box(44, 96, 380, 94, "URL: 어디 있는지", sub="https://api.example.com/bikes/123", tone="main")
f.box(440, 96, 236, 94, "URN: 이름만", sub="urn:isbn:9780131103627", tone="plan")
f.done()

# 4.2 이름 나무
f = Net("11-01", "나무", "이름은 오른쪽 끝, 루트에서 갈라져요", 0,
        "루트 아래 com, org, kr이 있고 com 아래 example, example 아래 www와 api가 있어요")
nodes = {"root": (300, 56, 120, "루트 (빈 이름)", "rest"), "org": (90, 128, 110, "org", "rest"), "com": (305, 128, 110, "com", "main"), "kr": (520, 128, 110, "kr", "rest"),
         "ex": (305, 200, 110, "example", "main"), "co": (520, 200, 110, "co", "rest"), "www": (210, 272, 110, "www", "rest"), "api": (400, 272, 110, "api", "main")}
for a, b in (("root", "org"), ("root", "com"), ("root", "kr"), ("com", "ex"), ("kr", "co"), ("ex", "www"), ("ex", "api")):
    xa, ya, wa, *_ = nodes[a]; xb, yb, wb, _, tone = nodes[b]
    f.line(xa + wa / 2, ya + 40, xb + wb / 2, yb, tone, width=2)
for x, y, w, name, tone in nodes.values():
    f.box(x, y, w, 40, name, tone=tone, size=15)
f.done()

# 5.1 바이트
f = Net("11-01", "바이트", "점은 보내지 않고, 글자 수를 앞에 적어요", 0,
        "03 api, 07 example, 03 com, 00의 17바이트예요")
y = f.fields(84, [[("3", 1, "03", "shared"), ("api", 3, "61 70 69", "main"), ("7", 1, "07", "shared"), ("example", 7, "65 78 61 6d 70 6c 65", "main"),
                   ("3", 1, "03", "shared"), ("com", 3, "63 6f 6d", "main"), ("0", 1, "00", "rest")]], bits=17, h=54, ruler=False)
f.text(24, 74, "글자 수", 13, "shared", True)
f.text(692, 74, "루트", 13, "rest", True, "end")
f.done()

# 5.2 누가 누구 것인지
f = Net("11-01", "관리", "가운데 이름 하나를 빌리면 왼쪽은 마음대로 만들어요", 0,
        "com은 등록 기관이, example.com은 빌린 사람이, 그 왼쪽의 api와 pay.api도 빌린 사람이 정해요")
for x, w, name, who, tone in ((24, 330, "pay.api", "돈 안 내고 마음껏", "good"), (362, 170, "example", "해마다 빌려요", "main"), (540, 156, "com", "등록 기관", "plan")):
    f.box(x, 62, w, 46, name, tone=tone, size=16)
    f.text(x + w / 2, 132, who, 14, tone, True, "middle")
f.done()

# 6.2 검색어
f = Net("11-01", "인코딩", "값 속의 &는 %26으로 바꿔야 값으로 남아요", 0,
        "그대로 넣으면 q는 A로 끝나고 B가 새 항목이 되고, 바꾸면 q가 A&B로 읽혀요")
f.match(70, [("그대로 넣기", "?q=A[[&]]B&page=1", "q = A\nB는 새 항목", "bad"),
             ("바꿔서 넣기", "?q=A[[%26]]B&page=1", "q = A&B", "good")], heads=("한 일", "보낸 쿼리", "서버가 읽은 값"))
f.done()

# 13.1 골뱅이
f = Net("11-01", "골뱅이", "@ 앞은 사용자 이름이고, 접속하는 곳은 뒤예요", 0,
        "https://api.example.com@203.0.113.9/login에서 api.example.com은 사용자 이름이고 호스트는 203.0.113.9예요")
x = 24
for value, w, use, tone in (("https://", 100, "", "rest"), ("api.example.com", 210, "사용자 이름", "rest"), ("@", 40, "", "bad"), ("203.0.113.9", 180, "진짜 호스트", "bad"), ("/login", 122, "", "rest")):
    f.box(x, 60, w, 46, value, tone=tone, size=16)
    if use:
        f.text(x + w / 2, 130, use, 14, tone, True, "middle")
    x += w + 5
f.done()
