"""07번 데이터베이스의 그림. 실행 결과는 labs/07의 .out 파일에서 옮겨 적었어요."""
from kit import Fig, pairs, seq

# ---- 대표 그림 01 ----
f = Fig("서버 두 대가 모두 거치는 곳은 DB뿐이에요", 270, "U1과 U2의 요청이 서로 다른 서버를 거쳐 DB의 B17 행에 닿고, 먼저 온 쪽은 바뀐 행 1개로 승인, 뒤에 온 쪽은 0개로 거절되는 그림")
for i, (u, s, n, r, tone) in enumerate((("U1", "서버 1", "바뀐 행 1개", "승인", "good"), ("U2", "서버 2", "바뀐 행 0개", "거절", "bad"))):
    y = 70 + i * 94; f.box(24, y, 60, 46, u, tone="main"); f.arrow(84, y + 23, 124, y + 23); f.box(124, y, 100, 46, s, tone="rest"); f.arrow(224, y + 23, 300, 130 + i * 20)
    f.arrow(444, 130 + i * 20, 520, y + 23, tone=tone); f.box(520, y, 176, 46, r, sub=n, tone=tone)
f.box(300, 92, 144, 96, "DB의 B17 행", sub="하나씩 줄 세움", tone="shared")
f.end(210); f.put("07_모두_거치는_한곳")

f = Fig("파일로 저장하면 네 군데서 막혀요", 260, "두 명이 동시에 고치기, 쓰다가 꺼지기, 엉뚱한 값, 커진 데이터를 DB의 동시성 제어, 복구, 무결성, 효율적인 조회가 맡는 대응")
for i, (a, b) in enumerate((("두 명이 동시에 고쳐요", "동시성 제어"), ("쓰다가 꺼져요", "복구"), ("엉뚱한 값이 들어가요", "무결성"), ("커져서 못 찾아요", "효율적인 조회"))): y = 62 + i * 46; f.box(24, y, 300, 38, a, tone="bad", size=15); f.arrow(324, y + 19, 396, y + 19, tone="good"); f.box(396, y, 300, 38, b, tone="good")
f.end(238); f.put("07_파일이_막히는_네_곳")

# ---- 03 ----
f = Fig("규칙을 표에 걸어 두면 틀린 줄은 못 들어와요", 280, "상태 HELDD는 검사 제약, 없는 자전거 B99의 승인은 외래 키, B17의 두 번째 승인은 유일 제약이 막고, 올바른 줄만 들어가는 그림")
for i, (t, why, tone) in enumerate((("상태가 HELDD", "정한 값만", "bad"), ("B99의 승인", "없는 자전거", "bad"), ("B17의 두 번째 승인", "하나만", "bad"), ("B18의 첫 승인", "", "good"))):
    y = 62 + i * 46; f.box(24, y, 200, 38, t, tone=tone, size=15); f.arrow(224, y + 19, 356 if tone == "bad" else 500, y + 19, why if tone == "bad" else "", tone=tone)
    if tone == "bad": f.cross(370, y + 19)
f.line(392, 60, 392, 242, "shared", width=3); f.text(392, 256, "DB의 제약", 14, "shared", True, "middle"); f.box(500, 124, 196, 114, "표", sub="맞는 줄만", tone="main")
f.end(260); f.put("07_표에_걸어_둔_규칙")

f = Fig("표끼리는 주소가 아니라 값으로 이어져요", 260, "승인 표의 R1이 가진 지역 A와 번호 B17이 자전거 표의 A, B17 줄을 가리키는 그림")
f.text(24, 78, "rental_approval", 14, "rest", True, code=True); f.table(24, 88, (60, 60, 70, 60), [["승인", "지역", "자전거", "누가"], ["R1", ("A", "good"), ("B17", "good"), "U1"]], h=36, size=15)
f.text(396, 78, "bike", 14, "rest", True, code=True); f.table(396, 88, (60, 74, 110, 56), [["지역", "자전거", "상태", "버전"], [("A", "good"), ("B17", "good"), "HELD", "8"], ["A", "B18", "AVAILABLE", "7"], ["B", "B17", "AVAILABLE", "7"]], h=36, size=14)
f.arrow(274, 142, 396, 142, tone="good")
f.end(232); f.put("07_값으로_이어진_표")

f = Fig("진행 중인 승인만 하나로 묶어요", 270, "B17의 승인 기록에서 반납한 옛 승인은 몇 건이든 되고, 진행 중인 승인은 두 번째부터 거절되는 그림")
for i, (t, s, tone) in enumerate((("R1", "반납함", "rest"), ("R2", "반납함", "rest"), ("R3", "진행 중", "good"), ("R4", "진행 중", "bad"))): f.box(24 + i * 170, 76, 156, 58, t, sub=s, tone=tone, dashed=tone == "bad")
f.line(24, 156, 350, 156, "rest"); f.text(187, 180, "몇 건이든 괜찮음", 15, "rest", True, "middle"); f.line(364, 156, 690, 156, "bad"); f.text(527, 180, "하나뿐이라 R4는 거절", 15, "bad", True, "middle")
f.end(190); f.put("07_진행_중인_것만_하나")

f = Fig("같은 주소를 두 번 적으면 언젠가 달라져요", 270, "대여 기록마다 대여소 주소를 적은 표를, 대여 표와 대여소 표로 나눠 시청역 주소를 한곳에만 적는 그림")
f.table(24, 72, (60, 90, 110), [["대여", "대여소", "주소"], ["R1", "시청역", ("중앙로 1", "bad")], ["R2", "강변역", "강변로 9"], ["R3", "시청역", ("중앙로 1", "bad")]], h=36, size=15)
f.arrow(294, 144, 350, 144, "나눔", tone="good")
f.table(362, 72, (54, 80), [["대여", "대여소"], ["R1", "시청역"], ["R2", "강변역"], ["R3", "시청역"]], h=36, size=15); f.table(520, 72, (80, 96), [["대여소", "주소"], ["시청역", ("중앙로 1", "good")], ["강변역", "강변로 9"]], h=36, size=15)
f.end(216); f.put("07_주소를_한곳에만")

pairs("07_모름과의_비교", "오류도 없이 줄이 빠져요 (실측)", "쿠폰이 C10이 아닌 대여를 찾을 때 <>는 0건, is distinct from은 3건, 대여한 적 없는 회원을 찾을 때 not in은 0건, not exists는 1건인 결과",
      [("", "쿠폰이\nC10이 아님", "where coupon [[<> 'C10']]", "0건\n세 건이 빠짐", "bad"), ("", "쿠폰이\nC10이 아님", "where coupon [[is distinct from]] 'C10'", "3건", "good"), ("", "대여한 적\n없는 회원", "where user_id [[not in]] (select user_id from rental)", "0건", "bad"), ("", "대여한 적\n없는 회원", "where [[not exists]] (select 1 from rental r where …)", "1건", "good")],
      "", ("찾는 것", "실제 SQL", "결과"), (104, 428, 112))

f = Fig("결제가 두 건이라 30분이 두 번 더해졌어요 (실측)", 270, "R1 30분에 결제 1,000원과 500원이 이어져 두 줄이 되고, R2 10분과 합쳐 40분이어야 할 이용 시간이 70분이 되는 그림")
for i, (t, m, tone) in enumerate((("R1", "30분", "bad"), ("R2", "10분", "main"))): f.box(24, 80 + i * 98, 110, 48, t, sub=m, tone=tone)
for i, t in enumerate(("1,000원", "500원")): f.box(210, 66 + i * 50, 100, 40, t, tone="shared", size=15); f.arrow(210, 86 + i * 50, 134, 104, tone="shared")
for i, (t, tone) in enumerate((("R1 30분, 1,000원", "bad"), ("R1 30분, 500원", "bad"), ("R2 10분, 결제 없음", "main"))): f.box(376, 66 + i * 50, 186, 40, t, tone=tone, size=15)
f.arrow(322, 136, 368, 136); f.text(584, 134, "70분", 20, "bad", True); f.text(584, 160, "정답은 40분", 14, "good", True)
f.end(226); f.put("07_조인이_불린_줄")

# ---- 04 ----
f = Fig("셋이 함께 되거나, 셋 다 없던 일이 돼요", 250, "자전거 상태, 승인 기록, 다시 보낼 결과의 변경을 하나로 묶어 커밋하면 모두 남고 롤백하면 모두 사라지는 그림")
f.panel(24, 60, 260, 168, "트랜잭션", "main")
for i, t in enumerate(("자전거 상태", "승인 기록", "다시 보낼 결과")): f.box(44, 92 + i * 44, 220, 36, t, tone="main", size=15)
f.arrow(284, 106, 420, 106, "commit", tone="good"); f.box(420, 80, 276, 52, "셋 다 남음", tone="good"); f.arrow(284, 188, 420, 188, "rollback", tone="bad"); f.box(420, 162, 276, 52, "셋 다 없던 일", tone="bad")
f.end(228); f.put("07_셋이_함께")

f = Fig("되돌릴 수 없는 일과 기다리는 일은 밖에 둬요", 250, "자전거 상태, 승인 기록, 멱등 결과는 트랜잭션 안에, 외부 API 호출, 알림, 사용자 입력 기다리기는 밖에 두는 구분")
for x, t, tone, rows in ((24, "트랜잭션 안", "good", ("자전거 상태", "승인 기록", "멱등 결과")), (372, "트랜잭션 밖", "bad", ("외부 API 호출", "알림 보내기", "사용자 입력 기다리기"))):
    f.panel(x, 60, 324, 168, t, tone)
    for i, r in enumerate(rows): f.box(x + 20, 92 + i * 44, 284, 36, r, tone=tone, size=15)
f.end(228); f.put("07_안에_둘_것과_밖에_둘_것")

f = Fig("같은 트랜잭션에서 두 번 읽으면? (실측)", 250, "Read Committed는 7을 읽고 남이 바꾼 뒤 8을 읽으며, Repeatable Read는 8을 읽고 남이 9로 바꾼 뒤에도 8을 읽는 비교")
f.text(280, 74, "첫 번째", 13, "rest", anchor="middle"); f.text(430, 74, "그 사이", 13, "rest", anchor="middle"); f.text(590, 74, "두 번째", 13, "rest", anchor="middle")
for i, (n, s, a, m, b, tone) in enumerate((("Read Committed", "문장마다 새로 봄", "7", "남이 8로", "8", "shared"), ("Repeatable Read", "처음 사진을 계속 봄", "8", "남이 9로", "8", "good"))):
    y = 86 + i * 72; f.text(24, y + 20, n, 15, "plain", True); f.text(24, y + 42, s, 14, "rest"); f.box(240, y, 80, 48, a, tone="main", size=18); f.arrow(320, y + 24, 372, y + 24); f.box(372, y + 4, 116, 40, m, tone="rest", size=15); f.arrow(488, y + 24, 550, y + 24); f.box(550, y, 80, 48, b, tone=tone, size=18)
f.end(206); f.put("07_두_번_읽으면")

f = Fig("세 문장 사이에는 남이 끼어들 틈이 있어요", 240, "읽기, 판단, 쓰기로 나눈 세 문장은 사이에 틈이 있고, 조건부 갱신은 한 문장 안에서 조건 확인과 변경이 함께 일어나는 비교")
f.text(24, 102, "세 문장", 15, "bad", True); f.text(24, 180, "한 문장", 15, "good", True)
for i, t in enumerate(("읽기", "판단", "쓰기")): f.box(120 + i * 194, 76, 110, 44, t, tone="rest")
for i in range(2): f.box(236 + i * 194, 76, 72, 44, "틈", tone="bad", dashed=True, size=15)
f.box(120, 154, 498, 44, "잠근 채로 조건 확인 + 바꾸기", tone="good")
f.end(200); f.put("07_틈이_없는_한_문장")

f = Fig("갈림길을 따라 내려가 잎에서 옆으로 읽어요", 290, "뿌리에서 A, U77 갈림길로 두 번 내려가 잎에 닿고, 이어진 잎을 따라 최근 대여를 차례로 읽는 B+ 트리")
f.box(230, 62, 260, 44, "A,U500 | B,U1", tone="good", code=True); f.box(90, 136, 220, 44, "A,U77 | A,U300", tone="good", code=True); f.box(420, 136, 220, 44, "A,U800 | …", tone="rest", code=True)
f.arrow(300, 106, 210, 136, tone="good"); f.arrow(420, 106, 520, 136, tone="rest")
for i, (a, b, tone) in enumerate((("A,U77", "12-20", "good"), ("A,U77", "12-03", "good"), ("A,U300", "…", "rest"), ("A,U800", "…", "rest"))): f.box(24 + i * 170, 210, 146, 50, a, sub=b, tone=tone, code=True); f.arrow(170 + (i - 1) * 170, 235, 24 + i * 170, 235, tone="good" if i == 1 else "rest") if i else None
f.arrow(170, 180, 110, 210, tone="good"); f.text(24, 282, "잎: 진짜 정보, 순서대로 이어짐", 14, "rest")
f.end(284); f.put("07_잎에서_옆으로")

f = Fig("앞 열부터 정해져야 읽을 구간이 좁아져요", 260, "지역, 회원, 날짜 순으로 정렬된 인덱스에서 지역과 회원을 알면 좁은 구간, 지역과 날짜만 알면 B 지역 전체를 읽는 띠")
f.text(24, 80, "정렬 순서: 지역 → 회원 → 날짜", 14, "rest")
for i, (t, x, w, tone, r) in enumerate((("A 지역의 U77", 60, 8, "good", "딱 그 구간"), ("B 지역, 12월부터", 470, 116, "bad", "B 전체를 훑음"))):
    y = 96 + i * 66; f.text(24, y + 18, t, 15, "plain", True); f.bar(24, y + 26, 446, 22, "rest"); f.bar(470, y + 26, 116, 22, "rest"); f.bar(24 + x if i == 0 else 470, y + 26, w, 22, tone); f.text(600, y + 42, r, 14, tone, True)
f.text(247, 232, "A 지역", 13, "rest", anchor="middle"); f.text(528, 232, "B 지역", 13, "rest", anchor="middle")
f.end(234); f.put("07_좁아지는_구간")

f = Fig("먼저 키를 남기고, 이기면 기록하고, 한꺼번에 커밋해요", 330, "멱등 기록을 넣어 처음이면 조건부 갱신으로, 이미 있으면 저장된 결과로 가고, 갱신이 1행이면 승인과 결과를 적어 커밋, 0행이면 롤백하는 흐름")
f.box(24, 62, 230, 44, "멱등 기록 넣기", tone="main"); f.arrow(254, 84, 420, 84, "이미 있음", tone="shared"); f.box(420, 62, 276, 44, "저장된 결과", sub="내용이 다르면 KEY_REUSED", tone="shared")
f.arrow(139, 106, 139, 140, tone="good"); f.text(150, 128, "처음", 14, "good"); f.box(24, 140, 230, 44, "조건부 갱신", tone="main"); f.arrow(254, 162, 420, 162, "0행", tone="bad"); f.box(420, 140, 276, 44, "모두 롤백", sub="BIKE_UNAVAILABLE", tone="bad")
f.arrow(139, 184, 139, 218, tone="good"); f.text(150, 206, "1행", 14, "good"); f.box(24, 218, 230, 44, "승인 기록 + 결과 적기", tone="main"); f.arrow(254, 240, 420, 240, "commit", tone="good"); f.box(420, 218, 276, 44, "201 R1 HELD", tone="good")
f.end(262); f.put("07_승인_한_건의_흐름")

# ---- 05 ----
seq("07_기다렸다가_다시_확인", "뒤에 온 쪽은 기다렸다가 조건을 다시 확인해요", "세션 A가 B17 행을 잠그고 1행을 바꾸는 동안 세션 B는 기다리고, A가 커밋한 뒤 최신 값 HELD로 조건을 다시 확인해 0행이 되는 순서", ("A (U1)", "DB의 B17 행", "B (U2)"),
    (("A (U1)", "DB의 B17 행", "AVAILABLE이면 HELD로"), ("DB의 B17 행", "A (U1)", "1행", "good", "답"), ("B (U2)", "DB의 B17 행", "AVAILABLE이면 HELD로"), ("B (U2)", "B (U2)", "기다림", "shared"), ("A (U1)", "DB의 B17 행", "commit", "good"), ("DB의 B17 행", "DB의 B17 행", "지금은 HELD", "shared"), ("DB의 B17 행", "B (U2)", "0행", "bad", "답")), "", step=36)

f = Fig("남에게는 커밋한 순간 한꺼번에 보여요", 260, "승인하는 세션이 멱등 기록, 자전거 HELD 8, 승인 R1, 결과를 차례로 바꾸는 동안 다른 세션은 커밋 전까지 AVAILABLE 7만 보는 띠")
f.text(24, 100, "승인하는 쪽", 14, "plain", True); f.text(24, 182, "다른 세션", 14, "plain", True)
for i, (t, s) in enumerate((("k1", "키 기록"), ("HELD, 8", "자전거"), ("R1", "승인"), ("k1 → R1", "결과"))): f.box(130 + i * 104, 70, 96, 52, t, sub=s, tone="main", size=15)
f.box(130, 152, 408, 48, "AVAILABLE, 7", tone="rest"); f.box(560, 152, 136, 48, "HELD, 8과 R1", tone="good", size=15); f.line(549, 60, 549, 212, "good", True); f.text(549, 230, "commit", 14, "good", True, "middle", code=True)
f.end(234); f.put("07_커밋한_순간_한꺼번에")

pairs("07_세_가지_방법의_결과", "트랜잭션으로 감싸도 승인이 두 건이 돼요 (실측)", "읽고 판단한 뒤 조건 없이 바꾸면 승인 2건, 같은 코드라도 유일 인덱스가 있으면 오류, 조건부 갱신은 0행이라 승인 1건인 결과",
      [("", "읽고 판단", "select status, version from bike where …\nupdate bike set status='HELD', [[version=8]] where …", "승인 2건\n오류 없음", "bad"), ("", "같은 코드 +\n유일 인덱스", "insert into [[rental_approval]] …", "ERROR\n승인 1건", "shared"), ("", "조건부 갱신", "update bike … [[and status='AVAILABLE']];", "0행\n승인 1건", "good")],
      "", ("B의 방법", "B가 보낸 SQL", "결과"), (112, 420, 112))

pairs("07_같은_부탁_알아보기", "같은 부탁이면 기다렸다가 처음 결과를 받아요 (실측)", "겹쳐 온 같은 k1의 두 번째 insert가 기다렸다가 0행이 되고, 저장된 승인 번호 1을 읽어 같은 결과를 돌려주는 기록",
      [("", "둘째의 insert", "insert into idempotency_record …\n[[on conflict do nothing]];", "기다렸다가\n0행", "shared"), ("", "저장된 결과\n읽기", "select request, [[approval_id]]\nfrom idempotency_record …", "R1\n승인 1건", "good")],
      "", ("한 일", "실제 SQL", "결과"), (108, 430, 106))

f = Fig("같은 순간에 서로 다른 버전을 봐요 (실측)", 280, "고친 A는 새 자리의 HELD 8을, B는 옛 자리의 AVAILABLE 7을 보며 두 버전이 함께 있는 그림")
for i, (v, c, m, who, tone) in enumerate((("AVAILABLE, 7", "(0,1)", "만든 908 / 끝낸 909", "B가 봄", "rest"), ("HELD, 8", "(0,4)", "만든 909 / 끝낸 0", "A가 봄", "good"))):
    y = 72 + i * 88; f.text(24, y + 32, "옛 버전" if i == 0 else "새 버전", 15, "plain", True); f.box(110, y, 290, 60, v, sub=m, tone=tone); f.text(255, y - 6, c, 13, "rest", anchor="middle", code=True)
    f.arrow(560, y + 30, 400, y + 30, tone="main" if i == 0 else "good"); f.box(560, y + 6, 136, 48, who, tone="main" if i == 0 else "good")
f.end(222); f.put("07_두_버전이_함께")

f = Fig("표 파일에 없어도 로그에 있으면 살아나요 (실측)", 260, "R1은 커밋해 로그에만 내려가고 R2는 커밋하지 않은 채 강제 종료한 뒤, 로그를 다시 적용해 R1만 남는 순서")
for i, (t, s, tone) in enumerate((("R1 커밋", "로그에 적힘", "good"), ("R2 넣기만", "커밋 안 함", "rest"), ("강제 종료", "표 파일엔 아직", "bad"), ("다시 켬", "로그를 다시 적용", "main"), ("R1만 남음", "R2는 없던 일", "good"))): f.box(24 + i * 138, 80, 120, 62, t, sub=s, tone=tone, size=15); f.arrow(24 + i * 138 - 18, 111, 24 + i * 138, 111, tone="rest") if i else None
f.end(142); f.put("07_로그로_살아난_승인")

# ---- 06 ----
pairs("07_쉰만_줄과_다섯_줄", "같은 질문인데 읽은 양이 464배 달라요 (실측)", "인덱스 없이는 50만 줄을 읽어 3,712쪽, 복합 인덱스로는 5줄만 읽어 8쪽인 실행 계획",
      [("", "인덱스 없이", "Seq Scan on rental (actual rows=27.00 loops=1)\n  Rows Removed by Filter: [[499973]]", "3,712쪽\n50만 줄 읽음", "bad"), ("", "복합 인덱스", "Index Scan using rental_history on rental\n(actual [[rows=5.00]] loops=1)", "8쪽\n5줄만 읽음", "good")],
      "", ("방법", "실제 실행 계획", "읽은 양"), (104, 420, 120))

f = Fig("인덱스가 있어도 읽는 양은 조건이 정해요 (실측)", 330, "읽은 페이지 수가 인덱스 없음 3,712, 지역과 회원 8, 회원만 46, 지역과 날짜 1,230, 전체의 95% 3,712, 전체의 5% 3,700, 함수를 씌움 3,712인 막대")
f.bars(24, 64, [("인덱스 없음", 3712, "bad", "3,712쪽"), ("지역 + 회원", 8, "good", "8쪽"), ("회원만", 46, "good", "46쪽"), ("지역 + 날짜", 1230, "shared", "1,230쪽"), ("전체의 95%", 3712, "rest", "3,712쪽, 인덱스 안 씀"), ("전체의 5%", 3700, "shared", "3,700쪽, 인덱스 씀"), ("함수를 씌움", 3712, "bad", "3,712쪽, 못 씀")], .098, h=24, gap=10, label=120)
f.end(292); f.put("07_조건마다_읽은_쪽")

f = Fig("서로가 쥔 것을 기다리면 아무도 못 끝내요", 270, "A는 B17을 쥐고 B18을 기다리고, B는 B18을 쥐고 B17을 기다려 고리가 된 모습")
f.box(60, 76, 120, 50, "A", tone="main"); f.box(60, 176, 120, 50, "B", tone="main"); f.box(460, 76, 160, 50, "B17", tone="shared"); f.box(460, 176, 160, 50, "B18", tone="shared")
f.arrow(180, 92, 460, 92, tone="good"); f.text(320, 82, "쥐고 있음", 14, "good", anchor="middle"); f.arrow(180, 210, 460, 210, tone="good"); f.text(320, 230, "쥐고 있음", 14, "good", anchor="middle")
f.arrow(180, 114, 460, 186, tone="bad", dashed=True); f.arrow(180, 188, 460, 114, tone="bad", dashed=True); f.text(212, 156, "기다림", 14, "bad", True, "middle")
f.end(234); f.put("07_서로_기다리는_고리")

f = Fig("서로 다른 줄을 고쳤는데 규칙이 깨졌어요 (실측)", 260, "두 대가 남은 것을 각자 확인한 A와 B가 B17과 B18을 하나씩 가져가 남은 자전거가 0대가 되는 그림")
f.box(24, 114, 120, 60, "2대 남음", tone="main")
for i, (n, b) in enumerate((("A", "B17"), ("B", "B18"))): y = 72 + i * 92; f.arrow(144, 134 + i * 20, 204, y + 26); f.box(204, y, 170, 52, f"{n}: 2대니까 괜찮네", tone="rest", size=15); f.arrow(374, y + 26, 424, y + 26, tone="shared"); f.box(424, y, 104, 52, f"{b} 가져감", tone="shared", size=15); f.arrow(528, y + 26, 582, 134 + i * 20, tone="bad")
f.box(582, 114, 114, 60, "0대 남음", tone="bad")
f.end(220); f.put("07_각자는_맞는데_합치면_틀림")

f = Fig("줄은 DB 밖에 서는 편이 나아요", 270, "작은 풀은 요청이 애플리케이션에서 줄을 서고 DB는 여유가 있으며, 큰 풀은 DB 안에서 서로 자리를 바꾸느라 느려지는 비교")
for x, t, tone, out, ins in ((24, "작은 풀", "good", 8, 4), (372, "너무 큰 풀", "bad", 0, 16)):
    f.panel(x, 60, 324, 170, t, tone); f.text(x + 80, 104, "서버에서 기다림", 13, "rest", anchor="middle"); f.text(x + 240, 104, "DB 안", 13, "rest", anchor="middle"); f.box(x + 168, 114, 144, 98, "", tone="rest")
    for i in range(out): f.bar(x + 20 + i % 4 * 32, 126 + i // 4 * 32, 24, 24, "main")
    for i in range(ins): f.bar(x + 180 + i % 4 * 32, (150 if ins == 4 else 120) + i // 4 * 22, 24, 18, "good" if ins == 4 else "bad")
f.end(230); f.put("07_줄은_DB_밖에")

f = Fig("같은 이름이라도 DB마다 다르게 움직여요", 250, "Repeatable Read에서 남이 먼저 고친 줄을 고치면 PostgreSQL은 오류, MySQL은 조용히 적용하고, 조건부 갱신은 둘 다 통하는 표")
f.table(24, 64, (260, 206, 206), [["하는 일", "PostgreSQL 18", "MySQL 8.4"], ["남이 먼저 고친 줄 고치기", ("오류", "shared"), ("조용히 덮어씀", "bad")], ["조건부 갱신 + 행 수 확인", ("한 명만 이김", "good"), ("한 명만 이김", "good")]], h=44, size=15)
f.text(24, 220, "Repeatable Read일 때", 14, "rest")
f.end(222); f.put("07_DB마다_다른_동작")

# ---- 08 10 ----
f = Fig("네 시험 모두 어긋난 줄이 0건이에요 (실측)", 270, "정상 승인은 201 R1, 응답 유실은 저장된 201 R1, 다른 요청에 같은 키는 409 KEY_REUSED, 저장 중 고장은 롤백 뒤 AVAILABLE 7인 결과 표")
f.table(24, 64, (190, 230, 140, 112), [["시험", "응답", "B17", "승인"], ["정상 승인", ("201 R1", "good"), "HELD, 8", "1건"], ["응답 유실", ("201 R1 (저장된 결과)", "good"), "HELD, 8", "1건"], ["다른 요청에 같은 키", ("409 KEY_REUSED", "shared"), "HELD, 8", "1건"], ["저장 중 고장", ("롤백", "bad"), "AVAILABLE, 7", "0건"]], h=38, size=15)
f.end(254); f.put("07_네_시험의_결과")

f = Fig("인덱스 네 개면 넣기가 15배 느려져요 (실측)", 200, "20만 건을 넣는 데 인덱스가 없으면 0.17초, 네 개면 2.54초인 막대")
f.bars(24, 66, [("인덱스 0개", .17, "good", "0.17초"), ("인덱스 4개", 2.54, "bad", "2.54초")], 170, h=34, gap=14, label=120)
f.end(148); f.put("07_인덱스가_늘린_쓰기")

f = Fig("읽기는 되는데 쓰기만 멈췄다면 잠금부터 봐요", 270, "트랜잭션을 9분째 열어 둔 세션이 자전거 줄을 쥐고 있어 승인들은 기다리고, 지도 조회는 옛 버전을 읽어 지나가는 그림")
f.box(24, 72, 210, 56, "열어 둔 트랜잭션", sub="9분째 아무 일도 안 함", tone="bad"); f.arrow(234, 100, 310, 122, tone="bad"); f.box(310, 100, 120, 56, "B17 행", sub="잠김", tone="shared")
for i in range(3): f.box(520, 66 + i * 40, 176, 34, "승인: 기다림", tone="rest", size=14); f.arrow(520, 83 + i * 40, 430, 118 + i * 10, tone="rest", dashed=True)
f.box(310, 196, 120, 44, "옛 버전", tone="good"); f.box(520, 196, 176, 44, "지도 조회: 됨", tone="good", size=15); f.arrow(520, 218, 430, 218, tone="good")
f.end(240); f.put("07_열어_둔_트랜잭션")
