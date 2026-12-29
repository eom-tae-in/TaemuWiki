"""6부(20~23장)의 그림. 값은 _실습/기록/mysql/20-*.txt ~ 23-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

# ---------------------------------------------------------------- 20장
@figure('jpa-20-1_번호만_아는_대역')
def f():
    f = Figure('모르는 것을 물을 때만 DB에 가요', 226, '프록시에게 getId를 물으면 이미 아는 A/S1을 바로 답하고, getNameKo를 물으면 DB에 SELECT를 보내 가람역을 읽어 오는 그림')
    f.panel(210, 56, 250, 160, '대여소 프록시', 'main')
    for y, q, a, t in ((92, 'getId()', 'A/S1', 'good'), (156, 'getNameKo()', '몰라요', 'now')):
        f.box(24, y, 140, 48, q, size=15); f.arrow(164, y + 24, 224, y + 24, tone=t); f.box(226, y, 218, 48, a, tone=t, size=16)
    f.arrow(444, 180, 566, 180, 'SELECT', tone='now'); f.box(568, 156, 128, 48, 'DB: 가람역', size=15); f.h = 226
    return f

@figure('jpa-20-2_네_번_물었어요')
def f():
    f = Figure('이름을 처음 물은 줄에서 한 번', 256, 'getStation과 getId에서는 추가 SELECT가 없고, 처음 getNameKo를 부를 때 한 번 나가고, 다시 부르면 없는 표')
    table(f, 24, 60, [('물은 것', 252), ('추가 SELECT', 160), ('프록시가 아는 것', 260)], [
        ('getStation()', '0', 'A/S1'), ('getId()', '0', 'A/S1'), ('getNameKo()', '1', 'A/S1, 가람역'), ('getNameKo() 다시', '0', 'A/S1, 가람역')],
        tones={(2, 1): 'now', (2, 2): 'now'}, h=40)
    f.h = 254
    return f

@figure('jpa-20-3_하나와_전부')
def f():
    f = Figure('한 번에 읽어 오는 양이 달라요', 222, '대여 R01에서 대여소 이름을 물으면 대여소 한 행을 읽고, 대여 R02에서 결제 목록의 size를 물으면 결제 세 행을 모두 읽는 그림')
    for y, r, q, ts in ((62, 'R01', 'getStation().getNameKo()', ('가람역',)), (142, 'R02', 'getAttempts().size()', ('P01', 'P02', 'P03'))):
        f.box(24, y, 78, 60, r, size=16); f.arrow(102, y + 30, 384, y + 30); f.text(243, y + 20, q, 14, 'plain', True, 'middle')
        for i, t in enumerate(ts): f.box(386 + i * 105, y, 98, 60, t, tone='good' if len(ts) == 1 else 'now', size=16)
    f.h = 216
    return f

@figure('jpa-20-4_세션이_닫힌_뒤')
def f():
    f = Figure('세션이 닫힌 뒤에 물으면', 226, '세션이 닫힌 뒤 대여소 번호는 답할 수 있지만 대여소 이름과 결제 목록은 LazyInitializationException이 나는 표')
    table(f, 24, 60, [('물은 것', 332), ('결과', 340)], [
        ('getStation().getId()', 'A/S1'), ('getStation().getNameKo()', '× 예외'), ('getAttempts().size()', '× 예외')],
        tones={(0, 1): 'good', (1, 1): 'bad', (2, 1): 'bad'}, h=44)
    f.h = 226
    return f

@figure('jpa-20-5_껍데기와_원본')
def f():
    f = Figure('초기화한 뒤에도 껍데기의 필드는 비어 있어요', 206, '프록시의 name 필드를 직접 읽으면 null이고, getName 메서드를 부르면 프록시 안의 원본에서 정문을 돌려주는 그림')
    f.panel(236, 58, 460, 136, '프록시', 'main'); f.box(256, 96, 150, 40, 'name = null', tone='bad', size=15); f.box(520, 112, 158, 60, 'name = 정문', sub='원본 Dock', tone='good', size=15)
    f.box(24, 96, 150, 40, 'dock.name', tone='bad', size=15); f.arrow(174, 116, 254, 116, tone='bad')
    f.box(24, 146, 150, 40, 'dock.getName()', tone='good', size=15); f.arrow(174, 166, 518, 152, tone='good'); f.h = 206
    return f

@figure('jpa-20-6_EAGER의_두_얼굴')
def f():
    f = Figure('같은 EAGER인데 쿼리 수가 달라요', 214, 'EAGER 연관이 있을 때 find는 조인으로 한 번, JPQL은 대여 목록 한 번에 대여소 세 번을 더해 네 번 나가는 그림')
    for y, t, ps, n, c in ((62, 'find', (('대여 + 대여소', 'join', 424),), '1번', 'good'), (138, 'JPQL', (('대여', '4건', 100), ('대여소', '1', 100), ('대여소', '2', 100), ('대여소', '3', 100)), '4번', 'bad')):
        f.text(24, y + 36, t, 16, c, True); x = 108
        for k, (a, b, w) in enumerate(ps): f.box(x, y, w, 58, a, sub=b, tone='main' if k == 0 else 'bad', size=15); x += w + 8
        f.arrow(534, y + 29, 580, y + 29, tone=c); f.box(582, y, 114, 58, n, tone=c, size=18)
    f.h = 208
    return f

# ---------------------------------------------------------------- 21장
@figure('jpa-21-1_모이는_쪽과_안_모이는_쪽')
def f():
    f = Figure('대여소는 모이고, 결제는 모이지 않아요', 330, '대여 네 건의 대여소는 도서관과 가람역 두 곳으로 모여 조회 두 번이고, 결제 목록은 대여마다 따로라 조회 네 번이며, 목록까지 더하면 일곱 번인 그림')
    for x, w, t, tone in ((24, 170, '대여소 2번', 'good'), (270, 170, '목록 1번', 'main'), (516, 180, '결제 4번', 'now')): f.text(x + w / 2, 74, t, 15, tone, True, 'middle')
    for i, (r, p) in enumerate((('R05', '0건'), ('R04', '1건'), ('R03', '1건'), ('R02', '3건'))):
        y = 88 + i * 58; f.box(270, y, 170, 46, r, tone='main', size=16); f.box(516, y, 180, 46, p, tone='now', size=16); f.arrow(440, y + 23, 514, y + 23, tone='now'); f.arrow(270, y + 23, 196, (140, 256)[i // 2], tone='good')
    for y, t in ((111, '도서관'), (227, '가람역')): f.box(24, y, 170, 58, t, tone='good', size=16)
    f.h = 326
    return f

@figure('jpa-21-2_대여소의_수만_바꿔요')
def f():
    f = Figure('대여는 모두 네 건이에요', 254, '대여 네 건이 가리키는 대여소가 한 곳이면 쿼리 두 번, 두 곳이면 세 번, 네 곳이면 다섯 번인 그림')
    for i, (n, q) in enumerate(((1, '2번'), (2, '3번'), (4, '5번'))):
        y = 60 + i * 62; f.text(24, y + 31, f'대여소 {n}곳', 15, 'plain', True); f.box(128, y, 92, 50, '목록', tone='main', size=15)
        for k in range(n): f.box(228 + k * 86, y, 80, 50, '대여소', tone='now', size=15)
        f.arrow(574, y + 25, 602, y + 25); f.box(604, y, 92, 50, q, tone='good' if n == 1 else 'plain', size=17)
    f.h = 246
    return f

@figure('jpa-21-3_캐시가_모르는_것')
def f():
    f = Figure('두 번째 요청은 DB에 묻지 않아요', 206, '첫 요청은 DB에서 가람역을 읽어 2차 캐시에 넣고, 다른 프로그램이 DB를 중앙역으로 바꿔도 다음 요청은 캐시의 가람역을 받는 그림')
    f.box(24, 62, 200, 126, '중앙역', sub='DB', tone='plain', size=18); f.box(300, 62, 180, 126, '가람역', sub='2차 캐시', tone='now', size=18); f.box(556, 62, 140, 126, '가람역', sub='다음 요청', tone='bad', size=18)
    f.arrow(480, 125, 554, 125, tone='bad'); f.text(262, 118, '바뀐 줄', 14, 'bad', True, 'middle'); f.text(262, 140, '몰라요', 14, 'bad', True, 'middle'); f.h = 204
    return f

@figure('jpa-21-4_서로_다른_숫자')
def f():
    f = Figure('같은 화면을 두 숫자로 세면', 206, 'getPrepareStatementCount는 7이고 getQueryExecutionCount는 JPQL을 실행한 1만 세는 그림')
    for y, t, n, tone in ((62, 'getPrepareStatementCount', 7, 'good'), (134, 'getQueryExecutionCount', 1, 'bad')):
        f.text(24, y + 32, t, 14, 'plain', True)
        for i in range(7): f.box(236 + i * 55, y, 49, 52, '목록' if i == 0 else '추가', tone='main' if i == 0 else 'now', size=13) if i < n else f.empty(236 + i * 55, y, 49, 52, '')
        f.text(696, y + 34, str(n), 20, tone, True, 'end')
    f.h = 198
    return f

# ---------------------------------------------------------------- 22장
@figure('jpa-22-1_곱하기와_더하기')
def f():
    f = Figure('대여 20건에 결제 20건씩, 사진 20장씩', 216, '컬렉션 둘을 한 번에 조인하면 20 곱하기 20 곱하기 20으로 8000행, 세 번으로 나누면 20 더하기 400 더하기 400으로 820행인 그림')
    for y, t, s, w, n, tone in ((62, '쿼리 1번', '20 × 20 × 20', 420, '8,000행', 'bad'), (140, '쿼리 3번', '20 + 400 + 400', 43, '820행', 'good')):
        f.text(24, y + 26, t, 16, tone, True); f.text(24, y + 48, s, 14, 'rest'); f.box(166, y, w, 58, '', tone=tone); f.text(176 + w, y + 36, n, 18, tone, True)
    f.h = 212
    return f

@figure('jpa-22-2_여섯_행이_네_건으로')
def f():
    f = Figure('R02가 결제 수만큼 반복돼요', 278, '대여 네 건과 결제를 조인한 SQL 결과는 여섯 행이고 R02가 세 번 반복되며, Hibernate가 이것을 대여 객체 네 개로 접는 그림')
    table(f, 24, 60, [('대여', 90), ('대여소', 110), ('결제', 170)], [
        ('R05', '도서관', '없음'), ('R04', '도서관', 'P05'), ('R03', '가람역', 'P04'), ('R02', '가람역', 'P01'), ('R02', '가람역', 'P02'), ('R02', '가람역', 'P03')],
        tones={(3, 0): 'now', (3, 1): 'now', (4, 0): 'bad', (4, 1): 'bad', (5, 0): 'bad', (5, 1): 'bad'}, h=30)
    f.arrow(394, 163, 506, 163, tone='main'); f.text(450, 150, 'Hibernate', 14, 'main', True, 'middle')
    for i, t in enumerate(('R05', 'R04', 'R03', 'R02')): f.box(508, 74 + i * 48, 188, 40, t, tone='main', size=15)
    f.h = 278
    return f

@figure('jpa-22-3_목록에서_사라진_대여')
def f():
    f = Figure('R05에는 결제가 없어요', 206, 'left join fetch는 R05를 포함한 네 건, join fetch는 R05가 빠진 세 건을 돌려주는 그림')
    for y, t, tone in ((62, 'left join fetch', 'good'), (134, 'join fetch', 'bad')):
        f.text(24, y + 32, t, 15, tone, True)
        for i, r in enumerate(('R05', 'R04', 'R03', 'R02')):
            if i == 0 and tone == 'bad': f.empty(176, y, 122, 52, '사라짐')
            else: f.box(176 + i * 133, y, 122, 52, r, size=16)
    f.h = 200
    return f

@figure('jpa-22-4_일부만_담긴_목록')
def f():
    f = Figure('R02의 결제 목록', 216, 'DB에는 실패 한 건과 성공 두 건이 있는데, 성공만 고른 fetch join으로 읽은 객체의 목록에는 두 건만 있어 다른 코드가 실패 0건이라고 믿는 그림')
    f.text(24, 74, 'DB', 15, 'plain', True); f.text(300, 74, '1차 캐시의 R02', 15, 'plain', True); f.text(566, 74, '다른 코드', 15, 'plain', True)
    for i, (p, s) in enumerate((('P01', '실패'), ('P02', '성공'), ('P03', '성공'))):
        y = 84 + i * 42; f.box(24, y, 170, 36, f'{p} {s}', tone='bad' if i == 0 else 'plain', size=15)
        f.empty(300, y, 170, 36, '') if i == 0 else f.box(300, y, 170, 36, f'{p} {s}', size=15)
        if i: f.arrow(194, y + 18, 298, y + 18)
    f.arrow(470, 144, 564, 144, tone='bad'); f.box(566, 112, 130, 64, '실패 0건', tone='bad', size=17); f.h = 216
    return f

@figure('jpa-22-5_지도에_브랜드만_적으면')
def f():
    f = Figure('지도에는 브랜드만 적었어요', 226, 'fetchgraph는 브랜드만 읽고 EAGER인 구역은 읽지 않으며, loadgraph는 둘 다 읽고, 지도가 없으면 EAGER인 구역만 읽는 표')
    table(f, 24, 60, [('넘긴 방법', 212), ('브랜드 (LAZY)', 230), ('구역 (EAGER)', 230)], [
        ('지도 없음', '안 읽음', '읽음'), ('fetchgraph', '읽음', '안 읽음'), ('loadgraph', '읽음', '읽음')],
        tones={(1, 1): 'good', (2, 1): 'good', (1, 2): 'now'}, h=44)
    f.h = 226
    return f

@figure('jpa-22-6_기다리는_것도_함께')
def f():
    f = Figure('1번의 결제를 물었는데', 190, '1번 대여의 결제를 물으면 기다리던 2번과 3번의 번호까지 모아 IN 조건의 SELECT 한 번으로 세 대여의 결제를 모두 읽는 그림')
    for i, t in enumerate(('대여 1', '대여 2', '대여 3')):
        y = 60 + i * 42; f.box(24, y, 130, 36, t, tone='main' if i == 0 else 'plain', size=15); f.arrow(154, y + 18, 252, 120, tone='main' if i == 0 else 'rest')
    f.box(254, 90, 236, 60, 'ride_id in (1, 2, 3)', sub='SELECT 1번', tone='good', size=15); f.arrow(490, 120, 544, 120, tone='good'); f.box(546, 90, 150, 60, '세 건의 결제', size=15); f.h = 190
    return f

@figure('jpa-22-7_세_건이_열두_개로')
def f():
    f = Figure('결제 3건과 사진 4장을 함께 조인하면', 236, '결제 3건과 사진 4장이 짝지어져 12행이 되고, 사진 집합은 4장으로 접히지만 결제 목록은 12개가 되는 그림')
    for c in range(4): f.text(176 + c * 70, 78, f'사진 {c + 1}', 13, 'rest', False, 'middle')
    for r in range(3):
        f.text(24, 113 + r * 46, f'결제 {r + 1}', 14, 'plain', True)
        for c in range(4): f.box(144 + c * 70, 88 + r * 46, 64, 38, str(r * 4 + c + 1), tone='plain' if c == 0 else 'bad', size=14)
    f.arrow(424, 153, 474, 118, tone='bad'); f.arrow(424, 153, 474, 192, tone='good'); f.box(476, 86, 220, 64, '결제 List: 12개', tone='bad', size=17); f.box(476, 160, 220, 64, '사진 Set: 4개', tone='good', size=17); f.h = 236
    return f

# ---------------------------------------------------------------- 23장
@figure('jpa-23-1_경계에_걸린_같은_시각')
def f():
    f = Figure('R04 다음을 찾아요', 290, 'R04와 R03은 시각이 같아서 시각만으로 다음을 찾으면 R03을 건너뛰고 R02가 나오고, 시각과 번호로 찾으면 R03과 R02가 나오는 그림')
    f.panel(24, 54, 332, 106, '1쪽', 'rest'); f.panel(364, 54, 332, 106, '2쪽', 'rest')
    for i, (r, t) in enumerate((('R05', '23:59:59'), ('R04', '09:00:00'), ('R03', '09:00:00'), ('R02', '00:00:00'))):
        f.box(36 + i * 160 + (i > 1) * 20, 94, 148, 54, r, sub=t, tone='now' if i in (1, 2) else 'plain', size=16)
    for y, t, tone in ((174, '커서: 시각', 'bad'), (228, '커서: 시각 + 번호', 'good')):
        f.text(196, y + 28, t, 15, tone, True)
        f.empty(376, y, 148, 44, '빠짐') if tone == 'bad' else f.box(376, y, 148, 44, 'R03', tone='good', size=16)
        f.box(536, y, 148, 44, 'R02', size=16)
    f.h = 284
    return f

@figure('jpa-23-2_다음이_있는지_아는_법')
def f():
    f = Figure('두 건짜리 쪽을 읽을 때', 206, 'Page는 두 건을 읽고 count 쿼리를 한 번 더 보내고, Slice는 한 건을 더 읽어 다음이 있는지만 아는 그림')
    for y, t in ((62, 'Page'), (134, 'Slice')):
        f.text(24, y + 32, t, 16, 'plain', True)
        for i, r in enumerate(('R05', 'R04')): f.box(110 + i * 108, y, 100, 52, r, tone='main', size=15)
    f.box(326, 62, 200, 52, 'count(*)', sub='쿼리 한 번 더', tone='now', size=15); f.arrow(526, 88, 558, 88); f.box(560, 62, 136, 52, '전체 4건', size=15)
    f.box(326, 134, 200, 52, 'R03', sub='한 건 더 읽고 버려요', tone='rest', dashed=True, size=15); f.arrow(526, 160, 558, 160); f.box(560, 134, 136, 52, '다음 있음', size=15); f.h = 200
    return f

@figure('jpa-23-3_괄호가_없으면')
def f():
    f = Figure('and가 or보다 먼저 묶여요', 214, '괄호가 없으면 지역 조건은 앞 묶음에만 있고, or 뒤의 묶음에는 지역 조건이 없어 B 지역의 R01이 통과하는 그림')
    f.panel(24, 58, 312, 74, '', 'good'); f.panel(384, 58, 312, 74, '', 'bad'); f.text(360, 101, 'or', 16, 'plain', True, 'middle')
    f.box(36, 72, 132, 46, "지역 = 'A'", tone='good', size=15); f.box(180, 72, 144, 46, '시각 < :t', size=15); f.box(396, 72, 138, 46, '시각 = :t', size=15); f.box(546, 72, 138, 46, '번호 < :id', size=15)
    f.arrow(180, 132, 180, 160, tone='good'); f.arrow(540, 132, 540, 160, tone='bad'); f.box(100, 162, 160, 42, 'A만', tone='good', size=16); f.box(460, 162, 160, 42, 'B/R01도 통과', tone='bad', size=16); f.h = 214
    return f

@figure('jpa-23-4_앞에_새_대여가_들어오면')
def f():
    f = Figure('1쪽을 읽은 뒤 R09가 맨 앞에 들어왔어요', 264, '새 대여 R09가 앞에 들어온 뒤 offset 2로 읽은 2쪽은 R04를 다시 보여 주고, 커서로 읽은 2쪽은 R03과 R02를 보여 주는 그림')
    for i, r in enumerate(('R09', 'R05', 'R04', 'R03', 'R02')): f.box(120 + i * 117, 62, 108, 48, r, tone='now' if i == 0 else 'plain', size=16)
    for y, t, s, ok in ((128, 'offset 2', 2, False), (192, '커서', 3, True)):
        f.text(24, y + 31, t, 15, 'good' if ok else 'bad', True)
        for k in range(2):
            r = ('R04', 'R03', 'R02')[s - 2 + k]; f.box(120 + (s + k) * 117, y, 108, 48, r, sub='또 나왔어요' if r == 'R04' else '', tone='bad' if r == 'R04' else 'good', size=15)
    f.h = 254
    return f

@figure('jpa-23-5_어디서_자르나')
def f():
    f = Figure('대여 두 건을 언제 자를까요?', 226, '대여를 DB에서 먼저 두 건으로 자르고 결제를 붙이면 2행을 읽고, 결제를 붙인 6행을 모두 읽은 뒤 메모리에서 자르면 6행을 읽는 그림')
    for y, ps, n, c in ((62, (('대여 4건', '', 'plain'), ('두 건만', 'DB의 limit', 'good'), ('결제 붙이기', '', 'plain')), '2행', 'good'), (142, (('대여 4건', '', 'plain'), ('결제 붙이기', '', 'plain'), ('두 건만', '메모리에서', 'bad')), '6행', 'bad')):
        for i, (t, s, tone) in enumerate(ps):
            x = 24 + i * 178; f.box(x, y, 146, 60, t, sub=s, tone=tone, size=15)
            f.arrow(x + 146, y + 30, x + 176, y + 30)
        f.box(558, y, 138, 60, n, sub='읽은 행', tone=c, size=18)
    f.h = 216
    return f

@figure('jpa-23-6_번호_먼저_상세는_나중')
def f():
    f = Figure('2쪽을 두 번에 나눠 읽어요', 176, '번호만 두 건으로 나눠 읽은 다음 그 번호와 지역으로 대여와 결제를 모두 읽고 번호의 순서로 되돌리는 그림')
    for i, (t, s, tone) in enumerate((('R03, R02', '번호만, limit', 'main'), ('대여 + 결제 전부', '지역 + in (…)', 'plain'), ('R03, R02', '순서 되돌리기', 'good'))):
        x = (24, 252, 510)[i]; w = (186, 216, 186)[i]; f.box(x, 66, w, 84, t, sub=s, tone=tone, size=17)
        if i: f.arrow(x - 42, 108, x - 2, 108)
    f.h = 166
    return f

@figure('jpa-23-7_두_쿼리_사이에')
def f():
    f = Figure('번호를 읽은 뒤 R05가 지워지면', 206, '먼저 번호 R05와 R04를 읽은 뒤 R05가 지워지면, 상세를 읽을 때 MySQL의 기본 격리에서는 두 건, PostgreSQL의 기본 격리에서는 한 건이 나오는 그림')
    for y, d, l, two in ((62, 'MySQL', 'REPEATABLE READ', True), (134, 'PostgreSQL', 'READ COMMITTED', False)):
        f.box(24, y, 220, 56, d, sub=l, size=16); f.arrow(244, y + 28, 298, y + 28)
        f.box(300, y, 190, 56, 'R05', tone='good', size=16) if two else f.empty(300, y, 190, 56, '없음')
        f.box(506, y, 190, 56, 'R04', tone='good', size=16)
    f.h = 206
    return f

@figure('jpa-23-8_단건은_조인_컬렉션은_배치')
def f():
    f = Figure('행이 늘지 않는 것만 조인해요', 176, '대여와 대여소를 조인해 두 건으로 자르고, 결제는 그다음 배치 쿼리 한 번으로 읽는 그림')
    f.box(24, 66, 280, 84, '대여 + 대여소', sub='join, limit 2', tone='main', size=17); f.arrow(304, 108, 408, 108, 'R05, R04'); f.box(410, 66, 286, 84, '두 대여의 결제', sub='배치로 1번', tone='good', size=17); f.h = 166
    return f
