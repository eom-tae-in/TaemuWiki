"""Mermaid 그림의 읽기 검사. C4 모델의 점검표에서 기계가 볼 수 있는 네 가지만 골랐어요. 그림이 맞는지는 모르고, 읽을 수 있는지만 봐요."""
import re
from pathlib import Path

DIR = Path(__file__).parent.parent / 'drawings'
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))

#region check
def check(text):
    boxes = re.findall(r'\w+\["([^"]*)"\]', text)
    arrows = re.findall(r'-->(\|[^|]+\|)?', text)
    return {
        '제목이 있나': 'title:' in text,
        '화살표의 뜻을 적었나': '%% 화살표:' in text,
        '모든 상자에 하는 일이 있나': all('<br/>' in b for b in boxes),
        '모든 화살표에 말이 있나': all(arrows),
    }
#endregion

names = ['from-memory', 'pretty', 'checked']
got = {n: check((DIR / f'{n}.mmd').read_text(encoding='utf-8')) for n in names}
print(pad('물음', 30) + ''.join(pad(n, 14) for n in names).rstrip())
for ask in got[names[0]]:
    print(pad(ask, 30) + ''.join(pad('예' if got[n][ask] else '아니요', 14) for n in names).rstrip())
