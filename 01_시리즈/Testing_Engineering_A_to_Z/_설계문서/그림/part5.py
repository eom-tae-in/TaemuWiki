"""5부(16~19장)의 그림. 값은 _실습/기록/backend/의 16-*, 17-*, 18-*, 19-*에서 옮겼어요."""
import re

from te_fig import ROOT, TONES, Figure, bar, figure, lane, mark, matrix, obj, pairs, race, ruler, state, steps, table

Y, N = ('진짜', 'good'), ('없음', 'rest')
def log(name): return (ROOT / '_실습' / '기록' / 'backend' / f'{name}.txt').read_text(encoding='utf-8')
COST = dict(re.findall(r'^(\w+) \| 처음 ([\d.]+초)', log('16-cost'), re.M))
CACHE = [(k, float(t)) for k, t in re.findall(r'^\S+: (\S+ \S+), ([\d.]+)초', log('16-cache'), re.M)]

# ---- 16장 ----
@figure('te-16-1_범위마다_켜지는_것')
def f():
    D = ('대역', 'shared')
    return matrix('범위를 넓힐수록 진짜가 늘고, 처음 켜는 시간도 늘어요', '실행 범위', ('요청 처리', 'DB', '포트', '처음 켤 때'), [
        ('객체만', [N, N, N, (COST['Plain'], 'main')]), ('웹 조각', [Y, D, N, (COST['WebSlice'], 'main')]), ('DB 조각', [N, Y, N, (COST['JpaSlice'], 'now')]),
        ('전체, 가짜 서블릿', [Y, Y, N, (COST['Full'], 'now')]), ('전체, 실제 포트', [Y, Y, Y, (COST['Port'], 'now')])],
        'DB를 쓰는 범위는 MySQL을 띄우는 10초 안팎이 따로 들어요.', '실행 범위마다 요청 처리, DB, 포트가 진짜인지와 처음 켜는 데 걸린 시간', h=36, first=170)

@figure('te-16-2_다시_쓰면_거의_공짜')
def f():
    f = Figure('설정이 똑같으면 켜 둔 스프링을 다시 써요', 318, '테스트 클래스 일곱 개를 차례로 돌린 시간. 설정이 같으면 다시 쓰고, 다르면 새로 켬')
    names = ('A', 'B  (A와 같은 설정)', '속성 하나를 더함', '프로필을 바꿈', '대역을 하나 더', '쓰고 나서 버림', 'A를 한 번 더')
    for i, (n, (k, t)) in enumerate(zip(names, CACHE)):
        tone = 'bad' if not i else 'good' if k == '다시 씀' else 'now'
        y = 62 + i * 35
        f.text(24, y + 20, n, 14, 'plain', True); f.text(206, y + 20, k, 14, tone, True); w = max(6, t * 62)
        f.box(280, y + 2, w, 26, '', tone=tone); f.text(280 + w + 10, y + 20, f'{t}초' if t else '0.1초도 안 됨', 14, 'plain')
    return f

@figure('te-16-3_물음에_맞는_범위')
def f():
    return steps('물음이 닿는 곳까지만 켜요', ('물음', '필요한 진짜', '범위'), [
        ('요금이 맞나?', '계산하는 객체 하나', '객체만', 'good'), ('빈 번호를 거절하나?', 'JSON 읽기, 입력 검사, 오류 응답', '웹 조각', 'good'),
        ('같은 키를 막나?', '매핑과 유일 제약', 'DB 조각', 'main'), ('커밋한 뒤 문을 여나?', '서비스, 트랜잭션, DB', '전체', 'now'), ('화면이 받는 것은?', '포트, 톰캣, 오류 화면', '실제 포트', 'now')],
        '', '물음마다 필요한 진짜 부품과 고를 실행 범위', widths=(178, 300, 134))

# ---- 17장 ----
@figure('te-17-1_요청이_지나는_문')
def f():
    f = Figure('문마다 다른 이유로 거절해요', 254, '요청이 형식 확인, JSON 읽기, 입력 검사, 컨트롤러를 지나 서비스 대역에 닿는 길과 각 자리의 거절 코드')
    for i, (n, s, c, t) in enumerate((('형식', 'Content-Type', '415', 'JSON_ONLY'), ('읽기', 'JSON → 객체', '400', 'UNREADABLE_BODY'), ('검사', '@NotBlank', '400', 'INVALID_INPUT'), ('서비스', '대역', '409', 'KEY_REUSED'))):
        x = 24 + i * 172
        f.box(x, 70, 132, 58, n, sub=s, tone='shared' if i == 3 else 'main', size=15); f.arrow(x + 66, 128, x + 66, 160, tone='bad'); f.box(x - 0, 160, 156, 54, c, sub=t, tone='bad', size=15)
        if i < 3: f.arrow(x + 132, 99, x + 172, 99)
    f.text(24, 240, '키 헤더가 없으면 400 KEY_REQUIRED예요.', 14, 'rest')
    return f

@figure('te-17-2_이름이_바뀐_응답')
def f():
    P, M, G = ('통과', 'rest'), ('통과 (놓침)', 'bad'), ('실패로 잡음', 'good')
    return matrix('bikeId를 bike_id로 바꾸는 결함을 심었어요', '검사', ('바꾸기 전', '바꾼 뒤'), [
        ('상태가 201인가', [P, M]), ('제품 클래스로 읽어 비교', [P, M]), ('글자 그대로 비교', [P, G])],
        '제품 클래스는 테스트와 함께 바뀌어요.', '필드 이름 규칙을 바꾼 결함을 상태 검사와 제품 클래스 비교는 놓치고 글자 비교는 잡는 표', h=42, first=220)

@figure('te-17-3_직접_부르면_건너뛰는_검사')
def f():
    f = Figure('new로 부르면 검사하는 문을 지나지 않아요', 232, '컨트롤러를 직접 부르면 빈 번호가 서비스까지 가고 MVC로 보내면 검사에서 400으로 멈추는 비교')
    for i, (n, ok) in enumerate((('new로 부름', False), ('요청을 보냄', True))):
        y = 62 + i * 80
        f.text(24, y + 33, n, 15, 'plain', True); f.box(140, y, 120, 54, '빈 번호', sub='""', tone='plain', size=14); f.arrow(260, y + 27, 300, y + 27)
        if ok: f.box(300, y, 150, 54, '@NotBlank', sub='400', tone='good', size=14); f.empty(546, y, 150, 54, '안 부름'); f.line(450, y + 27, 546, y + 27, 'rest', dashed=True)
        else: f.empty(300, y, 150, 54, '검사 없음'); f.arrow(450, y + 27, 546, y + 27, tone='bad'); f.box(546, y, 150, 54, '서비스', sub='빈 번호를 받음', tone='bad', size=14)
    return f

# ---- 18장 ----
@figure('te-18-1_네_환경의_판정')
def f():
    return matrix('U1이 다른 지역 B에 요청해요. 답은 403이어야 해요', '테스트 환경', ('토큰 읽기', '지역 규칙', '받은 답'), [
        ('진짜 필터', [Y, Y, ('403', 'good')]), ('로그인한 셈 침', [('건너뜀', 'shared'), Y, ('403', 'good')]), ('설정을 빠뜨림', [('없음', 'bad'), ('없음', 'bad'), ('403 (딴 이유)', 'bad')]), ('필터를 끔', [('건너뜀', 'shared'), ('건너뜀', 'bad'), ('201 (놓침)', 'bad')]), ('규칙을 뺀 결함', [('건너뜀', 'shared'), ('없음', 'bad'), ('201', 'good')])],
        '규칙을 뺐을 때의 201은 테스트가 결함을 잡은 거예요.', '다른 지역 요청을 네 테스트 환경에서 보냈을 때 토큰 읽기와 지역 규칙이 실행됐는지와 받은 상태', h=40, first=170)

@figure('te-18-2_두_문')
def f():
    f = Figure('누구인지 먼저, 무엇을 할 수 있는지 그다음', 236, '요청이 토큰 필터에서 401, 지역 규칙에서 403으로 거절되고 통과하면 컨트롤러로 가는 그림')
    for i, (n, s) in enumerate((('토큰 읽기', '누구인가요?'), ('지역 규칙', '들어와도 되나요?'), ('컨트롤러', '여기부터 우리 일'))):
        x = 24 + i * 246
        f.box(x, 68, 180, 58, n, sub=s, tone='main' if i < 2 else 'good', size=15)
        if i < 2: f.arrow(x + 180, 97, x + 246, 97)
    for x, c, t, who in ((24, '401', 'LOGIN_REQUIRED', '토큰 없음, 모르는 토큰'), (270, '403', 'WRONG_TENANT', 'U1이 B 지역에')):
        f.arrow(x + 90, 126, x + 90, 158, tone='bad'); f.box(x, 158, 180, 58, f'{c} {t}', sub=who, tone='bad', size=13)
    return f

@figure('te-18-3_거절_뒤에_볼_것')
def f():
    return steps('거절했으면 아무 일도 없어야 해요', ('볼 곳', '기대', '실제'), [
        ('응답', '코드만. 자전거 상태나 승인 번호가 없음', '403\nWRONG_TENANT', 'good'), ('B 지역의 B17', 'AVAILABLE, 버전 7 그대로', 'AVAILABLE 7', 'good'), ('승인 이력', '없음', '0건', 'good'), ('자물쇠 명령', '없음', '0번', 'good')],
        '', '다른 지역 요청을 거절한 뒤 응답, 자전거, 승인 이력, 자물쇠 명령을 확인한 결과', widths=(130, 330, 152))

# ---- 19장 ----
@figure('te-19-1_두_길')
def f():
    f = Figure('MockMvc는 가운데부터 시작해요', 264, 'MockMvc는 스프링 MVC에 바로 들어가고 실제 포트는 소켓과 톰캣을 지나며 오류 화면까지 포함하는 두 길')
    for i, (n, first) in enumerate((('MockMvc', False), ('실제 포트', True))):
        y = 64 + i * 92
        f.text(24, y + 34, n, 15, 'plain', True)
        for k, (b, s, t) in enumerate((('소켓', '진짜 바이트', 'now'), ('톰캣', '헤더 읽기', 'now'), ('보안과 MVC', '컨트롤러까지', 'main'), ('오류 화면', '/error', 'now'))):
            x = 120 + k * 146
            if first or k == 2: f.box(x, y, 126, 58, b, sub=s, tone=t, size=14)
            else: f.empty(x, y, 126, 58, '없음')
            if k < 3 and first: f.arrow(x + 126, y + 29, x + 146, y + 29)
    f.text(24, 246, '빗금 친 곳의 결함은 MockMvc로 볼 수 없어요.', 14, 'rest')
    return f

@figure('te-19-2_같은_요청_다른_답')
def f():
    return matrix('같은 요청 셋을 두 길로 보냈어요', '요청', ('MockMvc', '실제 포트', '옛 설정의 실제 포트'), [
        ('다른 지역', [('403', 'good')] * 3), ('안에서 예외가 남', [('500', 'good'), ('500', 'good'), ('401', 'bad')]), ('키가 10,000글자', [('400 우리 JSON', 'good'), ('400 톰캣 HTML', 'now'), ('400 톰캣 HTML', 'now')])],
        '옛 설정도 MockMvc에서는 500으로 나와요.', '다른 지역, 내부 예외, 아주 긴 키 요청의 응답을 MockMvc와 실제 포트에서 비교한 표', h=42, first=160)

@figure('te-19-3_500이_401이_되는_길')
def f():
    f = Figure('오류 화면도 보안을 한 번 더 지나요', 250, '컨트롤러의 예외가 톰캣을 거쳐 오류 화면으로 다시 들어갈 때 토큰 필터는 건너뛰고 규칙이 막아 401이 되는 길')
    f.box(24, 70, 136, 56, '컨트롤러', sub='예외', tone='bad', size=14); f.arrow(160, 98, 200, 98)
    f.box(200, 70, 136, 56, '톰캣', sub='/error로 다시', tone='now', size=14); f.arrow(336, 98, 376, 98)
    f.empty(376, 70, 136, 56, '토큰 안 읽음'); f.arrow(512, 98, 552, 98)
    f.box(552, 70, 144, 56, '모르는 사람', sub='401', tone='bad', size=14)
    f.arrow(268, 126, 268, 166, tone='good'); f.line(268, 166, 268, 192, 'good')
    f.box(200, 166, 312, 56, '오류 화면은 막지 않기', sub='DispatcherType.ERROR', tone='good', size=14); f.arrow(512, 194, 552, 194, tone='good'); f.box(552, 166, 144, 56, '500', tone='good', size=15)
    return f

@figure('te-19-4_누가_되돌리나')
def f():
    f = Figure('실제 포트에서는 테스트가 되돌려 주지 못해요', 262, 'MockMvc는 테스트와 서버가 같은 스레드와 트랜잭션이라 되돌아가고 실제 포트는 서버 스레드가 따로 커밋해 한 건이 남는 비교')
    f.text(24, 92, 'MockMvc', 15, 'plain', True); f.panel(130, 58, 400, 66, '', tone='main')
    f.text(146, 78, '테스트의 트랜잭션', 13, 'main', True); f.box(300, 74, 110, 40, '승인 저장', tone='shared', size=14); f.box(420, 74, 100, 40, '되돌림', tone='good', size=14); f.arrow(530, 91, 576, 91); f.box(576, 66, 120, 50, '남은 승인 0건', tone='good', size=13)
    f.text(24, 176, '실제 포트', 15, 'plain', True); f.panel(130, 140, 400, 46, '', tone='main'); f.text(146, 168, '테스트의 트랜잭션 (빈손)', 13, 'main', True); f.box(420, 146, 100, 34, '되돌림', tone='rest', size=14)
    f.panel(130, 196, 400, 50, '', tone='shared'); f.text(146, 226, '서버의 트랜잭션', 13, 'shared', True); f.box(300, 202, 110, 38, '승인 저장', tone='shared', size=14); f.box(420, 202, 100, 38, '커밋', tone='bad', size=14); f.arrow(530, 221, 576, 221); f.box(576, 196, 120, 50, '남은 승인 1건', tone='bad', size=13)
    return f
