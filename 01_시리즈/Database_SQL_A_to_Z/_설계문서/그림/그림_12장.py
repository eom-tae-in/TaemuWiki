"""12장의 그림. 값은 _실습/results/12.*.json 에서 읽어요"""
from 공통 import Fig, 결과

# ── 대표: 같은 답, 다른 길 ────────────────────────────────────
a, b = 결과('12-07'); assert [int(x) for x in a[1:]] == [8, 8, 3] and [int(x) for x in b[1:]] == [8, 3, 3]
f = Fig('답은 같은데 이어야 할 줄이 달라요', 900, '먼저 이으면 대여 8줄을 모두 대여소와 이은 뒤 3줄만 남기고, 먼저 거르면 3줄만 이어서 같은 3줄을 내는 비교')
def pile(x, y, n, tone, size=16): [f.box(x + (i % 4) * (size + 4), y + (i // 4) * (size + 4), size, size, '', tone=tone) for i in range(n)]
for x, h in ((166, '읽은 대여'), (350, '대여소와 이은 줄'), (560, '답')): f.head(x, 80, h)
for y, t, r, tone in ((96, '먼저 잇기', a, 'bad'), (162, '먼저 거르기', b, 'good')):
    f.text(24, y + 25, t, 15, tone, True); pile(166, y, int(r[1]), 'plain'); pile(350, y, int(r[2]), tone); pile(560, y, int(r[3]), 'main')
    for x, n, tt in ((252, r[1], 'rest'), (436, r[2], tone), (640, r[3], 'main')): f.text(x, y + 25, f'{n}줄', 16, tt, True)
    f.arrow(300, y + 19, 344, y + 19); f.arrow(490, y + 19, 552, y + 19)
f.end(220)
f.save('DB-12_같은_답_다른_줄_수')

# ── 12.1~2 단계와 오류 ────────────────────────────────────────
f = Fig('틀린 곳마다 멈추는 자리가 달라요', 900, '연결, 구문, 이름과 타입, 재작성, 최적화, 실행, 전송의 일곱 걸음에서 SELEC은 구문, 없는 테이블은 이름 확인, 가람역을 숫자로 바꾸기는 실행에서 멈추는 그림')
for i, (t, tone) in enumerate((('연결', 'plain'), ('구문 분석', 'main'), ('이름과 타입', 'main'), ('재작성', 'plain'), ('최적화', 'plain'), ('실행', 'main'), ('전송', 'plain'))):
    x = 24 + i * 97; f.box(x, 72, 84, 42, t, tone=tone, size=13.5); (f.line(x + 84, 93, x + 97, 93) if i < 6 else None)
for i, c, w in ((1, 'SELEC', 84), (2, 'no_such_table', 110), (5, "'가람역'을 숫자로", 126)):
    x = 24 + i * 97 + 42; f.arrow(x, 152, x, 118, tone='bad'); f.text(x, 172, c, 14, 'bad', True, 'middle')
f.end(188)
f.save('DB-12_어디서_멈추나')

# ── 12.3 뷰 펼치기 ────────────────────────────────────────────
f = Fig('뷰의 조건과 바깥 조건이 한데 합쳐져요', 900, '뷰 closed_a의 조건 두 개와 바깥 조건 fee_krw 800 초과가 합쳐져 rental을 바로 읽는 그림')
f.box(24, 72, 250, 40, 'fee_krw > 800', sub='', tone='main'); f.panel(24, 124, 250, 100, '뷰 closed_a', 'shared')
f.text(149, 178, "tenant_id = 'A'", 14.5, 'shared', True, 'middle'); f.text(149, 205, "ride_state = 'CLOSED'", 14.5, 'shared', True, 'middle')
f.arrow(282, 148, 382, 148, '펼치기'); f.panel(390, 72, 306, 152, 'rental', 'good')
for i, (t, tone) in enumerate((("tenant_id = 'A'", 'shared'), ("ride_state = 'CLOSED'", 'shared'), ('fee_krw > 800', 'main'))): f.box(406, 106 + i * 37, 274, 31, t, tone=tone, size=14)
f.end(238)
f.save('DB-12_뷰가_펼쳐져요')

# ── 12.5 두 경로 ──────────────────────────────────────────────
f = Fig('어느 표부터 읽느냐로 일이 달라져요', 900, '대여부터 읽으면 7건을 읽어 3건만 대여소를 찾고 정렬이 필요 없지만, 대여소부터 읽으면 4곳마다 대여를 찾고 마지막에 정렬이 필요한 비교')
for y, t, tone, xs in ((74, '대여부터', 'good', (('A의 대여', '7건, 번호 순'), ('900원 이상', '3건'), ('대여소 찾기', '3번'), ('정렬', '필요 없음'))), (148, '대여소부터', 'bad', (('A의 대여소', '4곳'), ('대여 찾기', '4번'), ('900원 이상', '3건'), ('정렬', '필요')))):
    f.text(24, y + 32, t, 15, tone, True)
    for i, (h, s) in enumerate(xs):
        x = 128 + i * 146; f.box(x, y, 124, 54, h, sub=s, tone=tone if i == 3 else 'plain', dashed=(i == 3 and tone == 'good')); (f.arrow(x + 126, y + 27, x + 144, y + 27) if i < 3 else None)
f.end(218)
f.save('DB-12_두_갈래_경로')

# ── 12.6 몇 번 부탁했나 ───────────────────────────────────────
키 = {r[0]: int(r[1]) for r in 결과('12-10', n=1)}; 훑기 = {r[0]: int(r[1]) for r in 결과('12-10', n=3)}
assert 키['Handler_read_key'] == 1 and 키['Handler_read_rnd_next'] == 0 and 훑기['Handler_read_rnd_next'] == 9
f = Fig('답의 줄 수와 읽은 줄 수는 달라요', 900, '기본키로 R03을 찾을 때는 한 번만 부탁하고, 인덱스 없는 요금 조건은 여덟 줄과 끝 확인까지 아홉 번 부탁하는 비교')
f.text(24, 98, '기본키로 찾기', 15, 'good', True); f.box(190, 76, 44, 34, 'R03', tone='good', size=13); f.text(636, 98, '1번', 17, 'good', True)
f.text(24, 152, '요금 조건으로', 15, 'bad', True)
for i in range(9): f.box(190 + i * 48, 130, 44, 34, '끝' if i == 8 else str(i + 1), tone='rest' if i == 8 else 'bad', size=13, dashed=i == 8)
f.text(636, 152, '9번', 17, 'bad', True)
f.end(180)
f.save('DB-12_몇_번_부탁했나')

# ── 12.7 준비된 문장 ──────────────────────────────────────────
f = Fig('문장은 한 번, 값은 여러 번 보내요', 900, '값 자리를 비운 문장을 한 번 준비해 두고 A S1, A S2 값만 바꿔 실행해 네 줄과 두 줄을 받는 그림')
f.box(24, 92, 250, 62, '준비된 문장', sub='tenant_id = $1, station_id = $2', tone='main')
for y, v, n in ((72, "'A', 'S1'", 4), (132, "'A', 'S2'", 2)): f.arrow(410, y + 21, 278, y + (36 if y < 100 else 6), tone='shared'); f.box(414, y, 120, 42, v, tone='shared'); f.arrow(538, y + 21, 592, y + 21, tone='good'); f.text(602, y + 27, f'{n}줄', 17, 'good', True)
f.end(190)
f.save('DB-12_문장과_값')

# ── 12.8 쓴 순서와 실제 순서 ──────────────────────────────────
f = Fig("'abc'를 거르기 전에 숫자로 바꿨어요", 900, "txt, abc 줄을 kind로 먼저 거르면 버려져서 안전하지만, 실제로는 숫자 변환이 먼저 와서 오류가 난 비교")
for y, t, tone, xs in ((74, '기대한 순서', 'good', (('숫자 종류인가?', '아니요'), ('버림', ''))), (142, '실제 순서', 'bad', (('숫자로 바꾸기', "'abc'"), ('오류', '')))):
    f.text(24, y + 29, t, 15, tone, True); f.row(140, y + 4, (60, 60), ('txt', 'abc'), h=38, size=15); f.arrow(264, y + 23, 312, y + 23)
    f.box(316, y, 170, 46, xs[0][0], sub=xs[0][1], tone='main'); f.arrow(490, y + 23, 542, y + 23, tone=tone); f.box(546, y, 110, 46, xs[1][0], tone=tone)
f.end(206)
f.save('DB-12_기대한_순서와_실제')
