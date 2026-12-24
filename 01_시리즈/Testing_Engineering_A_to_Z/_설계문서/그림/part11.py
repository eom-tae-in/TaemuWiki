"""11부(40~43장)의 그림. 값은 _실습/기록/의 40-*, 41-*, 42-*, 43-*과 _실습/ci/plan/의 추적표에서 읽어요."""
import re

from te_fig import ROOT, TONES, Figure, bar, figure, mark, matrix, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
def rows_of(name): return [l.split(',') for l in (ROOT / '_실습' / 'ci' / 'plan' / f'{name}.csv').read_text(encoding='utf-8').splitlines() if l and l[0] != '#']

G, X, N, W, M = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now'), lambda t: (t, 'main')

MATRIX = [l.split(', ') for l in log('backend/43-matrix').splitlines() if ', ' in l]

# ---- 40장 ----
@figure('te-40-1_요구에서_한계까지')
def f():
    assert '3:-200 4:-200' in log('backend/41-journey')
    f = Figure('요구 한 줄이 증거와 한계까지 이어져야 해요', 306, '늦게 온 반납은 돌려준다는 요구가 위험, 시나리오, 테스트, 증거, 남은 한계로 이어지는 여섯 칸')
    cells = (('요구', '늦게 온 반납은', '돌려줘요', 'main'), ('위험', '더 받고', '안 돌려줌', 'bad'), ('시나리오', '10:31에 정산', '반납은 10:15:37', 'plain'),
             ('테스트', 'FeeDeskTests', '진짜 MySQL', 'plain'), ('증거', '보정 두 줄', '낼 돈 400원', 'good'), ('한계', '통지가 끝내', '안 오면 몰라요', 'now'))
    for i, (h, a, b, t) in enumerate(cells):
        x, y = 24 + i % 3 * 236, 78 + i // 3 * 116
        f.text(x, y - 8, h, 14, t if t != 'plain' else 'rest', True); f.box(x, y, 200, 66, a, sub=b, tone=t, size=15)
        if i % 3 < 2: f.arrow(x + 200, y + 33, x + 236, y + 33)
    f.shapes.append('<path d="M596 144V160H124V176" fill="none" stroke="#868E96" stroke-width="1.5"/>'); f.arrow(124, 170, 124, 178)
    f.text(24, 288, '한 칸이라도 비면 그 요구는 아직 확인되지 않았어요.', 14, 'plain', True)
    return f

@figure('te-40-2_이음새마다_묻기')
def f():
    return matrix('이음새마다 같은 네 가지를 물어요', '이음새', ('또 오면?', '답이 없으면?', '늦게 오면?', '함께 오면?'), [
        ('승인 요청', [M('같은 승인'), M('같은 키로 다시'), N('화면만 낡음'), M('한 명만')]),
        ('자물쇠 명령', [M('안 열어야 함'), M('번호로 물음'), M('모름으로 둠'), N('승인이 하나뿐')]),
        ('반납 통지', [M('한 번만 끝냄'), W('무엇도 모름'), M('보정'), M('부과 한 번')]),
        ('보상 이벤트', [M('대여마다 한 번'), M('다시 보냄'), N('늦게 줌'), M('한 번만')])],
        '', '승인, 자물쇠, 반납, 보상의 네 이음새에 중복, 무응답, 지연, 동시를 물었을 때 약속한 답', h=44, first=112)

@figure('te-40-3_처음_쓴_추적표')
def f():
    needs, first = rows_of('requirements'), rows_of('first'); cols = ('계산만', '대역', '진짜 DB', '앱과 HTTP')
    short = dict(Q1='한 대는 한 명', Q2='같은 요청, 같은 승인', Q3='다른 지역은 그대로', Q4='문은 한 번만', Q5='시작한 10분마다', Q6='늦은 반납은 돌려줌', Q7='구간마다 한 번', Q8='보상은 한 번', Q9='목록은 5분 늦어도 됨')
    where = lambda s: 3 if '앱' in s else cols.index(s)
    f = Figure('초록색 열한 줄에 살펴볼 곳이 네 개예요', 404, '아홉 요구와 네 실행 범위의 표. 다른 지역과 늦은 반납에는 시험이 없고, 요금 계산에는 같은 범위의 시험이 셋이며, 한 줄은 없는 테스트를 가리킴')
    for i, c in enumerate(cols): f.text(292 + i * 108, 76, c, 13, 'rest', True, 'middle')
    for r, (q, _, risk) in enumerate(needs):
        y = 86 + r * 33; mine = [l for l in first if l[0] == q]
        f.text(24, y + 19, short[q], 14, 'bad' if not mine else 'plain', True)
        if not mine: f.empty(242, y, 424, 26, '시험이 없음'); continue
        for i in range(4):
            here = [l for l in mine if where(l[2]) == i]; gone = any('FeeOverHttp' in l[3] for l in here)
            x = 242 + i * 108
            if gone: f.box(x, y, 100, 26, '없는 테스트', tone='bad', size=13)
            elif len(here) > 1: f.box(x, y, 100, 26, f'{len(here)}번 겹침', tone='now', size=13)
            elif here: f.box(x, y, 100, 26, '✓', tone='good', size=14)
            else: f.box(x, y, 100, 26, '', tone='rest')
    return f

@figure('te-40-4_같은_이름_다른_범위')
def f():
    f = Figure('시나리오는 같아도 지나가는 곳이 달라요', 236, '답을 잃음이라는 같은 시나리오에서 대역은 순서만 지나고, 앱과 HTTP는 끊긴 연결과 DB까지 지나는 두 줄')
    for y, name, cells in ((72, '대역', ((190, 130, '순서', 'good'), (336, 170, '끊긴 연결', None), (522, 174, 'DB에 적기', None))), (142, '앱과 HTTP', ((190, 130, '순서', 'good'), (336, 170, '끊긴 연결', 'good'), (522, 174, 'DB에 적기', 'good')))):
        f.text(24, y + 22, name, 15, 'plain', True); f.text(24, y + 41, '1초' if name == '대역' else '십여 초', 13, 'rest')
        for x, w, t, tone in cells:
            if tone: f.box(x, y, w, 50, '✓ ' + t, tone=tone, size=14)
            else: f.empty(x, y, w, 50, '안 지나감')
    f.text(24, 222, '실패했을 때 어디인지는 좁은 쪽이 빨리 알려 줘요.', 14, 'plain', True)
    return f

@figure('te-40-5_이름만_보는_검사')
def f():
    v = {r[0]: r[MATRIX[0].index('지역')] for r in MATRIX[1:]}; assert (v['ReturnDeskTests'], v['JourneyTests']) == ('잡음', '놓침')
    f = Figure('이름을 적은 것과 잡는 것은 달라요', 212, '다른 지역은 그대로라는 요구에 반납 테스트를 적어도 여정 테스트를 적어도 표 검사는 통과하지만 결함을 심으면 반납 테스트만 실패하는 비교')
    for x, t in ((24, '표에 적은 것'), (268, '표 검사'), (512, '지역을 안 보게 하면')): f.text(x, 68, t, 13, 'rest')
    for y, n, last in ((78, 'ReturnDeskTests', ('빨간색, 잡음', 'good')), (140, 'JourneyTests', ('초록색, 놓침', 'bad'))):
        f.box(24, y, 200, 48, n, tone='main', size=14); f.arrow(224, y + 24, 268, y + 24); f.box(268, y, 200, 48, '살펴볼 곳 0개', tone='rest', size=14)
        f.arrow(468, y + 24, 512, y + 24, tone=last[1]); f.box(512, y, 184, 48, last[0], tone=last[1], size=14)
    return f

# ---- 41장 ----
@figure('te-41-1_길은_달라도_끝은_같다')
def f():
    a = log('backend/41-journey'); assert a.count('점수 1200, 자전거 AVAILABLE 9') == 2
    f = Figure('길은 달라도 끝은 같아야 해요', 292, '정상 여정은 승인, 열림, 부과 두 번, 보상 한 번이고 복구 여정은 답을 잃고 다시 묻고 부과 네 번에 보정 두 번을 거쳐 같은 끝에 닿는 그림')
    for y, name, t, cells in ((78, '정상', 'good', ('승인', '문 열림', '2구간', '보상')), (174, '복구', 'now', ('답 잃고 다시', '물어서 앎', '4구간 받고\n2구간 돌려줌', '두 번 와도'))):
        f.text(24, y + 32, name, 15, t, True)
        for i, c in enumerate(cells):
            x = 74 + i * 116; two = c.split('\n')
            f.box(x, y, 104, 54, two[0], sub=two[1] if len(two) > 1 else '', tone=t, size=13)
            f.arrow(x + 104, y + 27, x + 116 if i < 3 else 546, y + 27 if i < 3 else (124 if y < 100 else 182), tone=t)
    f.box(546, 100, 150, 108, '400원', sub='보상 200점 한 번', tone='main', size=19)
    f.text(24, 268, '끝만 보지 않고 지나온 기록도 함께 확인해요.', 14, 'plain', True)
    return f

@figure('te-41-2_이은_것과_대신한_것')
def f():
    f = Figure('초록은 진짜, 노란색은 대신한 것이에요', 330, '테스트가 진짜 HTTP로 앱을 부르고 앱은 진짜 MySQL에 적으며, 자물쇠는 모형 서버, 정산 시각과 스케줄러와 Kafka와 반납 통지의 인증은 대신한 그림')
    f.box(24, 126, 110, 60, '테스트', sub='손님 역할', tone='plain', size=15); f.arrow(134, 156, 214, 156, tone='good'); f.text(174, 148, 'HTTP', 13, 'good', True, 'middle')
    f.box(214, 104, 210, 104, '앱 전체', sub='톰캣, 서비스, 트랜잭션', tone='good', size=16)
    f.arrow(424, 132, 504, 104, tone='good'); f.box(504, 74, 192, 56, 'MySQL 8.4', sub='컨테이너', tone='good', size=15)
    f.arrow(424, 180, 504, 200, tone='good'); f.text(462, 214, 'HTTP', 13, 'good', True, 'middle'); f.box(504, 176, 192, 56, '모형 자물쇠', sub='움직인 횟수를 셈', tone='now', size=15)
    f.text(24, 254, '대신한 것', 13, 'rest', True)
    for i, (a, b) in enumerate((('시계', '손으로 돌림'), ('스케줄러', '테스트가 부름'), ('Kafka', '바로 부름'), ('반납 통지', '손님 토큰'))):
        f.box(24 + i * 170, 264, 160, 50, a, sub=b, tone='now', size=14)
    return f

@figure('te-41-3_같은_돈_다른_기록')
def f():
    a = log('backend/41-journey'); assert '부과 1:200 2:200 / 보정 없음' in a and '보정 3:-200 4:-200' in a
    f = Figure('합은 같은 400원, 기록은 달라요', 262, '정상 여정의 원장은 부과 두 줄 400원이고 복구 여정의 원장은 부과 네 줄 800원과 보정 두 줄 마이너스 400원')
    for x, name, n, back in ((24, '정상 여정', 2, ()), (376, '복구 여정', 4, (3, 4))):
        f.text(x, 74, name, 15, 'plain', True)
        for i in range(4):
            bx = x + i * 80
            if i < n: f.box(bx, 86, 72, 44, '+200', sub=f'{i + 1}구간', tone='main', size=14)
            else: f.empty(bx, 86, 72, 44, '')
            if i + 1 in back: f.box(bx, 138, 72, 44, '-200', sub='보정', tone='good', size=14)
        f.text(x + 312, 216, '= 400원', 18, 'main', True, 'end')
    f.line(360, 64, 360, 222, 'rest')
    f.text(24, 248, '합계만 견주면 두 기록을 구별할 수 없어요.', 14, 'plain', True)
    return f

@figure('te-41-4_모르면_묻는다')
def f():
    assert '문 보냄 1, 물음 1, 움직임 1' in log('backend/41-journey')
    f = Figure('답을 잃으면 또 열지 않고 물어요', 284, '앱이 D1 열기를 보내고 문이 열린 뒤 답이 끊기자, 같은 번호 D1로 물어 열렸다는 답을 받는 순서')
    f.box(24, 62, 130, 36, '앱', tone='main', size=15); f.box(566, 62, 130, 36, '자물쇠', tone='now', size=15)
    for x in (89, 631): f.line(x, 98, x, 236, 'rest')
    f.arrow(89, 124, 631, 124, tone='main'); f.text(110, 117, 'D1 열어 줘', 14, 'main', True); f.box(574, 132, 114, 28, '문이 열림', tone='good', size=13)
    f.line(631, 176, 380, 176, 'bad', dashed=True); mark(f, 352, 181, False, ''); f.text(400, 169, '답이 끊김', 14, 'bad', True)
    f.arrow(89, 204, 631, 204, tone='main'); f.text(110, 197, 'D1 열렸어?', 14, 'main', True)
    f.arrow(631, 232, 89, 232, tone='good'); f.text(560, 225, '09:00:37에 열렸어', 14, 'good', True, 'end')
    f.text(24, 270, '보냄 1번, 물음 1번, 움직임 1번', 14, 'plain', True)
    return f

NAMES = dict(정각='정각에 한 구간 더', 실행번호='다시 돌리면 또 부과', 구간빠짐='쉬면 구간이 빔', 또보냄='답이 없으면 또 엶', 또지급='이벤트마다 보상', 지역='다른 지역을 바꿈')
KO = dict(FeeRuleTests='요금 식', UnlockDeskTests='자물쇠 순서', FeeDeskTests='원장', ReturnDeskTests='반납', RewardOnceTests='보상', JourneyTests='여정')
@figure('te-41-5_여정이_놓친_결함')
def f():
    head, table_ = MATRIX[0][2:], {r[0]: r[2:] for r in MATRIX[1:]}
    who = {d: next(t for t in table_ if t != 'JourneyTests' and table_[t][i] == '잡음') for i, d in enumerate(head)}
    assert [d for d, v in zip(head, table_['JourneyTests']) if v == '놓침'] == ['정각', '지역']
    return matrix('여정 둘이 모두 통과해도 결함 둘은 그대로예요', '심은 결함', ('여정', '잡는 작은 것'), [(NAMES[d], [G('잡음') if v == '잡음' else X('놓침'), M(KO[who[d]])]) for d, v in zip(head, table_['JourneyTests'])], '', '여섯 결함을 여정 테스트가 잡았는지와 그 결함을 잡는 작은 테스트의 이름', h=34, first=210)

# ---- 42장 ----
@figure('te-42-1_사고를_테스트로')
def f():
    f = Figure('고치기 전에 먼저 실패를 만들어요', 286, '문의, 가장 작은 재현, 실패 확인, 고침, 피해 찾기, 보정의 여섯 걸음')
    cells = (('문의', '금액이 이상해요', 'plain'), ('가장 작은 재현', '대여 하나, 시각 둘', 'main'), ('빨간색', '문의와 같은 까닭으로', 'bad'), ('초록색', '고친 코드로', 'good'), ('피해 찾기', '지난 대여를 모두', 'main'), ('보정', '지우지 않고 더함', 'good'))
    for i, (h, s, t) in enumerate(cells):
        x, y = 24 + i % 3 * 236, 74 + i // 3 * 96
        f.box(x, y, 200, 62, h, sub=s, tone=t, size=16)
        if i % 3 < 2: f.arrow(x + 200, y + 31, x + 236, y + 31)
    f.shapes.append('<path d="M596 136V153H124V166" fill="none" stroke="#868E96" stroke-width="1.5"/>'); f.arrow(124, 160, 124, 169)
    f.text(24, 268, '초록색에서 멈추면 이미 더 낸 손님은 그대로 남아요.', 14, 'plain', True)
    return f

@figure('te-42-2_정확히_600초')
def f():
    a = log('backend/42-round'); assert '10:10:37에 보면 1구간' in a and 'expected: <1> but was: <2>' in a
    f = Figure('여정의 시각에서는 두 식의 답이 같아요', 226, '무료가 끝난 뒤 600초, 900초, 1823초에서 바른 식은 1, 2, 4구간이고 틀린 식은 2, 2, 4구간')
    f.text(24, 74, '무료가 끝난 뒤', 13, 'rest')
    for i, (s, t, good, bad) in enumerate((('600초', '사건', 1, 2), ('900초', '정상 여정', 2, 2), ('1,823초', '복구 여정', 4, 4))):
        x = 172 + i * 178; diff = good != bad
        f.text(x + 80, 66, s, 15, 'bad' if diff else 'plain', True, 'middle'); f.text(x + 80, 84, t, 13, 'rest', False, 'middle')
        f.box(x, 96, 160, 40, f'{good}구간', tone='good', size=15); f.box(x, 144, 160, 40, f'{bad}구간', tone='bad' if diff else 'rest', size=15)
    f.text(24, 121, '바른 식', 14, 'good', True); f.text(24, 169, '틀린 식', 14, 'bad', True)
    f.text(24, 212, '여정을 백 번 돌려도 이 결함은 안 보여요.', 14, 'plain', True)
    return f

@figure('te-42-3_유일_키에_든_실행_번호')
def f():
    assert '부과 ==> expected: <1:200> but was: <1:200 1:200>' in log('backend/42-run')
    f = Figure('실행 번호가 키에 들면 다시 돌릴 때마다 새 줄이에요', 236, '왼쪽 표는 실행 번호가 유일 키에 들어 1구간이 두 줄이고, 오른쪽 표는 대여와 구간만 키라서 두 번째가 들어가지 않음')
    y = table(f, 24, 94, (('대여', 70), ('구간', 60), ('실행 번호', 110), ('원', 66)), [('R1', '1', 'run-1', '200'), ('R1', '1', 'run-2', '200')], '키: 대여, 구간, 실행 번호', 'bad', {1: 'bad'}, h=34)
    y = table(f, 400, 94, (('대여', 80), ('구간', 80), ('원', 100)), [('R1', '1', '200'), (None, None, None)], '키: 대여, 구간', 'good', {0: 'good'}, h=34)
    f.text(530, 212, '두 번째는 못 들어감', 14, 'good', True, 'middle'); f.text(177, 212, '400원을 받음', 14, 'bad', True, 'middle')
    return f

@figure('te-42-4_어디서_끊겼나')
def f():
    m = re.search(r'\[표시먼저\]\n죽은 직후: \[A/R1 적음 (\d), 보냄 표시 (\d), 지급 (\d)\]', log('backend/42-missed')); assert m.groups() == ('1', '1', '0')
    f = Figure('자리마다 세면 끊긴 곳이 보여요', 208, '반납 1, 이벤트 적음 1, 보냄 표시 1, 지급 0으로 이어지는 네 칸. 보냄 표시와 지급 사이가 끊김')
    for i, (n, v) in enumerate((('반납', '1'), ('이벤트 적음', m[1]), ('보냄 표시', m[2]), ('지급', m[3]))):
        x = 24 + i * 178; bad = v == '0'
        f.box(x, 72, 138, 70, v, sub=n, tone='bad' if bad else 'good', size=22)
        if i < 3: f.arrow(x + 138, 107, x + 178, 107, tone='bad' if i == 2 else 'rest', dashed=i == 2)
    f.text(24, 180, '표시를 먼저 하고 지급하기 전에 작업자가 죽었어요.', 14, 'plain', True)
    return f

@figure('te-42-5_틀린_줄은_두고_더한다')
def f():
    assert '✓ 고친_코드로_다시_정산하면_더_받은_만큼_돌려준다' in log('backend/42-audit')
    f = Figure('틀린 줄은 두고, 돌려준 줄을 더해요', 226, '1구간 200원과 잘못 적힌 2구간 200원이 있는 원장에 2구간 보정 마이너스 200원을 더해 200원이 되는 그림')
    for x, name, back in ((24, '고치기 전', False), (392, '보정한 뒤', True)):
        f.text(x, 74, name, 14, 'plain', True); f.box(x, 86, 92, 48, '+200', sub='1구간', tone='good', size=15); f.box(x + 100, 86, 92, 48, '+200', sub='2구간', tone='bad', size=15)
        if back: f.box(x + 200, 86, 104, 48, '-200', sub='2구간 보정', tone='good', size=15)
        f.text(x, 166, '= 200원' if back else '= 400원', 17, 'good' if back else 'bad', True)
    f.arrow(262, 110, 376, 110); f.text(319, 100, '다시 정산', 13, 'rest', True, 'middle')
    f.text(24, 206, '지우면 왜 200원을 돌려줬는지 아무도 설명하지 못해요.', 14, 'plain', True)
    return f

# ---- 43장 ----
@figure('te-43-1_다섯_가지_물음')
def f():
    f = Figure('전략은 도구 이름이 아니라 다섯 물음의 답이에요', 300, '무엇을 지키나, 어떻게 틀릴까, 어디까지 돌려야 보이나, 이 테스트가 정말 잡나, 지금 내보내도 되나의 다섯 물음과 이 책의 답')
    for i, (q, a, t) in enumerate((('무엇을 지키나요?', '시작한 10분마다 200원, 한 번만', 'main'), ('어떻게 틀릴까요?', '정각에 더 받기, 두 번 받기', 'bad'), ('어디까지 돌려야 보이나요?', '식은 계산만, 두 번은 진짜 DB', 'main'), ('정말 잡나요?', '결함을 심으면 빨간색', 'good'), ('내보내도 되나요?', '빈 증거와 모름이 없을 때', 'now'))):
        y = 62 + i * 46
        f.text(24, y + 24, q, 15, 'plain', True); f.box(276, y, 420, 38, a, tone=t, size=14)
    return f

@figure('te-43-2_누가_무엇을_잡나')
def f():
    head = MATRIX[0][2:]; short = dict(정각='정각', 실행번호='또 부과', 구간빠짐='구간 빔', 또보냄='또 엶', 또지급='또 지급', 지역='지역')
    ko = KO
    return matrix('느린 테스트가 다 잡아 주지는 않아요', '', tuple(short[d] for d in head), [((ko[r[0]], f'{r[1]}초'), [G('잡음') if v == '잡음' else N('') for v in r[2:]]) for r in MATRIX[1:]], '', '여섯 테스트가 여섯 결함 가운데 무엇을 잡았는지와 혼자 돌 때 걸린 시간', h=42, first=104)

@figure('te-43-3_시간은_준비에_쓰인다')
def f():
    each = [(r[0], int(r[1])) for r in MATRIX[1:]]; one = int(re.search(r'돌리면 (\d+)초', log('backend/43-matrix')).group(1)); all_ = sum(s for _, s in each)
    f = Figure('시간은 대부분 켜는 데 쓰여요', 208, f'여섯 테스트를 따로 켜면 {all_}초, 한 번 켜서 이어 돌리면 {one}초')
    k = 560 / all_; x = 24
    f.text(24, 72, '하나씩 따로 켜기', 14, 'plain', True)
    for n, s in each: f.box(x, 82, max(4, s * k - 3), 34, '' if s < 5 else f'{s}초', tone='now' if s > 5 else 'good', size=13); x += s * k
    f.text(x + 10, 105, f'{all_}초', 17, 'now', True)
    f.text(24, 146, '한 번 켜서 이어 돌리기', 14, 'plain', True); f.box(24, 156, one * k, 34, '', tone='good'); f.text(24 + one * k + 10, 179, f'{one}초, 여섯을 모두', 17, 'good', True)
    return f

@figure('te-43-4_다른_업무로_옮기기')
def f():
    return matrix('업무가 바뀌어도 물음은 같아요', '', ('자전거 대여', '좌석 예약', '쿠폰', '포인트'), [
        ('하나만', [N('한 대에 한 명'), M('한 자리에 한 명'), M('한도만큼'), M('잔액까지만')]),
        ('또 오면', [N('같은 승인'), M('같은 예약'), M('한 사람 한 장'), M('한 번만 차감')]),
        ('경계', [N('정확히 600초'), M('정확히 5분'), M('만료일 자정'), M('딱 0점')]),
        ('두 기록', [N('원장과 지갑'), M('좌석과 결제'), M('발급과 사용'), M('거래와 잔액')])],
        '', '자전거 대여의 네 가지 위험을 좌석 예약, 쿠폰, 포인트로 옮긴 표', h=44, first=84)
