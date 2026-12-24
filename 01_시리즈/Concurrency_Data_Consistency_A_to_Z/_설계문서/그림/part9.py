"""9부(32~35장)의 그림. 값은 _실습/기록/app/recovery-*.txt에서 읽어요."""
from cc_fig import Figure, bar, figure, lane, mark, race, record, state, table

import re

def app(name): return record('app/recovery-' + name)
def first(name): return app(name).split('[PostgreSQL 17')[0]

# ---- 32장 ----
@figure('cc-32-1_똑같은_시간_초과')
def f():
    t = app('SameTimeout'); assert '답만 사라짐: 부른 쪽이 본 것 HttpTimeoutException, 실제로 열린 횟수 1' in t and '명령이 안 닿음: 부른 쪽이 본 것 HttpTimeoutException, 실제로 열린 횟수 0' in t
    f = Figure('우리 눈에는 둘 다 "답이 없음"이에요', 268, '왼쪽은 명령이 닿아 잠금이 열렸지만 답이 사라졌고 오른쪽은 명령이 아예 닿지 않아 잠겨 있는데 서버가 본 것은 둘 다 시간 초과로 같은 비교')
    for x, n, lost, end, tone in ((24, '답이 사라짐', False, '열렸어요', 'good'), (372, '명령이 안 닿음', True, '잠겨 있어요', 'plain')):
        f.panel(x, 56, 324, 132, n, 'rest'); f.box(x + 16, 92, 84, 78, '서버', tone='main', size=15); f.box(x + 200, 92, 108, 78, '자물쇠', sub=end, tone=tone, size=15)
        if lost: f.arrow(x + 100, 116, x + 152, 116, tone='bad', dashed=True); f.text(x + 166, 122, '✕', 17, 'bad', True, 'middle')
        else: f.arrow(x + 100, 112, x + 200, 112, tone='main'); f.text(x + 150, 105, '열어', 13, 'main', True, 'middle'); f.arrow(x + 200, 150, x + 150, 150, tone='bad', dashed=True); f.text(x + 134, 156, '✕', 17, 'bad', True, 'middle')
        f.arrow(x + 58, 188, x + 58, 212, tone='bad'); f.box(x, 212, 324, 42, '서버가 본 것: 시간 초과', tone='bad', size=15)
    f.h = 266
    return f

@figure('cc-32-2_모름이라는_상태')
def f():
    t = first('UnlockCases'); assert 'RELEASED(장치가 안 열겠다고 답함' in t and 'ASK_HUMAN' in t and 'OPENED' in t
    f = Figure('"모름"을 상태로 두고, 장치의 답으로만 끝내요', 270, '보내기 전에서 보냄, 모름 상태로 옮기고 장치가 열었다고 하면 열림, 안 열겠다고 하면 자전거를 풀고, 말을 못 하면 사람이 확인하는 상태 그림. 모르는 동안에는 물어보기와 같은 번호로 다시 보내기를 되풀이함')
    f.box(24, 128, 128, 54, '보내기 전', tone='plain', size=15); f.arrow(152, 155, 202, 155); f.box(202, 122, 150, 66, '보냄, 모름', sub='묻고, 다시 보냄', tone='plan', size=15)
    for y, said, end, sub, tone in ((62, '"열었어요"', '열림', '대여 시작', 'good'), (130, '"안 열게요"', '풀어 줌', '자전거를 되돌림', 'main'), (198, '말을 못 함', '사람이 확인', '자전거는 그대로', 'bad')):
        f.arrow(352, 155, 508, y + 25, tone=tone); f.box(508, y, 188, 50, end, sub=sub, tone=tone, size=15); f.text(*((498, y + 10) if y < 100 else (498, y + 14) if y < 150 else (462, y + 32)), said, 13, tone, True, 'end')
    f.h = 258
    return f

@figure('cc-32-3_다시_보내도_될까')
def f():
    t = app('SendTwice'); assert '기억하는 장치에 다시 보냄: 답 DONE, 장치에 일어난 일 [열림, 손님이 잠금]' in t and '기억하지 않는 장치에 다시 보냄: 답 DONE, 장치에 일어난 일 [열림, 손님이 잠금, 열림]' in t
    rows = [lane('서버', (0, '열어 · C1', '', 'main', 'w'), (1, '답이 없음', '', None, ''), (3, '또 열어 · C1', '', 'plan', 'w')), state('기억하는 장치', (0, 2, '열림', 'good'), (2, 4, '손님이 잠금', 'shared')), state('기억 못 함', (0, 2, '열림', 'good'), (2, 3, '손님이 잠금', 'shared'), (3, 4, '또 열림', 'bad'))]
    return race('같은 명령이 또 오면, 기억하는 장치만 참아요', slots=4, now=3, times=[''] * 4, left=126, desc='서버가 C1 번호로 열라고 했고 답이 없어 같은 번호로 또 보냈을 때, 번호를 기억하는 장치는 손님이 잠근 채로 두고 기억하지 않는 장치는 손님이 잠근 자물쇠를 또 여는 시간표', rows=rows)

@figure('cc-32-4_늦은_되돌리기')
def f():
    t = first('OldRelease'); assert '번호를 견주면: U2가 빌린 뒤 HELD·10, U1의 늦은 되돌리기 0행' in t and '자전거 이름만 보면: U2가 빌린 뒤 HELD·10, U1의 늦은 되돌리기 1행, 그 뒤 AVAILABLE·11' in t
    return race('U1의 늦은 되돌리기가 U2의 자전거에 닿았어요', slots=4, now=3, times=[''] * 4, desc='U1이 8번으로 확보한 자전거를 직원이 9번으로 풀고 U2가 10번으로 빌린 뒤, 늦게 온 U1의 8번 되돌리기가 번호가 달라 0행으로 막히는 시간표',
        rows=[lane('U1', (0, '확보 · 8', '', 'main', 'w'), (1, '되돌리기가 늦어짐', '', None, '', 2), (3, '8번을 풀어', '', 'bad', 'x')),
              state('B17', (0, 1, 'U1 · 8', 'main'), (1, 2, '가능 · 9', 'plain'), (2, 4, 'U2 · 10', 'good')),
              lane('다른 쪽', (1, '직원이 풂', '', 'rest', 'w^'), (2, 'U2가 빌림', '', 'good', 'w^'))])

@figure('cc-32-5_앞으로_가거나_거꾸로_가거나')
def f():
    t = first('RideSaga'); assert 'CANCELLED, 결제사 [결제, 환불], 장치 [], 자전거 AVAILABLE·9' in t and 'RIDING, 결제사 [결제], 장치 [열림]' in t
    f = Figure('못 열면, 한 일을 거꾸로 갚아요', 232, '자전거 확보, 결제, 잠금 열기를 차례로 커밋하고, 잠금 열기가 끝내 안 되면 환불하고 자전거를 풀어 취소됨으로 끝나는 그림')
    xs = (24, 202, 380, 558)
    for x, n, tone in zip(xs, ('자전거 확보', '결제', '잠금 열기', '이용 중'), ('main', 'main', 'main', 'good')): f.box(x, 64, 138, 50, n, tone=tone, size=15)
    for x in xs[:3]: f.arrow(x + 138, 89, x + 178, 89)
    f.arrow(449, 114, 449, 156, tone='bad'); f.text(460, 140, '끝내 안 열림', 13, 'bad', True)
    for x, n, tone in zip(xs[:3], ('취소됨', '자전거 풀기', '환불'), ('plain', 'plan', 'plan')): f.box(x, 158, 138, 50, n, tone=tone, size=15)
    f.arrow(380, 183, 340, 183, tone='plan'); f.arrow(202, 183, 162, 183, tone='plan')
    f.h = 220
    return f

@figure('cc-32-6_없던_일과_갚은_일')
def f():
    f = Figure('갚은 일은 없던 일이 아니에요', 210, 'DB 롤백은 결제 기록이 남지 않고 남이 보지 못하며, 보상은 결제와 환불이 모두 남고 그 사이를 남이 본 비교')
    for i, (n, boxes, end, tone) in enumerate((('DB 롤백', (), '아무도 못 봄', 'rest'), ('보상', (('결제 1,000원', 'main'), ('환불 1,000원', 'plan')), '그 사이를 남이 봄', 'plan'))):
        y = 60 + i * 70; f.text(24, y + 31, n, 16, 'plain', True)
        if not boxes: f.empty(130, y, 336, 52, '남은 것 없음')
        for j, (b, c) in enumerate(boxes): f.box(130 + j * 172, y, 164, 52, b, tone=c, size=15)
        f.arrow(474, y + 26, 508, y + 26, tone=tone); f.box(508, y, 188, 52, end, tone=tone, size=15)
    f.h = 200
    return f

@figure('cc-32-7_결정을_기다리는_둘')
def f():
    t = app('TwoPhase'); assert '결정을 기다리는 트랜잭션: MySQL 1개, PostgreSQL 1개' in t and '1초 기다리다 포기' in t and '돌아와서 기록대로 커밋하면: MySQL HELD·8, PostgreSQL HELD·8' in t
    return race('둘 다 "준비됐어요". 결정할 쪽이 꺼졌어요', slots=5, now=2, times=[''] * 5, left=126, desc='조정자가 두 DB에 준비를 물어 둘 다 준비한 뒤 꺼지자, 두 DB가 자전거 행을 잠근 채 결정을 기다리고, 조정자가 돌아와 커밋을 알린 뒤에야 끝나는 시간표',
        rows=[lane('조정자', (0, '준비됐나요?', '', 'main', 'w'), (1, '꺼짐', '', 'bad', ''), (4, '커밋해', '돌아와서', 'good', 'w')),
              state('MySQL', (0, 1, '바꾸는 중', 'plain'), (1, 4, '준비함, B17을 잠근 채', 'plan'), (4, 5, '커밋됨', 'good')),
              state('PostgreSQL', (0, 1, '바꾸는 중', 'plain'), (1, 4, '준비함, B17을 잠근 채', 'plan'), (4, 5, '커밋됨', 'good')),
              lane('다른 손님', (2, 'B17을 기다림', '', None, '', 2))])

# ---- 33장 ----
@figure('cc-33-1_자정을_넘어온_소식')
def f():
    t = first('DayClose'); assert '5월 19일 0시 5분에 마감: 2건 400점' in t and '다시 세면: 3건 600점' in t
    f = Figure('23시 58분의 반납을 0시 20분에 알았어요', 238, '반납한 때 줄에는 세 건이 모두 5월 18일에 있지만, 알게 된 때 줄에는 R3이 0시 5분 마감 뒤인 0시 20분에 있어 마감에 빠지는 시간 축 그림')
    f.text(24, 109, '반납한 때', 14, 'plain', True); f.text(24, 179, '알게 된 때', 14, 'plain', True)
    for y in (104, 174): f.line(120, y, 696, y, 'plain', width=1.5)
    f.line(470, 70, 470, 200, 'rest', width=1.5, dashed=True); f.line(536, 80, 536, 200, 'now', width=3)
    f.text(470, 64, '자정', 13, 'rest', True, 'middle'); f.text(510, 74, '0시 5분 마감', 13, 'now', True)
    for x, n in ((150, 'R1'), (270, 'R2')):
        for y in (104, 174): f.box(x, y - 17, 62, 34, n, tone='good', size=15)
    f.box(398, 87, 62, 34, 'R3', tone='bad', size=15); f.box(612, 157, 62, 34, 'R3', tone='bad', size=15); f.arrow(460, 112, 612, 166, tone='bad')
    f.text(24, 224, '마감 400점, 다음 날 다시 세면 600점', 15, 'bad', True)
    f.h = 234
    return f

@figure('cc-33-2_원천과_다시_만든_것')
def f():
    f = Figure('다르면, 다시 만들 수 있는 쪽을 고쳐요', 226, '반납 기록이 원천이고 거기서 지급 원장이, 다시 원장에서 지갑 잔액과 하루 합계와 순위 화면이 만들어지는 그림')
    f.box(24, 96, 150, 64, '반납 기록', sub='일어난 일', tone='shared', size=16); f.arrow(174, 128, 222, 128); f.box(222, 96, 150, 64, '지급 원장', sub='준 이유와 점수', tone='shared', size=16)
    for i, (n, s) in enumerate((('지갑 잔액', '원장의 합'), ('하루 합계', '원장을 날짜로'), ('순위 화면', '조회 모델'))):
        y = 58 + i * 52; f.arrow(372, 128, 430, y + 21, tone='rest'); f.box(430, y, 266, 42, f'{n} · {s}', tone='rest', size=14)
    f.h = 216
    return f

@figure('cc-33-3_마감과_보정')
def f():
    t = first('DayClose'); assert '마감 2건 400점 + 보정 200점' in t and '한 번 더 돌리면 0건' in t
    f = Figure('어제의 숫자는 그대로, 달라진 만큼만 더해요', 156, '마감한 400점은 고치지 않고 늦게 온 R3의 200점을 보정으로 더해 600점이 되는 그림')
    for x, w, n, s, tone in ((24, 190, '마감 400점', '0시 5분까지 안 것', 'rest'), (262, 190, '보정 +200점', 'R3, 늦게 도착', 'plan'), (500, 196, '600점', '지금 아는 18일', 'good')): f.box(x, 64, w, 64, n, sub=s, tone=tone, size=17)
    f.text(238, 103, '+', 20, 'rest', True, 'middle'); f.text(476, 103, '=', 20, 'rest', True, 'middle')
    f.h = 146
    return f

@figure('cc-33-4_600점과_600점')
def f():
    t = first('Repair'); assert '줘야 할 것 600점, 준 것 600점' in t and 'R1: 줘야 할 것 200, 준 것 400, 더 줌' in t and 'R4: 줘야 할 것 200, 준 것 0, 기다림' in t
    f = Figure('600점과 600점, 그런데 두 건이 틀렸어요', 262, '대여별로 보면 R1은 400점을 더 줬고 R2는 빠졌고 R3은 맞고 방금 반납한 R4는 아직 기다리는 중이며, R1부터 R3까지의 합계는 600점으로 같은 표')
    table(f, 24, 62, (('대여', 108), ('줘야 할 것', 138), ('준 것', 138), ('판정', 288)), (('R1', '200', '400', '더 줌'), ('R2', '200', '0', '빠짐'), ('R3', '200', '200', '맞음'), ('R1~R3 합계', '600', '600', '같아 보임'), ('R4', '200', '0', '기다림 · 1분 전 반납')), h=34, tones={(0, 3): 'bad', (1, 3): 'bad', (2, 3): 'good', 3: 'rest', (4, 3): 'plan'}, size=15)
    f.h = 266
    return f

@figure('cc-33-5_더하는_사이에_온_지급')
def f():
    t = first('RebuildWallet'); assert '더한 다음 덮어씀: 전 1,000, 다시 만든 뒤 지갑 1,200, 원장으로는 1,400' in t and '지갑을 잠그고 더함: 전 1,000, 다시 만든 뒤 지갑 1,400' in t
    return race('다시 만드는 사이에 온 200점이 사라졌어요', slots=4, now=3, times=[''] * 4, desc='재집계가 원장을 더해 1,200을 구한 뒤, 새 지급이 원장과 지갑에 200점을 더했는데, 재집계가 옛 합계 1,200으로 지갑을 덮어써 원장 1,400과 어긋나는 시간표',
        rows=[lane('재집계', (0, '원장을 더함', '1,200', 'main', ''), (1, '느림', '', None, '', 2), (3, '1,200을 적음', '', 'bad', 'w')),
              state('지갑', (0, 2, '1,000', 'plain'), (2, 3, '1,200', 'good'), (3, 4, '1,200', 'bad')),
              lane('새 지급', (1, '원장에 +200', '', 'plan', ''), (2, '지갑에 +200', '', 'good', 'w^')),
              state('원장', (0, 1, '1,200', 'shared'), (1, 4, '1,400', 'shared'))])

@figure('cc-33-6_기록과_장치가_다를_때')
def f():
    t = app('WhoIsRightKt'); assert '대여 중, 장치 잠김: FINISH_RETURN' in t and '반납됨, 장치 열림: LOCK_CHECK' in t and '방금 대여, 그 전의 잠김 보고: WAIT' in t and '보고가 9분 전: ASK_DEVICE' in t
    f = Figure('기록과 장치가 다르면, 언제 한 말인지부터 봐요', 250, '장치의 보고가 없거나 5분보다 오래됐으면 장치에 묻고, 우리 기록보다 먼저 한 말이면 기다리고, 새 보고인데 다르면 대여 중인데 잠김은 반납 확인, 대여가 없는데 열림은 급히 확인하는 표')
    table(f, 24, 62, (('장치의 보고', 210), ('우리 기록', 170), ('할 일', 292)), (('없음, 5분 넘음', '무엇이든', '장치에 물어보기'), ('기록보다 먼저', '무엇이든', '기다리기'), ('방금 · 잠김', '대여 중', '반납했는지 확인'), ('방금 · 열림', '대여 없음', '급해요. 직원이 확인')), h=38, tones={(0, 2): 'rest', (1, 2): 'rest', (2, 2): 'plan', (3, 2): 'bad'}, size=15)
    f.h = 246
    return f

# ---- 34장 ----
@figure('cc-34-1_만_번과_한_번')
def f():
    t = app('TenThousand'); n = [int(x) for x in re.findall(r'두 명이 성공한 것 (\d+)번', t)]; assert len(n) == 3 and max(n) < 10 and '틀린 코드: 성공 2명, 고친 코드: 성공 1명' in t
    f = Figure('운에 맡긴 1만 번보다, 순서를 정한 한 번', 226, f'두 명이 빌리는 틀린 코드를 1만 번 돌린 시험은 세 번의 시험에서 {n[0]}번, {n[1]}번, {n[2]}번만 잡아냈고, 순서를 정한 시험은 한 번에 잡아낸 비교')
    f.text(24, 90, '운에 맡김', 16, 'plain', True); f.text(24, 112, '1만 번씩', 14, 'rest')
    for i, v in enumerate(n): f.box(150 + i * 126, 66, 114, 56, f'{v}번', sub='잡음', tone='bad', size=16)
    f.text(540, 99, '9,990번 넘게 통과', 15, 'bad', True)
    f.line(24, 142, 696, 142, 'plain', width=1)
    f.text(24, 180, '순서를 정함', 16, 'plain', True); f.text(24, 202, '한 번', 14, 'rest'); f.box(150, 156, 114, 56, '1번', sub='잡음', tone='good', size=16); f.text(288, 189, '늘 잡아요', 15, 'good', True)
    f.h = 222
    return f

@figure('cc-34-2_둘_다_읽을_때까지')
def f():
    return race('둘 다 읽을 때까지 아무도 못 바꿔요', slots=4, now=1, times=[''] * 4, desc='A와 B가 저마다 가능을 읽고 만남의 자리에서 서로를 기다린 뒤에야 함께 바꾸게 하여, 틀린 코드라면 반드시 둘 다 성공하는 시간표',
        rows=[lane('A', (0, '가능?', '', 'main', 'r'), (1, '만남의 자리', '기다림', 'now', ''), (2, '바꿈', '', 'bad', 'w'), (3, '성공', '', 'bad', '')),
              state('자전거', (0, 2, '가능', 'good'), (2, 4, '대여 중', 'shared')),
              lane('B', (0, '가능?', '', 'plan', 'r^'), (1, '만남의 자리', '기다림', 'now', ''), (2, '바꿈', '', 'bad', 'w^'), (3, '성공', '', 'bad', ''))])

@figure('cc-34-3_잠깐_쉬기와_신호')
def f():
    v = [int(x) for x in re.findall(r'(\d+)/300', app('SleepOrLatch'))]; assert len(v) == 4 and v[0] == v[1] == v[3] == 300 > v[2]
    f = Figure('바쁜 컴퓨터에서는 잠깐 쉬기가 빗나가요', 224, f'sleep으로 순서를 맞춘 시험은 한가할 때 300번 모두 잡았지만 바쁠 때는 {v[2]}번만 잡았고, 신호로 맞춘 시험은 바쁠 때도 300번 모두 잡은 막대 비교')
    for i, (n, x, tone) in enumerate((('쉬기 · 한가함', v[0], 'rest'), ('쉬기 · 바쁨', v[2], 'bad'), ('신호 · 한가함', v[1], 'rest'), ('신호 · 바쁨', v[3], 'good'))):
        y = 62 + i * 38 + (8 if i > 1 else 0); f.text(24, y + 20, n, 15, 'plain', True); w = 420 * x / 300; f.box(168, y, w, 28, '', tone=tone); f.text(168 + w + 12, y + 20, f'{x}번 / 300번', 15, tone, True)
    f.h = 226
    return f

@figure('cc-34-4_모든_갈래를_가_봐요')
def f():
    t = app('EveryOrderKt'); assert '반례 A 받아 옴 → A 받음 적기 → A 꺼짐 → A 받아 옴 → A 이미 받음' in t and '한 트랜잭션에: 상태 47가지, 반례 없음' in t and '상태 45가지' in t
    f = Figure('갈 수 있는 곳을 모두 가 보면, 틀린 길이 나와요', 224, '받음을 적고 따로 지급하는 방법에서 받아 옴, 받음 적기, 꺼짐, 다시 받아 옴, 이미 받음의 길을 가면 지급이 0번으로 끝나고, 한 트랜잭션으로 묶으면 47가지 상태에 틀린 끝이 없는 비교')
    f.text(24, 74, '받음 적고, 따로 지급 · 45가지', 15, 'bad', True)
    for i, (n, tone) in enumerate((('받아 옴', 'main'), ('받음 적기', 'main'), ('꺼짐', 'bad'), ('또 받아 옴', 'main'), ('이미 받음', 'main'), ('지급 0번', 'bad'))):
        x = 24 + i * 114; f.box(x, 86, 100, 44, n, tone=tone, size=14)
        if i < 5: f.arrow(x + 100, 108, x + 114, 108)
    f.text(24, 168, '한 트랜잭션에 · 47가지', 15, 'good', True); f.box(24, 178, 214, 36, '틀린 끝이 없음', tone='good', size=15)
    f.h = 222
    return f

@figure('cc-34-5_시험을_시험해요')
def f():
    t = app('WhichTestCatches'); rows = re.findall(r'^(.+): 고친 코드 (\S+), 틀린 코드 (\S+)$', t, re.M); assert [r[2] for r in rows] == ['통과', '통과', '통과', '실패'] and all(r[1] == '통과' for r in rows)
    names = ('한 명씩 차례로', '둘을 동시에 100번', '순서 정함, 마지막 상태만', '순서 정함, 성공한 사람 수')
    f = Figure('틀린 코드를 넣어 봐서, 떨어져야 시험이에요', 252, '네 시험 모두 고친 코드는 통과시키지만 틀린 코드를 떨어뜨린 것은 순서를 정하고 성공한 사람 수를 센 시험뿐인 표')
    table(f, 24, 62, (('시험', 300), ('고친 코드', 170), ('틀린 코드', 202)), [(n, '✓ 통과', '✕ 실패' if r[2] == '실패' else '✓ 통과') for n, r in zip(names, rows)], h=38, tones={**{(i, 2): 'bad' for i in range(3)}, (3, 2): 'good'}, size=15)
    f.h = 246
    return f

@figure('cc-34-6_가장_작은_반례')
def f():
    m = re.search(r'처음 찾은 것 \[([^\]]+)\], 줄인 것 \[2, 1\]', app('ManyInputsKt')); big = m.group(1).split(', ')
    f = Figure('찾은 반례는 두 개짜리까지 줄여요', 172, '무작위로 찾은 열두 개짜리 배달 순서를 틀림이 유지되는 동안 하나씩 덜어 내 2번, 1번 순서만 남긴 그림')
    for i, n in enumerate(big): f.box(24 + i * 36, 74, 32, 40, n, tone='rest', size=15)
    x = 24 + len(big) * 36; f.arrow(x + 8, 94, x + 62, 94)
    for i, n in enumerate('21'): f.box(x + 76 + i * 48, 70, 42, 48, n, tone='bad', size=18)
    f.text(24, 146, '무작위로 찾은 것', 14, 'rest'); f.text(x + 76, 146, '2번이 먼저 오면', 14, 'bad', True)
    f.h = 162
    return f

# ---- 35장 ----
def loads():
    r = re.findall(r'^1초에 (\d+)건(\(들쭉날쭉\))?, 연결 (\d+)개: p50 (\d+)ms, p99 (\d+)ms, 연결을 기다린 줄 최대 (\d+)', app('WhereStuck'), re.M); return [(int(a), bool(b), int(c), int(d), int(e), int(g)) for a, b, c, d, e, g in r]

@figure('cc-35-1_250건의_벽')
def f():
    v = loads(); assert [x[:3] for x in v] == [(100, False, 5), (240, False, 5), (240, True, 5), (300, False, 5), (300, False, 10)] and v[1][4] < 30 and v[3][4] > 1000
    f = Figure('240건까지 멀쩡하다가, 300건에서 무너져요', 266, f'연결 5개로 1초에 250건까지 할 수 있는 서버에서 100건과 240건은 p99가 20ms대이고, 240건이 들쭉날쭉 오면 {v[2][4]}ms, 300건이면 {v[3][4]:,}ms로 뛰는 막대 비교')
    f.text(24, 74, '1초에 온 요청', 13, 'rest'); f.text(250, 74, '100명 가운데 99명이 이 안에 끝남', 13, 'rest')
    for i, (rate, uneven, pool, _, p99, _q) in enumerate(v):
        y = 86 + i * 34; tone = 'bad' if p99 > 1000 else 'plan' if p99 > 50 else 'good'; f.text(24, y + 19, f'{rate}건' + (', 들쭉날쭉' if uneven else '') + (', 연결 10개' if pool == 10 else ''), 15, 'plain', True); w = max(16, 330 * p99 / 1223); f.box(250, y, w, 26, '', tone=tone); f.text(250 + w + 10, y + 19, f'{p99:,}ms', 15, tone, True)
    f.h = 264
    return f

@figure('cc-35-2_평균에_숨은_한_명')
def f():
    m = re.search(r'열 건의 평균 (\d+)ms, p50 (\d+)ms, p90 (\d+)ms, 최대 (\d+)ms', app('Answers9')); a, p50, p90, top = map(int, m.groups()); assert (a, p50, p90, top) == (222, 24, 28, 2000)
    f = Figure('평균 222ms. 그런데 222ms인 사람은 없어요', 190, '아홉 명은 20ms대이고 한 명은 2,000ms인 열 건에서 평균은 222ms, 가운데 값은 24ms인 그림')
    for i in range(9): f.box(24 + i * 54, 66, 46, 44, f'{20 + i}', tone='good', size=15)
    f.box(520, 66, 176, 44, '2,000ms', tone='bad', size=16)
    for x, n, v, tone in ((24, '가운데(p50)', '24ms', 'good'), (252, '90%째(p90)', '28ms', 'good'), (480, '평균', '222ms', 'rest')): f.text(x, 146, n, 14, 'rest'); f.text(x + 104 if n != '평균' else x + 44, 146, v, 16, tone, True)
    f.h = 166
    return f

@figure('cc-35-3_시험이_못_본_멈춤')
def f():
    v = re.findall(r'^(.+): 평균 (\d+), p50 (\d+), p95 (\d+), p99 (\d+), 최대 ([\d]+)ms, 100ms 넘은 것 (\d+)/400건', app('HiddenStall'), re.M); assert int(v[0][6]) == 1 and int(v[1][6]) > 100
    f = Figure('서버가 1초 멈췄는데, 시험은 한 명만 봤어요', 274, f'답을 받고 다음을 보내는 시험은 멈춘 동안 요청을 안 보내 느린 것이 {v[0][6]}건이고, 정해진 때마다 보내는 시험은 {v[1][6]}건이 느린 것을 본 비교')
    f.box(330, 62, 170, 178, '', tone='now'); f.text(415, 84, '1초 멈춤', 14, 'now', True, 'middle')
    f.text(24, 124, '답 받고 다음', 15, 'plain', True); f.text(24, 194, '때마다 보냄', 15, 'plain', True)
    for i in range(12): f.box(150 + i * 15, 104, 10, 30, '', tone='good')
    f.box(330, 104, 170, 30, '한 건', tone='bad', size=14)
    for i in range(12): f.box(504 + i * 7, 104, 5, 30, '', tone='good')
    for i in range(6): f.box(150 + i * 30, 160, 10, 14, '', tone='good')
    for i in range(6): f.box(334 + i * 28, 160 + i * 12, 166 - i * 28 + 14, 9, '', tone='bad')
    f.text(596, 124, f'느린 것 {v[0][6]}건', 15, 'bad', True); f.text(596, 194, f'느린 것 {v[1][6]}건', 15, 'bad', True)
    f.h = 250
    return f

@figure('cc-35-4_한_줄은_늘려도_한_줄')
def f():
    v = [int(x) for x in re.findall(r'1초에 (\d+)건', first('HotRow'))]; assert len(v) == 4 and abs(v[0] - v[1]) < 15 and v[3] > v[2] * 2
    f = Figure('연결을 네 배로 늘려도, 한 대는 한 줄이에요', 232, f'모두 B17 한 대를 바꾸면 연결을 5개에서 20개로 늘려도 1초에 {v[0]}건과 {v[1]}건으로 같고, 저마다 다른 자전거면 {v[2]}건에서 {v[3]}건으로 느는 막대 비교')
    for i, (n, x, tone) in enumerate((('B17 한 대 · 5개', v[0], 'bad'), ('B17 한 대 · 20개', v[1], 'bad'), ('다른 자전거 · 5개', v[2], 'rest'), ('다른 자전거 · 20개', v[3], 'good'))):
        y = 62 + i * 38 + (10 if i > 1 else 0); f.text(24, y + 20, n, 15, 'plain', True); w = 330 * x / v[3]; f.box(196, y, w, 28, '', tone=tone); f.text(196 + w + 10, y + 20, f'1초에 {x:,}건', 15, tone, True)
    f.h = 228
    return f

@figure('cc-35-5_멈춤은_끝났는데')
def f():
    v = re.findall(r'^(.+?): 보낸 횟수 ([\d,]+).*멈추기 전 (\d+)%, 다시 움직인 2초 뒤 (\d+)%, 9초 뒤 (\d+)%', app('RetryStorm'), re.M); d = {r[0]: r for r in v}; a, b, c = d['다시 안 보냄'], d['세 번까지 바로 다시'], d['세 번까지, 제때 못 끝낼 일은 건너뜀']; assert a[4] == '100' and b[4] == '0' and c[3] == c[4] == '100'
    f = Figure('서버는 살아났는데, 다시 보내기가 계속 막아요', 250, '1초 멈춘 뒤 제때 답을 받은 손님의 비율이, 다시 안 보내면 9초 뒤 100%, 세 번까지 바로 다시 보내면 9초 뒤에도 0%, 제때 못 끝낼 일을 건너뛰면 2초 뒤 100%인 표')
    table(f, 24, 62, (('손님과 서버', 312), ('2초 뒤', 176), ('9초 뒤', 184)), [('다시 안 보냄', a[3] + '%', a[4] + '%'), ('세 번까지 바로 다시', b[3] + '%', b[4] + '%'), ('다시, 못 끝낼 일은 건너뜀', c[3] + '%', c[4] + '%')], h=40, tones={(0, 1): 'bad', (0, 2): 'good', (1, 1): 'bad', (1, 2): 'bad', (2, 1): 'good', (2, 2): 'good'}, size=16)
    f.text(24, 234, '제때 답을 받은 손님의 비율', 14, 'rest')
    f.h = 242
    return f

@figure('cc-35-6_백_건의_세_가지_뜻')
def f():
    t = app('ThreeLoads'); assert t.count('승인 1건씩') == 24 and t.count('승인 100건씩') == 12
    f = Figure('똑같이 100건을 보내도, 승인은 1건이거나 100건', 236, '서로 다른 100명이 한 대에 몰리면 승인 1건과 거절 99건, 한 명이 같은 요청을 100번 보내면 승인 1건을 100번 확인, 100명이 저마다 다른 자전거를 누르면 승인 100건인 비교')
    for i, (n, a, s, tone) in enumerate((('100명이 한 대에', '승인 1건', '거절 99건', 'bad'), ('한 명이 같은 요청을', '승인 1건', '같은 답 100번', 'plan'), ('100명이 저마다', '승인 100건', '서로 안 막음', 'good'))):
        y = 60 + i * 56; f.box(24, y, 230, 46, n, tone='plain', size=15); f.arrow(254, y + 23, 296, y + 23); f.box(296, y, 180, 46, a, tone='main', size=16); f.box(488, y, 208, 46, s, tone=tone, size=15)
    f.h = 230
    return f

@figure('cc-35-7_기다리는_자리')
def f():
    f = Figure('막히는 자리는 요청이 가는 길에 있어요', 178, '요청이 서버의 줄, DB 연결, 행 잠금을 지나 답이 되고, 뒤에서는 보낼 편지함과 소비자가 이어서 일하는 길')
    for i, (n, s, tone) in enumerate((('서버', '일하는 스레드', 'main'), ('연결 풀', '연결 기다림', 'main'), ('행 잠금', '앞사람 기다림', 'bad'), ('편지함', '안 보낸 소식', 'plan'), ('소비자', '밀린 메시지', 'plan'))):
        x = 24 + i * 138; f.box(x, 70, 120, 62, n, sub=s, tone=tone, size=15)
        if i < 4: f.arrow(x + 120, 101, x + 138, 101, tone='rest')
    f.text(24, 160, '손님이 기다려요', 14, 'main', True); f.text(438, 160, '답한 뒤에 밀려요', 14, 'plan', True)
    f.h = 176
    return f

@figure('cc-34-7_시험마다_보는_곳')
def f():
    f = Figure('시험마다 비춰 보는 곳이 달라요', 292, '속성 기반 시험은 함수를, jcstress는 스레드와 메모리를, 두 연결 시험은 DB를, 장애 주입은 꺼짐과 끊김을, 부하 시험은 몰릴 때를 보여 주고 나머지 자리는 비어 있는 표')
    cols = ('함수', '스레드', 'DB', '꺼짐', '몰림'); rows = (('속성 기반', 0), ('jcstress', 1), ('두 연결', 2), ('장애 주입', 3), ('부하', 4))
    for j, c in enumerate(cols): f.text(196 + j * 106, 72, c, 14, 'rest', True, 'middle')
    for i, (n, at) in enumerate(rows):
        y = 82 + i * 40; f.text(24, y + 22, n, 15, 'plain', True)
        for j in range(5): f.box(148 + j * 106, y, 98, 32, '보임' if j == at else '', tone='good' if j == at else 'rest', size=14)
    f.h = 290
    return f

@figure('cc-35-8_막은_쪽은_쉬고_있었어요')
def f():
    t = app('WhoBlocks'); assert '막은 연결 A(지금 하는 일 Sleep)' in t and 'idle in transaction' in t
    return race('느린 것은 B, 막은 것은 쉬고 있는 A', slots=4, now=2, times=[''] * 4, desc='A가 B17을 바꾸고 커밋하지 않은 채 결제사를 기다리는 동안, 같은 자전거를 바꾸려는 B가 A의 잠금이 풀릴 때까지 기다리는 시간표',
        rows=[lane('A', (0, 'B17 바꿈', '', 'main', 'w'), (1, '결제사를 기다림', '', None, '', 2), (3, '커밋', '', 'main', 'w')),
              state('B17', (0, 3, 'A가 잠금', 'shared'), (3, 4, 'B의 차례', 'good')),
              lane('B', (1, 'B17 바꾸려 함', 'DB에서 기다림', 'bad', '', 2), (3, '바꿈', '', 'good', 'w^'))])
