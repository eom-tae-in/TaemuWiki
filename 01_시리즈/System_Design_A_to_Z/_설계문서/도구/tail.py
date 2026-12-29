"""검증 기록의 뒷부분(카드/SD_카드_뒷말.md)을 만들어요. 카드의 판정을 세고, 장마다 출처를 모으고, 다시 돌린 결과를 붙여요.
돌리는 때: 카드나 장의 출처를 고친 뒤.  python3 _설계문서/도구/tail.py  다음에 sd_book.py all"""
import re
from collections import Counter
from pathlib import Path
B = Path(__file__).resolve().parents[2]; C = B / '_설계문서/카드'

groups, words = {}, ['실행 통과', '실행 실패', '일부 확인', '미실행']
for f in sorted(C.glob('SD_카드_[A-H]0*.md')):
    v = re.search(r'^판정: *\*\*(.+?)\*\*', f.read_text(encoding='utf-8'), re.M)[1]; assert v in words, f
    groups.setdefault(f.stem[-3], Counter())[v] += 1
judge = ['| 묶음 | ' + ' | '.join(words) + ' |', '|---|' + '---:|' * 4]
judge += [f'| {g} | ' + ' | '.join(str(c[w]) for w in words) + ' |' for g, c in groups.items()]
judge += ['| **합** | ' + ' | '.join(f'**{sum(c[w] for c in groups.values())}**' for w in words) + ' |']

KIND = [('postgresql.org', 'PostgreSQL 17 공식 문서'), ('rfc-editor.org|datatracker.ietf', 'IETF의 RFC'), ('sre.google', 'Google SRE 책'), ('spring.io', 'Spring 공식 문서'),
        ('redis.io', 'Redis 공식 문서'), ('kafka.apache', 'Kafka 4.2 공식 문서'), ('aws.amazon|builder.aws', 'AWS 문서와 Builders\' Library'), ('learn.microsoft', 'Azure 설계 안내'),
        ('kubernetes.io', '쿠버네티스 공식 문서'), ('owasp', 'OWASP'), ('tosspayments|stripe.com', '결제사의 공개 문서'), ('firebase', 'Firebase 공식 문서')]
sites, out = Counter(), []
for n in range(1, 16):
    s = next(B.glob(f'SD-{n}부_*.md')).read_text(encoding='utf-8'); rows = []
    for m in re.finditer(r'^## (\d\d)장\. .*?\^sd-\d\d$(.*?)(?=^## \d\d장|\Z)', s, re.M | re.S):
        src = m[2][m[2].rfind('### 출처'):]; items = [l for l in re.findall(r'^- (.+)$', src, re.M) if not l.startswith('실행한 것')]
        for l in items:
            for u in re.findall(r'\]\(https?://([^/)]+)', l): sites[next((k for p, k in KIND if re.search(p, u)), '그 밖의 논문과 글')] += 1
        rows += ['>', f'> **{{{{{m[1]}}}}}**', '>'] + [f'> - {l}' for l in items]
    title = re.search(r'^# (.+?) \^part', s, re.M)[1]
    out += ['', f'> [!note]- {title}', *rows]
site = [f'모두 {sum(sites.values())}곳이에요. ' + ', '.join(f'{k} {v}' for k, v in sites.most_common()) + '.']
again = B / '_설계문서/도구/SD_again.md'
t = (B / '_설계문서/도구/SD_tail.md').read_text(encoding='utf-8')
for k, v in (('JUDGE', '\n'.join(judge)), ('SITES', '\n'.join(site)), ('SOURCES', '\n'.join(out).strip('\n')), ('AGAIN', again.read_text(encoding='utf-8').strip() if again.exists() else '')): t = t.replace(f'@@{k}@@', v)
(C / 'SD_카드_뒷말.md').write_text(t, encoding='utf-8'); print('뒷말', len(t), dict(sites))
