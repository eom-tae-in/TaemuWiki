"""5부(16~19장)의 그림. 값은 _실습/기록/cli/19-*와 probe/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, TONES, Figure, bar, figure, flow, hbars, keyspace, lane, matrix, pairs, race, ruler, state, steps, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest')

# ---- 16장 ----
@figure('rd-16-1_누가_원본을_다루나')
def f():
    f = Figure('다른 것은 누가 원본을 다루는가예요', 346, '캐시 어사이드와 리드 스루와 라이트 스루와 라이트 비하인드에서 앱과 캐시와 원본 사이의 읽기와 쓰기 길')
    for i, (n, s, way) in enumerate((('캐시 어사이드', '앱이 둘 다', 'aside'), ('리드·라이트 스루', '캐시가 대신', 'through'), ('라이트 비하인드', '캐시 먼저, 원본은 나중', 'behind'))):
        x = 24 + i * 230; f.text(x, 72, n, 15, 'main', True); f.text(x, 92, s, 13, 'rest')
        f.box(x, 108, 70, 40, '앱', tone='main', size=14)
        if way == 'aside':
            f.box(x + 132, 108, 80, 40, '캐시', tone='shared', size=14); f.box(x + 132, 204, 80, 40, '원본', tone='good', size=14)
            f.arrow(x + 70, 128, x + 132, 128, tone='main'); f.arrow(x + 40, 148, x + 132, 220, tone='main')
        else:
            t = 'rest' if way == 'behind' else 'main'
            f.box(x + 132, 108, 80, 40, '캐시', tone='shared', size=14); f.box(x + 132, 204, 80, 40, '원본', tone='good', size=14)
            f.arrow(x + 70, 128, x + 132, 128, tone='main'); f.arrow(x + 172, 148, x + 172, 204, tone=t, dashed=way == 'behind')
            f.text(x + 162, 181, '나중에' if way == 'behind' else '이어서', 13, 'rest', anchor='end')
    f.note('앱이 다루는 방법이 가장 흔해요. Redis 스스로 DB를 읽거나 쓰지는 않아요.', 270)
    return f

@figure('rd-16-2_둘째_쓰기가_실패하면')
def f():
    return matrix('둘째 쓰기가 실패하면', '', ('사용자에게', '원본', '캐시'), [
        (('DB, 캐시 지우기', '캐시 어사이드'), [('오류', 'now'), ('8:HELD', 'good'), ('7:AVAILABLE', 'bad')]),
        (('DB, 캐시', '라이트 스루'), [('오류', 'now'), ('8:HELD', 'good'), ('7:AVAILABLE', 'bad')]),
        (('캐시, DB 실패', '거꾸로'), [('오류', 'now'), ('7:AVAILABLE', 'good'), ('8:HELD', 'bad')]),
        (('캐시, DB는 나중', '라이트 비하인드'), [('성공', 'bad'), ('7:AVAILABLE', 'bad'), ('사라짐', 'bad')])],
        '성공이라 답하고 승인을 잃었어요.', '네 가지 쓰기 순서에서 둘째 쓰기가 실패했을 때 사용자의 답과 원본과 캐시', h=48, first=216)

@figure('rd-16-3_미리_새로_읽기')
def f():
    return race('끝나기 전에 뒤에서 새로 읽어 두면', [
        lane('요청', (0, '첫 읽기', '100ms 기다림', 'now', ''), (2, '읽기', '바로 7', 'main', 'r'), (4, '읽기', '바로 8', 'good', 'r')),
        state('캐시', (0, 1, '비어 있음', 'rest'), (1, 4, '7:AVAILABLE', 'shared'), (4, 5, '8', 'good')),
        lane('뒤의 일꾼', (3, '원본 읽기', '100ms', 'main', 'w^'))], 5,
        '1초가 지난 뒤의 첫 사람은 한 번 더 옛값을 봐요.', '리드 스루 캐시가 옛값을 먼저 주고 뒤에서 새로 읽어 바꾸는 시간표', left=100)

# ---- 17장 ----
@figure('rd-17-1_지운_뒤에_온_옛값')
def f():
    return race('지운 다음에 도착한 저장은 막지 못해요', [
        lane('조회', (0, '원본 읽기', '7', 'main', ''), (1, '잠깐 멈춤', '', None, '', 2), (3, 'SET', '7:AVAILABLE', 'bad', 'w')),
        state('캐시', (0, 3, '비어 있음', 'rest'), (3, 4, '7:AVAILABLE', 'bad')),
        lane('승인', (1, '원본 고침', '8:HELD', 'good', ''), (2, 'DEL', '0개', 'now', 'w^'))], 4,
        '원본은 8인데 캐시에는 30초 동안 7이 남아요.', '조회가 옛 버전을 읽고 멈춘 사이 승인과 삭제가 끝나고 늦은 저장이 옛값을 되살리는 시간표', left=90, now=3)

@figure('rd-17-2_먼저_지워도_남아요')
def f():
    return race('순서를 뒤집으면 틈이 더 넓어져요', [
        lane('승인', (0, 'DEL', '먼저 지움', 'now', 'w'), (3, '원본 고침', '8:HELD', 'good', '')),
        state('캐시', (0, 2, '비어 있음', 'rest'), (2, 4, '7:AVAILABLE', 'bad')),
        lane('조회', (1, '원본 읽기', '아직 7', 'main', ''), (2, 'SET', '7:AVAILABLE', 'bad', 'w^'))], 4,
        '지우고 고치기 전의 모든 조회가 옛값을 채워요.', '캐시를 먼저 지우면 원본을 고치기 전에 다른 조회가 옛값을 채워 넣는 시간표', left=90, now=2)

@figure('rd-17-3_옛값이_남은_자전거')
def f():
    r = [int(x) for x in re.findall(r'가운데 (\d+)대', log('probe/Storm'))]
    return hbars('300대를 뒤섞어 두드린 뒤 옛값이 남은 수', [('고치고 지우기', r[0], 'bad', f'{r[0]}대'), ('잠시 뒤 또 지우기', r[1], 'now', f'{r[1]}대'), ('버전 견주기', r[2], 'good', f'{r[2]}대')],
        '세 가지 무효화 방법을 섞은 부하로 시험한 뒤 옛값이 남은 캐시의 수', '한 번 더 지우기는 틈을 줄일 뿐 없애지 못해요.', left=170, right=80)

@figure('rd-17-4_버전을_기억하면')
def f():
    return race('8을 본 문지기는 늦은 7을 돌려보내요', [
        lane('조회', (0, '원본 읽기', '7', 'main', ''), (1, '잠깐 멈춤', '', None, '', 2), (3, 'fill 7', 'STALE', 'bad', 'x')),
        state('rev / snap', (0, 2, '7 / 없음', 'shared'), (2, 4, '8 / 없음', 'good')),
        lane('승인', (1, '원본 고침', '8:HELD', 'good', ''), (2, 'advance 8', 'ADVANCED', 'good', 'w^'))], 4,
        '다음 조회가 원본에서 8을 읽어 채워요.', '변경 뒤 버전을 8로 올려 두어 늦게 온 버전 7의 저장이 거절되는 시간표', left=108, now=3)

@figure('rd-17-5_문지기가_모르는_것')
def f():
    return steps('버전 기억이 틀리면 문지기도 틀려요', ('무슨 일이', '문지기의 답', '막는 방법'), [
        ('소식이 아직 안 옴', '원본은 9, 기억은 8. 늦은 8을 저장', '늦어도 다시 전달\n승인은 원본이', 'now'),
        ('버전 기억만 사라짐', 'NEED_REBUILD. 스냅샷도 믿지 않음', '원본에서\n다시 세움', 'good'),
        ('둘 다 옛날로 복구됨', '기억 7, 스냅샷 7. 서로 맞아서 통과', '복구 뒤 통째로\n비우고 시작', 'bad')],
        '', '변경 소식 지연과 버전 기억 유실과 옛 백업 복구에서 문지기가 하는 답', widths=(160, 312, 156))

@figure('rd-17-6_다시_세우는_동안')
def f():
    return race('심기 전에 온 소식은 갈 곳이 없어요', [
        lane('복구', (0, '원본 읽기', '7', 'main', ''), (2, 'seed 7', '', 'now', 'w'), (3, '다시 읽기', 'advance 8', 'good', 'w')),
        state('기억', (0, 2, '없음', 'rest'), (2, 3, '7', 'bad'), (3, 4, '8', 'good')),
        lane('승인', (1, '원본 8', 'NEED_REBUILD', 'bad', 'x^'))], 4,
        '심은 다음에 원본을 한 번 더 확인해야 빈틈이 메워져요.', '버전 기억을 복구하는 사이 온 변경 소식이 버려지고 다시 읽어 메우는 시간표', left=90, now=1)

# ---- 18장 ----
@figure('rd-18-1_백_명이_한꺼번에')
def f():
    r = [int(x) for x in re.findall(r'(\d+)번', log('probe/Stampede'))]
    return hbars('캐시가 사라진 순간 100명이 물으면', [('저마다 읽기', r[0], 'bad', f'원본 {r[0]}번'), ('서버 안에서 합치기', r[1], 'good', f'원본 {r[1]}번'), ('서버 2대, 저마다', r[2], 'good', f'원본 {r[2]}번'), ('Redis 표시까지', r[3], 'good', f'원본 {r[3]}번')],
        '같은 키를 100명이 동시에 찾을 때 방법마다 원본을 읽은 횟수', '서버 수만큼은 대개 괜찮아요. 더 줄일지는 원본의 무게로 정해요.', left=170, right=120)

@figure('rd-18-2_실패도_함께_받아요')
def f():
    t = log('probe/LeaderFails'); r = re.findall(r'(\d+)번\s+([\d,]+)ms', t)
    return matrix('원본이 0.2초 뒤 실패할 때 20명의 운명', '', ('원본 조회', '모두 끝나기까지'), [
        (('Caffeine get(키, 읽는 법)', '실패하면 다음 사람이 또 시도'), [(f'{r[0][0]}번', 'bad'), (f'{int(r[0][1].replace(",", "")) / 1000:.1f}초', 'bad')]),
        (('실패도 함께 받기', '같은 실패를 나눠 가짐'), [(f'{r[1][0]}번', 'good'), (f'{int(r[1][1]) / 1000:.1f}초', 'good')]),
        (('0.1초만 기다리기', '기다림의 한도'), [(f'{r[2][0]}번', 'good'), (f'{int(r[2][1]) / 1000:.1f}초', 'good')])],
        '합치기는 성공할 때보다 실패할 때 차이가 커요.', '요청을 합친 상태에서 원본이 실패했을 때 방법마다의 원본 조회 수와 걸린 시간', h=48, first=230)

@figure('rd-18-3_한꺼번에와_흩뜨려서')
def f():
    t = log('probe/SameMoment'); rows = [eval(x) for x in re.findall(r'^\s+(\[.*\])', t, re.M)]
    f = Figure('0.2초마다 원본에서 다시 읽은 대여소 수', 330, '유효기간이 모두 같을 때는 한순간에 몰리고 흩뜨리면 고르게 퍼지는 두 막대 그래프')
    for k, (name, tone, data) in enumerate((('모두 2초', 'bad', rows[0]), ('2~4초로 흩뜨림', 'good', rows[1]))):
        base = 160 + k * 130; f.text(24, base - 84, name, 14, tone, True); f.text(24, base - 62, f'최대 {max(data):,}곳', 13, 'rest'); f.line(170, base, 696, base, 'rest')
        for i, v in enumerate(data):
            h = max(0, v / 4300 * 94)
            if v: f.shapes.append(f'<rect x="{172 + i * 25}" y="{base - h:g}" width="21" height="{h:g}" rx="2" fill="{TONES[tone][0]}"/>')
        for i in (0, 5, 10, 15, 20): f.text(182 + i * 25, base + 18, f'{(i + 1) * .2:.0f}초' if i in (4, 9, 14, 19) else f'{(i + 1) * .2:.1f}초', 13, 'rest', anchor='middle')
    return f

@figure('rd-18-4_신선한_기간과_버리는_기간')
def f():
    f = Figure('신선한 기간과 버리는 기간을 따로 둬요', 238, '신선한 기간에는 그대로 주고 그 뒤에는 옛값을 주면서 뒤에서 새로 읽고 한도를 넘으면 기다리거나 거절하는 시간축')
    for x, w, t, s, tone in ((24, 230, '신선해요', '그대로 답함', 'good'), (254, 280, '조금 지났어요', '옛값으로 답하고 뒤에서 새로 읽음', 'now'), (534, 162, '한도를 넘었어요', '기다리거나 거절', 'bad')): f.box(x, 74, w, 58, t, sub=s, tone=tone, size=14)
    ruler(f, 24, 696, 154, 0, 1, [])
    f.text(24, 180, '저장', 13, 'rest'); f.text(254, 180, '신선한 시각의 끝', 13, 'rest', anchor='middle'); f.text(534, 180, 'Redis의 유효기간', 13, 'rest', anchor='middle')
    f.text(24, 214, '원본이 멈춰도 노란 기간만큼은 화면이 버텨요.', 14, 'plain', True)
    return f

# ---- 19장 ----
@figure('rd-19-1_세_단계와_비용')
def f():
    f = flow('가까울수록 빠르고, 가까울수록 남이 못 지워요', [('서버 안 (L1)', 'Caffeine, 그 서버만', 'main'), ('Redis (L2)', '모든 서버가 함께', 'shared'), ('원본 DB', '여기가 기준', 'good')],
        '서버 안 캐시와 Redis와 원본의 세 단계', '없으면 오른쪽으로 가고, 돌아오면서 채워요.', labels={0: '없으면', 1: '없으면'}, gap=64, h=66)
    return f

@figure('rd-19-2_소식을_놓친_서버')
def f():
    return race('끊긴 서버에게는 다시 말해 주지 않아요', [
        lane('서버 A', (0, '7', '서버 안', 'main', ''), (1, '소식 받음', '비움', 'good', 'r'), (2, '새로 읽기', '8:HELD', 'good', '')),
        state('Pub/Sub', (1, 2, 'B17 바뀜', 'shared')),
        lane('서버 B', (0, '7', '서버 안', 'main', ''), (1, '연결 끊김', '', None, ''), (2, '읽기', '아직 7', 'bad', ''), (3, '다시 이음', '통째로 비움', 'good', ''))], 4,
        '무엇을 놓쳤는지 모르니, 다시 이을 때 모두 비워요.', '방송을 들은 서버는 새 값을 보고 연결이 끊겼던 서버는 옛값을 보다가 다시 이으며 비우는 시간표', left=90, now=2)

@figure('rd-19-3_유효기간은_더해져요')
def f():
    old = re.search(r'지 ([\d.]+)초', log('probe/AgeAdds'))[1]
    f = Figure('저마다 2초면, 화면의 값은 4초 전 것까지 나와요', 262, 'Redis에서 거의 끝나 가는 값을 서버 안으로 옮기면 두 유효기간이 더해지는 시간축')
    k = 140; x0 = 130
    for y, a, b, t, tone, n in ((70, 0, 2, 'Redis 2초', 'shared', 'Redis'), (122, 1.8, 3.8, '서버 안 2초', 'main', '서버 안')):
        f.text(24, y + 24, n, 14, 'plain', True); f.box(x0 + a * k, y, (b - a) * k, 36, t, tone=tone, size=14)
    f.text(24, 194, '값의 나이', 14, 'plain', True); f.box(x0, 172, 3.6 * k, 34, f'{old}초 전에 읽은 7을 보여 줌', tone='bad', size=14)
    f.text(24, 242, '읽은 시각을 값에 적어 옮기면 어느 단계에서든 2초를 넘지 않아요.', 14, 'plain', True)
    return f

@figure('rd-19-4_세_가지_정보가_막는_것')
def f():
    return steps('늦은 저장을 걸러 내는 세 가지 기록', ('들고 있는 것', '막는 일', '모형의 답'), [
        ('본 가장 높은 버전', '8을 본 다음에 온 7', '저장 거절\nstale=false', 'good'), ('몇 번째 연결인가', '끊기기 전에 떠난 조회의 답', '저장 거절\noldEpoch=false', 'good'), ('원본에서 읽은 시각', '29초에 옮긴 2초의 값을 32초에 쓰기', '31초 적중\n32초 미스', 'good')],
        '', '버전 바닥과 연결 세대와 원본 시각이 저마다 막는 실패', widths=(170, 296, 162))

@figure('rd-19-5_읽어_간_키를_기억해요')
def f():
    return race('Redis가 읽어 간 연결을 기억했다가 알려 줘요', [
        lane('서버 A', (0, 'GET B17', '7을 들고 있음', 'main', 'w'), (2, 'invalidate', '들고 있던 것 버림', 'now', 'r'), (3, 'GET B17', '8, 다시 기억', 'good', 'w')),
        state('Redis의 기억', (0, 2, 'A가 B17을 읽어 갔음', 'shared'), (2, 3, '잊음', 'rest'), (3, 4, 'A가 B17을', 'shared')),
        lane('서버 B', (1, 'SET B17', '8:HELD', 'good', 'w^'))], 4,
        '한 번 알려 주면 잊어요. 다시 읽어야 다시 알려 줘요.', '클라이언트 추적에서 읽기를 기억하고 변경 때 무효화 소식을 보내는 시간표', left=112)
