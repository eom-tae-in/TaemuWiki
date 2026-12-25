"""SA_검증_기록과_참고자료를 만들어요. 카드의 판정과 증거를 모아 표로 만들고, 장마다 출처를 모으고, 다시 돌린 결과를 붙여요.
돌리는 때: 카드, labs.txt, 장의 출처를 고친 뒤.  python3 _설계문서/도구/tail.py  다음에 sa_book.py all"""
import re
from collections import Counter
from pathlib import Path

B = Path(__file__).resolve().parents[2]; CARDS = B / '_설계문서/카드'; HERE = Path(__file__).parent
WORDS = ['통과', '일부 확인', '실패', '미실행']
GROUP = dict(A='정책을 바꾸기 전에', B='업무의 말과 경계', C='모듈과 계약', D='한 번에 저장하는 범위', E='한 번만 지급하기', F='흐름 전체와 DB의 차이', G='구조 검사를 어겨 보기', H='표와 지역의 권한', I='화면용 표 만들기', J='보상을 떼고 되돌리기')
# 어디까지 진짜였나. 적지 않은 것은 H2
REAL = 'B04 D06 E05 F06 H01 H02 H03 H04 H05 H06 I06 J01 J02 J04 J06'.split()
CODE = 'A02 A03 A04 A05 B03 C02 C03 C06 D01 F05 G06 I04 J03'.split()
PAPER = 'B01 B02 B06'.split()
level = lambda i: 'PostgreSQL' if i in REAL else '자바·파이썬만' if i in CODE else '글 + 점검' if i in PAPER else 'H2'

runs = {l.split()[0]: l.split()[2:] for l in (B / '_실습/labs.txt').read_text(encoding='utf-8').splitlines() if l.strip() and not l.startswith('#')}
def proof(name):
    if not (B / '_실습/기록' / (name + '.txt')).is_file(): raise SystemExit(f'기록이 없어요: {name}')
    return f'`{name}`'

count, rows = {}, []
for f in sorted(CARDS.glob('[A-J]0?.md')):
    i, text = f.stem, f.read_text(encoding='utf-8')
    verdict = next(w for w in WORDS if re.search(rf'^판정: *\*\*{w}\*\*', text, re.M))
    count.setdefault(i[0], Counter())[verdict] += 1
    rows.append(f"| [[SA_실습_과제와_기록#^{i.lower()}\\|{i}]] | {text.splitlines()[0]} | {verdict} | {level(i)} | {', '.join(proof(n) for n in runs[i])} |")
judge = ['| 묶음 | ' + ' | '.join(WORDS) + ' |', '|---|' + '---:|' * 4]
judge += [f'| {g} {GROUP[g]} | ' + ' | '.join(str(c[w]) for w in WORDS) + ' |' for g, c in count.items()]
judge += ['| **합** | ' + ' | '.join(f'**{sum(c[w] for c in count.values())}**' for w in WORDS) + ' |']
table = []
for g in GROUP:
    table += ['', f'**{g} {GROUP[g]}**', '', '| 번호 | 과제 | 상태 | 어디까지 | 증거 |', '|---|---|---|---|---|'] + [r for r in rows if r.startswith(f'| [[SA_실습_과제와_기록#^{g.lower()}')]
levels = Counter(level(f.stem) for f in CARDS.glob('[A-J]0?.md'))

KIND = [('postgresql.org', 'PostgreSQL 공식 문서'), ('spring.io', 'Spring 공식 문서'), ('martinfowler', 'Martin Fowler의 글'), ('microservices.io', 'microservices.io'), ('learn.microsoft', 'Azure 설계 안내'), ('amazon|aws', 'AWS 문서'),
        ('oracle.com|openjdk', '자바 명세와 API'), ('rfc-editor|ietf', 'IETF의 RFC'), ('arc42', 'arc42'), ('c4model', 'C4 모델'), ('sre.google', 'Google SRE 책'), ('kafka.apache', 'Kafka 공식 문서'), ('gradle.org|maven.apache', '빌드 도구 문서'), ('archunit', 'ArchUnit 문서')]
sites, out, missing, seen = Counter(), [], [], set()
for n in range(1, 17):
    s = next(B.glob(f'SA-{n}부_*.md')).read_text(encoding='utf-8'); body = []
    for m in re.finditer(r'^## (\d\d)장\. .*?\^sa-\d\d$(.*?)(?=^## \d\d장|\Z)', s, re.M | re.S):
        items = re.findall(r'^- (.+)$', m[2][m[2].rfind('### 출처'):], re.M)
        did = [l for l in items if l.startswith('실행한 것')]; read = [l for l in items if not l.startswith('실행한 것')]
        if not read or not did: missing.append(m[1])
        for l in read:
            for u in re.findall(r'\]\((https?://[^)#]+)', l):
                if u in seen: continue
                seen.add(u); sites[next((k for p, k in KIND if re.search(p, u)), '그 밖의 논문과 글')] += 1
        body += ['>', f'> **{{{{{m[1]}}}}}**', '>'] + [f'> - {l}' for l in read + did]
    out += ['', f"> [!note]- {re.search(r'^# (.+?) \^', s, re.M)[1]}", *body]
if missing: raise SystemExit(f'출처나 실행 기록이 없는 장: {missing}')

text = (HERE / 'tail.md').read_text(encoding='utf-8')
parts = dict(JUDGE='\n'.join(judge), LEVELS=', '.join(f'{k} {v}개' for k, v in levels.most_common()), TABLE='\n'.join(table).strip('\n'), SITES=f'모두 {sum(sites.values())}곳이에요. ' + ', '.join(f'{k} {v}' for k, v in sites.most_common()) + '.',
             SOURCES='\n'.join(out).strip('\n'), AGAIN=(HERE / 'again.md').read_text(encoding='utf-8').strip())
for k, v in parts.items(): text = text.replace(f'@@{k}@@', v)
(B / 'SA_검증_기록과_참고자료.md').write_text(text, encoding='utf-8'); print(len(text), dict(sites), dict(levels))
