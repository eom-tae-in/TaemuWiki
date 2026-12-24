"""2부(04~07장)의 그림. 값은 _실습/기록의 java/TwoGroups, SharedName, Gaps, Ends, SmallerTwoWays, WhenDeleted, LostPosition, BytesPerPartition, MapState, Ghost에서 옮겼어요."""
import re

from kf_fig import G, N, X, Figure, bar, figure, hbars, lane, log, matrix, plog, race, state, steps

# ---- 04장 ----
@figure('kf-04-1_같은_줄_다른_책갈피')
def f():
    f = Figure('줄은 그대로 있고, 책갈피만 따로 움직여요', 232, '파티션 0에 세 줄이 있고 보상 그룹의 저장한 위치는 1, 통계 그룹의 저장한 위치는 3인 그림')
    plog(f, 150, 106, ['E1, 200', 'E2, 200', 'E1, 900'], cw=130, name='파티션 0', marks=[(1, '보상 그룹: 다음은 1', 'main', 'top'), (3, '통계 그룹: 다음은 3', 'good', 'top')])
    f.text(150, 206, '읽는 쪽은 줄을 지우지 않아요', 14, 'rest'); return f

@figure('kf-04-2_같은_이름이면_나눠_가져요')
def f():
    f = Figure('group.id가 같으면 나눠 갖고, 다르면 모두 받아요', 268, '같은 group.id를 쓴 보상과 통계는 반납 여섯 건을 세 건씩 나눠 받고, 다른 group.id를 쓰면 각자 여섯 건을 받는 비교')
    for x, t, a, b, tone in ((24, '이름이 같을 때', 'E2, E4, E6', 'E1, E3, E5', 'bad'), (372, '이름이 다를 때', '6건 모두', '6건 모두', 'good')):
        f.panel(x, 62, 324, 186, t, tone)
        f.box(x + 16, 112, 96, 100, '반납 6건', sub='파티션 둘', tone='shared', size=14)
        for i, (who, got) in enumerate((('보상', a), ('통계', b))):
            y = 104 + i * 66; f.arrow(x + 112, 162, x + 148, y + 26, tone=tone); f.box(x + 148, y, 162, 52, who, sub=got, tone=tone, size=14)
    return f

@figure('kf-04-3_큐와_로그')
def f():
    return matrix('읽은 뒤에 무엇이 남나', '', ('작업 큐', 'Kafka의 로그'), [
        ('처리한 메시지', [N('지워져요'), G('그대로 있어요')]),
        ('진도를 아는 쪽', [N('큐가 메시지마다'), G('그룹이 번호 하나로')]),
        ('새 서비스가 오면', [N('지난 것은 못 봐요'), G('남은 것부터 다시')]),
        ('언제 지우나', [N('확인을 받으면'), G('기간이나 크기로')])],
        '', '작업 큐와 Kafka 로그를 처리한 메시지, 진도, 새 서비스, 지우는 때로 비교', first=170, h=40)

# ---- 05장 ----
@figure('kf-05-1_12_다음_15')
def f():
    f = Figure('번호는 이어져 있는데 보이는 것만 띄엄띄엄이에요', 246, '오프셋 11, 12 다음에 취소된 레코드 13과 취소 표시 14가 있고 15가 이어지는 파티션 기록')
    plog(f, 122, 112, ['반납 11', '반납 12', ('취소할 반납', 'bad'), ('취소 표시', 'rest'), '반납 13'], cw=112, first=11, name='파티션 0', end=False, size=14,
         marks=[(13, '업무 소비자에게 안 보여요', 'bad', 'top')])
    f.text(122, 212, '읽히는 번호: 11, 12, 15', 15, 'main', True); return f

@figure('kf-05-2_어디까지가_끝일까')
def f():
    f = Figure('"끝"이라고 부르는 자리가 여럿이에요', 300, '앞의 두 줄이 지워져 시작 위치가 2이고, 열린 트랜잭션 5번 때문에 안정 위치가 5, 하이 워터마크가 8인 파티션')
    plog(f, 96, 128, [None, None, '2', '3', '4', ('미결정', 'now'), '6', '7'], cw=64, name='파티션 0', size=14,
         marks=[(2, '시작 위치 2', 'rest', 'top'), (5, '안정 위치 5', 'good', 'top'), (8, '하이 워터마크 8', 'main', 'top')])
    f.line(96 + 2 * 64, 212, 96 + 5 * 64 - 4, 212, 'good', width=5); f.text(96 + 2 * 64, 238, 'read_committed가 읽는 곳', 14, 'good', True)
    f.line(96 + 2 * 64, 254, 96 + 8 * 64 - 4, 254, 'main', width=5); f.text(96 + 2 * 64, 280, 'read_uncommitted가 읽는 곳', 14, 'main', True); return f

@figure('kf-05-3_색인으로_찾아가기')
def f():
    f = Figure('색인은 모든 번호가 아니라 띄엄띄엄 적혀 있어요', 300, '오프셋 50을 찾을 때 색인에서 50보다 작은 43번 항목의 8970바이트로 간 뒤 로그 파일을 앞으로 훑는 그림')
    f.text(24, 74, '50번을 찾아요', 15, 'plain', True)
    f.panel(24, 92, 236, 188, '색인 파일 (.index)', 'plan')
    for i, (o, p, tone) in enumerate((('23', '4,485', 'rest'), ('43', '8,970', 'now'), ('63', '13,455', 'rest'))):
        y = 128 + i * 46; f.box(40, y, 80, 38, f'{o}번', tone=tone, size=14); f.box(126, y, 118, 38, f'{p}바이트', tone=tone, size=14)
    f.panel(332, 92, 364, 188, '로그 파일 (.log)', 'shared')
    f.arrow(260, 193, 348, 193, '점프', tone='now')
    for i, (t, tone) in enumerate((('43', 'now'), ('…', 'rest'), ('50', 'good'), ('…', 'rest'))): f.box(350 + i * 84, 168, 76, 48, t, tone=tone, size=14)
    f.arrow(388, 238, 596, 238, tone='good'); f.text(350, 264, '여기서부터 앞으로 훑어요', 14, 'good', True); return f

@figure('kf-05-4_줄이는_두_가지')
def f():
    b = [int(x.replace(',', '')) for x in re.findall(r'디스크 ([\d,]+)바이트', log('java/SmallerTwoWays'))]
    kb = lambda v: f'{v / 1000:.1f}KB'
    return matrix('압축은 바이트를, 로그 정리는 줄을 줄여요', '상태 1,000건', ('읽히는 줄', '디스크'), [
        ('그대로', [N('1,000'), N(kb(b[0]))]),
        (('압축', 'compression'), [G('1,000'), G(kb(b[1]))]),
        (('로그 정리', 'compaction'), [('11', 'now'), (kb(b[2]), 'now')])],
        '', '자전거 상태 1,000건을 그대로, 압축, 로그 정리로 저장했을 때 읽히는 줄 수와 디스크 크기 비교', first=190, h=48)

# ---- 06장 ----
@figure('kf-06-1_서랍째_버려요')
def f():
    f = Figure('레코드가 아니라 파일째 지워요', 306, '한 세그먼트 안에서 가장 늦은 레코드가 3초를 넘지 않으면 오래된 레코드도 함께 남는 그림. 보존 3초')
    for i, (t, ages, verdict, tone) in enumerate((('닫힌 세그먼트', ('6초 전', '5.5초 전', '5초 전'), '가장 늦은 것도 3초를 넘음: 삭제', 'bad'), ('쓰는 세그먼트', ('4초 전', '2초 전', '방금'), '방금 온 것이 있음: 4초 된 것도 남음', 'good'))):
        y = 62 + i * 118; f.panel(24, y, 672, 104, t, 'shared' if i else 'rest')
        for k, a in enumerate(ages): f.box(40 + k * 106, y + 40, 98, 46, a, tone='rest' if i == 0 else 'main', size=14)
        f.text(372, y + 68, verdict, 14, tone, True, room=316)
    return f

@figure('kf-06-2_가장_오래_버틴_레코드')
def f():
    f = Figure('일주일 보존인데 두 주 가까이 남을 수 있어요', 266, '세그먼트가 열린 첫날 들어온 레코드는 7일 뒤 세그먼트가 닫히고 다시 7일이 지나야 지워질 자격이 생긴다는 시간 막대')
    x = lambda d: 118 + d * 38
    f.text(24, 105, '세그먼트', 14, 'plain', True); bar(f, x(0), x(7), 85, '쓰는 중', 'shared'); bar(f, x(7), x(14), 85, '닫힌 채 보존 7일', 'main'); bar(f, x(14), x(15.1), 85, '삭제', 'bad')
    f.text(24, 153, '첫 레코드', 14, 'plain', True); bar(f, x(0), x(14), 133, '14일쯤 살아요', 'good')
    f.text(24, 201, '끝 레코드', 14, 'plain', True); bar(f, x(7), x(14), 181, '7일쯤 살아요', 'main')
    for d in (0, 7, 14): f.line(x(d), 76, x(d), 222, 'rest', dashed=True, width=1); f.text(x(d), 242, f'{d}일', 13, 'rest', anchor='middle')
    return f

@figure('kf-06-3_저장한_자리가_사라졌어요')
def f():
    f = Figure('저장한 위치 2가 이미 지워진 자리예요', 326, '0번부터 4번까지 지워지고 5번부터 7번이 남았을 때 earliest는 5, latest는 8에서 시작하고 none은 멈추는 그림')
    mid = plog(f, 118, 118, [None] * 5 + ['5', '6', '7'], cw=62, name='파티션 0', marks=[(2, '저장한 위치 2', 'bad', 'top')])
    for i, (n, to, t, tone) in enumerate((('earliest', 5, '3건을 건너뛰고 시작', 'now'), ('latest', 8, '6건을 건너뛰고 기다림', 'bad'), ('none', None, '예외를 내고 멈춤', 'good'))):
        y = 208 + i * 38; f.text(24, y + 5, n, 14, 'plain', True, code=True)
        if to: f.arrow(mid(2), y, mid(to), y, tone=tone); f.text(mid(to) + 10 if to < 8 else mid(2) + 20, y + 5 if to < 8 else y - 8, t, 14, tone, True)
        else: f.text(mid(2) - 6, y + 5, '✕ ' + t, 14, tone, True)
    return f

@figure('kf-06-4_파티션마다_한도')
def f():
    v = [float(x) for x in re.findall(r'파티션 \d  ([\d.]+)MB', log('java/BytesPerPartition'))]; s = float(re.search(r'토픽 전체  ([\d.]+)MB', log('java/BytesPerPartition'))[1])
    return hbars('retention.bytes를 2MB로 적었어요', [('적은 한도', 2, 'plan', '2MB')] + [(f'파티션 {i}', x, 'main', f'{x}MB') for i, x in enumerate(v)] + [('토픽 전체', s, 'bad', f'{s}MB')],
                 '파티션마다 2.9MB씩 남아 토픽 전체로는 8.8MB인 막대 그래프', left=120)

# ---- 07장 ----
@figure('kf-07-1_키마다_마지막만')
def f():
    f = Figure('키마다 가장 나중 것만 남기고, 번호는 그대로예요', 268, '여섯 줄 가운데 A:B17의 앞선 상태 셋이 지워지고 1번, 3번, 5번만 남는 로그 정리 전후')
    a, b, c = 'main', 'shared', 'plan'
    plog(f, 104, 74, [('A:B17=7', a), ('B:B17=3', b), ('A:B17=8', a), ('A:B21=1', c), ('A:B17=9', a), ('A:B17=10', a)], cw=98, name='정리 전', end=False, size=13)
    plog(f, 104, 184, [None, ('B:B17=3', b), None, ('A:B21=1', c), None, ('A:B17=10', a)], cw=98, name='정리 뒤', end=False, size=13)
    return f

@figure('kf-07-2_유령_자전거')
def f():
    return race('폐기했다는 소식을 놓친 화면에 유령이 남아요', [
        lane('관리자', (1, 'B21 폐기', '', 'good', 'w')),
        state('토픽의 B21', (0, 1, '1', 'shared'), (1, 3, '삭제 표시', 'now'), (3, 5, '아무것도 없음', 'rest')),
        lane('이어서 읽기', (0, 'B21 그림', '', 'main', 'r'), (1, '꺼져 있음', '', None, '', 3), (4, 'B21 그대로', '', 'bad', 'r')),
        lane('처음부터', (4, 'B21 없음', '', 'good'))],
        5, '', '화면이 꺼진 사이 삭제 표시가 적혔다가 사라져서, 이어 읽은 화면에는 B21이 남고 처음부터 읽은 화면에는 없는 시간표', left=118, now=4)

@figure('kf-07-3_무엇에_어떤_정책')
def f():
    return steps('"옛것이 없어도 답할 수 있나"로 골라요', ('데이터', '물어볼 것', '정책'), [
        ('지도 상태', 'B17은 지금 어디에 있나?\n마지막 하나면 충분해요', 'compact', 'good'),
        ('지급 이력', '왜 1,200점인가?\n모든 줄이 필요해요', 'delete\n길게', 'main'),
        ('반납 사건', '지난주 통계를 다시 셀까?\n기간 안의 모든 줄', 'delete\n기간만큼', 'main')],
        '', '지도 상태는 compact, 지급 이력과 반납 사건은 delete를 고르는 기준', widths=(120, 330, 150))

