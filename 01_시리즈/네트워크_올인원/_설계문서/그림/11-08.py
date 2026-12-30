"""11-08 DNS 기반 부하 분산과 장애 조치. 횟수와 시간은 _examples/11-08의 실습망에서 잰 값이에요."""
from netfig import Net

# 대표
f = Net("11-08", "대표", "DNS는 길만 알려 주고, 실제 접속은 보지 못해요", 0,
        "앱은 DNS에서 web1과 web2의 주소를 받고 직접 접속해요. web1이 죽어도 DNS는 모르고 계속 알려 줘요")
f.box(24, 122, 120, 58, "앱", tone="main")
f.box(220, 56, 200, 50, "DNS", sub="web1, web2 주소", tone="shared")
f.arrow(110, 118, 216, 82, tone="shared")
f.box(560, 116, 136, 50, "web1", sub="멈춤", tone="bad")
f.box(560, 184, 136, 50, "web2", tone="good")
f.arrow(148, 142, 556, 142, tone="bad")
f.arrow(148, 164, 556, 208, tone="good")
f.text(300, 216, "직접 접속", 14, "good", True, "middle")
f.done()

# 4.1 돌아가며
f = Net("11-08", "나눔", "자바는 처음 받은 순서를 30초 동안 써요", 0,
        "같은 이름에 100번 접속했을 때 기본 설정의 자바는 web1에만 100번, 저장하지 않는 자바는 46번과 54번으로 나뉘었어요")
f.spans(62, [("기본 설정", [(0, 100, "web1 100번", "bad")]),
             ("저장 안 함", [(0, 46, "web1 46번", "good"), (46, 100, "web2 54번", "main")])], 100, x=130, w=566, h=38, grid=False)
f.done()

# 4.2 다음 주소
f = Net("11-08", "다음", "멈춘 주소를 먼저 받으면 도구마다 달라요", 0,
        "curl은 3초 뒤 다음 주소로 가고, 자바의 Socket은 첫 주소만 시도하고 실패해요")
f.match(70, [("curl", "curl http://half.example.com/", "3초 뒤\nweb2로 감", "good"),
             ("자바 Socket", 'new Socket("half.example.com", 80)', "첫 주소만\n쓰고 실패", "bad")])
f.done()

# 5.1 위치
f = Net("11-08", "위치", "DNS가 보는 것은 사용자가 아니라 리졸버예요", 0,
        "같은 이름을 서울 리졸버로 물으면 web1, 다른 곳에서 물으면 web2가 나와요")
f.box(24, 62, 150, 48, "서울 리졸버", tone="main")
f.box(24, 136, 150, 48, "다른 곳", tone="plan")
f.box(290, 92, 150, 62, "geo 서버", sub="묻는 IP를 봄", tone="shared")
f.box(560, 62, 136, 48, "web1", tone="main")
f.box(560, 136, 136, 48, "web2", tone="plan")
f.arrow(178, 86, 286, 110, tone="main")
f.arrow(178, 160, 286, 136, tone="plan")
f.arrow(444, 110, 556, 86, tone="main")
f.arrow(444, 136, 556, 160, tone="plan")
f.done()

# 6.1 장애 조치
f = Net("11-08", "장애조치", "멈춘 시간은 알아채기, DNS, 앱의 기억을 더한 값이에요", 0,
        "6초에 web1이 멈추고 16초에 DNS가 바뀌었는데, 기억이 5초인 자바는 16초에, 기본 30초인 자바는 30초에 web2로 갔어요")
f.spans(62, [("DNS", [(0, 6, "web1", "rest"), (6, 16, "확인 중", "wait"), (16, 40, "web2", "good")]),
             ("자바 5초", [(0, 6, "web1", "rest"), (6, 16, "실패", "bad"), (16, 40, "web2", "good")]),
             ("자바 기본", [(0, 6, "web1", "rest"), (6, 30, "실패", "bad"), (30, 40, "web2", "good")])], 40, x=120, w=576, ticks=(0, 6, 16, 30, 40), unit="초")
f.done()
