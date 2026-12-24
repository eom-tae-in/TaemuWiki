"""6부(20~23장)의 그림. 값은 _실습/기록/backend/의 20-*, 21-*, 22-*, 23-*에서 옮겼어요."""
import re

from te_fig import ROOT, Figure, figure, matrix, steps

IN, NO = ('있음', 'good'), ('없음', 'rest')
MISS, CATCH = ('통과 (놓침)', 'bad'), ('실패로 잡음', 'good')

# ---- 20장 ----
@figure('te-20-1_세_곳의_승인')
def f():
    return matrix('저장한 승인은 세 곳에 차례로 나타나요', '승인이 있는 곳', ('save', 'flush', 'clear', 'commit'), [
        ('JPA의 메모리', [IN, IN, NO, NO]), ('내 연결이 보는 DB', [NO, IN, IN, IN]), ('다른 연결이 보는 DB', [NO, NO, NO, IN])],
        '', 'save, flush, clear, commit을 할 때마다 승인이 JPA 메모리와 내 연결과 다른 연결에서 보이는지', h=44, first=186)

@figure('te-20-2_들고_있던_객체')
def f():
    return steps('놓아 주지 않으면 DB를 읽지 않아요', ('테스트', '다시 찾을 때 읽은 것', '판정'), [
        ('바로 찾기', '메모리의 객체: HELD', '통과 (놓침)', 'bad'), ('flush하고 찾기', '메모리의 객체: HELD', '통과 (놓침)', 'bad'),
        ('flush하고 clear하고 찾기', 'DB의 줄: AVAILABLE', '실패로 잡음', 'good')],
        '', '상태가 저장되지 않는 결함을 세 테스트가 만났을 때 무엇을 읽었는지와 판정', widths=(196, 280, 140))

@figure('te-20-3_예외가_나오는_자리')
def f():
    f = Figure('중복 오류는 커밋할 때 나와요', 326, '트랜잭션 안에서 save를 감싼 try는 예외를 못 잡고 커밋에서 터지며, 밖에서 잡아 새로 조회하면 답을 정할 수 있는 세 경우')
    rows = (('save', 'try로 감쌈', '예외 없음', 'rest', '커밋', 'INSERT 거절', '밖으로 예외', 'bad'),
            ('saveAndFlush', 'try로 감쌈', '예외를 잡음', 'now', '커밋', '이미 못 함', '또 예외', 'bad'),
            ('밖에서 잡기', '새 트랜잭션', '예외 없음', 'rest', '커밋', 'INSERT 거절', '잡고 다시 조회', 'good'))
    for i, (n, s, a, ta, c, cs, out, to) in enumerate(rows):
        y = 60 + i * 88
        f.text(24, y + 32, n, 14, 'plain', True); f.text(24, y + 52, s, 13, 'rest')
        f.panel(160, y, 344, 76, '', tone='main'); f.text(174, y + 20, '트랜잭션', 13, 'main', True)
        f.box(174, y + 28, 140, 40, a, tone=ta, size=14); f.arrow(314, y + 48, 350, y + 48); f.box(350, y + 28, 142, 40, c, sub=cs, tone='shared', size=13)
        f.arrow(504, y + 48, 552, y + 48, tone=to); f.box(552, y + 22, 144, 50, out, tone=to, size=14)
    return f

# ---- 21장 ----
@figure('te-21-1_맞는_코드가_실패한다')
def f():
    return matrix('되돌리는 테스트는 맞는 코드를 혼내고 결함을 통과시켜요', '문을 여는 코드', ('되돌리는 테스트', '커밋하는 테스트'), [
        (('커밋을 기다림', '맞는 코드'), [('실패 (헛경보)', 'bad'), ('통과', 'good')]), (('바로 엶', '결함'), [MISS, CATCH])],
        '되돌리는 테스트에는 커밋이 없어요. 커밋을 기다리는 일은 오지 않아요.', '커밋을 기다려 문을 여는 코드와 바로 여는 결함을 되돌리는 테스트와 커밋하는 테스트로 시험한 결과', h=56, first=200)

@figure('te-21-2_빌려준_트랜잭션')
def f():
    f = Figure('테스트가 켠 트랜잭션을 서비스가 빌려 썼어요', 232, '되돌리는 테스트는 테스트의 트랜잭션 안에서 서비스가 돌아 통과하고 커밋하는 테스트는 트랜잭션이 없어 예외가 나는 비교')
    f.text(24, 100, '되돌리는 테스트', 14, 'plain', True); f.panel(160, 58, 360, 74, '', tone='main'); f.text(174, 78, '테스트의 트랜잭션', 13, 'main', True)
    f.box(320, 74, 186, 48, '서비스', sub='트랜잭션을 못 켬', tone='bad', size=14); f.arrow(520, 98, 560, 98); f.box(560, 72, 136, 50, '통과 (놓침)', tone='bad', size=14)
    f.text(24, 186, '커밋하는 테스트', 14, 'plain', True); f.empty(160, 152, 144, 62, '트랜잭션 없음'); f.box(320, 158, 186, 48, '서비스', sub='트랜잭션을 못 켬', tone='bad', size=14)
    f.arrow(506, 182, 560, 182); f.box(560, 158, 136, 50, '실패로 잡음', tone='good', size=14)
    return f

@figure('te-21-3_되돌린_뒤_남은_것')
def f():
    Z = ('0건', 'good')
    return matrix('되돌렸는데 남아 있어요', '테스트가 한 일', ('승인', '시도 기록'), [
        ('승인', [Z, Z]), ('승인하고 따로 커밋하는 기록', [Z, ('1건', 'bad')]), ('끊는 시간 제한 안에서 승인', [('1건', 'bad'), Z]), ('기다리는 시간 제한 안에서 승인', [Z, Z])],
        '되돌아가는 것은 테스트가 켠 트랜잭션에서 한 일뿐이에요.', '되돌리는 테스트 네 개가 끝난 뒤 DB에 남은 승인과 시도 기록의 수', h=42, first=290)

@figure('te-21-4_실패하고_다시_하기')
def f():
    f = Figure('중간에 죽으면 처음으로, 다시 하면 한 건', 214, '승인 도중 번호 발급이 실패하면 자전거가 AVAILABLE 7로 돌아가고 같은 요청을 다시 보내면 HELD 8과 승인 한 건이 되는 순서')
    for i, (n, s, a, t) in enumerate((('처음', 'AVAILABLE 7', '승인 0건', 'rest'), ('잡음', 'HELD 8', '커밋 전', 'now'), ('실패한 뒤', 'AVAILABLE 7', '승인 0건', 'good'), ('다시 한 뒤', 'HELD 8', '승인 1건', 'good'))):
        x = 24 + i * 178
        f.text(x + 69, 80, n, 14, 'plain', True, 'middle'); f.box(x, 90, 138, 62, s, sub=a, tone=t, size=14)
        if i < 3: f.arrow(x + 138, 121, x + 178, 121, tone='bad' if i == 1 else 'rest')
    f.text(24 + 178 + 158, 178, '번호 발급 실패', 13, 'bad', True, 'middle'); f.text(24 + 356 + 158, 178, '같은 요청', 13, 'rest', False, 'middle')
    return f

# ---- 22장 ----
@figure('te-22-1_같은_SQL_다른_답')
def f():
    return matrix('같은 SQL에 세 DB가 다르게 답해요', '보낸 것', ('H2', 'MySQL 8.4', 'PostgreSQL 17'), [
        ('k1 다음에 K1 저장', [('저장', 'main'), ('거절', 'bad'), ('저장', 'main')]), ('중복 뒤에 이어서 조회', [('됨', 'main'), ('됨', 'main'), ('거절', 'bad')]),
        ('읽는 사이 7이 8로', [('7, 8', 'main'), ('7, 7', 'bad'), ('7, 8', 'main')]), ('12:00:00.600', [('그대로', 'main'), ('12:00:01', 'bad'), ('그대로', 'main')]),
        ('서울의 12시를 UTC로', [('12시', 'main'), ('3시', 'bad'), ('12시', 'main')]), ('AUTO_INCREMENT', [('됨', 'main'), ('됨', 'main'), ('오류', 'bad')])],
        '', '여섯 가지 SQL을 H2, MySQL, PostgreSQL에 보낸 결과 비교', h=36, first=210)

@figure('te-22-2_주소는_MySQL인데_H2')
def f():
    f = Figure('주소를 적어도 H2에 붙을 수 있어요', 224, 'MySQL 주소만 적은 DB 조각 테스트는 스프링이 H2로 바꿔 끼우고, 컨테이너를 이어 준 테스트는 MySQL에 붙는 비교')
    for i, (n, s, m, ms, mt, o, ot) in enumerate((('설정 파일', 'jdbc:mysql://…', '@DataJpaTest', '테스트용인지 몰라 바꿔 끼움', 'now', 'H2 2.4', 'bad'), ('@ServiceConnection', 'MySQL 컨테이너', '@DataJpaTest', '테스트용이니 그대로', 'main', 'MySQL 8.4', 'good'))):
        y = 62 + i * 78
        f.box(24, y, 190, 58, n, sub=s, tone='plain', size=14); f.arrow(214, y + 29, 254, y + 29); f.box(254, y, 230, 58, m, sub=ms, tone=mt, size=14); f.arrow(484, y + 29, 526, y + 29, tone=ot); f.box(526, y, 170, 58, o, tone=ot, size=15)
    return f

@figure('te-22-3_깨끗하게_만드는_값')
def f():
    up, ready, box, schema, rows = re.findall(r': ([\d.]+)초', (ROOT / '_실습/기록/backend/22-cost.txt').read_text(encoding='utf-8'))
    box, schema = f'{float(box):.1f}', f'{float(schema):.1f}'
    f = Figure('컨테이너는 한 번만 띄우고 데이터만 치워요', 262, f'MySQL 컨테이너가 뜨는 데 {up}초, 연결되기까지 {ready}초이고 새 컨테이너 {box}초, 새 데이터베이스 {schema}초, 줄 지우기 {rows}초가 걸린 막대')
    f.text(24, 78, '띄우기', 14, 'plain', True); f.box(190, 60, 74, 28, f'뜸 {up}초', tone='now', size=13); f.empty(264, 60, 366, 28, '아직 연결 안 됨'); f.text(640, 79, f'{ready}초', 14, 'good', True)
    f.line(24, 108, 696, 108, 'rest', width=1)
    f.text(24, 130, '테스트마다 새것처럼 만드는 데', 13, 'rest')
    for i, (n, t, w, tone) in enumerate((('새 컨테이너', f'{box}초', 370, 'bad'), ('새 데이터베이스와 표', f'{schema}초', 370 * float(schema) / float(box), 'now'), ('줄만 지우기', f'{rows}초', 4, 'good'))):
        y = 144 + i * 36
        f.text(24, y + 19, n, 14, 'plain', True); f.box(190, y, w, 28, '', tone=tone); f.text(200 + w, y + 19, t, 14, tone, True)
    return f

# ---- 23장 ----
@figure('te-23-1_빈_DB와_쓰던_DB')
def f():
    G, X = lambda t: (t, 'good'), lambda t: (t, 'bad')
    return matrix('빈 DB에서 되던 변경이 쓰던 DB에서 멈춰요', '한 일', ('MySQL', 'PostgreSQL'), [
        ('빈 DB에 처음부터', [G('성공'), G('성공')]), ('중복이 있는 DB에', [X('실패'), X('실패')]), ('먼저 더한 memo 칸은', [X('남음'), G('되돌아감')]), ('중복을 치우고 다시', [X('거절'), G('성공')])],
        'MySQL은 표를 바꾸는 SQL을 되돌리지 못해요.', '칸을 더하고 유일 제약을 거는 변경을 빈 DB와 중복이 있는 DB에 적용한 결과를 MySQL과 PostgreSQL에서 비교', h=40, first=230)

@figure('te-23-2_옛_코드와_새_코드')
def f():
    O, X = ('저장', 'good'), ('실패', 'bad')
    return matrix('배포하는 동안에는 옛 코드도 돌고 있어요', '표의 모양', ('옛 코드', '두 칸에 적는 코드', '새 칸만 쓰는 코드'), [
        ('바꾸기 전', [O, X, X]), ('이름을 바로 바꿈', [X, X, O]), ('필수 칸을 더함', [X, O, X]), ('비워도 되는 칸을 더함', [O, O, X]), ('옛 칸도 비워도 되게', [O, O, O]), ('옛 칸을 지움', [X, X, O])],
        '나란히 도는 두 코드가 함께 초록인 줄만 밟고 가요.', '표의 모양 여섯 가지에서 옛 코드, 두 칸에 적는 코드, 새 칸만 쓰는 코드의 INSERT가 되는지', h=36, first=200)

@figure('te-23-3_한_건으로는_안_보인다')
def f():
    f = Figure('한 건일 때는 티가 나지 않아요', 236, '목록을 만들 때 보낸 SQL 수. 자전거를 따로 읽으면 1건에 2번, 30건에 31번이고 함께 읽으면 둘 다 1번')
    for i, (n, one, many, tone) in enumerate((('자전거를 따로 읽음', 2, 31, 'bad'), ('자전거를 함께 읽음', 1, 1, 'good'))):
        y = 66 + i * 84
        f.text(24, y + 38, n, 14, 'plain', True)
        for k, (label, v, t) in enumerate((('1건', one, 'rest'), ('30건', many, tone))):
            yy = y + k * 34
            f.text(186, yy + 19, label, 14, 'rest'); f.box(240, yy, v * 12, 28, '', tone=t); f.text(250 + v * 12, yy + 19, f'SQL {v}번', 14, t if t != 'rest' else 'plain', True)
    return f
