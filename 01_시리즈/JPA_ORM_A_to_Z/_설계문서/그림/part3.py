"""3부(08~11장)의 그림. 값은 _실습/기록/mysql/08-*.txt ~ 11-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

# ---------------------------------------------------------------- 08장
@figure('jpa-08-1_규칙이_걸리는_자리')
def f():
    f = Figure('규칙은 왼쪽부터 차례로 걸려요', 254, '요청 DTO, 엔티티 메서드, flush할 때의 Bean Validation, DB 제약 순서로 규칙이 걸리고, 다른 프로그램의 SQL은 DB 제약만 만나는 그림')
    for i, (t, s, c) in enumerate((('요청 DTO', '모양 검사', 'rest'), ('엔티티 메서드', '업무 규칙', 'main'), ('flush', 'Bean Validation', 'plan'), ('DB 제약', '마지막 방어선', 'good'))):
        x = 24 + i * 176; f.box(x, 76, 144, 62, t, sub=s, tone=c, size=15)
        if i: f.arrow(x - 32, 107, x - 2, 107)
    f.box(24, 176, 200, 44, '다른 프로그램의 SQL', tone='bad', size=14); f.arrow(224, 198, 624, 198, tone='bad'); f.arrow(624, 198, 624, 140, tone='bad'); f.h = 240
    return f

@figure('jpa-08-2_따로_바꾸면_어긋나요')
def f():
    f = Figure('상태와 요금은 함께 바뀌어야 해요', 236, 'setter로 상태만 바꾸면 요금이 비어 있는 반납이 되고, close를 부르면 상태와 요금이 함께 바뀌는 그림')
    for x, c, fee, t, r in ((24, '[[setRideState]](CLOSED)', '요금 = 비어 있음', 'bad', 'DB가 거절'), (372, '[[close]](800)', '요금 = 800', 'good', '저장됨')):
        f.box(x, 62, 324, 40, ''); f.code(x + 14, 87, 'rental.' + c, t, room=300); f.arrow(x + 100, 102, x + 100, 122, tone=t)
        obj(f, x, 124, 200, 'Rental', ['상태 = CLOSED', (fee, t)], tone=t); f.arrow(x + 200, 166, x + 228, 166, tone=t); f.text(x + 236, 171, r, 14, t, True)
    f.h = 226
    return f

@figure('jpa-08-3_읽기만_했는데_UPDATE')
def f():
    f = Figure("표에는 ' 가람역 '처럼 공백이 있어요", 190, '필드 접근은 스냅샷과 지금 값이 모두 공백이 있어 UPDATE가 0번이고, 프로퍼티 접근은 getName이 공백을 지운 값을 돌려줘서 UPDATE가 1번인 표')
    table(f, 24, 60, [('값을 읽는 방법', 230), ('스냅샷', 130), ('지금 값', 182), ('UPDATE', 130)], [
        ('필드를 직접 읽기', "' 가람역 '", "' 가람역 '", '0번'), ('getName()을 부르기', "' 가람역 '", "'가람역'", '1번')], tones={(1, 2): 'bad', (1, 3): 'bad'}, h=44)
    f.h = 186
    return f

@figure('jpa-08-4_실패하는_때가_달라요')
def f():
    f = Figure('이름이 빈 카페를 저장하면 언제 실패하나', 270, '엔티티 메서드는 부르는 즉시, 매핑의 nullable은 persist할 때, Bean Validation은 flush할 때, DB 제약은 SQL을 실행할 때 실패하는 표')
    table(f, 24, 60, [('규칙을 적은 곳', 222), ('부를 때', 108), ('persist', 108), ('flush', 108), ('DB가 실행', 126)], [
        ('엔티티 메서드', '× 실패', '', '', ''), ('매핑 nullable = false', '통과', '× 실패', '', ''), ('Bean Validation', '통과', '통과', '× 실패', ''), ('DB의 NOT NULL', '통과', '통과', '통과', '× 실패')],
        tones={(0, 1): 'bad', (1, 2): 'bad', (2, 3): 'bad', (3, 4): 'bad'}, h=42)
    f.h = 270
    return f

# ---------------------------------------------------------------- 09장
@figure('jpa-09-1_키를_아는_순간')
def f():
    f = Figure('결제 시도 다섯 건을 저장하면', 262, '키를 미리 아는 방식은 persist 다섯 번을 영속성 컨텍스트에 모았다가 INSERT를 한 번 보내고, IDENTITY는 persist마다 INSERT를 보내서 다섯 번인 그림')
    f.panel(24, 58, 326, 188, '키를 미리 알아요', 'good'); f.panel(370, 58, 326, 188, '넣어 봐야 알아요 (IDENTITY)', 'bad')
    for i in range(5):
        y = 94 + i * 28
        f.box(38, y, 84, 23, 'persist', size=13); f.box(384, y, 84, 23, 'persist', size=13)
        f.arrow(468, y + 11, 590, y + 11, tone='bad'); f.box(592, y, 90, 23, 'INSERT', tone='bad', size=13)
        f.arrow(122, y + 11, 146, y + 11)
    f.box(148, 94, 76, 135, '모아 둠', tone='main', size=14); f.arrow(224, 161, 248, 161, tone='good'); f.box(250, 140, 86, 42, 'INSERT', tone='good', size=14); f.h = 262
    return f

@figure('jpa-09-2_전략마다_다녀온_횟수')
def f():
    f = Figure('다섯 건을 저장하면 DB를 몇 번 다녀오나', 306, '직접 정한 키와 UUID는 INSERT 실행 1번에 번호 얻기 0번, SEQUENCE는 1번과 2번, TABLE은 1번과 4번, IDENTITY는 5번과 0번인 표')
    table(f, 24, 60, [('키를 만드는 방법', 212), ('persist 직후 INSERT', 160), ('커밋까지 INSERT', 150), ('번호 얻기', 150)], [
        ('직접 정한 키', '0번', '1번', '0번'), ('UUID', '0번', '1번', '0번'), ('SEQUENCE', '0번', '1번', '2번'), ('TABLE', '0번', '1번', '4번'), ('IDENTITY', '5번', '5번', '0번')],
        tones={(4, 1): 'bad', (4, 2): 'bad', (2, 3): 'now', (3, 3): 'now'}, h=40)
    f.h = 300
    return f

@figure('jpa-09-3_번호를_묶음으로_받아요')
def f():
    f = Figure('번호를 50개씩 받아 메모리에서 나눠 줘요', 250, '첫 트랜잭션은 시퀀스를 두 번 불러 1, 2, 3번을 쓰고, 두 번째 트랜잭션은 시퀀스를 부르지 않고 4, 5, 6번을 쓰는 그림')
    f.box(24, 66, 150, 54, 'DB의 시퀀스', sub='50씩 증가', tone='rest', size=15); f.box(24, 176, 150, 54, 'Hibernate', sub='받아 둔 번호', tone='main', size=15)
    f.arrow(99, 120, 99, 174, tone='now'); f.text(110, 152, 'nextval 2번', 14, 'now', True)
    for x, t, ns, c, tone in ((262, '첫 트랜잭션', '1  2  3', 'nextval 2번', 'now'), (488, '두 번째 트랜잭션', '4  5  6', 'nextval 0번', 'good')):
        f.panel(x, 66, 208, 164, t, tone); f.box(x + 16, 104, 176, 44, ns, size=17); f.box(x + 16, 166, 176, 44, c, tone=tone, size=15)
    f.arrow(174, 203, 260, 203, tone='main'); f.h = 246
    return f

@figure('jpa-09-4_AUTO가_고른_것')
def f():
    f = Figure('AUTO: 같은 코드인데 DB마다 달라요', 250, 'AUTO를 쓰면 MySQL에서는 번호표 역할의 표를 만들어 한 행을 잠그고, PostgreSQL에서는 진짜 시퀀스를 만드는 그림')
    for x, d, t, how, s, tone in ((24, 'MySQL', '표 ByAuto_SEQ', '한 행을 for update로 잠금', '모두가 이 행을 기다려요', 'bad'), (370, 'PostgreSQL', '시퀀스 ByAuto_SEQ', 'nextval', '기다리지 않아요', 'good')):
        f.panel(x, 58, 326, 176, d, tone); f.box(x + 16, 96, 294, 38, t, size=15); f.arrow(x + 163, 134, x + 163, 152, tone=tone); f.box(x + 16, 154, 294, 60, how, sub=s, tone=tone, size=15)
    f.h = 248
    return f

@figure('jpa-09-5_번호에_빈칸이_생겨요')
def f():
    f = Figure('롤백해도 번호는 돌아오지 않아요', 200, '첫 저장은 1번, 롤백한 저장은 2번, 다음 저장은 3번을 받아서 표에는 1번과 3번만 남는 그림')
    for i, (t, n, r, tone) in enumerate((('저장', '1번', '표에 남음', 'good'), ('롤백한 저장', '2번', '사라진 번호', 'bad'), ('저장', '3번', '표에 남음', 'good'))):
        x = 24 + i * 232; f.box(x, 62, 208, 38, t, size=15); f.arrow(x + 104, 100, x + 104, 120, tone=tone); f.box(x, 122, 208, 58, n, sub=r, tone=tone, size=17, dashed=tone == 'bad')
        if i: f.arrow(x - 24, 81, x - 2, 81)
    f.h = 196
    return f

# ---------------------------------------------------------------- 10장
@figure('jpa-10-1_지역을_빠뜨린_키')
def f():
    f = Figure('번호만 보면 두 S1이 섞여요', 330, '표에는 A/S1 가람역과 B/S1 강변이 있고, 지역과 번호를 모두 보는 키는 Map에 둘 다 남기지만 번호만 보는 키는 강변이 가람역을 밀어내는 그림')
    table(f, 210, 58, [('지역', 80), ('번호', 80), ('이름', 140)], [('A', 'S1', '가람역'), ('B', 'S1', '강변')], tones={(0, 1): 'now', (1, 1): 'now'}, h=34)
    for x, t, rows, tone in ((24, '지역 + 번호', (('A/S1', '가람역', 0), ('B/S1', '강변', 0)), 'good'), (370, '번호만', (('S1', '가람역', 1), ('S1', '강변', 0)), 'bad')):
        f.arrow(x + 163, 156, x + 163, 180, tone=tone); f.panel(x, 182, 326, 132, '자바의 Map: ' + t, tone)
        for i, (k, v, lost) in enumerate(rows):
            y = 218 + i * 44; tn = 'rest' if lost else 'plain'
            f.box(x + 16, y, 90, 36, k, tone=tn, size=15, dashed=bool(lost)); f.arrow(x + 106, y + 18, x + 136, y + 18); f.box(x + 138, y, 172, 36, v + (' (밀려남)' if lost else ''), tone=tn, size=15, dashed=bool(lost))
    f.h = 330
    return f

@figure('jpa-10-2_키를_담는_두_모양')
def f():
    f = Figure('만들어지는 표는 같고, 부르는 길이 달라요', 244, 'EmbeddedId는 키 객체 하나를 품어서 z.id.tenantId로 부르고, IdClass는 키 필드가 펼쳐져서 z.tenantId로 부르는 그림')
    for x, t, ls, p in ((24, '@EmbeddedId', ['id = (A, Z1)', 'name = 강변'], 'z.[[id]].tenantId'), (370, '@IdClass', ['tenantId = A', 'zoneId = Z1', 'name = 강변'], 'z.tenantId')):
        obj(f, x, 62, 326, t, ls, tone='main'); f.box(x, 188, 326, 40, ''); f.text(x + 14, 213, 'JPQL', 13, 'rest', True); f.code(x + 62, 213, p, 'main', room=250)
    f.h = 244
    return f

@figure('jpa-10-3_행은_하나_객체는_둘')
def f():
    f = Figure('MySQL에서 find(a/s1)을 부르면', 236, 'MySQL의 A/S1 한 행이 영속성 컨텍스트에 A/S1과 a/s1이라는 다른 두 키로 등록되어 객체가 둘이 되는 그림')
    f.panel(24, 60, 200, 160, 'station 표', 'rest'); f.box(40, 112, 168, 62, 'A/S1', sub='가람역', size=16)
    f.panel(330, 60, 366, 160, '영속성 컨텍스트', 'bad')
    for y, k, n in ((96, 'A/S1', '객체 하나'), (156, 'a/s1', '또 다른 객체')):
        f.box(346, y, 100, 48, k, size=16); f.arrow(446, y + 24, 494, y + 24, tone='bad'); f.box(496, y, 184, 48, n, tone='bad', size=15); f.arrow(208, 143, 344, y + 24, tone='rest')
    f.h = 236
    return f

@figure('jpa-10-4_Set에서_사라진_객체')
def f():
    f = Figure('키로 만든 hashCode는 저장하면 바뀌어요', 246, '키로 hashCode를 만들면 넣을 때의 자리와 저장한 뒤 찾는 자리가 달라 못 찾고, 고정된 hashCode는 같은 자리를 찾아 찾아내는 그림')
    for y, t, a, b, r, tone in ((64, '키로 만든 hashCode', '자리 하나', '다른 자리', 'false', 'bad'), (154, '고정된 hashCode', '자리 하나', '같은 자리', 'true', 'good')):
        f.text(24, y + 40, t, 14, tone, True); f.box(196, y + 6, 150, 58, a, sub='넣을 때 id = null', size=15); f.arrow(346, y + 35, 374, y + 35, tone=tone); f.box(376, y + 6, 150, 58, b, sub='저장 뒤 id = 1', tone=tone, size=15); f.arrow(526, y + 35, 554, y + 35, tone=tone); f.box(556, y + 6, 140, 58, r, sub='contains', tone=tone, size=16)
    f.h = 236
    return f

# ---------------------------------------------------------------- 11장
@figure('jpa-11-1_구분할_것을_담는_타입')
def f():
    f = Figure('구분해야 할 것이 타입을 정해요', 270, '무료와 미정은 int가 아니라 Integer, 순간과 벽시계 글자는 LocalDateTime이 아니라 Instant, 끼어든 상수는 순서가 아니라 이름, 두 엔티티의 주소는 setter가 있는 클래스가 아니라 record로 담는 표')
    table(f, 24, 60, [('구분할 것', 232), ('구분 못 해요', 220), ('구분해요', 220)], [
        ('무료 0원과 아직 모름', 'int', 'Integer'), ('어느 지역의 시각인지', 'LocalDateTime', 'Instant'), ('나중에 끼어든 상수', 'enum의 순서', 'enum의 이름'), ('내 주소와 남의 주소', '바꿀 수 있는 클래스', 'record')],
        tones={(i, c): t for i in range(4) for c, t in ((1, 'bad'), (2, 'good'))}, h=42)
    f.h = 270
    return f

@figure('jpa-11-2_0원과_NULL')
def f():
    f = Figure('0원은 세고, 모름은 세지 않아요', 236, '무료로 반납한 대여의 요금은 0이고 타는 중인 대여의 요금은 NULL이라서 합계 0, 평균 0.0, 건수 1이 되는 그림')
    table(f, 24, 60, [('대여', 170), ('상태', 110), ('요금', 110)], [('무료로 반납', 'CLOSED', '0'), ('타는 중', 'OPEN', 'NULL')], tones={(0, 2): 'good', (1, 2): 'now'}, h=44)
    f.arrow(414, 126, 452, 126)
    for i, (k, v) in enumerate((('sum', '0'), ('avg', '0.0'), ('count', '1'))):
        f.box(454, 60 + i * 52, 110, 42, k, tone='rest', size=15); f.box(572, 60 + i * 52, 124, 42, v, size=17)
    f.h = 228
    return f

@figure('jpa-11-3_시간대가_다른_서버')
def f():
    f = Figure('시간대 설정이 다른 서버가 읽으면', 226, 'Instant는 어느 서버에서 읽어도 6월 30일 14시 59분 59초 Z이고, LocalDateTime은 23시 59분 59초로 저장했는데 설정이 다른 서버에서 14시 59분 59초로 읽히는 표')
    table(f, 24, 60, [('타입', 150), ('저장한 값', 130), ('DB의 글자', 130), ('같은 설정', 130), ('다른 설정', 132)], [
        ('Instant', '14:59:59 Z', '14:59:59', '14:59:59 Z', '14:59:59 Z'), ('LocalDateTime', '23:59:59', '14:59:59', '23:59:59', '14:59:59')],
        tones={(0, 4): 'good', (1, 4): 'bad', (1, 2): 'now'}, h=48)
    f.h = 206
    return f

@figure('jpa-11-4_한국의_6월')
def f():
    f = Figure('한국의 6월은 UTC 5월 31일에 시작해요', 236, '6월 구간은 UTC 5월 31일 15시를 포함하고 6월 30일 15시는 포함하지 않아서, 네 대여 가운데 가운데 두 건만 6월에 드는 시간선')
    f.arrow(24, 134, 696, 134, tone='rest'); f.box(200, 112, 320, 44, '6월', tone='good', size=17)
    f.text(200, 86, '5/31 15:00 Z', 14, 'plain', True, 'middle'); f.text(520, 86, '6/30 15:00 Z', 14, 'plain', True, 'middle'); f.text(200, 104, '포함', 13, 'good', True, 'middle'); f.text(520, 104, '포함 안 함', 13, 'bad', True, 'middle')
    for x, t, s, tone in ((62, '1초 전', '5월', 'rest'), (212, '정각', '6월', 'good'), (366, '1초 전', '6월', 'good'), (532, '정각', '7월', 'rest')):
        f.box(x, 172, 132, 48, t, sub=s, tone=tone, size=14)
    f.h = 236
    return f

@figure('jpa-11-5_반올림이_달을_넘겨요')
def f():
    f = Figure('6월 30일 23시 59분 59.7초', 200, '소수 초까지 저장하는 열은 6월 30일로 남고, 초까지만 저장하는 열은 반올림되어 7월 1일 0시가 되는 그림')
    for y, t, r, s, tone in ((62, '소수점 6자리 열', '6월 30일', '23:59:59.7', 'good'), (128, '초까지만 저장하는 열', '7월 1일', '00:00:00', 'bad')):
        f.box(24, y, 250, 52, t, size=15); f.arrow(274, y + 26, 330, y + 26, '저장', tone=tone); f.box(332, y, 364, 52, r, sub=s, tone=tone, size=16)
    f.h = 196
    return f

@figure('jpa-11-6_순서_번호의_뜻이_바뀌어요')
def f():
    f = Figure('DB의 1은 그대로인데 뜻이 바뀌었어요', 226, '처음에는 순서 1이 MONTHLY였는데 WEEKLY를 가운데 끼우자 순서 1이 WEEKLY가 되어 월정기 고객이 주간권으로 읽히는 그림')
    for y, t, xs in ((62, '처음 배포', (('0', 'SINGLE', 'plain'), ('1', 'MONTHLY', 'good'))), (138, '하나를 끼운 뒤', (('0', 'SINGLE', 'plain'), ('1', 'WEEKLY', 'bad'), ('2', 'MONTHLY', 'plain')))):
        f.text(24, y + 36, t, 14, 'plain', True)
        for i, (n, v, tone) in enumerate(xs): f.box(150 + i * 184, y, 172, 60, v, sub=n, tone=tone, size=15)
    f.arrow(420, 122, 420, 136, tone='bad'); f.h = 216
    return f

@figure('jpa-11-7_주소를_함께_가리켜요')
def f():
    f = Figure('1번만 2층으로 옮기려고 했어요', 262, '두 사무실이 같은 주소 객체를 가리키면 둘 다 2층이 되고, 바꿀 수 없는 record로 갈아 끼우면 1번만 2층이 되는 그림')
    f.panel(24, 58, 326, 188, '같은 객체를 가리켜요', 'bad'); f.panel(370, 58, 326, 188, 'record로 갈아 끼워요', 'good')
    for i, (y, n) in enumerate(((98, '1번'), (174, '2번'))):
        f.box(38, y, 84, 52, n, size=15); f.arrow(122, y + 26, 206, 162, tone='bad')
        f.box(384, y, 84, 52, n, size=15); f.arrow(468, y + 26, 528, y + 26, tone='good'); f.box(530, y, 152, 52, ('가람시 2층', '가람시 1층')[i], tone=('good', 'plain')[i], size=15)
    f.box(208, 134, 128, 56, '가람시 2층', tone='bad', size=15); f.h = 262
    return f

@figure('jpa-11-8_하나를_뺐을_때')
def f():
    f = Figure('태그 셋 중 하나를 뺐어요', 210, 'List는 DELETE로 세 행을 지우고 INSERT를 두 번 하고, Set은 DELETE로 한 행만 지우는 그림')
    for y, t, qs in ((60, 'List', (('DELETE', '3행', 'bad'), ('INSERT', '1행', 'bad'), ('INSERT', '1행', 'bad'))), (134, 'Set', (('DELETE', '1행', 'good'),))):
        f.box(24, y, 110, 58, t, size=17); f.arrow(134, y + 29, 166, y + 29)
        for i, (q, n, tone) in enumerate(qs): f.box(168 + i * 178, y, 166, 58, q, sub=n, tone=tone, size=15)
    f.h = 208
    return f
