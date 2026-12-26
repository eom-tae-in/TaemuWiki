"""AS_설계_결정문의 결정마다 빠진 칸이 없고, 증거 파일이 있고, decisions.csv와 짝이 맞는지 봐요."""
import csv
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
NEED = ['상태', '결정', '맥락', '대안', '불리한 결과', '가장 불리한 이야기', '되돌리는 방법', '다시 볼 때', '증거', '담당']
table = {str(int(r['번호'][4:])): r for r in csv.DictReader((ROOT / '_실습/capstone/docs/decisions.csv').read_text(encoding='utf-8').splitlines())}
text = (ROOT / 'AS_설계_결정문.md').read_text(encoding='utf-8').split('## 아직 결정하지 않은 것')[0]
wrong, seen = [], []
for body in re.split(r'^## (?=결정 \d)', text, flags=re.M)[1:]:
    title = re.sub(r' \^\S+$', '', body.split('\n')[0])
    no = re.match(r'결정 (\d+)', title)[1]
    seen.append(no)
    bits = re.split(r'^\*\*([^*]+)\*\*(?=:|$)', body, flags=re.M)
    part = {bits[i]: bits[i + 1].lstrip(':').strip() for i in range(1, len(bits), 2)}
    wrong += [f'{title}: {k} 칸이 비었어요' for k in NEED if len(part.get(k, '')) < 5]
    rows = [r for r in part.get('대안', '').split('\n') if r.startswith('| ') and not r.startswith('| 안 ')]
    if len(rows) < 3: wrong.append(f'{title}: 대안이 {len(rows)}개뿐이에요')
    if not any(r.startswith('| **') for r in rows): wrong.append(f'{title}: 고른 안이 대안 표에 없어요')
    if not re.search(r'>|<|나갈 때', part.get('다시 볼 때', '')): wrong.append(f'{title}: 다시 볼 때에 잴 수 있는 조건이 없어요')
    files = re.findall(r'`([\w/-]+\.txt)`', part.get('증거', ''))
    if not files: wrong.append(f'{title}: 증거 파일이 없어요')
    wrong += [f'{title}: {f} 파일이 없어요' for f in files if not (ROOT / '_실습/기록' / f).exists()]
if seen != list(table): wrong.append(f'결정문 {seen}과 decisions.csv {list(table)}가 달라요')
for w in wrong: print(w)
raise SystemExit(1 if wrong else 0)
