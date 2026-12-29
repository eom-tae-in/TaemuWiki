"""19장의 그림. 값은 _실습/results/api_*.txt 에서 읽어요 (직접 실행한 측정값)"""
import re
from 공통 import Fig, ROOT
글 = lambda n: (ROOT / '_실습/results' / f'api_{n}.txt').read_text()
def 줄(n, 앞):
    L = next(x for x in 글(n).split('\n') if x.strip().startswith(앞)); return [float(v) for v in re.findall(r'(\d+(?:\.\d+)?) ms', L)]
ms = lambda v: f'{v:.0f}ms' if v >= 10 else f'{v:.1f}ms' if v >= 1 else f'{v:.2f}ms'

# 풀 대기, SQL 왕복, DB 안, 줄 읽기, JSON, 그 밖, 전체
하나 = 줄('api.pg', '하나씩'); 모아 = 줄('api.pg', '모아서'); 끔 = 줄('api_nodelay.pg', '모아서')

# ── 대표: 276ms의 조각 ────────────────────────────────────────
f = Fig(f'{하나[6]:.0f}ms 중 DB가 일한 시간은 {하나[2]:.1f}ms', 900, f'응답 {하나[6]}ms가 DB 실행 {하나[2]}ms, 101번 오간 길 {하나[1] - 하나[2]:.0f}ms, 그 밖 {하나[5]:.0f}ms로 나뉜 막대')
S = 672 / 하나[6]; 길 = 하나[1] - 하나[2]; x = 24
for v, t, tone in ((하나[2], '', 'good'), (길, f'101번 오간 길 {길:.0f}ms', 'bad'), (하나[6] - 하나[1], f'그 밖 {하나[5]:.0f}ms', 'shared')):
    W = v * S; f.box(x, 100, W - 3, 58, t, tone=tone, size=15 if W > 200 else 14.5); x += W
f.text(24, 88, f'DB 실행 {하나[2]:.1f}ms', 15, 'good', True); f.line(30, 158, 30, 176, 'rest'); f.text(24, 192, '여기만 고치면 7.5ms 안에서만 줄어요' if abs(하나[2] - 7.54) < .1 else '여기만 고치면 이만큼만 줄어요', 14.5, 'good')
f.end(212)
f.save('DB-19_응답_시간의_조각')

# ── 19.1 조각의 순서 ──────────────────────────────────────────
f = Fig('SQL 왕복 안에 DB 실행이 들어 있어요', 900, '연결 빌리기, SQL 왕복, 줄 읽기, JSON 변환, 응답 전송의 차례이고 SQL 왕복 안에 DB 실행이 포개진 그림')
f.box(24, 92, 104, 52, '연결 빌리기', tone='plain', size=14); f.arrow(130, 118, 152, 118); f.box(156, 70, 196, 96, '', tone='main'); f.text(254, 92, 'SQL 왕복', 14.5, 'main', True, 'middle'); f.box(196, 104, 116, 48, 'DB 실행', tone='good', size=14.5)
for i, t in enumerate(('줄 읽기', 'JSON 변환', '응답 전송')): x = 380 + i * 110; f.arrow(x - 24, 118, x - 4, 118); f.box(x, 92, 84, 52, t, tone='plain', size=14)
f.end(186)
f.save('DB-19_조각의_차례')

# ── 19.2 타입을 잘못 넣으면 ───────────────────────────────────
def 묶음(n, 앞): L = next(x for x in 글(n).split('\n') if 앞 in x); return float(re.search(r'([\d.]+) ms', L)[1])
rows = (('MySQL 글자 열', 'setString("7")', 묶음('binding.mysql', 'locker_code = ? setString'), 'setInt(7)', 묶음('binding.mysql', 'locker_code = ? setInt')), ('PostgreSQL 정수 열', 'setInt(7)', 묶음('binding.pg', 'locker_no = ?   setInt'), 'setBigDecimal(7.0)', 묶음('binding.pg', 'setBigDecimal')))
f = Fig('SQL은 그대로, 넣은 타입만 달라요', 900, ', '.join(f'{t}에 {a}는 {ms(b)}, {c}는 {ms(d)}' for t, a, b, c, d in rows))
S = 260 / max(r[4] for r in rows)
for k, (t, a, va, b, vb) in enumerate(rows):
    y = 66 + k * 92; f.text(24, y + 14, t, 15, 'plain', True)
    for i, (c, v, tone) in enumerate(((a, va, 'good'), (b, vb, 'bad'))): yy = y - 4 + i * 38 + 0; f.code(190, yy + 21, c, size=14.5); W = max(4, v * S); f.box(360, yy, W, 30, '', tone=tone); f.text(368 + W, yy + 21, ms(v), 15, tone, True)
f.end(240)
f.save('DB-19_넣은_타입')

# ── 19.2 둘 다 1 ──────────────────────────────────────────────
f = Fig('두 번째 사람도 1을 받아요', 900, '이미 RENTED인 자전거를 RENTED로 바꾸는 UPDATE는 두 사람 모두에게 1을 돌려주지만, 이전 상태를 조건에 넣으면 두 번째 사람은 0을 받는 비교')
f.text(420, 80, '첫째', 14, 'rest', True, 'middle'); f.text(560, 80, '둘째', 14, 'rest', True, 'middle')
for y, c, v2, tone in ((92, "WHERE bike_id = ?", '1', 'bad'), (144, "WHERE bike_id = ? AND state = 'IDLE'", '0', 'good')):
    f.code(24, y + 26, c, size=14.5); f.box(370, y, 100, 40, '1', tone='good', size=17); f.box(510, y, 100, 40, v2, tone=tone, size=17); f.text(622, y + 26, '또 성공?' if v2 == '1' else '거절', 15, tone, True)
f.end(204)
f.save('DB-19_바뀐_줄_수')

# ── 19.3 연결 값 ──────────────────────────────────────────────
새 = [줄(f'connect.{e}', '매번')[0] for e in ('mysql', 'pg')]; 빌 = [줄(f'connect.{e}', '풀에서')[0] for e in ('mysql', 'pg')]
f = Fig('한 줄 찾기보다 연결이 비싸요', 900, f'매번 새로 연결하면 MySQL {새[0]}ms, PostgreSQL {새[1]}ms, 풀에서 빌리면 {빌[0]}ms, {빌[1]}ms인 비교')
f.text(170, 80, 'MySQL', 14, 'rest', True); f.text(440, 80, 'PostgreSQL', 14, 'rest', True); S = 170 / max(새)
for i, (t, vs, tone) in enumerate((('새로 연결', 새, 'bad'), ('풀에서 빌림', 빌, 'good'))):
    y = 92 + i * 46; f.text(24, y + 25, t, 15, 'plain', True)
    for x, v in zip((170, 440), vs): W = max(4, v * S); f.box(x, y, W, 36, '', tone=tone); f.text(x + W + 8, y + 25, ms(v), 15.5, tone, True)
f.end(196)
f.save('DB-19_연결의_값')

# ── 19.4 왕복 횟수 ────────────────────────────────────────────
R = [줄('roundtrip.pg', a) for a in ('없음', '약 1 ms', '약 5 ms')]
R = [r if len(r) == 3 else r[-3:] for r in R]
f = Fig('멀어질수록 101번이 느려져요', 900, 'PostgreSQL에서 왕복 한 번이 ' + ', '.join(f'{r[0]}ms일 때 101번은 {r[1]}ms, 2번은 {r[2]}ms' for r in R))
f.text(24, 80, '왕복 한 번', 14, 'rest', True); f.text(170, 80, '하나씩 101번', 14, 'bad', True); f.text(530, 80, '모아서 2번', 14, 'good', True); S = 270 / R[2][1]
for i, r in enumerate(R):
    y = 92 + i * 44; f.text(24, y + 24, ms(r[0]), 15.5, 'plain', True)
    for x, v, tone in ((170, r[1], 'bad'), (530, r[2], 'good')): W = max(4, v * S); f.box(x, y, W, 34, '', tone=tone); f.text(x + W + 8, y + 24, ms(v), 15.5, tone, True)
f.end(238)
f.save('DB-19_왕복_횟수')

# ── 19.5 배치 ─────────────────────────────────────────────────
def 배(e): return [float(re.match(r'\s+(\d+) ms', L)[1]) for L in 글(f'batch.{e}').split('\n') if re.match(r'\s+\d+ ms', L)]
B = [배('mysql'), 배('pg')]
f = Fig('배치를 써도 한 줄씩 갈 수 있어요', 900, '1,000줄 넣기: ' + ', '.join(f'{t} MySQL {a:.0f}ms, PostgreSQL {b:.0f}ms' for t, a, b in zip(('줄마다 커밋', '한 번에 커밋', 'addBatch 기본값', '합쳐 보내기 설정'), *B)))
f.text(190, 80, 'MySQL', 14, 'rest', True); f.text(460, 80, 'PostgreSQL', 14, 'rest', True); S = 170 / max(B[0] + B[1])
for i, t in enumerate(('줄마다 커밋', '한 번에 커밋', 'addBatch만', '합쳐 보내기 켬')):
    y = 92 + i * 42; f.text(24, y + 22, t, 15, 'plain', True)
    for x, vs in ((190, B[0]), (460, B[1])): v = vs[i]; tone = 'good' if v < 100 else 'bad'; W = max(4, v * S); f.box(x, y, W, 32, '', tone=tone); f.text(x + W + 8, y + 22, f'{v:,.0f}ms', 15, tone, True)
f.end(276)
f.save('DB-19_배치_네_가지')

# ── 19.6 풀 ───────────────────────────────────────────────────
쥠 = 줄('pool.pg', '연결을 쥔 채'); 놓음 = 줄('pool.pg', '연결을 놓고')          # 제한, 대기 중앙, 대기 최대, 응답 최대
f = Fig('연결 5개를 쥐면 40명이 여덟 묶음으로 가요', 900, f'풀 5개에 요청 40개. 외부 호출 50ms 동안 연결을 쥐면 다섯 명씩 여덟 묶음이 차례로 지나가 응답이 최대 {쥠[3]:.0f}ms, 놓고 기다리면 한꺼번에 나아가 {놓음[3]:.0f}ms인 시간표')
S = 480 / 420; f.text(24, 82, '쥔 채', 15.5, 'bad', True)
for g in range(8): f.bar(110 + g * 50 * S, 66 + 0, 50 * S - 3, 26, f'{g + 1}묶음' if g in (0, 7) else '', tone='main', size=13.5)
f.bar(110, 98, 350 * S - 3, 24, '마지막 묶음이 기다림', tone='bad', size=13.5, wait=True); f.text(696, 86, ms(쥠[3]), 17, 'bad', True, 'end')
f.text(24, 166, '놓고', 15.5, 'good', True); f.bar(110, 148, 놓음[3] * S, 26, '40명', tone='good', size=13.5); f.text(696, 168, ms(놓음[3]), 17, 'good', True, 'end')
f.end(196)
f.save('DB-19_연결을_쥔_채')

# ── 19.7 세 번 재기 ───────────────────────────────────────────
f = Fig('가장 큰 조각부터 두 번 고쳤어요', 900, f'처음 {하나[6]}ms에서 조회를 모으면 {모아[6]}ms, HTTP 설정을 켜면 {끔[6]}ms가 되고 DB 안의 시간은 {하나[2]}ms에서 {끔[2]}ms로 줄어든 막대')
S = 440 / 하나[6]
for i, (t, r) in enumerate((('처음', 하나), ('조회를 모으고', 모아), ('HTTP 설정', 끔))):
    y = 70 + i * 48; f.text(24, y + 26, t, 15, 'plain', True); x = 150
    for v, tone, name in ((r[1], 'bad', 'SQL 왕복'), (r[6] - r[1], 'shared', '그 밖')): W = max(3, v * S); f.box(x, y, W, 38, name if W > 70 and (tone == 'bad' or i == 1) else '', tone=tone, size=14); x += W + 2
    f.text(x + 8, y + 26, ms(r[6]), 17, 'good' if i == 2 else 'plain', True)
f.end(226)
f.save('DB-19_두_번_고치기')
