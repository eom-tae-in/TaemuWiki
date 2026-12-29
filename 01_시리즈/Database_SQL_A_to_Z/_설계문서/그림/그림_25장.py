"""25장의 그림. 값은 crash_*.txt, recovery/*.txt, 두 세션 대본, 실행 결과(_실습/results)에서 읽어요"""
import re
from 공통 import Fig, ROOT, 결과, 글, 세션
읽기 = lambda n: (ROOT / '_실습/results' / n).read_text()
값 = lambda k, e, i: 세션(k, e)[i - 1][2]

# ── 대표 ──────────────────────────────────────────────────────
my, pg = 읽기('crash_fate.mysql.txt'), 읽기('crash_fate.pg.txt'); assert my.strip().endswith("note: [('1', '커밋함')]") and "[('901',)]" in my and "note: [('1', '커밋함')]" in pg.split('다시 켠 뒤')[1]
f = Fig('커밋했으면 남고, 안 했으면 하나도 안 남아요', 900, '한 줄을 커밋한 연결과 900줄을 넣고 커밋하지 않은 연결이 있을 때 서버가 죽고 다시 켜지면, 커밋한 한 줄은 남고 커밋하지 않은 900줄은 하나도 남지 않는 시간표')
for y, t, a, tone, r, rt in ((74, '커밋한 연결', '1줄, COMMIT', 'main', '1줄 남음', 'good'), (128, '안 한 연결', '900줄 더 넣음', 'shared', '', '')):
    f.text(24, y + 26, t, 15, tone, True); f.box(134, y, 210, 40, a, tone=tone, size=15)
    f.box(506, y, 190, 40, r, tone=rt, size=15.5) if r else f.empty(506, y, 190, 40, '0줄')
f.line(372, 64, 372, 178, 'bad', width=3); f.text(372, 198, '서버가 죽음', 15, 'bad', True, 'middle'); f.line(478, 64, 478, 178, 'good', width=3); f.text(478, 198, '다시 켬', 15, 'good', True, 'middle')
f.end(214)
f.save('DB-25_남는_것과_사라지는_것')

# ── 25.2 급한 길과 느긋한 길 ──────────────────────────────────
f = Fig('COMMIT은 로그까지만 기다려요', 900, 'UPDATE가 메모리의 페이지를 고치고 로그에도 적으며, COMMIT 때 로그 파일은 바로 디스크에 쓰지만 데이터 파일은 나중에 한꺼번에 쓰는 두 갈래 길')
f.box(24, 112, 100, 46, 'UPDATE', tone='plain', size=15)
for y, m, t, d, tone in ((76, '로그', 'COMMIT 때 바로', '로그 파일', 'good'), (148, '페이지', '나중에 한꺼번에', '데이터 파일', 'main')):
    f.arrow(128, 135, 180, y + 23); f.box(184, y, 130, 46, m, tone=tone, size=15); f.arrow(318, y + 23, 526, y + 23, t, tone); f.box(530, y, 166, 46, d, tone=tone, size=15.5)
f.text(249, 216, '메모리', 14.5, 'rest', True, 'middle'); f.text(613, 216, '디스크', 14.5, 'rest', True, 'middle')
f.end(232)
f.save('DB-25_급한_길과_느긋한_길')

# ── 25.2 로그의 양 ────────────────────────────────────────────
import json
raw = json.dumps(json.loads(읽기('25.pg.json'))['results']['25-01'], ensure_ascii=False)
bs = [int(x) for x in re.findall(r'WAL: records=\d+(?: fpi=\d+)? bytes=(\d+)', raw)]; b1, b2 = bs[0], bs[1]; assert b1 > 20000 and b2 < 1000, bs
f = Fig('한 줄을 고칠 때 로그에 적은 양', 900, f'체크포인트 뒤 처음 고칠 때는 페이지를 통째로 적어 {b1:,}바이트, 그다음에는 바뀐 내용만 {b2}바이트이고, 페이지 하나는 8,192바이트인 막대 비교')
S = 440 / b1
for i, (t, v, tone) in enumerate((('페이지 하나', 8192, 'rest'), ('처음 고칠 때', b1, 'shared'), ('그다음', b2, 'good'))):
    y = 72 + i * 40; f.text(24, y + 20, t, 15, 'plain', True); f.bar(134, y, max(4, v * S), 28, tone=tone); f.text(134 + max(4, v * S) + 10, y + 20, f'{v:,}바이트', 15, tone, True)
f.end(202)
f.save('DB-25_로그의_양')

# ── 25.2 로그의 이름 ──────────────────────────────────────────
f = Fig('하는 일은 같고, 적는 곳이 달라요', 900, '다시 적용하기는 MySQL의 redo 로그와 PostgreSQL의 WAL이, 되돌리기는 undo 로그와 표 안의 옛 줄이, 복제와 복구는 바이너리 로그와 WAL이 맡는 표')
f.text(330, 82, 'MySQL', 14, 'rest', True, 'middle'); f.text(576, 82, 'PostgreSQL', 14, 'rest', True, 'middle')
for i, (t, a, b, ta, tb) in enumerate((('다시 적용', 'redo 로그', 'WAL', 'main', 'good'), ('되돌리기, 옛 버전', 'undo 로그', '표 안의 옛 줄', 'shared', 'plain'), ('복제, 시점 복구', '바이너리 로그', 'WAL', 'plain', 'good'))):
    y = 94 + i * 48; f.text(24, y + 26, t, 15, 'plain', True); f.box(222, y, 216, 40, a, tone=ta, size=15.5); f.box(468, y, 216, 40, b, tone=tb, size=15.5)
f.end(248)
f.save('DB-25_로그의_이름')

# ── 25.3 다시 켤 때 ───────────────────────────────────────────
un = re.search(r'(\d+) rows to undo', my)[1]; dead = re.search(r"파일 속.*?\('1', '(\d+)'\)", pg)[1]; assert (un, dead) == ('901', '720')
f = Fig('모두 다시 적용한 뒤, 커밋 안 한 것만 없애요', 900, f'마지막 체크포인트부터 로그의 끝까지 다시 적용하고, 커밋하지 않은 변경은 MySQL이 {un}개를 되돌리고 PostgreSQL은 죽은 줄 {dead}개로 남겨 안 보이게 두는 그림')
f.bar(24, 76, 200, 40, '데이터 파일에 있음', tone='rest', size=14.5); f.bar(224, 76, 472, 40, '다시 적용', tone='main', size=15.5)
f.line(224, 66, 224, 126, 'good', width=3); f.text(224, 146, '마지막 체크포인트', 14.5, 'good', True, 'middle'); f.text(696, 146, '로그의 끝', 14.5, 'main', True, 'end')
for i, (t, r, tone) in enumerate((('MySQL', f'{un}개를 undo로 되돌림', 'shared'), ('PostgreSQL', f'죽은 줄 {dead}개, 안 보일 뿐', 'plain'))):
    x = 24 + i * 342; f.text(x, 190, t, 15, 'plain', True); f.box(x, 202, 330, 42, r, tone=tone, size=15)
f.end(260)
f.save('DB-25_다시_켤_때')

# ── 25.4 약속을 풀면 ──────────────────────────────────────────
수 = lambda s: int(s.replace(',', ''))
sm = [tuple(map(수, x)) for x in re.findall(r'\| ([\d,]+) \| ([\d,]+)$', 읽기('crash_speed.mysql.txt'), re.M)]; sp = [tuple(map(수, x)) for x in re.findall(r'\| ([\d,]+) \| ([\d,]+)$', 읽기('crash_speed.pg.txt'), re.M)]
def 잃음(n, key): v = [int(x) for x in re.findall(re.escape(key) + r'.*\| (\d+)$', 읽기(n), re.M)]; assert len(v) == 3, (key, v); return v
l1, l0, p1, p0 = 잃음('crash_loss.mysql.txt', 'flush_log=1'), 잃음('crash_loss.mysql.txt', 'flush_log=0'), 잃음('crash_loss.pg.txt', '=on'), 잃음('crash_loss.pg.txt', '=off')
assert sum(l1) == sum(p1) == 0
f = Fig('빨라진 만큼, 답해 놓고 잊은 커밋이 생겨요', 900, f'연결 하나의 초당 커밋이 MySQL은 기본값 {sm[0][0]:,}에서 약속을 풀면 {sm[2][0]:,}로, PostgreSQL은 {sp[0][0]:,}에서 {sp[1][0]:,}로 늘지만, 기본값은 잊은 커밋이 0건, 풀면 최대 {max(l0)}건과 {max(p0)}건인 비교')
S = 300 / sp[1][0]; f.text(196, 82, '1초에 커밋한 수', 14, 'rest', True); f.text(696, 82, '죽은 뒤 잊은 커밋', 14, 'rest', True, 'end')
for i, (t, u, v, l, tone) in enumerate((('MySQL', '기본값', sm[0][0], '0건', 'good'), ('', '풀면', sm[2][0], f'{min(l0)}~{max(l0)}건', 'bad'), ('PostgreSQL', '기본값', sp[0][0], '0건', 'good'), ('', '풀면', sp[1][0], f'{min(p0)}~{max(p0)}건', 'bad'))):
    y = 94 + i * 38 + (i > 1) * 10; f.text(24, y + 20, t, 15, 'plain', True); f.text(124, y + 20, u, 14.5, 'rest'); f.bar(196, y, v * S, 28, tone='main'); f.text(196 + v * S + 10, y + 20, f'{v:,}', 15, 'main', True); f.text(696, y + 20, l, 15.5, tone, True, 'end')
f.end(268)
f.save('DB-25_빠르기와_잊은_커밋')

# ── 25.4 그룹 커밋 ────────────────────────────────────────────
a, b = sm[0]; f = Fig('여러 커밋이 디스크 쓰기 한 번을 나눠 타요', 900, f'기본값의 MySQL에서 연결이 1개면 초당 {a:,}번, 16개면 {b:,}번 커밋해 여섯 배 가까이 늘어나는 막대 비교')
for i, (t, v) in enumerate((('연결 1개', a), ('연결 16개', b))):
    y = 72 + i * 42; w = v * 430 / b; f.text(24, y + 21, t, 15, 'plain', True); f.bar(124, y, w, 30, tone='main'); f.text(124 + w + 10, y + 21, f'{v:,}번/초', 15, 'main', True)
f.end(166)
f.save('DB-25_그룹_커밋')

# ── 25.5 청소를 막는 조회 ─────────────────────────────────────
assert 값('25-01', 'pg', 6).endswith('8, 2') and 값('25-01', 'pg', 10).endswith('8, 0') and '500' in 값('25-01', 'pg', 7)
f = Fig('조회 하나가 청소를 막아요', 900, 'PostgreSQL에서 A가 요금 500을 조회하고 트랜잭션을 열어 둔 동안 B가 두 번 고치고 VACUUM을 해도 죽은 줄 2개가 남고, A가 커밋한 뒤 VACUUM을 하면 0개가 되는 시간표')
X = f.lane(74, 'A 통계', [(0, 1, '조회: 500', 'main'), (1, 3.8, '안 끝낸 트랜잭션', 'plain')], 7, 'main'); f.lane(128, 'B 청소', [(1.1, 1.3, '두 번 고침', 'shared'), (2.6, 2, 'VACUUM: 2개 남음', 'bad'), (4.9, 2, 'VACUUM: 0개', 'good')], 7, 'shared')
f.line(X(4.8), 66, X(4.8), 184, 'plain', width=2); f.text(X(4.8), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle')
f.end(216)
f.save('DB-25_청소를_막는_조회')

# ── 25.5 파일의 크기 ──────────────────────────────────────────
P = [int(결과('25-04', 'pg', n)[0][0]) for n in range(4)]; assert P[0] == P[1] == P[2] > P[3]
raw = json.loads(읽기('25.mysql.json'))['results']['25-05']; M = [int(r['rows'][0][0]) for r in raw if r['kind'] == 'rows' and re.fullmatch(r'\d+', str(r['rows'][0][0]))]; assert len(M) == 3 and M[0] == M[1] > M[2], M
f = Fig('지워도 파일은 줄지 않아요', 900, f'PostgreSQL 파일은 72,000줄을 지우고 VACUUM해도, 다시 넣어도 {P[0]:,}바이트 그대로이고 VACUUM FULL 뒤에 {P[3]:,}바이트가 되며, MySQL은 {M[0]:,}바이트 그대로였다가 OPTIMIZE 뒤에 {M[2]:,}바이트가 되는 막대')
S = 330 / M[0]; mb = lambda v: f'{v / 1048576:.1f}MB'; y = 72
for h, rows in (('PostgreSQL', (('처음', P[0]), ('지우고 VACUUM', P[1]), ('VACUUM FULL', P[3]))), ('MySQL', (('처음', M[0]), ('지운 뒤', M[1]), ('OPTIMIZE', M[2])))):
    f.text(24, y + 19, h, 15, 'plain', True)
    for i, (t, v) in enumerate(rows): f.text(134, y + 19, t, 14.5, 'rest'); f.bar(256, y, v * S, 26, tone='good' if i == 2 else 'main'); f.text(256 + v * S + 10, y + 19, mb(v), 15, 'good' if i == 2 else 'main', True); y += 34
    y += 12
f.end(y + 4)
f.save('DB-25_파일의_크기')

# ── 25.6 RPO와 RTO ────────────────────────────────────────────
f = Fig('잃는 시간과 멈추는 시간', 900, '마지막 백업부터 사고까지가 잃어버리는 데이터의 시간인 RPO, 사고부터 복구가 끝날 때까지가 서비스가 멈추는 시간인 RTO인 시간 막대')
f.bar(120, 84, 300, 44, 'RPO: 잃는 데이터', tone='bad', size=15.5); f.bar(420, 84, 190, 44, 'RTO: 멈춤', tone='shared', size=15.5)
for x, t, tone in ((120, '마지막 백업', 'main'), (420, '사고', 'bad'), (610, '복구 끝', 'good')): f.line(x, 74, x, 140, tone, width=3); f.text(x, 160, t, 15, tone, True, 'middle')
f.end(176)
f.save('DB-25_RPO와_RTO')

# ── 25.7 백업만 되살리면 ──────────────────────────────────────
R = lambda n: 읽기(f'recovery/mysql_{n}.txt'); 결제 = lambda n, i=-1: tuple(re.findall(r'성공한 결제 (\d+)건, (\d+)원', R(n))[i])
assert (결제(2), 결제(3, 0), 결제(3), 결제(5), 결제(6), 결제(7)) == (('7', '12200'), ('0', '0'), ('1', '900'), ('5', '10200'), ('7', '12200'), ('8', '13100'))
def 사건(f, y=74):
    f.line(24, y + 60, 696, y + 60, 'rest', width=2)
    for x, w, t, v, tone in ((24, 150, '백업', '5건', 'main'), (194, 150, '결제 2건 더', '7건', 'plain'), (364, 150, '잘못된 DELETE', '0건', 'bad'), (534, 162, '결제 1건 더', '1건', 'plain')):
        f.box(x, y, w, 50, v, t, tone=tone, size=16)
        f.line(x + w / 2, y + 54, x + w / 2, y + 66, 'rest', width=2)
f = Fig('백업만 되살리면 그 뒤의 2건이 없어요', 900, '백업 때 성공한 결제가 5건, 그 뒤 2건이 더 들어와 7건, 잘못된 DELETE로 0건, 다시 1건이 들어온 뒤, 백업만 되살리면 5건 10,200원으로 돌아가는 시간표')
사건(f); f.arrow(99, 178, 99, 146, '', 'main'); f.box(24, 182, 320, 42, '백업만 되살림: 5건 10,200원', tone='bad', size=15)
f.end(240)
f.save('DB-25_백업만_되살리면')

# ── 25.8 사고 직전까지 ────────────────────────────────────────
f = Fig('백업에 로그를 이어 사고 직전까지 가요', 900, '백업의 5건에서 시작해 로그를 잘못된 DELETE 바로 앞까지 이어서 적용하면 7건 12,200원이 되어 사고 직전과 모든 줄이 같은 그림')
사건(f); f.bar(24, 156, 75, 36, '백업', tone='main', size=14.5); f.bar(99, 156, 254, 36, '로그 적용', tone='good', size=15); f.line(354, 66, 354, 204, 'bad', width=3); f.text(370, 180, '여기서 멈춤: 7건 12,200원', 15.5, 'good', True)
f.end(216)
f.save('DB-25_사고_직전까지')

# ── 25.9 지워진 줄만 ──────────────────────────────────────────
f = Fig('지워진 줄만 꺼내서 넣어요', 900, '되살린 서버의 결제 7건을 꺼내 사고 뒤 1건이 들어온 지금 운영에 넣으면 8건 13,100원이 되는 그림')
f.box(24, 80, 190, 56, '7건', '되살린 서버', tone='good', size=17); f.text(236, 115, '+', 20, 'plain', True, 'middle'); f.box(258, 80, 170, 56, '1건', '사고 뒤의 운영', tone='main', size=17); f.arrow(432, 108, 488, 108); f.box(492, 80, 204, 56, '8건 13,100원', '지금 운영', tone='good', size=17)
f.end(154)
f.save('DB-25_지워진_줄만')

# ── 25.10 따로 뜬 백업 ────────────────────────────────────────
t = 읽기('recovery/torn_1.txt'); assert t.count('A P06 R09') == 2 and t.count('복원 종료 코드 0') == 2 and '외래 키 수: 1' in t and '외래 키 수: 0' in t
f = Fig('결제는 있는데 대여가 없어요', 900, 'rental을 먼저 백업하고 그사이 대여 R09와 결제 P06이 들어온 뒤 payment_attempt를 백업하면, 되살린 곳에는 결제 P06만 있고 대여 R09가 없는 그림')
f.text(24, 105, '운영', 15, 'plain', True); f.box(94, 78, 150, 42, 'rental 백업', tone='main', size=15); f.box(262, 78, 180, 42, 'R09, P06 들어옴', tone='shared', size=15); f.box(460, 78, 236, 42, 'payment_attempt 백업', tone='main', size=15)
f.text(24, 175, '되살림', 15, 'plain', True); f.empty(94, 148, 150, 42, '대여 R09 없음'); f.box(460, 148, 236, 42, '결제 P06 있음', tone='good', size=15); f.arrow(169, 122, 169, 146); f.arrow(578, 122, 578, 146); f.text(352, 175, '종료 코드는 0', 15, 'bad', True, 'middle')
f.end(206)
f.save('DB-25_따로_뜬_백업')
