"""11부(40~43장)의 그림. 값은 _실습/기록의 java/WhoIsWho, WhatIsWritten, NoMajority, ThreeAlone, ThreeEnds, WaysOut, SlowestInIsr*, Epochs, ReadNearby, OneDown, WithRetries, AfterAppend,
Grid, EligibleLeader, Unclean, StopVsKill, Rolling, LeadersBack, MoveReplica, Racks-*, NewDisk, Upgrade-*에서 옮겼어요."""
import re

from kf_fig import G, N, X, Figure, bar, figure, flow, hbars, lane, log, mark, matrix, plog, race, state, steps, table

# ---- 40장 ----
@figure('kf-40-1_두_가지_장부')
def f():
    f = Figure('Kafka 안에는 장부가 두 가지 있어요', 356, '컨트롤러 세 대가 과반수로 적는 메타데이터 장부와, 파티션마다 리더와 ISR이 적는 토픽 데이터 장부를 견준 그림')
    f.panel(24, 62, 324, 226, '메타데이터 로그', 'shared'); f.panel(372, 62, 324, 226, '토픽 데이터 로그', 'main')
    f.text(40, 112, '누가 무엇을 맡는지 적어요', 14, 'shared', True); f.text(388, 112, '손님의 반납을 적어요', 14, 'main', True)
    for i, (n, t) in enumerate((('컨트롤러 1', 'now'), ('컨트롤러 2', 'shared'), ('컨트롤러 3', 'shared'))): f.box(36 + i * 102, 128, 96, 46, n, sub='활성' if i == 0 else '따라 적음', tone=t, size=14)
    for i, (n, t) in enumerate((('브로커 1', 'now'), ('브로커 2', 'main'), ('브로커 3', 'main'))): f.box(384 + i * 102, 128, 96, 46, n, sub='리더' if i == 0 else '따라 적음', tone=t, size=14)
    for x, a, b in ((40, '클러스터에 하나', '셋 중 둘이 적으면 확정'), (388, '파티션마다 하나', 'ISR 모두가 적으면 확정')):
        f.text(x, 206, a, 15, 'plain', True); f.text(x, 232, b, 15, 'plain', True)
    f.text(40, 268, '토픽, 설정, 리더, ISR', 14, 'rest'); f.text(388, 268, 'A:R1 반납, B:R2 반납 …', 14, 'rest')
    f.note('한쪽의 과반수가 다른 쪽의 ISR을 대신하지 않아요'); return f

@figure('kf-40-2_무엇이_적히나')
def f():
    return steps('반납 세 건을 보내도 메타데이터 로그에는 안 적혀요', ('한 일', '메타데이터 로그에 적힌 줄', '뜻'), [
        ('토픽 만들기', 'TOPIC_RECORD, PARTITION_RECORD', '리더 3, ISR 3대', 'shared'),
        ('설정 바꾸기', 'CONFIG_RECORD', '최소 ISR 2', 'shared'),
        ('반납 세 건 보내기', '적힌 것 없음', '토픽 로그에만', 'rest'),
        ('3번 죽이기', 'PARTITION_CHANGE_RECORD\nBROKER_REGISTRATION_CHANGE', '리더 1\n3번 접근 막음', 'bad'),
        ('3번 다시 켜기', 'REGISTER_BROKER_RECORD\nPARTITION_CHANGE_RECORD', '새로 등록\nISR 다시 3대', 'good')],
        '', '토픽 만들기, 설정, 레코드 보내기, 브로커 죽이기와 되살리기마다 메타데이터 로그에 적힌 레코드의 종류', widths=(150, 330, 142))

@figure('kf-40-3_겸하거나_나누거나')
def f():
    f = Figure('두 역할을 겸하면 한 대가 꺼질 때 둘 다 잃어요', 342, '세 대가 두 역할을 겸하는 배치와, 컨트롤러 세 대와 브로커 세 대를 나눈 배치의 비교')
    for x, title in ((24, '겸하기(연습, 작은 환경)'), (372, '나누기(실서비스)')): f.panel(x, 62, 324, 206, title, 'plain')
    for i in range(3):
        dead = i == 0; f.box(36 + i * 102, 106, 96, 62, f'{i + 1}번', sub='컨트롤러' , tone='bad' if dead else 'shared', size=15, dashed=dead); f.box(36 + i * 102, 172, 96, 44, '브로커', tone='bad' if dead else 'main', size=14, dashed=dead)
        f.box(384 + i * 102, 106, 96, 62, f'10{i + 1}번', sub='컨트롤러', tone='shared', size=15); f.box(384 + i * 102, 172, 96, 44, f'브로커 {i + 1}', tone='bad' if dead else 'main', size=14, dashed=dead)
    f.text(186, 246, '1번을 끄면 표 하나와 사본이 함께 빠져요', 14, 'bad', True, 'middle', room=310); f.text(534, 246, '브로커 1을 꺼도 투표는 셋 그대로', 14, 'good', True, 'middle', room=310)
    f.note('나누면 컨트롤러와 브로커를 따로 재시작하고 늘릴 수 있어요'); return f

@figure('kf-40-4_컨트롤러를_잃으면')
def f():
    t = log('java/NoMajority'); rows = [re.split(r'\s{2,}', l.strip()) for l in t.splitlines()[1:4]]; cell = lambda v: G('됨') if v.startswith('됨') else X('안 됨')
    last = [G('됨'), G('됨'), X('안 됨')]
    assert '안에 새 리더' in t and t.count('뒤 쓰기: 안 됨') == 2
    return matrix('컨트롤러가 하나 남으면 "바꾸는 일"만 멈춰요', '살아 있는 컨트롤러', ('쓰기', '읽기', '새 토픽', '리더 교체'), [
        (n, [cell(c) for c in r[1:4]] + [k]) for n, r, k in zip(('셋', '둘', '하나'), rows, last)],
        '하나 남았을 때는 브로커 한 대만 멈칫해도 쓰기가 멈춰요', '컨트롤러가 셋, 둘, 하나일 때 쓰기, 읽기, 새 토픽 만들기, 리더 교체가 되는지', first=190, h=46)

@figure('kf-40-5_준비는_한_번')
def f():
    f = Figure('준비는 새 폴더에 한 번, 다시 켤 때는 그냥 켜요', 250, '빈 폴더를 준비하고 켠 뒤, 다시 켤 때는 준비 없이 같은 폴더로 켜는 흐름')
    f.box(24, 96, 120, 62, '빈 폴더', tone='rest', size=15); f.box(214, 96, 150, 62, '준비된 폴더', sub='클러스터 번호가 적힘', tone='shared', size=15); f.box(446, 96, 120, 62, '켜진 노드', tone='good', size=15)
    f.arrow(144, 127, 214, 127, '준비', tone='main'); f.arrow(364, 127, 446, 127, '켜기', tone='main')
    f.line(506, 158, 506, 196, 'rest', width=2); f.line(506, 196, 290, 196, 'rest', width=2); f.arrow(290, 196, 290, 158, tone='rest'); f.text(398, 218, '끄기, 재시작', 14, 'rest', True, 'middle')
    f.text(84, 184, '바로 켜면 거절', 14, 'bad', True, 'middle'); f.text(584, 118, '다시 준비하지', 14, 'bad', True, room=112); f.text(584, 140, '않아요', 14, 'bad', True)
    return f

@figure('kf-40-6_따로_준비한_세_대')
def f():
    f = Figure('따로 준비한 세 대는 번호만 같은 세 클러스터예요', 318, '세 대를 저마다 혼자 준비하면 투표자가 자기뿐인 클러스터 셋이 되고, 같은 투표자 명단으로 준비하면 하나가 되는 비교')
    for x, title, tone in ((24, '--standalone을 세 번', 'bad'), (372, '같은 명단으로 세 번', 'good')): f.panel(x, 62, 324, 190, title, tone)
    for i in range(3):
        f.box(40 + i * 100, 108, 90, 56, f'{i + 1}번', sub=f'투표자 [{i + 1}]', tone='bad', size=15, dashed=True); f.box(388 + i * 100, 108, 90, 56, f'{i + 1}번', sub='셋이 함께', tone='good', size=15)
    f.line(478, 136, 488, 136, 'good', width=2); f.line(578, 136, 588, 136, 'good', width=2)
    f.text(186, 194, '클러스터 번호는 셋 다 같아요', 14, 'plain', True, 'middle'); f.text(186, 222, '1번에 만든 토픽을 2번은 몰라요', 14, 'bad', True, 'middle')
    f.text(534, 194, '클러스터 하나', 14, 'plain', True, 'middle'); f.text(534, 222, '어디에 물어도 같은 답이에요', 14, 'good', True, 'middle')
    f.note('셋 다 정상으로 켜지고, 오류는 토픽을 만들 때 처음 나와요'); return f

# ---- 41장 ----
def ends():
    return [(float(a), int(b), int(c), int(d), int(h), isr) for a, b, c, d, h, isr in re.findall(r'^([\d.]+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+\[(.*?)\]$', log('java/ThreeEnds'), re.M)]

@figure('kf-41-1_세_개의_끝')
def f():
    before = ends()[1]; assert before[1:5] == (5, 5, 3, 3) and before[5].count(',') == 2
    f = Figure('ISR은 셋인데, 3번에는 최신 두 건이 없어요', 316, '리더와 2번은 E4까지, 3번은 E2까지 적었고 하이 워터마크는 3인 상태')
    for i, (name, n, tone) in enumerate((('1번(리더)', 5, 'main'), ('2번', 5, 'main'), ('3번', 3, 'main'))):
        y = 78 + i * 58; f.text(24, y + 27, name, 15, 'plain', True)
        for k in range(5):
            if k < n: f.box(120 + k * 84, y, 80, 42, f'E{k}', tone='good' if k < 3 else 'now', size=15)
            else: f.empty(120 + k * 84, y, 80, 42, '')
        f.text(556, y + 27, f'끝 {n}', 15, 'bad' if n == 3 else 'plain', True)
    f.line(370, 66, 370, 254, 'bad', width=2.5); f.text(366, 272, '하이 워터마크 3', 14, 'bad', True, 'middle')
    f.text(120, 272, '소비자가 읽어요', 14, 'good', True); f.text(462, 272, '적혔지만 아직 안 보여요', 14, 'now', True)
    f.text(24, 304, 'ISR은 "지금 같다"가 아니라 "늦지 않게 따라오고 있다"는 명단이에요', 14, 'rest'); return f

@figure('kf-41-2_빠지기까지의_시간표')
def f():
    e = ends(); t = f'{e[2][0]:.0f}초 뒤'; back = f'{e[4][0]:.0f}초 안'
    return race('멈칫한 복제본이 명단에서 빠져야 경계가 움직여요', [
        lane('프로듀서', (1, 'E3, E4 성공', 'acks=1', 'now')),
        state('1번, 2번의 끝', (0, 1, '3', 'main'), (1, 4, '5', 'main')),
        state('3번의 끝', (0, 3, '3', 'bad'), (3, 4, '5', 'main')),
        state('ISR', (0, 2, '1, 2, 3', 'shared'), (2, 3, '1, 2', 'now'), (3, 4, '1, 2, 3', 'shared')),
        state('하이 워터마크', (0, 2, '3', 'bad'), (2, 4, '5', 'good')),
        lane('소비자', (0, 'E2까지', '', 'main'), (1, '더 안 보임', '오류도 없음', 'bad'), (2, 'E4까지', '', 'good', '', 2))],
        4, '', '3번이 멈칫한 뒤 E3와 E4가 소비자에게 보이기까지 ISR과 하이 워터마크가 바뀌는 시간표', left=128, now=1, times=['평소', '3번이 멈칫', t, '3번이 돌아옴'])

@figure('kf-41-3_ISR에서_빠지는_길')
def f():
    w = re.findall(r'\((SIG\w+)\)\s+([\d.]+)초\s+(\d+)초', log('java/WaysOut')); w = {a: (float(b), c) for a, b, c in w}
    slow = float(re.search(r'직후\s+([\d.]+) ms', log('java/SlowestInIsr-30s')).group(1)) / 1000
    return steps('빠지는 길마다 알아채는 쪽과 시간이 달라요', ('3번에게 일어난 일', '누가 어떻게 알아채나', '빠지기까지'), [
        ('차례대로 끔', '3번이 나간다고 먼저 알려요', f'{w["SIGTERM"][0]:.1f}초', 'good'),
        ('갑자기 죽음', '컨트롤러가 심장 박동을 9초 못 받아요', f'{w["SIGKILL"][0]:.1f}초', 'now'),
        ('멈칫함', '컨트롤러가 심장 박동을 9초 못 받아요', f'{w["SIGSTOP"][0]:.1f}초', 'now'),
        ('살아 있는데 못 따라옴', '리더가 30초 넘게 뒤처진 것을 봐요', f'{slow:.0f}초', 'bad')],
        '', '정상 종료, 강제 종료, 멈칫, 못 따라옴의 네 경우에 누가 알아채고 ISR에서 빠지기까지 걸린 시간', widths=(170, 316, 126))

@figure('kf-41-4_가장_느린_복제본을_기다려요')
def f():
    ms = lambda n: [float(x) / 1000 for x in re.findall(r'([\d.]+) ms', log('java/' + n))]
    a, b, c = ms('SlowestInIsr'), ms('SlowestInIsr-30s'), ms('SlowestInIsr-10s')
    return hbars('최소 ISR이 2여도 ISR에 있는 셋째를 기다려요', [
        ('세 대 모두 정상', a[0], 'good', f'{a[0] * 1000:.0f} ms'), ('심장 박동도 멈춤', a[1], 'now', f'{a[1]:.1f}초'),
        ('박동은 있는데 못 따라옴', b[1], 'bad', f'{b[1]:.1f}초'), ('한도를 10초로 줄임', c[1], 'now', f'{c[1]:.1f}초'), ('셋째가 빠진 뒤', a[2], 'good', f'{a[2] * 1000:.0f} ms')],
        '최소 ISR 2인 토픽에서 셋째 복제본이 느릴 때 acks=all 한 건의 답이 오기까지 걸린 시간', '막대는 acks=all 한 건의 답이 오기까지 걸린 시간', left=200)

@figure('kf-41-5_몇_대째_리더가_적었나')
def f():
    f = Figure('번호 구간마다 어느 리더가 적었는지 남아요', 262, '오프셋 0과 1은 0대 리더, 2는 1대 리더, 3은 2대 리더가 적었고 그 시작 번호를 파일에 적어 둔 그림')
    for k, (v, t) in enumerate((('E1', 'main'), ('E2', 'main'), ('E3', 'now'), ('E4', 'shared'))):
        f.box(120 + k * 112, 100, 104, 46, v, tone=t, size=15); f.text(172 + k * 112, 168, f'{k}번', 14, 'rest', False, 'middle')
    f.text(24, 128, '파티션', 15, 'plain', True)
    for x, w, t, tone in ((120, 216, '0대: 1번이 리더', 'main'), (344, 104, '1대: 2번', 'now'), (456, 104, '2대: 1번', 'shared')): f.text(x + w / 2, 88, t, 14, tone, True, 'middle')
    f.text(24, 214, 'leader-epoch-checkpoint', 14, 'plain', True)
    for x, t, tone in ((232, '0대는 0번부터', 'main'), (374, '1대는 2번부터', 'now'), (516, '2대는 3번부터', 'shared')): f.box(x, 194, 132, 32, t, tone=tone, size=14)
    return f

@figure('kf-41-6_가까운_복제본에서_읽기')
def f():
    f = Figure('읽기는 같은 건물의 팔로워에게 맡길 수 있어요', 322, '쓰기는 늘 리더에게 가고, client.rack을 적은 소비자는 같은 랙의 팔로워에게서 읽는 그림')
    f.panel(24, 62, 312, 186, '건물 1', 'rest'); f.panel(384, 62, 312, 186, '건물 3', 'rest')
    f.box(36, 122, 100, 56, '프로듀서', tone='plain', size=15); f.box(204, 122, 112, 56, '1번(리더)', tone='now', size=15)
    f.box(404, 122, 112, 56, '3번(팔로워)', tone='main', size=15); f.box(584, 122, 100, 56, '소비자', sub='rack-3', tone='good', size=15)
    f.arrow(136, 150, 204, 150, '쓰기', tone='now'); f.arrow(316, 150, 404, 150, tone='rest'); f.text(360, 140, '복제', 14, 'rest', True, 'middle'); f.arrow(584, 150, 516, 150, tone='good'); f.text(550, 140, '읽기', 14, 'good', True, 'middle')
    f.text(186, 220, '쓰기는 건물이 달라도 리더에게 가요', 14, 'rest', False, 'middle'); f.text(534, 220, '건물 사이를 두 번 건너지 않아요', 14, 'good', True, 'middle')
    f.note('팔로워도 하이 워터마크까지만 보여 줘요'); return f

# ---- 42장 ----
@figure('kf-42-1_같은_고장_다른_결과')
def f():
    f = Figure('같은 한 대가 빠졌는데 최소 ISR 3만 거절해요', 342, '1번이 꺼져 두 토픽의 ISR이 둘이 되었을 때, 최소 ISR 2인 토픽은 받고 3인 토픽은 거절하는 그림')
    for x, name, need, tone, told in ((24, 'ha', 2, 'good', '성공'), (372, 'strict', 3, 'bad', 'NotEnoughReplicas')):
        f.panel(x, 62, 324, 206, f'{name}: 최소 ISR {need}', tone)
        for i in range(3):
            dead = i == 0; f.box(x + 14 + i * 100, 106, 94, 52, f'{i + 1}번', sub='꺼짐' if dead else 'ISR', tone='bad' if dead else 'main', size=15, dashed=dead)
        f.text(x + 162, 188, f'ISR 2대, 필요한 수 {need}대', 14, 'plain', True, 'middle'); f.box(x + 52, 204, 220, 44, told, tone=tone, size=15)
    f.note('둘 다 복제본 셋, acks=all이에요. 다른 것은 숫자 하나예요'); return f

@figure('kf-42-2_한_대가_나가고_돌아오기까지')
def f():
    t = log('java/OneDown'); sec = re.search(r'정해지기까지 (\d+)초', t).group(1); a = re.search(r'ha\s+끝 위치 (\d+)', t).group(1); b = re.search(r'strict\s+끝 위치 (\d+)', t).group(1)
    return race('실패가 두 종류예요. 잠깐의 실패와 조건 미달', [
        state('1번 브로커', (0, 1, '켜짐', 'good'), (1, 3, '꺼짐', 'bad'), (3, 4, '켜짐', 'good')),
        state('ISR', (0, 1, '3대', 'shared'), (1, 2, '아직 3대', 'bad'), (2, 3, '2대', 'now'), (3, 4, '3대', 'shared')),
        lane('ha (최소 2)', (0, '성공', '', 'good'), (1, 'Timeout', '리더 없음', 'now'), (2, '성공', '', 'good'), (3, '성공', f'오프셋 {a}', 'good')),
        lane('strict (최소 3)', (0, '성공', '', 'good'), (1, 'Timeout', '리더 없음', 'now'), (2, '거절', 'NotEnough…', 'bad'), (3, '성공', f'오프셋 {b}', 'good'))],
        4, '', '1번이 죽고 새 리더가 정해지고 1번이 돌아올 때까지 두 토픽의 쓰기 결과', left=128, now=1, times=['평소', f'{sec}초 동안', '새 리더', '1번이 돌아옴'])

@figure('kf-42-3_최소_ISR과_꺼진_대수')
def f():
    t = log('java/Grid'); blocks = re.split(r'\n\[\d대 꺼짐.*?\n', '\n' + t)[1:]
    got = [[('성공' in re.split(r'\s{2,}', l)[1]) for l in b.splitlines() if re.match(r'^[123]\s', l)] for b in blocks]; assert [len(g) for g in got] == [3, 3, 3]
    c = lambda m, d: G('받음') if got[d][m - 1] else X('거절')
    return matrix('최소 ISR이 클수록 일찍 멈추고, 덜 잃어요', '최소 ISR', ('모두 켜짐', '1대 꺼짐', '2대 꺼짐', '성공한 것의 사본'), [
        ('1', [c(1, 0), c(1, 1), c(1, 2), X('적어도 1벌')]), ('2', [c(2, 0), c(2, 1), c(2, 2), G('적어도 2벌')]), ('3', [c(3, 0), c(3, 1), c(3, 2), G('적어도 3벌')])],
        '복제본 셋에 acks=all로 보냈을 때예요', '최소 ISR 1, 2, 3인 토픽에 0대, 1대, 2대를 끄고 acks=all로 쓴 결과와 성공한 레코드의 사본 수', first=110, h=46)

@figure('kf-42-4_다시_보내기의_한도')
def f():
    r = re.findall(r'→ (.*?) \(([\d.]+)초, 다시 보낸 횟수 (\d+)\)', log('java/WithRetries'))
    return steps('같은 거절인데 설정에 따라 이름과 끝이 달라요', ('보내는 설정', '앱이 받은 답', '걸린 시간'), [
        ('retries=0', 'NotEnoughReplicasException', f'{r[0][1]}초', 'bad'),
        ('한도 8초', f'TimeoutException\n그사이 {r[1][2]}번 다시 보냈어요', f'{r[1][1]}초', 'now'),
        ('한도 2분(기본)', f'성공, 한 줄만 남음\n4초 뒤 1번이 돌아왔어요', f'{r[2][1]}초', 'good')],
        '기본 설정에서는 조건 미달도 TimeoutException으로 보여요', '재시도 없이, 한도 8초로, 기본 한도로 보냈을 때 앱이 받은 답과 걸린 시간', widths=(160, 330, 122))

@figure('kf-42-5_실패라고_했는데_남아_있어요')
def f():
    t = log('java/AfterAppend'); assert 'TimeoutException' in t and '소비자가 보는 끝  1' in t
    return race('"실패"를 받은 E2가 나중에 나타나요', [
        lane('앱', (0, 'E2 보냄', '', 'main'), (1, 'Timeout', '실패로 앎', 'bad'), (3, 'E2 또 보냄', '성공', 'now')),
        lane('1번, 2번 디스크', (0, 'E1, E2', '이미 적음', 'shared', '', 3), (3, 'E1, E2, E2', '', 'bad')),
        state('3번', (0, 2, '멈칫', 'bad'), (2, 4, '돌아옴', 'good')),
        lane('소비자', (0, 'E1만', '', 'rest', '', 2), (2, 'E1, E2', '늦게 나타남', 'now'), (3, 'E1, E2, E2', '두 줄', 'bad'))],
        4, '', '최소 ISR 3인 토픽에서 리더가 적은 뒤 셋째가 빠져 앱은 시간 초과를 받았지만 레코드는 남아 나중에 두 줄이 되는 순서', left=128, now=1, times=['보냄', '15초 뒤', '3번 돌아옴', '다시 보냄'])

@figure('kf-42-6_성공했던_줄이_잘려요')
def f():
    t = log('java/Truncated'); assert t.count('오프셋 1  E3  1대') == 3 and '오프셋 1  E2  0대' in t
    f = Figure('돌아온 1번은 E2를 지우고 E3를 베껴요', 300, '1번 디스크의 오프셋 1이 0대 리더의 E2에서 1대 리더의 E3로 바뀌는 그림')
    for x, when, last, tone, sub in ((24, '1번이 돌아오기 전', 'E2', 'bad', '0대'), (372, '1번이 돌아온 뒤', 'E3', 'good', '1대')):
        f.panel(x, 62, 324, 166, when, 'plain')
        for y, n, v, k, s in ((100, '1번', last, tone, sub), (162, '2번', 'E3', 'good', '1대')):
            f.text(x + 16, y + 32, n, 15, 'plain', True); f.box(x + 66, y, 112, 52, 'E1', sub='0대', tone='main', size=15); f.box(x + 186, y, 112, 52, v, sub=s, tone=k, size=15)
    f.note('E2를 보낸 앱은 "성공, 오프셋 1"을 받았어요(acks=1)'); return f

@figure('kf-42-7_다_가진_복제본을_기억해요')
def f():
    t = log('java/EligibleLeader'); on, off = t.split('[ELR 끔]'); assert '리더 2번' in on.split('2번만 돌아옴')[1][:12] and '리더 없음' in off.split('2번만 돌아옴')[1][:12]
    return race('ELR은 "빠졌지만 다 가진" 복제본을 기억해요', [
        state('켜진 노드', (0, 1, '1, 2, 3', 'good'), (1, 2, '1, 2', 'now'), (2, 3, '1', 'now'), (3, 4, '2', 'bad')),
        state('ISR', (0, 1, '1, 2, 3', 'shared'), (1, 2, '1, 2', 'shared'), (2, 3, '1', 'shared'), (3, 4, '2', 'shared')),
        state('ELR', (0, 2, '없음', 'rest'), (2, 3, '2', 'good'), (3, 4, '1', 'good')),
        lane('ELR을 켜면', (0, '1번이 리더', '', 'main', '', 3), (3, '2번이 리더', '잃은 것 없음', 'good')),
        lane('ELR이 없으면', (0, '1번이 리더', '', 'main', '', 3), (3, '리더 없음', '1번을 기다림', 'bad'))],
        4, '', '세 대가 차례로 꺼지고 2번만 돌아왔을 때 ELR이 있으면 2번이 리더가 되고 없으면 리더가 없는 비교', left=128, now=3, times=['모두 켜짐', '3번 꺼짐', '2번도 꺼짐', '2번만 켜짐'])

@figure('kf-42-8_억지로_뽑은_리더')
def f():
    t = log('java/Unclean'); assert '남은 것 [E1]' in t and '번호만 저장한 그룹        지급한 것 [E1, E2]     저장한 위치 2, 끝 2, 밀린 양 0' in t
    f = Figure('번호가 같아서 바뀐 줄을 아무도 몰라요', 326, '억지로 뽑은 리더가 오프셋 1을 E3로 채워, 이미 1번까지 읽은 소비자가 E3를 건너뛰는 그림')
    for y, name, v, tone in ((84, '뽑기 전 로그', 'E2', 'bad'), (162, '뽑은 뒤 로그', 'E3', 'good')):
        f.text(24, y + 32, name, 15, 'plain', True); f.box(160, y, 120, 52, 'E1', tone='main', size=15); f.box(290, y, 120, 52, v, tone=tone, size=15)
    f.text(220, 154, '0번', 14, 'rest', False, 'middle'); f.text(350, 154, '1번', 14, 'rest', False, 'middle')
    f.line(416, 76, 416, 222, 'now', width=2.5); f.text(424, 92, '저장한 위치 2', 14, 'now', True)
    f.text(424, 120, 'E1, E2까지 지급했어요', 14, 'plain', True); f.text(424, 180, '끝도 2, 밀린 양 0', 14, 'bad', True); f.text(424, 206, 'E3는 지급되지 않아요', 14, 'bad', True)
    f.text(24, 250, '사라진 E2: 지급했는데 근거가 없어요', 14, 'bad', True); f.text(372, 250, '새로 온 E3: 근거가 있는데 지급이 없어요', 14, 'bad', True, room=330)
    f.note('자리만 저장하지 말고 "몇 대 리더의 몇 번"을 저장해요'); return f

# ---- 43장 ----
@figure('kf-43-1_한_대씩_바꾸는_순서')
def f():
    f = Figure('다음 대로 넘어가는 조건은 "ISR이 다시 셋"이에요', 330, '한 대를 차례대로 끄고, 바꾸고, 켜고, ISR이 돌아오기를 기다린 다음 다음 대로 넘어가고, 끝나면 리더를 돌려놓는 순서')
    for i, (n, s, t) in enumerate((('차례대로 끄기', '리더를 먼저 넘겨요', 'main'), ('바꾸기', '설정, 버전, 디스크', 'plain'), ('켜기', '빠진 것을 베껴요', 'main'), ('기다리기', 'ISR이 셋이 될 때까지', 'now'))):
        f.box(24 + i * 172, 72, 148, 60, n, sub=s, tone=t, size=15)
        if i < 3: f.arrow(172 + i * 172, 102, 196 + i * 172, 102, tone='rest')
    f.line(614, 132, 614, 168, 'now', width=2); f.line(614, 168, 98, 168, 'now', width=2); f.arrow(98, 168, 98, 132, tone='now'); f.text(356, 190, '돌아왔으면 다음 대로. 안 돌아오면 여기서 멈춰요', 14, 'now', True, 'middle')
    f.box(24, 210, 330, 52, '세 대가 모두 끝나면 리더를 제자리로', tone='good', size=14); f.box(366, 210, 330, 52, '안 돌아오면 그 대부터 고쳐요', tone='bad', size=14)
    f.note('두 대를 한꺼번에 끄면 최소 ISR 2를 못 채워 쓰기가 멈춰요'); return f

@figure('kf-43-2_차례대로_끄기와_죽이기')
def f():
    ms = [int(x) for x in re.findall(r'\)\s+(\d+) ms', log('java/StopVsKill'))]
    return hbars('차례대로 끄면 리더를 넘기고 나가요', [('차례대로 끔', ms[0], 'good', f'{ms[0] / 1000:.1f}초'), ('갑자기 죽임', ms[1], 'bad', f'{ms[1] / 1000:.1f}초')],
        '리더 브로커를 차례대로 끈 때와 갑자기 죽인 때 프로듀서가 가장 길게 기다린 시간', '막대는 그동안 프로듀서가 가장 길게 기다린 답이에요. 실패는 둘 다 0건', left=150)

@figure('kf-43-3_기다린_때와_서두른_때')
def f():
    t = log('java/Rolling'); worst = re.findall(r'가장 긴 시간 ([\d.]+)초', t); bad = re.search(r'TimeoutException=(\d+)', t).group(1); sec = re.findall(r'\] (\d+)초 걸림', t)
    return race('켜진 것만 보고 다음을 끄면 ISR이 모자라요', [
        state('기다린 때', (0, 1, '1번 꺼짐', 'now'), (1, 2, '1번 따라옴', 'main'), (2, 3, 'ISR 셋', 'good'), (3, 4, '2번 꺼짐', 'now')),
        state('그때의 ISR', (0, 2, '2, 3', 'shared'), (2, 3, '1, 2, 3', 'good'), (3, 4, '1, 3', 'shared')),
        state('서두른 때', (0, 1, '1번 꺼짐', 'now'), (1, 2, '1번 켜는 중', 'main'), (2, 4, '2번 꺼짐', 'bad')),
        state('그때의 ISR', (0, 2, '2, 3', 'shared'), (2, 4, '3뿐이라 거절', 'bad'))],
        4, f'답이 없던 가장 긴 시간: 기다린 때 {worst[0]}초(실패 0건), 서두른 때 {worst[1]}초(실패 {bad}건)', '한 대가 ISR에 돌아오기를 기다린 재시작과 서두른 재시작에서 ISR이 바뀌는 모습', left=128, times=['끄기', '켜기', '확인', '다음 대'])

@figure('kf-43-4_리더가_한쪽으로_몰려요')
def f():
    rows = re.findall(r'^(.*?)\s{2,}(\d)\s+(\d)\s+(\d)', log('java/LeadersBack'), re.M); assert len(rows) == 5
    c = lambda n: (n, 'good' if n == '3' else 'bad' if n in '06' else 'now')
    return matrix('다 켜졌는데 3번은 리더를 하나도 안 맡아요', '언제', ('1번', '2번', '3번'), [(r[0], [c(x) for x in r[1:]]) for r in rows],
        '리더가 몰린 브로커는 읽기와 쓰기를 두 배로 맡아요', '파티션 9개의 리더를 브로커마다 몇 개 맡는지, 재시작할 때마다 센 표', first=236, h=40)

@figure('kf-43-5_사본을_옮기는_동안')
def f():
    t = log('java/MoveReplica'); sec = re.findall(r'걸린 시간 ([\d.]+)초', t)
    return race('옮길 때는 새 사본을 다 만들고 옛 사본을 지워요', [
        state('1번', (0, 4, '사본(리더)', 'main')),
        state('2번', (0, 3, '사본', 'main'), (3, 4, '지움', 'rest')),
        state('3번', (0, 1, '없음', 'rest'), (1, 2, '베끼는 중', 'now'), (2, 4, '사본', 'good')),
        state('적힌 사본', (0, 1, '1, 2', 'shared'), (1, 3, '1, 3, 2', 'now'), (3, 4, '1, 3', 'shared'))],
        4, f'60MB를 옮기는 데 제한 없이 {sec[0]}초, 초당 5MB로 제한하면 {sec[1]}초', '2번의 사본을 3번으로 옮기는 동안 사본이 셋으로 늘었다가 둘로 줄어드는 순서', left=112, times=['옮기기 전', '베끼기', '다 따라옴', '옛것 지우기'])

@figure('kf-43-6_방을_알려_주면')
def f():
    off, on = log('java/Racks-off'), log('java/Racks-on'); a, b = (re.search(r'가운데 (\d+)개', x).group(1) for x in (off, on)); assert (a, b) == ('4', '0')
    f = Figure('방을 알려 줘야 사본을 다른 방에 둬요', 330, '브로커가 놓인 방을 모르면 사본 두 벌이 같은 방에 놓일 수 있고, 알려 주면 방마다 한 벌씩 놓이는 비교')
    for x, title, tone, near in ((24, '방을 모를 때', 'bad', True), (372, '방을 알 때', 'good', False)):
        f.panel(x, 62, 324, 194, title, tone); f.panel(x + 12, 92, 194, 108, '방 A', 'rest'); f.panel(x + 214, 92, 98, 108, '방 B', 'rest')
        for i, (bx, n) in enumerate(((x + 20, '1번'), (x + 112, '2번'), (x + 222, '3번'))):
            has = i in ((0, 1) if near else (0, 2)); f.box(bx, 124, 84, 60, n, sub='사본' if has else '', tone=('bad' if near else 'good') if has else 'rest', size=15)
        f.text(x + 162, 226, f'방 A가 꺼지면 12개 중 {a if near else b}개가 멈춰요', 14, tone, True, 'middle', room=310)
    f.note('대신 3번은 모든 파티션의 사본을 가져요. 방마다 같은 대수가 좋아요'); return f

@figure('kf-43-7_되돌릴_수_있는_선')
def f():
    f = Figure('확정하기 전까지만 되돌릴 수 있어요', 330, '실행 파일을 한 대씩 바꾸는 동안은 옛 버전으로 되돌릴 수 있고, 기능 수준을 확정한 뒤에는 되돌릴 수 없는 순서')
    for i, (n, s, t) in enumerate((('준비', '호환표, 백업', 'plain'), ('실행 파일', '한 대씩 4.2.2로', 'main'), ('지켜보기', '며칠, 되돌릴 수 있음', 'good'), ('확정', '기능 수준 올리기', 'bad'))):
        f.box(24 + i * 172, 78, 148, 62, n, sub=s, tone=t, size=15)
        if i < 3: f.arrow(172 + i * 172, 109, 196 + i * 172, 109, tone='rest')
    f.line(529, 64, 529, 262, 'bad', width=2.5)
    f.text(24, 176, '3.8.1로 되돌리기', 14, 'plain', True); bar(f, 160, 520, 160, '켜져요', 'good', h=30); bar(f, 538, 696, 160, '안 켜져요', 'bad', h=30)
    f.text(24, 222, '새 기능', 14, 'plain', True); bar(f, 160, 520, 206, '아직 못 써요', 'rest', h=30); bar(f, 538, 696, 206, '써요', 'good', h=30)
    f.text(521, 256, '여기까지 되돌릴 수 있어요', 14, 'bad', True, 'end')
    f.note('실행 파일과 기능 수준은 따로예요. 하루에 몰아서 하지 않아요'); return f

@figure('kf-43-8_새_디스크로_돌아온_브로커')
def f():
    t = log('java/NewDisk'); sec = re.search(r'켜고 (\d+)초', t).group(1); assert '사본 한 벌   리더 3번, 3번 디스크에 0건, 읽으면 0건' in t
    return steps('사본이 있으면 채워지고, 없으면 조용히 비어요', ('토픽', '3번을 새 디스크로 켠 뒤', '읽으면'), [
        ('사본 세 벌', f'1번, 2번에서 {sec}초 만에 다시 베꼈어요', '50건 그대로', 'good'),
        ('사본 한 벌', '리더 3번, 오류 없음\n디스크에는 0건', '5건이 0건', 'bad')],
        '브로커가 켜졌다는 것은 데이터가 돌아왔다는 뜻이 아니에요', '사본이 세 벌인 토픽은 새 디스크에 다시 채워지고 한 벌인 토픽은 빈 채로 돌아오는 비교', widths=(130, 360, 122))

@figure('kf-43-9_하던_묶음을_끝낼_시간')
def f():
    t = log('spring/StopInBatch'); rows = re.findall(r'^(\S.*?)\s{2,}([\d.]+)초\s+(\d+)건\s+\d+번\s+(\S+)\s+(\d+)건$', t, re.M); first = re.findall(r'첫 건까지 (\S+)', t); assert len(rows) == 3 and first[1].startswith('(')
    return matrix('끝낼 시간이 모자라면 다시 부르고 오래 쉬어요', '종료 신호를 받으면', ('끝낸 것', '저장한 위치', '두 번 부른 것', '다시 첫 건까지'), [
        ('5초까지만 기다림', [N(f'{rows[0][2]}건'), X(rows[0][3]), X(f'{rows[0][4]}건'), X(first[0].rstrip(','))]),
        ('다 끝날 때까지', [N(f'{rows[1][2]}건'), G(rows[1][3]), G(f'{rows[1][4]}건'), N('남은 것 없음')]),
        ('하던 한 건만', [N(f'{rows[2][2]}건'), G(rows[2][3]), G(f'{rows[2][4]}건'), G(first[2].rstrip(','))])],
        '20건을 처리하는 가운데 종료 신호(SIGTERM)를 보냈어요', '종료 신호를 받은 소비자가 기다려 주는 시간과 설정에 따라 끝낸 건수, 저장한 위치, 두 번 부른 건수, 다시 켠 뒤 첫 건까지 걸린 시간', first=170, h=46)
