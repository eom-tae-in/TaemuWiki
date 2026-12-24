"""4부(12~15장)의 그림. 값은 _실습/기록/db/의 실행 결과에서 옮겼어요."""
from cc_fig import Figure, bar, figure, lane, mark, obj, pairs, race, record, state, table

import re

def part(name, head):
    """기록에서 [DB · 격리 수준] 한 덩어리를 읽어요."""
    return re.search(rf'^\[{re.escape(head)}\]\n((?:  .*\n?)*)', record('db/' + name), re.M)[1]
def last(name, head): return part(name, head).rstrip('\n').split('→')[-1].strip()

# ---- 12장 ----
@figure('cc-12-1_묶었는데_둘_다_승인')
def f():
    return race('저마다 트랜잭션으로 묶었는데 승인이 두 건이에요', slots=5, now=4, desc='두 요청이 각자의 트랜잭션에서 사용 가능을 읽고, B는 A의 잠금을 기다렸다가 자전거를 다시 바꾸고 승인을 넣어 승인이 두 건이 되는 시간표',
        rows=[lane('요청 A', (0, '읽기', '사용 가능·7', 'main', 'r'), (2, 'UPDATE', '승인 R1, 커밋', 'main', 'w')),
              state('자전거 B17', (0, 3, '사용 가능·7', 'plain'), (3, 5, '사용 불가·8', 'rest')),
              lane('요청 B', (1, '읽기', '사용 가능·7', 'main', 'r^'), (2, '잠금 기다림', '', None, '', 2), (4, 'UPDATE', '승인 R2, 커밋', 'bad', 'w^'))])

@figure('cc-12-2_한쪽만_남은_변경')
def f():
    f = Figure('두 문장 사이에서 서버가 꺼졌어요', 226, '자동 커밋이면 자전거만 사용 불가로 남고 승인이 없으며, 한 트랜잭션이면 둘 다 없던 일이 되는 비교')
    for x, title, tone, a, bike in ((24, '자동 커밋', 'bad', '이미 확정', '사용 불가·8'), (372, '트랜잭션 하나', 'good', '아직 확정 전', '사용 가능·7')):
        f.panel(x, 58, 324, 150, title, tone)
        f.box(x + 14, 98, 126, 44, '자전거 UPDATE', sub=a, tone='main', size=14); f.text(x + 166, 126, '꺼짐', 14, 'bad', True, 'middle'); f.empty(x + 190, 98, 120, 44, '승인 INSERT')
        f.box(x + 14, 156, 296, 36, f'{bike} · 승인 0건', tone=tone, size=14)
    f.h = 222
    return f

@figure('cc-12-3_누가_둘째를_막나')
def f():
    return pairs('같은 경쟁, 늦은 B에게 일어난 일', ('지키는 것', 'B의 SQL', 'B의 결과'), [
        ('아무것도 없음', '[[UPDATE]] bike SET …\nINSERT INTO approval …', '승인 2건', 'bad', dict(miss='번호의 유일 제약을 뺀 표예요')),
        ('유일 제약', 'INSERT INTO approval …\n[[UNIQUE]] (tenant_id, bike_id, held_version)', 'INSERT 오류\n승인 1건', 'good'),
        ('조건부 UPDATE', 'UPDATE bike SET …\nWHERE … AND [[version_no = 7]]', '0행\n승인 1건', 'good')], '제약도 조건도 없으면 승인이 두 건, 유일 제약은 INSERT에서, 조건부 UPDATE는 0행으로 두 번째 승인을 막은 결과', widths=(132, 356, 136))

@figure('cc-12-4_기다렸다가_0행')
def f():
    return race('B의 조건은 기다린 뒤에 다시 확인돼요', slots=5, desc='A가 버전 7 조건으로 갱신하고 커밋하는 동안 B의 같은 UPDATE가 기다렸다가 버전 8을 보고 0행으로 끝나는 시간표', times=[''] * 5,
        rows=[lane('요청 A', (0, 'UPDATE … 7', '1행', 'main', 'w'), (1, '승인 INSERT', '', 'main', ''), (2, '커밋', '', 'good', '')),
              state('자전거 B17', (0, 1, '7', 'plain'), (1, 3, '8 (확정 전)', 'plan'), (3, 5, '8', 'rest')),
              lane('요청 B', (1, 'UPDATE … 7을 보냄', '잠금 기다림', None, '', 2), (3, '조건 확인', '지금은 8', 'main', 'r^'), (4, '0행', '졌다고 답함', 'rest', ''))])

@figure('cc-12-5_오류를_무시하고_커밋')
def f():
    f = Figure('승인 INSERT가 실패했는데 그대로 커밋하면', 216, '자전거를 바꾸고 승인 INSERT가 실패한 뒤 커밋했을 때 MySQL은 자전거만 사용 불가로 남고, PostgreSQL은 모두 취소되는 비교')
    for y, db, mid, tone, end, sub in ((62, 'MySQL', '계속됨', 'bad', '사용 불가·8', '승인 0건'), (132, 'PostgreSQL', '거절됨', 'good', '사용 가능·7', '승인 0건')):
        f.text(24, y + 30, db, 14, 'plain', True)
        f.box(130, y, 118, 48, '자전거 UPDATE', sub='1행', tone='main', size=14); f.arrow(248, y + 24, 270, y + 24)
        f.box(270, y, 118, 48, '승인 INSERT', sub='오류', tone='bad', size=14); f.arrow(388, y + 24, 410, y + 24)
        f.box(410, y, 108, 48, '다음 SELECT', sub=mid, tone='plan', size=14); f.arrow(518, y + 24, 556, y + 24, '커밋' if y < 100 else '')
        f.box(556, y, 140, 48, end, sub=sub, tone=tone, size=14)
    f.h = 206
    return f

# ---- 13장 ----
@figure('cc-13-1_같은_쿼리_다른_값')
def f():
    f = Figure('같은 SELECT를 두 번 했어요', 258, 'B가 값을 8로 확정한 뒤 READ COMMITTED의 두 번째 조회는 8을, REPEATABLE READ의 두 번째 조회는 처음과 같은 7을 읽는 비교')
    f.text(24, 88, 'B', 14, 'plain', True); f.box(330, 68, 130, 32, '7 → 8, 커밋', tone='main', size=14); f.line(395, 100, 395, 232, 'main', dashed=True)
    for y, n, second, tone in ((118, 'READ COMMITTED', '8', 'bad'), (180, 'REPEATABLE READ', '7', 'good')):
        f.text(24, y + 26, 'A: ' + n, 14, 'plain', True); f.line(200, y + 21, 696, y + 21, 'plain', width=1.5)
        f.box(206, y, 104, 42, '읽기', sub='7', tone='main', size=14); f.box(480, y, 104, 42, '다시 읽기', sub=second, tone=tone, size=14)
    f.h = 248
    return f

@figure('cc-13-2_값은_덮지_않고_쌓여요')
def f():
    f = Figure('옛 값을 남겨 두고, 저마다 볼 수 있는 것을 골라요', 244, '한 행에 버전 7, 8, 9가 쌓여 있고 REPEATABLE READ는 사진을 찍은 때의 7을, READ COMMITTED는 지금 확정된 8을 읽고 확정 전인 9는 아무도 읽지 않는 그림')
    f.text(24, 92, '자전거 B17', 14, 'shared', True)
    for i, (v, sub, tone) in enumerate((('7', '옛 값', 'rest'), ('8', '확정됨', 'shared'), ('9', '확정 전', 'plan'))): f.box(150 + i * 180, 66, 140, 46, v, sub=sub, tone=tone); 
    f.arrow(290, 89, 330, 89); f.arrow(470, 89, 510, 89)
    f.box(120, 170, 200, 50, 'REPEATABLE READ', sub='7일 때 사진을 찍음', tone='good', size=14); f.box(340, 170, 180, 50, 'READ COMMITTED', sub='문장마다 새로 봄', tone='main', size=14); f.box(540, 170, 156, 50, '9를 쓴 트랜잭션', sub='자기 것은 봄', tone='plan', size=14)
    f.arrow(220, 170, 220, 112, tone='good'); f.arrow(415, 170, 402, 112, tone='main'); f.arrow(608, 170, 586, 112, tone='plan')
    f.h = 236
    return f

@figure('cc-13-3_무엇이_보였나')
def f():
    f = Figure('두 DB에서 직접 본 결과', 296, '더티 리드, 반복 불가능 읽기, 팬텀, 갱신 유실, 쓰기 편향이 MySQL과 PostgreSQL의 격리 수준마다 일어났는지 막혔는지 표시한 표')
    cols = [('MySQL', ('RU', 'RC', 'RR', 'SER')), ('PostgreSQL', ('RC', 'RR', 'SER'))]
    def seen(name, db, level, bad):
        try: return bad(part(name, f'{db} · {level}'))
        except TypeError: return None
    full = dict(RU='READ UNCOMMITTED', RC='READ COMMITTED', RR='REPEATABLE READ', SER='SERIALIZABLE')
    second = lambda t: [l.split('→')[1].strip() for l in t.splitlines() if l.startswith('  A  SELECT')]
    tests = (('더티 리드', '13-더티리드', lambda t: 'HELD 8' in t.split('ROLLBACK')[0]),
             ('반복 불가능 읽기', '13-다시읽기', lambda t: second(t)[0] != second(t)[1]),
             ('팬텀', '13-팬텀', lambda t: second(t)[0] != second(t)[1]),
             ('갱신 유실', '13-갱신유실', lambda t: 'err' if '오류' in t else True),
             ('쓰기 편향', '15-T13-쓰기편향', lambda t: 'err' if '오류' in t else True))
    xs = [190 + i * 62 for i in range(4)] + [462 + i * 62 for i in range(3)]
    f.text(190, 74, 'MySQL 8.4', 14, 'rest', True); f.text(462, 74, 'PostgreSQL 17', 14, 'rest', True)
    heads = [('MySQL 8.4', k) for k in ('RU', 'RC', 'RR', 'SER')] + [('PostgreSQL 17', k) for k in ('RC', 'RR', 'SER')]
    for x, (_, k) in zip(xs, heads): f.text(x + 28, 98, k, 13, 'rest', False, 'middle')
    for r, (label, name, bad) in enumerate(tests):
        y = 108 + r * 34; f.text(24, y + 20, label, 14, 'plain', True)
        for x, (db, k) in zip(xs, heads):
            v = seen(name, db, full[k], bad)
            if v is None: f.text(x + 28, y + 20, '–', 14, 'rest', False, 'middle')
            else: f.box(x, y, 56, 28, '생김' if v is True else '오류' if v == 'err' else '없음', tone='bad' if v is True else 'plan' if v == 'err' else 'good', size=13)
    f.h = 290
    return f

@figure('cc-13-4_덮어쓴_더하기')
def f():
    return pairs('둘 다 7을 읽고 8을 썼어요. 9가 돼야 해요', ('DB · 격리 수준', '늦은 쪽의 UPDATE', '끝난 뒤'), [
        ('MySQL · RR', 'UPDATE bike SET [[version_no=8]] …', last('13-갱신유실', 'MySQL 8.4 · REPEATABLE READ') + '\n증가 하나가 사라짐', 'bad'),
        ('MySQL · SER', '오류 40001 [[(1213)]]', '다시 하면 9', 'good'),
        ('PostgreSQL · RR', '오류 [[40001]]', '다시 하면 9', 'good')], 'MySQL REPEATABLE READ에서는 늦은 갱신이 그대로 덮어써 증가 하나가 사라지고, MySQL SERIALIZABLE과 PostgreSQL REPEATABLE READ는 오류로 알려 주는 결과', widths=(154, 310, 160))

@figure('cc-13-5_조회는_옛것_갱신은_새것')
def f():
    return race('조회는 옛 사진, 갱신은 지금 값 (MySQL RR)', slots=5, now=4, desc='REPEATABLE READ 트랜잭션 A가 7을 두 번 읽은 뒤 1을 더했더니, 그사이 B가 바꾼 20에서 더해져 21이 되는 시간표', times=[''] * 5,
        rows=[lane('A', (0, '읽기', '7', 'main', 'r'), (2, '다시 읽기', '7', 'main', ''), (3, '+1', '', 'main', 'w'), (4, '읽기', '21', 'bad', 'r')),
              state('지금 값', (0, 2, '7', 'plain'), (2, 4, '20', 'rest'), (4, 5, '21', 'rest')),
              lane('B', (1, '20으로 바꿈', '커밋', 'main', 'w^'))])

# ---- 14장 ----
def locks(name, level):
    line = [l for l in part(name, f'MySQL 8.4 · {level}').splitlines() if 'data_locks' in l][0].split('→')[-1]
    return sum(int(x.split()[-1]) for x in line.split('/'))

@figure('cc-14-1_찾느라_만진_행까지')
def f():
    a, b = locks('14-인덱스없음', 'REPEATABLE READ'), locks('14-인덱스있음', 'REPEATABLE READ')
    f = Figure('3번 대여소만 고쳤는데 어디까지 잠겼나요?', 262, 'MySQL REPEATABLE READ에서 인덱스가 없으면 1,000대가 모두 잠기고, 대여소 인덱스가 있으면 3번 대여소의 100대만 잠기는 비교')
    for x, title, tone, n, all_ in ((24, '인덱스 없음', 'bad', a, True), (372, '대여소 인덱스 있음', 'good', b, False)):
        f.panel(x, 58, 324, 186, title, tone)
        for s in range(10):
            f.text(x + 30 + s * 29, 108, str(s + 1), 13, 'rest', False, 'middle')
            for r in range(5):
                hit = all_ or s == 2
                f.box(x + 19 + s * 29, 116 + r * 17, 22, 13, '', tone=('bad' if s != 2 else 'main') if hit else 'plain')
        f.text(x + 16, 228, f'잠금 {n:,}개', 15, tone, True)
    f.h = 256
    return f

@figure('cc-14-2_잠긴_행에_다가가는_법')
def f():
    return pairs('A가 B17을 잠근 동안 B가 해 봤어요', ('B가 원하는 것', 'B의 SQL', '결과'), [
        ('그냥 보기', 'SELECT version_no …', '바로 7', 'good'),
        ('기다려서 잠그기', 'SELECT … [[FOR UPDATE]]', 'A가 커밋한 뒤 8', 'plan'),
        ('기다리지 않기', 'SELECT … FOR UPDATE [[NOWAIT]]', '바로 오류', 'plan'),
        ('다른 것이라도', 'SELECT … LIMIT 1\nFOR UPDATE [[SKIP LOCKED]]', 'B18을 받음', 'good')], '일반 SELECT는 막히지 않고, FOR UPDATE는 기다리고, NOWAIT는 바로 오류, SKIP LOCKED는 다른 자전거를 받는 결과', widths=(146, 324, 154))

@figure('cc-14-3_잠금의_수')
def f():
    f = Figure('100대를 고치며 건 잠금의 수', 288, '격리 수준과 인덱스에 따라 MySQL의 잠금 수가 100, 200, 201, 1,003개로 달라지고 PostgreSQL은 언제나 100행인 막대')
    rows = [('MySQL · RR', '없음', locks('14-인덱스없음', 'REPEATABLE READ')), ('', '있음', locks('14-인덱스있음', 'REPEATABLE READ')),
            ('MySQL · RC', '없음', locks('14-인덱스없음', 'READ COMMITTED')), ('', '있음', locks('14-인덱스있음', 'READ COMMITTED')),
            ('PostgreSQL', '없음', int(re.search(r'pgrowlocks.*→\s+(\d+)', part('14-인덱스없음', 'PostgreSQL 17 · REPEATABLE READ'))[1])), ('', '있음', int(re.search(r'pgrowlocks.*→\s+(\d+)', part('14-인덱스있음', 'PostgreSQL 17 · REPEATABLE READ'))[1]))]
    for i, (n, idx, v) in enumerate(rows):
        y = 62 + i * 32 + i // 2 * 8; f.text(24, y + 19, n, 14, 'plain', True); f.text(140, y + 19, '인덱스 ' + idx, 13, 'rest'); w = v / 1003 * 380
        f.box(228, y, w, 26, '', tone='bad' if v > 900 else 'main'); f.text(236 + w, y + 19, f'{v:,}', 14, 'bad' if v > 900 else 'main', True)
    f.h = 282
    return f

@figure('cc-14-4_없는_것을_함께_잠근_둘')
def f():
    return race('둘 다 "없음"을 잠갔어요 (MySQL RR)', slots=4, now=3, times=[''] * 4, desc='A와 B가 없는 승인을 FOR UPDATE로 찾아 같은 빈틈을 함께 잠그고, 서로의 빈틈 잠금 때문에 INSERT가 막혀 B가 교착 오류를 받는 시간표',
        rows=[lane('A', (0, 'FOR UPDATE', '없음', 'main', 'r'), (2, 'INSERT', '기다림', 'plan', 'w'), (3, '1행', 'B가 물러난 뒤', 'good', '')),
              state('k1의 빈틈', (0, 1, 'A가 잠금', 'plan'), (1, 4, 'A와 B가 함께 잠금', 'bad')),
              lane('B', (1, 'FOR UPDATE', '없음', 'main', 'r^'), (3, 'INSERT', '교착 오류', 'bad', 'w^'))])

@figure('cc-14-5_건너뛰어_나눠_갖기')
def f():
    f = Figure('잠긴 줄은 건너뛰고 다음 일을 가져가요', 184, '일꾼 A가 1번과 2번을 잠그고, SKIP LOCKED를 쓴 일꾼 B는 기다리지 않고 3번과 4번을 가져가는 그림')
    for i in range(6): f.box(150 + i * 90, 66, 78, 40, f'일 {i + 1}', tone='main' if i < 2 else 'good' if i < 4 else 'plain', size=14)
    f.text(24, 92, '할 일', 14, 'shared', True)
    f.box(170, 136, 126, 34, '일꾼 A', tone='main', size=14); f.box(350, 136, 126, 34, '일꾼 B', tone='good', size=14)
    f.arrow(210, 136, 190, 106, tone='main'); f.arrow(256, 136, 276, 106, tone='main'); f.arrow(390, 136, 370, 106, tone='good'); f.arrow(436, 136, 456, 106, tone='good')
    f.h = 184
    return f

# ---- 15장 ----
@figure('cc-15-1_서로_다른_행을_닫았는데')
def f():
    f = Figure('저마다 "하나 더 열려 있네" 하고 닫았어요', 244, '두 트랜잭션이 열린 대여소 두 곳을 모두 읽은 뒤 A는 S1을, B는 S2를 닫아 열린 곳이 하나도 남지 않는 그림')
    f.box(24, 70, 150, 50, '관리자 A', sub='열린 곳 2', tone='main'); f.box(24, 164, 150, 50, '관리자 B', sub='열린 곳 2', tone='main')
    f.box(330, 70, 130, 50, 'S1', sub='열림', tone='shared'); f.box(330, 164, 130, 50, 'S2', sub='열림', tone='shared')
    f.arrow(330, 88, 174, 88, '읽음', dashed=True); f.arrow(330, 174, 174, 102, dashed=True); f.arrow(330, 110, 174, 182, dashed=True); f.arrow(330, 196, 174, 196, dashed=True)
    f.arrow(460, 95, 530, 95, tone='bad'); f.arrow(460, 189, 530, 189, tone='bad')
    f.box(530, 70, 166, 50, 'S1 닫힘', sub='A의 UPDATE 1행', tone='bad'); f.box(530, 164, 166, 50, 'S2 닫힘', sub='B의 UPDATE 1행', tone='bad')
    f.h = 232
    return f

@figure('cc-15-2_격리_수준마다_남은_곳')
def f():
    f = Figure('둘이 동시에 닫은 뒤, 열려 있는 곳', 236, 'READ COMMITTED와 REPEATABLE READ는 두 DB 모두 0곳, SERIALIZABLE은 한쪽이 오류를 받고 1곳이 남은 결과')
    for i, db in enumerate(('MySQL 8.4', 'PostgreSQL 17')):
        x = 200 + i * 252; f.text(x + 122, 76, db, 14, 'rest', True, 'middle')
        for r, lv in enumerate(('READ COMMITTED', 'REPEATABLE READ', 'SERIALIZABLE')):
            y = 86 + r * 46
            if i == 0: f.text(24, y + 25, lv, 14, 'plain', True)
            t = part('15-T13-쓰기편향', f'{db} · {lv}'); n = last('15-T13-쓰기편향', f'{db} · {lv}')
            err = re.search(r'\((\d{4})\)', t) or re.search(r'오류 (\w{5})', t)
            f.box(x, y, 244, 38, f'{n}곳' + (f' · 한쪽은 오류 {err[1]}' if err else ''), tone='good' if n == '1' else 'bad', size=14)
    f.h = 234
    return f

@figure('cc-15-3_모두_지나는_문')
def f():
    return race('닫기 전에 공통 행의 번호를 올려요', slots=5, times=[''] * 5, desc='A와 B가 공통 행의 번호 0을 읽고, A가 1로 올리고 S1을 닫은 뒤 B의 갱신은 0행이 되어 다시 읽고 마지막 한 곳임을 알아 그만두는 시간표',
        rows=[lane('관리자 A', (0, '번호, 수 읽기', '0번, 2곳', 'main', 'r'), (1, '0 → 1', 'S1 닫고 커밋', 'good', 'w')),
              state('공통 행', (0, 2, '0번', 'plain'), (2, 5, '1번', 'plan')),
              lane('관리자 B', (0, '번호, 수 읽기', '0번, 2곳', 'main', 'r^'), (2, '0 → 1', '', 'bad', 'x^'), (3, '새로 읽기', '1번, 1곳', 'main', 'r^'), (4, '안 닫음', '마지막 한 곳', 'good', ''))])

@figure('cc-15-4_번호를_나중에_읽으면')
def f():
    return race('옛 수와 새 번호가 짝이 됐어요', slots=5, now=4, times=[''] * 5, desc='B가 열린 수 2를 먼저 세고 A가 S1을 닫은 뒤의 번호 1을 나중에 읽어, 번호 검사를 통과하고 S2까지 닫는 시간표',
        rows=[lane('관리자 A', (1, '0 → 1', 'S1 닫고 커밋', 'main', 'w')),
              state('공통 행', (0, 2, '0번', 'plain'), (2, 4, '1번', 'plan'), (4, 5, '2번', 'bad')),
              lane('관리자 B', (0, '수 세기', '2곳', 'main', ''), (2, '번호 읽기', '1번', 'bad', 'r^'), (4, '1 → 2 통과', 'S2 닫음', 'bad', 'w^'))])

@figure('cc-15-5_엇갈린_점검')
def f():
    f = Figure('대여소를 잠그는 순서가 엇갈리면', 262, 'A는 S1을 쥐고 S2를, B는 S2를 쥐고 S1을 기다려 고리가 되고, 둘 다 S1부터 잠그면 B가 기다렸다가 이어서 끝나는 비교')
    f.panel(24, 58, 324, 180, '엇갈린 순서', 'bad'); f.panel(372, 58, 324, 180, '둘 다 S1부터', 'good')
    f.box(40, 100, 100, 44, 'A', tone='main'); f.box(232, 100, 100, 44, 'S2', tone='shared'); f.box(40, 178, 100, 44, 'S1', tone='shared'); f.box(232, 178, 100, 44, 'B', tone='main')
    f.arrow(140, 122, 232, 122, '기다림', 'bad', True); f.arrow(232, 200, 140, 200, '기다림', 'bad', True); f.arrow(90, 178, 90, 144, '쥠'); f.arrow(282, 144, 282, 178, '쥠')
    f.box(388, 100, 100, 44, 'A', tone='main'); f.box(580, 100, 100, 44, 'S2', tone='shared'); f.box(388, 178, 100, 44, 'S1', tone='shared'); f.box(580, 178, 100, 44, 'B', tone='main')
    f.arrow(580, 122, 488, 122, '쥠', 'good'); f.arrow(438, 178, 438, 144, '쥠', 'good'); f.arrow(580, 200, 488, 200, '기다림', 'rest', True)
    f.h = 250
    return f
