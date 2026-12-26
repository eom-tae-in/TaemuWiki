"""12부(44~47장)의 그림. 값은 _실습/기록의 44-roll, 46-backfill, 46-expand, 47-paths에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]
num = lambda s: float(re.search(r'[\d.]+', s.replace(',', '')).group(0))

@figure('if-p12_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 바꾸는 동안과 되돌릴 때예요', 214, 'Pod를 바꾸고, 일부에게 먼저 보내고, DB의 모양을 바꾸는 일과 되돌리는 일')
    for i, (t, s) in enumerate((('Pod를 바꿔 끼우기', '44장'), ('일부에게 먼저', '45장'), ('DB의 모양 바꾸기', '46장'))):
        x = 24 + i * 236; f.box(x, 66, 200, 58, t, sub=s, tone='main', size=15)
        if i < 2: f.arrow(x + 200, 95, x + 236, 95, tone='main')
    f.box(24, 138, 672, 40, '멈추고, 되돌리고, 바로잡기 (47장)', tone='now', size=14); return f

@figure('if-44-1_배포_중의_Pod_수')
def f():
    f = Figure('배포 중에는 평소보다 더 필요해요', 262, '원하는 수 4개에 더 띄운 1개와 끝나는 중인 1개가 겹쳐 여섯 개가 자원을 쓰는 그림')
    for i, (t, s, tone) in enumerate((('r1', '받는 중', 'main'), ('r1', '받는 중', 'main'), ('r1', '받는 중', 'main'), ('r2', '받는 중', 'good'), ('r2', '켜지는 중', 'now'), ('r1', '끝나는 중', 'rest'))):
        f.box(24 + i * 113, 74, 104, 58, t, s, tone, size=15)
    f.line(24, 148, 467, 148, 'main', width=2); f.text(245, 168, '원하는 수 4', 14, 'main', True, 'middle')
    f.line(476, 148, 580, 148, 'now', width=2); f.text(528, 168, '더 띄운 1', 14, 'now', True, 'middle')
    f.line(589, 148, 693, 148, 'rest', width=2); f.text(641, 168, '셈에 없는 1', 14, 'rest', True, 'middle')
    f.note('메모리와 DB 연결은 여섯 개가 모두 써요.', 200); return f

@figure('if-44-2_네_방법의_여유와_빠르기')
def f():
    R = rows('scripts/44-roll', 1, 5); names = ('1 / 0', '25% / 25%', '0 / 1', 'Recreate'); out = []
    for n, r in zip(names, R):
        low = int(num(r[3])); bad = int(r[5].split('/')[0])
        out.append((n, (r[1], (r[3], 'good' if low >= 4 else 'now' if low else 'bad'), r[4], G('0') if bad == 0 else X(r[5]))))
    return matrix('여유, 빠르기, 끊김을 맞바꿔요', '더 띄울 / 빠질', ('가장 많을 때', '받는 수 최소', '걸린 시간', '요청 실패'), out, '4개짜리 앱을 바꿨어요. 끊긴 것은 Recreate뿐이에요.' if all(int(r[5].split('/')[0]) == 0 for r in R[:3]) else '4개짜리 앱을 바꿨어요.', '네 가지 배포 방법의 Pod 최대 수, 받는 최소 수, 걸린 시간, 실패한 요청을 견준 표', first=150)

@figure('if-44-3_PDB가_막는_것')
def f():
    return matrix('PDB는 부탁하고 내보낼 때만 막아요', '빼는 일', ('PDB가', '여유를 정하는 것'), [
        ('노드 비우기 (drain)', (G('막아요'), 'PDB')), ('배포', (X('안 막아요'), 'maxUnavailable')), ('Pod를 직접 지우기', (X('안 막아요'), '없음')), ('노드가 갑자기 죽음', (X('못 막아요'), '개수와 흩어 놓기'))],
        '자리를 비켜 달라고 부탁하는 길만 PDB를 거쳐요.', '노드 비우기는 PDB가 막지만 배포와 직접 지우기와 노드 고장은 막지 않는 표', first=210)

@figure('if-45-1_조금_보내고_판단해요')
def f():
    f = Figure('조금 보내고, 견주고, 늘리거나 멈춰요', 284, '게이트웨이가 95%를 r1에 5%를 r2에 보내고 두 버전의 실패를 견주어 늘리거나 멈추는 그림')
    f.box(24, 112, 130, 58, '문', '무게로 나눠요', 'main', size=15)
    f.box(262, 66, 150, 54, 'r1', '실패 0 / 7,600', 'good', size=15); f.box(262, 164, 150, 54, 'r2', '실패 400 / 400', 'bad', size=15)
    f.arrow(154, 130, 262, 93, '95%', tone='good'); f.arrow(154, 152, 262, 191, '5%', tone='bad')
    f.box(500, 112, 196, 58, '견줘요', '너무 나쁘면 r2를 0으로', 'now', size=15); f.arrow(412, 93, 500, 130, tone='rest'); f.arrow(412, 191, 500, 152, tone='rest')
    f.note('첫 단계에서 멈춰 8,000번 가운데 400번만 다쳤어요.', 232); return f

@figure('if-45-2_몇_번_불러야_보이나')
def f():
    miss = lambda r, n: (1 - r) ** n * 100; xs = [60, 100, 200, 300, 600, 1000, 2000, 3000]
    return plot('요청이 적으면 못 보고 지나쳐요', [(f'실패율 {t}', [(x, miss(r, x)) for x in xs], c) for r, t, c in ((.05, '5%', 'good'), (.01, '1%', 'now'), (.001, '0.1%', 'bad'))],
        '요청 수가 늘수록 실패를 한 번도 못 볼 확률이 줄어드는 세 곡선', ylabel='한 번도 못 볼 확률', xlabel='새 버전이 받은 요청', yticks=[(0, '0%'), (50, '50%'), (100, '100%')], ymax=104, xticks=[(60, '60'), (300, '300'), (1000, '1,000'), (2000, '2,000')], logx=True, note='1%짜리 잘못은 300번쯤 불러야 95%로 한 번 보여요.')

@figure('if-45-3_쿠키로_붙여_두기')
def f():
    f = Figure('처음 한 번만 나누고, 그다음은 쿠키가 정해요', 266, '처음 온 사람은 무게로 나누고 쿠키를 받으며 다시 온 사람은 쿠키를 따라 같은 버전으로 가는 그림')
    f.box(24, 70, 150, 52, '처음 온 사람', tone='main', size=14); f.box(24, 146, 150, 52, '다시 온 사람', 'ver=r2 쿠키', 'main', size=14)
    f.box(270, 70, 170, 52, '무게로 나눔', '쿠키를 줘요', 'now', size=14); f.box(270, 146, 170, 52, '쿠키를 봄', tone='good', size=14)
    f.arrow(174, 96, 270, 96, tone='main'); f.arrow(174, 172, 270, 172, tone='main')
    f.box(546, 70, 150, 52, 'r1', tone='rest', size=15); f.box(546, 146, 150, 52, 'r2', tone='good', size=15)
    f.arrow(440, 90, 546, 90, tone='now'); f.arrow(440, 108, 546, 156, tone='now'); f.arrow(440, 180, 546, 180, tone='good')
    f.note('r2를 멈출 때는 쿠키 규칙도 함께 지워요.', 214); return f

@figure('if-46-1_더하고_옮기고_지워요')
def f():
    return flow('더하고, 채우고, 옮기고, 나중에 지워요', [('열을 더함', '둘 다 적어요', 'main'), ('채움', '옛 자료를 옮겨요', 'main'), ('읽기를 옮김', '새 열을 읽어요', 'good'), ('지움', '며칠 뒤에', 'bad')],
        '열을 더하고 옛 자료를 채우고 읽기를 옮긴 뒤 며칠 지나 옛 열을 지우는 네 걸음', note='앞의 세 걸음은 되돌아갈 수 있어요. 마지막은 아니에요.')

@figure('if-46-2_걸음마다_함께_도는_두_버전')
def f():
    R = rows('scripts/46-expand', 1, 7); t = lambda v: G(v) if v == '맞음' else X(v)
    return matrix('두 버전이 서로의 자료를 읽나', '함께 도는 앱', ('옛→새 읽기', '새→옛 읽기', '안 고친 자료'), [((r[2], r[0].split('. ')[-1]), tuple(t(v) for v in r[3:6])) for r in R], '빈 값과 옛 값은 오류가 안 나서 더 늦게 들켜요.', '한 번에 바꾸면 오류가 나고 세 걸음은 모두 맞으며 채우기를 잊으면 빈 값, 걸음을 건너뛰면 옛 값이 되는 표', first=250)

@figure('if-46-3_나눠_채우면_덜_기다려요')
def f():
    R = rows('scripts/46-backfill', 1, 3); v = lambda s: num(s) * (1000 if s.endswith('초') else 1)
    return hbars('나누면 오래 걸리지만 덜 막아요', [(('한 번에', '나눠서')[i], num(r[2]), ('bad', 'good')[i], f'{r[2]} 기다림 (다 하는 데 {r[1]})') for i, r in enumerate(R)],
        '한 번에 채우면 다른 요청이 오래 기다리고 나눠 채우면 짧게 기다리는 막대 그림', '막대는 다른 요청 하나가 가장 오래 기다린 시간이에요.', left=110, right=250)

@figure('if-46-4_이벤트는_더하기만')
def f():
    return steps('이벤트에는 더하기만 해요', ('바꾸는 법', '옛 소비자가 읽으면', '결과'), [
        ('필드를 더함', 'minutes: 7 그대로 있어요', '맞음', 'good'), ('이름을 바꿈', 'minutes가 없어요', '멈춤', 'bad'), ('뜻만 바꿈', 'minutes: 420을 분으로 읽어요', '조용히 틀림', 'bad')],
        '새 뜻은 새 이름으로 더하고, 옛 필드는 나중에 빼요.', '필드를 더하면 옛 소비자가 맞게 읽고 이름을 바꾸면 멈추고 뜻만 바꾸면 조용히 틀리는 표', widths=(150, 310, 150))

@figure('if-47-1_세_가지_일은_따로예요')
def f():
    return flow('멈추고, 고치고, 바로잡아요', [('완화', '이용자의 아픔을 멈춤', 'bad'), ('고침', '원인을 없앰', 'now'), ('정정', '틀린 자료를 바로잡음', 'good')],
        '이용자의 아픔을 먼저 멈추고 원인을 고치고 틀린 자료를 바로잡는 세 일', note='503이 멎었다고 끝이 아니에요. 자료를 세어 봐야 해요.')

@figure('if-47-2_되돌리는_네_길')
def f():
    R = rows('scripts/47-paths', 1, 5); out = []
    for n, r in zip(('트래픽 전환', 'rollout undo', '이미지만', 'git 되돌림'), R):
        same = '그대로' in r[1]; v = 0 if '안에' in r[1] else 60 if same else num(r[1]); out.append((n, v or 1, 'bad' if same else 'good' if v < 2 else 'main', '낫지 않아요' if same else r[1]))
    return hbars('떠 있는 것으로 돌리는 길이 가장 빨라요', out, '트래픽 전환은 1초 안, rollout undo와 git 되돌림은 수십 초, 이미지만 되돌리면 낫지 않는 막대 그림', '원인이 설정이라 이미지만 바꾸면 그대로 503이에요.', left=150, right=130)

@figure('if-47-3_어느_길로_갈까')
def f():
    return steps('옛 버전이 떠 있는지부터 봐요', ('물음', '그렇다면', '걸리는 때'), [
        ('옛 버전이 떠 있나', '요청을 옛 버전으로 돌려요', '1초', 'good'), ('기능만 끌 수 있나', '그 기능을 꺼요', '설정이 퍼질 때까지', 'good'), ('옛 앱이 DB를 읽나', 'git에서 되돌려요', '켜지는 시간', 'now'), ('다 아니라면', '앞으로 고친 새 버전을 올려요', '가장 길어요', 'bad')],
        '위에서부터 물어서 되는 것을 해요.', '옛 버전이 떠 있으면 트래픽 전환, 기능만 끌 수 있으면 끄기, 옛 앱이 DB를 읽으면 git 되돌림, 아니면 앞으로 고치는 표', widths=(170, 290, 160))

@figure('if-47-4_되돌리는_줄을_더해요')
def f():
    f = Figure('지우지 않고 반대되는 줄을 더해요', 296, 'U1의 원장에 1,000과 200과 잘못된 200이 있고 정정으로 마이너스 200을 더해 1,200이 되는 그림')
    for i, (a, b, c, tone) in enumerate((('전부터 있던 것', '+1,000', '1,000', 'main'), ('이용 적립 R1', '+200', '1,200', 'main'), ('한 번 더 적립 R1', '+200', '1,400', 'bad'), ('정정: 회수', '−200', '1,200', 'good'))):
        y = 66 + i * 44; f.box(24, y, 300, 36, a, tone=tone, size=14); f.box(336, y, 160, 36, b, tone=tone, size=15); f.box(508, y, 188, 36, f'잔액 {c}', tone='rest' if tone != 'good' else 'good', size=14)
    f.note('잘못한 줄도, 고친 줄도 남아서 나중에 설명할 수 있어요.', 252); return f
