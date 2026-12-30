"""11-11 DNS 장애 분석. 시간과 메시지는 _examples/11-11의 실습망에서 자바와 dig로 본 값이에요."""
from netfig import Net

# 대표
f = Net("11-11", "대표", "같은 실패 같아도 누가 한 말인지가 달라요", 0,
        "NXDOMAIN은 책임자의 확답, SERVFAIL은 리졸버의 포기, 시간 초과는 리졸버에 닿지 못한 것이에요")
f.match(70, [("NXDOMAIN", "status: [[NXDOMAIN]]         0.1초", "그런 이름은\n없어요", "main"),
             ("SERVFAIL", "status: [[SERVFAIL]]         0.2~10초", "리졸버가\n답을 못 얻음", "shared"),
             ("시간 초과", "[[no servers could be reached]]  10초", "리졸버에\n못 닿음", "bad")], heads=("결과", "dig의 출력", "뜻"))
f.done()

# 4.2 자바의 메시지
f = Net("11-11", "자바", "자바의 메시지로 반은 가려져요", 0,
        "이름이 없으면 not known, 주소가 없으면 No address, 나머지는 모두 Temporary failure예요")
f.match(70, [("이름이 없음", "[[Name or service not known]]", "NXDOMAIN", "main"),
             ("주소만 없음", "[[No address associated with hostname]]", "다른 종류만\n있음", "main"),
             ("확인 못 함", "[[Temporary failure in name resolution]]", "SERVFAIL 또는\n시간 초과", "bad")], heads=("상황", "UnknownHostException의 메시지", "DNS의 결과"))
f.done()

# 5.1 dig와 앱의 길
f = Net("11-11", "두길", "dig는 앱이 지나는 곳을 건너뛰어요", 206,
        "앱은 자바의 저장, hosts 파일, 검색 도메인을 거쳐 리졸버로 가고 dig는 바로 리졸버로 가요")
for i, (name, sub, tone) in enumerate((("앱", "", "main"), ("자바의 저장", "30초", "rest"), ("hosts 파일", "", "rest"), ("검색 도메인", "ndots", "rest"))):
    x = 24 + i * 128
    f.box(x, 62, 102, 50, name, sub=sub, tone=tone)
    if i:
        f.arrow(x - 24, 87, x - 3, 87, tone="rest")
f.box(24, 136, 102, 50, "dig", tone="shared")
f.box(560, 62, 116, 124, "리졸버", tone="plan")
f.arrow(512, 87, 557, 87, tone="rest")
f.arrow(128, 161, 557, 161, tone="shared")
f.done()

# 6.1 5초
f = Net("11-11", "5초", "질문 하나를 잃으면 5초를 기다려요", 0,
        "기본값에서는 5초 뒤에 다시 묻고, timeout을 1로 줄이면 1초 뒤에 다시 물어요")
f.spans(66, [("기본값", [(0, 5000, "다시 물을 때까지 5초", "wait"), (5000, 5160, "", "good")]),
             ("timeout:1", [(0, 1000, "1초", "wait"), (1000, 1160, "", "good")])], 5400, ticks=(0, 1000, 5000), unit="ms")
f.done()

# 6.2 걸린 시간
f = Net("11-11", "시간", "걸린 시간이 고장 난 곳을 말해 줘요", 0,
        "포트가 닫혀 있으면 2ms, 위임이 어긋나면 204ms, 첫 서버만 멈추면 5,008ms, 모두 말이 없으면 10,013ms")
f.bars(62, [("위임이 어긋남", 204, "204ms", "main"), ("첫 서버가 멈춤", 5008, "5,008ms (그래도 찾음)", "shared"),
            ("모두 말이 없음", 10013, "10,013ms", "bad")], 10013, w=360)
f.done()
