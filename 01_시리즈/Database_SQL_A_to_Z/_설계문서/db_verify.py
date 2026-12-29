"""검증 기록의 표를 원고와 실행 결과에서 뽑아 채워요.

    python3 _설계문서/db_verify.py      # 참고/DB_검증_기록.md의 표를 다시 채워요

`<!-- 표:이름 -->`과 `<!-- /표 -->` 사이는 손으로 고치지 마세요.
"""
import collections, json, pathlib, re
ROOT = pathlib.Path(__file__).resolve().parents[1]
RES = ROOT / '_실습' / 'results'
NOTE = ROOT / '참고' / 'DB_검증_기록.md'
import sys; sys.path.insert(0, str(ROOT / '_설계문서'))
from db_book import md_files

장, 자료 = {}, collections.defaultdict(lambda: ['', set()])
for f in md_files():
    if f == NOTE: continue
    c = None
    for L in f.read_text().split('\n'):
        if m := re.match(r'^## (\d\d)장\. (.*)$', L): c = m[1]; 장[c] = [m[2], collections.Counter(), set()]
        elif re.match(r'^## ', L) and '장. ' not in L: c = c if f.parent.name == '본문' else None
        where = c or {'DB_연습문제': '연습문제', 'DB_연습문제_해설': '연습문제', 'DB_빠른_참고': '빠른 참고'}.get(f.stem, f.stem)
        for m in re.finditer(r'\[([^\]]+)\]\((https?://[^)]+)\)', L):
            u = m[2].split('#')[0]; 자료[u][0] = 자료[u][0] or m[1]; 자료[u][1].add(where)
        if c:
            for m in re.finditer(r'_실습/results/([\w.\-]+)', L): 장[c][2].add(m[1])
            for m in re.finditer(r'두 세션 실행 결과 (\d\d-\d\d\w?)', L): 장[c][1]['대본'] += 1

def 블록(c, e):
    p = RES / f'{c}.{e}.json'
    return len(json.loads(p.read_text())['results']) if p.exists() else 0
표 = {}
o = ['| 장 | MySQL | PostgreSQL | 두 접속의 결과표 | 도구로 한 실험의 기록 |', '|---|---:|---:|---:|---:|']
합 = [0] * 4
for c, (t, n, fs) in sorted(장.items()):
    r = [블록(c, 'mysql'), 블록(c, 'pg'), n['대본'], len(fs)]; 합 = [a + b for a, b in zip(합, r)]
    o.append(f'| [[{c}장]] | ' + ' | '.join(str(x) if x else '' for x in r) + ' |')
w = [sum(블록(f'W{i}', e) for i in range(4)) for e in ('mysql', 'pg')]
o.append(f'| 연습문제 | {w[0]} | {w[1]} | {len(list((RES).glob("session_W*")))} | |')
표['실행'] = o
print('본문 합계', 합, '연습문제', w)
(RES / '검증.json').write_text(json.dumps({'본문': 합, '연습': w}, ensure_ascii=False))

def 묶음(u):
    if 'dev.mysql.com/doc/refman' in u: return 'MySQL 8.4 공식 문서'
    if 'postgresql.org/docs/17' in u: return 'PostgreSQL 17 공식 문서'
    return '드라이버, 자바, 그 밖의 자료'
g = collections.defaultdict(list)
for u, (t, cs) in 자료.items(): g[묶음(u)].append((t.replace('`', ''), u, cs))
o = []
for k in ('MySQL 8.4 공식 문서', 'PostgreSQL 17 공식 문서', '드라이버, 자바, 그 밖의 자료'):
    o += [f'> [!quote]- {k} ({len(g[k])}쪽)']
    for t, u, cs in sorted(g[k], key=lambda x: (min(x[2]), x[0])):
        t = re.sub(r'^(MySQL 8\.4|PostgreSQL 17)( 문서의)? ', '', t)
        o.append(f'> - [{t}]({u}): ' + ', '.join(f'{c}장' if c.isdigit() else c for c in sorted(cs)))
    o.append('')
표['자료'] = o[:-1]
print('자료', {k: len(v) for k, v in g.items()})
t = NOTE.read_text()
for k, v in 표.items():
    t, n = re.subn(rf'(<!-- 표:{k} -->\n).*?(<!-- /표 -->)', lambda m: m[1] + '\n' + '\n'.join(v) + '\n\n' + m[2], t, flags=re.S)
    assert n == 1, k
NOTE.write_text(t)
