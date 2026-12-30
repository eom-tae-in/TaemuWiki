"""11-02 DNS 계층과 서버의 역할. 답과 시간은 _examples/11-02의 실습망(slow.yaml: 루트 10ms, com 40ms, example.com 120ms)에서 쟀어요."""
from netfig import Net

# 대표
f = Net("11-02", "대표", "리졸버가 대신 물어요. 서버는 자기 구역만 알아요", 0,
        "내 컴퓨터는 리졸버에게만 묻고, 리졸버가 루트, com, example.com 서버에 차례로 물어 198.51.100.20을 얻어요")
f.box(24, 134, 120, 60, "내 컴퓨터", tone="main")
f.box(226, 134, 130, 60, "리졸버", sub="172.28.62.53", tone="shared")
f.arrow(148, 154, 222, 154, tone="main")
f.arrow(222, 178, 148, 178, tone="good")
for y, name, ip, say, tone in ((56, "루트", "172.28.62.10", "com은 저 서버가 알아요", "plan"), (134, "com 서버", "172.28.62.20", "example.com은 저 서버가 알아요", "plan"),
                               (212, "example.com 서버", "172.28.62.31", "api는 198.51.100.20", "good")):
    f.box(446, y, 250, 60, say, sub=f"{name}  {ip}", tone=tone, size=15)
    f.arrow(360, 164, 442, y + 30, tone=tone)
f.done()

# 4.1 물은 곳마다 다른 답
f = Net("11-02", "답", "같은 질문을 해도 아는 만큼만 답해요", 0,
        "루트는 com 서버를, com 서버는 example.com 서버를 알려 주고, example.com 서버만 주소를 답해요")
f.match(70, [("루트에 묻기", "dig @[[172.28.62.10]] api.example.com", "com 서버 주소", "plan"),
             ("com 서버에 묻기", "dig @[[172.28.62.20]] api.example.com", "example.com\n서버 주소", "plan"),
             ("example.com에 묻기", "dig @[[172.28.62.31]] api.example.com", "198.51.100.20", "good")])
f.done()

# 4.2 두 가지 서버
f = Net("11-02", "두종류", "아는 것을 답하는 서버와, 대신 찾아 주는 서버", 0,
        "권한 서버는 자기 구역의 원본을 답하고 남의 이름은 거절하며, 리졸버는 원본이 없고 누구의 이름이든 찾아서 기억해요")
for x, name, tone, jobs in ((24, "권한 서버", "plan", ("자기 구역의 원본이 있어요", "남의 이름은 거절해요", "받는 사람: 리졸버")),
                            (370, "재귀 리졸버", "shared", ("원본이 없어요", "아무 이름이나 찾아 줘요", "받는 사람: 우리 컴퓨터"))):
    f.panel(x, 56, 326, 168, name, tone=tone)
    for i, job in enumerate(jobs):
        f.box(x + 14, 94 + i * 42, 298, 34, job, tone=tone, size=14)
f.done()

# 4.3 스텁
f = Net("11-02", "스텁", "내 컴퓨터에서 집 공유기를 거쳐 리졸버까지", 0,
        "앱이 운영체제의 스텁 리졸버에 묻고, 공유기의 전달자를 거쳐 재귀 리졸버로 가요")
for x, w, name, sub, tone in ((24, 100, "앱", "", "main"), (170, 150, "스텁 리졸버", "운영체제 안", "main"), (366, 140, "전달자", "집 공유기", "rest"), (552, 144, "재귀 리졸버", "통신사, 회사", "shared")):
    f.box(x, 62, w, 58, name, sub=sub, tone=tone)
for a, b in ((126, 166), (322, 362), (508, 548)):
    f.arrow(a, 91, b, 91, tone="main")
f.done()

# 5.2 사본
f = Net("11-02", "사본", "원본은 한 곳에서 고치고, 사본이 받아 가요", 0,
        "ns1의 원본을 ns2가 통째로 받아 가고, 리졸버는 둘 중 아무 곳에나 물어요")
f.box(24, 62, 130, 52, "구역 파일", sub="사람이 고침", tone="plan")
f.box(214, 62, 190, 52, "ns1 (주 서버)", sub="172.28.62.31", tone="plan")
f.box(214, 158, 190, 52, "ns2 (보조 서버)", sub="172.28.62.32", tone="plan")
f.box(546, 110, 150, 52, "리졸버", tone="shared")
f.arrow(156, 88, 210, 88, tone="plan")
f.arrow(309, 116, 309, 154, tone="plan")
f.text(320, 140, "통째로 복사", 14, "plan", True)
f.arrow(542, 126, 408, 92, tone="shared")
f.arrow(542, 146, 408, 182, tone="shared")
f.done()

# 13.1 한 대가 멈추면
f = Net("11-02", "멈춤", "한 대가 멈추면 느려지고, 다 멈추면 10초 뒤 실패해요", 0,
        "둘 다 정상이면 180ms, 한 대가 멈추면 180ms이거나 976ms, 둘 다 멈추면 10,004ms 뒤에 실패해요")
f.bars(62, [("둘 다 정상", 180, "180ms", "good"), ("한 대 멈춤", 976, "180ms 또는 976ms", "shared"), ("둘 다 멈춤", 10004, "10,004ms, 실패", "bad")], 10004, x=140, w=420)
f.done()
