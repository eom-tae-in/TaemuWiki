"""4부(12~15장)의 그림. 값은 _실습/기록/mysql/12-*.txt ~ 15-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

# ---------------------------------------------------------------- 12장
@figure('jpa-12-1_표는_하나_객체는_둘')
def f():
    f = Figure('표는 연결선이 하나, 객체는 둘이에요', 256, 'DB에서는 cycle.rack_id 외래키 하나가 rack을 가리키고, 자바에서는 cycle.rack이 외래키를 쓰는 주인이며 rack.cycles 목록은 비춰 보기만 하는 그림')
    f.panel(24, 58, 296, 182, 'DB', 'rest'); f.box(38, 100, 112, 118, 'cycle', sub='rack_id', size=16); f.box(222, 100, 84, 118, 'rack', sub='id', size=16); f.arrow(150, 159, 220, 159, '외래키')
    f.panel(340, 58, 356, 182, '자바', 'main'); f.box(354, 100, 96, 118, 'Cycle', size=16); f.box(586, 100, 96, 118, 'Rack', size=16)
    f.arrow(450, 130, 584, 130, tone='good'); f.text(517, 122, 'cycle.rack', 13, 'good', True, 'middle'); f.text(517, 148, '주인: 외래키를 써요', 13, 'good', False, 'middle')
    f.arrow(586, 188, 452, 188, tone='rest'); f.text(517, 180, 'rack.cycles', 13, 'rest', True, 'middle'); f.text(517, 206, '비춰 보기만 해요', 13, 'rest', False, 'middle')
    f.h = 256
    return f

@figure('jpa-12-2_어느_쪽을_바꿨나')
def f():
    f = Figure('자전거를 꽂은 세 방법', 236, '목록에만 넣으면 외래키가 NULL이고, 주인만 바꾸면 외래키는 바뀌지만 메모리의 목록은 0대이고, 양쪽을 바꾸면 둘 다 맞는 표')
    table(f, 24, 60, [('바꾼 곳', 272), ('DB의 외래키', 200), ('메모리의 목록', 200)], [
        ('rack.cycles 목록에만', 'NULL', '늘어남'), ('cycle.rack(주인)만', '1번 거치대', '0대'), ('park()로 양쪽', '1번 거치대', '늘어남')],
        tones={(0, 1): 'bad', (1, 2): 'bad', (2, 1): 'good', (2, 2): 'good'}, h=46)
    f.h = 242
    return f

@figure('jpa-12-3_한_대가_두_곳에')
def f():
    f = Figure('자전거는 한 대예요', 220, '옛 목록에서 빼지 않고 옮기면 두 거치대가 모두 한 대라고 하고, park로 옮기면 한 거치대만 한 대라고 하는 그림')
    for x, t, vs, tone in ((24, '옛 목록에서 빼지 않으면', ('1대', '1대'), 'bad'), (370, 'park()로 옮기면', ('1대', '0대'), 'good')):
        f.panel(x, 58, 326, 144, t, tone)
        for i, v in enumerate(vs): f.box(x + 16 + i * 150, 100, 142, 82, v, sub=f'{i + 1}번 거치대', tone=tone if i or tone == 'good' else tone, size=20)
    f.h = 218
    return f

@figure('jpa-12-4_목록이_주인이면')
def f():
    f = Figure('자전거 두 대를 꽂으며 저장하면', 270, 'JoinColumn을 붙인 일대다는 INSERT 3번 뒤에 외래키를 채우는 UPDATE 2번이 더 나가고, 아무것도 붙이지 않으면 연결 표에 INSERT 2번이 더 나가는 그림')
    for y, t, more, s in ((60, '@JoinColumn', 'UPDATE 2번', 'rack_id를 뒤늦게 채워요'), (162, '아무것도 안 붙임', 'INSERT 2번', '연결 표가 하나 더 생겨요')):
        f.box(24, y, 170, 84, t, size=15); f.arrow(194, y + 42, 222, y + 42); f.box(224, y, 200, 84, 'INSERT 3번', sub='거치대 1, 자전거 2', size=16); f.arrow(424, y + 42, 452, y + 42, tone='bad'); f.box(454, y, 242, 84, more, sub=s, tone='bad', size=16)
    f.h = 262
    return f

# ---------------------------------------------------------------- 13장
@figure('jpa-13-1_열마다_쓰는_곳은_하나')
def f():
    f = Figure('열마다 쓰는 필드는 하나예요', 236, 'RentalId.tenantId가 tenant_id 열을 쓰고 Rental.stationId가 station_id 열을 쓰며, Rental.station은 두 열을 읽기만 하는 그림')
    for y, a, c in ((68, 'RentalId.tenantId', 'tenant_id'), (156, 'Rental.stationId', 'station_id')):
        f.box(24, y, 184, 56, a, tone='good', size=15); f.arrow(208, y + 28, 286, y + 28, '쓰기', tone='good'); f.box(288, y, 144, 56, c, size=16); f.arrow(432, y + 28, 524, 140, '', tone='rest')
    f.box(526, 106, 170, 68, 'Rental.station', sub='읽기만 해요', tone='rest', size=15, dashed=True); f.h = 230
    return f

@figure('jpa-13-2_섞어도_시작이_안_돼요')
def f():
    f = Figure('연관은 두 열을 어떻게 다루나', 236, '연관이 두 열을 모두 쓰거나 하나만 읽기 전용으로 두면 애플리케이션 시작에 실패하고, 두 열을 모두 읽기만 하면 성공하는 표')
    table(f, 24, 60, [('매핑', 242), ('tenant_id', 130), ('place_id', 130), ('시작', 170)], [
        ('필드도 쓰고 연관도 써요', '쓰기', '쓰기', '× 실패'), ('겹치는 열만 읽기 전용', '읽기', '쓰기', '× 실패'), ('연관은 모두 읽기 전용', '읽기', '읽기', '○ 성공')],
        tones={(0, 3): 'bad', (1, 3): 'bad', (2, 3): 'good'}, h=46)
    f.h = 242
    return f

@figure('jpa-13-3_참조가_따라오지_않아요')
def f():
    f = Figure('번호와 참조가 어긋나는 순간', 272, '처음에는 S3와 시청이 맞고, 번호 필드만 바꾸고 flush하면 S4인데 참조는 여전히 시청이며, 새로 읽거나 departFrom을 쓰면 다시 맞는 표')
    table(f, 24, 60, [('한 일', 312), ('stationId', 160), ('station', 200)], [
        ('처음', 'S3', '시청'), ('stationId만 바꾸고 flush', 'S4', '시청'), ('새 트랜잭션에서 읽기', 'S4', '공원'), ('departFrom(도서관)', 'S2', '도서관')],
        tones={(1, 1): 'bad', (1, 2): 'bad', (3, 1): 'good', (3, 2): 'good'}, h=43)
    f.h = 272
    return f

@figure('jpa-13-4_다른_지역_이름이_붙어요')
def f():
    f = Figure('A 지역 대여 7건에 대여소 이름을 붙여요', 296, 'station_id만으로 조인하면 A 지역 대여가 A의 가람역과 B의 강변에 모두 붙어 11행이 되고, 두 열로 조인하면 가람역에만 붙어 7행이 되는 그림')
    for x, t, r, tone in ((24, '번호만으로 조인', '11행', 'bad'), (370, '지역과 번호로 조인', '7행', 'good')):
        f.panel(x, 58, 326, 222, t, tone); f.box(x + 16, 122, 96, 60, 'A / S1', sub='대여', size=15)
        f.box(x + 180, 94, 130, 52, 'A/S1 가람역', size=15); f.arrow(x + 112, 144, x + 178, 122, tone='good')
        f.box(x + 180, 160, 130, 52, 'B/S1 강변', tone='bad' if tone == 'bad' else 'rest', size=15, dashed=tone == 'good')
        if tone == 'bad': f.arrow(x + 112, 160, x + 178, 184, tone='bad')
        f.text(x + 163, 256, r, 20, tone, True, 'middle')
    f.h = 296
    return f

@figure('jpa-13-5_부모_키가_내_키의_앞부분')
def f():
    f = Figure('사진의 키는 대여의 키에 순번을 붙인 것', 210, '대여 A/T1의 키가 사진 두 장의 키 앞부분에 들어가고 순번 1과 2가 붙는 그림')
    f.box(24, 90, 170, 76, 'A / T1', sub='대여의 키', tone='main', size=17)
    for i, y in enumerate((64, 134)):
        f.arrow(194, 128, 262, y + 29, tone='main'); f.box(264, y, 170, 58, 'A / T1', sub='연관이 채워요', tone='main', size=16); f.text(446, y + 35, '+', 17, 'plain', True); f.box(468, y, 90, 58, str(i + 1), sub='순번', tone='now', size=16); f.text(576, y + 35, f'사진 {i + 1}의 키', 14, 'plain', True)
    f.h = 208
    return f

# ---------------------------------------------------------------- 14장
@figure('jpa-14-1_수명을_묻는_두_질문')
def f():
    f = Figure('부모가 사라지면 자식은?', 276, '부모가 사라져도 의미가 있는 자식은 cascade를 두지 않고, 의미가 없고 다른 부모가 가져갈 수 없는 자식만 ALL과 orphanRemoval을 켜는 갈림길')
    f.box(24, 64, 252, 60, '자식도 의미가 없어지나?', tone='main', size=15); f.arrow(276, 94, 372, 94, '아니요'); f.box(374, 64, 322, 60, 'cascade 없음', sub='결제 이력, 대여', size=16)
    f.arrow(150, 124, 150, 166, '예'); f.box(24, 168, 252, 60, '다른 부모가 가져가나?', tone='main', size=15); f.arrow(276, 184, 372, 164, '예'); f.box(374, 138, 322, 52, 'PERSIST까지만 검토', size=16)
    f.arrow(276, 212, 372, 232, '아니요', tone='good'); f.box(374, 204, 322, 56, 'ALL + orphanRemoval', sub='임시 사진', tone='good', size=16); f.h = 276
    return f

@figure('jpa-14-2_부모만_저장하면')
def f():
    f = Figure('한쪽만 persist했어요', 246, 'cascade가 있는 초안을 저장하면 사진 2장이 함께 저장되고, cascade가 없는 대여를 저장하면 결제는 0건인데 예외도 없고, 저장하지 않은 대여를 가리키는 결제는 예외가 나는 표')
    table(f, 24, 60, [('persist한 것', 200), ('딸린 것', 250), ('결과', 222)], [
        ('초안', '사진 2장, cascade 있음', '2장 저장'), ('대여', '결제 1건, cascade 없음', '0건, 예외 없음'), ('결제', '저장 안 한 대여', '예외')],
        tones={(0, 2): 'good', (1, 2): 'bad', (2, 2): 'now'}, h=48)
    f.h = 248
    return f

@figure('jpa-14-3_목록에서_빼면')
def f():
    f = Figure('목록을 바꿨을 때 나간 SQL', 246, 'orphanRemoval이 켜진 목록에서 빼면 DELETE 1번, 꺼진 목록을 비우면 SQL이 없고, 켜진 목록을 새 ArrayList로 바꾸면 예외가 나는 표')
    table(f, 24, 60, [('orphanRemoval', 160), ('한 일', 290), ('결과', 222)], [
        ('켬', '사진 하나를 뺌', 'DELETE 1번'), ('끔', '목록을 비움', 'SQL 없음'), ('켬', '새 ArrayList로 바꿈', '예외')],
        tones={(0, 2): 'good', (2, 2): 'bad'}, h=48)
    f.h = 248
    return f

@figure('jpa-14-4_지우는_네_방법')
def f():
    f = Figure('사진 세 장이 달린 초안을 지우면', 290, 'em.remove와 cascade는 DELETE 4번, 부모만 벌크로 지우면 외래키 오류, 자식 먼저 벌크로 지우면 DELETE 2번, DB의 삭제 규칙은 DELETE 1번인 표')
    table(f, 24, 60, [('방법', 332), ('SELECT', 160), ('DELETE', 180)], [
        ('em.remove + cascade', '2번', '4번'), ('벌크로 부모만', '', '외래키 오류'), ('벌크로 자식 먼저', '0번', '2번'), ('DB의 ON DELETE CASCADE', '1번', '1번')],
        tones={(0, 2): 'now', (1, 2): 'bad', (2, 2): 'good', (3, 2): 'good'}, h=46)
    f.h = 288
    return f

@figure('jpa-14-5_삭제가_위로_번져요')
def f():
    f = Figure('메모 하나를 지웠어요', 262, '메모가 하나뿐이던 대여는 메모와 함께 사라지고, 메모가 둘이던 대여는 다른 메모가 가리키고 있어서 외래키가 막는 그림')
    for x, t, tone, r in ((24, '메모가 하나뿐', 'bad', '대여도 사라짐'), (370, '메모가 둘', 'good', '외래키가 막음')):
        f.panel(x, 58, 326, 188, t, tone); f.box(x + 180, 120, 130, 60, '대여', tone=tone, size=17, dashed=tone == 'bad')
        f.box(x + 16, 96, 100, 44, '메모', tone='bad', size=15, dashed=True); f.arrow(x + 116, 120, x + 178, 140, tone='bad')
        if tone == 'good': f.box(x + 16, 160, 100, 44, '다른 메모', size=15); f.arrow(x + 116, 182, x + 178, 162, tone='good')
        f.text(x + 163, 230, r, 16, tone, True, 'middle')
    f.h = 262
    return f

# ---------------------------------------------------------------- 15장
@figure('jpa-15-1_선이_상자가_되는_순간')
def f():
    f = Figure('사용 시각은 어디에 넣을까요?', 256, '처음에는 이용자와 쿠폰을 숨은 연결 표로 잇고, 관계에 사용 시각이 생기면 발급된 쿠폰이라는 엔티티로 바꾸는 그림')
    f.text(24, 94, '처음', 14, 'rest', True); f.box(100, 62, 150, 56, '이용자', size=16); f.arrow(250, 90, 544, 90, '숨은 연결 표', tone='rest'); f.box(546, 62, 150, 56, '쿠폰', size=16)
    f.text(24, 200, '나중', 14, 'good', True); f.box(100, 168, 150, 56, '이용자', size=16); f.box(318, 156, 160, 80, '발급된 쿠폰', sub='사용 시각', tone='good', size=16); f.box(546, 168, 150, 56, '쿠폰', size=16)
    f.arrow(318, 196, 252, 196, tone='good'); f.arrow(478, 196, 544, 196, tone='good'); f.h = 252
    return f

@figure('jpa-15-2_하나를_바꾸는_값')
def f():
    f = Figure('쿠폰 세 장 중 하나를 바꾸면', 276, 'List 다대다에서 하나를 빼면 DELETE 1번과 INSERT 2번, Set 다대다는 DELETE 1번, 연결 엔티티에 사용 시각을 쓰면 UPDATE 1번이 나가는 그림')
    for i, (t, s, qs, tone) in enumerate((('다대다 List', '하나를 뺌', (('DELETE', '전부'), ('INSERT', ''), ('INSERT', '')), 'bad'), ('다대다 Set', '하나를 뺌', (('DELETE', '그 행만'),), 'good'), ('연결 엔티티', '사용 시각 기록', (('UPDATE', '그 행만'),), 'good'))):
        y = 60 + i * 68; f.box(24, y, 170, 56, t, sub=s, size=15); f.arrow(194, y + 28, 222, y + 28)
        for k, (q, n) in enumerate(qs): f.box(224 + k * 160, y, 150, 56, q, sub=n, tone=tone, size=15)
    f.h = 270
    return f

@figure('jpa-15-3_없는지_확인하러_가요')
def f():
    f = Figure('이용자 세 명을 읽었더니 SELECT 네 번', 270, '이용자 표에는 면허가 있는지 알려 주는 열이 없어서 LAZY여도 이용자마다 면허를 조회하고, 세 번째는 0행이라 null로 확인하는 그림')
    f.box(24, 120, 150, 72, '이용자 조회', sub='SELECT 1번', tone='main', size=15)
    for i, (n, r, t) in enumerate((('이용자 1', '면허 있음', 'plain'), ('이용자 2', '면허 있음', 'plain'), ('이용자 3', '0행 → null', 'now'))):
        y = 62 + i * 66; f.arrow(174, 156, 222, y + 27); f.box(224, y, 120, 54, n, size=15); f.arrow(344, y + 27, 480, y + 27, 'SELECT 1번', tone='bad'); f.box(482, y, 214, 54, r, tone=t, size=15)
    f.h = 266
    return f

@figure('jpa-15-4_세_전략의_표')
def f():
    f = Figure('같은 이용권을 담는 세 가지 표', 296, 'SINGLE_TABLE은 한 표에 모든 열을 두고, JOINED는 부모 표와 자식 표로 나누고, TABLE_PER_CLASS는 자식 표에 부모의 열까지 두는 그림')
    f.panel(24, 58, 214, 222, 'SINGLE_TABLE', 'main'); f.panel(253, 58, 214, 222, 'JOINED', 'main'); f.panel(482, 58, 214, 222, 'TABLE_PER_CLASS', 'main')
    obj(f, 38, 96, 186, '이용권', ['kind', 'price', ('minutes', 'now'), ('days', 'now')], tone='rest')
    obj(f, 267, 96, 186, '이용권', ['price'], tone='rest'); obj(f, 267, 172, 90, '1회권', ['minutes'], tone='rest'); obj(f, 363, 172, 90, '월정기', ['days'], tone='rest')
    obj(f, 496, 96, 186, '1회권', ['price, minutes'], tone='rest'); obj(f, 496, 172, 186, '월정기', ['price, days'], tone='rest'); f.h = 296
    return f

@figure('jpa-15-5_함께_바뀌는_묶음')
def f():
    f = Figure('함께 바뀌어야 하는 것까지가 한 묶음', 236, '초안과 임시 사진은 한 묶음이고, 대여와 대여소는 서로 다른 묶음이라 키나 단방향 연관으로만 가리키는 그림')
    f.panel(24, 58, 250, 162, '한 묶음', 'good'); f.box(40, 116, 90, 60, '초안', size=16); f.arrow(130, 146, 168, 146, tone='good'); f.box(170, 116, 88, 60, '사진', size=16)
    f.panel(306, 58, 150, 162, '묶음', 'main'); f.box(322, 116, 118, 60, '대여', size=16); f.arrow(456, 146, 544, 146, '키'); f.panel(546, 58, 150, 162, '다른 묶음', 'main'); f.box(562, 116, 118, 60, '대여소', size=16); f.h = 236
    return f
