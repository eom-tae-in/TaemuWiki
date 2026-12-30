"""11-03 DNS 조회 전체 과정. 시간은 _examples/11-02의 실습망(루트 10ms, com과 net 40ms, example.com 120ms, example.net 20ms)에서 리졸버의 패킷을 잡아 쟀어요."""
from netfig import Net

# 대표
f = Net("11-03", "대표", "아는 만큼 건너뛰어요", 0,
        "처음에는 루트, com, example.com에 차례로 물어 180ms, api의 주소만 잊었으면 124ms, 다 기억하면 0ms예요")
f.spans(62, [("처음", [(0, 12, "루트", "plan"), (12, 55, "com", "plan"), (55, 180, "example.com", "good")]),
             ("주소만 잊음", [(0, 124, "example.com", "good")]),
             ("모두 기억", [(0, 1, "", "main")])], 190, x=136, w=560, h=38, ticks=(0, 12, 55, 124, 180))
f.text(150, 178, "바로 답해요", 14, "main", True)
f.done()

# 4.1 묻는 횟수
f = Net("11-03", "횟수", "나는 한 번 묻고, 리졸버는 세 번 물어요", 0,
        "내 컴퓨터는 리졸버와 한 번만 주고받고, 리졸버는 루트, com, example.com과 한 번씩 주고받아요")
f.box(24, 122, 120, 56, "내 컴퓨터", tone="main")
f.box(270, 122, 120, 56, "리졸버", tone="shared")
f.arrow(148, 138, 266, 138, tone="main")
f.arrow(266, 164, 148, 164, tone="main")
f.text(207, 128, "재귀 1번", 14, "main", True, "middle")
for y, name in ((62, "루트"), (128, "com"), (194, "example.com")):
    f.box(556, y, 140, 44, name, tone="plan")
    f.arrow(394, 142, 552, y + 14, tone="shared")
    f.arrow(552, y + 32, 394, 158, tone="plan")
f.text(470, 78, "반복 3번", 14, "shared", True, "middle")
f.done()

# 4.3 필요한 만큼만
f = Net("11-03", "최소", "위쪽 서버에는 필요한 부분만 보여 줘요", 0,
        "루트에는 com만, com 서버에는 example.com만, example.com 서버에만 전체 이름을 물어요")
f.match(70, [("루트에", "NS? [[com.]]", "com 서버", "plan"),
             ("com 서버에", "NS? [[example.com.]]", "example.com 서버", "plan"),
             ("example.com에", "A? [[api.example.com.]]", "198.51.100.20", "good")], heads=("묻는 곳", "실제로 나간 질문", "답"))
f.done()

# 6.2 별명
f = Net("11-03", "별명", "별명을 따라가면 처음부터 한 번 더 찾아요", 0,
        "shop.example.com의 별명을 178ms에 알고, 루트, net, example.net을 다시 물어 256ms에 끝나요")
f.spans(62, [("shop.example.com", [(0, 178, "루트, com, example.com", "good")]),
             ("shop.example.net", [(178, 233, "루트, net", "plan"), (233, 256, "", "shared")])], 264, x=168, w=528, h=38, ticks=(0, 178, 256))
f.text(692, 88, "마지막은 example.net", 14, "shared", True, "end")
f.done()

# 6.3 합치기
f = Net("11-03", "합치기", "동시에 온 같은 질문은 하나로 모아요", 0,
        "컴퓨터에서 온 질문 20개가 리졸버에서 하나로 모여 권한 서버로는 1개만 나가요")
for i in range(20):
    f.box(24 + (i % 5) * 34, 62 + (i // 5) * 32, 28, 26, "", tone="main")
f.text(108, 206, "같은 질문 20개", 14, "main", True, "middle")
f.box(306, 98, 130, 56, "리졸버", tone="shared")
f.box(556, 98, 140, 56, "권한 서버", tone="plan")
f.arrow(200, 126, 302, 126, tone="main")
f.arrow(440, 126, 552, 126, tone="shared")
f.text(496, 116, "1개", 15, "shared", True, "middle")
f.done()

# 13.1 가끔 느린 요청
f = Net("11-03", "가끔", "기억이 끝난 직후의 한 요청만 느려요", 0,
        "TTL이 60초면 60초마다 한 요청이 124ms를 더 기다리고 나머지는 바로 끝나요")
f.line(60, 150, 696, 150, "rest", width=2)
for i in range(16):
    slow = i % 5 == 0
    x = 70 + i * 40
    f.box(x, 68 if slow else 142, 14, 82 if slow else 8, "", tone="bad" if slow else "good")
for i, t in enumerate(("0초", "60초", "120초", "180초")):
    f.text(77 + i * 200, 172, t, 13, "rest", anchor="middle")
f.text(92, 92, "+124ms", 14, "bad", True)
f.done()
