"""15부(56~59장)의 그림. 값은 _실습/기록의 56-drill, 56-evidence, 57-drain, 58-logs와 models/bill, batch에서 옮겼어요."""
import re
from if_fig import *
cut = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]
num = lambda s: float(re.search(r'[\d.]+', s.replace(',', '')).group(0))

@figure('if-p15_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 돌아가는 서비스를 지키는 일이에요', 214, '사고, 점검, 비용, 배움의 네 가지 운영 일')
    for i, (t, s) in enumerate((('사고', '56장'), ('점검', '57장'), ('비용', '58장'), ('배움', '59장'))):
        x = 24 + i * 176; f.box(x, 66, 144, 58, t, sub=s, tone=('bad', 'now', 'main', 'good')[i], size=15)
    f.line(96, 138, 624, 138, 'rest', width=2); f.box(24, 146, 672, 36, '갑자기 오는 일, 정해 둔 날에 하는 일, 달마다 보는 일, 끝난 뒤에 남기는 일', tone='rest', size=14); return f

@figure('if-56-1_사고의_여섯_걸음')
def f():
    f = Figure('원인 찾기는 이용자가 나은 뒤예요', 284, '영향, 증거, 변경 중지, 되돌리기, 맞대기, 알리기의 여섯 걸음과 그 뒤의 원인 찾기')
    S = (('영향', '1분 안에', 'bad'), ('증거', '옮겨 두기', 'now'), ('중지', '다른 배포를', 'now'), ('되돌리기', '앞 버전으로', 'good'), ('맞대기', '저장된 것과', 'main'), ('알리기', '그 사람에게', 'main'))
    for i, (t, s, tone) in enumerate(S):
        x = 24 + (i % 3) * 236; y = 66 + (i // 3) * 86; f.box(x, y, 200, 56, t, s, tone, size=15)
        if i % 3 < 2: f.arrow(x + 200, y + 28, x + 236, y + 28, tone='rest')
    f.arrow(596, 122, 124, 152, tone='rest'); f.note('원인은 저장해 둔 증거로 그다음에 찾아요.', 228); return f

@figure('if-56-2_저장은_됐는데_실패로_보여요')
def f():
    f = Figure('이용자는 5초에 떠나고 앱은 7초에 답해요', 290, '대여 저장은 0초에 끝났지만 영수증을 만드는 7초가 앞문의 5초보다 길어 이용자가 504를 보는 시간표')
    px = lambda s: 130 + s * 72
    for y, n in ((86, '이용자'), (142, '앱 r2'), (198, '자물쇠')): f.text(24, y + 22, n, 15, 'plain', True)
    f.box(px(0), 86, px(5) - px(0), 34, '기다림', tone='rest', size=14); f.box(px(5) + 4, 86, 130, 34, '504를 봐요', tone='bad', size=14)
    f.box(px(0), 142, 50, 34, '저장', tone='good', size=14); f.box(px(0) + 54, 142, px(7) - px(0) - 54, 34, '영수증 그림', tone='now', size=14)
    f.box(px(0.5), 198, 170, 34, '열렸어요', tone='good', size=14); f.line(px(5), 72, px(5), 236, 'bad', width=2); f.text(px(5), 66, '5초', 14, 'bad', True, 'middle')
    f.note('실패는 화면에만 있어요. 대여는 진짜예요.', 240); return f

@figure('if-56-3_이름표만_바꿔_떼어_놓아요')
def f():
    f = Figure('이름표를 바꾸면 산 채로 떼어 놓을 수 있어요', 286, 'Service는 이름표가 맞는 새 Pod로 보내고 이름표를 바꾼 고장 난 Pod는 켜진 채 남는 그림')
    f.box(24, 118, 130, 60, 'Service', 'app=ride를 찾아요', 'main', size=15)
    f.box(420, 70, 276, 60, '새로 켜진 Pod', 'app=ride', 'good', size=15); f.box(420, 166, 276, 60, '고장 난 Pod (켜진 채)', 'app=ride-hold', 'bad', size=15)
    f.arrow(154, 138, 420, 100, '이용자의 요청', tone='good'); f.arrow(154, 160, 420, 196, '이제 안 가요', tone='rest', dashed=True)
    f.note('로그, 스레드, 파일이 그대로예요. 다 보면 지워요.', 240); return f

@figure('if-56-4_떠난_사람은_장부에_안_보여요')
def f():
    R = cut('scripts/56-drill', 13, 16); tone = ('good', 'now', 'bad'); lab = ('바로 성공', '다시 눌러 성공', '실패로 보고 떠남')
    return hbars('DB와 자물쇠에는 셋이 똑같이 보여요', [(l, num(r[-1]), t, r[-1]) for l, r, t in zip(lab, R, tone)], '바로 성공한 사람과 다시 눌러 성공한 사람과 떠난 사람의 수. 셋 다 대여 중이고 자물쇠가 한 번 열렸다', note='빨간 줄의 사람만 자기가 빌린 줄 몰라요.', left=190)

@figure('if-57-1_노드_비우기의_세_걸음')
def f():
    return steps('셋이 다 있어야 안 끊기고 안 멈춰요', ('걸음', '하는 일', '필요한 준비'), [
        ('문 닫기', '이 노드에 새 Pod를 안 받아요', '갈 자리', 'main'), ('내보내기', '하나씩 부탁하고, 안 되면 기다려요', 'PDB', 'now'), ('다시 켜기', '다른 노드에서 준비될 때까지', '둘 이상', 'good')],
        '자리가 없으면 Pending, PDB가 없으면 한꺼번에 나가요.', '문 닫기, 내보내기, 다시 켜기의 세 걸음과 저마다 필요한 준비', widths=(110, 370, 144))

@figure('if-57-2_준비마다_못_쓴_시간')
def f():
    R = cut('scripts/57-drain', 1, 6); v = lambda s: 0 if s == '없음' else num(s)
    rows = [(n, v(r[3]), 'good' if r[3] == '없음' else 'bad', ('안 끊김' if r[3] == '없음' else r[3]) + (', 점검이 멈춤' if r[1] == '멈춤' else '')) for n, r in zip(('하나', '둘, 같은 노드', '같은 노드 + PDB', '다른 노드 + PDB', '"둘은 있어야"'), R)]
    return hbars('둘을 켜도 한 노드에 있으면 하나와 같아요', rows, '준비마다 노드를 비우는 동안 이용자가 못 쓴 시간', note='마지막 줄은 이용자는 괜찮지만 노드를 못 비웠어요.', left=170, right=210)

@figure('if-57-3_새_판은_이_차례로')
def f():
    return flow('관리 부분이 먼저, 노드가 나중이에요', [('미리 보기', '사라질 API', 'rest'), ('관리 부분', '한 판씩', 'main'), ('애드온', 'DNS, 네트워크', 'main'), ('노드', '한 그룹씩', 'now'), ('확인', '이용자의 길', 'good')],
        '미리 보기, 관리 부분, 애드온, 노드, 확인의 차례', note='노드는 관리 부분보다 앞설 수 없고, 세 판까지 뒤처질 수 있어요.')

@figure('if-58-1_두_가지_값')
def f():
    f = Figure('작을 때는 켜 둔 값이 거의 전부예요', 262, '한 달 대여 1만 건과 300만 건일 때 켜 둔 값과 쓴 만큼의 비율을 그린 막대')
    R = cut('models/bill', 1, 12); fix = sum(num(r[2]) for r in R if r[1] == '켜 둔 값'); 
    for i, (n, k) in enumerate((('1만 건', 2), ('300만 건', 4))):
        u = sum(num(r[k]) for r in R if r[1] == '쓴 만큼'); y = 72 + i * 66; w = 500 * fix / (fix + u); f.text(24, y + 28, n, 15, 'plain', True)
        f.box(130, y, w, 44, f'켜 둔 값 ${fix:,.0f}', tone='main', size=14)
        if u / (fix + u) > 0.1: f.box(130 + w, y, 500 - w, 44, f'쓴 만큼 ${u:,.0f}', tone='now', size=14)
        else: f.box(130 + w, y, max(500 - w, 6), 44, '', tone='now'); f.text(644, y + 28, f'${u:,.0f}', 14, 'now', True)
    f.note('300만 건이면 노드도 늘려야 해요. 여기서는 그대로 뒀어요.', 210); return f

@figure('if-58-2_한_건의_값은_내려가요')
def f():
    R = cut('models/bill', 0, 14); u = R[-1][-3:]; t = R[-2][-3:]
    return matrix('손님이 열 배여도 청구액은 3%만 늘었어요', '한 달 대여', ['1만 건', '10만 건', '300만 건'], [('한 달 값', [(x, 'main') for x in t]), ('대여 한 건에', [(u[0], 'bad'), (u[1], 'now'), (u[2], 'good')])],
        '한 건의 값이 안 내려가면 어딘가 새고 있어요.', '대여 수마다 한 달 값과 대여 한 건의 값을 적은 표', first=150)

@figure('if-58-3_로그는_요청_수만큼_곱해져요')
def f():
    R = cut('scripts/58-logs', 1, 3); a, b = [num(r[3]) for r in R]
    return hbars('DEBUG 하나로 로그가 일곱 배가 됐어요', [('평소', a, 'main', f'{R[0][3]}, {R[0][4]}'), ('앱만 DEBUG', b, 'bad', f'{R[1][3]}, {R[1][4]}')], '한 달 1억 번의 요청이 남기는 로그의 양과 받는 값', note='SQL과 본문까지 찍는 앱은 여기서 몇 배가 더 돼요.', left=130, right=170)

@figure('if-59-1_사고에서_시험까지')
def f():
    return flow('문서가 아니라 시험으로 끝나요', [('시간표', '본 것과 한 일', 'rest'), ('짐작 버리기', '무엇을 보고', 'main'), ('못 막은 까닭', '점검, 경보', 'now'), ('막는 시험', '다시 일으켜 봐요', 'good')], '시간표, 짐작 버리기, 못 막은 까닭, 막는 시험의 차례', note='같은 고장을 넣어 막히는 것을 봐야 끝이에요.')

@figure('if-59-2_짐작을_버린_까닭')
def f():
    return steps('셋 다 "대여가 느리다"인데, 다른 곳을 보면 갈려요', ('짐작', '맞다면 보일 것', '본 것'), [
        ('몰린 손님', '지도도 느려요', '지도는 멀쩡', 'rest'), ('느린 DB', 'r1에서도 느려요', 'r1은 바로 나음', 'rest'), ('답하기 전의 일', '스레드가 한 자리에', '영수증에 멈춤', 'bad')],
        '마지막 하나만 본 것과 맞아요.', '세 가지 짐작과 맞다면 보일 것과 실제로 본 것', widths=(140, 270, 214))

@figure('if-59-3_모을수록_한_번이_위험해요')
def f():
    R = cut('models/batch', 1, 5)
    return hbars('모을수록 한 번이 위험해져요', [(r[0] + '씩', num(r[2]), t, f'{r[2]}, 의심할 것 {r[4]}') for r, t in zip(R, ('good', 'main', 'now', 'bad'))], '한 번에 내는 개수마다 사고가 날 확률', note='바꾼 것 하나가 사고 날 확률을 2%로 놓았어요.', left=120, right=190)
