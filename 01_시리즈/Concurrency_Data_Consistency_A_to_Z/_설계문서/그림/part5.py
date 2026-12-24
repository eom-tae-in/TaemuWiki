"""5부(16~19장)의 그림. 값은 _실습/기록/app/spring-*.txt와 계약 시험의 결과에서 옮겼어요."""
from cc_fig import Figure, bar, figure, lane, mark, obj, pairs, race, record, state, table

import re

def app(name): return record('app/' + name)
def both(name, pattern):
    """두 DB의 기록에서 같은 모양의 값을 하나씩. [MySQL, PostgreSQL]"""
    return [re.search(pattern, t)[1] for t in re.split(r'^\[PostgreSQL 17\]', app(name), flags=re.M)]

# ---- 16장 ----
@figure('cc-16-1_문을_지나야_열려요')
def f():
    f = Figure('트랜잭션은 문지기가 열어요', 262, '밖에서 부르면 프록시를 지나 트랜잭션이 열리고, 같은 객체 안에서 부르면 프록시를 지나지 않아 트랜잭션이 없는 그림')
    f.box(24, 78, 116, 50, '컨트롤러', tone='plain')
    f.box(210, 78, 150, 50, '프록시', sub='시작, 커밋, 롤백', tone='good'); f.panel(430, 62, 266, 178, '진짜 객체', 'plain')
    f.box(450, 96, 226, 40, 'approve()', tone='main', code=True, size=14); f.box(450, 180, 226, 40, 'approveFromApp()', tone='main', code=True, size=14)
    f.arrow(140, 103, 210, 103); f.arrow(360, 110, 450, 116, tone='good')
    f.arrow(563, 180, 563, 136, tone='bad'); f.text(573, 163, 'this로 바로', 14, 'bad', True)
    f.box(24, 176, 116, 50, '다른 화면', tone='plain'); f.arrow(140, 201, 450, 201); f.text(210, 192, '@Transactional 없음', 14, 'rest')
    f.h = 250
    return f

@figure('cc-16-2_무엇이_되돌려지나')
def f():
    return pairs('자전거를 바꾼 뒤 실패했어요. 되돌려졌나요?', ('실패한 방식', '코드', '자전거'), [
        ('실행 중 예외', 'hold();\nthrow new [[IllegalStateException]](…);', '되돌려짐', 'good'),
        ('검사 예외', 'hold();\nthrow new [[IOException]](…);', '바뀐 채 커밋', 'bad'),
        ('검사 예외 + 설정', '@Transactional(\n    [[rollbackFor]] = Exception.class)', '되돌려짐', 'good'),
        ('잡아서 삼킴', 'try { … } [[catch]] (…) { }', '바뀐 채 커밋', 'bad'),
        ('안쪽 실패를 삼킴', '[[points.add()]];   // 안쪽도 @Transactional', '되돌려짐', 'plan', dict(miss='부른 쪽은 UnexpectedRollbackException'))], '실행 중 예외는 롤백, 검사 예외와 삼킨 예외는 커밋, 안쪽 트랜잭션 메서드의 실패는 바깥이 삼켜도 롤백되는 결과', widths=(132, 356, 136))

@figure('cc-16-3_연결은_몇_개')
def f():
    f = Figure('안쪽 메서드는 어느 연결을 쓰나요?', 252, 'REQUIRED는 바깥과 같은 연결 1을, REQUIRES_NEW는 새 연결 2에서 새 트랜잭션을, NOT_SUPPORTED는 연결 2를 트랜잭션 없이 쓰는 비교')
    for i, (n, sub, tone) in enumerate((('REQUIRED', '바깥에 함께 탐', 'good'), ('REQUIRES_NEW', '새 트랜잭션', 'plan'), ('NOT_SUPPORTED', '트랜잭션 없이', 'rest'))):
        x = 24 + i * 228; f.panel(x, 58, 216, 178, n, tone)
        f.box(x + 14, 94, 188, 36, '바깥 · 연결 1', tone='main', size=14); f.arrow(x + 108, 130, x + 108, 158)
        f.box(x + 14, 158, 188, 44, '안쪽 · 연결 ' + ('1' if i == 0 else '2'), sub=sub, tone='main' if i == 0 else tone, size=14)
        f.text(x + 108, 224, f'연결 {1 if i == 0 else 2}개', 14, tone if tone != 'rest' else 'rest', True, 'middle')
    f.h = 248
    return f

@figure('cc-16-4_하나씩_쥐고_하나_더')
def f():
    f = Figure('둘 다 하나를 쥔 채 하나를 더 기다려요', 236, '연결 두 개짜리 풀에서 두 요청이 연결을 하나씩 쥐고 하나를 더 기다려 둘 다 2초 뒤 실패하는 그림')
    f.panel(262, 60, 196, 156, '연결 풀 (2개)', 'shared')
    f.box(290, 96, 140, 42, '연결 1', tone='shared', size=14); f.box(290, 156, 140, 42, '연결 2', tone='shared', size=14)
    f.box(24, 92, 130, 50, '요청 하나', sub='바깥 트랜잭션', tone='main'); f.box(566, 152, 130, 50, '다른 하나', sub='바깥 트랜잭션', tone='main')
    f.arrow(290, 117, 154, 117, '쥠'); f.arrow(430, 177, 566, 177, '쥠')
    f.empty(24, 164, 130, 40, 'REQUIRES_NEW'); f.empty(566, 80, 130, 40, 'REQUIRES_NEW')
    f.text(166, 189, '2초 뒤 실패', 14, 'bad', True); f.text(556, 105, '2초 뒤 실패', 14, 'bad', True, 'end')
    f.h = 232
    return f

@figure('cc-16-5_따로_가는_알림')
def f():
    return race('알림은 커밋을 기다리지 않아요', slots=5, now=3, times=[''] * 5, desc='승인 트랜잭션이 승인을 넣은 뒤 다른 스레드의 알림이 승인을 0건으로 보고, 알림이 나간 다음 승인이 롤백되는 시간표',
        rows=[lane('승인하는 쪽', (0, '승인 INSERT', '연결 1', 'main', 'w'), (4, '실패', '롤백', 'bad', '')),
              state('승인 표', (0, 4, '아직 확정 전', 'plan'), (4, 5, '0건', 'rest')),
              lane('알림 스레드', (1, '승인 조회', '연결 2 · 0건', 'main', 'r^'), (3, '알림 보냄', '못 거둠', 'bad', ''))])

# ---- 17장 ----
@figure('cc-17-1_커밋_전에_풀린_자물쇠')
def f():
    return race('자물쇠는 풀렸는데 아직 커밋 전이에요', slots=5, now=2, times=[''] * 5, desc='A가 10을 읽고 메서드를 끝내 락을 놓은 뒤 커밋하기 전에 B가 락을 얻어 옛 값 10을 읽고, 둘 다 9로 커밋하는 시간표',
        rows=[lane('A', (0, '락, 읽기', '10', 'main', 'r'), (1, '락 놓음', '메서드 끝', 'plan', ''), (3, '커밋', '9', 'main', 'w')),
              state('남은 대수', (0, 3, '10', 'plain'), (3, 5, '9', 'rest')),
              lane('B', (2, '락, 읽기', '10', 'bad', 'r^'), (4, '커밋', '9', 'bad', 'w^'))])

@figure('cc-17-2_누가_누구를_감싸나')
def f():
    lost = [int(re.search(r'자물쇠 안쪽: 한 대가 사라진 적 (\d+)번', t)[1]) for t in app('spring-LockThenCommit').split('[PostgreSQL 17]')]
    f = Figure('누가 바깥에 있나요?', 250, f'트랜잭션이 바깥이면 락이 먼저 풀려 200번 중 {lost[0]}번 한 대가 사라졌고, 자물쇠가 바깥이면 커밋한 뒤에 풀려 0번이었던 비교')
    for x, a, b, ta, tb, tone, res in ((24, '@Transactional', '자물쇠', 'plan', 'shared', 'bad', f'200번 중 {lost[0]}번 사라짐'), (372, '자물쇠', '트랜잭션', 'shared', 'plan', 'good', '200번 중 0번')):
        f.panel(x, 58, 324, 140, a, ta); f.panel(x + 24, 92, 276, 92, b, tb); f.box(x + 48, 126, 228, 40, '읽고, 줄이고, 저장', tone='main', size=14)
        f.text(x + 162, 226, res, 15, tone, True, 'middle')
    f.h = 246
    return f

@figure('cc-17-3_응답까지의_순서')
def f():
    f = Figure('요청 하나가 들어와서 나갈 때까지', 200, '자물쇠 얻음, 값 바꿈, 메서드 끝과 자물쇠 놓음, UPDATE 보냄, 커밋, 응답의 순서로 진행되고 자물쇠를 놓은 뒤부터 커밋까지가 남이 들어올 수 있는 틈인 그림')
    steps = (('자물쇠', '얻음', 'shared'), ('값 바꿈', '메모리에서', 'main'), ('메서드 끝', '자물쇠 놓음', 'shared'), ('UPDATE', 'DB로 보냄', 'main'), ('커밋', '', 'good'), ('응답', '', 'plain'))
    f.shapes.append('<rect x="359" y="64" width="227" height="112" rx="10" fill="#FFF3BF" opacity=".75"/>')
    for i, (a, b, t) in enumerate(steps):
        x = 24 + i * 114; f.box(x, 80, 102, 52, a, sub=b, tone=t, size=14)
        if i: f.arrow(x - 12, 106, x, 106)
    f.text(472, 160, '남이 들어올 수 있는 틈', 14, 'bad', True, 'middle')
    f.h = 192
    return f

@figure('cc-17-4_JVM마다_다른_자물쇠')
def f():
    one, two = both('spring-TwoProcesses', r'프로세스 1개.*: (\d+)'), both('spring-TwoProcesses', r'프로세스 2개.*: (\d+)')
    f = Figure('클래스 자물쇠도 JVM마다 따로예요', 250, f'프로세스 하나에서는 600번이 모두 더해졌지만, 프로세스 둘에서는 자물쇠가 둘이라 MySQL {two[0]}, PostgreSQL {two[1]}만 남은 비교')
    f.panel(24, 58, 324, 104, '프로세스 하나, 스레드 둘', 'good'); f.box(110, 98, 152, 44, '자물쇠 하나', tone='shared')
    f.panel(372, 58, 324, 104, '프로세스 둘, 스레드 하나씩', 'bad'); f.box(388, 98, 140, 44, '자물쇠', sub='첫째 JVM', tone='shared', size=14); f.box(540, 98, 140, 44, '자물쇠', sub='둘째 JVM', tone='shared', size=14)
    f.text(186, 196, '600번 더해서', 14, 'rest', False, 'middle'); f.text(534, 196, '600번 더해서', 14, 'rest', False, 'middle')
    f.text(186, 224, f'{one[0]}, {one[1]}', 17, 'good', True, 'middle'); f.text(534, 224, f'{two[0]}, {two[1]}', 17, 'bad', True, 'middle')
    f.h = 246
    return f

@figure('cc-17-5_잠근_채_기다리기')
def f():
    a, b = re.findall(r'끝나기까지 ([\d.]+)초, 그사이 온 B18 요청 하나는 ([\d.]+)초', app('spring-HoldTime').split('[PostgreSQL 17]')[0])
    f = Figure('0.3초짜리 외부 호출을 어디에서 했나요?', 238, f'잠근 채 호출하면 B17 요청 다섯이 {a[0]}초, 상관없는 B18 요청도 {a[1]}초 걸리고, 잠그기 전에 호출하면 {b[0]}초와 {b[1]}초인 막대')
    for y, name, (busy, other), tone in ((64, '잠근 채', a, 'bad'), (146, '잠그기 전에', b, 'good')):
        f.text(24, y + 20, name, 15, 'plain', True)
        for k, (label, v) in enumerate((('B17 요청 5건', busy), ('B18 요청 1건', other))):
            f.text(140, y + 20 + k * 34, label, 14, 'rest'); w = max(float(v) / 1.6 * 360, 4); f.box(246, y + k * 34, w, 26, '', tone=tone); f.text(254 + w, y + 19 + k * 34, v + '초', 14, tone, True)
    f.h = 232
    return f

# ---- 18장 ----
@figure('cc-18-1_나중에_확인_먼저_잠금')
def f():
    f = Figure('언제 부딪히나요?', 268, '낙관적 잠금은 둘 다 일한 뒤 저장할 때 한쪽이 지고, 비관적 잠금은 둘째가 처음부터 기다렸다가 차례로 일하는 비교')
    f.panel(24, 54, 672, 92, '낙관적 잠금: 일하고 나서 번호를 확인', 'plan'); f.panel(24, 158, 672, 88, '비관적 잠금: 잠그고 나서 일함', 'main')
    for y in (86, 186):
        f.text(40, y + 20, 'A', 14, 'plain', True); f.text(40, y + 48, 'B', 14, 'plain', True)
    b = lambda y, x1, x2, t, tone: f.box(x1, y, x2 - x1, 24, t, tone=tone, size=13)
    b(88, 64, 300, '일', 'main'); b(88, 300, 360, '저장', 'good'); b(116, 90, 330, '일', 'main'); b(116, 330, 390, '짐', 'bad'); b(116, 400, 600, '처음부터 다시', 'plan')
    b(188, 64, 120, '잠금', 'shared'); b(188, 120, 300, '일', 'main'); b(188, 300, 360, '저장', 'good')
    f.empty(90, 216, 276, 24, '기다림'); b(216, 372, 428, '잠금', 'shared'); b(216, 428, 608, '일', 'main'); b(216, 608, 668, '저장', 'good')
    f.h = 260
    return f

@figure('cc-18-2_예외는_어디서')
def f():
    return pairs('번호가 다르면 예외가 나오는 곳', ('저장한 방식', '코드', '예외가 나온 곳'), [
        ('커밋에 맡김', 'bike.hold();\n}   [[// 메서드가 끝난 뒤]]', '부른 쪽', 'plan'),
        ('flush를 부름', 'bike.hold();\n[[bikes.flush()]];', '바로 그 줄', 'good')], 'flush를 부르지 않으면 메서드가 끝난 뒤 부른 쪽에서, flush를 부르면 그 줄에서 버전 충돌 예외가 나오는 비교', widths=(132, 356, 136))

@figure('cc-18-3_세_구현이_지는_곳')
def f():
    return pairs('같은 승인, 늦은 쪽이 지는 줄', ('구현', '승자를 정하는 줄', '늦은 쪽은'), [
        ('조건부 UPDATE', 'UPDATE bike SET …\nWHERE … AND [[version_no = :seen]]', '0행', 'good'),
        ('@Version', 'update bike set …\nwhere … and [[version_no=?]]', '예외', 'good', dict(miss='JPA가 붙인 조건이에요')),
        ('먼저 잠금', 'select … [[for update]]\nif (!bike.isAvailableAt(seen)) …', '기다렸다가\n확인에서 짐', 'good')], '조건부 UPDATE는 0행, @Version은 flush의 예외, 먼저 잠금은 기다린 뒤의 확인에서 늦은 쪽이 지는 비교', widths=(132, 356, 136))

@figure('cc-18-4_몰릴_때와_흩어질_때')
def f():
    rows = re.findall(r'행\s+(\d+)개, 읽고 쓰는 사이\s+(\d+)ms\s+@Version ([\d.]+)초\(다시 (\d+)번\)\s+먼저 잠금 ([\d.]+)초\s+UPDATE 하나 ([\d.]+)초', app('spring-WhichIsBetter').split('[PostgreSQL 17]')[0])
    pick = {r[0]: r for r in rows if r[1] == '20'}
    f = Figure('160번을 모두 성공시키기까지 (MySQL)', 288, '행 100개로 흩어지면 세 방법의 시간이 비슷하고, 한 행에 몰리면 @Version과 먼저 잠금이 3.5초쯤으로 느려지며 @Version은 수백 번 다시 하는 막대')
    for g, (key, label) in enumerate((('100', '100개 행에 흩어짐'), ('1', '한 행에 몰림'))):
        r = pick[key]; y = 58 + g * 112; f.text(24, y + 16, label, 14, 'plain', True)
        for k, (n, v, extra) in enumerate((('@Version', r[2], f' · 다시 {r[3]}번'), ('먼저 잠금', r[4], ''), ('UPDATE 하나', r[5], ''))):
            yy = y + 24 + k * 27; w = float(v) / 3.8 * 330; f.text(48, yy + 16, n, 14, 'rest'); f.box(150, yy, w, 22, '', tone='bad' if float(v) > 2 else 'main'); f.text(158 + w, yy + 16, v + '초' + extra, 14, 'bad' if float(v) > 2 else 'main', True)
    f.h = 282
    return f

@figure('cc-18-5_벌크가_지나친_것')
def f():
    f = Figure('한꺼번에 바꾸면 번호가 그대로예요', 214, '벌크 UPDATE가 상태만 바꾸고 번호 7은 그대로 두어, 7을 읽어 둔 트랜잭션이 충돌 없이 커밋되는 그림')
    f.box(24, 74, 150, 50, '손에 든 엔티티', sub='사용 가능·7', tone='main'); f.box(286, 74, 150, 50, 'DB', sub='사용 불가·7', tone='shared'); f.box(546, 74, 150, 50, '관리자의 벌크', sub='상태만 바꿈', tone='plan')
    f.arrow(546, 99, 436, 99); f.arrow(99, 124, 99, 158); f.box(24, 158, 412, 38, '7이 맞네? 그대로 커밋', tone='bad', size=14); f.arrow(361, 158, 361, 124, tone='bad')
    f.h = 214
    return f

# ---- 19장 ----
@figure('cc-19-1_실패의_네_갈래')
def f():
    f = Figure('실패했어요. 다음에 할 일은?', 262, '실패를 졌음, 잠깐의 문제, 모름, 진짜 오류로 나누고 각각 이유 찾기, 처음부터 다시, 같은 키로 확인, 멈추고 알리기로 이어지는 그림')
    f.box(24, 128, 100, 50, '실패', tone='bad')
    for i, (a, sub, todo, tone) in enumerate((('졌어요', '0행, 버전 충돌, 중복', '새로 읽어 이유를 답해요', 'plan'), ('잠깐의 문제', '교착, 잠금 시간 초과', '처음부터 다시 해요', 'good'), ('몰라요', '커밋하다 연결이 끊김', '같은 키로 확인해요', 'main'), ('진짜 오류', '외래키 위반, 코드 오류', '멈추고 알려요', 'rest'))):
        y = 56 + i * 50; f.arrow(124, 153, 196, y + 21); f.box(196, y, 216, 42, a, sub=sub, tone=tone, size=14); f.arrow(412, y + 21, 446, y + 21); f.box(446, y, 250, 42, todo, tone=tone, size=14)
    f.h = 264
    return f

@figure('cc-19-2_실패한_문장만_다시')
def f():
    a = re.search(r'안에서 다시\s+결과 (\S+)\s+B17 (\d+), B18 (\d+)', app('spring-RetryPlace').split('[PostgreSQL 17]')[0]); b = re.search(r'안에서 다시\s+결과 (\S+)\s+B17 (\d+), B18 (\d+)', app('spring-RetryPlace').split('[PostgreSQL 17]')[1])
    return pairs('두 대를 바꾸다 둘째에서 교착이 났어요', ('다시 한 곳', '결과', 'B17, B18 (9, 9여야 해요)'), [
        ('안에서 · MySQL', '메서드는 [[성공]]\n첫째 변경은 이미 되돌려졌어요', f'{a[2]}, {a[3]}', 'bad'),
        ('안에서 · PostgreSQL', '다음 문장이 오류\n[[25P02]]', '모두 취소', 'plan'),
        ('밖에서', '새 트랜잭션에서\n[[첫째 문장부터]] 다시', '9, 9', 'good')], 'MySQL에서는 트랜잭션 안에서 다시 하면 성공으로 끝나지만 첫째 변경이 사라지고, PostgreSQL은 오류가 나고, 밖에서 다시 하면 둘 다 남는 결과', widths=(172, 292, 160))

@figure('cc-19-3_트랜잭션을_나눈_승인')
def f():
    f = Figure('승인 하나는 짧은 트랜잭션 여러 개예요', 268, '권한 확인 뒤 이전 결과 조회, 번호 읽기, 시도가 저마다 새 트랜잭션이고, 지면 새 트랜잭션에서 이유를 찾고, 잠깐의 문제면 시도만 되풀이하는 흐름')
    for i, (a, sub, tone) in enumerate((('권한 확인', '', 'rest'), ('이전 결과?', '새 트랜잭션', 'main'), ('번호 읽기', '새 트랜잭션', 'main'), ('시도', '새 트랜잭션', 'shared'), ('성공', '커밋된 뒤', 'good'))):
        x = 24 + i * 138; f.box(x, 74, 120, 50, a, sub=sub, tone=tone, size=14)
        if i: f.arrow(x - 18, 99, x, 99)
    f.shapes.append('<path d="M 468 74 C 468 44, 530 44, 530 70" fill="none" stroke="#2B8A3E" stroke-width="2" marker-end="url(#tip-good)"/>'); f.text(560, 62, '잠깐의 문제', 14, 'good', True)
    f.arrow(498, 124, 498, 176, tone='plan'); f.text(508, 156, '졌어요', 14, 'plan', True)
    f.box(300, 176, 258, 50, '이유 찾기', sub='새 트랜잭션', tone='plan', size=14); f.arrow(300, 201, 256, 201)
    f.box(24, 176, 232, 50, '내 성공이면 그 결과', sub='아니면 거절 이유', tone='plan', size=14)
    f.h = 252
    return f

@figure('cc-19-4_같은_약속_네_구현')
def f():
    t = app('계약-T1~T12').split('[PostgreSQL 17]'); rows = [re.findall(r'^  (통과|실패) \| (통과|실패) \| (통과|실패) \| (통과|실패) \| (?:통과|실패) \| (T\d+) ', x, re.M)[:11] for x in t]
    assert [r[:4] for r in rows[0]] == [r[:4] for r in rows[1]] and rows[0][-1][4] == 'T11'
    f = Figure('같은 시험을 네 구현에게 (초록은 통과)', 214, '조건 없는 구현은 T3와 T10에서 실패하고, 조건부 UPDATE와 @Version과 먼저 잠금은 T1부터 T11까지 두 DB에서 모두 통과한 표')
    for i, r in enumerate(rows[0]): f.text(180 + i * 48, 76, r[4], 14, 'rest', True, 'middle')
    for k, n in enumerate(('조건 없음', '조건부 UPDATE', '@Version', '먼저 잠금')):
        y = 86 + k * 29; f.text(24, y + 17, n, 14, 'plain', True)
        for i, r in enumerate(rows[0]): f.box(158 + i * 48, y, 44, 23, '실패' if r[k] == '실패' else '', tone='bad' if r[k] == '실패' else 'good', size=13)
    f.h = 214
    return f
