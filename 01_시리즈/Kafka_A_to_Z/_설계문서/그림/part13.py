"""13부(48~51장)의 그림. 값은 _실습/기록의 java/WhoWaits, ApproveLater, FourTools, MoreServices, KeepCost, capstone/walk, capstone/cuts, capstone/away에서 옮겼어요."""
import re

from kf_fig import G, N, TONES, X, Figure, bar, figure, flow, hbars, lane, log, matrix, race, state, steps, table

def cells(name, start=1): return [re.split(r'\s{2,}', l.strip()) for l in log(name).splitlines()[start:]]
def find(name, pattern):
    m = re.search(pattern, log(name)); assert m, pattern
    return m.group(1) if m.lastindex == 1 else m.groups()
WALK, CUTS, AWAY = 'capstone/walk', 'capstone/cuts', 'capstone/away'

# ---- 48장 ----
@figure('kf-48-1_먼저_떼어_낼_일')
def f():
    f = Figure('손님이 답을 기다리는 일은 남기고, 나머지를 떼어 내요', 360, '승인과 반납 기록은 그 자리에서 확정하고 알림, 통계, 지도, 마일리지는 나중에 하는 두 묶음')
    f.panel(24, 62, 268, 224, '그 자리에서 확정', 'now'); f.panel(330, 62, 366, 224, '나중에 해도 되는 일', 'good')
    f.box(44, 104, 228, 72, '빌리기 승인', sub='B17은 한 사람만 타요', tone='now'); f.box(44, 194, 228, 72, '반납 기록', sub='요금과 자전거가 여기에 걸려요', tone='now')
    for i, (a, b) in enumerate((('지도', '몇 초 늦어도 돼요'), ('마일리지', '"적립 대기"를 보여 줘요'), ('알림', '몇 분, 너무 늦으면 안 보내요'), ('하루 통계', '내일 아침까지'))):
        f.text(350, 122 + i * 42, a, 15, 'good', True); f.text(442, 122 + i * 42, b, 14, 'plain')
        if i < 3: f.line(350, 136 + i * 42, 676, 136 + i * 42, 'rest', width=1)
    f.arrow(274, 230, 328, 230, tone='main')
    f.note('반납 기록과 함께 "반납했어요"라는 편지 한 통만 남겨요'); return f

def waits(): return {(r[0], r[1]): r[2:] for r in cells('java/WhoWaits')}

@figure('kf-48-2_누가_대신_아픈가')
def f():
    d = waits(); f = Figure('다른 서비스가 아플 때, 세 방법은 아픈 사람이 달라요', 372, '알림이 느리거나 보상이 꺼졌을 때 세 방법에서 손님이 기다린 시간, 실패한 반납, 못 받은 점수, 반납 없이 준 점수')
    for i, t in enumerate(('알림이 1.5초 걸림', '보상이 꺼짐')): f.text(214 + i * 246 + 118, 76, t, 14, 'plain', True, 'middle')
    for i, name in enumerate(('부르고, 안 되면 취소', '부르고, 안 되면 넘어감', '적어 두고 나중에')):
        y = 88 + i * 74; f.text(24, y + 28, name.split(', ')[0], 15, 'plain', True)
        if ', ' in name: f.text(24, y + 50, name.split(', ')[1], 14, 'rest')
        for k, trouble in enumerate(('알림이 1.5초', '보상이 꺼짐')):
            wait, failed, unpaid, wrong = d[name, trouble]; bad = []
            if failed != '0건': bad.append(f'반납 {failed} 모두 실패')
            if wrong != '0건': bad.append(f'그런데 점수는 {wrong} 나감')
            if unpaid != '0건': bad.append(f'점수 {unpaid} 사라짐')
            slow = float(wait[:-2].replace(',', '')) > 500
            f.box(214 + k * 246, y, 236, 62, bad[0] if bad else ('반납은 됨' if slow else '모두 됨'), sub=bad[1] if len(bad) > 1 else f'손님은 {wait} 기다림', tone='bad' if bad else 'now' if slow else 'good', size=15)
    f.note('반납 20건씩. 적어 둔 일은 고장이 나은 뒤 모두 끝났어요'); return f

@figure('kf-48-3_점수만_나가고_반납은_취소')
def f():
    return race('취소한 것은 우리 DB뿐이에요. 이미 부른 일은 그대로예요', [
        lane('대여 서비스', (0, '반납 적음', '아직 확정 전', 'main'), (1, '보상 부름', '', 'main'), (2, '알림 기다림', '1초', None), (3, '반납 취소', '', 'bad')),
        lane('보상 서비스', (1, '200점 지급', '바로 끝남', 'good'), (3, '200점 그대로', '취소를 몰라요', 'bad')),
        lane('알림 서비스', (2, '아직 처리 중', '1.5초 걸려요', 'now'))],
        4, '손님은 "반납 실패"를 보고, 점수는 받았고, 자전거는 아직 빌린 채예요', '대여 서비스가 반납 트랜잭션 안에서 보상과 알림을 부르다 알림이 늦어 취소했지만 보상의 지급은 남는 순서', left=126)

@figure('kf-48-4_떼어_내기_전에_묻는_네_가지')
def f():
    return steps('네 물음에 모두 답할 수 있으면 떼어 내요', ('물음', '왜 묻나', '답이 이러면'), [
        ('손님이 이 답을\n기다리나', '"빌려도 돼요"처럼 답이 곧 결과인 일은\n미루면 헛걸음이 돼요', '기다린다\n→ 남겨요', 'now'),
        ('안 되면 반납도\n취소할 건가', '함께 취소할 일이면 한 DB의 트랜잭션에\n두는 편이 쉬워요', '취소한다\n→ 남겨요', 'now'),
        ('두 번 와도\n알아채나', '나중에 하는 일은 언젠가 두 번 와요.\n업무의 고유 키가 있어야 해요', '키가 없다\n→ 키부터', 'bad'),
        ('늦을 때 보여 줄\n말이 있나', '"적립 대기" 같은 중간 상태를 손님과\n고객센터가 알아야 해요', '말이 있다\n→ 떼어 내요', 'good')],
        '알림과 통계는 네 물음을 쉽게 지나요. 승인은 첫 물음에서 멈춰요', '손님이 기다리는지, 함께 취소할지, 두 번 와도 아는지, 늦을 때 보여 줄 말이 있는지 묻는 네 단계', widths=(142, 330, 148))

@figure('kf-48-5_승인을_나중으로_미루면')
def f():
    a, b = cells('java/ApproveLater'); assert a[1] == '승인 1명, 거절 19명' and b[3] == '19명'
    f = Figure('"접수됐어요"는 "빌려도 돼요"가 아니에요', 342, 'B17 한 대를 스무 명이 동시에 빌릴 때 DB에 바로 물은 경우와 이벤트로 접수한 경우의 답과 걸린 시간')
    for k, (name, first, sub, tone, last, lsub, ltone) in enumerate((
            ('그 자리에서 DB에 물음', '1명 승인, 19명 거절', f'{a[2]} 안에 알아요', 'good', '19명은 옆 자전거로', '헛걸음 0명', 'good'),
            ('이벤트로 접수, 나중에 승인', '20명 모두 "접수됐어요"', '아직 아무도 몰라요', 'now', '19명에게 "안 됐어요"', f'{b[2]} 뒤, 헛걸음 {b[3]}', 'bad'))):
        y = 84 + k * 104; f.text(24, y - 8, name, 15, 'plain', True)
        f.box(24, y, 150, 58, '20명이 동시에', sub='B17 한 대', tone='rest'); f.arrow(174, y + 29, 212, y + 29, tone='main'); f.box(212, y, 214, 58, first, sub=sub, tone=tone)
        f.arrow(426, y + 29, 470, y + 29, tone='main', dashed=k == 1); f.box(470, y, 226, 58, last, sub=lsub, tone=ltone)
    f.note('승인하는 소비자가 배포로 3초 멈춘 때예요. 멈추지 않아도 답은 두 번에 나뉘어 와요'); return f

@figure('kf-48-6_사실과_부탁')
def f():
    f = Figure('사건에는 "있었던 일"만 담고, 할 일은 받는 쪽이 정해요', 374, '점수를 주라는 부탁을 보낼 때와 반납했다는 사실을 보낼 때, 규칙이 어디에 있고 새 서비스가 붙을 때 무엇을 고치는지')
    for k, (name, tone, body, own, grow) in enumerate((
            ('부탁: "200점 주세요"', 'bad', ('대여 서비스가', '점수 규칙을 알아요'), '규칙을 바꾸려면 대여를 고쳐요', '쿠폰이 생기면 또 고쳐요'),
            ('사실: "R1을 반납했어요"', 'good', ('대여 서비스는', '반납만 알아요'), '규칙은 보상 서비스에만 있어요', '쿠폰은 스스로 와서 읽어요'))):
        y = 62 + k * 124; f.panel(24, y, 672, 112, name, tone)
        f.box(40, y + 40, 190, 58, body[0], sub=body[1], tone='main'); f.arrow(230, y + 69, 270, y + 69, tone='main')
        f.box(270, y + 40, 200, 58, *(('보상에게만', ) if k == 0 else ('토픽에 한 번', )), sub='받을 곳이 정해져요' if k == 0 else '누가 읽는지 몰라요', tone='shared')
        f.text(486, y + 64, own, 13, tone, True, room=204); f.text(486, y + 88, grow, 13, tone, True, room=204)
    f.note('이 책의 반납 사건에는 점수가 없어요. 얼마를 줄지는 보상이 정해요'); return f

@figure('kf-48-7_이어지는_길은_토픽뿐이에요')
def f():
    t = log(WALK); assert 'permission denied for schema rewards' in t and t.count('막힘') == 20
    f = Figure('남의 표로 가는 길은 막고, 토픽으로만 이어요', 344, '대여, 보상, 통계 서비스가 저마다 자기 표만 읽고 쓰며 토픽으로만 이어지고 남의 표를 읽으려 하면 거절되는 그림')
    for i, (a, b, tone) in enumerate((('대여', '자전거, 대여, 편지함', 'main'), ('보상', '수신 기록, 원장', 'good'), ('통계', '센 반납, 하루 합계', 'good'))):
        x = 24 + i * 236; f.box(x, 66, 200, 46, f'{a} 서비스', tone=tone); f.arrow(x + 100, 112, x + 100, 150, tone=tone); f.box(x, 152, 200, 54, f'{a}의 표', sub=b, tone='shared')
    f.arrow(586, 112, 400, 150, tone='bad', dashed=True); f.text(478, 143, '✕', 16, 'bad', True, 'middle')
    f.box(24, 232, 672, 40, '서비스끼리 이야기하는 길: 토픽 returns, bikes', tone='main')
    f.note('통계가 원장을 몰래 읽기 시작하면, 보상은 자기 표를 못 고치게 돼요'); return f

@figure('kf-48-8_떼어_내는_네_걸음')
def f():
    return steps('한 번에 하나씩, 되돌릴 수 있게 옮겨요', ('걸음', '하는 일', '다음으로 가도 될 때'), [
        ('편지를 적기', '반납과 함께 편지함에 적어요.\n옛 방식은 그대로 일해요', '반납 수\n= 편지 수', 'main'),
        ('그늘에서 돌리기', '새 소비자가 계산만 하고\n"줬을 것"을 따로 적어요', '옛 원장과\n차이 0건', 'now'),
        ('주인 바꾸기', '한 지역부터 새 소비자가 지급해요.\n원장의 고유 키는 하나로 써요', '대사에서\n모르는 것 0건', 'good'),
        ('옛 길 지우기', '반납 안에서 부르던 코드를 없애요', '되돌릴 일이\n없다고 정함', 'rest')],
        '지급하는 곳이 잠깐 둘이어도 원장의 고유 키가 하나면 두 번 주지 않아요', '편지 적기, 그늘에서 돌리기, 주인 바꾸기, 옛 길 지우기의 네 걸음과 넘어갈 조건', widths=(140, 336, 146))

# ---- 49장 ----
@figure('kf-49-1_통합_프로젝트의_길')
def f():
    f = Figure('반납 하나가 네 서비스의 표에 자국을 남겨요', 452, '대여 서비스가 원본과 편지함에 적고 릴레이가 returns와 bikes 토픽으로 나르면 보상, 통계, 알림, 지도가 저마다 읽어 자기 표에 적고 격리 창구가 따로 있는 그림')
    f.box(24, 80, 132, 60, '대여', sub='빌리기, 반납', tone='main'); f.arrow(90, 140, 90, 172, tone='main'); f.panel(24, 174, 132, 124, '원본 DB', 'shared')
    for i, t in enumerate(('자전거, 대여', '편지함')): f.box(36, 210 + i * 42, 108, 34, t, tone='shared', size=14)
    f.box(196, 244, 92, 54, '릴레이', tone='main'); f.arrow(156, 271, 196, 271, tone='main')
    f.box(332, 118, 104, 60, 'returns', sub='키 A:R1', tone='main'); f.box(332, 252, 104, 60, 'bikes', sub='키 A:B17', tone='main')
    f.arrow(288, 262, 336, 180, tone='main'); f.arrow(288, 278, 332, 282, tone='main')
    for i, (a, b) in enumerate((('보상', '수신 기록, 원장'), ('통계', '센 반납'), ('알림', '보낸 문자'), ('지도', '자전거 사본'))):
        y = 66 + i * 66; f.box(486, y, 80, 48, a, tone='good'); f.box(588, y, 108, 48, b, tone='shared', size=13); f.arrow(566, y + 24, 588, y + 24, tone='good')
        f.arrow(436, 148 if i < 3 else 282, 486, y + 24, tone='main')
    f.box(332, 334, 104, 40, 'returns-dlt', tone='bad', size=14); f.box(486, 334, 210, 40, '격리 창구와 장부', tone='bad', size=14); f.arrow(436, 354, 486, 354, tone='bad')
    f.text(24, 336, '화살표마다 끊길 수 있어요.', 14, 'rest'); f.text(24, 358, '50장에서 하나씩 끊어요', 14, 'rest')
    f.note('프로그램 일곱, Kafka 세 대, PostgreSQL 하나. 켜는 명령은 한 줄이에요'); return f

@figure('kf-49-2_반납이_한_번에_적는_것')
def f():
    f = Figure('대여, 자전거, 편지 두 통이 함께 남거나 함께 없어져요', 364, '반납 하나의 DB 트랜잭션이 대여 한 줄, 자전거 한 줄, 편지 두 줄을 바꾸는 전후')
    f.panel(24, 62, 672, 226, 'DB 트랜잭션 하나', 'shared')
    for i, (name, before, after, sub) in enumerate((('대여 R1', '타는 중', '반납함, E1', '버튼을 또 눌러도 E1'), ('자전거 B17', '버전 8, 타는 중', '버전 9, 빌릴 수 있음', '빌릴 때 본 버전과 견줘요'), ('편지함', '비어 있음', 'E1  /  B17-v9', '받을 토픽: returns, bikes'))):
        y = 100 + i * 60; f.text(42, y + 28, name, 15, 'plain', True); f.box(150, y, 150, 46, before, tone='rest', size=14); f.arrow(300, y + 23, 340, y + 23, tone='good'); f.box(340, y, 170, 46, after, tone='good', size=14); f.text(526, y + 28, sub, 13, 'rest', room=166)
    f.note('여기까지가 손님이 기다리는 전부예요. Kafka는 아직 안 나왔어요'); return f

@figure('kf-49-3_이름_셋으로_이어_붙여요')
def f():
    t = log(WALK); assert 'E1 → returns-1@0' in t and '200점, 규칙 1판' in t
    f = Figure('칸마다 적어 둔 이름 셋이 자취를 이어요', 372, '대여, 편지함, 보상, 통계, 알림이 대여 번호 R1, 사건 번호 E1, 앉은 자리 returns-1@0 가운데 무엇을 적어 두는지')
    cols = (('대여 번호', 'A:R1', 'main'), ('사건 번호', 'E1', 'shared'), ('앉은 자리', 'returns-1@0', 'now'))
    for i, (a, b, tone) in enumerate(cols): f.text(222 + i * 160 + 74, 76, a, 14, tone, True, 'middle')
    for r, (who, has) in enumerate((('대여', (1, 1, 0)), ('편지함', (1, 1, 1)), ('레코드의 헤더와 값', (1, 1, 1)), ('보상과 통계의 표', (1, 1, 1)), ('알림의 표', (1, 0, 1)))):
        y = 88 + r * 44; f.text(24, y + 23, who, 14, 'plain', True)
        for i, h in enumerate(has):
            if h: f.box(222 + i * 160, y, 148, 34, cols[i][1], tone=cols[i][2], size=14)
            else: f.empty(222 + i * 160, y, 148, 34, '')
    f.note('번호 하나로 남의 표를 뒤지지 않아도, 세 이름 가운데 하나로 다음 칸을 찾아요'); return f

@figure('kf-49-4_저마다_무엇으로_겹침을_알까')
def f():
    return matrix('두 번 온 것을 알아채는 열쇠가 서비스마다 달라요', '', ('겹침을 아는 열쇠', '또 오면', '순서가 뒤집히면'), [
        ('보상', [('반납 하나, 규칙 하나', 'good'), '지급 0번', '상관없음']), ('통계', [('반납 하나', 'good'), '합계 그대로', '상관없음']),
        ('알림', [('반납 하나, 문자 종류', 'good'), '문자 안 보냄', '상관없음']), ('지도', [('자전거의 버전', 'now'), '안 바꿈', '큰 버전만 남음'])],
        '"사건 번호"만으로는 모자라요. 새 번호로 온 같은 반납이 있어요', '보상, 통계, 알림, 지도가 겹침을 아는 열쇠와 다시 올 때, 순서가 뒤집힐 때의 결과', first=90, h=44)

@figure('kf-49-5_네_번_와서_한_번_지급')
def f():
    t = log(WALK); assert '수신 기록       2건 (E1, E901)' in t and '1,200점' in t
    return steps('A:R1에 대해 네 번 왔지만, 준 것은 한 번이에요', ('온 것', '무엇과 견주나', '판정'), [
        ('E1', '처음 보는 사건, 처음 보는 반납', '지급 200점', 'good'), ('E1 또', '수신 기록에 같은 내용이 있어요', '이미 본 사건', 'rest'),
        ('E901', '처음 보는 사건. 원장에 R1이 이미 있어요', '이미 준 반납', 'rest'), ('E1, 다른 시각', '수신 기록과 번호는 같고 내용이 달라요', '충돌로 보관', 'bad')],
        '수신 2건, 지급 1건, 충돌 1건, 잔액 1,200점', '첫 E1은 지급, 같은 E1은 재독, 새 번호 E901은 같은 지급, 내용이 다른 E1은 충돌로 판정되는 네 줄', widths=(130, 340, 154))

@figure('kf-49-6_반납을_칸에_나눠_넣기')
def f():
    f = Figure('대사는 반납마다 "지금 어느 칸에 있나"를 묻는 일이에요', 330, '반납한 대여 전부를 끝남, 편지함, 읽을 차례, 격리, 모르는 것의 다섯 칸으로 나누는 그림')
    f.box(24, 74, 672, 44, '원본의 반납 전부', tone='shared')
    for i, (a, b, c, tone) in enumerate((('끝남', '결과가 있음', '볼 것 없음', 'good'), ('편지함', '아직 안 보냄', '릴레이를 봐요', 'now'), ('읽을 차례', '자리가 저장한\n위치보다 뒤', '기다리거나\n소비자를 봐요', 'now'), ('격리', '장부에 있음', '사람이 정해요', 'now'), ('모르는 것', '지나갔는데\n결과가 없음', '바로 찾아요', 'bad'))):
        x = 24 + i * 137; f.arrow(x + 62, 118, x + 62, 140, tone=tone); f.box(x, 142, 124, 62, a, sub=b, tone=tone, size=15)
        for k, l in enumerate(c.split('\n')): f.text(x + 62, 226 + k * 19, l, 13, tone, True, 'middle')
    f.note('다섯 칸을 더하면 반납의 수와 같아야 해요. 모르는 것은 늘 0이어야 해요'); return f

@figure('kf-49-7_위치를_먼저_찍어요')
def f():
    f = Figure('읽은 위치를 나중에 찍으면, 멀쩡한 것이 "모르는 것"이 돼요', 372, '결과를 먼저 묻고 위치를 나중에 물으면 그 사이 처리된 반납이 모르는 것으로 보이고, 위치를 먼저 찍으면 읽을 차례로 보이는 비교')
    for k, (name, order, tone, verdict) in enumerate((('결과 → 위치', ('R9의 결과 없음', 'R9를 지급', '위치가 R9를 지남'), 'bad', '지나갔는데 결과가 없네? → 모르는 것'), ('위치 → 결과', ('위치가 R9의 앞', 'R9를 지급', 'R9의 결과 있음'), 'good', '결과가 있으니 끝남. 없어도 읽을 차례'))):
        y = 66 + k * 124; f.panel(24, y, 672, 112, name, tone)
        for i, t in enumerate(order):
            x = 40 + i * 218; f.box(x, y + 38, 200, 34, t, tone='rest' if i == 1 else 'shared', size=14); f.arrow(x + 200, y + 55, x + 218, y + 55, tone='main') if i < 2 else None
        f.text(40, y + 96, verdict, 14, tone, True)
    f.note('앱이 일하는 중에도 맞춰 볼 수 있어요. 위치부터 찍으면 틀려도 안전한 쪽으로 틀려요'); return f

# ---- 50장 ----
@figure('kf-50-1_다섯_군데를_끊어요')
def f():
    f = Figure('어디가 끊겨도, 바로 앞 칸에 그대로 남아 있어요', 348, '편지함, 릴레이, 토픽, 보상, 원장으로 이어지는 길에서 다섯 군데를 끊었을 때 각각 남아 있는 곳')
    for i, (a, b, tone) in enumerate((('원본 DB', '편지함', 'shared'), ('릴레이', '', 'main'), ('토픽', '사본 셋', 'shared'), ('보상', '', 'main'), ('원장', '고유 키', 'shared'))):
        x = 24 + i * 138; f.box(x, 72, 120, 54, a, sub=b, tone=tone); f.arrow(x + 120, 99, x + 138, 99, tone='main') if i < 4 else None
    for i, (cut, left) in enumerate((('릴레이가 죽음', '편지함에'), ('보상이 죽음', '토픽에'), ('옛 상태가 옴', '버전이 걸러요'), ('격리도 실패', '토픽에,\n줄을 선 채로'), ('브로커가 죽음', '다른 두 대에'))):
        x = 24 + i * 138; f.box(x, 160, 120, 46, cut, tone='bad', size=14); f.arrow(x + 60, 206, x + 60, 230, tone='good'); f.box(x, 232, 120, 46, left, tone='good', size=14)
    f.note('"복구"는 남아 있는 칸에서 다시 하고, 두 번 온 것을 원장이 거르는 일이에요'); return f

@figure('kf-50-2_릴레이가_두_번_죽어요')
def f():
    twice, s = find(CUTS, r'두 번 간 반납 (\d+)건'), find(CUTS, r'다시 켜고 ([\d.]+)초 뒤 모두'); letters = find(CUTS, r'편지함에 (\d+)통')
    return race('릴레이가 죽어도 손님의 반납은 그대로 됐어요', [
        lane('손님', (0, '반납 80건 모두 성공', '손님은 아무것도 몰라요', 'good', '', 3)),
        state('편지함', (0, 1, f'{letters}통, 8초째', 'now'), (1, 2, '표시 없음', 'now'), (2, 3, '0통', 'good')),
        lane('릴레이', (0, '죽어 있음', '', None), (1, '보내고 또 죽음', '표시를 못 남김', 'bad'), (2, '다시 보냄', f'{s}초 만에 끝', 'good')),
        lane('토픽', (1, '한 번 앉음', '', 'main'), (2, f'{twice}건은 두 번 앉음', '원장이 걸러요', 'now'))],
        3, '표시는 "답을 받은 뒤"에 남겨요. 그래서 빠지지는 않고, 두 번 갈 수는 있어요', '릴레이가 8초 죽었다가 보내고 다시 죽은 뒤 세 번째에 따라잡는 순서', left=96, times=['8초', '한순간', '다시 켬'], box_h=52)

@figure('kf-50-3_자리를_이어받는_시간')
def f():
    took = int(find(CUTS, r'첫 번째 서버가 파티션을 이어받아 (\d+)초')); held = find(CUTS, r'지급 (\d+)건 \(')
    f = Figure(f'이어받는 {took}초 가운데 10초는 죽었는지 기다린 시간이에요', 336, '두 번째 보상 서버가 죽은 뒤 세션 10초를 기다리고 첫 번째 서버가 파티션을 이어받아 밀린 것을 지급하는 시간선')
    x = lambda s: 150 + s / 13 * 540
    f.text(24, 95, '두 번째 서버', 14, 'plain', True); f.text(24, 151, '첫 번째 서버', 14, 'plain', True); f.text(24, 207, '통계, 알림', 14, 'plain', True)
    f.box(x(0), 74, 66, 34, '죽음', tone='bad', size=14)
    f.empty(x(0), 130, x(10) - x(0), 34, '소식이 끊긴 지 10초가 될 때까지 기다림'); f.box(x(10), 130, x(13) - x(10), 34, '이어받아 지급', tone='good', size=14)
    f.box(x(0), 186, x(13) - x(0), 34, '아무 일 없이 계속', tone='good', size=14)
    [f.line(x(5), p, x(5), q, 'now', dashed=True) for p, q in ((108, 130), (164, 186), (220, 236))]; f.text(x(5), 250, f'5초: {held}건 "적립 대기"', 14, 'now', True, 'middle')
    f.note('session.timeout.ms를 줄이면 빨라지지만, 잠깐 멈칫한 서버도 쫓겨나요'); return f

@figure('kf-50-4_마지막에_온_것과_가장_큰_버전')
def f():
    n, wrong = find(CUTS, r'옛 상태 ([\d,]+)건'), find(CUTS, r'틀렸을 자전거 (\d+)대')
    f = Figure(f'옛 상태 {n}건이 뒤섞여 와도 지도는 그대로예요', 330, '버전 8이 9 뒤에 늦게 왔을 때 마지막에 온 것으로 덮는 방법과 큰 버전만 남기는 방법의 결과 비교')
    for k, (name, last, tone, result) in enumerate((('마지막에 온 것으로 덮기', '버전 8, 타는 중', 'bad', f'자전거 {wrong}대가 틀려요'), ('버전이 클 때만 바꾸기', '버전 9, 빌릴 수 있음', 'good', '틀린 자전거 0대'))):
        y = 90 + k * 92; f.text(24, y - 8, name, 15, 'plain', True)
        f.box(24, y, 112, 48, '지금 9', tone='shared'); f.arrow(136, y + 24, 170, y + 24, tone='main'); f.box(170, y, 128, 48, '늦게 온 8', tone='now'); f.arrow(298, y + 24, 332, y + 24, tone='main')
        f.box(332, y, 174, 48, last, tone=tone, size=14); f.text(522, y + 30, result, 14, tone, True, room=174)
    f.note('"언제 왔나"가 아니라 "원본의 몇 번째 상태인가"를 봐요'); return f

@figure('kf-50-5_격리도_안_되면_줄을_세워요')
def f():
    held = find(CUTS, r'아직 없는 지급\s+(\d+)건'); s = find(CUTS, r'고치고 (\d+)초 뒤')
    f = Figure('격리할 곳이 없으면 넘기지 않고 멈춰요', 348, '규칙이 없는 C:R1을 격리 토픽이 받지 않아 같은 파티션의 뒤 레코드가 기다리다가 격리 토픽을 고친 뒤 풀리는 그림')
    for k, (name, items, right, tone) in enumerate((('격리 토픽이\n고장', (('C:R1', 'bad'),) + (('A', 'now'),) * 4, f'{held}건이 뒤에서 기다려요', 'bad'), ('고친 뒤', (('빠짐', 'rest'),) + (('A', 'good'),) * 4, f'{s}초 만에 모두 지급', 'good'))):
        y = 84 + k * 96; a, *b = name.split('\n'); f.text(24, y + (22 if b else 32), a, 15, 'plain', True)
        if b: f.text(24, y + 44, b[0], 15, 'plain', True)
        for i, (t, c) in enumerate(items): f.box(128 + i * 70, y, 64, 52, t, tone=c, size=14)
        f.text(494, y + 32, right, 14, tone, True)
    f.arrow(160, 138, 160, 176, tone='good'); f.text(172, 162, '한 건만 격리 장부로', 14, 'good', True)
    f.note('넘겼다면 C:R1은 아무 데도 안 남아요. 기다리면 고친 뒤에 저절로 풀려요'); return f

@figure('kf-50-6_브로커_한_대가_죽은_12초')
def f():
    w = find(CUTS, r'가장 오래 기다린 시간 ([\d.]+)초'); back = find(CUTS, r'다시 켜고 ([\d.]+)초 뒤 ISR')
    return race(f'세 대 가운데 한 대가 죽으면, 편지가 최대 {w}초 기다려요', [
        lane('1번 브로커', (0, '죽음', '', 'bad'), (1, '', '', None), (2, '다시 켬', f'{back}초 뒤 사본 3벌', 'good')),
        lane('컨트롤러', (0, '소식을 기다림', '9초까지', None), (1, '새 리더를 정함', '', 'good')),
        lane('릴레이', (0, '다시 보내며 기다림', '1번이 리더인 파티션', 'now'), (1, '새 리더에게 보냄', '', 'good'), (2, '평소대로', '', 'good')),
        lane('손님', (0, '반납은 계속 성공', '', 'good', '', 3))],
        3, 'broker.session.timeout.ms의 기본값 9초가 대부분이에요', '브로커 한 대가 죽은 뒤 컨트롤러가 9초쯤 기다려 새 리더를 정하고 릴레이가 이어 보내는 순서', left=112, times=['0~9초', '그 뒤', '다시 켠 뒤'], box_h=50)

@figure('kf-50-7_끊긴_곳마다_늦어진_시간')
def f():
    a, b, d, e = float(find(CUTS, r'다시 켜고 ([\d.]+)초 뒤 모두')), float(find(CUTS, r'이어받아 (\d+)초')), float(find(CUTS, r'고치고 (\d+)초 뒤')), float(find(CUTS, r'가장 오래 기다린 시간 ([\d.]+)초'))
    return hbars('손님의 반납은 한 번도 실패하지 않았고, 늦어진 것만 달라요', [
        ('릴레이가 죽음', 8 + a, 'now', f'8초 + 다시 켜고 {a:g}초'), ('보상이 죽음', b, 'now', f'{b:g}초'), ('옛 상태가 옴', 0, 'good', '늦어진 것 없음'), ('격리도 실패', 8 + d, 'now', f'8초 + 고치고 {d:g}초'), ('브로커가 죽음', e, 'now', f'{e:g}초')],
        '다섯 고장마다 점수가 늦어진 시간의 막대', '8초는 이 실습이 일부러 기다린 시간이에요. 실제로는 사람이 알아채는 시간이에요', left=150, right=200)

@figure('kf-50-8_멀쩡한_반납이_격리돼요')
def f():
    n = find(AWAY, r'격리된 멀쩡한 반납\s+(\d+)건')
    return race('레코드가 멀쩡하면, 옮기지 말고 기다려요', [
        lane('보상의 DB', (0, '못 들어가요', '40초', 'bad', '', 2), (2, '다시 열림', '', 'good')),
        lane('늘 격리', (0, '한 건을 옮김', '네 번 실패', 'bad'), (1, '다음 것도 옮김', f'모두 {n}건', 'bad'), (2, '사람이 누름', f'{n}번', 'now')),
        lane('기다림', (0, '한 건에서 멈춤', '1초마다 다시', 'now', '', 2), (2, '저절로 모두 지급', '', 'good'))],
        3, '뒤의 반납이 줄을 서는 것은 두 방법이 같아요', '보상 서비스가 40초 동안 DB에 못 들어갈 때 세 번 더 하고 격리하는 방법과 기다리는 방법의 결과 비교', left=128, times=['처음', '그동안', '다시 연 뒤'], box_h=52)

# ---- 51장 ----
@figure('kf-51-1_세_가지를_물어요')
def f():
    f = Figure('셋 다 "네"일 때만 Kafka를 들여와요', 386, '손님 앞에서 끝낼 일인지, 받는 쪽이 여럿이고 저마다 다시 읽는지, 돌볼 사람이 있는지를 차례로 물어 직접 호출, DB 작업 테이블, Redis Streams, Kafka로 가르는 그림')
    for i, (q, no, sub) in enumerate((('나중에 해도 되나요?', '그 자리에서 해요', '같은 DB거나, 직접 불러요'), ('받는 쪽이 여럿이고, 저마다\n지난 것을 다시 읽나요?', 'DB 작업 테이블', '이미 쓰는 DB로 충분해요'), ('밤에도 돌볼 사람과\n연습할 시간이 있나요?', '관리형, 또는 더 작은 도구', 'Redis를 이미 돌보면 Streams도'))):
        y = 66 + i * 84; f.box(24, y, 268, 58, q, tone='main'); f.arrow(292, y + 29, 384, y + 29, '아니요', tone='now'); f.box(384, y, 312, 58, no, sub=sub, tone='now')
        f.arrow(158, y + 58, 158, y + 84, '네', tone='good')
    f.box(24, 318, 268, 46, 'Kafka', tone='good', size=17); f.text(312, 346, '도구가 아니라 요구가 먼저예요', 15, 'plain', True); return f

@figure('kf-51-2_같은_요구_네_가지_답')
def f():
    d = {r[0]: r[1:] for r in cells('java/FourTools')}; rows = []
    for n in ('직접 부르기', 'DB 작업 테이블', 'Redis Streams', 'Kafka'):
        half, p99, other, lost, late = d[n]; rows.append((n, [G('손님이 기다림') if False else ('부르는 동안', 'now') if n == '직접 부르기' else G(half), G('없음') if lost == '0건' else X(lost + ' 빠짐'), G('다 읽음') if late != '0건' else X('못 읽음')]))
    return matrix('지급의 빠르기는 비슷하고, 갈리는 곳은 따로 있어요', '반납 1,800건', ('지급까지(중앙값)', '3초 멈춘 뒤 빠진 지급', '나중에 온 서비스'), rows,
        '첫째 칸만 보고 고르면 어느 것이나 돼요', '직접 부르기, DB 작업 테이블, Redis Streams, Kafka에서 지급까지 걸린 시간, 빠진 지급, 나중에 온 서비스가 지난 반납을 읽었는지', first=140, h=44)

@figure('kf-51-3_받는_서비스가_늘면')
def f():
    rows = cells('java/MoreServices'); n = lambda s: float(s.replace('MB', '').replace('개', ''))
    d = {k: [(n(r[1]), round(n(r[2]) + n(r[3]), 1)) for r in rows if r[0] == k] for k in ('DB 작업 테이블', '편지함과 Kafka')}; assert d['DB 작업 테이블'][0][1] < d['편지함과 Kafka'][0][1]
    f = Figure('받는 서비스가 하나면 DB 작업 테이블이, 셋부터는 Kafka가 덜 써요', 384, '받는 서비스가 1개, 3개, 10개일 때 원본 DB가 쓴 양이 작업 테이블은 늘고 편지함과 Kafka는 그대로인 꺾은선')
    x = lambda v: 120 + (v - 1) / 9 * 440; y = lambda v: 296 - v / 16 * 210
    for v in (0, 5, 10, 15): f.line(84, y(v), 570, y(v), 'rest', width=1); f.text(76, y(v) + 5, f'{v}MB', 13, 'rest', anchor='end')
    for name, tone in (('DB 작업 테이블', 'bad'), ('편지함과 Kafka', 'good')):
        p = d[name]; f.shapes.append('<path d="M' + ' L'.join(f'{x(a):.1f} {y(b):.1f}' for a, b in p) + f'" fill="none" stroke="{TONES[tone][0]}" stroke-width="2.5"/>')
        for i, (a, b) in enumerate(p):
            f.shapes.append(f'<circle cx="{x(a):.1f}" cy="{y(b):.1f}" r="5" fill="{TONES[tone][0]}"/>')
            if i or name != 'DB 작업 테이블': f.text(x(a) + (0 if i < 2 else 12), y(b) + (-12 if i < 2 and name == 'DB 작업 테이블' or not i else 24 if i < 2 else 5), f'{b:g}MB', 14, tone, True, 'middle' if i < 2 else 'start')
            else: f.text(x(a), y(b) + 22, f'{b:g}MB', 14, tone, True, 'middle')
    f.text(x(6.4), y(11.2), 'DB 작업 테이블', 15, 'bad', True, 'end'); f.text(x(6.4), y(3.2) + 24, '편지함과 Kafka', 15, 'good', True, 'middle')
    for v in (1, 3, 10): f.text(x(v), 316, f'{v}개', 14, 'rest', anchor='middle')
    f.note('원본 DB가 쓴 양이에요. Kafka에는 따로 0.4MB가 쌓였어요(사본 하나일 때)'); return f

@figure('kf-51-4_10만_건을_지우지_않고_두면')
def f():
    d = {r[0]: (r[1], float(r[2][:-2])) for r in cells('java/KeepCost', 2)}
    return hbars('같은 10만 건이라도 자리의 값이 달라요', [(k, v[1], 'bad' if v[0] == '메모리' else 'main', f'{v[1]:g}MB ({v[0]})') for k, v in d.items()],
        '반납 10만 건을 DB 표, Redis Streams, Kafka에 보관했을 때의 크기', '메모리 1GB는 디스크 1GB보다 훨씬 비싸요. Kafka에는 사본의 수를 곱해요', left=180, right=140)

@figure('kf-51-5_새로_돌볼_것')
def f():
    y, n = ('늘어남', 'now'), N('그대로')
    return matrix('도구가 해 주는 만큼, 돌볼 것이 늘어요', '우리 팀에 새로 생기는 것', ('직접 부르기', 'DB 작업 테이블', 'Redis Streams', 'Kafka'), [
        ('켜 둘 서버', [n, n, N('이미 쓰면 0'), ('3대부터', 'bad')]), ('우리가 짤 프로그램', [N('재시도'), ('일꾼', 'now'), ('릴레이, 일꾼', 'now'), ('릴레이, 일꾼, 창구', 'bad')]),
        ('지켜볼 숫자', [N('응답 시간'), ('남은 일의 나이', 'now'), ('못 끝낸 목록', 'now'), ('밀린 양, ISR, 나이', 'bad')]), ('연습할 고장', [N('상대가 꺼짐'), ('일꾼이 죽음', 'now'), ('메모리, 장애 조치', 'now'), ('50장의 다섯 가지', 'bad')])],
        '이 줄들은 잰 값이 아니라 이 책에서 실제로 만든 것을 센 거예요', '직접 부르기, DB 작업 테이블, Redis Streams, Kafka에서 켤 서버, 짤 프로그램, 볼 숫자, 연습할 고장의 비교', first=150, h=42)

@figure('kf-51-6_바꿀_때가_오면')
def f():
    f = Figure('작게 시작하고, 바꿀 조건을 미리 적어 둬요', 330, '직접 부르기에서 DB 작업 테이블, Kafka로 옮겨 가는 조건과 어느 단계에서도 그대로 두는 편지함과 고유 키')
    for i, (a, b, tone) in enumerate((('직접 부르기', '받는 곳 하나, 잃어도 됨', 'rest'), ('DB 작업 테이블', '받는 곳 두셋, 지난 것은 안 읽음', 'main'), ('Kafka', '받는 곳 여럿, 다시 읽음', 'good'))):
        x = 24 + i * 236; f.box(x, 84, 200, 66, a, sub=b, tone=tone, size=16)
        if i < 2: f.arrow(x + 200, 117, x + 236, 117, tone='main')
    f.text(242, 176, '하나라도 잃으면 안 될 때', 14, 'now', True, 'middle'); f.text(478, 176, '셋째 서비스가 지난 것을 물을 때', 14, 'now', True, 'middle')
    f.box(24, 200, 672, 52, '반납과 함께 적기, 업무의 고유 키, 원본과 맞춰 보기', sub='', tone='shared', size=15)
    f.note('아래 셋은 어느 도구에서도 버리지 않아요. 그래서 도구를 바꿔도 다시 짜지 않아요'); return f
