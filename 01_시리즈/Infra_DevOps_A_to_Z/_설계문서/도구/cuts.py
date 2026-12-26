"""본문에 실은 기록의 줄 범위가 표의 가운데서 끊기지 않았는지 봐요. 기록을 다시 만든 뒤에 돌려요."""
import re
from pathlib import Path
R = Path(__file__).resolve().parents[2]
for f in sorted(R.glob('IF-*부_*.md'), key=lambda p: int(re.search(r'IF-(\d+)', p.name)[1])):
    for m in re.finditer(r'^```text out=(\S+) lines=(\d+)-(\d+)', f.read_text(), re.M):
        L = (R / '_실습' / '기록' / f'{m[1]}.txt').read_text().splitlines(); a, b = int(m[2]), int(m[3]); w = []
        if not L[a - 1].strip(): w.append('첫 줄이 비었어요')
        if b < len(L) and L[b - 1].strip() and L[b].strip() and not L[b].startswith('['): w.append(f'뒤가 더 있어요: {L[b][:60]}')
        if w: print(f.name.split('_')[0], m[1], f'{a}-{b}', ' / '.join(w))
