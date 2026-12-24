"""10부(36~39장)의 그림. 값은 _실습/기록/load/와 ci/의 36-*, 37-*, 38-*, 39-*에서 읽어요."""
import re

from te_fig import ROOT, Figure, bar, figure, matrix

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
def find(name, pattern): return [int(g.replace(',', '')) for g in re.search(pattern, log(name), re.S).groups()]
def part(name, title): return re.search(r'\[' + re.escape(title) + r'\]\n(.*?)(?=\n\[|\Z)', log(name), re.S).group(1)

G, X, N, W = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now')

# ---- 36장 ----
CLOSED = find('load/36-open', r'답을 받고.*?p95 ([\d,]+)ms, p99 ([\d,]+)ms'); OPEN = find('load/36-open', r'정한 시각.*?p95 ([\d,]+)ms, p99 ([\d,]+)ms')
LATE = find('load/36-open', r'답을 받고.*?기다린 요청 (\d+)개.*?기다린 요청 (\d+)개')

@figure('te-36-1_기다리는_손님을_세나')
def f():
    f = Figure('답을 받고 보내면 멈춘 동안 온 손님을 안 세요', 322, '서버가 1.5초 멈춘 사이 답을 기다렸다 보내는 방법은 느린 요청이 하나뿐이고 정한 시각마다 보내는 방법은 멈춘 동안 온 요청이 모두 느린 시간표')
    x0, x1 = 300, 520
    f.box(x0, 60, x1 - x0, 32, '서버가 1.5초 멈춤', tone='bad', size=14)
    f.text(24, 132, '답을 받고', 14, 'plain', True); f.text(24, 151, '다음을 보냄', 14, 'plain', True)
    for x in range(140, x0 - 8, 16): f.box(x, 124, 10, 22, '', tone='good')
    f.box(x0 - 6, 124, x1 - x0 + 6, 22, '느린 요청 하나', tone='bad', size=13)
    for x in range(x1 + 6, 562, 16): f.box(x, 124, 10, 22, '', tone='good')
    f.text(696, 141, f'p95 {CLOSED[0]:,}ms', 14, 'good', True, 'end')
    f.text(24, 206, '정한 시각마다', 14, 'plain', True); f.text(24, 225, '보냄', 14, 'plain', True)
    for x in range(140, x0 - 8, 16): f.box(x, 200, 10, 22, '', tone='good')
    for i, x in enumerate(range(x0, x1 - 8, 22)): f.box(x, 176 + i * 7, x1 - x, 5, '', tone='bad')
    for x in range(x1 + 6, 562, 16): f.box(x, 200, 10, 22, '', tone='good')
    f.text(696, 217, f'p95 {OPEN[0]:,}ms', 14, 'bad', True, 'end')
    f.note('같은 서버, 같은 멈춤이에요. 손님은 앞사람이 끝나기를 기다렸다 오지 않아요.')
    return f

@figure('te-36-2_평균이_숨긴_것')
def f():
    v = {n: re.search(re.escape(n) + r': 평균 (\d+)ms, p50 (\d+)ms, p95 (\d+)ms, p99 (\d+)ms', log('load/36-percent')).groups() for n in ('고른 서버', '가끔 멈추는 서버')}
    cell = lambda s: X(f'{int(s):,}ms') if int(s) > 1000 else N(f'{s}ms')
    return matrix('평균은 같아도 겪는 일은 달라요', '', ('평균', 'p50', 'p95', 'p99'), [(n, [cell(s) for s in v[n]]) for n in v], '', '평균이 100밀리초로 같은 두 서버의 p50, p95, p99', h=46, first=170)

@figure('te-36-3_몇_개를_쟀나')
def f():
    rows = [(int(n.replace(',', '')), int(a), int(b)) for n, a, b in re.findall(r'요청 ([\d,]+)개로 재면: 열에 아홉은 (\d+)ms에서 (\d+)ms', log('load/36-percent'))]
    true, = find('load/36-percent', r'진짜 p99는 (\d+)ms')
    f = Figure('적게 재면 p99는 잴 때마다 달라요', 294, '진짜 p99가 351밀리초인 서버를 요청 20, 100, 1000, 10000개로 되풀이해 쟀을 때 나온 p99의 범위')
    x = lambda ms: 150 + ms * 0.95
    for i, (n, a, b) in enumerate(rows):
        y = 70 + i * 44; t = 'bad' if n < 1000 else 'now' if n == 1000 else 'good'
        f.text(24, y + 21, f'{n:,}개', 14, 'plain', True); f.box(x(a), y, x(b) - x(a), 30, '', tone=t); f.text(x(b) + 10, y + 20, f'{a}~{b}ms', 13, t, True)
    f.line(x(true), 62, x(true), 244, 'plain', dashed=True); f.text(x(true), 262, f'진짜 {true}ms', 13, 'plain', True, 'middle')
    f.text(24, 286, '막대는 천 번 가운데 구백 번이 들어간 범위예요.', 13, 'rest')
    return f

@figure('te-36-4_꺾이는_자리')
def f():
    rows = [(int(r), int(p.replace(',', ''))) for r, p in re.findall(r'1초에 +(\d+)개 보냄: p50 +[\d,]+ms, p95 +([\d,]+)ms', log('load/36-knee'))]
    f = Figure('한계를 넘으면 줄이 계속 길어져요', 286, '1초에 200개가 한계인 서버에 50, 100, 150, 180, 220개를 보냈을 때 p95')
    for i, (r, p) in enumerate(rows):
        cx = 100 + i * 128; h = max(6, p * 0.26); t = 'bad' if r > 200 else 'now' if r >= 180 else 'good'
        f.box(cx - 34, 236 - h, 68, h, '', tone=t); f.text(cx, 228 - h, f'{p}ms', 14, t, True, 'middle'); f.text(cx, 256, f'1초에 {r}개', 14, 'plain', True, 'middle')
    f.line(548, 72, 548, 262, 'bad', dashed=True); f.text(540, 84, '한계 200개', 13, 'bad', True, 'end'); f.text(24, 278, '높이는 p95예요.', 13, 'rest')
    return f

@figure('te-36-5_부하의_네_모양')
def f():
    f = Figure('물어보는 것이 다르면 보내는 모양도 달라요', 250, '일정하게 보내는 부하, 계속 올리는 스트레스, 갑자기 뛰는 급증, 낮고 길게 이어지는 장시간 시험의 네 모양')
    shapes = (('부하', '목표를 지키나요?', 'M0 60 L18 22 H134 L150 60', 'good'), ('스트레스', '붐비면 어떤가요?', 'M0 60 H20 V46 H55 V32 H90 V18 H125 V4 H150', 'bad'), ('급증', '돌아오나요?', 'M0 52 H50 L58 4 H84 L92 52 H150', 'now'), ('장시간', '새는 것이 있나요?', 'M0 44 H150', 'main'))
    ink = dict(good='#2F9E44', bad='#E03131', now='#F59F00', main='#1971C2')
    for i, (n, q, d, t) in enumerate(shapes):
        x = 28 + i * 170
        f.shapes.append(f'<rect x="{x - 4}" y="70" width="158" height="84" rx="8" fill="#FFFFFF" stroke="#E9ECEF"/><path d="{d}" transform="translate({x} 82)" fill="none" stroke="{ink[t]}" stroke-width="3" stroke-linejoin="round"/>')
        f.text(x + 75, 182, n, 15, t, True, 'middle'); f.text(x + 75, 206, q, 13, 'plain', False, 'middle')
    f.text(24, 238, '가로는 시간, 세로는 1초에 보내는 수예요.', 13, 'rest')
    return f

# ---- 37장 ----
LOOSE = part('load/37-k6', '확인하지 않는 결함, 허술한 스크립트')
@figure('te-37-1_모두_초록인데_여럿')
def f():
    won = re.search(r'DB: 승인 (\d+)건', LOOSE).group(1); assert LOOSE.count('✓') == 3 and 'k6 종료 코드 0' in LOOSE
    f = Figure('부하 도구는 모두 초록인데 한 대를 여럿이 빌렸어요', 246, f'오류 비율, 지연, 검사가 모두 통과하고 종료 코드가 0인데 DB에는 자전거 한 대의 승인이 {won}건인 그림')
    for i, t in enumerate(('오류 비율 0%', 'p95 목표 안', 'check 100%')): f.box(24, 74 + i * 46, 200, 38, '✓ ' + t, tone='good', size=14)
    f.arrow(224, 139, 280, 139); f.box(280, 106, 130, 66, 'k6: 통과', sub='종료 코드 0', tone='good', size=15)
    f.box(452, 74, 244, 130, f'승인 {won}건', sub='자전거는 한 대', tone='bad', size=19); f.text(452, 66, 'DB에 물어보면', 13, 'rest')
    f.text(24, 232, '백 명이 한 대를 두고 요청했어요.', 13, 'rest')
    return f

@figure('te-37-2_거절도_약속이다')
def f():
    a, b = part('load/37-k6', '백 명이 한 대를 두고'), part('load/37-k6', '백 명이 한 대를 두고, 예상한 409를 알려 주지 않음')
    bad = lambda t: re.search(r'http_req_failed ([\d.]+)%', t).group(1)
    f = Figure('약속한 거절 99건은 실패가 아니에요', 242, '같은 백 개의 요청에서 승인 1건과 약속한 거절 99건을 k6가 알려 주기 전에는 실패 99퍼센트로, 알려 준 뒤에는 0퍼센트로 세는 비교')
    f.box(24, 74, 140, 50, '201 승인', sub='1건', tone='good', size=14); f.box(24, 136, 140, 50, '409 거절', sub='99건', tone='main', size=14)
    f.arrow(164, 130, 226, 105); f.arrow(164, 130, 226, 167)
    f.box(226, 78, 250, 50, '그대로 재면', sub='400 이상은 모두 실패', tone='plain', size=14); f.box(226, 140, 250, 50, '409도 예상했다고 알려 주면', sub='이 시나리오에서만', tone='plain', size=14)
    f.arrow(476, 103, 530, 103, tone='bad'); f.box(530, 78, 166, 50, f'실패 {float(bad(b)):.0f}%', tone='bad', size=16); f.arrow(476, 165, 530, 165, tone='good'); f.box(530, 140, 166, 50, f'실패 {float(bad(a)):.0f}%', tone='good', size=16)
    f.text(24, 226, '409라고 다 괜찮지는 않아요. 거절한 까닭의 이름도 확인해요.', 13, 'rest')
    return f

@figure('te-37-3_검사와_임계값')
def f():
    a, b = part('load/37-k6', '같은 요청을 못 알아보는 결함, check만 있음'), part('load/37-k6', '같은 요청을 못 알아보는 결함, 임계값도 있음')
    code = lambda t: re.search(r'k6 종료 코드 (\d+)', t).group(1)
    assert 'check 통과 0.0%' in a and 'check 통과 0.0%' in b
    f = Figure('check가 모두 틀려도 종료 코드는 0이에요', 214, '같은 결함에서 check가 모두 실패했을 때 임계값이 없으면 종료 코드 0으로 빌드가 통과하고 임계값이 있으면 99로 막는 비교')
    for i, (n, c, t, out) in enumerate((('check만 있음', code(a), 'bad', 'CI는 초록'), ('임계값도 있음', code(b), 'good', 'CI가 멈춤'))):
        y = 72 + i * 66
        f.box(24, y, 156, 52, n, tone='main', size=14); f.arrow(180, y + 26, 220, y + 26); f.box(220, y, 160, 52, 'check 통과 0%', tone='rest', size=14); f.arrow(380, y + 26, 420, y + 26, tone=t); f.box(420, y, 130, 52, f'종료 코드 {c}', tone=t, size=14); f.arrow(550, y + 26, 584, y + 26, tone=t); f.box(584, y, 112, 52, out, tone=t, size=14)
    return f

@figure('te-37-4_시작도_못한_요청')
def f():
    t = part('load/37-k6', '자전거마다 한 명씩, 1초에 2,000개, 보낼 사람은 둘')
    ran, drop, p95 = int(re.search(r'요청 (\d+)개', t)[1]), int(re.search(r'시작하지 못한 반복 (\d+)개', t)[1]), re.search(r'p95 (\d+)ms', t)[1]
    f = Figure('p95는 시작한 요청만 재요', 194, f'보내려던 약 2만 개 가운데 {ran}개만 시작했고 {drop}개는 시작하지 못했는데 p95는 {p95}밀리초로 좋아 보이는 막대')
    w = 672 * ran / (ran + drop)
    f.box(24, 78, w, 48, '', tone='good'); f.box(24 + w + 2, 78, 672 - w - 2, 48, f'시작하지 못함 {drop:,}개', tone='bad', size=15)
    f.text(24, 70, f'시작함 {ran:,}개', 14, 'good', True); f.text(24, 152, f'p95 {p95}ms, 임계값 통과', 14, 'good', True); f.text(24, 178, '보낼 사람이 모자라서 부하를 만들지 못했어요. 서버가 빠르다는 증거가 아니에요.', 13, 'rest')
    return f

@figure('te-37-5_합계는_같다')
def f():
    return matrix('합계 두 줄이 같아도 대여마다 보면 달라요', '', ('주기로 한 것', '실제로 준 것', '판정'), [('R1', [N('200점'), X('200점 두 번'), X('중복')]), ('R2', [N('200점'), X('없음'), X('누락')]), (('합계', '2건'), [N('400점'), N('400점'), W('같음 (놓침)')])],
                  '', '대여 R1에 보상을 두 번 주고 R2에 주지 않아 합계는 2건 400점으로 같지만 대여마다 보면 중복과 누락인 표', h=48, first=110)

@figure('te-37-6_스무_개를_세우면')
def f():
    f = Figure('p95는 19번째, 503은 20번째예요', 262, '응답 시간 스무 개를 작은 것부터 세워 19번째 240밀리초가 p95, 20번째 800밀리초가 p99이고 503이라는 그림')
    data = [80] * 15 + [120] * 3 + [240, 800]
    for i, ms in enumerate(data):
        x = 26 + i * 33.5; h = ms * 0.17; t = 'bad' if i == 19 else 'now' if i == 18 else 'main' if 15 <= i < 18 else 'good'
        f.box(x, 208 - h, 28, h, '', tone=t)
    f.text(26 + 7 * 33.5, 184, '201, 80ms 열다섯 개', 13, 'good', True, 'middle'); f.text(26 + 16 * 33.5 + 14, 178, '약속한 409', 13, 'main', True, 'middle')
    f.text(26 + 18 * 33.5 + 10, 156, 'p95 240ms', 13, 'now', True, 'end'); f.text(26 + 19 * 33.5 - 6, 86, 'p99 800ms, 503', 13, 'bad', True, 'end')
    f.text(24, 244, '지연 목표는 지켰지만 스무 명 가운데 한 명은 빌리지 못했어요.', 14, 'plain', True)
    return f

# ---- 38장 ----
@figure('te-38-1_빠져도_초록')
def f():
    rows = []
    for k, n, s in (('38-forget', '작업을 잇지 않음', '돈 적 없음'), ('38-tag', '태그를 잘못 적음', '0건 실행'), ('38-nodocker', '도커가 없음', '5건 건너뜀')):
        a, b = log(f'ci/{k}').split('[check, 필수 목록도 확인]'); assert 'BUILD SUCCESSFUL' in a and 'BUILD FAILED' in b
        rows.append(((n, s), [X('성공 (놓침)'), G('D05에서 멈춤')]))
    return matrix('DB 테스트가 하나도 안 돌았는데 성공이래요', '빠진 까닭', ('check만', '필수 목록도 확인'), rows, '', 'DB 테스트가 빠지는 세 가지 까닭에서 Gradle check는 성공하고 필수 목록을 확인하면 멈추는 표', h=54, first=200)

@figure('te-38-2_작업을_잇는다')
def f():
    f = Figure('check에 이어져 있어야 함께 돌아요', 246, 'check 작업에 단위 테스트, 통합 테스트, 필수 목록 확인이 이어진 그림')
    f.box(24, 112, 120, 54, './gradlew check', tone='main', size=13)
    for y, n, s, t in ((66, 'test', '단위 테스트, 저절로 이어짐', 'good'), (122, 'integrationTest', 'DB 테스트, 우리가 이음', 'now'), (182, 'checkRequired', '있어야 할 번호 확인', 'now')):
        f.arrow(144, 139, 214, y + 20, tone='good' if t == 'good' else 'now'); f.box(214, y - 4, 200, 46, n, sub=s, tone=t, size=14)
    f.box(484, 84, 212, 76, 'XML 보고서', sub='무엇이 돌았고 어떻게 됐나', tone='shared', size=14); f.arrow(414, 85, 484, 108); f.arrow(414, 143, 484, 132); f.line(590, 160, 590, 201, 'rest'); f.arrow(590, 201, 414, 201)
    return f

@figure('te-38-3_같은_코드_다른_환경')
def f():
    a, b = log('ci/38-env').split('[같은 컴퓨터, 다른 설정]')
    g = lambda t, p: re.search(p, t).group(1)
    rows = [(n, [N(g(a, p)), W(g(b, p))]) for n, p in (('시간대', r'시간대 (\S+)'), ('천이백 원', r'천이백 원은 (\S+)'), ('파일 이름의 글자', r'파일 이름의 글자 ([^,]+)'), ('코어', r'코어 (\d+)'), ('자바가 쓸 메모리', r'메모리 (\d+MB)'))]
    return matrix('코드는 같은데 답을 바꾸는 것들이에요', '', ('내 컴퓨터', '다른 설정'), rows, '', '같은 프로그램을 두 환경에서 돌렸을 때 시간대, 숫자 모양, 파일 이름 글자, 코어, 메모리가 다른 표', h=38, first=180)

@figure('te-38-4_건너뜀이_굳는다')
def f():
    s = log('ci/38-sticky'); assert 'D05: 건너뜀' in s.split('[다시 돌리라고 하면]')[0] and 'D05: 통과' in s.split('[다시 돌리라고 하면]')[1]
    f = Figure('도커를 켜도 건너뛴 결과가 다시 나와요', 208, '도커가 꺼져 건너뛴 결과를 Gradle이 기억해 도커를 켠 뒤에도 그대로 쓰고 다시 돌리라고 해야 통과하는 순서')
    for i, (h, n, s_, t) in enumerate((('도커 꺼짐', '5건 건너뜀', '작업은 성공', 'now'), ('도커 켬', '건너뜀 그대로', 'UP-TO-DATE', 'bad'), ('--rerun-tasks', '5건 통과', '정말 돌았음', 'good'))):
        x = 24 + i * 236
        f.text(x, 72, h, 14, 'plain', True); f.box(x, 84, 200, 58, n, sub=s_, tone=t, size=15)
        if i < 2: f.arrow(x + 200, 113, x + 236, 113)
    f.text(24, 184, 'Gradle은 소스와 설정을 보지, 도커가 켜졌는지는 보지 않아요.', 13, 'rest')
    return f

@figure('te-38-5_파이프가_가린다')
def f():
    v = dict(re.findall(r'(.+?): 종료 코드 (\d)', log('ci/38-pipe')))
    assert v == {'그대로': '1', '| tee': '0', 'pipefail과 | tee': '1', '|| true': '0'}
    return matrix('빌드는 실패했는데 CI가 받은 숫자는 0이에요', '실패한 빌드를', ('종료 코드', 'CI의 색'), [('그대로 부름', [N('1'), G('빨간색')]), ('| tee build.log', [N('0'), X('초록색')]), ('pipefail을 켜고 | tee', [N('1'), G('빨간색')]), ('|| true', [N('0'), X('초록색')])],
                  '', '실패한 빌드를 그대로, 파이프, pipefail과 파이프, or true로 불렀을 때의 종료 코드', h=38, first=230)

# ---- 39장 ----
@figure('te-39-1_다섯_증거_묶음')
def f():
    out = {m[0]: m[1] for m in re.findall(r'(E0\d): (보류|진행)', log('ci/39-gate'))}; assert out == dict(E01='보류', E02='보류', E03='보류', E04='보류', E05='진행')
    o, x = N('맞음'), X
    return matrix('하나라도 모르면 진행이 아니에요', '', ('HTTP', '지급 대사', '필수 테스트', '처음 실패', '판정'), [('E01', [x('503 한 건'), o, o, o, W('보류')]), ('E02', [o, x('R1 두 번'), o, o, W('보류')]), ('E03', [o, o, x('D05 없음'), o, W('보류')]), ('E04', [o, o, o, x('까닭 모름'), W('보류')]), ('E05', [o, o, o, o, G('진행')])],
                  '', '다섯 증거 묶음에서 어긋난 증거와 판정. E01부터 E04까지는 보류, E05만 진행', h=40, first=54)

@figure('te-39-2_빨간색의_종류')
def f():
    return matrix('빨간색마다 우리가 아는 것이 달라요', '본 것', ('아는 것', '먼저 할 일'), [(('확인이 틀림', '회귀 실패'), [X('제품이 약속과 달라요'), ('고치거나 되돌려요', 'main')]), (('연결할 수 없음', '환경 오류'), [W('아직 몰라요'), ('환경을 고쳐 다시', 'main')]), (('돈 기록이 없음', '미실행'), [W('아직 몰라요'), ('왜 빠졌는지 찾기', 'main')]), (('다시 하니 통과', '까닭 모름'), [W('한 번은 틀렸어요'), ('처음 실패를 조사', 'main')])],
                  '', '회귀 실패, 환경 오류, 미실행, 재실행 성공에서 아는 것과 먼저 할 일', h=52, first=176)

@figure('te-39-3_언제_무엇을')
def f():
    f = Figure('빨리 알 것은 앞에, 오래 걸릴 것은 뒤에', 246, '변경 요청, 병합, 밤, 배포 직후의 네 단계에서 돌릴 검사와 막는 것')
    for i, (n, w, a, b, t) in enumerate((('변경 요청', '몇 분', '계산·HTTP·계약', '필수 목록', 'main'), ('병합', '십여 분', '진짜 DB·동시성', '마이그레이션', 'main'), ('밤마다', '한두 시간', '변이·넓은 입력', '부하·장애', 'shared'), ('배포 직후', '몇 분', '핵심 길 점검', '되돌릴 준비', 'now'))):
        x = 24 + i * 172
        f.box(x, 74, 156, 48, n, sub=w, tone=t, size=15)
        for k, s in enumerate((a, b)): f.box(x, 132 + k * 38, 156, 32, s, tone='plain', size=13, bold=False)
        if i < 3: f.arrow(x + 156, 98, x + 172, 98)
    f.text(24, 232, '걸리는 시간은 예시예요. 위험한 곳을 고쳤으면 뒤의 검사를 앞으로 당겨요.', 13, 'rest')
    return f

@figure('te-39-4_손님을_보내기_전에')
def f():
    a, b, c = re.split(r'\[새 버전[^\]]*\]|\[손님이[^\]]*\]', log('load/39-smoke')); assert a.count('✓') == 4 and b.count('✕') == 2 and c.count('✓') == 4
    f = Figure('새 버전은 점검을 통과해야 손님을 받아요', 254, '손님은 옛 버전에 있고 옆에 켠 새 버전의 점검 넷 가운데 둘이 실패해 바꾸지 않고 끄는 그림')
    f.box(24, 116, 90, 54, '손님', tone='plain', size=15); f.arrow(114, 136, 200, 104, tone='good')
    f.box(200, 74, 200, 58, '옛 버전', sub='점검 넷 모두 통과', tone='good', size=15); f.box(200, 156, 200, 58, '새 버전', sub='점검 넷 가운데 둘 실패', tone='bad', size=15)
    f.line(114, 150, 200, 182, 'rest', dashed=True); f.text(150, 194, '아직 안 보냄', 13, 'rest', False, 'middle')
    f.arrow(400, 185, 456, 185, tone='bad'); f.box(456, 156, 240, 58, '바꾸지 않고 끔', sub='손님은 아무 일도 못 느낌', tone='now', size=15)
    f.text(24, 242, '점검에는 점검용 자전거를 써요. 손님의 자전거를 빌리지 않아요.', 13, 'rest')
    return f
