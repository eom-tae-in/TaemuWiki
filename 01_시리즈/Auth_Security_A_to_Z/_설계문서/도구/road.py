"""AS_학습_로드맵을 만들어요. AS_road.md의 자리에 부와 장의 질문, 실습 72개와 관련 장을 채워요.
돌리는 때: 장의 제목이나 '이 장의 실습' 줄, 카드의 제목이나 판정을 고친 뒤.  python3 _설계문서/도구/road.py  다음에 as_book.py all"""
import re
from collections import Counter
from pathlib import Path

B = Path(__file__).resolve().parents[2]; CARDS = B / '_설계문서/카드'
toc, uses = [], {}
for n in range(1, 19):
    f = next(B.glob(f'AS-{n}부_*.md')); s = f.read_text(encoding='utf-8')
    title = re.search(r'^# (.+?) \^', s, re.M)[1]
    can = re.search(r'에서 할 수 있게 되는 일\n> ([^\n]+)', s)[1]
    toc += ['', f'### [[{f.stem}|{title}]]', '', '| 장 | 질문 | 끝나면 할 수 있는 일 |', '|---|---|---|']
    rows = re.findall(r'^\| \[\[[^\]]*\|(\d\d)장\]\] \| (.+?) \| (.+?) \|$', s[:s.index('\n## ')], re.M)
    if len(rows) != 4: raise SystemExit(f'{n}부의 장 표가 {len(rows)}줄이에요')
    toc += [f'| {{{{{c}}}}} | {q} | {d} |' for c, q, d in rows]
    for m in re.finditer(r'^## (\d\d)장\. .*?(?=^## \d\d장|\Z)', s, re.M | re.S):
        for l in re.findall(r'\*\*이 장의 실습\*\*:(.*)', m[0]):
            for i in re.findall(r'\|([A-L]0\d)\]\]|\{\{([A-L]0\d)\}\}', l): uses.setdefault(i[0] or i[1], []).append(m[1])
groups = dict(re.findall(r'^## 실습 ([A-L]) · (.+)$', (B / 'AS_실습_과제와_기록.md').read_text(encoding='utf-8'), re.M))
labs, judged, lost = ['| 묶음 | 과제와 관련 장 |', '|---|---|'], Counter(), []
for g, name in groups.items():
    cell = []
    for f in sorted(CARDS.glob(f'AS_{g}0?.md')):
        t = f.read_text(encoding='utf-8'); judged[re.search(r'^판정: *\*\*(.+?)\*\*', t, re.M)[1]] += 1
        if f.stem[3:] not in uses: lost.append(f.stem[3:])
        cell.append(f'{{{{{f.stem[3:]}}}}} {t.splitlines()[0]} ({", ".join("{{" + c + "}}" for c in uses.get(f.stem[3:], []))})')
    labs.append(f'| **{g}** {name} | ' + '<br>'.join(cell) + ' |')
if lost: raise SystemExit(f'어느 장에서도 가리키지 않는 과제: {lost}')
text = (Path(__file__).parent / 'AS_road.md').read_text(encoding='utf-8')
for k, v in dict(TOC='\n'.join(toc).strip(), LABS='\n'.join(labs), JUDGE=', '.join(f'{k} {v}개' for k, v in judged.items())).items(): text = text.replace(f'@@{k}@@', v)
(B / 'AS_학습_로드맵.md').write_text(text, encoding='utf-8'); print('로드맵', len(text), dict(judged))
