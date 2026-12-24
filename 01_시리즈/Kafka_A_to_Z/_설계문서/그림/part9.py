"""9부(32~35장)의 그림. 값은 _실습/기록의 spring/PoisonPill, ThirdTime, Overtake, FourKindsKt, Herd, DltDown, WhereTo, ReplayTwice, CannotRead, WhatDltGot, WhatLeaks, BatchWithHole, FourCombos, Changes, RegistryTalk, DeployOrder에서 옮겼어요."""
import re

from kf_fig import Figure, figure, flow, log, matrix, plog, steps, table

# ---- 32장 ----
@figure('kf-32-1_어디까지_멈추나')
def f():
    f = Figure('한 건이 막히면 같은 파티션의 뒤가 모두 기다려요', 306, '0번 파티션의 R2가 되풀이 실패하는 동안 R3이 기다리고 1번 파티션은 스레드가 따로면 계속 가는 그림')
    plog(f, 170, 74, [('R1', 'good'), ('R2', 'bad'), ('R3', 'rest'), ('R4', 'rest')], cw=104, name='파티션 0', end=False)
    f.text(170 + 208, 154, '✕ 되풀이 실패', 14, 'bad', True, 'middle', room=200); f.text(482, 154, '차례를 못 받아요', 14, 'rest', True, 'start')
    plog(f, 170, 196, [('S1', 'good'), ('S2', 'good'), ('S3', 'good')], cw=104, name='파티션 1', end=False)
    f.text(500, 222, '다른 스레드면 계속 가요', 14, 'good', True)
    f.text(24, 288, 'R2를 언제 포기할지가 R3이 언제 갈지를 정해요', 14, 'now', True); return f

@figure('kf-32-2_네_종류의_실패')
def f():
    v = log('spring/FourKindsKt')
    return steps('실패마다 할 일이 달라요', ('무슨 일', '기다리면 나아지나요?', '할 일'), [
        ('잠깐의 장애', 'DB나 상대 서버가 돌아오면 돼요', '간격을 늘려 다시', 'good'),
        ('결과를 모름', '보냈는데 답이 끊겼어요. 이미 됐을 수 있어요', '먼저 물어보기', 'now'),
        ('잘못된 내용', '백 번 해도 같은 자리에서 실패해요', '바로 격리', 'bad'),
        ('업무상 거절', '실패가 아니라 정해진 답이에요', '결과로 저장', 'main')],
        '모두 "예외"로 뭉치면 넷 다 똑같이 되풀이돼요', '일시적 장애, 결과 모름, 잘못된 내용, 업무상 거절 네 종류와 각각의 할 일', widths=(130, 354, 140))

@figure('kf-32-3_두_기다림')
def f():
    a, b = log('spring/ThirdTime').split('[재시도 토픽')
    g = lambda s: [(float(t), k, h, w) for t, k, h, w in re.findall(r'([\d.]+)초\s+A:(R\d)\s+(APPLIED|실패)\s+(\S.*)', s)]
    f = Figure('그 자리에서 기다리면 순서가, 옮겨서 기다리면 속도가 남아요', 372, '그 자리에서 기다리면 R3이 R2 뒤에 처리되고 재시도 토픽으로 옮기면 R3이 먼저 처리되는 시간표')
    x = lambda t: 190 + t * 150
    for y, name, sub, rows in ((74, '그 자리', '원래 파티션', g(a)), (214, '옮겨서', '재시도 토픽', g(b))):
        f.text(24, y + 38, name, 15, 'plain', True); f.text(24, y + 58, sub, 13, 'rest')
        for i, r in enumerate(('R1', 'R2', 'R3')):
            yy = y + i * 34; f.text(150, yy + 19, r, 14, 'plain', True); f.line(180, yy + 14, 690, yy + 14, 'plain', width=1.5)
            mine = [q for q in rows if q[1] == r]
            for (t0, *_), (t1, *_) in zip(mine, mine[1:]): f.empty(x(t0) + 10, yy + 4, (t1 - t0) * 150 - 20, 20)
            for t, _, how, _ in mine:
                ok = how == 'APPLIED'; f.box(x(t) - 14, yy, 28, 28, '✓' if ok else '✕', tone='good' if ok else 'bad', size=14)
            if r == 'R3': f.text(x(mine[-1][0]) + 24, yy + 19, f'{mine[-1][0]:g}초', 14, 'bad' if y < 100 else 'good', True)
    for t in range(4): f.text(x(t), 338, f'{t}초', 13, 'rest', False, 'middle')
    f.text(24, 362, 'R2가 빗금 동안 기다려요. 위에서는 R3도 함께 기다려요', 13, 'rest'); return f

@figure('kf-32-4_앞지르기')
def f():
    v = log('spring/Overtake'); trust, check = re.findall(r'지도\s+(\d+번 .+)', v)
    f = Figure('재시도 토픽에서 쉬는 동안 뒤의 것이 앞질러요', 300, '자전거 B17의 상태 8이 재시도 토픽에 간 사이 9와 10이 처리되고 마지막에 8이 처리되어 지도가 틀리는 그림')
    f.text(24, 88, '원래 토픽', 14, 'shared', True); f.text(24, 158, '재시도 토픽', 14, 'shared', True)
    f.box(140, 64, 120, 40, '8 확보 ✕', tone='bad', size=14); f.box(280, 64, 120, 40, '9 반납', tone='good', size=14); f.box(420, 64, 130, 40, '10 대여 가능', tone='good', size=14)
    f.arrow(200, 104, 200, 134, tone='bad'); f.empty(140, 134, 420, 40, '쉬는 중'); f.box(572, 134, 124, 40, '8 확보 ✓', tone='now', size=14); f.arrow(560, 154, 572, 154, tone='now')
    f.box(24, 206, 326, 52, f'지도: {trust}', sub='온 순서대로 덮어씀', tone='bad', size=15); f.box(370, 206, 326, 52, f'지도: {check}', sub='번호가 클 때만 덮어씀', tone='good', size=15)
    f.text(24, 286, '실제 자전거는 10번 상태예요', 14, 'rest'); return f

@figure('kf-32-5_한꺼번에_두드림')
def f():
    v = re.findall(r'0.1초 칸\) (\d+)곳, 한 칸에 가장 많이 (\d+)번', log('spring/Herd'))
    f = Figure('똑같이 기다리면 똑같은 순간에 다시 몰려요', 286, '간격을 흩뜨리지 않으면 60번이 세 순간에 몰리고 흩뜨리면 여러 순간으로 나뉘는 그림')
    x = lambda t: 190 + t * 66
    f.text(24, 108, '그대로', 15, 'plain', True); f.text(24, 128, f'한 칸에 {v[0][1]}번', 13, 'bad', True)
    f.text(24, 194, '흩뜨림', 15, 'plain', True); f.text(24, 214, f'많아야 {v[1][1]}번', 13, 'good', True)
    for y in (134, 220): f.line(180, y, 696, y, 'plain', width=1.5)
    for t in (1, 3, 7): f.shapes.append(f'<rect x="{x(t) - 5:g}" y="70" width="10" height="64" rx="2" fill="#FFE3E3" stroke="#E03131" stroke-width="1.5"/>')
    for c, w in ((1, .5), (3, .9), (6.6, 1.1)):                                   # 폭의 모양만 보여요. 높이는 어림이에요
        n = 9
        for i in range(n):
            t = c - w + 2 * w * i / (n - 1); h = 10 + 9 * (1 - abs(i - 4) / 4)
            f.shapes.append(f'<rect x="{x(t) - 4:g}" y="{220 - h:g}" width="8" height="{h:g}" rx="2" fill="#D3F9D8" stroke="#2F9E44" stroke-width="1.5"/>')
    for t in range(8): f.text(x(t), 242, f'{t}초', 13, 'rest', False, 'middle')
    f.text(24, 272, '아래 줄은 흩어진 모양만 그렸어요', 13, 'rest'); return f

# ---- 33장 ----
@figure('kf-33-1_격리는_중간역')
def f():
    f = Figure('격리 토픽은 끝이 아니라 중간이에요', 286, '원래 토픽에서 격리 토픽으로 옮긴 뒤 사람이 까닭을 보고 다시 넣거나 닫아야 끝나는 그림')
    f.box(24, 90, 130, 58, '원래 토픽', sub='위치는 넘어감', tone='shared', size=15); f.box(206, 90, 130, 58, '격리 토픽', sub='원본과 까닭', tone='bad', size=15); f.box(388, 90, 130, 58, '격리 창구', sub='사람이 정해요', tone='now', size=15)
    f.box(570, 60, 126, 50, '지급됨', sub='다시 넣어서', tone='good', size=15); f.box(570, 130, 126, 50, '닫음', sub='까닭을 남기고', tone='good', size=15)
    f.arrow(154, 119, 206, 119, tone='bad'); f.arrow(336, 119, 388, 119, tone='now'); f.arrow(518, 106, 570, 88, tone='good'); f.arrow(518, 132, 570, 154, tone='good')
    f.line(206, 196, 518, 196, 'bad', width=2); f.text(362, 218, '여기 있는 동안은 아직 안 끝난 일', 14, 'bad', True, 'middle')
    f.text(24, 264, '손님은 아직 점수를 못 받았어요', 14, 'rest'); return f

@figure('kf-33-2_격리도_실패할_때')
def f():
    v = re.findall(r'R2를 부른 횟수 (\d+)번, R3 (\S+).*?저장된 위치 (\d)\n.*?격리된 것 (\[.*?\])', log('spring/DltDown'), re.S)
    row = lambda name, sub, r, ok: ((name, sub), [(f'위치 {r[2]}', 'rest' if ok else 'bad'), ('기다려요' if ok else '지나갔어요', 'rest' if ok else 'bad'), ('R2 있음' if 'R2' in r[3] else '영영 없음', 'good' if ok else 'bad')])
    return matrix('격리 토픽에 못 쓰면 어떻게 될까요?', '', ['저장된 위치', '뒤의 R3', '토픽을 살린 뒤'], [
        row('결과를 확인함', '기본값', v[0], True), row('확인하지 않음', 'fail… = false', v[1], False)],
        '멈추는 쪽이 안전해요. 멈춤은 보이지만 사라짐은 안 보여요', '격리 보내기의 결과를 확인하면 위치가 멈추고 확인하지 않으면 R2가 사라지는 표', first=180, h=48)

@figure('kf-33-3_어디로_다시_넣나')
def f():
    v = re.findall(r'반납 (\d)건', log('spring/WhereTo'))
    f = Figure('원래 토픽에 다시 넣으면 멀쩡하던 그룹도 또 받아요', 312, '원래 토픽으로 다시 넣으면 통계 그룹도 네 건을 세고 보상 전용 토픽으로 넣으면 보상만 다시 받는 그림')
    for y, name, tone, n, ok in ((64, '원래 토픽으로', 'bad', v[0], False), (190, '보상 전용 토픽으로', 'good', v[1], True)):
        f.text(24, y + 14, name, 15, tone, True)
        f.box(24, y + 34, 110, 44, 'R2', sub='', tone='now', size=15)
        if ok:
            f.box(214, y + 26, 170, 34, '원래 토픽', tone='rest', size=14); f.box(214, y + 66, 170, 34, 'rewards-replay', tone='good', size=14)
            f.arrow(134, y + 62, 214, y + 82, tone='good'); f.arrow(384, y + 82, 470, y + 82, tone='good'); f.arrow(384, y + 40, 470, y + 40, tone='rest')
        else:
            f.box(214, y + 34, 170, 44, '원래 토픽', tone='shared', size=14); f.arrow(134, y + 56, 214, y + 56, tone='now'); f.arrow(384, y + 50, 470, y + 42, tone='bad'); f.arrow(384, y + 62, 470, y + 78, tone='good')
        f.box(470, y + 22, 226, 36, f'통계 그룹: 반납 {n}건', tone='good' if ok else 'bad', size=14); f.box(470, y + 66, 226, 36, '보상 그룹: 다시 지급', tone='good', size=14)
    return f

@figure('kf-33-4_대사')
def f():
    v = [tuple(map(int, r)) for r in re.findall(r'지급 (\d) \+ 닫음 (\d) \+ 안 끝남 (\d)', log('spring/ReplayTwice'))]
    f = Figure('받은 다섯 건의 갈 곳이 모두 있어야 해요', 246, '처음에는 지급 2건과 안 끝남 3건이고 끝에는 지급 4건과 닫음 1건이 되어 언제나 합이 5인 막대')
    for y, name, (p, c, o) in ((74, '격리 직후', v[0]), (138, '다 정리한 뒤', v[-1])):
        f.text(24, y + 27, name, 15, 'plain', True); x = 150
        for n, t, tone in ((p, '지급', 'good'), (c, '닫음', 'main'), (o, '안 끝남', 'bad')):
            if n: f.box(x + 2, y, n * 109 - 4, 44, f'{t} {n}건', tone=tone, size=15); x += n * 109
    f.note('합이 5가 아니면 어디선가 한 건이 사라진 거예요'); return f

# ---- 34장 ----
@figure('kf-34-1_리스너_앞의_문')
def f():
    f = Figure('바이트를 객체로 바꾸는 일은 리스너보다 앞에서 해요', 316, '깨진 값은 poll 안의 변환기에서 실패해 리스너와 오류 처리기까지 못 가고, 감싸는 변환기를 쓰면 예외를 담은 채 지나가는 그림')
    for y, name, wrap in ((86, '변환기만', False), (208, '감싼 변환기', True)):
        f.text(24, y - 12, name, 15, 'good' if wrap else 'bad', True)
        f.box(24, y, 116, 50, '깨진 바이트', tone='bad', size=14); f.box(196, y, 150, 50, '변환기', sub='poll 안에서', tone='shared', size=14); f.arrow(140, y + 25, 196, y + 25, tone='bad')
        if wrap:
            f.box(402, y, 130, 50, '널 + 예외 헤더', tone='now', size=14); f.arrow(346, y + 25, 402, y + 25, tone='now'); f.box(576, y, 120, 50, '오류 처리기', sub='격리', tone='good', size=14); f.arrow(532, y + 25, 576, y + 25, tone='good')
            f.text(24, y + 80, '한 번 실패하고 다음 레코드로 가요', 14, 'good', True)
        else:
            f.text(364, y + 22, '✕ 예외가 poll 밖으로 튀어나와요', 14, 'bad', True); f.text(364, y + 44, '레코드를 못 받아서 격리할 것도 없어요', 13, 'rest')
            f.text(24, y + 80, '같은 자리를 끝없이 다시 읽어요', 14, 'bad', True)
    return f

@figure('kf-34-2_원본이_바뀜')
def f():
    v = log('spring/WhatDltGot'); b64 = re.search(r'"(eyJ\w+)', v).group(1)
    return steps('격리 토픽에 원본 그대로 들어갔을까요?', ('보내는 변환기', '격리 토픽에 들어간 값', '원본과'), [
        ('글자 변환기', '바이트를 못 받아 오류. 한 건도 안 들어감', '되풀이', 'bad'),
        ('JSON 변환기', f'"{b64[:26]}..."', '달라요', 'bad'),
        ('타입마다 다르게', '{"eventId":"E2","tenantId":"A","ri', '같아요', 'good')],
        '못 읽은 값은 바이트(byte[])예요. 바이트를 그대로 보내는 길이 있어야 해요', '격리로 보낼 때 쓰는 변환기 세 가지와 격리 토픽에 들어간 값', widths=(140, 344, 140))

@figure('kf-34-3_어디로_새나')
def f():
    rows = []
    for l in log('spring/WhatLeaks').splitlines()[1:4]:
        name, *c = re.split(r'\s{2,}', l.strip())
        rows.append((name, [(x, 'bad' if x in ('번호 있음', '한 줄도 없음') else 'good') for x in c[:3]] + [('번호 있음', 'rest')]))
    return matrix('전화번호 하나가 퍼진 곳', '', ['로그', '예외 메시지', '스택 헤더', 'DLT 값'], rows,
        'DLT의 값은 원본이라 지울 수 없어요. 토픽을 읽을 사람을 줄여요', '로그를 남기는 세 방법마다 전화번호가 로그, 예외 메시지 헤더, 스택 헤더, DLT 값에 남는지 보이는 표', first=196, h=40)

@figure('kf-34-4_묶음_속_빈자리')
def f():
    f = Figure('어느 것인지 알려 주면 하나만 격리돼요', 270, '묶음에서 빈자리를 모르고 쓰면 세 건 모두 격리되고 헤더를 보고 번호를 알리면 한 건만 격리되는 그림')
    for y, name, cells, end, tone in ((84, '모르고 씀', (('E1', 'bad'), ('빈자리', 'bad'), ('E3', 'bad')), '격리 3건, 저장 0건', 'bad'), (176, '번호를 알림', (('E1', 'good'), ('빈자리', 'bad'), ('E3', 'good')), '격리 1건, 저장 2건', 'good')):
        f.text(24, y + 26, name, 15, 'plain', True)
        for i, (t, c) in enumerate(cells): f.box(150 + i * 100, y, 92, 42, t, tone=c, size=14)
        f.arrow(452, y + 21, 500, y + 21, tone=tone); f.text(512, y + 26, end, 15, tone, True)
    f.text(24, 252, '빨강 = 격리 토픽으로 간 것', 13, 'rest'); return f

# ---- 35장 ----
@figure('kf-35-1_네_조합')
def f():
    v = log('spring/FourCombos')
    f = Figure('배포하는 동안 네 조합이 모두 생겨요', 318, '1판과 2판의 쓰는 쪽과 읽는 쪽을 짝지은 네 조합에서 읽힌 값')
    f.text(24, 62, '1판에는 memo, 2판에는 station이 있어요', 14, 'rest')
    f.text(310, 96, '1판이 읽음', 15, 'plain', True, 'middle'); f.text(566, 96, '2판이 읽음', 15, 'plain', True, 'middle')
    f.text(24, 146, '1판이 씀', 15, 'plain', True); f.text(24, 232, '2판이 씀', 15, 'plain', True)
    f.box(186, 110, 248, 68, 'memo = 바퀴 소리', sub='배포하기 전', tone='rest', size=15); f.box(442, 110, 248, 68, 'station = 모름', sub='받는 쪽 먼저 배포, 옛 레코드', tone='good', size=15)
    f.box(186, 196, 248, 68, 'memo = 없음', sub='보내는 쪽 먼저 배포, 되돌리기', tone='now', size=15); f.box(442, 196, 248, 68, 'station = 시청역', sub='배포가 끝남', tone='good', size=15)
    f.text(24, 302, '빈 값을 받아도 업무가 맞게 도는지까지 봐야 해요', 14, 'now', True); return f

@figure('kf-35-2_바꾼_것과_결과')
def f():
    rows = []
    tone = lambda t: 'good' if t.replace(' ', '') == '됨/됨' else 'now' if '됨' in t else 'bad'
    for l in log('spring/Changes').splitlines()[2:9]:
        name, *c = re.split(r'\s{2,}', l.strip()); name = name.replace('(기본값 있던 memo)', '').replace('이름 바꾸기 ride → rental', '이름 바꾸기').replace('넓히기 int → long', '넓히기(int→long)').replace('타입 바꾸기 int → 글자', '타입 바꾸기').replace('칸 더하기(', '더하기(').replace('단위 바꾸기 분 → 초', '단위 바꾸기')
        rows.append((name, [(t.replace('빈 값', '빈값').replace(' ', ''), tone(t)) for t in c]))
    return matrix('같은 변경도 형식마다 결과가 달라요', '뒤로/앞으로', ['JSON', 'Avro', 'Protobuf'], rows, '단위를 바꾼 줄은 세 형식 모두 오류 없이 틀린 값을 줘요', '바꾼 것 일곱 가지마다 JSON, Avro, Protobuf에서 뒤로 읽기와 앞으로 읽기가 되는지 보이는 표', first=200, h=34)

@figure('kf-35-3_레지스트리의_자리')
def f():
    v = re.search(r'5바이트\s+([\d ]+?) \(스키마 번호 (\d+)\)', log('spring/RegistryTalk'))
    f = Figure('검사는 브로커가 아니라 보내는 쪽의 변환기가 해요', 336, '보내는 쪽과 받는 쪽이 레지스트리에서 스키마를 주고받고 브로커는 바이트만 옮기는 그림')
    f.box(270, 62, 180, 56, '스키마 레지스트리', sub='따로 켜는 서버', tone='now', size=15)
    f.box(24, 170, 150, 60, '보내는 앱', sub='변환기', tone='main', size=15); f.box(285, 170, 150, 60, '브로커', sub='안을 안 봐요', tone='shared', size=15); f.box(546, 170, 150, 60, '받는 앱', sub='변환기', tone='main', size=15)
    f.arrow(110, 170, 270, 104, tone='now'); f.arrow(450, 104, 610, 170, tone='now'); f.arrow(174, 200, 285, 200); f.arrow(435, 200, 546, 200)
    f.text(60, 118, '등록하고 번호 받기', 13, 'now', True); f.text(566, 118, '번호로 스키마 찾기', 13, 'now', True)
    f.text(24, 278, '값', 15, 'plain', True)
    f.box(60, 254, 70, 38, '00', tone='rest', size=14); f.box(134, 254, 150, 38, v.group(1)[3:], tone='now', size=14); f.box(288, 254, 408, 38, 'Avro 바이트', tone='main', size=14)
    f.text(95, 312, '표시', 13, 'rest', False, 'middle'); f.text(209, 312, f'스키마 번호 {v.group(2)}', 13, 'now', True, 'middle'); f.text(492, 312, '칸 이름은 들어 있지 않아요', 13, 'rest', False, 'middle'); return f

@figure('kf-35-4_넓히고_옮기고_좁히기')
def f():
    f = Figure('이름이나 단위는 세 번에 나눠 바꿔요', 330, '분을 초로 바꿀 때 먼저 둘 다 쓰고 읽는 쪽을 옮긴 뒤 옛 칸을 빼는 세 단계')
    y = 74
    for name, w, r, note in (('지금', 'minutes', 'minutes', ''), ('1. 넓히기', 'minutes + seconds', 'minutes', '보내는 쪽 배포'), ('2. 옮기기', 'minutes + seconds', 'seconds 먼저, 없으면 minutes', '받는 쪽 배포'), ('3. 좁히기', 'seconds', 'seconds 먼저, 없으면 minutes', '보내는 쪽 배포')):
        f.text(24, y + 20, name, 15, 'plain', True)
        if note: f.text(24, y + 39, note, 13, 'rest')
        f.box(150, y, 190, 46, w, tone='now' if '+' in w else 'main', size=14); f.arrow(340, y + 23, 392, y + 23); f.box(392, y, 304, 46, r, tone='good' if '먼저' in r else 'main', size=14); y += 56
    f.text(245, 66, '보내는 쪽이 적는 칸', 13, 'rest', False, 'middle'); f.text(544, 66, '받는 쪽이 읽는 칸', 13, 'rest', False, 'middle')
    f.text(24, 318, '옛 레코드가 토픽에 남아 있는 동안은 minutes를 읽는 코드를 지우지 않아요', 14, 'now', True); return f
