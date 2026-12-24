"""10부(36~39장)의 그림. 값은 _실습/기록/app/의 design-*.txt와 capstone-*.txt에서 읽어요."""
from cc_fig import Figure, bar, figure, lane, mark, race, record, state, table

import re

def design(name): return record('app/design-' + name)
def app(name): return record('app/capstone-' + name)
def first(text): return text.split('[PostgreSQL 17')[0]

# ---- 36장 ----
@figure('cc-36-1_자물쇠가_둘')
def f():
    t = design('OneOrTwo'); assert t.count('서버 안 자물쇠 | 한 대: 13개 통과 | 두 대: 12개 통과, 실패 T3') == 2
    f = Figure('서버가 둘이면, 서버 안 자물쇠도 둘이에요', 262, '왼쪽은 서버 두 대가 저마다 자기 자물쇠를 잡고 B17을 함께 바꿔 두 명이 승인되고, 오른쪽은 두 서버가 DB의 조건 하나를 지나 한 명만 승인되는 비교')
    for x, n in ((24, '서버 안 자물쇠'), (372, 'DB의 조건')): f.panel(x, 54, 324, 194, n, 'rest')
    for x, mine in ((24, True), (372, False)):
        for i, s in enumerate(('서버 1', '서버 2')):
            bx = x + 16 + i * 152; f.box(bx, 90, 140, 52, s, sub='자물쇠 잡음' if mine else '', tone='main', size=15)
        for i in range(2):
            fx = x + 86 + i * 152
            f.arrow(fx, 142, x + 140 + i * 44, 184, tone='bad' if mine else ('good' if i == 0 else 'rest'), dashed=not mine and i == 1)
        f.box(x + 62, 184, 200, 50, 'B17', sub='두 명 승인' if mine else '한 명만 승인', tone='bad' if mine else 'good', size=16)
    f.text(372 + 226, 172, '✕ 0행', 13, 'bad', True)
    f.h = 260
    return f

@figure('cc-36-2_두_서버의_확인')
def f():
    t = first(design('OneOrTwo')); assert '두 대: 12개 통과, 실패 T3' in t
    return race('저마다 자물쇠를 잡고, 7번을 봤어요', slots=5, now=3, times=[''] * 5, left=100, desc='서버 1과 서버 2가 저마다 자기 자물쇠를 잡고 B17이 가능 7번인 것을 확인한 뒤, 서버 1이 8번으로 바꾸고 서버 2가 이어서 9번으로 바꿔 두 회원이 모두 승인되는 시간표',
        rows=[lane('서버 1', (0, '자물쇠', '', 'rest', ''), (1, '확인', '가능 · 7', 'main', 'r'), (2, 'U1 대여', '', 'good', 'w')),
              state('B17', (0, 2, '가능 · 7', 'plain'), (2, 3, 'U1 · 8', 'good'), (3, 5, 'U2 · 9', 'bad')),
              lane('서버 2', (0, '다른 자물쇠', '', 'rest', ''), (1, '확인', '가능 · 7', 'main', 'r^'), (3, 'U2 대여', '', 'bad', 'w^'))])

@figure('cc-36-3_덮어쓴_점검')
def f():
    t = design('AdminSql'); assert t.count('@Version | 번호를 안 올리는 SQL: 승인, 막은 것을 덮어씀, HELD·8') == 2 and t.count('조건부 UPDATE | 번호를 안 올리는 SQL: 거절 BIKE_UNAVAILABLE, HELD·7') == 2
    return race('번호가 그대로라서, 막아 둔 것을 못 봤어요', slots=4, now=2, times=[''] * 4, left=126, desc='승인 코드가 B17이 가능 7번인 것을 읽은 뒤, 관리 SQL이 번호를 올리지 않고 상태만 막음으로 바꾸자, 번호만 견주는 @Version이 막은 자전거를 U1에게 빌려주는 시간표',
        rows=[lane('@Version', (0, '확인', '가능 · 7', 'main', 'r'), (2, '7번이면 대여', '', 'bad', 'w')),
              state('B17', (0, 1, '가능 · 7', 'plain'), (1, 2, '막음 · 7', 'plan'), (2, 4, 'U1 · 8', 'bad')),
              lane('관리 SQL', (1, '고장이라 막음', '', 'plan', 'w^'))])

@figure('cc-36-4_하나씩_빼_보기')
def f():
    t = first(design('WithoutOne'))
    for s in ('상태 조건 | 관리 SQL이 끼어듦', '번호 조건 | 아무 시험도 못 잡음', '자전거·번호의 유일 제약 | 아무 시험도 못 잡음', '번호 조건 + 자전거·번호의 유일 제약 | T10', '요청 키의 유일 제약 | T8', '권한 확인 | T5'): assert '  ' + s in t, s
    f = Figure('하나를 빼면, 어느 시험이 알아챌까요?', 320, '지킴이를 하나씩 뺐을 때 알아챈 시험의 표. 상태 조건은 관리 SQL, 번호 조건과 유일 제약은 따로 빼면 없음이고 함께 빼면 늦은 작업, 요청 키의 유일 제약은 같은 키로 두 대, 한 트랜잭션은 커밋 전 실패가 알아챔')
    rows = (('상태 조건', '끼어든 관리 SQL'), ('번호 조건', '없음'), ('자전거 · 번호의 유일 제약', '없음'), ('번호 조건과 그 유일 제약 둘 다', '늦게 돌아온 작업'), ('요청 키의 유일 제약', '같은 키로 두 대를 동시에'), ('한 트랜잭션', '커밋 전 실패'), ('이전 결과 찾기', '다시 보낸 요청'))
    table(f, 24, 60, (('뺀 것', 330), ('알아챈 시험', 342)), rows, h=32, tones={(1, 1): 'bad', (2, 1): 'bad', (0, 1): 'good', (3, 1): 'good', (4, 1): 'good', (5, 1): 'good', (6, 1): 'good'}, size=15)
    f.h = 324
    return f

@figure('cc-36-5_함께_남는_셋')
def f():
    t = design('OneOrTwo'); assert t.count('고른 설계(Kotlin) | 한 대: 13개 통과 | 두 대: 13개 통과') == 2
    f = Figure('셋이 함께 남고, 자물쇠는 그다음에 불러요', 214, '한 트랜잭션 안에서 자전거를 조건부로 바꾸고 승인을 적고 자물쇠 명령을 적은 뒤 커밋하고, 커밋한 다음에 자물쇠를 부르는 그림')
    f.panel(24, 56, 484, 116, '한 트랜잭션', 'main')
    for i, (n, s) in enumerate((('자전거', '7번일 때만 8번으로'), ('승인', '같은 키면 멈춤'), ('자물쇠 명령', '아직 안 보냄'))): f.box(40 + i * 154, 92, 146, 62, n, sub=s, tone='shared', size=15)
    f.arrow(508, 122, 560, 122, tone='good'); f.text(534, 112, '커밋', 13, 'good', True, 'middle'); f.box(560, 92, 136, 62, '자물쇠', sub='열어', tone='plain', size=15)
    f.h = 184
    return f

@figure('cc-36-6_설계를_고르는_표')
def f():
    a, o = first(design('AdminSql')), first(design('OneOrTwo'))
    f = Figure('두 가지 질문에 모두 버틴 것은 셋이에요', 250, '서버 안 자물쇠는 두 대에서도 관리 SQL에서도 틀리고, @Version은 관리 SQL에서 틀리고, 조건부 UPDATE와 예약과 먼저 잠금은 둘 다 버티는 표')
    rows, tones = [], {}
    for i, n in enumerate(('서버 안 자물쇠', '@Version', '조건부 UPDATE', '예약', '먼저 잠금')):
        two = '실패' not in re.search(rf'  {n} \|.*', o)[0]; admin = '덮어씀' not in re.search(rf'  {n} \|.*?\|', a)[0].replace('번호도', '')
        rows.append((n, '한 명만' if two else '두 명 승인', '알아챔' if admin else '덮어씀')); tones[(i, 1)] = 'good' if two else 'bad'; tones[(i, 2)] = 'good' if admin else 'bad'
    rows[4] = ('먼저 잠금', '한 명만', '기다리게 함')
    table(f, 24, 60, (('설계', 224), ('서버가 두 대', 224), ('번호를 안 올린 관리 SQL', 224)), rows, h=32, tones=tones, size=15)
    f.h = 256
    return f

# ---- 37장 ----
@figure('cc-37-1_어디서_꺼져도')
def f():
    t = app('EveryCrash'); assert t.count('순액 400원') == 18 and t.count('대사에서 찾은 문제 0건') == 18
    f = Figure('어디서 꺼져도, 앞의 기록에서 다시 시작해요', 268, '요금 작업은 요금 원장에 적고, 반납은 반납 시각과 정산과 소식을 함께 적고, 릴레이가 소식을 토픽으로 보내고, 보상 소비자가 지급과 지갑을 함께 적는 흐름. 화살표마다 꺼질 수 있는 자리가 표시됨')
    f.box(24, 66, 104, 56, '요금 작업', tone='main', size=15); f.arrow(128, 94, 196, 94, tone='bad', dashed=True); f.box(196, 66, 172, 56, '요금 원장', sub='구간마다 한 줄', tone='shared', size=15)
    f.box(24, 158, 104, 56, '반납', tone='main', size=15); f.arrow(128, 186, 196, 186, tone='bad', dashed=True); f.box(196, 158, 172, 56, '반납 시각과 소식', sub='정산까지 함께', tone='shared', size=15)
    f.arrow(282, 158, 282, 122, tone='plan'); f.text(292, 145, '모자라면 채움', 13, 'plan', True)
    f.arrow(368, 186, 424, 186, tone='bad', dashed=True); f.box(424, 158, 88, 56, '토픽', tone='rest', size=15); f.arrow(512, 186, 568, 186, tone='bad', dashed=True); f.box(568, 158, 128, 56, '보상 원장', sub='소식마다 한 번', tone='shared', size=15)
    for x, y in ((162, 84), (162, 176), (396, 176), (540, 176)): f.text(x, y, '✕', 16, 'bad', True, 'middle')
    f.text(24, 246, '✕ 꺼질 수 있는 자리', 13, 'bad', True); f.text(180, 246, '주황색: 다시 시작할 때 보는 기록', 13, 'shared', True)
    f.h = 262
    return f

@figure('cc-37-2_표시_전에_꺼진_릴레이')
def f():
    t = first(app('EveryCrash')); assert '소식을 보내고 표시 전 꺼짐' in t and '안 보낸 소식 1, 토픽 1' in t and '순액 400원, 토픽 2건, 보상 1건' in t
    return race('소식은 두 번 갔고, 보상은 한 번이에요', slots=5, now=1, times=[''] * 5, left=112, desc='릴레이가 소식을 보내고 보냈다고 표시하기 전에 꺼져서 다음 릴레이가 같은 소식을 또 보내고, 보상 소비자는 첫 소식에 200점을 주고 둘째 소식은 이미 받았다고 넘기는 시간표',
        rows=[lane('릴레이', (0, '보냄', '', 'main', 'w'), (1, '꺼짐', '표시 전', 'bad', ''), (2, '또 보냄', '표시가 없어서', 'plan', 'w')),
              state('토픽', (0, 2, '소식 1건', 'plain'), (2, 5, '같은 소식 2건', 'plan')),
              lane('보상', (3, '200점', '', 'good', 'r^'), (4, '이미 받음', '', 'rest', 'r^'))])

@figure('cc-37-3_아무도_안_본_구간')
def f():
    t = first(app('Night')); assert '처음 만든 판(정산은 요금 작업에만)' in t
    f = Figure('반납한 뒤에는, 아무도 둘째 구간을 안 봤어요', 236, '10시 5분에 요금 작업이 첫 구간을 넣고 꺼진 뒤 10시 10분 37초에 둘째 구간이 시작되고 10시 15분 37초에 반납했는데, 다시 켜진 요금 작업은 타는 중인 대여만 골라서 둘째 구간이 빠지는 시간 그림')
    x = lambda m: 112 + (m - 0) * 18.6
    f.text(24, 91, '대여', 14, 'plain', True); f.box(x(0.6), 70, x(10.6) - x(0.6) - 3, 34, '구간 1', tone='good', size=14); f.box(x(10.6), 70, x(15.6) - x(10.6) - 3, 34, '구간 2', tone='bad', size=14)
    f.line(x(15.6), 62, x(15.6), 196, 'now', width=3); f.text(x(15.6) + 8, 92, '10:15 반납', 14, 'now', True)
    f.text(24, 161, '요금 작업', 14, 'plain', True); f.line(112, 156, 696, 156, 'plain', width=1.5)
    f.box(x(3.2), 134, 78, 44, '10:05', sub='1 넣음', tone='good', size=14); f.arrow(x(3.2) + 39, 134, x(3.2) + 39, 106, tone='good')
    f.box(x(8.4), 134, 78, 44, '꺼짐', tone='bad', size=14); f.box(x(21.4), 134, 184, 44, '10:31', sub='타는 중인 대여만 봄', tone='rest', size=14)
    f.text(x(10.6), 220, '200원이 빠졌어요', 15, 'bad', True)
    f.h = 236
    return f

@figure('cc-37-4_모자라면_채우고')
def f():
    t = first(app('EveryCrash')); assert '부과 [1, 2] 순액 400원' in t and '부과 [1, 2, 3, 4] 보정 [3, 4] 순액 400원' in t
    f = Figure('반납하는 순간, 모자라면 채우고 넘치면 되돌려요', 214, '반납할 때 원장에 구간 1만 있으면 2를 채우고, 1부터 4까지 있으면 3과 4를 반대로 적어, 둘 다 구간 1과 2의 400원이 되는 그림')
    for y, n, cells in ((66, '덜 적혔어요', (('1', 'plain'), ('+ 2', 'good'))), (134, '더 적혔어요', (('1', 'plain'), ('2', 'plain'), ('3 되돌림', 'plan'), ('4 되돌림', 'plan')))):
        f.text(24, y + 29, n, 15, 'plain', True)
        for i, (c, tone) in enumerate(cells): f.box(128 + i * 92, y, 84, 46, c, tone=tone, size=16)
        f.arrow(128 + len(cells) * 92, y + 23, 540, y + 23, tone='rest'); f.box(540, y, 156, 46, '400원', tone='good', size=16)
    f.h = 198
    return f

@figure('cc-37-5_밤새_죽여_보기')
def f():
    t = first(app('Night')); less = int(re.search(r'덜 받은 대여 (\d+)건', t)[1]); none = int(re.search(r'못 받은 대여 (\d+)건', t)[1]); gap = len(re.search(r'요금이 규칙과 다름: (.*)', t)[1].split(','))
    assert '반납할 때 마지막 정산까지 한 판: 대여 60건, 프로세스를 56번 죽임' in t and '아침 대사: 문제 0건' in t
    f = Figure('대여 60건, 프로세스를 50번 넘게 죽인 아침', 262, f'지킴이가 없으면 요금이 틀린 대여 {less}건과 보상이 빠진 대여 {none}건, 처음 만든 설계는 요금이 틀린 대여 {gap}건, 반납할 때 정산까지 하면 0건인 막대 그림')
    for y, n, parts in ((64, '지킴이가 없음', ((less, '요금', 'bad'), (none, '보상', 'plan'))), (134, '처음 만든 설계', ((gap, '요금', 'bad'),)), (186, '반납할 때 정산도', ())):
        f.text(24, y + 21, n, 14, 'plain', True)
        for i, (v, what, tone) in enumerate(parts): f.box(150, y + i * 34, max(v * 8, 20), 30, '', tone=tone); f.text(150 + v * 8 + 10, y + i * 34 + 21, f'{what} {v}건 틀림', 14, tone, True)
        if not parts: f.text(150, y + 21, '✓ 0건', 16, 'good', True)
    f.text(24, 242, 'MySQL에서 한 번 실행한 값', 13, 'rest')
    f.h = 254
    return f

# ---- 38장 ----
@figure('cc-38-1_기능마다_다른_답')
def f():
    t = app('LightsKt'); cols = ('평소', '소식이 밀림', '캐시가 답 없음', '자물쇠 다섯이 모름', '원본 DB가 답 없음'); names = ('지도 보기', '빌리기', '반납', '포인트 보기', '포인트 쓰기')
    v = {c: dict(re.findall(r'(지도 보기|빌리기|반납|포인트 보기|포인트 쓰기) (\S+?)(?:,|$)', re.search(rf'^{c}: (.*)$', t, re.M)[1])) for c in cols}
    f = Figure('고장마다, 기능마다 답이 달라요', 260, '지도와 포인트 보기는 고장이 나면 제한, 빌리기는 자물쇠나 원본 DB가 고장이면 거절, 반납은 원본 DB가 없어도 보류로 받고, 포인트 쓰기는 원본 DB가 없을 때만 거절하는 표')
    tone = {'정상': 'good', '제한': 'plan', '보류': 'main', '거절': 'bad'}
    table(f, 24, 60, (('기능', 122), ('소식이 밀림', 134), ('캐시 고장', 134), ('자물쇠 고장', 134), ('원본 DB 고장', 148)), [(n, *(v[c][n] for c in cols[1:])) for n in names], h=34, tones={(i, j + 1): tone[v[c][n]] for i, n in enumerate(names) for j, c in enumerate(cols[1:])}, size=15)
    f.h = 266
    return f

@figure('cc-38-2_겹친_고장')
def f():
    t = first(app('BadDay')); assert '지도의 칸 89%가 원본과 다름' in t
    f = Figure('고장 셋이 겹치면, 손님은 이런 화면을 봐요', 250, '릴레이가 멈추고 캐시가 옛 사본으로 돌아가고 자물쇠의 답이 사라지는 세 막대가 겹치고, 손님에게는 지도에는 있는데 방금 나갔어요, 확인하고 있어요, 점검하고 있어요라는 화면이 보이는 그림')
    for i, (n, a, tone) in enumerate((('릴레이가 멈춤', 150, 'bad'), ('캐시가 옛 사본', 230, 'bad'), ('자물쇠의 답이 사라짐', 330, 'bad'))): f.box(a, 60 + i * 38, 620 - a, 30, n, tone=tone, size=14)
    f.line(620, 54, 620, 178, 'good', width=3); f.text(630, 112, '복구', 14, 'good', True)
    for i, (n, s, tone) in enumerate((('"방금 나갔어요"', '지도엔 있었는데', 'plan'), ('"확인하고 있어요"', '열렸는지 몰라서', 'main'), ('"점검하고 있어요"', '모르는 게 다섯이라', 'rest'))): f.box(24 + i * 228, 188, 216, 50, n, sub=s, tone=tone, size=15)
    f.text(24, 112, '고장', 14, 'plain', True)
    f.h = 250
    return f

@figure('cc-38-3_틀린_지도와_원본')
def f():
    t = first(app('BadDay')); assert '두 번 승인된 확보 0건' in t and '거절: 방금 나갔어요=20' in t
    return race('지도는 틀려도, 승자는 원본이 정해요', slots=5, now=1, times=[''] * 5, left=126, desc='원본에서는 B17이 대여 중 8번인데 지도에는 가능 7번으로 남아 있어, 손님이 지도를 보고 눌렀다가 원본이 거절하고, 그 칸만 8번으로 고치고, 늦게 온 7번 소식은 무시하는 시간표',
        rows=[state('원본', (0, 5, '대여 중 · 8', 'shared')), lane('손님', (1, '지도를 봄', '비었네', 'main', 'r'), (2, '빌리기', '거절', 'bad', 'x^'), (3, '칸을 고침', '', 'good', 'w')),
              state('지도의 칸', (0, 3, '가능 · 7', 'bad'), (3, 5, '대여 중 · 8', 'good')), lane('늦은 소식', (4, '가능 · 7', '', 'rest', 'x^'))], refused='')

@figure('cc-38-4_세_가지_질문')
def f():
    f = Figure('고장 난 날, 세 가지만 물어보면 정해져요', 330, '틀리게 보여도 나중에 바로잡을 수 있으면 제한, 아니면 원본 DB가 답하는지 보고 답하면 정상, 아니면 받아 뒀다 나중에 해도 되는지 보고 되면 보류, 안 되면 거절')
    qs = (('틀려도 바로잡을 수 있나요?', '제한', '지도, 잔액 보기', 'plan', '네'), ('원본 DB가 답하나요?', '정상', '빌리기, 쓰기', 'good', '네'), ('받아 뒀다 해도 되나요?', '보류', '반납', 'main', '네'))
    for i, (q, a, e, tone, yes) in enumerate(qs):
        y = 58 + i * 62; f.box(24, y, 268, 42, q, tone='plain', size=15); f.arrow(292, y + 21, 360, y + 21, tone=tone); f.text(326, y + 14, yes, 13, tone, True, 'middle'); f.box(360, y, 336, 42, f'{a} · {e}', tone=tone, size=15)
        if i < 2: f.arrow(158, y + 42, 158, y + 62, tone='rest'); f.text(170, y + 57, '아니요', 13, 'rest', True)
    f.arrow(158, 224, 158, 246, tone='bad'); f.text(170, 240, '아니요', 13, 'bad', True); f.box(24, 246, 672, 42, '거절 · 빌리기, 포인트 쓰기', tone='bad', size=15)
    f.h = 300
    return f

@figure('cc-38-5_지도에_줄_자리')
def f():
    t = app('MapTakesAll'); a = re.search(r'지도도 모두 DB로: 승인 p50 (\d+)ms, p99 (\d+)ms, 2초 기다리다 실패 (\d+)건', t); b = re.search(r'지도는 자리 셋까지만: 승인 p50 (\d+)ms, p99 (\d+)ms', t)
    f = Figure('지도에 자리 셋만 주니, 승인이 안 기다려요', 226, f'DB 연결 열 개를 지도가 모두 차지하면 승인의 p99가 {int(a[2]):,}ms이고, 지도에 셋만 주면 p99가 {b[2]}ms인 비교')
    for y, n, k, p, tone in ((62, '지도도 모두 DB로', 10, f'{int(a[2]):,}ms', 'bad'), (138, '지도는 셋까지', 3, f'{b[2]}ms', 'good')):
        f.text(24, y + 31, n, 14, 'plain', True)
        for i in range(10): f.box(170 + i * 33, y + 6, 29, 38, '', tone='plan' if i < k else 'good')
        f.arrow(504, y + 25, 540, y + 25, tone=tone); f.box(540, y, 156, 50, p, sub='승인의 p99', tone=tone, size=17)
    f.text(170, 212, '보라: 지도가 쓰는 연결', 13, 'plan', True); f.text(340, 212, '초록: 승인이 쓸 수 있는 연결', 13, 'good', True)
    f.h = 226
    return f

@figure('cc-38-6_손님_120명')
def f():
    t = first(app('BadDay')); rows = []
    for name in ('지도만 믿음', '빈 자전거가 없으면 원본에 물음'):
        s = re.search(rf'셋이 겹침, {name}:.*\n    손님 120명: \{{(.*)\}}', t)[1]; g = lambda k: int((re.search(k + r'=(\d+)', s) or [0, 0])[1])
        rows.append((g('바로 열림') + g('확인 중으로 답함'), g('방금 나갔어요'), g('점검 중'), g('빈 자전거 없음')))
        assert sum(rows[-1]) == 120, rows
    f = Figure(f'원본에도 물으니, 빌린 손님이 {rows[0][0]}명에서 {rows[1][0]}명으로', 226, f'손님 120명 가운데 지도만 믿으면 {rows[0][0]}명이 빌리고 {rows[0][3]}명은 빈 자전거가 없다고 들었고, 원본에 물으면 {rows[1][0]}명이 빌린 막대 비교')
    for y, n, r in ((62, '지도만 믿음', rows[0]), (120, '원본에도 물음', rows[1])):
        f.text(24, y + 25, n, 14, 'plain', True); x = 140
        for v, tone in zip(r, ('good', 'plan', 'rest', 'bad')):
            if v: w = v * 4.63; f.box(x, y, w - 2, 40, str(v), tone=tone, size=15); x += w
    for x, s, tone in ((140, '빌림', 'good'), (212, '방금 나감', 'plan'), (320, '자물쇠 점검', 'rest'), (444, '빈 자전거 없음', 'bad')): f.text(x, 190, '■ ' + s, 14, tone, True)
    f.h = 206
    return f

@figure('cc-38-7_복구하는_순서')
def f():
    t = app('BadDay'); assert t.count('끝나지 않은 것 0') == 2 and t.count('틀린 칸 0개, 안 나간 소식 0건') == 2
    f = Figure('원본부터 고치고, 건별로 맞아야 끝이에요', 150, '원본 확인, 밀린 소식 내보내기, 지도 맞추기, 모르는 자물쇠 확인, 건별 대사의 차례로 복구하는 그림')
    for i, (n, s, tone) in enumerate((('원본', '읽고 쓰나', 'shared'), ('밀린 소식', '0건까지', 'main'), ('지도', '틀린 칸 0개', 'main'), ('모르는 것', '0개까지', 'main'), ('대사', '건별로 맞음', 'good'))):
        x = 24 + i * 138; f.box(x, 60, 120, 66, n, sub=s, tone=tone, size=16)
        if i < 4: f.arrow(x + 120, 93, x + 138, 93)
    f.h = 142
    return f

# ---- 39장 ----
@figure('cc-39-1_다섯_칸으로_말하기')
def f():
    f = Figure('안전한 이유는 이 다섯 칸이에요', 330, '약속은 한 자전거에 한 명, 깨지는 순서는 둘 다 7번을 봄, 지킴이는 7번일 때만 바꿈, 시험은 서버 두 대에서 쓰기 직전에 함께, 남는 위험은 조건을 안 쓰는 다른 길')
    for i, (n, s, tone) in enumerate((('약속', '한 자전거에 한 명', 'shared'), ('깨지는 순서', '둘 다 7번을 보고, 둘 다 씀', 'bad'), ('지킴이', '7번일 때만 바꿔요', 'main'), ('시험', '서버 두 대, 쓰기 직전까지 함께', 'good'), ('남는 위험', '조건 없이 고치는 다른 코드', 'plan'))):
        y = 58 + i * 52; f.box(24, y, 150, 42, n, tone=tone, size=16); f.arrow(174, y + 21, 214, y + 21, tone=tone); f.box(214, y, 482, 42, s, tone='plain', size=16)
    f.h = 322
    return f

@figure('cc-39-2_두_화면의_성공')
def f():
    f = Figure('화면은 둘 다 성공, 승인 번호를 보면 달라요', 224, '두 화면의 승인 번호가 R1로 같으면 같은 요청이 다시 온 것이라 정상이고, R1과 R2로 다르면 두 명이 승인된 사고인 비교')
    for x, a, b, end, tone in ((24, 'R1', 'R1', '다시 온 요청. 정상', 'good'), (372, 'R1', 'R2', '두 명이 승인. 사고', 'bad')):
        for i, r in enumerate((a, b)): f.box(x + i * 166, 62, 158, 74, '"성공"', sub='승인 ' + r, tone='main' if r == 'R1' else 'bad', size=17)
        f.arrow(x + 162, 136, x + 162, 160, tone=tone); f.box(x, 160, 324, 46, end, tone=tone, size=16)
    f.h = 218
    return f

@figure('cc-39-3_서로_막은_좌석')
def f():
    t = first(app('Seats')); m = re.search(r'주인 없이 묶인 자리 (\d+)개', t)[1]; assert '성공이라고 들은 예약 0건' in t and '한 번에 모두 잡기: 성공 6건, 자리를 잃은 예약 0건' in t
    f = Figure('한 자리씩 잡으면, 서로 막고 아무도 못 사요', 250, f'한 자리씩 잡으면 60명 가운데 예약은 0건이고 자리 20개 중 {m}개가 주인 없이 묶이고, 한 번에 모두 잡으면 예약 6건에 묶인 자리가 없는 비교')
    for y, n, colors, end, sub, tone in ((62, '한 자리씩', ['bad'] * int(m) + ['plain'] * (20 - int(m)), '예약 0건', f'{m}자리가 묶임', 'bad'), (152, '한 번에 모두', ['good'] * 18 + ['plain'] * 2, '예약 6건', '묶인 자리 없음', 'good')):
        f.text(24, y + 40, n, 14, 'plain', True)
        for i, c in enumerate(colors): f.box(130 + (i % 10) * 38, y + (i // 10) * 36, 34, 32, '', tone=c)
        f.arrow(516, y + 34, 552, y + 34, tone=tone); f.box(552, y + 4, 144, 60, end, sub=sub, tone=tone, size=16)
    f.h = 236
    return f

@figure('cc-39-4_이름_순으로_잠그기')
def f():
    t = first(app('Transfer')); d = re.search(r'보내는 사람부터 잠그기, 400번: .*교착 (\d+)번', t)[1]; assert '이름 순으로 잠그기, 같은 요청이 두 번씩 400번' in t and '교착 0번, 네 사람의 합 4,000점' in t
    f = Figure('서로에게 보내도, 늘 M1부터 잠가요', 250, f'보내는 사람부터 잠그면 M1과 M2가 서로를 기다려 교착이 {d}번 생겼고, 이름 순으로 잠그면 교착이 0번인 비교')
    for x, n, second, end, tone in ((24, '보내는 사람부터', ('M2', 'M1'), f'교착 {d}번', 'bad'), (372, '이름 순으로', ('M1', 'M2'), '교착 0번', 'good')):
        f.panel(x, 56, 324, 128, n, 'rest')
        for i, (who, (a, b)) in enumerate((('M1 → M2', ('M1', 'M2')), ('M2 → M1', second))):
            y = 90 + i * 44; f.text(x + 14, y + 23, who, 14, 'plain', True); f.box(x + 104, y, 88, 36, a, tone='main', size=15); f.arrow(x + 192, y + 18, x + 218, y + 18); f.box(x + 218, y, 88, 36, b, tone='main', size=15)
        f.box(x, 194, 324, 40, end, tone=tone, size=16)
    f.h = 246
    return f

@figure('cc-39-5_원장_두_줄')
def f():
    f = Figure('보낸 줄과 받은 줄, 더하면 0이에요', 178, '송금 K1에 대해 M1 마이너스 100, M2 플러스 100 두 줄이 원장에 남고 합이 0이며, 같은 번호가 또 오면 이미 두 줄이 있어 다시 보내지 않는 그림')
    table(f, 24, 60, (('요청 번호', 120), ('누구', 100), ('점수', 110)), (('K1', 'M1', '−100'), ('K1', 'M2', '+100')), h=36, tones={(0, 2): 'plan', (1, 2): 'good'}, size=16)
    f.arrow(354, 122, 404, 122, tone='good'); f.box(404, 66, 292, 42, '합이 0이면 사라진 돈이 없음', tone='good', size=15); f.box(404, 118, 292, 42, 'K1이 또 오면 이미 한 일', tone='main', size=15)
    f.h = 174
    return f
