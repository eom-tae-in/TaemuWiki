"""15장의 그림. 값은 _실습/results/15.*.json 에서 읽어요 (변동 값은 저장된 실행 결과)"""
import re
from 공통 import Fig, 결과
계획 = lambda k, n, e='pg': '\n'.join(r[0] for r in 결과(k, e, n))
won = lambda v: f'{float(v):,.0f}'
비용 = lambda s, 이름: float(re.search(이름 + r'.*?cost=[\d.]+\.\.([\d.]+)', s)[1])
추정 = lambda s, 이름: int(re.search(이름 + r'.*?cost=\S+ rows=(\d+)', s)[1])

# ── 대표: 갈림길 ──────────────────────────────────────────────
하루, 한달, 두달 = (계획('15-05', n) for n in range(3))
전체 = 비용(두달, 'Seq Scan'); 표 = [('하루', 추정(하루, 'Index Scan'), 비용(하루, 'Index Scan')), ('한 달', 추정(한달, 'Index Scan'), 비용(한달, 'Index Scan')), ('두 달', 추정(두달, 'Seq Scan'), None)]
f = Fig('찾는 줄이 많으면 전체 읽기가 싸요', 900, f'PostgreSQL이 계산한 비용. 하루 치는 인덱스 {won(표[0][2])}, 한 달 치는 인덱스 {won(표[1][2])}로 전체 읽기 {won(전체)}보다 싸서 인덱스를 쓰고, 두 달 치는 전체 읽기를 고르는 막대')
w = .14; X = 210; 선 = X + 전체 * w
f.text(24, 78, '찾는 기간', 14, 'rest', True); f.text(X, 78, '인덱스로 읽는 비용', 14, 'rest', True); f.text(선 + 8, 78, f'전체 읽기 {won(전체)}', 14, 'shared', True)
for i, (t, n, c) in enumerate(표):
    y = 92 + i * 52; f.text(24, y + 17, t, 16, 'plain', True); f.text(24, y + 36, f'{won(n)}줄', 13.5, 'rest')
    v = c if c is not None else 전체 * 1.04
    f.box(X, y, max(4, v * w), 38, '더 비쌈' if c is None else won(c) if v * w > 80 else '', tone='bad' if c is None else 'good')
    if v * w <= 80: f.text(X + v * w + 10, y + 25, won(c), 15, 'good', True)
    f.text(선 + 30, y + 25, '전체 읽기' if c is None else '인덱스', 17, 'shared' if c is None else 'good', True)
f.line(선, 86, 선, 92 + 3 * 52 - 8, 'shared', width=2.5)
f.end(252)
f.save('DB-15_많아지면_전체가_싸요')

# ── 15.1 요약에서 계획까지 ────────────────────────────────────
f = Fig('요약만 보고 계획을 골라요', 900, f'시작 시각의 통계로 하루 치를 {표[0][1]}줄로 어림하고, 인덱스 비용 {won(표[0][2])}과 전체 읽기 비용 {won(전체)}을 견줘 인덱스를 고르는 순서')
칸 = [('통계', '시각의 분포', 'plain'), ('줄 수 어림', f'하루 {won(표[0][1])}줄', 'main'), ('비용 계산', f'{won(표[0][2])} : {won(전체)}', 'main'), ('계획', '인덱스', 'good')]
for i, (a, b, t) in enumerate(칸):
    x = 24 + i * 176; f.text(x + 72, 84, a, 14.5, 'rest', True, 'middle'); f.box(x, 94, 144, 52, b, tone=t, size=16)
    if i < 3: f.arrow(x + 148, 120, x + 172, 120)
f.end(166)
f.save('DB-15_요약에서_계획까지')

# ── 15.2 모를 때와 알 때 ──────────────────────────────────────
가, 나 = 결과('15-02', 'mysql', 0)[0][10], 결과('15-02', 'mysql', 2)[0][10]
f = Fig('모르면 10%, 알려 주면 90%', 900, f'MySQL이 ride_state가 CLOSED인 줄을 처음에는 {float(가):g}%로 어림하고, 히스토그램을 만든 뒤에는 {float(나):g}%로 어림하는 막대. 실제는 90%')
for i, (t, v, tone) in enumerate((('처음', 가, 'bad'), ('히스토그램 뒤', 나, 'good'), ('실제', 90, 'rest'))):
    y = 66 + i * 44; v = float(v); f.text(24, y + 23, t, 15, 'plain', True); f.box(156, y, v * 5, 34, '', tone=tone); f.text(164 + v * 5, y + 23, f'{v:g}%', 16, tone, True)
f.end(208)
f.save('DB-15_모르면_십_퍼센트')

# ── 15.3 곱셈의 함정 ──────────────────────────────────────────
a, b = (int(re.search(r'cost=\S+ rows=(\d+)', 계획('15-03', n))[1]) for n in (0, 1)); 실제 = int(re.search(r'actual time=\S+ rows=(\d+)', 계획('15-03', 0))[1])
f = Fig('함께 움직이는 두 열을 곱하면 틀려요', 900, f'타는 중인 대여와 요금 없는 대여가 우연히 겹친다고 보면 {a}줄이지만, 실제로는 같은 줄이라 {실제}줄인 비교')
f.text(24, 82, '곱셈이 그린 모습', 15, 'bad', True); f.box(24, 94, 200, 56, '', tone='plain'); f.box(196, 122, 200, 56, '', tone='plain'); f.box(196, 122, 28, 28, '', tone='bad')
f.text(108, 128, 'OPEN', 15, 'plain', True, 'middle'); f.text(310, 156, '요금 없음', 15, 'plain', True, 'middle'); f.text(24, 206, f'겹침 {won(a)}줄', 16, 'bad', True)
f.text(450, 82, '실제 데이터', 15, 'good', True); f.box(450, 94, 246, 84, '', tone='good'); f.box(458, 102, 230, 68, 'OPEN = 요금 없음', tone='good'); f.text(450, 206, f'겹침 {won(실제)}줄', 16, 'good', True)
f.end(222)
f.save('DB-15_곱하면_틀려요')

# ── 15.4 비용의 합 ────────────────────────────────────────────
쪽, 줄 = 925, 100000; 몫 = [('페이지', 쪽 * 1.0, '925 × 1'), ('줄 꺼내기', 줄 * .01, '100,000 × 0.01'), ('조건 확인', 줄 * .0025, '100,000 × 0.0025')]
assert sum(m[1] for m in 몫) == 전체 == 비용(계획('15-03', 0), 'Seq Scan')
f = Fig(f'세 가지를 더하면 {won(전체)}', 900, '페이지 925, 줄 꺼내기 1,000, 조건 확인 250을 더해 비용 2,175가 되는 막대')
x = 24
for (t, v, s), tone in zip(몫, ('main', 'shared', 'good')):
    W = v * .26; f.box(x, 72, W - 4, 48, won(v), tone=tone, size=17); f.text(x + 2, 142, t, 14.5, tone, True); f.text(x + 2, 162, s, 13.5, 'rest'); x += W
f.end(178)
f.save('DB-15_비용은_더하기')

# ── 15.5 세 가지 조인 ─────────────────────────────────────────
f = Fig('같은 짝을 찾는 세 가지 길', 900, '이용자 U1, U2, U3과 대여 네 건을 중첩 루프는 이용자마다 인덱스로 찾아가고, 해시 조인은 서랍을 만들어 대여를 넣어 보고, 병합 조인은 나란히 정렬해 함께 내려가는 비교')
이용자 = ('U1', 'U2', 'U3'); 대여 = (('R01', 'U1'), ('R02', 'U1'), ('R03', 'U2'), ('R05', 'U3'))
for k, (h, s) in enumerate((('중첩 루프', '한 명씩 찾아가기'), ('해시 조인', '서랍 만들어 열어 보기'), ('병합 조인', '정렬해 나란히 읽기'))):
    x = 24 + k * 234; f.panel(x, 62, 214, 226, '', 'plain'); f.text(x + 12, 88, h, 16, 'main', True); f.text(x + 12, 109, s, 13.5, 'rest')
    섞음 = (대여[2], 대여[0], 대여[3], 대여[1]) if k == 1 else 대여
    for i, (r, u) in enumerate(섞음): f.box(x + 114, 122 + i * 40, 90, 32, f'{r} {u}', tone='plain', size=14)
    if k == 2:
        for u, y, h2 in (('U1', 122, 72), ('U2', 202, 32), ('U3', 242, 32)): f.box(x + 30, y, 50, h2, u, tone='main', size=14.5); f.line(x + 80, y + h2 / 2, x + 114, y + h2 / 2, 'good', width=2.5)
        f.arrow(x + 17, 124, x + 17, 274, tone='good'); continue
    자리 = {u: [122 + i * 40 + 16 for i, (r, v) in enumerate(섞음) if v == u] for u in 이용자}
    uy = {'U1': 142, 'U2': 202, 'U3': 242}
    if k == 1: f.box(x + 8, 120, 62, 160, '', tone='shared', dashed=True)
    for u in 이용자:
        f.box(x + 14, uy[u] - 16 + (0 if k != 1 else 0), 50, 32, u, tone='shared' if k == 1 else 'main', size=14.5)
        for y in 자리[u]: f.line(x + 66, uy[u], x + 112, y, 'good', width=2)

f.end(300)
f.save('DB-15_세_가지_조인')

# ── 15.6 순서 ─────────────────────────────────────────────────
ms = [float(re.search(r'actual time=[\d.]+\.\.([\d.]+)', 계획('15-07', n, 'mysql'))[1]) for n in (-2, -1)]
f = Fig('먼저 거르면 20번만 찾아가요', 900, f'이용자에서 GOLD 20명을 먼저 고르면 대여를 20번 찾아 {ms[0]:.0f}ms, 대여를 먼저 읽으면 이용자를 100,000번 찾아 {ms[1]:.0f}ms인 비교')
for y, a, b, c, tone in ((72, '이용자 먼저', 'GOLD 20명', '대여를 20번 찾기', 'good'), (134, '대여 먼저', '대여 100,000건', '이용자를 100,000번 찾기', 'bad')):
    f.text(24, y + 28, a, 15.5, tone, True); f.box(130, y, 160, 44, b, tone='main'); f.arrow(294, y + 22, 334, y + 22); f.box(340, y, 226, 44, c, tone=tone); f.text(696, y + 29, f'{ms[0 if tone == "good" else 1]:.0f}ms', 19, tone, True, 'end')
f.end(196)
f.save('DB-15_먼저_거르기')

# ── 15.7 메모리를 넘친 정렬 ───────────────────────────────────
디스크 = int(re.search(r'Disk: (\d+)kB', 계획('15-08', 1))[1]); 메모리 = int(re.search(r'Memory: (\d+)kB', 계획('15-08', 2))[1])
f = Fig('4MB를 넘치면 디스크로 가요', 900, f'work_mem이 4MB면 정렬 조각 {디스크}kB를 디스크에 쓰고, 64MB면 {메모리}kB를 모두 메모리에서 정렬하는 비교')
f.text(24, 98, '4MB', 17, 'bad', True); f.box(100, 72, 160, 44, '조각마다 정렬', tone='main'); f.arrow(264, 94, 300, 94, tone='bad'); f.box(306, 72, 210, 44, f'디스크에 {won(디스크)}kB', tone='bad'); f.arrow(520, 94, 556, 94, tone='bad'); f.box(562, 72, 134, 44, '합치기', tone='main')
f.text(24, 158, '64MB', 17, 'good', True); f.box(100, 132, 416, 44, f'메모리 {won(메모리)}kB에서 한 번에 정렬', tone='good')
f.end(196)
f.save('DB-15_메모리를_넘치면')

# ── 15.8 낡은 통계 ────────────────────────────────────────────
쪽수 = [int(re.search(r'shared hit=(\d+)', 계획('15-10', n))[1]) for n in (0, 1)]; 시간 = [float(re.search(r'Execution Time: ([\d.]+)', 계획('15-10', n))[1]) for n in (0, 1)]
본 = [int(re.search(r'job_state on job j\s+\(cost=\S+ rows=(\d+)', 계획('15-10', n))[1]) for n in (0, 1)]; 진짜 = int(re.search(r'job_state on job j.*?actual time=\S+ rows=(\d+)', 계획('15-10', 0))[1])
f = Fig(f'{본[0]}줄인 줄 알았는데 {won(진짜)}줄이었어요', 900, f'통계가 낡으면 대기 일감을 {본[0]}줄로 보고 이용자 찾기를 {진짜}번 되풀이해 {쪽수[0]}쪽을 요청하고, 새 통계면 {본[1]}줄로 보고 기억해 두기를 골라 {쪽수[1]}쪽을 요청하는 비교')
for x, h in ((24, '통계'), (130, '일감 추정'), (262, '이용자 찾기'), (420, '페이지 요청')): f.text(x, 80, h, 14, 'rest', True)
for i, (t, m, tone) in enumerate((('낡음', '5,000번', 'bad'), ('새로', '997번 + 기억', 'good'))):
    y = 92 + i * 52; f.text(24, y + 26, t, 16, tone, True); f.box(130, y, 110, 40, f'{won(본[i])}줄', tone=tone); f.box(262, y, 136, 40, m, tone='plain'); W = 쪽수[i] * 190 / 쪽수[0]; f.box(420, y, W, 40, won(쪽수[i]) if W > 90 else '', tone=tone)
    if W <= 90: f.text(428 + W, y + 26, won(쪽수[i]), 15, tone, True)
    f.text(696, y + 26, f'{시간[i]:.0f}ms', 16, tone, True, 'end')
f.end(200)
f.save('DB-15_낡은_통계')

# ── 15.9 비용과 시간 ──────────────────────────────────────────
c = [float(re.search(r'cost=(\S+) rows', 계획('15-12', n, 'mysql'))[1]) for n in (0, 1)]; t = [float(re.search(r'actual time=[\d.]+\.\.([\d.]+)', 계획('15-12', n, 'mysql'))[1]) for n in (0, 1)]
f = Fig('더 비싸다던 계획이 더 빨랐어요', 900, f'MySQL에서 중첩 루프는 비용 {c[0]:.0f}에 {t[0]:.0f}ms, 해시 조인은 비용 {c[1]:.0f}에 {t[1]:.0f}ms인 비교')
f.text(190, 82, '추정 비용', 14, 'rest', True); f.text(370, 82, '실제 시간', 14, 'rest', True)
for i, n in enumerate(('중첩 루프', '해시 조인')):
    y = 94 + i * 50; f.text(24, y + 26, n, 16, 'plain', True); f.text(190, y + 26, f'{c[0]:,.0f}' if i == 0 else f'약 {c[1] / 1e4:,.0f}만', 19, 'good' if i == 0 else 'bad', True); W = t[i] * 250 / max(t); f.box(370, y, W, 38, '', tone='bad' if i == 0 else 'good'); f.text(378 + W, y + 25, f'{t[i]:.0f}ms', 16, 'bad' if i == 0 else 'good', True)
f.end(198)
f.save('DB-15_비용과_시간')
