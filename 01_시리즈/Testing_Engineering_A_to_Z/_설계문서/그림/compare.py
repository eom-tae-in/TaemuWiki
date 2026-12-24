"""비교표 노트의 그림. ✓는 '그 테스트가 정말 지나가거나 잡는다'는 뜻이에요. 근거는 저마다의 장에 있어요."""
from te_fig import Figure, figure, matrix

OK, NO = ('✓', 'good'), ('', 'rest')
H = lambda t: (t, 'now')

@figure('te-cmp-0_걱정에서_고르기')
def f():
    f = Figure('이름이 아니라 걱정에서 골라요', 346, '여섯 가지 걱정과 그것을 가장 먼저 확인할 방법을 이은 그림')
    for i, (q, a, t) in enumerate((('값이 틀릴까?', '계산만: 경계값', 'good'), ('두 번 일어날까?', '진짜 DB: 업무 키와 원장', 'main'), ('저장이 안 됐을까?', '커밋하고 새 연결로 읽기', 'main'), ('상대와 안 맞을까?', 'HTTP 스텁과 계약', 'shared'), ('몰리면 무너질까?', '정한 속도로 부하', 'now'), ('테스트가 못 잡을까?', '결함을 심어 보기', 'bad'))):
        y = 62 + i * 46
        f.text(24, y + 24, q, 15, 'plain', True); f.arrow(208, y + 19, 270, y + 19); f.box(270, y, 426, 38, a, tone=t, size=15)
    return f

@figure('te-cmp-1_지나가는_곳')
def f():
    return matrix('범위는 정말 지나가는 곳이에요', '', ('함수', '서비스', 'HTTP', 'DB', '상대 시스템'), [('단위', [OK, NO, NO, NO, NO]), ('컴포넌트', [OK, OK, H('일부'), NO, NO]), ('통합', [OK, OK, H('일부'), OK, H('스텁')]), ('계약', [NO, NO, OK, NO, H('모양만')]), ('E2E', [OK, OK, OK, OK, OK])],
                  '', '단위, 컴포넌트, 통합, 계약, E2E가 함수, 서비스, HTTP, DB, 상대 시스템 가운데 어디를 지나는지의 표', h=36, first=110)

@figure('te-cmp-2_값을_고르는_법')
def f():
    return matrix('방법마다 잘 찾는 실수가 달라요', '', ('갈래가 통째로', '이하와 미만', '조건의 충돌', '순서', '못 떠올린 값'), [('동등 분할', [OK, NO, NO, NO, NO]), ('경계값', [OK, OK, NO, NO, NO]), ('결정표', [OK, NO, OK, NO, NO]), ('쌍별 조합', [NO, NO, H('둘까지'), NO, NO]), ('상태 전이', [NO, NO, NO, OK, NO]), ('속성 기반', [OK, H('넓게'), H('넓게'), H('모형으로'), OK])],
                  '', '동등 분할, 경계값, 결정표, 쌍별, 상태 전이, 속성 기반이 잘 찾는 실수의 표', h=36, first=110)

@figure('te-cmp-3_대역의_일')
def f():
    return matrix('대역은 이름보다 하는 일로 나눠요', '', ('정한 답을 줌', '기억함', '부른 것을 적음', '진짜 코드가 돎'), [('Stub', [OK, NO, NO, NO]), ('Fake', [H('기억한 대로'), OK, NO, H('간단한 것')]), ('Spy', [NO, NO, OK, OK]), ('Mock', [OK, NO, OK, NO])],
                  '', 'Stub, Fake, Spy, Mock이 답을 주는지, 기억하는지, 부른 것을 적는지, 진짜 코드가 도는지의 표', h=38, first=90)

@figure('te-cmp-4_스프링은_어디까지')
def f():
    return matrix('애너테이션마다 켜지는 곳이 달라요', '', ('JSON', '서비스', 'SQL', '커밋', '톰캣'), [('new로 직접', [NO, OK, NO, NO, NO]), ('@WebMvcTest', [OK, H('가짜'), NO, NO, NO]), ('@DataJpaTest', [NO, NO, OK, H('되돌림'), NO]), ('전체 + MockMvc', [OK, OK, OK, H('하기 나름'), NO]), ('전체 + 실제 포트', [OK, OK, OK, OK, OK])],
                  '', '직접 생성, WebMvcTest, DataJpaTest, 전체와 MockMvc, 전체와 실제 포트에서 켜지는 부분의 표', h=36, first=150)

@figure('te-cmp-5_누구에게_보이나')
def f():
    return matrix('같은 저장도 누가 읽느냐에 따라 달라요', '여기까지 했을 때', ('같은 세션', '같은 트랜잭션 SQL', '새 연결', '문이 열림'), [('save만', [OK, NO, NO, NO]), ('flush', [OK, OK, NO, NO]), ('커밋', [OK, OK, OK, NO]), ('커밋 뒤 작업', [OK, OK, OK, OK])],
                  '', 'save, flush, 커밋, 커밋 뒤 작업까지 했을 때 같은 세션, 같은 트랜잭션, 새 연결, 외부 장치에서 보이는지의 표', h=38, first=140)

@figure('te-cmp-6_대신하면_안_보이는_것')
def f():
    return matrix('대신한 것이 진짜와 다른 자리는 안 보여요', '', ('판단', '유일 키', '잠금', 'JSON', '상대의 변경'), [('메모리', [OK, H('흉내'), NO, NO, NO]), ('H2', [OK, OK, H('다름'), NO, NO]), ('컨테이너', [OK, OK, OK, NO, NO]), ('HTTP 스텁', [OK, NO, NO, OK, NO]), ('계약', [NO, NO, NO, OK, OK])],
                  '', '메모리 저장소, H2, 컨테이너, HTTP 스텁, 계약이 볼 수 있는 것의 표', h=36, first=110)

@figure('te-cmp-7_묻는_것이_달라요')
def f():
    f = Figure('다섯 방법은 서로 다른 것을 물어요', 300, '커버리지, 변이, 심은 결함, 생성 입력, 유출 결함이 저마다 묻는 질문')
    for i, (n, q, t) in enumerate((('커버리지', '이 줄을 지나갔나요?', 'rest'), ('변이', '식을 바꾸면 누가 알아채나요?', 'main'), ('심은 결함', '우리가 겁내는 사고를 막나요?', 'good'), ('생성 입력', '떠올리지 못한 값은요?', 'main'), ('유출 결함', '그래도 새어 나간 것은요?', 'bad'))):
        y = 62 + i * 46
        f.box(24, y, 140, 38, n, tone=t, size=15); f.text(188, y + 24, q, 15, 'plain', False)
    return f

@figure('te-cmp-8_실패하면_할_일')
def f():
    f = Figure('언제 실패했느냐에 따라 할 일이 달라요', 206, '기능, 부하, 복구, 배포 직후 점검이 실패했을 때 할 일')
    for i, (n, a, t) in enumerate((('기능', '고치고 다시', 'main'), ('부하', '목표와 환경부터', 'main'), ('복구', '배포를 멈춤', 'now'), ('배포 직후', '되돌리기 먼저', 'bad'))):
        x = 24 + i * 172
        f.box(x, 68, 156, 46, n, tone=t, size=15); f.arrow(x + 78, 114, x + 78, 136, tone=t); f.box(x, 136, 156, 44, a, tone='plain', size=14)
        if i < 3: f.arrow(x + 156, 91, x + 172, 91)
    return f

@figure('te-cmp-9_한_번만_지키는_자리')
def f():
    f = Figure('이음새마다 한 번만 지키는 방법을 정했어요', 214, '승인은 조건 업데이트와 멱등 키, 문은 커밋 뒤 한 번, 정산은 잠금과 더하기만 하는 원장, 보상은 Outbox와 대여 키로 지키는 흐름')
    for i, (n, a, b) in enumerate((('승인', '조건 UPDATE', '멱등 키'), ('문', '커밋 뒤 한 번', '모르면 물음'), ('정산', '대여를 잠금', '더하기만'), ('보상', 'Outbox', '대여마다 한 번'))):
        x = 24 + i * 172
        f.box(x, 66, 156, 44, n, tone='main', size=16)
        for k, t in enumerate((a, b)): f.box(x, 120 + k * 40, 156, 34, t, tone='good', size=14)
        if i < 3: f.arrow(x + 156, 88, x + 172, 88)
    return f
