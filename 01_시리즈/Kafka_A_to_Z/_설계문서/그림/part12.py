"""12부(44~47장)의 그림. 값은 _실습/기록의 java/ZeroLag, CountOrAge, LagIsNotCount, SlowDown, HotPartition, GoneSilent, WhereSlow, HealthBoard,
RecordSize, ThreeSums, RushHour, OnePartition, MorePods, HonestLoad, FanOut, PaperVsDisk, CannotGetIn, Overhear-*, LeastPrivilege, SameTopic, CutOff-*, Quota,
NumbersDiffer, Failover, TwoLedgers, MistakesTravel, spring/WhatSpringCountsKt, StoppedQuietly, cli/47-lost-map에서 옮겼어요."""
import re

from kf_fig import G, N, TONES, X, Figure, bar, figure, flow, hbars, lane, log, mark, matrix, plog, race, state, steps, table

def curve(f, pts, x, y, tone, base=None, width=2.5, dashed=False):
    """꺾은선. pts는 (가로 값, 세로 값), x와 y는 값을 자리로 바꾸는 함수예요. base를 주면 그 높이까지 옅게 칠해요."""
    line, fill, _ = TONES[tone]; path = ' L'.join(f'{x(a):.1f} {y(b):.1f}' for a, b in pts)
    if base is not None: f.shapes.append(f'<path d="M{x(pts[0][0]):.1f} {base:g} L{path} L{x(pts[-1][0]):.1f} {base:g}Z" fill="{fill}"/>')
    dash = ' stroke-dasharray="6 5"' if dashed else ''
    f.shapes.append(f'<path d="M{path}" fill="none" stroke="{line}" stroke-width="{width}" stroke-linejoin="round"{dash}/>')

# ---- 44장 ----
@figure('kf-44-1_밀린_양이_보는_구간')
def f():
    t = log('java/ZeroLag'); assert '저장한 위치 98, 끝 98 → 밀린 양 0' in t and '반납 100건, 지급 93건' in t
    f = Figure('밀린 양은 다섯 칸 가운데 한 칸만 재요', 362, '반납 100건이 편지함, 토픽, 소비, 원장을 지나 93건만 지급된 길에서 밀린 양이 토픽과 소비 사이만 재는 그림')
    cells = (('원본', '반납 100건', 'main'), ('편지함', '보냄 98건', 'main'), ('토픽', '끝 98', 'shared'), ('보상 앱', '저장한 위치 98', 'shared'), ('지급 원장', '93건', 'bad'))
    for i, (a, b, tone) in enumerate(cells):
        x = 24 + i * 138; f.box(x, 118, 120, 60, a, sub=b, tone=tone, size=15)
        if i < 4: f.arrow(x + 120, 148, x + 138, 148, tone='main')
    f.line(360, 96, 498, 96, 'shared', width=2.5); f.line(360, 96, 360, 116, 'shared', width=2.5); f.line(498, 96, 498, 116, 'shared', width=2.5)
    f.text(429, 82, '밀린 양은 여기만: 98 - 98 = 0', 15, 'shared', True, 'middle')
    for x, n, a in ((162, '2건', '안 보낸 편지'), (396, '4건', '안 하고 넘어감'), (570, '1건', '격리 장부')):
        f.arrow(x + 60, 180, x + 60, 216, tone='bad'); f.box(x, 218, 120, 58, n, sub=a, tone='bad', size=16)
    f.text(24, 242, '빠진 7건이', 14, 'plain', True); f.text(24, 264, '있는 곳', 14, 'plain', True)
    f.note('100 - 93 = 7건, 1,400점. 원본과 원장을 맞춰 봐야 보여요'); return f

@figure('kf-44-8_무엇이_무엇을_알려_주나')
def f():
    y, n = G('보여요'), N('안 보여요')
    return matrix('한 가지 숫자로는 다섯 가지 고장을 다 못 봐요', '무엇을 보나', ('앱이 느림', '앱이 죽음', '편지함 멈춤', '격리됨', '삼킴, 건너뜀'), [
        ('밀린 양', [y, y, n, n, n]), ('가장 오래된 것의 나이', [y, y, n, n, n]), ('안 보낸 편지의 나이', [n, n, y, n, n]),
        ('격리된 건수', [n, n, n, y, n]), ('원본과 원장 맞추기', [y, y, y, y, y])],
        '맞추기는 다 보여 주지만 늦어요. 나머지가 먼저 알려 줘요', '밀린 양, 나이, 편지의 나이, 격리 건수, 대사가 다섯 가지 고장 가운데 무엇을 보여 주는지', first=186, h=40)

def groups():
    return [re.split(r'\s{2,}', l.strip()) for l in log('java/CountOrAge').splitlines()[1:4]]

@figure('kf-44-3_급한_순서가_뒤집혀요')
def f():
    rows = groups(); assert rows[0][1] == '9,000' and rows[2][3] == '25분'
    f = Figure('건수가 가장 적은 보상이 40분째 기다려요', 336, '통계, 보상, 지도 그룹의 밀린 건수, 가장 오래된 것의 나이, 보관 기간 24시간 가운데 남은 시간의 비교')
    x0, x1 = 170, 560; hours = {'통계': 0.5 / 60, '보상': 40 / 60, '지도': 23 + 35 / 60}
    f.text(170, 66, '보관 기간 24시간', 14, 'rest', True); f.text(580, 66, '지워지기까지', 14, 'rest', True)
    for i, (name, count, age, left) in enumerate(rows):
        y = 84 + i * 64; tone = {'통계': 'good', '보상': 'now', '지도': 'bad'}[name]; w = max(3, (x1 - x0) * hours[name] / 24)
        f.text(24, y + 18, name, 16, 'plain', True); f.text(24, y + 38, f'{count}건 밀림', 14, 'rest')
        f.shapes.append(f'<rect x="{x0}" y="{y}" width="{x1 - x0}" height="42" rx="6" fill="#F8F9FA" stroke="#CED4DA"/>')
        f.shapes.append(f'<rect x="{x0}" y="{y}" width="{w:g}" height="42" rx="{min(6, w / 2):g}" fill="{TONES[tone][1]}" stroke="{TONES[tone][0]}" stroke-width="1.5"/>')
        f.text(x0 + (w + 12 if name != '지도' else 14), y + 26, f'가장 오래된 것 {age}', 14, tone, True); f.text(580, y + 26, left, 15, tone, True)
    f.note('지도의 밀린 레코드는 25분 뒤부터 읽기 전에 지워져요'); return f

def slow():
    rows = [re.split(r'\s{2,}', l.strip()) for l in log('java/SlowDown').splitlines()[1:] if re.match(r'\d+ ', l)]
    n = lambda v: float(re.sub(r'[^\d.]', '', v)); return [(int(r[0]), n(r[1]), n(r[2]), n(r[3]), n(r[5]), n(r[6])) for r in rows]

@figure('kf-44-4_느려졌다가_풀리기까지')
def f():
    d = slow(); last = d[-1][0]; peak = max(r[3] for r in d); more = re.search(r'실제 (\d+)초', log('java/SlowDown')).group(1)
    f = Figure(f'DB는 15초만 느렸는데, 다 풀리는 데 {more}초가 더 걸렸어요', 430, '초마다 들어온 양과 끝낸 양, 쌓인 양이 DB가 느린 15초와 되돌린 뒤에 어떻게 변했는지')
    x = lambda s: 96 + (s - 3) / (last - 3) * 560; y1 = lambda v: 216 - v / 400 * 130; y2 = lambda v: 384 - v / 2000 * 110
    for top, bot in ((78, 216), (262, 384)): f.shapes.append(f'<rect x="{x(9):g}" y="{top}" width="{x(24) - x(9):g}" height="{bot - top}" fill="#FFF3BF" opacity=".7"/>')
    f.text((x(9) + x(24)) / 2, 72, 'DB가 느린 15초', 14, 'now', True, 'middle')
    for v in (0, 200, 400): f.line(90, y1(v), 662, y1(v), 'rest', width=1); f.text(84, y1(v) + 5, str(v), 13, 'rest', anchor='end')
    for v in (0, 1000, 2000): f.line(90, y2(v), 662, y2(v), 'rest', width=1); f.text(84, y2(v) + 5, f'{v:,}', 13, 'rest', anchor='end')
    curve(f, [(r[0], r[1]) for r in d], x, y1, 'main'); curve(f, [(r[0], r[2]) for r in d], x, y1, 'good'); curve(f, [(r[0], r[3]) for r in d], x, y2, 'bad', base=384)
    f.text(24, 64, '건/초', 13, 'rest'); f.text(24, 250, '밀린 건수', 14, 'bad', True)
    f.text(x(17), y1(200) - 10, '들어온 양', 14, 'main', True, 'middle'); f.text(x(17), y1(84) + 24, '끝낸 양', 14, 'good', True, 'middle'); f.text(x(31), y1(348) - 10, '끝낸 양', 14, 'good', True, 'middle')
    f.text(x(24) + 10, y2(peak) - 4, f'{peak:,.0f}건', 15, 'bad', True)
    for s in d[::2]: f.text(x(s[0]), 404, f'{s[0]}초', 13, 'rest', anchor='middle')
    return f

def hot():
    out = []
    for part in log('java/HotPartition').strip().split('\n\n')[:2]:
        out.append([(int(a), int(b), int(c.replace(',', '')), float(d), int(e)) for a, b, c, d, e in re.findall(r'^\s+(\d)번\s+(\d+)\s+([\d,]+)\s+([\d.]+)초\s+(\d+)%', part, re.M)])
    return out

@figure('kf-44-5_평균이_숨긴_한_파티션')
def f():
    even, one = hot(); assert len(even) == len(one) == 6; mean = sum(r[2] for r in one) / 6; most = max(r[2] for r in one); used = int(re.findall(r'평균 바쁜 시간 (\d+)%', log('java/HotPartition'))[1])
    f = Figure('들어온 양은 같은데 2번 파티션만 밀려요', 372, '초마다 300건이 여섯 파티션에 고르게 들어올 때와 한 파티션에 몰릴 때 파티션마다 밀린 양의 비교')
    for k, (title, data) in enumerate((('고르게 들어옴', even), ('큰 지역에 몰림', one))):
        x0 = 24 + k * 348; f.panel(x0, 62, 324, 240, title, 'plain')
        for i, r in enumerate(data):
            x = x0 + 16 + i * 50; h = max(3, 150 * r[2] / most); tone = 'bad' if r[2] > 100 else 'good'
            f.shapes.append(f'<rect x="{x}" y="{270 - h:g}" width="40" height="{h:g}" rx="4" fill="{TONES[tone][1]}" stroke="{TONES[tone][0]}" stroke-width="1.5"/>')
            f.text(x + 20, 290, f'{r[0]}번', 13, 'rest', anchor='middle')
            if r[2] > 100: f.text(x + 20, 262 - h, f'{r[2]:,}건', 14, 'bad', True, 'middle')
    f.text(186, 180, '여섯 모두 0건', 15, 'good', True, 'middle'); y = 270 - 150 * mean / most
    f.line(388, y, 684, y, 'now', dashed=True)
    f.text(676, y - 8, f'평균 {mean:.0f}건', 14, 'now', True, 'end')
    f.note(f'바쁜 시간도 평균은 {used}%인데 2번은 {max(r[4] for r in one)}%예요'); return f

@figure('kf-44-6_앱이_알린_값과_밖에서_본_값')
def f():
    t = log('java/GoneSilent').splitlines()[1:]; own = [re.search(r'\((\d+)초 전\)', l).group(1) for l in t]; out = [re.findall(r'밀린 양 ([\d,]+)', l)[1] for l in t]; assert out == ['0', '200', '300']
    return race('앱이 멈추면 앱이 알리던 숫자도 멈춰요', [
        lane('보상 앱', (0, '일하는 중', '', 'good'), (1, '얼어붙음', '', None), (2, '죽음', '', 'bad')),
        state('앱이 알린 값', (0, 1, '0', 'good'), (1, 2, f'0  ({own[1]}초 전 값)', 'bad'), (2, 3, f'0  ({own[2]}초 전 값)', 'bad'), sub=''),
        state('밖에서 물은 값', (0, 1, '0', 'good'), (1, 2, '200', 'good'), (2, 3, '300', 'good'))],
        3, '밖에서는 브로커에 "저장한 위치"와 "끝"을 물어요', '앱이 스스로 알리는 밀린 양은 앱이 얼거나 죽으면 0에 멈추고, 밖에서 물은 값은 200과 300으로 늘어나는 비교', left=136, times=['평소', '200건 더 들어옴', '100건 더 들어옴'])

@figure('kf-44-9_빠진_곳을_찾는_순서')
def f():
    return steps('앞에서 뒤로, 한 칸씩 물어요', ('물어볼 것', '어디에 있나', '이러면'), [
        ('1. 원본에 있나', '원본 DB의 반납', '없으면\n반납이 안 됨', 'rest'), ('2. 보냈나', '편지함의 보낸 시각', '비었으면\n릴레이를 봐요', 'bad'),
        ('3. 읽을 차례인가', '저장한 위치와 레코드의 번호', '아직 앞이면\n소비자를 봐요', 'bad'), ('4. 격리됐나', '격리 장부', '있으면\n까닭을 읽어요', 'bad'),
        ('5. 받았나', '수신 기록', '없으면 삼킴이나\n건너뜀이에요', 'now'), ('6. 지급했나', '지급 원장', '있으면\n조회 화면을 봐요', 'good')],
        '', '빠진 지급 한 건을 원본, 편지함, 저장한 위치, 격리 장부, 수신 기록, 원장의 순서로 찾는 여섯 질문', widths=(170, 270, 160))

@figure('kf-44-7_느려진_칸이_원인을_가리켜요')
def f():
    t = log('java/WhereSlow'); rows = [(re.split(r'\s{2,}', l.strip())) for l in t.splitlines() if re.match(r'\S.*\s{2,}[\d.]+', l)]
    v = {r[0]: [float(re.sub(r'[^\d.]', '', x)) for x in r[1:3]] for r in rows}; wait = v['팔로워가 받아 가기를 기다림']; every = v['모두']
    f = Figure('다섯 칸 가운데 "팔로워를 기다림"만 늘었어요', 330, '보내기 한 번의 시간을 브로커가 다섯 칸으로 나눠 보여 주고, 팔로워가 멈칫하면 셋째 칸만 늘어나는 그림')
    parts = ('스레드 기다림', '리더가 적음', '팔로워 기다림', '답 줄 차례', '답 보냄')
    for i, p in enumerate(parts):
        f.box(24 + i * 137, 72, 124, 44, p, tone='bad' if i == 2 else 'main', size=14)
        if i < 4: f.arrow(148 + i * 137, 94, 161 + i * 137, 94, tone='main')
    for k, (name, i, tone) in enumerate((('평소', 0, 'good'), ('팔로워 하나가 멈칫', 1, 'bad'))):
        y = 150 + k * 58; f.text(24, y + 25, name, 15, 'plain', True); w = max(4, 380 * wait[i] / max(wait))
        f.shapes.append(f'<rect x="190" y="{y}" width="{w:g}" height="38" rx="5" fill="{TONES[tone][1]}" stroke="{TONES[tone][0]}" stroke-width="1.5"/>')
        f.text(190 + w + 10, y + 25, f'{every[i]:g} ms', 15, tone, True)
    f.note('어느 칸이 늘었는지로 고칠 곳을 좁혀요'); return f

# ---- 45장 ----
@figure('kf-45-1_한_건에서_서버까지')
def f():
    t = log('java/ThreeSums'); assert '하루 43.2GB → 7일 302.4GB → 세 벌 907.2GB' in t
    f = Figure('한 건의 크기에 네 번 곱하면 디스크가 나와요', 336, '500바이트가 초마다 1000건, 하루, 7일, 세 벌로 곱해져 907.2GB가 되고 소비자 수는 처리량에서 따로 나오는 그림')
    chain = (('한 건', '500바이트'), ('× 1,000건/초', '0.5MB/초'), ('× 하루', '43.2GB'), ('× 7일 보관', '302.4GB'), ('× 세 벌', '907.2GB'))
    for i, (a, b) in enumerate(chain):
        f.box(24 + i * 137, 78, 124, 62, b, sub=a, tone='main' if i < 4 else 'now', size=16)
        if i < 4: f.arrow(148 + i * 137, 109, 161 + i * 137, 109, tone='main')
    f.text(24, 176, '소비자 수는 다른 줄에서 나와요', 15, 'plain', True)
    second = (('바쁜 때 유입', '1,000건/초'), ('÷ 한 명이 끝내는 양', '50건/초'), ('= 일하는 손', '적어도 20'), ('≤ 파티션 수', '20보다 넉넉히'))
    for i, (a, b) in enumerate(second):
        f.box(24 + i * 172, 190, 156, 62, b, sub=a, tone='shared' if i < 3 else 'now', size=16)
        if i < 3: f.arrow(180 + i * 172, 221, 196 + i * 172, 221, tone='shared')
    f.note('가정한 수로 한 계산이에요. 잰 값으로 바꿔 끼워요'); return f

@figure('kf-45-2_보내는_방법이_크기를_정해요')
def f():
    rows = re.findall(r'^(.+?)\s{2,}(\d+)바이트', log('java/RecordSize'), re.M); assert len(rows) == 7
    tones = ['bad', 'main', 'main', 'main', 'main', 'good', 'now']
    return hbars('같은 반납인데 497바이트이기도, 98바이트이기도 해요', [(n, int(v), t, f'{v}바이트') for (n, v), t in zip(rows, tones)],
        '한 건씩 또는 묶어서, 압축 방법마다 반납 한 건이 디스크에서 차지하는 바이트', '하나씩 보내면 zstd도 387바이트예요. 묶어야 닮은 글자를 줄여요')

def inflow(m):
    h = m // 60; return 360 if h in (8, 18) else 120 if 7 <= h < 22 else 20

@figure('kf-45-3_평균에_맞추면_아침이_밀려요')
def f():
    t = log('java/RushHour'); assert '240건/초      432,000건         30분               10:00' in t
    f = Figure('하루 평균은 103건, 아침 8시에는 360건이에요', 420, '하루의 초당 반납 건수와, 처리 능력이 110, 240, 360건일 때 밀린 건수가 어떻게 쌓이는지')
    x = lambda m: 90 + (m - 300) / (1440 - 300) * 590; y1 = lambda v: 190 - v / 400 * 112; y2 = lambda v: 384 - v / 2400000 * 150
    f.text(24, 68, '건/초', 13, 'rest')
    for v in (0, 200, 400): f.line(86, y1(v), 684, y1(v), 'rest', width=1); f.text(80, y1(v) + 5, str(v), 13, 'rest', anchor='end')
    curve(f, [(m, inflow(m)) for m in range(300, 1440)], x, y1, 'main', base=190)
    for cap, tone in ((110, 'bad'), (240, 'good')): f.line(86, y1(cap), 684, y1(cap), tone, dashed=True)
    f.text(x(660), y1(240) - 7, '240건까지 처리', 14, 'good', True, 'middle'); f.text(x(1385), y1(110) - 7, '110건까지', 14, 'bad', True, 'middle'); f.text(x(550), y1(360) + 4, '들어온 양', 14, 'main', True)
    f.text(24, 224, '밀린 건수(만)', 14, 'plain', True)
    for v in (0, 1000000, 2000000): f.line(86, y2(v), 684, y2(v), 'rest', width=1); f.text(80, y2(v) + 5, f'{v // 10000:,}', 13, 'rest', anchor='end')
    for cap, tone in ((110, 'bad'), (240, 'good')):
        b, pts = 0, []
        for m in range(1440):
            b = max(0, b + (inflow(m) - cap) * 60)
            if m >= 300: pts.append((m, b))
        curve(f, pts, x, y2, tone, base=384)
    f.text(x(800), y2(1100000) - 12, '110건: 그날 안에 안 풀려요', 14, 'bad', True, 'middle'); f.text(x(620), y2(180000), '240건: 10시에 풀려요', 14, 'good', True)
    for h in range(6, 25, 3): f.text(x(min(h * 60, 1439)), 404, f'{h}시', 13, 'rest', anchor='middle')
    return f

def stages():
    return re.findall(r'^(.+?)\s{2,}([\d,]+)건/초\s+(\S+)', log('java/OnePartition'), re.M)

@figure('kf-45-4_가장_느린_단계가_정해요')
def f():
    r = {a: (int(b.replace(',', '')), c) for a, b, c in stages()}
    f = Figure('가장 느린 단계가 파티션 수를 정해요', 300, '파티션 하나에서 보내기, 읽기, DB 지급, 바깥 호출이 초마다 견디는 건수와 초마다 1000건일 때 필요한 파티션 수')
    items = [('보내기', '보내기'), ('읽기만', '읽기만'), ('DB에 지급', 'DB에 지급, 한 건마다 커밋'), ('20ms 걸리는\n바깥 호출', '한 건마다 20ms 걸리는 바깥 호출')]
    import math
    for i, (label, key) in enumerate(items):
        v, need = r[key]; x = 24 + i * 172; tone = 'bad' if v < 100 else 'main'; h = 30 + 92 * (math.log10(v) - 1.5) / 4.5
        a, *b = label.split('\n'); f.text(x + 74, 76, a, 15, 'plain', True, 'middle')
        if b: f.text(x + 74, 94, b[0], 14, 'plain', True, 'middle')
        f.box(x, 166 - h / 2, 148, h, f'{v:,}건/초', tone=tone, size=15)
        if i < 3: f.arrow(x + 148, 166, x + 172, 166, tone='main')
        f.text(x + 74, 246, f'파티션 {re.sub(r"[^0-9]", "", need)}개', 15, tone, True, 'middle')
    f.text(24, 282, '초마다 1,000건일 때 필요한 수. 상자의 높이는 열 배마다 같은 만큼 커져요', 14, 'rest'); return f

@figure('kf-45-7_들어온_것의_몇_배')
def f():
    t = log('java/FanOut'); times = re.findall(r'([\d.]+)배', t); assert times == ['1.0', '2.0', '3.0', '2.0']
    f = Figure('1이 들어오면 네트워크에는 6이 흘러요', 330, '앱이 1을 보내면 리더가 팔로워 둘에게 2를 주고 읽는 그룹 셋에게 3을 주는 그림')
    f.box(24, 138, 128, 62, '반납 서비스', sub='1배', tone='main', size=15); f.box(262, 120, 180, 98, '리더', sub='받음 1, 내보냄 5', tone='now', size=17); f.arrow(152, 169, 262, 169, '1', tone='main')
    for i in range(2): f.box(182 + i * 180, 260, 160, 44, f'팔로워 {i + 1}', tone='shared', size=15); f.arrow(322 + i * 60, 218, 272 + i * 160, 260, tone='shared')
    f.text(352, 246, '2', 16, 'shared', True, 'middle')
    for i, n in enumerate(('보상', '통계', '알림')): f.box(556, 84 + i * 62, 140, 46, n, sub='1배', tone='good', size=15); f.arrow(442, 150 + i * 20, 556, 107 + i * 62, tone='good')
    f.text(498, 108, '3', 16, 'good', True, 'middle'); f.text(24, 88, '복제본 셋, 읽는 그룹 셋', 14, 'rest'); return f

@figure('kf-45-6_종이와_디스크')
def f():
    t = log('java/PaperVsDisk'); a, b = re.findall(r'^종이.*?(\d+)MB$', t, re.M); c, d, e = re.findall(r'^디스크.*?(\d+)MB$', t, re.M)
    return hbars('마지막 조각까지 세어야 종이와 디스크가 맞아요', [('종이: 한도만', int(a), 'bad', f'{a}MB'), ('종이: 한도 + 조각 하나', int(b), 'good', f'{b}MB'), ('디스크: 레코드 파일', int(c), 'main', f'{c}MB'),
        ('디스크: 차지한 양(du)', int(d), 'main', f'{d}MB'), ('디스크: 보이는 크기(ls)', int(e), 'rest', f'{e}MB')],
        '보관 한도로 계산한 디스크와 실제 폴더를 잰 값의 비교', '색인 파일은 자리를 미리 잡아 둬서 ls로는 커 보여요', left=210)

# ---- 46장 ----
@figure('kf-46-1_자물쇠_세_개')
def f():
    f = Figure('문에는 자물쇠가 세 개예요. 하는 일이 저마다 달라요', 350, '암호화는 엿듣기를, 로그인은 모르는 손님을, 권한은 남의 일을 막고, 셋을 지나도 토픽 안의 레코드는 모두 보이는 그림')
    items = (('1. 암호화', 'TLS', '길에서 엿듣기', '진짜 서버인가'), ('2. 로그인', 'SASL', '모르는 손님', '너는 누구인가'), ('3. 권한', 'ACL', '맡지 않은 일', '무엇을 해도 되나'))
    for i, (a, b, stop, ask) in enumerate(items):
        x = 24 + i * 160; f.box(x, 118, 136, 74, a, sub=b, tone='shared', size=16); f.arrow(x + 136, 155, x + 160, 155, tone='good')
        f.text(x + 68, 98, ask, 14, 'plain', True, 'middle', room=156); f.arrow(x + 68, 194, x + 68, 226, tone='bad'); f.text(x + 68, 248, stop, 14, 'bad', True, 'middle')
    f.box(504, 98, 192, 114, '반납 토픽', sub='서울 것과 부산 것이 함께', tone='main', size=16); f.text(600, 248, '토픽을 읽으면 다 보여요', 14, 'bad', True, 'middle')
    f.note('자물쇠는 토픽까지만 갈라요. 레코드의 키로는 못 갈라요'); return f

@figure('kf-46-2_못_들어가는_다섯_가지')
def f():
    t = log('java/CannotGetIn'); sec = dict(re.findall(r'^(\S.*?)\s{2,}([\d.]+)초', t, re.M)); s = lambda k: sec[k] + '초'
    return steps('암호화나 로그인을 빠뜨리면 까닭이 안 나와요', ('틀린 것', '클라이언트가 본 예외', '알기까지'), [
        ('암호화 안 함', 'TimeoutException\n까닭 없이 "기다리다 끝남"', s('암호화 없이(PLAINTEXT)'), 'bad'), ('로그인 안 함', 'TimeoutException\n까닭 없이 "기다리다 끝남"', s('암호화만 하고 로그인 안 함(SSL)'), 'bad'),
        ('다른 인증 기관', 'SslAuthenticationException\n증명서를 못 믿어요', s('다른 인증 기관을 믿음'), 'now'), ('다른 이름으로 접속', 'SslAuthenticationException\n증명서에 그 이름이 없어요', s('증명서에 없는 이름으로 접속'), 'now'),
        ('틀린 비밀번호', 'SaslAuthenticationException\n비밀번호가 틀려요', s('틀린 비밀번호'), 'now')],
        '', '암호화 안 함, 로그인 안 함, 다른 인증 기관, 다른 이름, 틀린 비밀번호에서 클라이언트가 보는 예외와 걸린 시간', widths=(170, 326, 104))

@figure('kf-46-3_길에서_들은_글자')
def f():
    a, b = log('java/Overhear-plain'), log('java/Overhear-tls'); assert a.count('안 보여요') == 0 and b.count('안 보여요') == 4
    f = Figure('암호화하지 않으면 가운데에서 다 읽혀요', 300, '앱과 브로커 사이에서 지나가는 글자를 베꼈을 때, 암호화하지 않은 문에서는 키와 전화번호와 점수가 보이고 암호화한 문에서는 안 보이는 비교')
    for k, (name, tone, words) in enumerate((('PLAINTEXT', 'bad', ('seoul:R1', '010-0000-1234', '"points":200')), ('SASL_SSL', 'good', ('키 안 보임', '전화번호 안 보임', '점수 안 보임')))):
        y = 72 + k * 112; f.box(24, y, 116, 84, '보상 앱', tone='main', size=15); f.box(580, y, 116, 84, '브로커', tone='main', size=15); f.arrow(140, y + 42, 200, y + 42, tone=tone); f.arrow(520, y + 42, 580, y + 42, tone=tone)
        f.box(200, y, 320, 84, '', tone=tone); f.text(214, y + 24, f'{name}: 가운데에서 들은 것', 14, tone, True)
        for i, w in enumerate(words): f.text(214 + (i % 2) * 150, y + 48 + (i // 2) * 22, w, 14, tone, code=False)
    return f

@figure('kf-46-4_일에_필요한_만큼만')
def f():
    t = log('java/LeastPrivilege'); assert '기대와 다른 것 0건' in t and len(re.findall(r'Exception$', t, re.M)) == 8
    return matrix('앱마다 자기 일만 할 수 있어요', '앱(계정)', ('반납 쓰기', '반납 읽기', '격리 쓰기', '격리 읽기', '토픽 관리'), [
        ('반납 서비스', [G('됨'), X('거절'), N('안 줌'), N('안 줌'), N('안 줌')]), ('보상 서비스', [X('거절'), G('됨'), G('됨'), X('거절'), N('안 줌')]), ('통계 서비스', [N('안 줌'), G('됨'), N('안 줌'), N('안 줌'), X('거절')])],
        '됨과 거절은 직접 해 본 것이에요. 적어 주지 않은 것은 모두 거절돼요', '반납, 보상, 통계 서비스가 토픽마다 할 수 있는 일과 거절되는 일', first=150, h=46)

@figure('kf-46-5_토픽_안은_나누지_못해요')
def f():
    t = log('java/SameTopic'); assert '부산 3건, 서울 3건      키, 시각, 건수    3건' in t
    return steps('부산 앱에게서 서울의 반납을 감추는 세 가지 길', ('담는 방법', '부산 앱이 받는 것', '읽은 서울 내용'), [
        ('토픽 하나에 함께', '부산 3건과 서울 3건\n권한은 토픽까지만 갈라요', '3건', 'bad'), ('함께 담고 값을 잠금', '부산 3건과 잠긴 서울 3건\n키와 시각, 건수는 보여요', '0건', 'now'),
        ('지역마다 다른 토픽', '부산 3건\n서울 토픽은 있는 줄도 몰라요', '0건', 'good')],
        '', '토픽 하나에 함께 담을 때, 지역마다 암호화할 때, 토픽을 나눌 때 부산 앱이 서울에 대해 알게 되는 것', widths=(170, 316, 126))

@figure('kf-46-6_비밀번호를_바꿔도_안_끊겨요')
def f():
    off, on = log('java/CutOff-off'), log('java/CutOff-on'); assert off.count('15초가 지나도') == 2; s = re.findall(r'([\d.]+)초 뒤', on); a = re.findall(r'([\d.]+)초 뒤', off)
    assert re.findall(r'(거절|들어감)$', off, re.M) == ['거절', '거절', '들어감'] == re.findall(r'(거절|들어감)$', on, re.M)
    return matrix('비밀번호를 바꿔도 이미 들어온 손님은 남아 있어요', '한 일', ('들어와 있던 손님', '5초마다 다시 물으면', '새로 들어오기'), [
        ('비밀번호를 바꿈', [X('15초 넘게 읽음'), G(f'{s[0]}초 뒤 끊김'), G('막힘')]), ('계정을 지움', [X('15초 넘게 읽음'), G(f'{s[1]}초 뒤 끊김'), G('막힘')]), ('권한(ACL)을 뺌', [G(f'{a[0]}초 뒤 끊김'), G(f'{s[2]}초 뒤 끊김'), ('들어오지만 못 읽음', 'now')])],
        '하나로는 모자라요. 권한을 빼고, 계정도 지워요', '비밀번호 변경, 계정 삭제, 권한 회수를 했을 때 이미 붙어 있던 소비자와 새로 접속하는 소비자가 어떻게 되는지', first=150, h=46)

@figure('kf-46-8_조용히_멈춘_리스너')
def f():
    r = [re.split(r'\s{2,}', l.strip()) for l in log('spring/StoppedQuietly').splitlines()[1:]]; assert [x[2] for x in r] == ['꺼짐 [AUTH]'] + ['켜짐, 파티션 0개'] * 4 and [('못' in x[3]) for x in r] == [True, False, True, True, False] and [x[0] for x in r] == ['토픽과 그룹', '그룹만', '토픽과 그룹', '토픽만', '토픽만']
    return steps('앱은 켜져 있는데 아무것도 안 읽어요', ('빠진 권한', '리스너가 하는 일', '권한을 준 뒤'), [
        ('둘 다\n(기본 설정)', '권한 오류를 보고 스스로 꺼져요', '앱을 다시 켜야\n돌아와요', 'bad'), ('그룹만\n(2초마다 다시)', '2초마다 다시 물어봐요', r[1][3], 'good'),
        ('토픽도\n(2초마다 다시)', '옛 안내장을 쥔 채 그룹에 들어가\n파티션 없이 조용히 놀아요', '30초가 지나도\n못 받음', 'bad'), ('토픽도\n(안내장도 5초마다)', '5초마다 안내장을 새로 받아\n토픽이 보이는지 봐요', r[4][3], 'good')],
        '', '그룹 권한만 없을 때와 토픽 권한까지 없을 때 Spring 리스너가 어떻게 되는지', widths=(150, 326, 140))

@figure('kf-46-9_비밀번호를_바꾸는_순서')
def f():
    return flow('계정 둘을 번갈아 쓰면 끊지 않고 바꿔요', [('새 계정 만들기', 'rewards-b', 'main'), ('같은 권한 주기', '토픽과 그룹', 'main'), ('앱을 차례로 바꾸기', '둘 다 되는 동안', 'now'), ('옛 계정 권한 빼기', 'rewards-a', 'bad')],
        '새 계정을 만들고 권한을 준 뒤 앱을 하나씩 옮기고 옛 계정의 권한을 빼는 순서', '옛 계정이 정말 조용한지 거절 기록과 접속을 본 다음 지워요', gap=26)

# ---- 47장 ----
@figure('kf-47-1_같은_사건_다른_번호')
def f():
    t = log('java/NumbersDiffer'); rows = re.findall(r'^(E\d+)\s+(\d+)\s+(\d+)', t, re.M); assert rows == [('E100', '108', '3'), ('E200', '218', '103'), ('E300', '328', '203')]
    f = Figure('같은 사건인데 두 클러스터에서 번호가 달라요', 350, 'main과 dr에서 E100, E200, E300의 오프셋이 서로 다르고 main의 저장한 위치 220이 dr에서는 끝 너머인 그림')
    for k, (site, col, tone, w) in enumerate((('main', 1, 'main', 560), ('dr', 2, 'shared', 430))):
        y = 76 + k * 124; f.text(24, y + 30, site, 17, 'plain', True); f.box(96, y, w, 48, '', tone='plain')
        for i, r in enumerate(rows): x = 118 + i * 148; f.box(x, y + 6, 104, 36, r[0], tone=tone, size=15); f.text(x + 52, y + 68, f'{r[col]}번', 15, tone, True, 'middle')
    f.line(394, 78, 394, 122, 'bad', width=3); f.line(394, 124, 394, 178, 'bad'); f.line(394, 178, 600, 178, 'bad'); f.arrow(600, 178, 600, 206, tone='bad'); f.text(404, 170, '저장한 위치 220을 그대로', 14, 'bad', True)
    f.box(546, 208, 110, 32, '220번 없음', tone='bad', size=14, dashed=True)
    f.note('번호를 그대로 옮기면 dr의 끝 너머예요. 안 읽은 100건을 건너뛰어요'); return f

@figure('kf-47-2_베끼는_일의_길')
def f():
    f = Figure('MirrorMaker 2는 세 가지를 옮겨요', 362, '본래 쓰던 main의 레코드, 토픽 설정, 그룹의 위치를 MirrorMaker 2가 dr로 옮기고 번호 짝을 따로 적어 두는 그림')
    f.panel(24, 64, 190, 220, 'main(본래 쓰던 곳)', 'main'); f.panel(506, 64, 190, 220, 'dr(대비하는 곳)', 'shared'); f.box(274, 132, 172, 92, 'MirrorMaker 2', sub='dr 가까이에서 돌려요', tone='now', size=16)
    for i, (a, b) in enumerate((('반납 레코드', '반납 레코드'), ('토픽 설정', '토픽 설정'), ('그룹 위치 220', '그룹 위치 85'))):
        y = 104 + i * 58; f.box(40, y, 158, 42, a, tone='main', size=14); f.box(522, y, 158, 42, b, tone='shared', size=14); f.arrow(198, y + 21, 274, 158 + i * 20, tone='main'); f.arrow(446, 158 + i * 20, 522, y + 21, tone='shared')
    f.text(360, 252, '번호의 짝: 218 ↔ 103', 14, 'now', True, 'middle'); f.text(360, 274, '가끔씩만 적어 둬요', 14, 'rest', False, 'middle')
    f.note('레코드를 먼저 보내고 나중에 베껴요. 그 사이의 것이 공백이에요'); return f

@figure('kf-47-3_어디부터_다시_읽을까')
def f():
    t = log('java/NumbersDiffer'); rows = re.findall(r'^(main의 번호|MirrorMaker 2가|마지막으로 끝낸).*?(\d+)(?: \(끝 너머\))?\s+(\d+)건\s+(\d+)건', t, re.M); assert len(rows) == 3 and rows[0][2] == '100' and rows[1][2] == rows[2][2] == '0'
    return matrix('조금 앞에서 시작해야 빠뜨리지 않아요', 'dr에서 시작하는 위치', ('번호', '빠뜨림', '다시 읽음'), [
        ('main의 번호 그대로', [X(f'{rows[0][1]} (끝 너머)'), X(f'{rows[0][2]}건'), N('0건')]), ('MM2가 바꿔 적은 위치', [G(rows[1][1]), G('0건'), (f'{rows[1][3]}건', 'now')]), ('끝낸 시각의 조금 앞', [G(rows[2][1]), G('0건'), (f'{rows[2][3]}건', 'now')])],
        '다시 읽은 것은 지급 원장이 걸러요. 건너뛴 것은 아무도 못 걸러요', '번호 그대로, MirrorMaker 2가 바꿔 적은 위치, 시각으로 찾은 위치에서 빠뜨린 건수와 다시 읽은 건수', first=190, h=46)

@figure('kf-47-4_두_가지_시간')
def f():
    t = log('java/Failover'); lost = re.search(r'([\d.]+)초치 \((\d+)건\)', t); rto = re.search(r'60초\s+(\d+)초', t).group(1)
    f = Figure('RPO는 뒤로, RTO는 앞으로 재는 시간이에요', 290, '사고 시각을 가운데 두고, 뒤로는 마지막으로 베낀 때까지의 공백, 앞으로는 다시 지급하기까지의 시간을 잰 그림')
    f.line(40, 150, 690, 150, 'plain', width=2)
    for x, a, tone in ((130, '마지막으로 베낀 때', 'shared'), (300, 'main이 멈춤', 'bad'), (610, 'dr에서 다시 지급', 'good')): f.line(x, 140, x, 160, tone, width=3); f.text(x, 126, a, 14, tone, True, 'middle')
    bar(f, 130, 300, 174, f'공백 {lost.group(1)}초', 'now', h=38); bar(f, 300, 610, 174, f'멈춘 시간 {rto}초', 'bad', h=38)
    f.text(215, 236, 'RPO: 잃을 수 있는 양', 14, 'plain', True, 'middle'); f.text(455, 236, 'RTO: 돌아오기까지', 14, 'plain', True, 'middle'); f.text(215, 260, f'성공했는데 dr에 없는 {lost.group(2)}건', 14, 'rest', False, 'middle'); f.text(455, 260, '알아채고, 정하고, 옮기고, 따라잡기', 14, 'rest', False, 'middle')
    return f

@figure('kf-47-5_옮겨_간_순서')
def f():
    t = log('java/Failover'); at = [a for a, _ in re.findall(r'^\s*([\d.]+)초\s+(\S.*)$', t, re.M)][:6]; gap = re.search(r'사건 (\d+)건을 다시', t).group(1)
    return race('끄고, 메우고, 켜는 순서를 지켜요', [
        lane('main', (0, '멈춤', '', 'bad')),
        lane('main의 앱', (0, '보내기 실패', '', 'now'), (1, '끔', '먼저', 'bad')),
        state('편지함', (0, 2, '성공이라고 들은 것은 "보냈음"', 'main'), (2, 5, f'{gap}건을 "안 보냄"으로', 'good')),
        lane('dr의 앱', (3, '켬', '첫 지급', 'good'), (4, '따라잡음', '', 'good')),
        state('지급 원장', (0, 5, '하나를 함께 써요. 두 번 받아도 한 번만 지급해요', 'shared'))],
        5, '', 'main이 멈춘 뒤 앱을 끄고, 공백을 편지함에서 되돌리고, dr에서 앱을 켜 따라잡기까지의 시간표', left=112, times=[f'{x}초' for x in at[:2]][:1] + [f'{at[2]}초', f'{at[3]}초', f'{at[4]}초', f'{at[5]}초'])

@figure('kf-47-6_원장이_둘이면')
def f():
    t = log('java/TwoLedgers'); assert '지급 10건, 2,000점' in t and '지급 20건, 4,000점' in t
    f = Figure('두 곳이 함께 일할 때 원장이 둘이면 두 번 줘요', 330, '반납 10건을 main과 dr이 모두 처리할 때 원장이 하나면 2000점, 둘이면 4000점이 나가는 비교')
    for k, (title, tone) in enumerate((('원장 하나', 'good'), ('원장이 곳마다', 'bad'))):
        x = 24 + k * 348; f.panel(x, 62, 324, 246, title, tone); f.box(x + 20, 104, 130, 46, 'main의 앱', tone='main', size=14); f.box(x + 174, 104, 130, 46, 'dr의 앱', tone='main', size=14)
        if k == 0: f.box(x + 92, 194, 140, 50, '지급 원장', sub='10건', tone='good', size=15); f.arrow(x + 85, 150, x + 140, 194, tone='good'); f.arrow(x + 239, 150, x + 184, 194, tone='rest', dashed=True); f.text(x + 232, 184, '이미 있음', 14, 'rest', True)
        else:
            for i in range(2): f.box(x + 20 + i * 154, 194, 130, 50, f'원장 {i + 1}', sub='10건', tone='bad', size=15); f.arrow(x + 85 + i * 154, 150, x + 85 + i * 154, 194, tone='bad')
        f.text(x + 162, 284, '2,000점' if k == 0 else '4,000점, 두 배', 17, tone, True, 'middle')
    return f

@figure('kf-47-7_잘못도_베껴져요')
def f():
    t = log('java/MistakesTravel'); assert 'E6,20000' in t and t.count('남아 있음: 6건') == 2
    return matrix('복제는 백업이 아니에요. 잘못도 따라와요', 'main에서 한 실수', ('dr에서는', '되돌릴 수 있나'), [
        ('금액을 틀리게 보냄', [X('틀린 채로 옴'), X('정정 사건이 필요')]), ('보관 기간을 줄임', [X('함께 줄어듦'), X('곧 지워져요')]), ('앞의 레코드를 지움', [G('남아 있음'), G('dr에서 다시')]), ('토픽을 지움', [G('남아 있음'), G('dr에서 다시')])],
        '지우기는 안 따라왔어요. 하지만 dr의 보관 기간이 지나면 거기서도 없어요', 'main에서 한 네 가지 실수가 dr에 어떻게 나타나는지', first=190, h=42)

@figure('kf-47-8_돌아가기_전에')
def f():
    t = log('java/Failover'); only = re.search(r'dr에만 있는 사건 ([\d,]+)건', t).group(1); a, b = re.search(r'그룹 위치 (\d+), dr의 그룹 위치 (\d+)', t).groups()
    f = Figure('main이 다시 켜져도 바로 돌아가면 안 돼요', 330, '다시 켜진 main에는 그동안의 사건이 없고 그룹 위치도 옛것이라, 반대로 베끼고 맞춰 본 뒤 돌아가야 한다는 그림')
    f.box(24, 74, 200, 78, 'main(다시 켜짐)', sub=f'그룹 위치 {a}', tone='bad', size=16); f.box(496, 74, 200, 78, 'dr(지금 일하는 곳)', sub=f'그룹 위치 {b}', tone='good', size=16)
    f.arrow(496, 113, 224, 113, tone='now'); f.text(360, 100, f'{only}건이 main에 없어요', 14, 'bad', True, 'middle')
    for i, (n, s) in enumerate((('1. 거꾸로 베끼기', 'dr에서 main으로'), ('2. 맞춰 보기', '빠진 사건 0건'), ('3. 앱 옮기기', '한가할 때, 같은 순서'), ('4. 다시 처음 방향', 'main에서 dr로'))):
        f.box(24 + i * 172, 196, 156, 62, n, sub=s, tone='main' if i < 3 else 'good', size=14)
        if i < 3: f.arrow(180 + i * 172, 227, 196 + i * 172, 227, tone='main')
    f.text(24, 298, '돌아가는 것도 한 번의 옮겨 가기예요. 급하지 않으니 준비하고 해요', 14, 'rest'); return f

@figure('kf-44-2_번호에는_표시도_있어요')
def f():
    t = log('java/LagIsNotCount'); assert re.search(r'한 건씩 6건\s+12\s+6', t)
    f = Figure('번호는 12칸인데 남은 일은 6건이에요', 214, '트랜잭션 하나에 한 건씩 여섯 번 보내면 레코드와 확정 표시가 번갈아 쌓여 밀린 양은 12, 남은 일은 6인 그림')
    plog(f, 24, 76, [(f'E{i // 2 + 1}', 'main') if i % 2 == 0 else ('표시', 'rest') for i in range(12)], cw=56, h=42, end=False)
    f.text(24, 172, '파란 칸은 할 일', 14, 'main', True); f.text(150, 172, '회색 칸은 "확정했어요"라는 표시. 앱에는 안 와요', 14, 'rest', True)
    f.text(24, 198, '밀린 양은 칸의 수를 세요', 14, 'plain'); return f

@figure('kf-45-5_서버를_두_배로')
def f():
    rows = [(n, v, c) for n, c, v in re.findall(r'^(\d대.*?)\s{2,}\d+명\s+\d+명\s+(\d+)개\s+([\d,]+)건/초', log('java/MorePods'), re.M)]; assert len(rows) == 4
    f = Figure('서버를 두 배로 늘려도 처리량은 거의 그대로예요', 330, '서버 1대, 3대, 6대, 3대에 일꾼을 더했을 때의 처리량과 DB 연결 수의 비교')
    f.text(200, 66, '초마다 끝낸 건수', 14, 'good', True); f.text(498, 66, 'DB 연결', 14, 'bad', True)
    a = max(int(r[1].replace(',', '')) for r in rows); b = max(int(r[2]) for r in rows)
    for i, (name, n, c) in enumerate(rows):
        y = 82 + i * 46; v = int(n.replace(',', '')); f.text(24, y + 22, '서버 ' + name, 14, 'plain', True, room=170)
        for x, val, most, tone, t in ((200, v, a, 'good', f'{v}'), (498, int(c), b, 'bad', c)):
            w = max(3, (220 if x == 200 else 140) * val / most); f.shapes.append(f'<rect x="{x}" y="{y}" width="{w:g}" height="32" rx="5" fill="{TONES[tone][1]}" stroke="{TONES[tone][0]}" stroke-width="1.5"/>'); f.text(x + w + 8, y + 22, t, 14, tone, True)
    f.note('파티션이 6개라 일하는 소비자도 6명까지예요'); return f

@figure('kf-45-8_기다리면_느린_것이_안_보여요')
def f():
    t = log('java/HonestLoad'); r = re.findall(r'보냄\s+([\d,]+)건\s+\S+\s+([\d,]+)ms\s+([\d,]+)ms\s+(\d+)건', t); assert len(r) == 2
    f = Figure('답을 기다리면 멈춘 2초가 한 건으로 줄어요', 318, '브로커가 2초 멈췄을 때, 답을 기다렸다 보내는 방법은 느린 것을 한 건만 세고 정해진 때마다 보내는 방법은 191건을 세는 비교')
    x = lambda s: 190 + s * 72; f.shapes.append(f'<rect x="{x(2)}" y="60" width="{x(4) - x(2)}" height="176" fill="#FFF3BF" opacity=".8"/>'); f.text(x(3), 78, '브로커가 멈춘 2초', 14, 'now', True, 'middle')
    for k, (name, sub) in enumerate((('답 받고 다음 것', f'느린 것 {r[0][3]}건, p99 {r[0][1]}ms'), ('정해진 때마다', f'느린 것 {r[1][3]}건, p99 {r[1][1]}ms'))):
        y = 120 + k * 76; f.text(24, y, name, 15, 'plain', True); f.line(x(0), y - 5, x(6), y - 5, 'plain', width=1.5)
        for i in range(0, 60, 2):
            s = i / 10; slow = 2 <= s < 4
            if k == 0 and slow and s > 2: continue
            f.shapes.append(f'<circle cx="{x(s):g}" cy="{y - 5}" r="5" fill="{TONES["bad" if slow else "good"][0]}"/>')
        f.text(190, y + 26, sub, 14, 'bad' if k else 'rest', True)
    f.note('손님은 앞 손님의 답을 기다렸다 오지 않아요'); return f

@figure('kf-46-7_몫을_정하면_남이_편해요')
def f():
    t = log('java/Quota'); r = re.findall(r'^(\S.*?)\s{2,}(\S+)\s+(?:요청마다 )?(\S+)\s+([\d.]+)ms / ([\d.]+)ms$', t, re.M); assert len(r) == 3
    f = Figure('통계의 몫을 정하니 반납이 다시 빨라졌어요', 300, '통계 앱이 쉴 때, 몫 없이 몰아 보낼 때, 초마다 2MB로 몫을 정했을 때 반납 보내기의 p99와 통계가 보낸 양')
    f.text(196, 66, '반납 보내기의 p99', 14, 'main', True); f.text(490, 66, '통계가 보낸 양', 14, 'shared', True); top = max(float(x[4]) for x in r); mb = [float(re.sub(r'[^0-9.]', '', x[1]) or 0) for x in r]
    for i, (name, x, m, tone) in enumerate(zip(('통계가 쉼', '몫 없이 몰아 보냄', '초마다 2MB까지'), r, mb, ('good', 'bad', 'good'))):
        y = 82 + i * 50; f.text(24, y + 23, name, 14, 'plain', True)
        for x0, v, most, room, c, label in ((196, float(x[4]), top, 200, tone, x[4] + 'ms'), (490, m, max(mb), 120, 'shared', x[1] if m else '없음')):
            w = max(3, room * v / most); f.shapes.append(f'<rect x="{x0}" y="{y}" width="{w:g}" height="34" rx="5" fill="{TONES[c][1]}" stroke="{TONES[c][0]}" stroke-width="1.5"/>'); f.text(x0 + w + 8, y + 23, label, 14, c, True)
    f.note('몫을 넘기면 오류가 아니라 답이 늦어져요. 그래서 그 앱만 느려져요'); return f
