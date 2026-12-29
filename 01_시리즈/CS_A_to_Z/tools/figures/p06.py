"""06번 네트워크의 그림. 실행 결과는 labs/06의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq

# ---- 대표 그림 01 ----
f = Fig("휴대폰에서는 셋 다 똑같이 '응답 없음'이에요", 290, "요청이 가다가 사라진 경우, 서버가 아직 처리 중인 경우, 저장까지 했는데 응답만 사라진 경우 모두 휴대폰에는 응답 없음으로 보이는 비교")
f.text(100, 72, "휴대폰", 14, "rest", anchor="middle"); f.text(470, 72, "서버", 14, "rest", anchor="middle")
for i, (t, tone) in enumerate((("못 받음", "rest"), ("처리 중", "shared"), ("승인 저장함", "good"))):
    y = 84 + i * 62; f.box(24, y, 152, 46, "응답 없음", tone="bad"); f.box(394, y, 152, 46, t, tone=tone)
    if i == 0: f.arrow(176, y + 23, 290, y + 23, dashed=True); f.cross(302, y + 23); f.text(570, y + 28, "요청이 사라짐", 14, "plain")
    elif i == 1: f.arrow(176, y + 23, 394, y + 23); f.text(570, y + 28, "아직 안 끝남", 14, "plain")
    else: f.arrow(176, y + 14, 394, y + 14); f.arrow(394, y + 34, 290, y + 34, tone="good", dashed=True); f.cross(278, y + 34); f.text(570, y + 28, "응답이 사라짐", 14, "plain")
f.end(254); f.put("06_똑같은_응답_없음")

f = Fig("네트워크 너머에는 세 번째 경우가 있어요", 230, "컴퓨터 안의 함수 호출은 값이나 예외로 끝나고, 다른 컴퓨터에 보낸 부탁은 답, 오류, 아무 소식 없음의 셋으로 끝나는 비교")
for x, t, rows in ((24, "함수 호출", (("값", "good"), ("예외", "bad"))), (372, "다른 컴퓨터에 부탁", (("답", "good"), ("오류", "bad"), ("아무 소식 없음", "shared")))):
    f.panel(x, 60, 324, 136, t, "main")
    for i, (r, tone) in enumerate(rows): f.box(x + 16 + i * (90 if len(rows) == 3 else 148), 108, (142, 142) [i] if len(rows) == 2 else (82, 82, 112)[i], 48, r, tone=tone, size=15)
f.end(196); f.put("06_세_번째_경우")

# ---- 03 ----
f = Fig("층마다 봉투를 하나씩 씌워요", 320, "이더넷 봉투 안에 IP 봉투, 그 안에 TCP 봉투, 그 안에 TLS 봉투, 그 안에 HTTP 요청이 든 모습")
for i, (t, s, tone) in enumerate((("이더넷", "바로 옆 장치의 번호", "rest"), ("IP", "어느 컴퓨터로", "main"), ("TCP", "어느 프로그램으로, 빠짐없이", "good"), ("TLS", "엿보지 못하게", "plan"))):
    f.box(24 + i * 34, 60 + i * 34, 672 - i * 68, 224 - i * 34 - i * 14, "", tone=tone); f.text(40 + i * 34, 82 + i * 34, t, 15, tone, True); f.text(110 + i * 34, 82 + i * 34, s, 14, tone)
f.box(180, 196, 360, 32, 'HTTP: B17을 빌려주세요', tone="shared", size=15)
f.end(284); f.put("06_봉투_안의_봉투")

f = Fig("공유기를 지나면 바깥 봉투만 갈아 끼워요", 250, "휴대폰에서 공유기, 서버로 가는 동안 이더넷 봉투의 도착지는 공유기에서 서버 쪽 장치로 바뀌고, IP 봉투의 도착지는 서버로 그대로인 그림")
for x, t in ((24, "휴대폰"), (310, "공유기"), (596, "서버")): f.box(x, 62, 100, 44, t, tone="main")
f.arrow(124, 84, 310, 84); f.arrow(410, 84, 596, 84)
for x, m in ((132, "공유기로"), (418, "다음 장치로")):
    f.box(x, 126, 170, 86, "", tone="shared"); f.text(x + 12, 148, m, 14, "shared", True); f.box(x + 14, 160, 142, 38, "서버로", tone="good", size=15)
f.text(24, 150, "이더넷", 14, "shared", True); f.text(24, 184, "IP", 14, "good", True)
f.end(212); f.put("06_갈아_끼우는_봉투")

seq("06_옆_장치에게_묻기", "옆 장치의 번호는 물어봐서 알아요", "앱 컴퓨터가 같은 네트워크 전체에 172.28.106.10을 쓰는 장치를 묻고, 그 장치가 자기 MAC을 답하는 순서", ("앱 컴퓨터", "나머지 장치", "172.28.106.10"),
    (("앱 컴퓨터", "나머지 장치", "그 주소 쓰는 분?"), ("앱 컴퓨터", "172.28.106.10", "그 주소 쓰는 분?"), ("172.28.106.10", "앱 컴퓨터", "저요. 8a:78:bd:08:0a:48", "good", "답"), ("앱 컴퓨터", "앱 컴퓨터", "표에 적어 둠", "good")), "")

f = Fig("빗금 뒤 숫자가 클수록 좁은 묶음이에요", 250, "10.0.2.0/24는 0부터 255까지 256개, 10.0.2.64/26은 64부터 127까지 64개이고 10.0.2.130은 24에만 드는 막대")
S = 2.2; f.text(24, 92, "/24", 16, "main", True, code=True); f.bar(80, 72, 256 * S, 32, "main"); f.text(80 + 32 * S, 93, "256개", 15, "main", True, "middle")
f.text(24, 146, "/26", 16, "good", True, code=True); f.bar(80 + 64 * S, 126, 64 * S, 32, "good"); f.text(80 + 96 * S, 147, "64개", 15, "good", True, "middle")
f.line(80 + 130 * S, 66, 80 + 130 * S, 178, "bad", True); f.text(80 + 130 * S, 196, "10.0.2.130", 15, "bad", True, "middle")
for v in (0, 64, 128, 255): f.text(80 + v * S, 220, str(v), 13, "rest", anchor="middle")
f.end(222); f.put("06_넓은_묶음과_좁은_묶음")

f = Fig("맞는 길이 여럿이면 가장 좁은 길로 가요 (실측)", 260, "10.0.9.7이 기본 경로, 10.0.0.0/16, 10.0.9.0/24에 모두 맞아 가장 좁은 24로 가는 그림")
f.box(24, 122, 130, 46, "10.0.9.7", tone="main", code=True)
for i, (c, t, tone) in enumerate((("10.0.9.0/24", "사내망", "good"), ("10.0.0.0/16", "같은 가상 네트워크", "rest"), ("0.0.0.0/0", "인터넷", "rest"))):
    y = 66 + i * 56; f.arrow(154, 145, 290, y + 22, tone=tone, dashed=i > 0); f.box(290, y, 150, 44, c, tone=tone, code=True, size=15); f.text(460, y + 28, t, 15, tone, i == 0)
f.end(222); f.put("06_가장_좁은_길")

f = Fig("포트 하나로 손님 여럿을 받아요", 290, "출발 주소가 다른 세 연결이 서버의 8080 포트로 와서 커널이 맺은 연결 줄에 서고, 프로그램이 accept로 하나씩 꺼내는 그림")
for i, t in enumerate(("…106.20 : 53112", "…106.20 : 53113", "…106.21 : 40007")): f.box(24, 72 + i * 58, 170, 42, t, tone="main", code=True, size=14); f.arrow(194, 93 + i * 58, 262, 151 + (i - 1) * 14)
f.panel(262, 62, 260, 172, "서버의 커널", "shared"); f.box(280, 128, 74, 46, "8080", tone="shared", code=True)
for i in range(3): f.box(372 + i * 46, 132, 40, 38, "", tone="good" if i == 2 else "main")
f.text(441, 122, "맺은 연결의 줄", 13, "rest", anchor="middle"); f.arrow(506, 151, 602, 151, "", tone="good"); f.text(562, 138, "accept", 14, "good", anchor="middle", code=True); f.box(602, 128, 94, 46, "프로그램", tone="good")
f.end(234); f.put("06_포트_하나로_여럿")

# ---- 04 ----
f = Fig("부탁을 말하기 전에 세 가지를 확인해요", 250, "DNS로 어디인지, TCP로 듣고 있는지, TLS로 진짜 그 서버인지 확인한 뒤 HTTP로 B17을 빌려 달라고 하는 네 단계")
for i, (t, s, tone) in enumerate((("DNS", "어디 있나요?", "rest"), ("TCP", "듣고 있나요?", "main"), ("TLS", "진짜 그 서버인가요?", "plan"), ("HTTP", "B17을 빌려주세요", "good"))):
    y = 62 + i * 44; f.box(24 + i * 60, y, 90, 36, t, tone=tone); f.text(130 + i * 60, y + 24, s, 16, tone, True)
    if i: f.arrow(24 + i * 60 - 30, y - 8, 24 + i * 60 - 30, y + 18, tone="rest"); f.line(24 + i * 60 - 30, y + 18, 24 + i * 60, y + 18, "rest")
f.end(230); f.put("06_부탁하기_전에")

f = Fig("공유기가 번호를 바꿔 적고 표에 적어 둬요", 270, "사설 주소를 쓰는 휴대폰 두 대의 연결을 공유기가 공인 주소 203.0.113.7의 40001번, 40002번으로 바꿔 서버로 보내는 그림")
f.panel(270, 56, 210, 176, "", "shared"); f.text(375, 250, "공유기의 표", 14, "shared", True, "middle")
for i, (t, a, p) in enumerate((("휴대폰 1", "192.168.0.10:51000", "203.0.113.7:40001"), ("휴대폰 2", "192.168.0.11:51000", "203.0.113.7:40002"))):
    y = 78 + i * 74; f.box(24, y, 174, 54, t, sub=a, tone="main"); f.arrow(198, y + 27, 270, y + 27); f.box(286, y + 7, 178, 40, p, tone="good", code=True, size=14); f.arrow(464, y + 27, 560, 138, tone="good")
f.box(560, 110, 136, 56, "서버", sub="443", tone="main")
f.end(254); f.put("06_바꿔_적는_공유기")

seq("06_위에서부터_묻기", "모르면 맨 위에서부터 물어 내려가요", "휴대폰의 질문을 대신 물어 주는 서버가 루트, com, example.com에 차례로 묻고 주소와 유효 시간을 받아 오는 순서", ("휴대폰", "대신 물어 주는 서버", "이름을 맡은 서버들"),
    (("휴대폰", "대신 물어 주는 서버", "api.example.com은?"), ("대신 물어 주는 서버", "이름을 맡은 서버들", "루트: com은 누가?"), ("대신 물어 주는 서버", "이름을 맡은 서버들", "com: example은 누가?"), ("대신 물어 주는 서버", "이름을 맡은 서버들", "example: api는?"), ("이름을 맡은 서버들", "대신 물어 주는 서버", "203.0.113.10, 300초", "good", "답"), ("대신 물어 주는 서버", "휴대폰", "203.0.113.10", "good", "답")), "", step=36)

seq("06_확인과_응답은_다른_줄", "'받았어요'와 '처리했어요'는 다른 줄이에요 (실측)", "앱과 서버가 세 번 주고받아 연결하고, 요청 213바이트에 서버 커널이 먼저 확인을 보낸 뒤 프로그램이 응답 164바이트를 보내는 순서", ("앱", "서버의 커널", "서버의 프로그램"),
    (("앱", "서버의 커널", "연결해요"), ("서버의 커널", "앱", "좋아요", "main", "답"), ("앱", "서버의 커널", "확인했어요"), ("앱", "서버의 커널", "요청 213바이트", "shared"), ("서버의 커널", "앱", "213까지 받음", "bad", "답"), ("서버의 커널", "서버의 프로그램", "읽음", "shared"), ("서버의 프로그램", "앱", "응답 164바이트", "good", "답")), "", step=36)

f = Fig("QUIC은 연결과 잠그기를 한 번에 끝내요", 230, "TCP와 TLS는 왕복 두 번 뒤에 요청을 보내고, QUIC은 왕복 한 번 뒤에 요청을 보내는 막대")
for i, (n, parts) in enumerate((("TCP + TLS 1.3", (("TCP 연결", "main"), ("TLS", "plan"), ("요청과 응답", "good"))), ("QUIC", (("연결 + 잠그기", "plan"), ("요청과 응답", "good"))))):
    y = 70 + i * 58; f.text(24, y + 25, n, 15, "plain", True)
    for k, (t, tone) in enumerate(parts): f.box(160 + k * 176, y, 170, 40, t, tone=tone, size=15)
for k in range(4): f.line(157 + k * 176, 62, 157 + k * 176, 180, "rest", True, 1)
for k in range(3): f.text(245 + k * 176, 194, "왕복 한 번", 13, "rest", anchor="middle")
f.end(196); f.put("06_왕복을_합친_QUIC")

f = Fig("TLS가 지키는 곳은 통로뿐이에요", 230, "휴대폰의 비밀번호가 통로에서는 읽을 수 없는 암호문으로 지나가고, 서버에 도착하면 다시 그대로 보이는 그림")
f.box(24, 84, 140, 56, "휴대폰", sub="비밀번호", tone="main"); f.box(556, 84, 140, 56, "서버", sub="비밀번호", tone="main")
f.box(176, 90, 368, 44, "x9 4f c1 …", tone="good", code=True); f.text(360, 78, "통로: 암호문", 14, "good", True, "middle")
f.line(360, 196, 360, 146, "bad", True); f.text(360, 214, "중간에서 엿봐도 못 읽음", 14, "bad", True, "middle"); f.text(626, 168, "로그에 적으면 보임", 14, "bad", True, "middle")
f.end(218); f.put("06_통로만_지키는_TLS")

f = Fig("두 번 보내도 괜찮은 부탁과 아닌 부탁", 250, "DELETE는 두 번 보내도 지워진 상태 하나, 키 없는 POST는 승인이 둘, 같은 키의 POST는 승인이 하나인 비교")
for i, (t, r, tone) in enumerate((("DELETE 두 번", "지워진 상태 그대로", "good"), ("POST 두 번", "승인 두 건", "bad"), ("POST 두 번 + 같은 멱등 키", "승인 한 건", "good"))):
    y = 62 + i * 52; f.box(24, y, 290, 42, t, tone="plain", size=15); f.arrow(314, y + 21, 400, y + 21, tone=tone); f.box(400, y, 296, 42, r, tone=tone)
f.end(208); f.put("06_두_번_보내도_되나")

# ---- 05 ----
f = Fig("서버가 0초 만에 끝내도 120ms가 걸려요 (왕복 30ms일 때)", 240, "새 연결은 이름 찾기, TCP, TLS, 요청과 응답에 30ms씩 120ms, 이어진 연결은 30ms만 걸리는 막대")
f.text(24, 98, "처음", 15, "plain", True); f.text(24, 156, "이어서", 15, "plain", True)
for k, (t, tone) in enumerate((("이름 찾기", "rest"), ("TCP", "main"), ("TLS", "plan"), ("요청, 응답", "good"))): f.box(90 + k * 126, 72, 122, 42, t, tone=tone, size=15)
f.box(90, 130, 122, 42, "요청, 응답", tone="good", size=15); f.text(604, 99, "120ms", 17, "bad", True); f.text(226, 157, "30ms", 17, "good", True)
for k in range(5): f.line(90 + k * 126, 186, 90 + k * 126, 192, "rest", width=1.2); f.text(90 + k * 126, 210, f"{k * 30}ms", 13, "rest", anchor="middle")
f.line(90, 192, 594, 192, "rest", width=1.2)
f.end(212); f.put("06_왕복_네_번과_한_번")

f = Fig("요청을 보내기 전에 끊겼다면 다시 보내도 돼요", 230, "이름 찾기, TCP, TLS에서 실패하면 서버 프로그램은 요청을 본 적이 없고, 요청을 보낸 뒤에 실패하면 처리했는지 모르는 구분")
for k, (t, tone) in enumerate((("이름 찾기", "good"), ("TCP", "good"), ("TLS", "good"), ("요청, 응답", "bad"))): f.box(24 + k * 170, 66, 162, 46, t, tone=tone)
f.line(24, 128, 526, 128, "good"); f.line(534, 128, 696, 128, "bad"); f.text(275, 156, "서버 프로그램이 본 적 없음", 15, "good", True, "middle"); f.text(275, 180, "다시 보내도 됨", 15, "good", anchor="middle"); f.text(615, 156, "했는지 모름", 15, "bad", True, "middle"); f.text(615, 180, "멱등 키로 다시", 15, "bad", anchor="middle")
f.end(186); f.put("06_다시_보내도_되는_곳")

f = Fig("이어서 보내면 58.8ms가 1.9ms로 줄어요 (실측)", 240, "새 연결은 이름 찾기, 연결, TLS까지 13.6ms, 첫 바이트까지 58.8ms이고, 이어진 연결은 첫 바이트까지 1.9ms인 막대")
Z = 8.6; f.text(24, 92, "처음", 15, "plain", True); f.text(24, 142, "이어서", 15, "plain", True)
f.bar(90, 72, 13.6 * Z, 32, "plan"); f.bar(90 + 13.6 * Z, 72, 45.2 * Z, 32, "bad"); f.text(90 + 6.8 * Z, 93, "TLS까지 13.6", 14, "plan", True, "middle"); f.text(90 + 36 * Z, 93, "첫 바이트까지 45.2", 14, "bad", True, "middle"); f.text(100 + 58.8 * Z, 93, "58.8ms", 15, "plain", True)
f.bar(90, 122, 1.9 * Z, 32, "good"); f.text(116, 143, "1.9ms", 15, "good", True)
f.end(156); f.put("06_처음과_이어서")

f = Fig("세 걱정은 지키는 대상이 달라요", 250, "사라진 조각은 재전송, 막힌 길은 혼잡 제어, 받는 쪽의 꽉 찬 편지함은 흐름 제어가 맡는 그림")
f.box(24, 96, 120, 60, "보내는 쪽", tone="main"); f.box(576, 96, 120, 60, "받는 쪽", tone="main")
f.box(156, 104, 408, 44, "", tone="rest")
for i, x in enumerate((176, 246, 316, 386, 456)): f.box(x, 112, 54, 28, "" if i != 2 else "", tone="main" if i != 2 else "bad", dashed=i == 2)
f.cross(343, 126, 7); f.text(343, 90, "사라짐", 14, "bad", True, "middle");
for x, t, s, tone in ((260, "재전송", "사라지면", "bad"), (430, "혼잡 제어", "길이 막히면", "shared"), (632, "흐름 제어", "받는 쪽이 넘치면", "good")): f.text(x, 186, t, 16, tone, True, "middle"); f.text(x, 208, s, 14, tone, anchor="middle")
f.end(212); f.put("06_세_가지_걱정")

f = Fig("TCP가 다시 보내면 한 번, 앱이 다시 보내면 두 번 봐요", 240, "TCP의 재전송은 서버 커널이 중복을 버려 프로그램이 한 번 보고, 앱의 재시도는 새 요청이라 프로그램이 두 번 보는 비교")
for i, (t, s, tone, n) in enumerate((("TCP의 재전송", "같은 번호는 커널이 버림", "good", 1), ("앱의 재시도", "커널에는 새 요청", "bad", 2))):
    y = 66 + i * 72; f.box(24, y, 160, 52, t, tone="main"); f.arrow(184, y + 26, 250, y + 26); f.box(250, y, 220, 52, s, tone="rest", size=15); f.arrow(470, y + 26, 536, y + 26, tone=tone)
    for k in range(n): f.box(536 + k * 84, y + 6, 76, 40, "요청", tone=tone, size=15)
f.text(612, 220, "서버 프로그램이 본 것", 13, "rest", anchor="middle")
f.end(222); f.put("06_프로그램이_보는_횟수")

seq("06_네_가지_사실", "앞의 사실은 다음 사실을 보장하지 않아요", "요청이 서버 커널에 도착해 TCP 확인을 받고, 프로그램이 읽어 DB에 커밋했지만, HTTP 응답이 사라져 화면은 응답 없음인 순서", ("U1의 화면", "서버 커널", "서버 프로그램", "DB"),
    (("U1의 화면", "서버 커널", "요청 바이트"), ("서버 커널", "U1의 화면", "TCP 확인", "shared", "답"), ("서버 커널", "서버 프로그램", "읽음"), ("서버 프로그램", "DB", "커밋", "good"), ("서버 프로그램", "U1의 화면", "HTTP 응답", "bad", "사라짐"), ("U1의 화면", "U1의 화면", "응답 없음", "bad")), "")

pairs("06_아무도_안_읽은_요청", "아무도 안 읽었는데 연결도 전송도 성공해요 (실측)", "accept를 부르지 않은 서버에 connect와 write가 성공하고 답은 오지 않으며, 한참 뒤 accept하면 포기한 요청이 읽히는 결과",
      [("", "연결하기", "client.[[connect]](server.getLocal…, 1000);", "성공", "shared"), ("", "보내기", "….[[write]](\"승인해 주세요\".getBytes(…));", "성공\n커널이 확인함", "shared"), ("", "답 기다리기", "client.[[setSoTimeout(500)]];", "Read timed out", "bad"), ("", "한참 뒤 읽기", "try (Socket accepted = server.[[accept()]]) {", "승인해 주세요\n나중에 처리됨", "bad")],
      "", ("한 일", "실제 코드", "결과"), (100, 414, 132))

# ---- 06 ----
f = Fig("어디에서 끊겼는지가 오류 이름에 드러나요", 280, "앱과 로드밸런서와 서버 사이에서 답이 없으면 연결 시간 초과, 포트가 닫혔으면 connection refused, 서버가 말을 끊으면 502, 답이 늦으면 504인 그림")
for x, t in ((24, "앱"), (290, "로드밸런서"), (566, "서버")): f.box(x, 62, 130, 50, t, tone="main")
f.arrow(154, 87, 290, 87); f.arrow(420, 87, 566, 87)
for x, rows in ((24, (("아예 답이 없음", "연결 시간 초과"), ("포트가 닫힘", "Connection refused"))), (372, (("서버가 말을 끊음", "502"), ("서버의 답이 늦음", "504, 처리했을 수도")))):
    for i, (a, b) in enumerate(rows): y = 136 + i * 54; f.box(x, y, 324, 44, a, sub=b, tone="bad" if i else "shared")
f.end(234); f.put("06_오류_이름이_알려_주는_곳")

f = Fig("하나가 사라지면 누가 기다리나요?", 250, "HTTP/2에서는 A의 조각이 사라지면 B와 C도 기다리고, HTTP/3에서는 A만 기다리는 비교")
for x, t, hold in ((24, "HTTP/2 (TCP 위)", "ABC"), (372, "HTTP/3 (QUIC 위)", "A")):
    f.panel(x, 60, 324, 156, t, "main")
    for i, n in enumerate("ABC"):
        y = 94 + i * 38; f.text(x + 18, y + 20, n, 16, "plain", True)
        for k in range(3): f.box(x + 44 + k * 52, y, 46, 28, "", tone="bad" if n == "A" and k == 1 else "main", dashed=n == "A" and k == 1)
        if n == "A": f.cross(x + 44 + 52 + 23, y + 14, 6)
        f.text(x + 214, y + 20, "기다림" if n in hold else "계속 감", 15, "bad" if n in hold else "good", True)
f.end(216); f.put("06_누가_기다리나")

f = Fig("바깥의 제한이 안쪽보다 길어야 해요", 340, "앱 10초, 로드밸런서 5초, 서버 30초면 로드밸런서가 포기한 뒤에도 서버가 25초 더 일하고, DB 1초, 서버 3초, 로드밸런서 5초, 앱 10초면 안쪽이 먼저 끝나는 비교")
for y0, t, tone, rows in ((60, "뒤집힘", "bad", (("앱", 10), ("로드밸런서", 5), ("서버", 30))), (186, "제대로", "good", (("앱", 10), ("로드밸런서", 5), ("서버", 3), ("DB", 1)))):
    f.text(24, y0 + 14, t, 15, tone, True)
    for i, (n, v) in enumerate(rows):
        y = y0 + 24 + i * 28; bad = tone == "bad" and n == "서버"; f.text(110, y + 17, n, 14, "plain"); f.bar(200, y, v * 14, 22, "bad" if bad else "good" if tone == "good" else "rest"); f.text(208 + v * 14, y + 17, f"{v}초", 14, "bad" if bad else "plain", True)
f.line(200 + 70, 84, 200 + 70, 174, "bad", True)
f.end(322); f.put("06_바깥이_더_길게")

f = Fig("안 묻거나, 바뀌었는지만 물어요", 210, "유효 시간 안이면 요청이 0번, 버전표를 보내면 상태 304에 본문 0바이트, 처음에는 상태 200에 본문 27바이트인 비교")
f.table(24, 64, (262, 136, 136, 106), [["언제", "서버에 묻나", "본문", "상태"], ["처음", "물음", "27바이트", ("200", "main")], ["max-age 5초 안", ("안 물음", "good"), ("없음", "good"), "-"], ["버전표를 보여 줌", "물음", ("0바이트", "good"), ("304", "good")]], h=36, size=15)
f.end(208); f.put("06_안_묻기와_바뀐_것만_묻기")

f = Fig("막히는 것은 응답을 읽는 일이에요", 260, "다른 출처의 스크립트가 보낸 단순한 요청은 서버에 도착해 실행되고 브라우저가 응답만 가리며, curl은 막히지 않는 그림")
f.box(24, 70, 170, 54, "다른 사이트의 스크립트", tone="main", size=14); f.box(544, 70, 152, 130, "API 서버", sub="실행됨", tone="good"); f.arrow(194, 86, 544, 86); f.text(370, 78, "단순한 요청", 14, "main", anchor="middle")
f.arrow(544, 112, 330, 112, tone="bad", dashed=True); f.box(230, 98, 96, 30, "브라우저", tone="bad", size=14); f.cross(212, 113, 7)
f.box(24, 156, 170, 44, "curl", tone="main", code=True); f.arrow(194, 170, 544, 170); f.arrow(544, 190, 194, 190, tone="good", dashed=True); f.text(370, 162, "CORS를 모름", 14, "main", anchor="middle")
f.end(204); f.put("06_응답만_가리는_브라우저")

# ---- 07 08 10 ----
f = Fig("누가 먼저 말하느냐가 달라요", 270, "폴링은 화면이 5초마다 묻고, SSE는 서버가 계속 보내고, WebSocket은 양쪽이 보내는 비교")
for i, (t, tone) in enumerate((("폴링", "main"), ("SSE", "good"), ("WebSocket", "plan"))):
    x = 24 + i * 230; f.panel(x, 60, 212, 174, t, tone); f.box(x + 14, 98, 60, 118, "화면", tone="rest", size=14); f.box(x + 138, 98, 60, 118, "서버", tone="rest", size=14)
    for k in range(4):
        y = 112 + k * 28
        if i == 0: f.arrow(*((x + 74, y, x + 138, y) if k % 2 == 0 else (x + 138, y, x + 74, y)), tone=tone, dashed=k % 2 == 1)
        elif i == 1: f.arrow(*((x + 74, y, x + 138, y) if k == 0 else (x + 138, y, x + 74, y)), tone=tone)
        else: f.arrow(*((x + 74, y, x + 138, y) if k in (0, 2) else (x + 138, y, x + 74, y)), tone=tone)
f.end(234); f.put("06_누가_먼저_말하나")

pairs("06_응답은_사라져도_승인은_남아요", "응답은 사라졌는데 승인은 남아 있어요 (실측)", "커밋 뒤 응답 없이 연결을 닫은 첫 요청은 상태 코드 000, 같은 키로 다시 보낸 요청은 같은 R2를 받고 승인 수는 2건 그대로인 결과",
      [("", "첫 요청", "-H 'Idempotency-Key: [[k1]]' -H 'X-Lab: lost'", "빈 응답\n상태 코드 000", "bad"), ("", "서버의 기록", "커밋됨 B17 key=k1 → [[R2]] (새 승인), 승인 2건", "이미 승인됨", "shared"), ("", "같은 키로 다시", '{"approval_id":"[[R2]]",…,"state":"HELD"}', "201, 같은 R2\n승인 2건 그대로", "good")],
      "", ("한 일", "실제로 오간 것", "결과"), (118, 384, 144))

pairs("06_붙어서_온_두_메시지", "두 번 보낸 것이 한 번에 읽혀요 (실측)", "B17과 B18을 따로 써도 B17B18로 한 번에 읽히고, 길이를 앞에 붙이면 둘로 나뉘는 결과",
      [("", "그냥 두 번 쓰기", '….write("B17".getBytes());\n….write("B18".getBytes());', '"B17B18"\n한 덩어리', "bad"), ("", "길이를 앞에", "out.[[writeInt(s.length())]]; out.writeBytes(s);", '"B17", "B18"\n둘로 나뉨', "good")],
      "", ("보낸 방법", "실제 코드", "읽은 것"), (118, 400, 128))

seq("06_서로_기다리는_둘", "서버는 확인을, 앱은 데이터를 기다려요", "서버가 작은 조각을 보내고 확인을 기다리며 다음 조각을 모아 두고, 앱은 확인을 미루며 데이터를 기다리다 약 40ms가 지나는 순서", ("앱", "서버"),
    (("서버", "앱", "작은 조각"), ("서버", "서버", "확인 오면 보내야지", "shared"), ("앱", "앱", "데이터에 얹어 확인해야지", "shared"), (None, None, "둘 다 약 40ms를 기다림"), ("앱", "서버", "이제야 확인", "rest", "답"), ("서버", "앱", "나머지 조각", "good")), "", step=36)

f = Fig("설정 하나로 40ms가 사라졌어요 (실측)", 180, "TLS가 끝난 뒤 첫 바이트까지 네이글을 켜면 45.2ms, 끄면 2.4ms인 막대")
f.bars(24, 66, [("네이글 켬 (기본)", 45.2, "bad", "45.2ms"), ("네이글 끔", 2.4, "good", "2.4ms")], 9.6, h=34, gap=14, label=150)
f.end(148); f.put("06_네이글을_끄면")
