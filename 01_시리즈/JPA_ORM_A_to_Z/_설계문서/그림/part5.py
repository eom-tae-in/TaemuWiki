"""5부(16~19장)의 그림. 값은 _실습/기록/mysql/16-*.txt ~ 19-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

# ---------------------------------------------------------------- 16장
@figure('jpa-16-1_매핑이_통역해요')
def f():
    f = Figure('매핑이 자바의 이름을 표의 이름으로 옮겨요', 250, 'JPQL의 Rental, r.riderId, r.feeKrw가 매핑을 거쳐 SQL의 rental, rider_id, fee_krw로 바뀌는 그림')
    f.panel(24, 58, 220, 176, 'JPQL', 'main'); f.panel(476, 58, 220, 176, 'SQL', 'rest'); f.box(300, 96, 120, 122, '매핑', tone='good', size=17)
    for i, (a, b) in enumerate((('Rental', 'rental'), ('r.riderId', 'rider_id'), ('r.feeKrw', 'fee_krw'))):
        y = 96 + i * 44; f.box(38, y, 192, 34, a, size=15); f.arrow(230, y + 17, 298, y + 17); f.arrow(420, y + 17, 488, y + 17); f.box(490, y, 192, 34, b, size=15)
    f.h = 250
    return f

@figure('jpa-16-2_점_하나를_더_찍으면')
def f():
    f = Figure('자전거 두 대, 한 대는 거치대가 없어요', 256, 'c.rack.id는 조인 없이 2행, c.rack.name은 join이 생겨 1행, left join을 직접 쓰면 2행인 표')
    table(f, 24, 60, [('고른 것', 262), ('SQL에 생긴 조인', 230), ('결과', 180)], [
        ('c.rack.id', '없음', '2행'), ('c.rack.name', 'join', '1행'), ('left join c.rack k', 'left join', '2행')],
        tones={(0, 2): 'good', (1, 1): 'bad', (1, 2): 'bad', (2, 2): 'good'}, h=48)
    f.h = 248
    return f

@figure('jpa-16-3_비어_있는_요금을_세면')
def f():
    f = Figure('S3에는 타는 중인 대여 하나뿐이에요', 212, '요금이 NULL인 대여 한 건을 집계하면 count(r)은 1, count(r.feeKrw)는 0, sum과 avg는 null이 되는 그림')
    table(f, 24, 74, [('대여', 90), ('요금', 90)], [('R06', 'NULL')], tones={(0, 1): 'now'}, h=48); f.arrow(204, 124, 238, 124)
    for i, (k, v, t) in enumerate((('count(r)', '1', 'plain'), ('count(r.feeKrw)', '0', 'now'), ('sum(r.feeKrw)', 'null', 'bad'), ('avg(r.feeKrw)', 'null', 'bad'))):
        x, y = 240 + i % 2 * 232, 62 + i // 2 * 68; f.box(x, y, 224, 58, v, sub=k, tone=t, size=17)
    f.h = 206
    return f

@figure('jpa-16-4_거르는_때가_달라요')
def f():
    f = Figure('where는 묶기 전, having은 묶은 뒤', 200, 'A 지역 대여 7행을 where로 반납만 남겨 6행으로 줄이고, 대여소로 묶어 S1 4건과 S2 2건을 만든 뒤, having으로 묶음을 거르는 그림')
    for i, (t, s, c) in enumerate((('7행', 'A 지역 대여', 'plain'), ('6행', '반납한 것만', 'main'), ('S1 4건, S2 2건', '대여소별 묶음', 'plain'), ('2묶음', '2건 이상만', 'main'))):
        x, w = ((24, 110), (222, 110), (420, 126), (584, 112))[i]; f.box(x, 100, w, 66, t, sub=s, tone=c, size=15)
    f.arrow(134, 133, 220, 133, 'where', tone='main'); f.arrow(332, 133, 418, 133, 'group by'); f.arrow(546, 133, 582, 133, tone='main'); f.text(564, 88, 'having', 14, 'main', False, 'middle'); f.h = 190
    return f

# ---------------------------------------------------------------- 17장
@figure('jpa-17-1_이름이_조건이_돼요')
def f():
    f = Figure('findByIdTenantIdAndStationNameKo', 200, '메서드 이름을 find, IdTenantId, And, StationNameKo로 쪼개서 조회, id.tenantId 조건, and, station.nameKo 조건으로 바꾸는 그림')
    for x, w, a, b, t in ((24, 104, 'find…By', '조회', 'rest'), (140, 190, 'IdTenantId', 'id.tenantId = ?', 'main'), (342, 80, 'And', 'and', 'rest'), (434, 262, 'StationNameKo', 'station.nameKo = ?', 'main')):
        f.box(x, 62, w, 44, a, tone=t, size=15); f.arrow(x + w / 2, 106, x + w / 2, 130, tone=t); f.box(x, 132, w, 44, b, size=15)
    f.h = 194
    return f

@figure('jpa-17-2_어디서_끊을까')
def f():
    f = Figure('StationNameKo를 어디서 끊을까요?', 236, 'stationNameKo라는 필드가 없고, stationName과 ko로 나눠도 없고, station과 nameKo로 나누면 찾는 그림')
    for i, (ps, ok) in enumerate(((('stationNameKo',), False), (('stationName', 'ko'), False), (('station', 'nameKo'), True))):
        y = 60 + i * 56; x = 24
        for k, p in enumerate(ps):
            w = 380 if len(ps) == 1 else (250, 122)[k] if i == 1 else (170, 202)[k]
            f.box(x, y, w, 44, p, tone='good' if ok else 'rest', size=15); x += w + 8
        f.arrow(412, y + 22, 456, y + 22, tone='good' if ok else 'rest'); mark(f, 476, y + 27, ok, '찾았어요' if ok else '그런 필드가 없어요')
    f.h = 230
    return f

@figure('jpa-17-3_저장소_뒤에_있는_것')
def f():
    f = Figure('인터페이스 자리에는 프록시가 있어요', 316, '우리 코드가 RentalRepository 프록시를 부르면 save는 SimpleJpaRepository로, findBy는 이름에서 만든 쿼리로, Query는 우리가 쓴 쿼리로, 직접 만든 메서드는 구현 클래스로 가고 모두 EntityManager로 모이는 그림')
    f.box(24, 146, 150, 70, '저장소 프록시', sub='$ProxyN', tone='main', size=15)
    for i, (a, b) in enumerate((('save, findById', 'SimpleJpaRepository'), ('findBy…', '이름에서 만든 쿼리'), ('@Query', '우리가 쓴 쿼리'), ('직접 만든 메서드', 'RentalBillingImpl'))):
        y = 60 + i * 61; f.arrow(174, 181, 214, y + 25); f.box(216, y, 288, 50, b, sub=a, size=15); f.arrow(504, y + 25, 544, 181)
    f.box(546, 146, 150, 70, 'EntityManager', tone='good', size=15); f.h = 312
    return f

@figure('jpa-17-4_오타가_드러나는_때')
def f():
    f = Figure('citty라고 잘못 썼어요', 226, '메서드 이름과 JPQL의 오타는 시작할 때 드러나고, 네이티브 SQL의 오타는 메서드를 부를 때에야 드러나는 표')
    table(f, 24, 60, [('쓴 곳', 312), ('시작할 때', 180), ('부를 때', 180)], [
        ('메서드 이름', '× 실패', ''), ('@Query의 JPQL', '× 실패', ''), ('@Query의 네이티브 SQL', '통과', '× 실패')],
        tones={(0, 1): 'good', (1, 1): 'good', (2, 2): 'bad'}, h=44)
    f.h = 234
    return f

@figure('jpa-17-5_읽고_하나씩_지워요')
def f():
    f = Figure('deleteByCity("가람")', 150, 'deleteBy는 DELETE 한 문장이 아니라 먼저 2행을 읽고 한 행씩 두 번 지우는 그림')
    for i, (t, s, c) in enumerate((('SELECT', '2행', 'plain'), ('DELETE', '1행', 'bad'), ('DELETE', '1행', 'bad'))):
        x = 24 + i * 232; f.box(x, 62, 208, 62, t, sub=s, tone=c, size=16)
        if i: f.arrow(x - 24, 93, x - 2, 93)
    f.h = 142
    return f

# ---------------------------------------------------------------- 18장
@figure('jpa-18-1_지켜볼_것인가')
def f():
    f = Figure('대여 7행을 읽어 화면에 보여 줘요', 226, '엔티티로 읽으면 대여 7개와 대여소 3개가 스냅샷과 함께 영속성 컨텍스트에 남고, DTO로 읽으면 바로 응답이 되는 그림')
    for y, t, tone in ((62, '엔티티', 'main'), (144, 'DTO', 'good')):
        f.text(24, y + 36, t, 15, tone, True); f.box(100, y, 110, 60, '7행', size=16); f.box(586, y, 110, 60, '응답', size=16)
    f.arrow(210, 92, 258, 92, tone='main'); f.box(260, 58, 278, 68, '영속성 컨텍스트', sub='대여 7 + 대여소 3, 스냅샷까지', tone='main', size=15); f.arrow(538, 92, 584, 92, tone='main'); f.arrow(210, 174, 584, 174, tone='good'); f.h = 220
    return f

@figure('jpa-18-2_읽은_열과_남은_엔티티')
def f():
    f = Figure('대여 7건을 여섯 방법으로 읽으면', 300, '엔티티로 읽으면 열 10개를 읽고 엔티티 10개가 남고, Object 배열, Tuple, 생성자 표현식, record, 네이티브 SQL은 모두 열 3개에 엔티티 0개인 표')
    table(f, 24, 60, [('방법', 332), ('읽은 열', 160), ('남은 엔티티', 180)], [
        ('엔티티', '10', '10'), ('Object[]', '3', '0'), ('Tuple', '3', '0'), ('생성자 표현식', '3', '0'), ('record로 받기', '3', '0'), ('네이티브 SQL', '3', '0')],
        tones={(0, 1): 'now', (0, 2): 'now'}, h=34)
    f.h = 306
    return f

@figure('jpa-18-3_실패하는_때')
def f():
    f = Figure('안 맞는 DTO는 언제 실패하나', 190, '생성자 인자 순서가 다르면 쿼리를 만들 때 실패하고, NULL을 int로 받으면 NULL이 있는 행을 만났을 때 실패하는 표')
    table(f, 24, 60, [('어긋난 것', 292), ('쿼리를 만들 때', 170), ('실행할 때', 210)], [
        ('생성자의 인자 순서', '× 실패', ''), ('NULL 요금을 int로', '통과', '× NULL을 만나면')],
        tones={(0, 1): 'good', (1, 2): 'bad'}, h=46)
    f.h = 190
    return f

@figure('jpa-18-4_이름만_프로젝션')
def f():
    f = Figure('인터페이스로 받으면 몇 열을 읽나', 190, '닫힌 프로젝션은 rider_id와 fee_krw 2열만 읽고, 중첩 프로젝션은 fee_krw와 station의 모든 열까지 4열을 읽는 표')
    table(f, 24, 60, [('인터페이스', 150), ('SQL이 읽은 것', 382), ('열', 140)], [
        ('닫힌', 'rider_id, fee_krw', '2'), ('중첩', 'fee_krw + station의 모든 열', '4')],
        tones={(0, 2): 'good', (1, 1): 'bad', (1, 2): 'bad'}, h=46)
    f.h = 190
    return f

@figure('jpa-18-5_더할_것이_없으면')
def f():
    f = Figure('대여소별 청구액', 272, 'S1은 2000, S2는 500이고, 반납이 없는 S3과 S4는 sum이 null이라서 coalesce로 0을 만드는 표')
    table(f, 24, 60, [('대여소', 212), ('sum(r.feeKrw)', 210), ('coalesce(…, 0)', 250)], [
        ('S1 가람역', '2000', '2000'), ('S2 도서관', '500', '500'), ('S3 시청', 'null', '0'), ('S4 공원', 'null', '0')],
        tones={(2, 1): 'bad', (3, 1): 'bad', (2, 2): 'good', (3, 2): 'good'}, h=42)
    f.h = 270
    return f

# ---------------------------------------------------------------- 19장
@figure('jpa-19-1_필수와_선택')
def f():
    f = Figure('지역은 선택 조건이 아니에요', 270, '지역은 메서드의 필수 인자로 언제나 where에 들어가고, 선택 조건 다섯 가지는 값이 있는 것만 where에 들어가며, 정렬은 허용 목록을 거쳐 order by에 들어가는 그림')
    for i, (t, s, c, l) in enumerate((('지역', '필수 인자', 'good', '언제나'), ('선택 조건 다섯', 'RentalFilter', 'main', '값이 있으면'), ('정렬', '허용 목록', 'main', '목록에 있으면'))):
        y = 60 + i * 66; f.box(24, y, 200, 54, t, sub=s, tone=c, size=15); f.arrow(224, y + 27, 368, (100, 128, 219)[i], tone=c); f.text(296, (76, 124, 208)[i], l, 13, c, False, 'middle')
    f.box(370, 72, 140, 82, 'where', size=17); f.box(370, 192, 140, 54, 'order by', size=17); f.arrow(510, 113, 566, 148); f.arrow(510, 219, 566, 172); f.box(568, 124, 128, 72, '쿼리 하나', tone='good', size=16); f.h = 264
    return f

@figure('jpa-19-2_넘긴_조건만_들어가요')
def f():
    f = Figure('where에 들어간 조건', 210, '조건 없이 검색하면 지역만 들어가 7건이고, 다섯 조건을 모두 주면 지역과 대여소, 이용자, 상태, 날짜, 미납이 모두 들어가 R04 한 건인 그림')
    for y, t, cs, r in ((62, '조건 없음', ('지역',), '7건'), (134, '모두 줌', ('지역', '대여소', '이용자', '상태', '날짜', '미납'), 'R04')):
        f.text(24, y + 32, t, 14, 'plain', True)
        for i, c in enumerate(cs): f.box(112 + i * 80, y, 74, 52, c, tone='good' if i == 0 else 'main', size=14)
        f.arrow(592, y + 26, 618, y + 26); f.box(620, y, 76, 52, r, size=16)
    f.h = 206
    return f

@figure('jpa-19-3_빠뜨린_지역')
def f():
    f = Figure('U1의 반납을 찾아요', 210, 'inTenant 조각을 빠뜨리면 A 지역 네 건에 B/R02가 섞이고, 붙이면 A 지역 네 건만 나오는 그림')
    for y, t, ids, tone in ((62, 'inTenant 없음', ('A/R01', 'A/R02', 'A/R04', 'A/R07', 'B/R02'), 'bad'), (134, 'inTenant 있음', ('A/R01', 'A/R02', 'A/R04', 'A/R07'), 'good')):
        f.text(24, y + 32, t, 14, tone, True)
        for i, c in enumerate(ids): f.box(156 + i * 109, y, 102, 52, c, tone='bad' if c[0] == 'B' else 'plain', size=15)
    f.h = 206
    return f
