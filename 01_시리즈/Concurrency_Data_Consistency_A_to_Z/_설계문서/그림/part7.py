"""7부(24~27장)의 그림. 값은 _실습/기록/app/cluster-*.txt에서 읽어요."""
from cc_fig import Figure, bar, figure, lane, mark, pairs, race, record, state, table

import re

def app(name): return record('app/cluster-' + name)
def first(name): return app(name).split('[PostgreSQL 17')[0]

# ---- 24장 ----
@figure('cc-24-1_나뉘는_것과_하나인_것')
def f():
    f = Figure('서버를 두 대로 늘렸어요', 300, '서버 1과 서버 2는 자바 락, 메모리의 값, 예약 작업을 저마다 따로 갖고, 두 서버가 함께 보는 것은 DB의 행과 제약뿐인 그림')
    for x, n in ((24, '서버 1'), (372, '서버 2')):
        f.panel(x, 58, 324, 108, n, 'bad')
        for i, t in enumerate(('자바 락', '메모리 값', '예약 작업')): f.box(x + 14 + i * 100, 98, 94, 48, t, tone='plain', size=14)
        f.arrow(x + 162, 166, x + 162, 206, tone='good')
    f.box(24, 206, 672, 60, 'DB의 조건과 제약', sub='두 서버가 함께 보는 하나', tone='good')
    f.text(360, 136, '≠', 20, 'bad', True, 'middle')
    f.h = 288
    return f

@figure('cc-24-2_멈춤과_죽음')
def f():
    t = first('FrozenServer'); assert '첫째가 깨어난 뒤, 둘째에게 물어본 k1: SUCCEEDED, 자전거 HELD·8' in t and '한참 뒤, 둘째에게 물어본 k1: NOT_FOUND, 자전거 AVAILABLE·7' in t
    return pairs('대여 요청을 보냈는데 답이 없어요', ('서버에 생긴 일', '바로 확인하면', '한참 뒤'), [
        ('멈췄다 깨어남', '응답 없음, 승인 [[없음]]', '승인됨', 'bad'), ('죽음', '응답 없음, 승인 [[없음]]', '승인 없음', 'rest')],
        '서버가 멈췄든 죽었든 손님은 응답 없음을 보고 조회하면 승인이 없는데, 멈춘 서버는 깨어난 뒤 승인을 끝내고 죽은 서버는 끝내 승인하지 않는 비교', widths=(152, 330, 142))

@figure('cc-24-3_늦게_따라오는_복제본')
def f():
    t = app('ReadReplica'); assert '원본에 승인한 직후: 원본 HELD·8, 복제본 AVAILABLE·7' in t
    return race('방금 빌렸는데 "빌릴 수 있음"이 보여요', slots=5, now=2, times=['', '', '', '', ''], desc='원본에 승인을 쓴 직후 복제본에서 읽으면 아직 빌릴 수 있음 7번이 보이고, 복제본은 2초 뒤에야 빌림 8번이 되는 시간표',
        rows=[state('원본', (0, 1, '있음·7', 'plain'), (1, 5, '빌림·8', 'good')),
              lane('손님', (1, '대여', '', 'main', 'w^'), (2, '내 대여 보기', '없네요?', 'bad', 'r'), (4, '다시 보기', '이제 보임', 'good', 'r')),
              state('복제본', (0, 3, '있음·7', 'plain'), (3, 5, '빌림·8', 'good'), sub='')])

@figure('cc-24-4_과반이_정해요')
def f():
    t = app('quorum'); assert "첫째에 '닫힘' 쓰기(과반 쪽): OK" in t and '셋째에 쓰기(혼자): 실패' in t and '셋째에서 가진 값 그냥 읽기: 열림' in t
    f = Figure('셋 가운데 하나가 떨어졌어요', 270, '이어진 두 대는 과반이라 닫힘을 새로 쓸 수 있고, 떨어진 한 대는 쓰기와 최신 읽기를 거절하며 그냥 읽으면 옛 값 열림을 답하는 그림')
    f.panel(24, 58, 372, 188, '과반 · 두 대', 'good'); f.panel(452, 58, 244, 188, '혼자 · 한 대', 'bad')
    f.box(44, 98, 150, 46, '닫힘', sub='첫째', tone='good', size=15); f.box(226, 98, 150, 46, '닫힘', sub='둘째', tone='good', size=15); f.line(194, 121, 226, 121, 'good', width=2)
    f.box(499, 98, 150, 46, '열림', sub='셋째', tone='plain', size=15)
    f.line(396, 121, 452, 121, 'bad', dashed=True, width=2); f.text(424, 128, '✕', 20, 'bad', True, 'middle')
    mark(f, 44, 174, True, '새로 쓰기'); mark(f, 44, 200, True, '최신 값 읽기')
    mark(f, 472, 174, False, '새로 쓰기'); mark(f, 472, 200, False, '최신 값 읽기'); f.text(472, 226, '그냥 읽으면 옛 값', 14, 'rest', True)
    f.h = 260
    return f

@figure('cc-24-5_끊긴_것과_느린_것')
def f():
    f = Figure('답이 안 와요. 무엇을 고를까요?', 236, '서로 끊긴 동안에는 거절하거나 옛 값일 수 있는 답을 주는 두 가지뿐이고, 이어져 있는데 느린 경우에는 기다리면 최신 값을 줄 수 있는 갈림길')
    f.box(24, 72, 150, 52, '서로 끊김', sub='CAP의 상황', tone='bad'); f.box(24, 158, 150, 52, '이어짐, 느림', sub='CAP 밖의 문제', tone='plan')
    f.arrow(174, 88, 250, 80, tone='rest'); f.arrow(174, 108, 250, 120, tone='rest'); f.arrow(174, 184, 250, 184, tone='rest')
    f.box(250, 58, 200, 38, '거절해요', tone='main', size=14); f.box(250, 104, 200, 38, '아는 값으로 답해요', tone='main', size=14); f.box(250, 165, 200, 38, '기다려요', tone='main', size=14)
    f.text(468, 82, '최신은 지킴, 손님은 막힘', 14, 'rest', True); f.text(468, 128, '손님은 됨, 옛 값일 수 있음', 14, 'rest', True); f.text(468, 189, '최신, 대신 느린 응답', 14, 'rest', True)
    f.h = 228
    return f

# ---- 25장 ----
@figure('cc-25-1_락의_수명')
def f():
    return race('락은 일이 끝날 때가 아니라 시간이 되면 사라져요', slots=5, now=2, times=[''] * 5, desc='A가 0.5초짜리 락을 잡고 1.2초 일하는 동안 락이 먼저 사라져 B도 락을 잡고, 두 작업자가 함께 일하는 구간이 생기는 시간표',
        rows=[lane('A', (0, '일하는 중', '끝났다고 듣지 못함', 'main', '', 4)),
              state('락', (0, 2, 'A의 것 · 0.5초', 'main'), (2, 5, 'B의 것', 'shared')),
              lane('B', (0, '기다림', '', None, '', 2), (2, '일하는 중', '나도 락이 있어요', 'bad', 'w^', 3))])

@figure('cc-25-2_락을_놓는_세_방법')
def f():
    t = app('WrongRelease'); assert '그냥 지우면: 1개 지움, 주인 없음' in t and '확인할 때 주인 A, 1개 지움, 주인 없음' in t and '0개 지움, 주인 B, C가 잡기 실패' in t
    return pairs('늦게 끝난 A가 락을 놓아요. 지금 주인은 B예요', ('놓는 방법', 'A가 보낸 것', 'B의 락'), [
        ('그냥 지움', '[[DEL lock:J1]]', '지워짐', 'bad'), ('읽고 나서 지움', '[[GET]] → A\n(그 사이 B가 잡음)\n[[DEL]]', '지워짐', 'bad'), ('한 번에', '[[값이 A이면 지움]]', '남음', 'good')],
        '늦은 A가 락을 그냥 지우거나 읽어서 확인한 뒤 따로 지우면 B의 락이 지워지고, 확인과 삭제를 한 번에 하면 B의 락이 남는 비교', widths=(152, 330, 142))

@figure('cc-25-3_기한을_미뤄도')
def f():
    t = app('ShortLease'); assert t.count('성공(둘이 함께 일함)') == 2
    f = Figure('일은 1.2초, 락은 0.5초', 268, '미루지 않으면 0.5초부터 락이 비고, 0.15초마다 미루면 일이 끝날 때까지 락이 이어지고, 미루던 프로세스가 멈추면 다시 락이 비어 다른 작업자가 잡는 세 막대')
    k, x0 = 380, 190
    for s in (0, .5, 1.0): f.text(x0 + s * k, 72, f'{s:g}초', 13, 'rest', anchor='middle')
    for i, (n, held, tone, res) in enumerate((('미루지 않음', .5, 'bad', '둘이 함께'), ('계속 미룸', 1.2, 'good', 'A 혼자'), ('미루다 멈춤', .5, 'bad', '둘이 함께'))):
        y = 84 + i * 58; f.text(24, y + 26, n, 14, 'plain', True)
        bar(f, x0, x0 + held * k, y, 'A의 락', 'main', 40)
        if held < 1: bar(f, x0 + .8 * k, x0 + 1.2 * k, y, 'B의 락', 'bad', 40); bar(f, x0 + held * k, x0 + .8 * k, y, '비었음', None, 40)
        f.text(x0 + 1.2 * k + 6, y + 26, res, 13, tone, True, room=66)
    f.h = 262
    return f

@figure('cc-25-4_복제되기_전에_죽음')
def f():
    t = app('failover'); assert 'B가 새 원본에서 락: OK' in t and '지금 락의 주인: B' in t
    return race('원본이 죽자 락도 사라졌어요', slots=5, now=3, times=[''] * 5, desc='A가 원본 Redis에서 락을 잡았지만 복제본에 전해지기 전에 원본이 죽고, 복제본이 새 원본이 되자 B도 락을 잡는 시간표',
        rows=[lane('A', (0, '락 잡음', 'OK', 'main', 'w'), (1, '일하는 중', '락이 있다고 믿음', 'main', '', 4)),
              state('원본', (0, 2, 'A의 락', 'main'), (2, 5, '죽음', 'bad')),
              state('복제본', (0, 3, '비었음', 'plain'), (3, 5, 'B의 락', 'bad')),
              lane('B', (3, '락 잡음', 'OK', 'bad', 'w^'), (4, '일하는 중', '', 'bad', ''))])

@figure('cc-25-5_락이_필요한_일')
def f():
    t = app('LockOrNot'); assert '락 없이 DB의 조건만: 성공 1명' in t and '락만 믿고 DB에는 조건 없이, 락이 먼저 끝나면: 성공 2명' in t and '락 없이: 계산 3번' in t and '락으로 하나만: 계산 1번' in t
    f = Figure('틀리면 안 되는 일, 두 번 하면 아까운 일', 272, '대여 승인은 DB 조건만으로 한 명이고 락만 믿으면 두 명이 될 수 있으며, 통계 계산은 락이 없으면 세 번 있으면 한 번 계산하고 답은 같은 비교')
    for x, name, sub, rows in ((24, '대여 승인', '성공한 회원', (('DB의 조건만', '1명', 'good'), ('락만', '2명', 'bad'))), (372, '무거운 통계', '계산한 횟수', (('락 없이', '3번, 답은 같음', 'plan'), ('락으로 하나만', '1번', 'good')))):
        f.panel(x, 58, 324, 190, name, 'rest'); f.text(x + 14, 104, sub, 13, 'rest')
        for i, (a, b, tone) in enumerate(rows):
            y = 118 + i * 60; f.box(x + 14, y, 136, 46, a, tone='plain', size=14); f.arrow(x + 150, y + 23, x + 178, y + 23, tone='rest'); f.box(x + 178, y, 132, 46, b, tone=tone, size=14)
    f.h = 260
    return f

# ---- 26장 ----
@figure('cc-26-1_번호가_작은_늦은_쓰기')
def f():
    t = first('Fencing'); assert 'A 받음 41, 멈춤. B 받음 42, 저장 1행' in t and '깨어난 A: 저장 0행, 마지막 결과 B의 값' in t
    return race('깨어난 A의 번호는 41, 저장된 번호는 42', slots=5, now=4, times=[''] * 5, desc='A가 41번을 받고 멈춘 사이 B가 42번을 받아 저장하고, 깨어난 A가 41번으로 저장하려다 0행이 되어 B의 값이 남는 시간표',
        rows=[lane('A', (0, '41번 받음', '', 'main', ''), (1, '멈춤', '', None, '', 3), (4, '저장', '41 > 42?', 'bad', 'x')),
              state('결과', (0, 3, '40 · 처음 값', 'plain'), (3, 5, '42 · B의 값', 'good')),
              lane('B', (2, '42번 받음', 'A의 임대가 끝남', 'plan', ''), (3, '저장', '42 > 40', 'good', 'w^'))])

@figure('cc-26-2_누가_막아야_하나')
def f():
    t = first('Fencing'); ends = re.findall(r'마지막 결과 (.+)', t); assert ends == ['A의 값', 'A의 값', 'B의 값']
    return pairs('B가 저장한 뒤에 A가 깨어났어요', ('막는 곳', 'A가 한 일', '남은 결과'), [
        ('아무도 안 막음', '그냥 저장', 'A의 옛 값', 'bad'), ('A가 스스로 확인', '[[아직 내 임대]] 확인\n(여기서 멈춤)\n저장', 'A의 옛 값', 'bad'), ('저장하는 자리', '저장. [[41은 42보다 작음]]', 'B의 값', 'good')],
        '아무도 막지 않거나 A가 저장 직전에 스스로 확인하면 A의 옛 값이 남고, 저장하는 자리가 번호를 견주면 B의 값이 남는 비교', widths=(152, 330, 142))

@figure('cc-26-3_이름표와_번호표')
def f():
    f = Figure('임대에는 두 가지가 적혀요', 218, '소유자 값은 락을 놓거나 미룰 때 내 것인지 묻는 데 쓰고, 커지기만 하는 번호는 결과를 저장할 때 더 새 권한인지 묻는 데 쓰는 비교')
    for i, (n, v, q, where, tone) in enumerate((('소유자 값', 'A-7f3c', '내 것인가요?', '놓을 때, 미룰 때', 'main'), ('번호', '41 < 42', '더 새 것인가요?', '결과를 저장할 때', 'shared'))):
        y = 62 + i * 74; f.text(24, y + 34, n, 15, 'plain', True); f.box(126, y, 130, 54, v, tone=tone, size=17, code=True); f.arrow(256, y + 27, 300, y + 27); f.box(300, y, 170, 54, q, tone='plain', size=15); f.arrow(470, y + 27, 514, y + 27); f.box(514, y, 182, 54, where, tone='good', size=14)
    f.h = 208
    return f

@figure('cc-26-4_번호로도_못_막는_때')
def f():
    t = first('TokenCases')
    for s in ('A의 41번 저장 1행, 그다음 B의 42번 저장 1행', '새 작업자 C가 41번을 받음, 저장 0행', 'D 저장 1행, E 저장 0행', '첫 번째 1행, 두 번째 0행'): assert s in t
    f = Figure('저장하는 자리는 받은 번호만 알아요', 296, '더 새 번호가 아직 저장하지 않았으면 41번도 받아들이고, 번호가 되돌아가면 새 작업자가 못 쓰고, 발급자가 둘이면 같은 번호가 두 장이고, 한 번호로 두 번 쓰면 둘째가 막히는 표')
    rows = (('42번이 아직 안 썼음', '41번 저장', '받아들임', 'plan'), ('번호가 41로 되돌아감', '새 작업자 저장', '0행', 'bad'), ('43번이 두 장', '둘째 43번 저장', '0행', 'bad'), ('44번으로 두 번 씀', '둘째 저장', '0행', 'bad'))
    for i, (a, b, c, tone) in enumerate(rows):
        y = 58 + i * 56; f.box(24, y, 226, 44, a, tone='plain', size=14); f.arrow(250, y + 22, 292, y + 22, tone='rest'); f.box(292, y, 190, 44, b, tone='main', size=14); f.arrow(482, y + 22, 524, y + 22, tone='rest'); f.box(524, y, 172, 44, c, tone=tone, size=15)
    f.h = 288
    return f

@figure('cc-26-5_번호를_모르는_장치')
def f():
    f = Figure('장치는 번호를 몰라요. 문 앞에서 견줘요', 214, '작업자 A의 41번과 작업자 B의 42번이 장치로 바로 가지 않고 번호를 견주는 문지기 하나를 지나, 42번 명령만 장치에 전해지는 그림')
    f.box(24, 66, 130, 48, 'A · 41번', tone='bad'); f.box(24, 134, 130, 48, 'B · 42번', tone='good')
    f.arrow(154, 90, 258, 112, tone='bad'); f.arrow(154, 158, 258, 136, tone='good')
    f.box(258, 90, 180, 68, '문지기 하나', sub='마지막 번호 42', tone='shared'); f.arrow(438, 124, 560, 124, '42번만', tone='good'); f.box(560, 96, 136, 56, '자물쇠', sub='번호를 모름', tone='rest')
    f.text(206, 84, '✕', 18, 'bad', True, 'middle')
    f.h = 206
    return f

# ---- 27장 ----
@figure('cc-27-1_실행_횟수와_부과_횟수')
def f():
    t = first('ThreePods'); assert '그냥 셋을 띄우면: 정시 3번에 실행 9번' in t and t.count('순액 800원') == 2
    f = Figure('정시 세 번, Pod 셋', 244, 'Pod 셋이 정시마다 모두 실행해 9번 실행되지만, 구간마다 유일 키가 있는 원장에는 네 줄 800원만 남는 그림')
    for i in range(3): f.box(24, 66 + i * 54, 110, 42, f'Pod {i + 1}', tone='main', size=15); f.arrow(134, 87 + i * 54, 206, 141 if i == 1 else 124 + i * 17, tone='rest')
    f.box(206, 104, 140, 74, '실행 9번', sub='', tone='plan', size=19); f.arrow(346, 141, 404, 141, tone='good')
    table(f, 404, 84, (('구간', 120), ('금액', 172)), tuple((str(n), '200원') for n in (1, 2, 3, 4)), name='원장', tone='good', h=26)
    f.text(550, 230, '부과 4건, 800원', 15, 'good', True, 'middle')
    f.h = 242
    return f

@figure('cc-27-2_요금의_시간축')
def f():
    t = app('FeeTable'); assert re.search(r'10:31:00 +10:15:37 +2 +400원', t) and re.search(r'10:31:00 +모름 +4 +800원', t)
    f = Figure('09:00:37에 빌려 10:15:37에 반납했어요', 236, '9시 0분 37초부터 60분은 무료이고, 10시 0분 37초부터 10분 구간마다 200원씩 붙어 반납한 10시 15분 37초까지 두 구간 400원이며, 그 뒤 두 구간은 부과하지 않는 시간축')
    x0, x1 = 24, 266; w = 100
    bar(f, x0, x1, 96, '무료 60분', 'rest', 44)
    for i in range(4): bar(f, x1 + i * w + 2, x1 + (i + 1) * w - 2, 96, f'{i + 1}구간', 'main' if i < 2 else 'plain', 44)
    f.text(x0, 84, '09:00:37', 13, 'plain', True); f.text(x1, 84, '10:00:37', 13, 'plain', True, 'middle')
    for i in range(1, 4): f.text(x1 + i * w, 84, f'10:{i}0:37', 13, 'rest', anchor='middle')
    r = x1 + 1.5 * w; f.line(r, 90, r, 168, 'bad', width=2.5); f.text(r, 186, '반납 10:15:37', 14, 'bad', True, 'middle')
    n = x1 + w * (1823 / 600); f.line(n, 90, n, 168, 'rest', dashed=True, width=2); f.text(n + 4, 186, '실행 10:31:00', 14, 'rest', True, 'middle')
    f.text(x1 + w, 214, '200원 + 200원 = 400원', 15, 'main', True, 'middle')
    f.h = 230
    return f

@figure('cc-27-3_지우지_않고_고쳐요')
def f():
    t = first('Charging'); assert '늦은 반납 통지, 보정 2건: 부과 [1, 2, 3, 4] 보정 [3, 4] 순액 400원' in t and '같은 통지 또 도착, 보정 0건' in t
    f = Figure('반납을 늦게 알았어요', 268, '반납을 모르고 네 구간 800원을 부과했다가 늦은 반납 통지를 받으면 3구간과 4구간에 각각 마이너스 200원을 한 번씩 적어 순액이 400원이 되는 원장')
    at = table(f, 24, 82, (('구간', 80), ('부과', 110)), (('1', '200원'), ('2', '200원'), ('3', '200원'), ('4', '200원')), name='부과 원장', tone='main', h=32, tones={2: 'bad', 3: 'bad'})
    f.text(119, 258, '800원', 16, 'bad', True, 'middle')
    f.arrow(214, at(2), 300, at(2), tone='bad'); f.arrow(214, at(3), 300, at(3), tone='bad'); f.text(257, 140, '늦은 반납', 13, 'bad', True, 'middle')
    b = table(f, 300, 146, (('구간', 80), ('보정', 110)), (('3', '−200원'), ('4', '−200원')), name='보정 이력', tone='plan', h=32, tones={0: 'plan', 1: 'plan'})
    f.text(395, 258, '−400원', 16, 'plan', True, 'middle')
    f.arrow(490, 188, 548, 188, tone='good'); f.box(548, 158, 148, 60, '순액 400원', sub='통지가 또 와도 그대로', tone='good')
    f.h = 266
    return f

@figure('cc-27-4_늦은_부과와_반납')
def f():
    t = first('LateCharge'); assert '잠그지 않으면: 반납 처리는 먼저 끝남, 부과 [1, 2, 3, 4] 순액 800원' in t
    return race('보정할 것이 없다고 한 뒤에 부과됐어요', slots=4, now=3, times=[''] * 4, desc='부과 작업이 반납을 모르는 채 읽고 멈춘 사이 반납 처리가 원장이 비어 있어 보정 0건으로 끝나고, 부과가 네 구간 800원을 넣는 시간표',
        rows=[lane('부과 작업', (0, '대여를 읽음', '반납 모름', 'main', 'r'), (1, '멈춤', '', None, '', 2), (3, '네 구간 넣음', '', 'bad', 'w')),
              state('원장', (0, 3, '비었음', 'plain'), (3, 4, '800원', 'bad')),
              lane('반납 처리', (1, '10:15:37 적음', '', 'plan', ''), (2, '보정할 것?', '0건', 'plan', 'r^'))])

@figure('cc-27-5_일이_주기보다_길면')
def f():
    v = re.findall(r'^(.+): 정시 9번 가운데 시작 (\d+)번, 한꺼번에 도는 일 최대 (\d+)개', app('SlowTick'), re.M); assert [r[1:] for r in v] == [('3', '1'), ('3', '1'), ('9', '3')]
    f = Figure('매초 울리는데 일은 2.5초 걸려요', 268, '스레드 풀 스케줄러는 앞의 일이 끝날 때까지 정시를 건너뛰어 아홉 번 가운데 세 번만 시작하고, 가상 스레드 스케줄러는 정시마다 새로 시작해 한꺼번에 세 개가 겹치는 비교')
    x0, k = 196, 80
    for s in range(6): f.text(x0 + s * k, 74, f'{s}초', 13, 'rest', anchor='middle'); f.line(x0 + s * k, 80, x0 + s * k, 246, 'rest', dashed=True)
    f.text(24, 108, '스레드 풀', 14, 'plain', True); f.text(24, 128, '9번 중 3번 시작', 13, 'plan', True)
    for s in (0, 3): bar(f, x0 + s * k, x0 + min(s + 2.5, 6.2) * k, 92, '일', 'plan', 34)
    f.text(24, 188, '가상 스레드', 14, 'plain', True); f.text(24, 208, '9번 시작, 3개 겹침', 13, 'bad', True)
    for s in range(6): bar(f, x0 + s * k, x0 + min(s + 2.5, 6.2) * k, 146 + (s % 3) * 34, '일', 'bad', 28)
    f.h = 258
    return f

@figure('cc-27-6_건너뛰며_나눠요')
def f():
    v = re.findall(r'^  (FOR UPDATE.*): 묶음 처리 6번, 두 번 처리한 일 0개, ([\d.]+)초', first('SkipLocked'), re.M); assert len(v) == 2
    f = Figure('할 일 30개, 작업자 셋, 다섯 개씩', 250, f'앞 사람이 잠근 줄을 기다리면 묶음 여섯 개를 차례로 해 {v[0][1]}초, 잠긴 줄을 건너뛰면 셋이 나란히 해 {v[1][1]}초 걸리는 비교')
    k, x0 = 78, 150
    for i, (name, tone, rows) in enumerate((('기다림', 'bad', ((0, 3), (1, 4), (2, 5))), ('건너뜀', 'good', ((0, 1), (0, 1), (0, 1))))):
        top = 62 + i * 96; f.text(24, top + 36, name, 15, 'plain', True); f.text(24, top + 58, v[i][1] + '초', 15, tone, True)
        for w, slots in enumerate(rows):
            y = top + w * 28; f.text(x0 - 22, y + 17, 'ABC'[w], 13, 'rest', True)
            for s in (slots if i == 0 else (0, 1)): bar(f, x0 + s * k + 1, x0 + (s + 1) * k - 1, y, '5개', 'main' if i == 0 else 'good', 24, 13)
            if i == 0 and slots[0]: bar(f, x0, x0 + slots[0] * k - 1, y, '', None, 24)
            if i == 0: bar(f, x0 + (slots[0] + 1) * k, x0 + slots[1] * k - 1, y, '', None, 24)
    f.h = 246
    return f
