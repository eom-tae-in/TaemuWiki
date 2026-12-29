"""09번 객체지향 및 설계의 그림. 실행 결과는 labs/09의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq

# ---- 대표 그림 01 ----
f = Fig("이유는 하나인데 고칠 곳은 셋이에요", 270, "C 지역을 더할 때 흩어진 코드는 검사, 요금, 안내문 세 곳을 찾아 고쳐야 하고, 모은 코드는 C 지역의 정책 한 곳만 더하는 비교")
for x, t, tone, rows in ((24, "흩어 두면", "bad", ("검사", "요금", "안내문")), (372, "모아 두면", "good", ("C 지역의 정책",))):
    f.panel(x, 60, 324, 186, t, tone); f.box(x + 16, 134, 92, 46, "C 지역", tone="shared")
    for i, r in enumerate(rows): y = 92 + i * 50 if len(rows) > 1 else 134; f.box(x + 180, y, 128, 40 if len(rows) > 1 else 46, r, tone=tone, size=15); f.arrow(x + 108, 157, x + 180, y + (20 if len(rows) > 1 else 23), tone=tone)
f.end(246); f.put("09_이유는_하나_고칠_곳은_셋")

f = Fig("요금은 고쳤는데 안내문을 잊었어요", 220, "하루 5,000원까지라는 C 지역의 규칙을 요금 코드에는 넣고 안내문에는 빠뜨려, 고객이 안내와 다르다고 묻는 그림")
f.box(24, 104, 176, 52, "C: 하루 5,000원까지", tone="shared", size=15); f.arrow(200, 120, 262, 92, tone="good"); f.arrow(200, 140, 262, 172, tone="bad", dashed=True)
f.box(262, 66, 150, 46, "요금 고침", tone="good"); f.box(262, 148, 150, 46, "안내문 잊음", tone="bad", dashed=True); f.arrow(412, 171, 474, 171, tone="bad"); f.box(474, 148, 222, 46, "\"안내에는 없던데요?\"", tone="bad", size=15)
f.end(198); f.put("09_안내문을_잊었어요")

# ---- 03 ----
f = Fig("규칙이 부르는 곳마다 있으면 하나쯤 빠뜨려요", 270, "화면, 앱, 배치가 저마다 확인하고 상태와 버전을 바꾸면 한 곳이 버전을 빠뜨리지만, 자전거의 hold만 부르면 규칙은 한 벌인 비교")
for x, t, tone in ((24, "꺼내서 고치기", "bad"), (372, "부탁하기", "good")): f.panel(x, 60, 324, 186, t, tone)
for i, c in enumerate(("화면", "앱", "배치")):
    y = 96 + i * 48; f.box(40, y, 60, 36, c, tone="main", size=15); f.box(112, y, 216, 36, "확인, 상태, 버전" if i < 2 else "확인, 상태", tone="rest" if i < 2 else "bad", size=15)
    f.box(388, y, 60, 36, c, tone="main", size=15); f.arrow(448, y + 18, 530, 162, tone="good")
f.box(530, 136, 150, 56, "bike.hold()", sub="확인, 상태, 버전", tone="good", size=15); f.end(246); f.put("09_규칙이_한_벌")

pairs("09_상태만_바꾸는_길", "setter가 열려 있으면 규칙을 건너뛸 수 있어요", "setStatus만 부르면 버전이 그대로라 규칙이 깨지고, hold를 부르면 확인과 상태와 버전이 함께 처리되는 비교",
      [("", "setter로", 'bike.[[setStatus]]("HELD");', "버전은 그대로\n규칙이 깨짐", "bad"), ("", "부탁으로", "bike.[[hold]]();", "확인, 상태,\n버전을 함께", "good")], "", ("바꾸는 길", "코드", "벌어지는 일"), (110, 360, 158))

f = Fig("새 방법이 생겨도 부르는 코드는 그대로예요", 250, "승인 코드는 Notifier라는 약속만 부르고, 그 뒤에 문자와 앱 알림이 있으며 카카오톡을 더해도 승인 코드는 바뀌지 않는 그림")
f.box(24, 126, 120, 50, "승인", tone="main"); f.arrow(144, 151, 220, 151); f.box(220, 122, 180, 58, "Notifier", sub="이 말을 전해요", tone="shared")
for i, (t, d) in enumerate((("문자", False), ("앱 알림", False), ("카카오톡 (새로)", True))): f.box(520, 66 + i * 58, 176, 44, t, tone="good" if d else "rest", dashed=d, size=15); f.arrow(400, 151, 520, 88 + i * 58, tone="good" if d else "rest")
f.end(228); f.put("09_부르는_코드는_그대로")

pairs("09_상속과_합성의_횟수", "세 개를 넣었는데 상속은 6번으로 셌어요 (실측)", "HashSet을 상속해 세면 6번, HashSet을 안에 두고 세면 3번이 나오는 결과",
      [("", "상속", "{ added += c.size(); return [[super.addAll(c)]]; }", "6번", "bad"), ("", "합성", "{ added += c.size(); return [[inside.addAll(c)]]; }", "3번", "good")], "", ("방법", "addAll의 실제 코드", "센 횟수"), (90, 420, 118))

f = Fig("부모의 addAll이 우리 add를 다시 불러요", 200, "우리 addAll이 3을 더한 뒤 부모의 addAll이 우리가 재정의한 add를 세 번 불러 3이 또 더해지는 순서")
for i, (t, s, tone) in enumerate((("우리 addAll", "+3", "main"), ("HashSet의 addAll", "하나씩 add", "rest"), ("우리 add", "+1씩 세 번", "bad"), ("합계", "6번", "bad"))): f.box(24 + i * 174, 84, 150, 56, t, sub=s, tone=tone, size=15); f.arrow(i * 174, 112, 24 + i * 174, 112, tone="bad") if i else None
f.end(144); f.put("09_부모가_우리를_다시_불러요")

pairs("09_밖에서_고친_목록", "record인데 밖에서 고치니 안이 바뀌었어요 (실측)", "목록을 그대로 담은 record는 밖에서 B18을 더하자 함께 바뀌고, 만들 때 복사한 record는 그대로인 결과",
      [("", "그대로 담기", "record Loose(…, List<String> bikes) {}", "[B17, B18]\n바뀜", "bad"), ("", "복사해 담기", "Tight { bikes = [[List.copyOf(bikes)]]; }", "[B17]\n그대로", "good")], "", ("만든 방법", "실제 코드", "B18을 더한 뒤"), (110, 400, 118))

f = Fig("약속만 아는 결합이 가장 덜 깨져요", 230, "남의 표를 직접 고치기, 전역 맵을 함께 쓰기, 상대의 흐름 조종하기, 약속만 알기 순서로 결합이 약해지는 그림")
f.arrow(24, 82, 696, 82, tone="rest"); f.text(24, 72, "강한 결합", 14, "bad", True); f.text(696, 72, "약한 결합", 14, "good", True, "end")
for i, (t, s, tone) in enumerate((("남의 속", "표를 직접 고침", "bad"), ("같은 전역 상태", "정적 맵", "bad"), ("상대의 흐름", "true, false로 조종", "shared"), ("약속만", "send(누구, 말)", "good"))): f.box(24 + i * 172, 104, 156, 64, t, sub=s, tone=tone, size=15)
f.end(170); f.put("09_강한_결합에서_약한_결합으로")

# ---- 04 ----
f = Fig("약속을 승인 쪽이 가지면 화살표가 뒤집혀요", 250, "처음에는 승인이 문자 구현을 바라보고, 승인 쪽이 Notifier 약속을 가지면 문자 구현이 승인 쪽을 바라보게 되는 비교")
f.text(24, 98, "처음", 15, "bad", True); f.box(90, 70, 130, 48, "승인", tone="main"); f.arrow(220, 94, 500, 94, "바라봄", tone="bad"); f.box(500, 70, 170, 48, "문자 구현", tone="rest")
f.text(24, 190, "뒤집은 뒤", 15, "good", True); f.panel(100, 134, 330, 96, "승인 쪽", "good"); f.box(114, 168, 100, 46, "승인", tone="main"); f.arrow(214, 191, 280, 191); f.box(280, 168, 130, 46, "Notifier", tone="shared"); f.box(500, 168, 170, 46, "문자 구현", tone="rest"); f.arrow(500, 191, 410, 191, tone="good"); f.text(455, 156, "따름", 14, "good", True, "middle")
f.end(230); f.put("09_뒤집힌_화살표")

f = Fig("컴파일은 되는데 약속을 어겼어요", 180, "보내면 보내진다는 약속의 Notifier 자리에 새벽에는 조용히 버리는 구현을 끼우면, 부른 쪽은 보냈다고 믿는 그림")
f.box(24, 78, 160, 56, "승인", sub="\"보냈겠지\"", tone="main"); f.arrow(184, 106, 270, 106, "send"); f.box(270, 78, 200, 56, "새벽에는 버리는 구현", tone="bad", size=15); f.arrow(470, 106, 540, 106, tone="bad", dashed=True); f.cross(552, 106); f.box(576, 78, 120, 56, "사용자", sub="못 받음", tone="rest")
f.end(138); f.put("09_약속을_어기는_구현")

pairs("09_주입과_역전", "넣어 줬다고 방향까지 뒤집힌 것은 아니에요", "SmsAdapter를 생성자로 받으면 주입이지만 역전은 아니고, Notifier를 받으면 주입이면서 역전인 비교",
      [("", "구현을 받음", "Rental([[SmsAdapter]] sms) { … }", "주입 O\n역전 X", "shared"), ("", "약속을 받음", "Rental([[Notifier]] notifier) { … }", "주입 O\n역전 O", "good")], "", ("생성자가", "코드", "판정"), (120, 380, 128))

f = Fig("단순한 방법이 불편해진 다음에 패턴으로 옮겨요", 180, "조건문 하나로 시작해 세 곳에 흩어져 불편해지면 전략 패턴으로 옮기는 순서")
for i, (t, s, tone) in enumerate((("if 하나", "먼저 이것", "good"), ("세 곳에 흩어짐", "불편해짐", "bad"), ("전략 패턴", "그때 옮김", "main"))): f.box(24 + i * 242, 78, 188, 58, t, sub=s, tone=tone); f.arrow(i * 242 - 30, 107, 24 + i * 242, 107) if i else None
f.end(140); f.put("09_불편해진_다음에")

# ---- 05 ----
f = Fig("빠뜨렸을 때 누가 알려 주는지가 달라요 (실측)", 250, "흩어진 버전은 C 지역을 그냥 열면 조용히 7,000원을 받고 안내문을 잊어도 시험이 있어야 알지만, 분리한 버전은 바로 멈추고 컴파일이 안 되는 표")
f.table(24, 64, (230, 221, 221), [["C 지역을 더할 때", "흩어진 버전", "분리한 버전"], ["아무것도 안 고치고 열면", ("조용히 7,000원", "bad"), ("바로 멈춤", "good")], ["안내문을 잊으면", ("시험이 있어야 앎", "bad"), ("컴파일이 안 됨", "good")], ["고친 파일 + 새 파일", "2개 + 0개", "1개 + 1개"]], h=42, size=15)
f.end(232); f.put("09_누가_알려_주나")

pairs("09_변수와_객체가_나눠_골라요", "같은 객체, 같은 인자인데 결과가 달라요 (실측)", "Notifier 변수로 부르면 문자(Object), Sms 변수로 부르면 문자(String)이고, equals를 다른 모양으로 만들면 직접 부를 때만 참이고 List의 contains는 거짓인 결과",
      [("", "변수가 Notifier", '[[n]].send("010")', "문자(Object)", "main"), ("", "변수가 Sms", '[[s]].send("010")', "문자(String)", "main"), ("", "직접 비교", "a.[[equals]](b)", "true", "good"), ("", "목록이 비교", "List.of(a).[[contains]](b)", "false", "bad")], "", ("부른 쪽", "실제 코드", "결과"), (130, 350, 148))

f = Fig("지역이 느는지, 할 일이 느는지에 따라 쉬운 쪽이 달라요", 300, "지역을 줄로, 검사와 요금과 안내를 칸으로 놓은 표에서 분리한 버전은 C 지역 줄을 더하기 쉽고, 흩어진 버전은 환불 칸을 더하기 쉬운 그림")
f.table(24, 70, (90, 110, 110, 110, 110), [["", "검사", "요금", "안내", ("환불", "shared")], ["A", "", "", "", ("", "shared")], ["B", "", "", "", ("", "shared")], [("C", "good"), ("", "good"), ("", "good"), ("", "good"), ""]], h=44, size=15)
f.text(570, 226, "분리한 버전은", 14, "good", True); f.text(570, 246, "줄 더하기가 쉬움", 14, "good", True); f.text(570, 92, "흩어진 버전은", 14, "shared", True); f.text(570, 112, "칸 더하기가 쉬움", 14, "shared", True)
f.end(250); f.put("09_줄을_더하나_칸을_더하나")

# ---- 06 ----
f = Fig("안에서 부르면 대리인을 안 거쳐요", 270, "컨트롤러가 approve를 부르면 대리인이 시작과 커밋을 붙이지만, approveAll이 안에서 approve를 부르면 대리인을 거치지 않는 그림")
f.box(24, 82, 120, 50, "컨트롤러", tone="main", size=15); f.arrow(144, 107, 220, 107, "approve", tone="good"); f.box(220, 76, 170, 62, "대리인", sub="시작 … 커밋", tone="good"); f.panel(470, 60, 226, 188, "진짜 객체", "rest"); f.box(500, 94, 166, 42, "approve", tone="good", code=True); f.arrow(390, 112, 500, 114, tone="good")
f.box(500, 184, 166, 44, "approveAll", tone="bad", code=True); f.arrow(583, 184, 583, 136, tone="bad"); f.text(572, 164, "시작 없음", 14, "bad", True, "end"); f.arrow(144, 125, 220, 130, tone="rest"); f.text(182, 152, "approveAll", 14, "rest", anchor="middle"); f.arrow(390, 130, 500, 200, tone="rest")
f.end(248); f.put("09_대리인을_건너뛰는_호출")

f = Fig("숫자만 다르면 클래스가 아니라 데이터예요", 210, "무료 시간, 분당 요금, 하루 상한 같은 숫자만 다르면 표의 줄로 두고, 계산하는 방법이 다르면 클래스를 나누는 비교")
f.text(24, 78, "숫자만 다름", 14, "good", True); f.table(24, 88, (60, 90, 90, 100), [["지역", "무료(분)", "분당", "하루 상한"], ["A", "0", "100", "없음"], ["B", "10", "100", "없음"], ["C", "0", "100", "5,000"]], h=28, size=14)
f.text(430, 78, "계산 방법이 다름", 14, "main", True); f.box(430, 88, 266, 48, "거리로 계산하는 정책", tone="main", size=15); f.box(430, 152, 266, 48, "시간대로 계산하는 정책", tone="main", size=15)
f.end(204); f.put("09_숫자만_다르면_데이터")

f = Fig("이름만이 아니라 실패를 알리는 방식도 맞춰요", 220, "우리 약속은 사용자와 글자를 받고 실패를 예외로 알리고, 업체는 바이트와 전화번호를 받고 실패를 숫자로 알려서 어댑터가 사이에서 바꾸는 그림")
f.box(24, 78, 200, 104, "우리 약속", tone="main"); f.box(276, 100, 168, 60, "어댑터", tone="good"); f.box(496, 78, 200, 104, "업체 코드", tone="rest"); f.arrow(224, 130, 276, 130, tone="good"); f.arrow(444, 130, 496, 130, tone="good")
f.text(124, 160, "실패: 예외", 14, "main", anchor="middle"); f.text(596, 160, "실패: 0이 아닌 수", 14, "rest", anchor="middle"); f.text(124, 98, "send(누구, 말)", 14, "main", anchor="middle"); f.text(596, 98, "transmit(글, 번호)", 14, "rest", anchor="middle")
f.end(186); f.put("09_모양을_맞추는_어댑터")

pairs("09_감싸는_순서", "감싸는 순서가 뜻을 바꿔요 (실측)", "기록이 밖이면 두 번 실패하고 성공할 때 기록이 한 번, 재시도가 밖이면 기록이 세 번 찍히는 결과",
      [("", "기록이 밖", 'new [[Logged]](new Retry(flaky, 3)).send("U1", "확보");', "기록 1번\n부탁한 건수", "main"), ("", "재시도가 밖", 'new [[Retry]](new Logged(flaky), 3).send("U1", "확보");', "기록 3번\n시도한 횟수", "shared")], "", ("감싼 순서", "실제 코드", "찍힌 기록"), (108, 420, 110))

f = Fig("승인은 저장됐는데 실패라고 들었어요 (실측)", 240, "승인을 저장한 뒤 통계가 실패하자 알림은 불리지 않고, 부른 쪽은 오류를 받는 순서")
f.box(24, 84, 120, 50, "승인 저장", tone="good"); f.arrow(144, 109, 210, 109); f.box(210, 84, 140, 50, "통계", sub="응답 없음", tone="bad"); f.arrow(350, 109, 416, 109, tone="rest", dashed=True); f.box(416, 84, 160, 50, "알림", sub="안 불림", tone="rest", dashed=True)
f.line(280, 134, 280, 188, "bad"); f.arrow(280, 188, 210, 188, tone="bad"); f.box(24, 164, 186, 48, "부른 쪽은 오류", tone="bad"); f.end(214); f.put("09_듣는_쪽의_실패")

pairs("09_안에서_부르면", "안에서 부르니 시작과 커밋이 없어요 (실측)", "대리인으로 approve를 부르면 시작, 저장, 커밋이 찍히고 approveAll을 부르면 저장만 두 번 찍히는 결과",
      [("", "밖에서", 's.[[approve]]("B17");', "시작\nB17 저장, 커밋", "good"), ("", "안에서", 'for (String b : bikes) [[approve(b)]];', "B17 저장\nB18 저장", "bad")], "", ("부른 곳", "실제 코드", "찍힌 것"), (100, 390, 140))

# ---- 07 10 ----
f = Fig("글자가 같아도 바뀌는 이유가 다르면 따로 둬요", 220, "A와 C의 한 대까지라는 규칙을 하나로 합쳤다가 A만 두 대로 바뀌면 다시 떼어야 하는 그림")
f.box(24, 76, 150, 42, "A: 한 대까지", tone="main", size=15); f.box(24, 148, 150, 42, "C: 한 대까지", tone="shared", size=15); f.arrow(174, 97, 250, 126); f.arrow(174, 169, 250, 140); f.box(250, 110, 150, 48, "합침", tone="rest"); f.arrow(400, 134, 476, 134, tone="bad"); f.box(476, 104, 220, 60, "A만 두 대로 바뀜", sub="도로 떼야 함", tone="bad", size=15)
f.end(194); f.put("09_우연히_같은_두_규칙")

f = Fig("트랜잭션이 없으면 앞의 것만 남아요", 240, "한 대씩 빌리면 자전거와 승인이 한 트랜잭션이라 함께 되돌아가고, 여러 대 빌리기에서는 자전거가 바로 커밋되어 승인이 실패해도 HELD로 남는 비교")
for i, (n, tone, r) in enumerate((("한 대씩", "good", "둘 다 되돌아감"), ("여러 대", "bad", "자전거만 HELD"))):
    y = 76 + i * 80; f.text(24, y + 30, n, 15, "plain", True)
    if i == 0: f.box(96, y - 8, 384, 64, "", tone="good", dashed=True)
    f.box(110, y, 160, 48, "자전거 HELD", sub="" if i == 0 else "바로 커밋", tone="main", size=15); f.arrow(270, y + 24, 306, y + 24); f.box(306, y, 160, 48, "승인 저장 실패", tone="bad", size=15); f.arrow(480 if i == 0 else 466, y + 24, 526, y + 24, tone=tone); f.box(526, y, 170, 48, r, tone=tone, size=15)
f.end(212); f.put("09_앞의_것만_남아요")
