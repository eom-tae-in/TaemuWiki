"""6부(20~23장)의 그림. 값은 _실습/기록/app/request-*.txt에서 읽어요."""
from cc_fig import Figure, bar, figure, lane, mark, obj, pairs, race, record, state, table

import re

def app(name): return record('app/' + name)
def first(name): return app(name).split('[PostgreSQL 17')[0]

# ---- 20장 ----
@figure('cc-20-1_누를_때마다_새_키')
def f():
    t = first('request-SameOrNew'); assert t.count('409 BIKE_UNAVAILABLE') == 1
    f = Figure('버튼을 두 번 눌렀어요', 236, '누를 때마다 새 키를 만들면 첫째는 승인되고 둘째는 대여 불가를 받아 손님이 실패 화면을 보고, 대여 하나에 키 하나면 둘 다 같은 승인 R1을 받는 비교')
    for x, name, keys, res, tone in ((24, '누를 때마다 새 키', ('click-1', 'click-2'), (('승인 R1', 'good'), ('대여 불가', 'bad')), 'bad'), (372, '대여 하나에 키 하나', ('rental-1', 'rental-1'), (('승인 R1', 'good'), ('승인 R1', 'good')), 'good')):
        f.panel(x, 58, 324, 128, name, tone)
        for k in range(2):
            y = 92 + k * 46; f.box(x + 14, y, 118, 36, keys[k], tone='main', size=14, code=True); f.arrow(x + 132, y + 18, x + 182, y + 18); f.box(x + 182, y, 128, 36, res[k][0], tone=res[k][1], size=14)
    f.text(186, 214, '빌렸는데 실패 화면', 14, 'bad', True, 'middle'); f.text(534, 214, '한 번 빌렸어요', 14, 'good', True, 'middle')
    f.h = 232
    return f

@figure('cc-20-2_번호표마다_사는_시간')
def f():
    f = Figure('번호표는 저마다 다른 것을 세요', 292, '대여하고 다시 보내고 반납한 뒤 또 대여하는 동안 요청 ID는 세 개, 멱등 키와 승인 ID와 확보 번호는 대여마다 하나씩 생기는 시간표')
    for x, t in ((190, '대여'), (326, '다시 보냄'), (556, '반납 뒤 새 대여')): f.text(x, 70, t, 14, 'rest', True, 'middle')
    rows = (('요청 ID', 'plan', ((130, 250, 'req-1'), (266, 386, 'req-2'), (496, 616, 'req-3'))), ('멱등 키', 'main', ((130, 386, 'k1'), (496, 616, 'k2'))),
            ('승인 ID', 'good', ((130, 386, 'R1'), (496, 616, 'R2'))), ('확보 번호', 'shared', ((130, 440, 'B17·8'), (496, 616, 'B17·10'))))
    for i, (n, tone, bars) in enumerate(rows):
        y = 84 + i * 48; f.text(24, y + 23, n, 14, 'plain', True)
        for a, b, t in bars: f.box(a, y, b - a, 34, t, tone=tone, size=14)
    f.line(468, 80, 468, 270, 'rest', dashed=True)
    f.h = 284
    return f

@figure('cc-20-3_누구의_k1인가요')
def f():
    f = Figure('U2가 k1을 보냈어요. 누구의 k1인가요?', 220, 'U1과 U2가 우연히 같은 키 k1을 쓸 때, 키만으로 찾으면 U1의 승인이 나오고 지역과 회원과 명령까지 넣어 찾으면 아직 없음이 나오는 비교')
    rows = (('키만', 'k1', 'U1의 승인 R1', '남의 결과', 'bad'), ('지역, 회원, 명령, 키', 'A · U2 · APPROVE · k1', '없음', '새 명령으로 처리', 'good'))
    for i, (n, find, got, then, tone) in enumerate(rows):
        y = 78 + i * 68; f.text(24, y - 4, n, 14, 'plain', True); f.box(24, y + 4, 232, 40, find, tone='main', size=14, code=True); f.arrow(256, y + 24, 296, y + 24)
        f.box(296, y + 4, 170, 40, got, tone='shared', size=14); f.arrow(466, y + 24, 506, y + 24); f.box(506, y + 4, 190, 40, then, tone=tone, size=14)
    f.h = 210
    return f

@figure('cc-20-4_키를_찾은_다음')
def f():
    f = Figure('같은 키가 왔어요', 226, '권한을 확인한 뒤 키가 처음이면 새로 처리하고, 있으면 입력이 같을 때 최초 결과를, 다를 때 거절을 돌려주는 갈림길')
    f.box(24, 100, 112, 46, '권한 확인', tone='rest', size=14); f.arrow(136, 123, 168, 123)
    f.box(168, 100, 128, 46, '아는 키인가요?', tone='main', size=14); f.box(372, 100, 128, 46, '입력도 같나요?', tone='main', size=14); f.arrow(296, 123, 372, 123, '네')
    f.arrow(232, 146, 232, 172, tone='rest'); f.text(242, 164, '아니요', 13, 'rest'); f.box(158, 172, 148, 38, '새로 처리', tone='plan', size=14)
    f.arrow(500, 114, 548, 88, tone='good'); f.text(508, 88, '네', 13, 'rest'); f.box(548, 64, 148, 44, '최초 결과 그대로', tone='good', size=14)
    f.arrow(500, 132, 548, 158, tone='bad'); f.text(500, 164, '아니요', 13, 'rest'); f.box(548, 138, 148, 44, 'KEY_REUSED', tone='bad', size=14)
    f.h = 222
    return f

@figure('cc-20-5_지운_키가_돌아왔어요')
def f():
    assert '키를 지운 뒤 다시 옴: 새 승인, 자전거 HELD·10' in app('request-ForgottenKey')
    return race('키를 지웠더니 옛 요청이 새 대여가 됐어요', slots=5, now=4, times=[''] * 5, desc='k1로 빌리고 반납한 뒤 서버가 오래된 키를 지우자, 휴대폰에 남아 있던 k1 요청이 다시 와서 새 대여 10번이 생기는 시간표',
        rows=[lane('손님 앱', (0, '대여', 'k1', 'main', 'w'), (1, '반납', '', 'main', 'w'), (3, 'k1 다시 보냄', '밀린 요청', 'bad', ''), sub=''),
              state('자전거', (0, 1, '빌림·8', 'shared'), (1, 4, '빌릴 수 있음·9', 'plain'), (4, 5, '빌림·10', 'bad')),
              lane('서버', (2, '키 지움', '보존 기간 끝', 'plan', ''), (4, '새 승인', '처음 보는 키', 'bad', 'w^'))])

# ---- 21장 ----
@figure('cc-21-1_끊기는_자리_셋')
def f():
    t = first('request-LostAck'); assert t.count('할 일 UNKNOWN') == 2
    f = Figure('어디에서 끊겨도 손님에게는 똑같아요', 268, '손님, 서버, DB를 오가는 길에서 커밋이 DB에 닿기 전, DB의 커밋 답이 오는 길, 서버의 응답이 가는 길 가운데 어디가 끊겨도 손님은 결과를 모르지만 DB의 승인은 0건 또는 1건인 그림')
    for x, t_, tone in ((24, '손님 앱', 'main'), (300, '서버', 'plan'), (576, 'DB', 'shared')): f.box(x, 58, 120, 40, t_, tone=tone)
    for x in (84, 360, 636): f.line(x, 98, x, 246, 'rest', dashed=True, width=1.5)
    for y, a, b, label, n, cut in ((126, 360, 636, 'COMMIT', '승인 0건', 590), (174, 636, 360, '커밋했어요', '승인 1건', 410), (222, 360, 84, '201 승인', '승인 1건', 140)):
        f.arrow(a, y, b, y, tone='rest'); f.text((a + b) / 2, y - 8, label, 14, 'plain', True, 'middle'); f.text(cut, y + 7, '✕', 20, 'bad', True, 'middle')
    f.box(648, 112, 48, 28, '0건', tone='bad', size=14); f.box(648, 160, 48, 28, '1건', tone='good', size=14); f.box(648, 208, 48, 28, '1건', tone='good', size=14)
    f.h = 262
    return f

@figure('cc-21-2_같은_오류_다른_진실')
def f():
    t = first('request-LostAck'); seen = re.findall(r'앱이 본 것 : (\w+), 할 일 (\w+)', t); assert seen[0] == seen[1]
    return pairs('같은 오류를 받았는데 진실은 달랐어요 (MySQL)', ('끊긴 곳', '앱이 받은 것', 'DB의 승인'), [
        ('COMMIT이 닿기 전', f'[[{seen[0][0]}]]', '0건', 'bad'), ('DB의 답이 오다가', f'[[{seen[1][0]}]]', '1건', 'good'), ('손님이 먼저 끊음', '서버는 정상, 손님은 [[응답 없음]]', '1건', 'good')],
        '커밋 전 끊김과 커밋 뒤 끊김에서 앱은 똑같은 예외를 받지만 DB의 승인은 0건과 1건으로 다르고, 손님이 먼저 끊은 경우도 1건인 비교', widths=(152, 336, 136))

@figure('cc-21-3_없음은_안_됨이_아니에요')
def f():
    assert first('request-LateCommit').count('k1의 결과 조회: NOT_FOUND') == 2
    return race('"없음"을 본 뒤에 커밋됐어요', slots=5, now=2, times=[''] * 5, desc='첫 요청이 아직 커밋하지 않은 동안 결과를 조회해 없음을 보고, 같은 키로 다시 보내 기다린 뒤 첫 요청의 승인 R1을 받는 시간표',
        rows=[lane('첫 요청 k1', (0, '바꿈', '커밋 전', 'main', ''), (1, None, '멈춤', None, '', 2), (3, '커밋', 'R1', 'main', 'w')),
              state('승인 표', (0, 3, '없음', 'plain'), (3, 5, 'R1', 'good')),
              lane('손님', (1, '응답 없음', '', 'rest', ''), (2, '조회', '없음', 'bad', 'r^'), (3, '같은 키로', '기다림', 'plan', ''), (4, 'R1', '같은 승인', 'good', 'r^'))])

@figure('cc-21-4_확인_중에서_나가는_길')
def f():
    f = Figure('"확인 중"은 끝이 있어야 해요', 238, '결과를 모르면 확인 중이 되고, 같은 키로 물어 성공이나 확정된 거절을 들으면 끝나고, 정한 시간을 넘기면 담당자에게 넘기는 상태 그림')
    f.box(24, 104, 120, 48, '요청 보냄', tone='main'); f.arrow(144, 128, 226, 128, '응답 없음'); f.box(226, 100, 170, 56, '확인 중', sub='같은 키로 다시 물음', tone='plan')
    for y, t, sub, tone in ((62, '빌렸어요', '승인 ID를 들음', 'good'), (116, '빌리지 못했어요', '확정된 거절을 들음', 'bad'), (170, '담당자에게', '정한 시간을 넘김', 'rest')):
        f.arrow(396, 128, 470, y + 23, tone=tone if tone != 'rest' else 'rest'); f.box(470, y, 226, 46, t, sub=sub, tone=tone)
    f.h = 232
    return f

@figure('cc-21-5_손님_앱의_화면')
def f():
    t = app('kotlin-Rent'); n = [re.findall(r'부른 수 (\d+)', l)[0] for l in t.splitlines()]; s = [re.findall(r'([\d.]+)초', l)[-1] for l in t.splitlines()]
    return pairs('손님 앱은 세 가지로 끝나요', ('서버의 답', '앱이 한 일', '화면'), [
        ('한 번 잃고, 승인', f'[[같은 키]]로 {n[0]}번, {s[0]}초', '빌렸어요', 'good'), ('이미 나감', f'{n[1]}번 만에 끝. 다시 안 보냄', '빌릴 수 없어요', 'bad'), ('끝내 답 없음', f'[[같은 키]]로 {n[2]}번, {s[2]}초에서 멈춤', '확인 중', 'plan')],
        '응답을 한 번 잃으면 같은 키로 다시 보내 빌렸어요, 확정된 거절이면 바로 빌릴 수 없어요, 끝내 답이 없으면 실패가 아니라 확인 중으로 끝나는 비교', widths=(152, 326, 146))

# ---- 22장 ----
@figure('cc-22-1_키가_막는_것')
def f():
    f = Figure('멱등 키가 막는 중복, 못 막는 중복', 262, '같은 명령의 되풀이는 멱등 키가 막지만, 두 회원의 경쟁은 조건부 UPDATE가, 새 키로 또 누른 것은 업무 규칙이, 밖으로 나간 문자와 장치 명령은 받는 쪽의 키가 막아야 하는 표')
    for i, (what, who, ok) in enumerate((('같은 요청이 두 번 옴', '멱등 키', True), ('두 회원이 한 자전거를 누름', '조건부 UPDATE', False), ('같은 회원이 새 키로 또 누름', '업무 규칙', False), ('문자, 결제, 자물쇠 명령', '받는 쪽도 아는 키', False))):
        y = 58 + i * 49; f.box(24, y, 280, 40, what, tone='plain', size=14); f.arrow(304, y + 20, 350, y + 20, tone='good' if ok else 'rest'); f.box(350, y, 210, 40, who, tone='good' if ok else 'shared', size=14)
        mark(f, 578, y + 25, ok, '키가 막음' if ok else '키로는 안 됨', 14)
    f.h = 258
    return f

@figure('cc-22-2_키와_돈을_따로_커밋')
def f():
    m = [int(x) for x in re.findall(r'돌려준 돈 (\d+)원', first('request-KeyApart'))]; assert m == [0, 200, 100]
    return pairs('돌려줄 돈은 100원. 중간에 멈추고 다시 보냈어요', ('순서', '첫 요청이 멈춘 곳', '돌려준 돈'), [
        ('키를 먼저', '키 저장 · 커밋\n[[멈춤]]', f'{m[0]}원', 'bad'), ('돈을 먼저', '돈 보냄 · 커밋\n[[멈춤]]', f'{m[1]}원', 'bad'), ('한 트랜잭션', '키 저장, 돈 보냄\n[[멈춤]], 모두 취소', f'{m[2]}원', 'good')],
        '키를 먼저 커밋하면 돈이 0원, 돈을 먼저 커밋하면 200원, 한 트랜잭션이면 100원이 되는 결과', widths=(132, 340, 152))

@figure('cc-22-3_이력만_또는_예약')
def f():
    f = Figure('승인 하나의 트랜잭션', 236, '성공 이력만 쓰는 흐름은 승인과 키를 한 트랜잭션으로 넣고, 예약하는 흐름은 먼저 처리 중을 커밋한 뒤 승인과 성공 표시를 한 트랜잭션으로 넣는 비교')
    f.text(24, 93, '성공 이력만', 15, 'plain', True); f.text(24, 165, '먼저 예약', 15, 'plain', True)
    f.box(296, 64, 200, 48, '승인, 키', sub='한 트랜잭션', tone='good', size=14)
    f.box(126, 136, 140, 48, '처리 중', sub='따로 커밋', tone='plan', size=14); f.arrow(266, 160, 296, 160); f.box(296, 136, 200, 48, '승인, 성공으로 바꿈', sub='한 트랜잭션', tone='good', size=14)
    f.text(516, 93, '실패하면 흔적이 없음', 14, 'rest', True); f.text(516, 165, '진행과 거절도 남음', 14, 'rest', True)
    f.h = 204
    return f

@figure('cc-22-4_명령_기록의_상태')
def f():
    f = Figure('명령 기록은 이렇게 움직여요', 262, '처리 중에서 성공, 거절, 다시 가능으로 바뀌고, 다시 가능이거나 처리 중인 채 한도를 넘기면 다음 시도가 넘겨받아 다시 처리 중이 되는 상태 그림')
    f.box(24, 112, 150, 52, 'PROCESSING', sub='처리 중', tone='plan', size=14)
    f.box(470, 58, 226, 46, 'SUCCEEDED', sub='늘 같은 승인', tone='good', size=14); f.box(470, 116, 226, 46, 'REFUSED', sub='늘 같은 거절', tone='bad', size=14); f.box(470, 174, 226, 46, 'RETRYABLE', sub='교착, 시간 초과', tone='shared', size=14)
    f.arrow(174, 128, 470, 81, tone='good'); f.arrow(174, 138, 470, 139, tone='bad'); f.arrow(174, 150, 470, 192, tone='rest')
    f.shapes.append('<path d="M 470 208 C 330 236, 130 236, 110 168" fill="none" stroke="#1971C2" stroke-width="2" marker-end="url(#tip-main)"/>'); f.text(262, 246, '넘겨받음 · 시도 +1', 14, 'main', True, 'middle')
    f.shapes.append('<path d="M 70 112 C 60 70, 130 70, 122 108" fill="none" stroke="#1971C2" stroke-width="2" marker-end="url(#tip-main)"/>'); f.text(24, 72, '한도를 넘김 · 시도 +1', 14, 'main', True)
    f.h = 260
    return f

@figure('cc-22-5_늦게_깨어난_첫_시도')
def f():
    t = first('request-LateWorker'); assert t.count('두 응답이 같은 승인, 승인 1건') == 2
    return race('늦게 깨어난 시도는 기록을 못 바꿔요', slots=5, now=None, times=[''] * 5, desc='시도 1이 바꾸고 멈춘 사이 시도 2가 기록을 넘겨받고, 깨어난 시도 1은 시도 번호가 달라 0행이 되어 되돌리고, 시도 2가 승인을 끝내는 시간표',
        rows=[lane('시도 1', (0, '자전거 바꿈', '커밋 전', 'main', ''), (1, None, '멈춤', None, '', 2), (3, '성공 적기', '시도 = 1?', 'bad', 'x')),
              state('명령 기록', (0, 2, '처리 중 · 시도 1', 'plain'), (2, 4, '처리 중 · 시도 2', 'plan'), (4, 5, '성공 · 시도 2', 'good')),
              lane('시도 2', (2, '넘겨받음', '한도 지남', 'plan', 'w^'), (3, None, '기다림', None, ''), (4, '승인', '커밋', 'good', 'w^'))])

# ---- 23장 ----
@figure('cc-23-1_층마다_세_번')
def f():
    t = app('request-Amplify'); n = re.search(r'앱 3번 × 문지기 3번 × 승인 서비스 3번: 문지기 (\d+), 승인 서비스 (\d+), 자물쇠 서비스 (\d+)번', t).groups(); m = re.search(r'앱 3번 × 문지기 1번 × 승인 서비스 1번: 문지기 (\d+), 승인 서비스 (\d+), 자물쇠 서비스 (\d+)번', t).groups()
    f = Figure('손님 한 명이 한 번 눌렀어요', 222, f'앱, 문지기, 승인 서비스가 저마다 세 번씩 부르면 층마다 {n[0]}, {n[1]}, {n[2]}번 불리고, 앱만 세 번 부르면 {m[0]}, {m[1]}, {m[2]}번인 비교')
    for i, t_ in enumerate(('문지기', '승인 서비스', '자물쇠 서비스')): f.text(276 + i * 170, 74, t_, 14, 'rest', True, 'middle')
    for y, name, v, tone in ((84, '층마다 세 번', n, 'bad'), (150, '앱만 세 번', m, 'good')):
        f.text(24, y + 31, name, 15, 'plain', True); f.arrow(150, y + 26, 206, y + 26, tone='rest')
        for i, k in enumerate(v):
            f.box(206 + i * 170, y, 140, 52, k + '번', tone=tone if i == 2 else 'main', size=22 if i == 2 else 17)
            if i: f.arrow(176 + i * 170, y + 26, 206 + i * 170, y + 26)
    f.h = 216
    return f

@figure('cc-23-2_모두가_함께_돌아와요')
def f():
    t = app('request-Storm'); names = re.findall(r'^  (.+): 모두 (\d+)번 부름, 모두 성공하기까지 살아난 뒤 ([\d.]+)초', t, re.M); rows = [[int(v) for v in r.split()] for r in re.findall(r'부른 수: ([\d ]+)', t)]
    f = Figure('손님 300명이 다시 부른 때', 340, '늘 0.1초를 쉬면 부름이 계속 이어지고, 두 배씩 쉬면 모두가 같은 순간에 몰려오고, 조금씩 다르게 쉬면 부름이 빠르게 흩어지는 세 막대그래프')
    x0, w, top = 232, 11.4, max(map(max, rows))
    f.shapes.append(f'<rect x="{x0:g}" y="52" width="{10 * w:g}" height="246" fill="#F1F3F5"/>'); f.text(x0 + 5 * w, 68, '서버 멈춤', 13, 'rest', True, 'middle')
    for i, ((name, calls, sec), row) in enumerate(zip(names, rows)):
        base = 142 + i * 78; tone = 'good' if i == 2 else 'bad'
        f.text(24, base - 38, ('늘 0.1초 쉼', '두 배씩 쉼', '두 배씩, 다르게')[i], 14, 'plain', True); f.text(24, base - 18, f'{int(calls):,}번 부름', 14, tone, True); f.text(24, base + 1, f'살아난 뒤 {sec}초', 14, tone, True)
        for k, v in enumerate(row):
            if v: h = v / top * 62; f.shapes.append(f'<rect x="{x0 + k * w + 1:g}" y="{base - h:g}" width="{w - 2:g}" height="{h:g}" fill="{"#2B8A3E" if i == 2 else "#C92A2A"}"/>')
        f.line(x0, base, 696, base, 'plain', width=1.5)
    for s in range(5): f.text(x0 + s * 10 * w, 318, f'{s}초', 13, 'rest', anchor='middle')
    f.h = 332
    return f

@figure('cc-23-3_모두_합쳐_3초')
def f():
    f = Figure('시도마다 1초, 모두 합쳐 3초', 190, '1초짜리 시도와 짧은 쉼을 되풀이하다가 전체 3초가 되면 셋째 시도가 남아 있어도 멈추고 확인 중을 보여 주는 시간표')
    x = lambda s: 60 + s * 190
    for s in range(4): f.text(x(s), 74, f'{s}초', 13, 'rest', anchor='middle')
    f.line(x(3), 82, x(3), 152, 'bad', dashed=True)
    bar(f, x(0), x(1), 92, '첫 시도', 'main'); bar(f, x(1), x(1.12), 92, '', None); bar(f, x(1.12), x(2.12), 92, '둘째 시도', 'main'); bar(f, x(2.12), x(2.4), 92, '쉼', None); bar(f, x(2.4), x(3), 92, '셋째 시도', 'main')
    f.box(x(3) + 8, 90, 58, 34, '멈춤', tone='bad', size=14); f.text(x(3), 170, '화면은 "확인 중"', 14, 'plan', True, 'middle')
    f.h = 184
    return f

@figure('cc-23-4_떠난_손님의_일')
def f():
    v = re.findall(r'제때 끝난 일 (\d+), 떠난 뒤에 한 일 (\d+), 버린 일 (\d+), 새 손님이 기다린 시간 ([\d.]+)초', app('request-Wasted'))
    f = Figure('손님은 1초, 일은 0.3초씩, 열 개가 밀렸어요', 236, f'마감을 안 보면 떠난 손님의 일 {v[0][1]}개까지 하느라 새 손님이 {v[0][3]}초 기다리고, 마감을 보면 {v[1][2]}개를 버려 {v[1][3]}초만 기다리는 비교')
    k = 178; x0 = 24
    for i, (name, r) in enumerate((('마감을 안 봄', v[0]), ('마감을 봄', v[1]))):
        y = 66 + i * 80; f.text(x0, y + 10, name, 14, 'plain', True)
        for j in range(int(r[0]) + int(r[1])): bar(f, x0 + j * .3 * k, x0 + (j + 1) * .3 * k - 3, y + 20, '', 'good' if j < int(r[0]) else 'rest', 30)
        end = x0 + (int(r[0]) + int(r[1])) * .3 * k; bar(f, end, end + .3 * k - 3 + 20, y + 20, '새 손님', 'main', 30, 14); f.text(end + .3 * k + 26, y + 40, f'{r[3]}초', 14, 'good' if i else 'bad', True)
    f.line(x0 + k, 60, x0 + k, 204, 'bad', dashed=True); f.text(x0 + k, 222, '1초, 손님이 떠남', 14, 'bad', True, 'middle')
    f.h = 236
    return f

@figure('cc-23-5_느린_이웃')
def f():
    v = re.findall(r'^  (.+): 지도가 가장 오래 걸린 시간 ([\d.]+)초, 자물쇠 서비스를 부른 수 (\d+)', app('request-SlowNeighbor'), re.M)
    f = Figure('자물쇠 서비스가 느려진 동안, 지도는?', 262, '그냥 부르면 상관없는 지도 요청까지 몇 초를 기다리고, 기다리는 한도와 동시 수 한도를 두면 거의 기다리지 않는 막대')
    f.text(212, 70, '지도가 가장 오래 걸린 시간', 13, 'rest'); f.text(560, 70, '자물쇠를 부른 수', 13, 'rest')
    for i, (n, sec, calls) in enumerate(v):
        y = 82 + i * 42; tone = 'bad' if float(sec) > 1 else 'main' if float(sec) > .3 else 'good'; w = max(float(sec) / 4 * 290, 4)
        f.text(24, y + 20, n.replace('0.2초까지만 기다림', '0.2초만 기다림'), 14, 'plain', True); f.box(212, y, w, 28, '', tone=tone); f.text(220 + w, y + 20, sec + '초', 14, tone, True); f.text(560, y + 20, calls + '번', 14, 'plain', True)
    f.h = 254
    return f

@figure('cc-23-6_회로_차단기')
def f():
    f = Figure('차단기는 전화를 잠시 끊어 둬요', 196, '닫힘에서 연달아 다섯 번 실패하면 열림이 되어 바로 거절하고, 1초 뒤 하나만 보내 보는 반열림에서 성공하면 닫힘, 실패하면 다시 열림이 되는 상태 그림')
    f.box(24, 82, 150, 52, '닫힘', sub='그대로 부름', tone='good'); f.box(286, 82, 150, 52, '열림', sub='바로 거절', tone='bad'); f.box(546, 82, 150, 52, '반열림', sub='하나만 보내 봄', tone='plan')
    f.arrow(174, 100, 286, 100, '연속 5번 실패', tone='bad'); f.arrow(436, 100, 546, 100, '1초 뒤'); f.arrow(546, 122, 436, 122, tone='bad'); f.text(491, 142, '실패', 14, 'bad', True, 'middle')
    f.shapes.append('<path d="M 621 134 C 621 184, 99 184, 99 138" fill="none" stroke="#2B8A3E" stroke-width="2" marker-end="url(#tip-good)"/>'); f.text(230, 166, '성공', 14, 'good', True)
    f.h = 194
    return f
