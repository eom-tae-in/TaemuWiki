"""면접 문제집, 빠른 참고, 용어 사전의 그림. 값은 00장의 실행 결과(00-07)와 같아요"""
import json
from 공통 import Fig, ROOT
행 = json.loads((ROOT / '_실습/results/00.mysql.json').read_text())['results']['00-07'][-1]['rows'][0]
줄, 건, 부푼, 겹친 = (int(v) for v in 행)

f = Fig('좋은 답은 본 것부터 말해요', 900, f'합계가 {부푼}원으로 커진 문제에 답하는 네 단계. 줄 수를 세고, 까닭을 말하고, 고친 방법을 말하고, 틀리는 때를 말하는 그림')
f.text(24, 78, '질문: 조인했더니 합계가 커졌어요', 15, 'plain', True)
칸 = (('본 것', f'줄 {줄}개', f'대여 {건}건', 'main'), ('까닭', 'R02가 두 줄', '600원 + 400원', 'bad'), ('고침', '먼저 묶고', '그다음 붙이기', 'good'), ('틀리는 때', '조인 조건의', '열이 빠졌을 때', 'shared'))
for i, (h, a, b, t) in enumerate(칸):
    x = 24 + i * 174
    f.text(x + 75, 112, h, 14, t, True, 'middle'); f.box(x, 122, 150, 62, a, sub=b, tone=t, size=15)
    if i < 3: f.arrow(x + 152, 153, x + 172, 153)
f.end(196)
f.save('DB-면접_답의_네_칸')

# ── 용어 사전: 큰 것부터 작은 것으로 ───────────────────────────
f = Fig('서버 안에 DB, DB 안에 테이블, 그 안에 행', 900, 'MySQL 서버 안에 데이터베이스 dblab이 있고, 그 안에 테이블 rental이 있고, 그 안에 행 R02와 R03이 있으며, 요금 칸이 열 하나인 포함 그림')
f.panel(24, 64, 672, 256, '서버  MySQL 8.4', 'rest'); f.panel(44, 100, 632, 206, '데이터베이스  dblab', 'plain'); f.panel(64, 136, 440, 156, '테이블  rental', 'main')
f.table(84, 166, (110, 150, 120), ('rental_id', 'started_utc', 'fee_krw'), (('R02', '05-17 15:00', '1000'), ('R03', '05-18 00:00', '1000')), ('good', ''), ends=(2,))
f.text(478, 205, '행', 15, 'good', True); f.box(524, 172, 132, 84, 'station', sub='다른 테이블', size=14)
f.text(404, 278, '열', 15, 'shared', True, 'middle'); f.line(350, 259, 458, 259, 'shared', width=3)
f.end(324)
f.save('DB-참고_말의_포함_관계')

# ── 빠른 참고: 처리되는 차례와 남는 줄 ─────────────────────────
참 = json.loads((ROOT / '_실습/results/참고.json').read_text()); n = dict(참['단계'])
f = Fig('처리되는 차례와 남는 줄 수', 900, f"rental {n['FROM']}줄이 WHERE에서 {n['WHERE']}줄, GROUP BY에서 묶음 {n['GROUP BY']}개, HAVING에서 {n['HAVING']}개, SELECT와 ORDER BY는 그대로, LIMIT에서 {n['LIMIT']}줄이 되는 그림")
단 = [('FROM', n['FROM'], '줄', 'plain'), ('WHERE', n['WHERE'], '줄', 'main'), ('GROUP BY', n['GROUP BY'], '묶음', 'shared'), ('HAVING', n['HAVING'], '묶음', 'main'), ('SELECT', n['HAVING'], '줄', 'plain'), ('ORDER BY', n['HAVING'], '줄', 'plain'), ('LIMIT', n['LIMIT'], '줄', 'main')]
for i, (w, c, u, t) in enumerate(단):
    x = 24 + i * 97
    f.text(x + 40, 88, w, 14, t, True, 'middle')
    for j in range(c): f.bar(x + 6, 100 + j * 18, 68, 14, tone=t)
    f.text(x + 40, 116 + c * 18, f'{c}{u}', 14, t, True, 'middle')
    if i < 6: f.arrow(x + 78, 107, x + 100, 107)
f.end(266)
f.save('DB-참고_처리_차례')

# ── 검증한 양 ────────────────────────────────────────────────
검 = json.loads((ROOT / '_실습/results/검증.json').read_text()); (m, p, s, _), (wm, wp) = 검['본문'], 검['연습']
f = Fig('실행해서 결과를 저장한 SQL 블록', 900, f'본문은 MySQL {m}개와 PostgreSQL {p}개, 연습문제는 MySQL {wm}개와 PostgreSQL {wp}개의 SQL 블록을 실행했고, 두 접속을 겹친 실험의 결과표는 {s}개인 막대그래프')
k = 430 / max(m, p)
for i, (n, a, b) in enumerate((('본문', m, p), ('연습문제', wm, wp))):
    y = 70 + i * 74; f.text(24, y + 34, n, 15, 'plain', True)
    for j, (v, t, e) in enumerate(((a, 'main', 'MySQL'), (b, 'shared', 'PostgreSQL'))):
        f.bar(120, y + j * 30, v * k, 24, tone=t); f.text(128 + v * k, y + j * 30 + 17, f'{e} {v}', 14, t, True)
f.text(24, 238, '두 접속', 15, 'plain', True); f.bar(120, 220, s * k, 24, tone='good'); f.text(128 + s * k, 237, f'{s}', 14, 'good', True)
f.end(254)
f.save('DB-참고_검증한_양')
