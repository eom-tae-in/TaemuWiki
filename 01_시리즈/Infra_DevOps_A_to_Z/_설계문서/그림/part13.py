"""13부(48~51장)의 그림. 값은 _실습/기록의 48-join, 49-math, 50-rules, 51-walk와 models/budget에서 옮겼어요."""
import re
from if_fig import *
cut = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]
num = lambda s: float(re.search(r'[\d.]+', s.replace(',', '')).group(0))

@figure('if-p13_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 이용자의 아픔을 알아채고 좁히는 일이에요', 214, '남기고 셈하고 울리고 좁히는 네 걸음')
    for i, (t, s) in enumerate((('남기기', '48장'), ('셈하기', '49장'), ('울리기', '50장'), ('좁히기', '51장'))):
        x = 24 + i * 176; f.box(x, 66, 144, 58, t, sub=s, tone='main', size=15)
        if i < 3: f.arrow(x + 144, 95, x + 176, 95, tone='main')
    f.box(24, 138, 672, 40, '앱, 클러스터, DB는 1~12부에서 만든 그대로예요', tone='rest', size=14); return f

@figure('if-48-1_세_기록은_묻는_것이_달라요')
def f():
    return steps('셋은 서로 다른 물음에 답해요', ('기록', '이런 모양이에요', '답하는 물음'), [
        ('지표', 'map{release=r2, outcome=off} 412', '아픈가?', 'main'), ('추적', 'GET /api/bikes 503 · 0~4ms', '어디서?', 'now'), ('로그', 'release=r2 MAP_ENABLED=false', '왜?', 'good')],
        '배포 버전과 요청 번호가 셋을 이어요.', '지표는 아픈가, 추적은 어디서, 로그는 왜를 답하는 표', widths=(120, 370, 130))

@figure('if-48-2_요청_하나의_길')
def f():
    L = log('scripts/48-join').splitlines(); i = next(n for n, l in enumerate(L) if l.startswith('시작')); S = []
    for l in L[i + 1:]:
        if not l.strip(): break
        S.append(re.split(r'\s{2,}', l.strip()))
    S = S[:6]; end = max(num(s[0]) + num(s[1]) for s in S); f = Figure('요청 하나를 구간마다 쪼개 본 것이에요', 126 + 36 * len(S), '대여 요청 하나가 DB에 여러 번 물은 때와 걸린 시간을 막대로 그린 그림')
    x0, x1 = 230, 640; px = lambda ms: x0 + ms / end * (x1 - x0)
    for n, s in enumerate(S):
        y = 66 + n * 36; a, d = num(s[0]), num(s[1]); name = s[3].replace(' moduta', '').strip()
        f.text(24, y + 20, name if len(name) < 26 else name[:25] + '…', 14, 'plain' if n else 'main', not n, room=x0 - 34)
        f.box(px(a), y, max(px(a + d) - px(a), 5), 28, '', tone='main' if n == 0 else 'now'); f.text(px(a + d) + 8, y + 20, f'{d:g}ms', 13, 'rest')
    f.note('맨 위 막대가 요청 전체, 아래가 그 안에서 DB에 물은 때예요.', 66 + 36 * len(S) + 8); return f

@figure('if-48-3_대여_번호가_이어_줘요')
def f():
    f = Figure('추적은 끊겨도 대여 번호는 이어져요', 296, '앱의 요청과 일꾼의 두 작업은 추적 번호가 다르지만 같은 대여 번호로 이어지는 그림')
    for i, (t, s, tone) in enumerate((('앱: 대여를 받음', '추적 하나', 'main'), ('일꾼: 장치가 엶', '다른 추적', 'now'), ('일꾼: 포인트 지급', '또 다른 추적', 'now'))):
        x = 24 + i * 236; f.box(x, 70, 200, 58, t, s, tone, size=15); f.line(x + 100, 128, x + 100, 176, 'good', width=2)
        if i < 2: f.arrow(x + 200, 99, x + 236, 99, tone='rest', dashed=True)
    f.box(24, 176, 672, 44, '대여 번호 R-… 하나로 모두 찾아요', tone='good', size=15); f.note('추적은 며칠 뒤 지워져도 업무 번호는 DB에 남아요.', 238); return f

@figure('if-49-1_숫자가_오류율이_되기까지')
def f():
    return flow('빠르기를 재고, 더하고, 나눠요', [('누적 수', 'Pod마다', 'rest'), ('rate', '1초에 몇 번', 'main'), ('sum', 'Pod를 합쳐요', 'main'), ('나누기', '실패 ÷ 전체', 'good')],
        'Pod마다의 누적 수를 먼저 빠르기로 바꾸고 더한 뒤 실패를 전체로 나누는 차례', note='더하기와 rate의 차례가 바뀌면 다시 켜진 Pod 때문에 틀려요.')

@figure('if-49-2_up은_1인데_지도는_503')
def f():
    f = Figure('같은 앱에게 두 가지를 물었어요', 274, '이용자는 지도를 물어 503을 받고 Prometheus는 숫자를 물어 200을 받아 up이 1인 그림')
    f.box(24, 72, 160, 54, '이용자', tone='main', size=15); f.box(24, 156, 160, 54, 'Prometheus', tone='shared', size=15)
    f.box(470, 72, 226, 138, '지도가 꺼진 r2', '켜져 있고 숫자도 잘 내줘요', 'now', size=15)
    f.arrow(184, 99, 470, 99, '지도 주세요 → 503', tone='bad'); f.arrow(184, 183, 470, 183, '숫자 주세요 → 200, up=1', tone='good')
    f.note('up은 "숫자를 가져왔다"예요. "지도가 된다"가 아니에요.', 226); return f

@figure('if-49-3_다시_켜지면_0부터_세요')
def f():
    a = [(t, 10 * t * 60 / 1000) for t in range(8, 20)]; b = [(t, 10 * t * 60 / 1000) for t in range(8, 15)] + [(14.99, 8.99), (15, 0)] + [(t, 10 * (t - 15) * 60 / 1000) for t in range(16, 20)]
    val = lambda s, t: next((v for x, v in s if x == t), 0); tot = [(t, val(a, t) + val(b, t)) for t in range(8, 15)] + [(14.99, 17.99), (15, 9)] + [(t, val(a, t) + val(b, t)) for t in range(16, 20)]
    return plot('합치면 떨어진 것처럼 보여요', [('a + b', tot, 'bad'), ('Pod a', a, 'main'), ('Pod b', b, 'now')], '두 Pod의 누적 수와 합계가 15분에 Pod b가 다시 켜지며 뚝 떨어지는 꺾은선', ylabel='누적 요청 (천 번). 가로는 분', yticks=[0, 5, 10, 15], xticks=[8, 10, 12, 14, 15, 17, 19], note='합계만 보면 누가 다시 켜졌는지 알 수 없어요.')

@figure('if-49-4_칸에_담아_세요')
def f():
    f = Figure('걸린 시간 대신 칸마다 몇 번인지 세요', 278, '0.1초 이하 90번, 0.5초 이하 9번, 1초 이하 0번, 1초 넘음 1번으로 나뉜 네 칸')
    for i, (t, n, h, tone) in enumerate((('0~0.1초', '90번', 96, 'main'), ('0.1~0.5초', '9번', 30, 'main'), ('0.5~1초', '0번', 4, 'rest'), ('1초 넘음', '1번', 10, 'bad'))):
        x = 40 + i * 166; f.box(x, 178 - h, 130, h, '', tone=tone); f.text(x + 65, 170 - h, n, 15, tone, True, 'middle'); f.text(x + 65, 200, t, 14, 'rest', False, 'middle')
    f.note('마지막 칸이 3초인지 30초인지는 몰라요. 경계를 목표에 맞춰 둬요.', 226); return f

@figure('if-50-1_깨울_일과_낮에_볼_일')
def f():
    f = Figure('셋에 모두 "네"일 때만 깨워요', 262, '이용자가 지금 아프고 할 일이 있고 기다리면 늦으면 깨우고 아니면 낮에 보는 그림')
    for i, t in enumerate(('이용자가 지금 아픈가', '사람이 할 일이 있나', '아침이면 늦나')):
        x = 24 + i * 180; f.box(x, 78, 156, 54, t, tone='main', size=14)
        f.arrow(x + 156, 105, x + 180, 105, tone='good')
        f.arrow(x + 78, 132, x + 78, 178, '아니요', tone='rest')
    f.box(564, 78, 132, 54, '깨워요', '전화', 'bad', size=15); f.box(24, 178, 516, 40, '낮에 볼 일로 적거나, 화면에만 둬요', tone='rest', size=14); return f

@figure('if-50-2_예산_100번을_다_썼어요')
def f():
    f = Figure('예산 100번인데 105번 틀렸어요', 232, '느리기만 한 65번과 실패이면서 느린 15번과 실패만 한 25번을 이어 100번을 5번 넘긴 막대')
    px = lambda n: 40 + n * 5.6
    for a, b, t, tone in ((0, 65, '느리기만 65', 'now'), (65, 80, '둘 다 15', 'shared'), (80, 105, '실패만 25', 'bad')): f.box(px(a), 92, px(b) - px(a), 48, t, tone=tone, size=14)
    f.line(px(100), 74, px(100), 158, 'bad', width=3); f.text(px(100), 70, '예산 100', 14, 'bad', True, 'middle')
    f.note('실패 40 + 느림 80에서 겹친 15를 한 번 뺐어요.', 178); return f

@figure('if-50-3_늦게_울리고_늦게_그쳐요')
def f():
    f = Figure('울린 때는 사고가 난 때가 아니에요', 274, '10분부터 20분까지의 사고는 15분부터 22분까지 울리고 10분부터 12분까지의 사고는 13분부터 16분까지 울리는 시간표')
    px = lambda m: 170 + (m - 8) * 33; R = {r[0]: r[1] for r in cut('scripts/50-rules', 11, 16)}
    a = [int(v) for v in re.findall(r'(\d+)분', R['10분부터 10분 동안만 실패 10%'])]; b = [int(v) for v in re.findall(r'(\d+)분', R['10분부터 2분 동안만 모두 실패'])]
    for m in (10, 12, 15, 20, 22): f.text(px(m), 66, f'{m}분', 13, 'rest', False, 'middle')
    for i, (n, s, e, r) in enumerate((('긴 사고', 10, 20, a), ('짧은 사고', 10, 12, b))):
        y = 78 + i * 78; f.text(24, y + 22, n, 15, 'plain', True); f.box(px(s), y, px(e) - px(s), 28, '이용자가 아픔' if e > 12 else '아픔', tone='bad', size=14); f.box(px(r[0]), y + 32, px(r[1]) - px(r[0]), 28, '경보가 울림', tone='now', size=14)
    f.note('짧은 사고는 다 끝난 뒤에 울렸어요.', 228); return f

@figure('if-51-1_위에서_아래로_좁혀요')
def f():
    return steps('위에서 답이 나오면 아래는 안 봐도 돼요', ('먼저', '묻는 것', '보는 곳'), [
        ('이용자', '무엇을, 얼마나 많은 사람이 못 하나', '성공률', 'bad'), ('바뀐 것', '언제부터이고 그때 무엇이 나갔나', '버전, 설정', 'now'), ('앱', '느린가, 거절하나, 기다리나', 'p95, 오류', 'main'), ('자원', '무엇이 꽉 찼나', 'DB, CPU', 'rest')],
        '버전이 원인 같으면 둘째 줄에서 바로 되돌려요.', '이용자, 바뀐 것, 앱, 자원의 차례로 좁히는 표', widths=(110, 370, 140))

@figure('if-51-2_사고의_시간표')
def f():
    L = cut('scripts/51-walk', 1, 20); at = lambda w: next(num(r[0]) for r in L if w in r[-1])
    fire, back, ok = at('MapFailing'), at('되돌림'), at('풀림'); last = at('마지막 503'); end = ok + 10; px = lambda s: 130 + s / end * 540
    f = Figure('이용자는 먼저 낫고 경보는 늦게 풀려요', 246, '사고가 나고 경보가 울리고 되돌린 뒤 이용자는 바로 낫지만 경보는 한참 뒤에 풀리는 시간표')
    f.text(24, 92, '이용자', 15, 'plain', True); f.box(px(0), 72, px(last) - px(0), 32, '503', tone='bad', size=14); f.box(px(last), 72, px(end) - px(last), 32, '지도가 보여요', tone='good', size=14)
    f.text(24, 140, '경보', 15, 'plain', True); f.box(px(0), 120, px(fire) - px(0), 32, '조용함', tone='rest', size=14); f.box(px(fire), 120, px(ok) - px(fire), 32, '울림', tone='now', size=14)
    f.line(px(last), 66, px(last), 158, 'good', width=2); f.text(px(last), 176, f'{back:g}초에 되돌림', 14, 'good', True, 'middle'); f.text(px(ok), 176, f'{ok:g}초', 14, 'now', True, 'middle'); f.text(px(0), 176, '0초', 14, 'rest', False, 'middle')
    f.note('1분 창에서 실패가 다 빠져야 경보가 그쳐요.', 194); return f

@figure('if-51-3_누가_무엇을_맡나')
def f():
    return system('꺼내고, 모으고, 적고, 묻는 일이 나뉘어 있어요', {
        'app': (24, 130, 110, '앱', '에이전트', 'main'), 'col': (190, 176, 130, 'Collector', '지우고 보내요', 'now'),
        'prom': (390, 66, 130, 'Prometheus', '지표', 'shared'), 'loki': (390, 146, 130, 'Loki', '로그', 'shared'), 'tempo': (390, 226, 130, 'Tempo', '추적', 'shared'),
        'graf': (580, 146, 116, 'Grafana', '묻기만', 'good')},
        [('prom', 'app', '가져가요', 'main'), ('app', 'col', '', 'main'), ('col', 'loki', '', 'now'), ('col', 'tempo', '', 'now'), ('graf', 'prom', '', 'good'), ('graf', 'loki', '', 'good'), ('graf', 'tempo', '', 'good')],
        '앱의 지표는 Prometheus가 가져가고 로그와 추적은 Collector를 거쳐 Loki와 Tempo에 쌓이며 Grafana가 셋에게 묻는 구성도', height=300)
