"""원고에서 되풀이되는 손질을 해요. python3 tidy.py 2   (부 번호, 또는 노트 이름)
일곱 질문 표의 첫 칸을 굵게 쓰고, 인용 상자의 이어지는 계산 줄에 줄바꿈을 넣고, 굵은 글씨가 깨질 자리를 알려 줘요."""
import re, sys
from pathlib import Path
B = Path(__file__).resolve().parents[2]
Q = ['왜 필요한가', '푸는 문제', '안에서 하는 일', '없으면 생기는 일', '쓸 때와 안 쓸 때', '대안과 대가', '고장 나면']
plain = lambda l: l.startswith('> ') and not re.match(r'> (\[!|- |\||`|\d+\. |\s)', l)
for n in sys.argv[1:]:
    for p in B.glob(f'IF-{n}부_*.md' if n.isdigit() else f'{n}.md'):
        t = p.read_text(encoding='utf-8')
        for q in Q: t = re.sub(rf'^\| {q} \|', f'| **{q}** |', t, flags=re.M)
        out, fence = t.split('\n'), False
        for i, l in enumerate(out[:-1]):
            if '```' in l: fence = not fence; continue
            if fence:
                out[i] = l.replace('<br>', '') if l.startswith('>') else l; continue
            if plain(l) and plain(out[i + 1]) and re.search('[=÷×→]', l) and not l.endswith('<br>'): out[i] = l + '<br>'
        t = '\n'.join(out); p.write_text(t, encoding='utf-8')
        for m in re.finditer(r'\*\*[^*\n]+[^\w\s가-힣]\*\*[가-힣][^\n]{0,8}', re.sub(r'```.*?```', '', t, flags=re.S)): print(p.stem[:5], m[0])
