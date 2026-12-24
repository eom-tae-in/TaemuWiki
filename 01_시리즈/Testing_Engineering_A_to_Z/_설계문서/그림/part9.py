"""9부(32~35장)의 그림. 값은 _실습/기록/quality/의 32-*, 33-*, 34-*, 35-*에서 읽어요."""
import re

from te_fig import ROOT, Figure, figure, matrix, ruler

def log(name): return (ROOT / '_실습' / '기록' / 'quality' / f'{name}.txt').read_text(encoding='utf-8')
def find(name, pattern): return [int(g.replace(',', '')) for g in re.search(pattern, log(name), re.S).groups()]

G, X, N = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest')
won = lambda v: f'{v:,}원'

# ---- 32장 ----
FIRST, = find('32-m5', r'Original Sample.*?seconds: \d+.*?Original Sample\n-+\n  seconds: (\d+)')
SMALL, = find('32-m5', r'Shrunk Sample.*?Shrunk Sample \(\d+ steps\)\n-+\n  seconds: (\d+)')
STEPS, = find('32-m5', r'Shrunk Sample.*?Shrunk Sample \((\d+) steps\)')

@figure('te-32-1_예제가_없는_곳')
def f():
    f = Figure('예제가 모두 앞쪽에 모여 있으면 뒤쪽 결함을 몰라요', 292, '초과 시간에 따라 오르는 맞는 요금과 600원에서 멈추는 결함의 요금을 겹쳐 그리고 네 예제와 찾아낸 1801초를 표시한 그래프')
    x, y = lambda s: 80 + s * 0.2, lambda w: 226 - w * 0.13
    for w in (0, 200, 400, 600, 800, 1000): f.text(70, y(w) + 5, f'{w:,}', 13, 'rest', False, 'end'); f.shapes.append(f'<path d="M80 {y(w):g}H696" stroke="#E9ECEF"/>')
    for k in range(5):
        a, b = x(k * 600), x((k + 1) * 600)
        f.line(a, y(200 * k + 200), b, y(200 * k + 200), 'good', width=4)
        if k >= 3: f.line(a, y(600), b, y(600), 'bad', width=4, dashed=True)
    for s, w in ((0, 0), (1, 200), (600, 200), (601, 400)): f.shapes.append(f'<circle cx="{x(s):g}" cy="{y(w):g}" r="6" fill="#1971C2" stroke="#fff" stroke-width="1.5"/>')
    f.shapes.append(f'<circle cx="{x(SMALL):g}" cy="{y(600):g}" r="8" fill="none" stroke="#E03131" stroke-width="3"/>')
    f.text(x(620), y(400) - 14, '예제 넷: 모두 통과', 14, 'main', True); f.text(x(SMALL) + 14, y(600) + 24, f'찾아낸 {SMALL:,}초', 14, 'bad', True)
    f.text(x(2990), y(1000) - 12, '맞는 요금', 14, 'good', True, 'end'); f.text(x(2990), y(600) + 24, '600원에서 멈춤', 14, 'bad', True, 'end')
    for s in (0, 600, 1200, 1800, 2400, 3000): f.text(x(s), 250, f'{s:,}초', 13, 'rest', False, 'middle')
    f.text(80, 280, '가로는 기본 시간을 넘긴 초예요.', 13, 'rest')
    return f

PROPS = ('시작한 구간을 하나씩 센 것과 같다', '십 분을 더 타면 200원이 더 나온다', '더 오래 타면 더 싸지지 않는다', '요금은 늘 200원의 배수다')
def caught():
    out, bug = {}, None
    for l in log('32-props').splitlines():
        if l.startswith('['): bug = l[1:-1]
        elif l[0] in '✓✕': out[l[2:], bug] = l[0] == '✕'
    return out

@figure('te-32-2_성질마다_잡는_것')
def f():
    c, bugs = caught(), ('M1', 'M2', 'M3', 'M4', 'M5')
    return matrix('성질 하나로는 모자라요', '성질', bugs, [(p, [G('잡음') if c[p, b] else N('놓침') for b in bugs]) for p in PROPS],
                  '', '요금의 네 성질이 다섯 결함 가운데 무엇을 잡는지', h=40, first=252)

@figure('te-32-3_무엇이_뽑혔나')
def f():
    a, b = log('32-inputs').split('경계 근처도 뽑기] (', 1)
    edge = lambda t: 1000 - int(re.search(r'구간 안쪽 +\( *(\d+)\)', t).group(1))
    hit = {n: v for n, *v in ((int(m[0]), int(m[1]), int(m[2].replace(',', ''))) for m in re.findall(r'값 (\d+)개씩.*?고르게 뽑으면 (\d+)번, 경계 근처도 뽑으면 ([\d,]+)번', log('32-detect')))}
    f = Figure('고르게 뽑으면 경계는 거의 나오지 않아요', 246, '값 천 개를 고르게 뽑을 때와 경계 근처도 뽑을 때 경계의 수와, 값 백 개로 경계 결함을 잡은 비율')
    f.text(196, 66, '값 1,000개 가운데 경계', 13, 'rest'); f.text(486, 66, '값 100개로 M1을 잡은 비율', 13, 'rest')
    for i, (n, v, h, t) in enumerate((('고르게 뽑기', edge(a), hit[100][0], 'bad'), ('경계 근처도 뽑기', edge(b), hit[100][1], 'good'))):
        y = 80 + i * 62
        f.text(24, y + 29, n, 14, 'plain', True)
        for x, val, text in ((196, v, f'{v}개'), (486, h, f'{h / 10:.0f}%')):
            f.shapes.append(f'<rect x="{x}" y="{y + 6}" width="150" height="34" rx="6" fill="#F1F3F5"/>'); f.box(x, y + 6, max(5, 150 * val / 1000), 34, '', tone=t); f.text(x + 160, y + 29, text, 14, t, True)
    f.text(24, 228, '비율은 시드 1,000개로 되풀이해서 셌어요.', 13, 'rest')
    return f

@figure('te-32-4_줄여서_1801초')
def f():
    f = Figure('처음 걸린 값을 줄여 결함의 시작을 보여줘요', 208, '처음 실패한 값에서 실패가 이어지는 동안 값을 줄여 1801초에 닿고 그보다 작은 1800초는 통과하는 그림')
    f.box(24, 78, 168, 64, f'{FIRST:,}초', sub='처음 걸린 값', tone='now', size=17); f.arrow(192, 110, 270, 110); f.text(231, 98, f'{STEPS}번 줄임', 13, 'rest', False, 'middle')
    f.box(270, 78, 168, 64, f'{SMALL:,}초', sub='아직 실패', tone='bad', size=17); f.arrow(438, 110, 528, 110); f.text(483, 98, '더 줄이면', 13, 'rest', False, 'middle')
    f.box(528, 78, 168, 64, f'{SMALL - 1:,}초', sub='통과', tone='good', size=17)
    f.text(24, 184, '네 번째 구간부터 틀렸다는 것이 바로 보여요.', 14, 'plain', True)
    return f

@figure('te-32-5_모형과_나란히')
def f():
    f = Figure('같은 명령을 모형과 진짜에 함께 보내요', 282, '승인과 반납을 이어 붙인 순서를 단순한 모형과 진짜 장부에 함께 보내고 답을 견주어 40개에서 12개로 줄인 순서')
    f.box(24, 96, 150, 60, '아무 순서', sub='승인·반납 40개', tone='rest', size=14)
    for y, n, s, t in ((74, '모형', '키를 잊지 않음', 'shared'), (140, '진짜 장부', '최근 키 5개만', 'main')): f.arrow(174, 126, 226, y + 27); f.box(226, y, 160, 54, n, sub=s, tone=t, size=14)
    f.arrow(386, 101, 436, 101, tone='good'); f.box(436, 74, 116, 54, '승인 8', tone='good', size=14); f.arrow(386, 167, 436, 167, tone='bad'); f.box(436, 140, 116, 54, '거절', tone='bad', size=14)
    f.text(624, 126, '답이 달라요', 14, 'bad', True, 'middle'); f.text(624, 148, '40개 → 12개로', 14, 'plain', True, 'middle')
    f.text(24, 228, '줄인 순서', 13, 'rest')
    x = 24
    for t, w, tone in (('새 키 승인', 98, 'main'), ('반납', 56, 'rest')): f.box(x, 238, w, 32, t, tone=tone, size=13); x += w + 6
    f.text(x + 4, 259, '× 5', 14, 'plain', True); x += 44
    for t, w, tone in (('여섯 번째 키 승인', 146, 'main'), ('처음 키 다시', 108, 'bad')): f.box(x, 238, w, 32, t, tone=tone, size=13); x += w + 6
    return f

# ---- 33장 ----
@figure('te-33-1_같은_100퍼센트')
def f():
    pit = lambda n: re.search(r'KILLED (\d+)', log(n)).group(1)
    row = lambda n: re.search(r'명령 (\d+/\d+)  분기 (\d+/\d+)  줄 (\d+/\d+)', log('33-same').split(f'[{n}]')[1]).groups()
    a, b = row('StrongFeeTests'), row('WeakFeeTests')
    assert a == b
    return matrix('같은 100%인데 잡는 결함은 달라요', '', ('요금을 확인', '음수인지만 확인'), [
        ('명령', [N(a[0]), N(b[0])]), ('분기', [N(a[1]), N(b[1])]), ('줄', [N(a[2]), N(b[2])]), (('일부러 틀린 코드', '여덟 가지'), [G(f'{pit("34-strong")}개 잡음'), X(f'{pit("34-weak")}개 잡음')])],
        '', '요금을 정확히 확인하는 테스트와 음수인지만 확인하는 테스트의 명령, 분기, 줄 커버리지는 같고 잡은 결함의 수는 8과 2로 다름', h=42, first=180)

@figure('te-33-2_지나간_줄과_갈림길')
def f():
    f = Figure('줄은 지나갔지만 한쪽 길은 안 가 봤어요', 262, '멤버인지 묻는 한 줄에서 멤버 쪽만 지나가고 아닌 쪽은 지나가지 않아 줄은 실행됐고 분기는 둘 중 하나인 그림')
    f.box(24, 100, 158, 58, '환불 1,000원', sub='멤버', tone='main', size=14); f.arrow(182, 129, 242, 129)
    f.box(242, 100, 150, 58, '멤버인가요?', tone='now', size=14)
    f.arrow(392, 116, 470, 91, tone='good'); f.box(470, 66, 226, 50, '전액 1,000원', sub='지나감', tone='good', size=14)
    f.line(392, 142, 470, 167, 'rest', dashed=True); f.empty(470, 142, 226, 50, '절반 500원: 안 가 봄')
    f.text(24, 226, '줄: 실행됨', 14, 'good', True); f.text(180, 226, '분기: 둘 중 하나', 14, 'bad', True); f.text(24, 250, '한 줄에 길이 둘이면 줄 비율은 이것을 못 봐요.', 13, 'rest')
    return f

@figure('te-33-3_무엇으로_나누나')
def f():
    f = Figure('같은 테스트인데 나누는 수에 따라 달라요', 250, '분기 4개를 지나간 같은 테스트를 요금 코드만으로 나누면 100퍼센트이고 전체 36개로 나누면 11퍼센트인 막대')
    for y, n, s, total, t in ((74, '요금 코드만', '분기 4개', 4, 'good'), (144, '전체 코드', '분기 36개', 36, 'bad')):
        f.text(24, y + 18, n, 14, 'plain', True); f.text(24, y + 38, s, 13, 'rest')
        f.shapes.append(f'<rect x="136" y="{y}" width="{total * 12}" height="44" rx="6" fill="#F1F3F5" stroke="#CED4DA"/>'); f.box(136, y, 48, 44, '4', tone='good', size=14)
        f.text(136 + total * 12 + 12, y + 28, f'{100 * 4 / total:.0f}%', 17, t, True)
    f.text(24, 228, '100%라는 말을 들으면 무엇의 100%인지 먼저 물어요.', 14, 'plain', True)
    return f

@figure('te-33-4_돌았는데_빨강')
def f():
    f = Figure('프린터를 불렀는데 그 줄이 빨강이에요', 244, '영수증을 만드는 세 줄에서 프린터 호출이 예외로 끝나 첫 줄만 초록이고 실제로 실행된 호출 줄도 빨강으로 보이는 그림')
    f.text(24, 66, '실제로 돈 것', 13, 'rest'); f.text(500, 66, 'JaCoCo의 색', 13, 'rest')
    for i, (code, real, color, t) in enumerate((('text = "환불 …원"', '끝남', '초록', 'good'), ('printer.print(text)', '불렀고 예외가 남', '빨강', 'bad'), ('return text', '안 돌았음', '빨강', 'bad'))):
        y = 78 + i * 50
        f.box(24, y, 210, 40, code, tone='plain', size=14); f.text(250, y + 25, real, 14, 'now' if i == 1 else 'plain', i == 1); f.box(500, y, 196, 40, color, tone=t, size=14)
    return f

@figure('te-33-5_만들어_준_코드')
def f():
    data = {n: (int(a), int(b)) for n, a, b in re.findall(r'(\w+) +명령 (\d+)/(\d+)', log('33-generated'))}
    f = Figure('같은 테스트, 같은 일인데 비율이 달라요', 236, '금액만 읽는 같은 테스트로 손으로 쓴 클래스, 자바 record, Kotlin data class의 명령 커버리지를 견준 막대')
    for i, (k, n, t) in enumerate((('Handmade', '직접 가진 코드', 'bad'), ('AsRecord', '자바 record', 'good'), ('AsData', 'Kotlin data class', 'good'))):
        c, a = data[k]; y = 70 + i * 48
        f.text(24, y + 22, n, 14, 'plain', True); f.shapes.append(f'<rect x="170" y="{y}" width="{a * 6}" height="34" rx="6" fill="#F1F3F5" stroke="#CED4DA"/>'); f.box(170, y, c * 6, 34, '', tone=t); f.text(170 + a * 6 + 12, y + 22, f'{c}/{a} = {100 * c / a:.0f}%', 14, t, True)
    f.text(24, 226, '막대의 길이는 세는 명령의 수예요.', 13, 'rest')
    return f

# ---- 34장 ----
@figure('te-34-1_틀리게_바꾸면')
def f():
    f = Figure('코드를 틀리게 바꾼 뒤 테스트가 알아차리는지 봐요', 268, '바꾼 코드를 테스트가 지나갔는지, 끝났는지, 실패했는지에 따라 미실행, 시간 초과, 잡음, 살아남음으로 나누는 갈림길')
    f.box(24, 92, 128, 58, '한 곳을 바꿈', sub='> 를 ≥ 로', tone='now', size=14)
    qs = ((196, '지나갔나요?', 'NO_COVERAGE', '부른 적 없음', 'bad'), (366, '끝났나요?', 'TIMED_OUT', '끝나지 않음', 'good'), (536, '실패했나요?', 'SURVIVED', '아무도 모름', 'bad'))
    f.arrow(152, 121, 196, 121)
    for i, (x, q, r, s, t) in enumerate(qs):
        f.box(x, 92, 128, 58, q, tone='main', size=14); f.arrow(x + 64, 150, x + 64, 190, tone=t); f.text(x + 74, 176, '아니요', 13, 'rest'); f.box(x - 6, 190, 140, 54, r, sub=s, tone=t, size=14)
        if i < 2: f.arrow(x + 128, 121, x + 170, 121); f.text(x + 149, 111, '네', 13, 'rest', False, 'middle')
    f.arrow(664, 121, 690, 82, tone='good'); f.text(696, 72, '네: KILLED', 14, 'good', True, 'end')
    return f

EIGHT = ((0, 0), (1, 200), (599, 200), (600, 200), (601, 400), (1199, 400), (1200, 400), (1201, 600))
BUGS = dict(M1=lambda s: 0 if s == 0 else 200 * (1 + s // 600), M2=lambda s: 200 * (s // 600), M3=lambda s: 0 if s <= 1 else 200 * (1 + (s - 1) // 600),
            M4=lambda s: 200 if s == 0 else 200 * (1 + (s - 1) // 600), M5=lambda s: 0 if s == 0 else min(600, 200 * (1 + (s - 1) // 600)))

@figure('te-34-2_예제마다_잡는_것')
def f():
    alone = {b for b in BUGS if sum(BUGS[b](s) != w for s, w in EIGHT) == 1}
    assert alone == {'M3', 'M4'} and '0초를 뺌: M1 M2 M3\n' in log('34-hand') and '1초를 뺌: M1 M2 M4\n' in log('34-hand')
    f = matrix('0초와 1초는 하나뿐인 증인이에요', '예제', tuple(BUGS), [(f'{s:,}초', [((G('이것만 잡음') if b in alone else ('잡음', 'main')) if BUGS[b](s) != w else N('')) for b in BUGS]) for s, w in EIGHT],
               '', '여덟 예제가 다섯 결함 가운데 무엇을 잡는지. M4는 0초만, M3은 1초만 잡고 M5는 아무도 못 잡음', h=26, first=110)
    return f

@figure('te-34-3_만점인데_놓친_것')
def f():
    f = Figure('PIT가 만들 수 없는 결함은 점수에 없어요', 226, 'PIT가 기호를 바꾼 여덟 개는 모두 잡았지만 최대 600원이라는 새 규칙을 넣은 M5는 놓친 그림')
    f.box(24, 74, 176, 60, '기호 하나를 바꿈', sub='PIT가 만든 여덟 개', tone='main', size=14); f.arrow(200, 104, 266, 104)
    f.box(24, 148, 176, 60, '규칙이 하나 더 있음', sub='M5: 최대 600원', tone='now', size=14); f.arrow(200, 178, 266, 178)
    f.box(266, 74, 206, 134, '요금을 확인하는 테스트', sub='0, 1, 600, 601초', tone='plain', size=14)
    f.arrow(472, 104, 536, 104, tone='good'); f.box(536, 74, 160, 60, '8개 모두 잡음', tone='good', size=14); f.arrow(472, 178, 536, 178, tone='bad'); f.box(536, 148, 160, 60, '놓침', tone='bad', size=14)
    return f

@figure('te-34-4_바꿔도_같은_코드')
def f():
    P = lambda t: (t, 'rest')
    return matrix('바꿔도 같은 답이면 잡을 수 없어요', '넣은 값', ('a > b ? a : b', 'a >= b ? a : b'), [('5와 3', [P('5'), P('5')]), ('3과 5', [P('5'), P('5')]), ('4와 4', [('4 (b를 줌)', 'main'), ('4 (a를 줌)', 'main')])],
                  '', '큰 값을 주는 코드에서 비교를 바꿔도 모든 입력의 답이 같은 표', h=42, first=130)

# ---- 35장 ----
@figure('te-35-1_한_번에_하나만')
def f():
    head, *rows = log('35-trace').strip().splitlines()
    cols = head.split(': ')[1].split(', ')
    got = {l.split(':')[0]: dict(zip(cols, map(int, l.split(': ')[1].split(', ')))) for l in rows}
    names = (('나_장부를_비우고_시작한다', '장부를 비우고 시작한다'), ('다_한_시간_뒤도_오늘이다', '한 시간 뒤도 오늘이다'), ('라_둘로_나눠도_합이_같다', '둘로 나눠도 합이 같다'), ('바_정해진_포트를_연다', '정해진 포트를 연다'), ('마_30ms_안에_끝난다', '30ms 안에 끝난다'))
    cell = lambda v: X(f'{v}번') if v else N('0')
    return matrix('한 가지만 바꾸면 까닭이 드러나요', '10번 중 실패', cols, [(n, [cell(got[k][c]) for c in cols]) for k, n in names],
                  '', '다섯 테스트를 그대로, 순서만, 시각만, 시드만, 병렬만, CPU만 바꿔 열 번씩 돌렸을 때 실패한 횟수', h=40, first=176)

@figure('te-35-2_피해자와_범인')
def f():
    f = Figure('실패한 테스트는 피해자일 수 있어요', 262, '앞 테스트가 기다리지 않고 끝난 뒤 남은 스레드가 뒤 테스트의 장부에 늦은 보상을 넣는 시간표')
    f.text(24, 95, '앞 테스트', 14, 'plain', True); f.box(116, 70, 90, 40, '통과', tone='good', size=14)
    f.text(24, 151, '남은 스레드', 14, 'plain', True); f.box(136, 126, 210, 40, '30ms 쉬기', tone='now', size=14); f.box(350, 126, 120, 40, '보상을 넣음', tone='bad', size=14)
    f.text(24, 215, '뒤 테스트', 14, 'plain', True); f.box(212, 190, 110, 40, '장부를 비움', tone='main', size=14); f.box(326, 190, 210, 40, '', tone='rest'); f.box(540, 190, 156, 40, '실패: 하나 있음', tone='bad', size=14)
    f.arrow(410, 166, 410, 190, tone='bad'); f.text(431, 215, '늦은 보상', 14, 'bad', True, 'middle')
    f.text(24, 254, '고칠 곳은 앞 테스트예요.', 13, 'rest')
    return f

@figure('te-35-3_다시_하면_사라진다')
def f():
    v = [float(m) for m in re.findall(r'흉내 ([\d.]+)%', log('35-retry'))]
    f = Figure('다시 해서 통과시키면 결함이 안 보일 뿐이에요', 266, '열 번에 세 번 실패하는 결함이 재시도 횟수를 늘릴수록 빨간색으로 보이는 비율이 29.9에서 2.7퍼센트로 줄어드는 막대')
    f.text(196, 66, '빨간색으로 보인 비율', 13, 'rest')
    for i, (n, p) in enumerate(zip(('한 번만', '두 번까지', '세 번까지'), v)):
        y = 78 + i * 46
        f.text(24, y + 22, n, 14, 'plain', True); f.shapes.append(f'<rect x="196" y="{y}" width="400" height="34" rx="6" fill="#F1F3F5"/>'); f.box(196, y, 400 * p / 100, 34, '', tone='bad'); f.text(608, y + 22, f'{p}%', 14, 'bad', True)
    f.text(24, 246, '결함은 셋 다 그대로예요. 열 번 돌면 세 번은 틀린 결과를 내요.', 14, 'plain', True)
    return f

@figure('te-35-4_열_번_통과의_뜻')
def f():
    rows = re.findall(r'원래 (\d+)% 실패하던 것: ([\d.]+)%', log('35-retry'))
    f = Figure('드물게 실패하던 것은 열 번으로 확인할 수 없어요', 296, '고치지 않았는데도 열 번 모두 통과할 확률이 원래 실패율 50, 30, 10, 1퍼센트에서 0.1, 2.8, 34.9, 90.4퍼센트인 막대')
    f.text(24, 66, '원래 실패율', 13, 'rest'); f.text(196, 66, '안 고쳤는데도 열 번 모두 통과할 확률', 13, 'rest')
    for i, (a, b) in enumerate(rows):
        y, t = 78 + i * 46, 'bad' if float(b) > 5 else 'good'
        f.text(24, y + 22, f'{a}%', 14, 'plain', True); f.shapes.append(f'<rect x="196" y="{y}" width="400" height="34" rx="6" fill="#F1F3F5"/>'); f.box(196, y, max(5, 4 * float(b)), 34, '', tone=t); f.text(608, y + 22, f'{b}%', 14, t, True)
    f.text(24, 286, '열 번이 서로 영향을 주지 않는다고 보고 계산했어요.', 13, 'rest')
    return f

@figure('te-35-5_빼_두는_길')
def f():
    f = Figure('빼 두더라도 돌아올 날을 정해요', 236, '처음 실패를 적고 책임자와 기한을 붙여 빼 둔 뒤 고치거나 기한이 지나면 다시 도는 길')
    for x, w, n, s, t in ((24, 128, '첫 실패', '조건을 적음', 'bad'), (196, 150, '빼 둠', '책임자·기한·증거', 'now'), (390, 128, '고침', '까닭을 되살려 확인', 'main'), (562, 134, '다시 넣음', '늘 돎', 'good')): f.box(x, 78, w, 60, n, sub=s, tone=t, size=14)
    for a, b in ((152, 196), (346, 390), (518, 562)): f.arrow(a, 108, b, 108)
    f.line(271, 138, 271, 186, 'bad'); f.line(271, 186, 629, 186, 'bad'); f.arrow(629, 186, 629, 140, tone='bad'); f.text(450, 210, '기한이 지나면 저절로 다시 돌고 빨간색이 돼요', 14, 'bad', True, 'middle')
    return f
