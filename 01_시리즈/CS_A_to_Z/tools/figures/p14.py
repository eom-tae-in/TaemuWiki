"""14번 시스템 아키텍처의 그림. 실행 결과는 labs/14의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq

# ---- 대표 그림 01 ----
f = Fig("함께 맞아야 하면 함께, 늦어도 되면 따로", 230, "자전거 상태와 승인은 한 트랜잭션에 함께 두고, 통계에는 B17이 확보됐다는 사실만 건네는 그림")
f.panel(24, 64, 330, 130, "한 트랜잭션", "good"); f.box(44, 108, 136, 60, "자전거 B17", sub="HELD", tone="good", size=16); f.box(198, 108, 136, 60, "승인 R1", sub="U1", tone="good", size=16)
f.arrow(354, 138, 536, 138, "B17이 확보됐다", tone="shared"); f.box(536, 108, 160, 60, "통계", sub="몇 초 늦어도 됨", tone="shared"); f.end(200); f.put("14_함께_둘_것과_뗄_것")

f = Fig("세 불만은 원인이 서로 달라요", 260, "글자 하나 고쳐도 전체를 배포하는 것은 배포가 하나라서, 열을 추가하자 통계가 깨진 것은 표를 함께 써서, 월말 통계에 대여가 느려지는 것은 서버 자원을 함께 써서 생기는 그림")
for i, (a, b, tone) in enumerate((("글자만 고쳤는데 전체를 배포", "배포가 하나", "main"), ("열을 더하니 통계가 깨짐", "표를 함께 씀", "bad"), ("월말 통계에 대여가 느려짐", "자원을 함께 씀", "shared"))): y = 68 + i * 58; f.box(24, y, 320, 46, a, tone="plain", size=16); f.arrow(344, y + 23, 420, y + 23, tone=tone); f.box(420, y, 276, 46, b, tone=tone)
f.end(246); f.put("14_불만마다_다른_원인")

# ---- 03 ----
f = Fig("이름마다 답하는 질문이 달라요", 260, "모놀리스는 몇 개로 띄우는지, 헥사고날은 업무 규칙이 무엇을 아는지, DDD는 말뜻이 어디서 바뀌는지, 이벤트는 답을 기다리는지에 대한 답인 그림")
for i, (n, q, tone) in enumerate((("모놀리스", "몇 개로 나눠 띄우나요?", "main"), ("헥사고날", "업무 규칙이 무엇을 아나요?", "good"), ("DDD", "말뜻이 어디서 바뀌나요?", "shared"), ("이벤트", "답을 기다리나요?", "plan"))): y = 64 + i * 46; f.box(24, y, 170, 38, n, tone=tone, size=16); f.arrow(194, y + 19, 250, y + 19, tone=tone); f.box(250, y, 446, 38, q, tone="plain", size=16)
f.end(248); f.put("14_다른_질문의_답")

f = Fig("넷은 따로 고를 수 있어요", 262, "배포는 모놀리스와 모듈형과 MSA, 의존 방향은 계층형과 헥사고날과 클린, 이야기는 동기와 이벤트에서 하나씩 고르며, 이 책은 모듈형 모놀리스, 헥사고날, 업무별 경계, 이벤트를 고른 그림")
for i, (t, opts, pick) in enumerate((("배포 단위", ("모놀리스", "모듈형", "MSA"), 1), ("의존 방향", ("계층형", "헥사고날", "클린"), 1), ("업무 경계", ("대여", "통계", "정비"), None), ("이야기", ("동기 호출", "이벤트"), 1))):
    y = 66 + i * 46; f.text(24, y + 24, t, 15, "plain", True)
    for k, o in enumerate(opts): f.box(150 + k * 184, y, 168, 38, o, tone="good" if k == pick or pick is None else "rest", size=15)
f.end(250); f.put("14_따로_고르는_넷")

f = Fig("경계를 누가 지키는지가 달라요", 250, "모놀리스는 경계가 없거나 약속뿐이고, 모듈형 모놀리스는 한 프로그램 안의 경계를 도구가 지키며, MSA는 네트워크가 지키는 비교")
for i, (t, who, tone) in enumerate((("모놀리스", "약속뿐", "bad"), ("모듈형 모놀리스", "도구가 지킴", "good"), ("MSA", "네트워크가 지킴", "main"))):
    x = 24 + i * 228; w = 216
    if i < 2: f.panel(x, 64, w, 116, t, "rest")
    else: f.text(x + 14, 86, t, 15, "rest", True)
    if i == 0: f.box(x + 20, 104, 176, 54, "대여 + 통계", tone="plain", size=16)
    else: f.box(x + (14 if i == 1 else 0), 104, 84, 54, "대여", tone="plain" if i == 1 else "main", size=16); f.box(x + (118 if i == 1 else 132), 104, 84, 54, "통계", tone="plain" if i == 1 else "main", size=16)
    if i == 1: f.line(x + 108, 98, x + 108, 166, "good", width=3)
    if i == 2: f.arrow(x + 84, 131, x + 132, 131, tone="main", dashed=True)
    f.text(x + w / 2, 212, who, 16, tone, True, "middle")
f.end(226); f.put("14_경계를_지키는_것")

pairs("14_컴파일러가_막은_속사정", "공개한 문으로만 들어갈 수 있어요 (실측)", "통계 모듈이 승인 모듈의 공개된 문으로 부르면 1이 나오고, 내보내지 않은 속 클래스를 직접 만들면 컴파일 오류가 나는 결과",
      [("", "공개된 문", "rental.api.Rentals.open()…", "1", "good"), ("", "속을 직접", "new [[rental.internal]].Table()…", "컴파일\n오류", "bad")], "", ("통계가 쓴 것", "실제 코드", "결과"), (124, 380, 124))

f = Fig("서버만 나누고 표를 함께 쓰면 더 나빠요", 220, "대여 서버와 통계 서버로 나눴지만 같은 표를 함께 써서, 표를 바꾸면 두 서버를 함께 배포해야 하는 분산 모놀리스의 그림")
f.box(60, 70, 200, 50, "대여 서버", tone="main"); f.box(460, 70, 200, 50, "통계 서버", tone="main"); f.box(260, 150, 200, 50, "같은 표", tone="bad"); f.arrow(180, 120, 280, 150, tone="bad"); f.arrow(540, 120, 440, 150, tone="bad"); f.text(478, 180, "바꾸면 둘 다 다시 배포", 15, "bad", True); f.end(212); f.put("14_분산_모놀리스")

f = Fig("저장이 업무를 알게 방향을 뒤집어요", 220, "계층형은 화면이 업무를, 업무가 저장을 알지만, 헥사고날과 클린은 화면과 저장이 모두 가운데의 업무 규칙을 향하는 비교")
for i, (t, tone) in enumerate((("계층형", "rest"), ("헥사고날", "good"))):
    y = 70 + i * 70; f.text(24, y + 29, t, 15, tone if i else "plain", True)
    for k, n in enumerate(("화면", "업무 규칙", "DB")): f.box(130 + k * 200, y, 150, 46, n, tone="good" if k == 1 else "plain")
    f.arrow(280, y + 23, 330, y + 23, tone="main"); f.arrow(480, y + 23, 530, y + 23, tone="bad") if not i else f.arrow(530, y + 23, 480, y + 23, tone="good")
f.end(200); f.put("14_뒤집은_방향")

# ---- 04 ----
f = Fig("5초 동안 어긋나면 무슨 일이 생기나요?", 220, "자전거와 승인이 5초 어긋나면 같은 자전거가 두 번 나가니 함께 두고, 승인과 통계가 어긋나면 숫자가 잠깐 틀릴 뿐이니 떼어도 되는 비교")
for i, (a, b, c, tone) in enumerate((("자전거와 승인", "두 번 나갈 수 있음", "함께", "good"), ("승인과 통계", "숫자가 잠깐 틀림", "따로", "shared"))): y = 72 + i * 66; f.box(24, y, 190, 48, a, tone="main"); f.arrow(214, y + 24, 260, y + 24, tone="rest"); f.box(260, y, 240, 48, b, tone="plain", size=16); f.arrow(500, y + 24, 546, y + 24, tone=tone); f.box(546, y, 150, 48, c, tone=tone)
f.end(198); f.put("14_5초_어긋나면")

f = Fig("같은 \"자전거\"라도 뜻이 달라요", 230, "대여에게 자전거는 빌릴 수 있는 것, 정비에게는 고칠 물건, 통계에게는 셀 대상이고 저마다 관심 있는 것이 다른 그림")
for i, (w, m, s, tone) in enumerate((("대여", "빌릴 수 있는 것", "상태, 지역, 버전", "main"), ("정비", "고칠 물건", "부품, 주행거리, 고장", "shared"), ("통계", "셀 대상", "몇 번, 언제, 어디서", "good"))): x = 24 + i * 228; f.panel(x, 66, 216, 126, w, tone); f.box(x + 14, 108, 188, 62, m, sub=s, tone=tone, size=16)
f.end(198); f.put("14_자전거의_세_뜻")

f = Fig("이벤트로 바꾸면 아는 쪽이 바뀌어요", 270, "명령은 승인이 통계와 알림을 알아야 부르지만, 이벤트는 통계와 알림이 승인의 사실을 듣는 쪽이 되어 승인은 둘을 모르는 비교")
for i, (t, tone) in enumerate((("명령", "bad"), ("이벤트", "good"))):
    x = 24 + i * 350; f.panel(x, 64, 322, 176, t, tone); f.box(x + 16, 132, 110, 54, "승인", tone="main")
    for k, n in enumerate(("통계", "알림")): y = 104 + k * 66; f.box(x + 206, y, 100, 48, n, tone="plain"); f.arrow(x + 126, 150 + k * 18, x + 206, y + 24, tone="bad") if not i else f.arrow(x + 206, y + 24, x + 126, 150 + k * 18, tone="good", dashed=True)
    f.text(x + 71, 212, ("둘을 알아야 함", "아무도 몰라도 됨")[i], 14, tone, True, "middle")
f.end(246); f.put("14_아는_쪽이_바뀌어요")

f = Fig("실패하면 승인도 실패해야 하나요?", 220, "보증금 확인은 실패하면 승인도 실패해야 하니 답을 기다리는 동기 호출로, 통계는 아니니 기다리지 않는 비동기로 연결하는 구분")
for i, (a, b, c, tone) in enumerate((("보증금 확인", "예", "답을 기다려요", "main"), ("통계", "아니요", "적어 두고 바로 답해요", "good"))): y = 72 + i * 66; f.box(24, y, 180, 48, a, tone="plain"); f.arrow(204, y + 24, 270, y + 24, tone=tone); f.box(270, y, 110, 48, b, tone=tone); f.arrow(380, y + 24, 446, y + 24, tone=tone); f.box(446, y, 250, 48, c, tone=tone, size=16)
f.end(198); f.put("14_함께_실패해야_하나")

f = Fig("표마다 주인을 하나로 정해요", 270, "한 표를 둘이 함께 쓰는 방법, DB 하나에서 스키마마다 주인을 두는 방법, DB까지 따로 두는 방법의 비교. 가운데는 트랜잭션을 유지하면서 경계도 있음")
for i, (t, r, tone) in enumerate((("표를 함께 씀", "표를 못 바꿈", "bad"), ("스키마마다 주인", "트랜잭션도 경계도", "good"), ("DB도 따로", "조인이 사라짐", "main"))):
    x = 24 + i * 228; f.text(x + 108, 78, t, 16, tone, True, "middle"); f.box(x + 6, 92, 92, 40, "대여", tone="plain", size=15); f.box(x + 118, 92, 92, 40, "통계", tone="plain", size=15)
    if i == 0: f.arrow(x + 52, 132, x + 86, 164, tone="bad"); f.arrow(x + 164, 132, x + 130, 164, tone="bad"); f.box(x + 40, 164, 136, 46, "표 하나", tone="bad", size=15)
    elif i == 1: f.panel(x, 152, 216, 66, "", "good"); f.arrow(x + 52, 132, x + 52, 164, tone="good"); f.arrow(x + 164, 132, x + 164, 164, tone="good"); f.box(x + 10, 164, 88, 42, "대여 표", tone="good", size=15); f.box(x + 118, 164, 88, 42, "통계 표", tone="good", size=15)
    else: f.arrow(x + 52, 132, x + 52, 164, tone="main"); f.arrow(x + 164, 132, x + 164, 164, tone="main"); f.box(x + 6, 164, 92, 46, "대여 DB", tone="main", size=15); f.box(x + 118, 164, 92, 46, "통계 DB", tone="main", size=15)
    f.text(x + 108, 244, r, 14, tone, True, "middle")
f.end(256); f.put("14_표의_주인")

# ---- 05 ----
f = Fig("통계가 죽으면 기다리던 승인만 함께 죽어요 (실측)", 220, "통계 서비스를 끄고 승인 100건을 보낸 결과. 한 프로세스는 100건, 동기 호출은 0건, 비동기 이벤트는 100건 성공")
f.bars(24, 74, [("한 프로세스", 100, "good", "100건 성공"), ("동기 호출", 0, "bad", "0건"), ("비동기 이벤트", 100, "good", "100건 성공")], 3.8, h=30, gap=14, label=150); f.end(206); f.put("14_통계가_죽으면")

f = Fig("같은 승인을 두 가지로 연결해요", 270, "한 프로세스는 승인 모듈과 통계 모듈이 DB 하나를 함께 쓰고, 서비스 분리는 승인 서비스와 통계 서비스가 각자의 DB를 가지고 이벤트로만 이어지는 비교")
f.panel(24, 64, 300, 176, "한 프로세스", "good"); f.box(40, 104, 110, 46, "승인", tone="main"); f.box(198, 104, 110, 46, "통계", tone="main"); f.arrow(150, 127, 198, 127, tone="good"); f.box(110, 182, 128, 42, "DB 하나", tone="rest", size=16); f.arrow(95, 150, 140, 182, tone="rest"); f.arrow(253, 150, 208, 182, tone="rest")
f.text(366, 86, "서비스 분리", 15, "shared", True); f.box(366, 104, 130, 46, "승인", tone="main"); f.box(566, 104, 130, 46, "통계", tone="main"); f.arrow(496, 127, 566, 127, "이벤트", tone="shared", dashed=True); f.box(366, 182, 130, 42, "승인 DB", tone="rest", size=16); f.box(566, 182, 130, 42, "통계 DB", tone="rest", size=16); f.arrow(431, 150, 431, 182, tone="rest"); f.arrow(631, 150, 631, 182, tone="rest"); f.end(246); f.put("14_두_가지_연결")

pairs("14_통계가_느리면", "통계가 300ms 걸리면 (실측)", "통계 서비스가 300ms 걸릴 때 승인의 응답 시간 중앙값. 메서드 호출 5ms, 동기 호출 309ms, 적어 두고 답하기 5ms",
      [("", "한 프로세스", "localStats.[[incrementAndGet]]();", "5ms", "good"), ("", "동기 호출", '[[call]](statsPort, "/add?" + eventId);', "309ms", "bad"), ("", "비동기 이벤트", "outbox.[[add]](eventId);", "5ms", "good")], "", ("연결", "실제 코드", "승인 응답"), (134, 370, 124))

f = Fig("이어 부를수록 오래 멈춰요 (30일 중, 계산)", 292, "가용성 99.9%일 때 30일 중 멈추는 시간. 하나는 43분, 넷을 이어 부르면 173분, 열을 이어 부르면 430분, 두 대 중 하나만 살면 되면 0.04분, DB를 함께 쓰면 다시 43분")
f.bars(24, 72, [("서비스 하나", 43.2, "main", "43분"), ("넷을 이어 부름", 172.54, "shared", "173분"), ("열을 이어 부름", 430.06, "bad", "430분"), ("두 대 중 하나만", 0.04, "good", "0.04분"), ("두 대, DB는 하나", 43.24, "main", "43분")], 1.05, h=28, gap=12, label=170); f.end(276); f.put("14_이어_부를수록")

# ---- 06 ----
f = Fig("자를 수 있는 방향이 둘이에요", 300, "대여와 통계, A 지역과 B 지역으로 이루어진 네 칸을 세로로 자르면 지자체별, 가로로 자르면 도메인별로 나뉘는 그림")
for r, d in enumerate(("대여", "통계")):
    for c, g in enumerate(("A 지역", "B 지역")): f.box(190 + c * 190, 84 + r * 84, 160, 60, d, sub=g, tone="main" if r == 0 else "good")
f.line(365, 62, 365, 252, "shared", True, 2.6); f.line(172, 156, 560, 156, "bad", True, 2.6); f.text(365, 274, "지자체별로 자르기", 15, "shared", True, "middle"); f.text(572, 161, "도메인별로", 15, "bad", True); f.end(286); f.put("14_자르는_두_방향")

f = Fig("큰 지자체 하나만 따로 떼는 길도 있어요", 210, "같은 코드로, 작은 지자체 B와 C는 한 DB에 함께 두고 큰 지자체 A만 앱과 DB를 따로 두는 그림")
for x, w, who, db, tone in ((24, 210, "A 지역", "A의 DB", "shared"), (280, 416, "B 지역, C 지역", "함께 쓰는 DB, tenant_id로 구분", "main")): f.box(x, 72, w, 46, who, tone=tone); f.arrow(x + w / 2, 118, x + w / 2, 146, tone=tone); f.box(x, 146, w, 46, db, tone="plain", size=16)
f.end(204); f.put("14_하나만_따로")

f = Fig("바꾸는 모양과 읽는 모양을 나눠요", 210, "승인은 규칙을 지키기 좋은 표를 바꾸고, 거기서 만든 대여소마다 남은 수를 지도가 읽는 그림")
f.box(24, 84, 110, 60, "승인", tone="main"); f.arrow(134, 114, 180, 114); f.box(180, 84, 170, 60, "자전거와 승인", sub="원본", tone="good", size=16); f.arrow(350, 114, 410, 114, tone="shared", dashed=True); f.box(410, 84, 170, 60, "대여소별 남은 수", sub="읽기용", tone="shared", size=16); f.arrow(626, 114, 580, 114, tone="main"); f.box(626, 84, 70, 60, "지도", tone="main", size=16); f.text(380, 172, "만들어 냄", 14, "shared", True, "middle"); f.end(186); f.put("14_바꾸는_모양과_읽는_모양")

f = Fig("경계를 안에서 먼저, 떼는 것은 나중에", 210, "모듈로 나누기, 표의 주인 정하기, 이벤트로 바꾸기, 하나만 떼기, 견주며 옮기기의 순서. 앞의 셋은 아직 한 프로그램 안")
for i, (t, tone) in enumerate((("모듈로\n나누기", "good"), ("표의 주인\n정하기", "good"), ("이벤트로\n바꾸기", "good"), ("하나만\n떼기", "shared"), ("견주며\n옮기기", "shared"))):
    x = 24 + i * 137; a, b = t.split("\n"); f.box(x, 74, 124, 62, "", tone=tone); f.text(x + 62, 100, a, 15, tone, True, "middle"); f.text(x + 62, 121, b, 15, tone, True, "middle"); f.arrow(x - 13, 105, x, 105, tone="rest") if i else None
f.line(24, 156, 422, 156, "good", width=2.4); f.text(223, 178, "아직 한 프로그램", 14, "good", True, "middle"); f.line(435, 156, 696, 156, "shared", width=2.4); f.text(565, 178, "따로 배포", 14, "shared", True, "middle"); f.end(192); f.put("14_안에서_먼저")

# ---- 07 ----
f = Fig("6명이 돌볼 것이 3개와 13개로 갈려요", 196, "모듈형 모놀리스는 저장소, 배포, DB가 하나씩 3개이고, 네 서비스는 저장소 4, 배포 4, DB 4, 브로커 1로 13개인 비교")
for i, (t, n, tone, r) in enumerate((("모듈형 모놀리스", 3, "good", "3개"), ("네 서비스", 13, "bad", "13개"))):
    y = 72 + i * 56; f.text(24, y + 25, t, 15, "plain", True)
    for k in range(n): f.box(180 + k * 34, y + 4, 28, 32, "", tone=tone)
    f.text(180 + n * 34 + 8, y + 26, r, 16, tone, True)
f.end(184); f.put("14_돌볼_것의_수")

# ---- 10 ----
f = Fig("메서드를 그대로 HTTP로 바꾼 것이 원인이에요", 220, "나누기 전에는 승인이 통계 메서드를 불러 실패할 일이 없었지만, HTTP로 바꾼 뒤에는 통계를 배포하는 동안 연결이 거절되어 승인도 500이 되는 비교")
for i, (t, lab, s, r, tone) in enumerate((("나누기 전", "메서드", "통계", "201", "good"), ("나눈 뒤", "HTTP", "통계 (배포 중)", "500", "bad"))): y = 72 + i * 66; f.text(24, y + 29, t, 15, "plain", True); f.box(120, y, 120, 48, "승인", tone="main"); f.arrow(240, y + 24, 350, y + 24, lab, tone=tone); f.box(350, y, 170, 48, s, tone=tone, size=16, dashed=bool(i)); f.arrow(520, y + 24, 580, y + 24, tone=tone); f.box(580, y, 116, 48, r, tone=tone)
f.end(198); f.put("14_그대로_바꾼_호출")
