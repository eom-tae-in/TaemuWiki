"""통합 프로젝트의 표 파일(csv)을 부록의 마크다운 표로 옮기고, 옮긴 것이 지금도 같은지 봐요.
  python3 _설계문서/도구/tables.py         부록에 있는 표가 csv와 다르면 고쳐 써요
  python3 _설계문서/도구/tables.py check   고치지 않고 다른 것만 알려 줘요
부록에는 '| … |' 표의 머리줄이 여기 적힌 것과 같으면 그 표를 csv에서 다시 만들어요."""
import csv
import re
import sys
from pathlib import Path

B = Path(__file__).resolve().parents[2]
D = B / '_실습/capstone/docs'

def rows(name): return list(csv.DictReader((D / name).read_text(encoding='utf-8').splitlines()))
def door(r): return f"`{r['방법']} {r['길']}`"

TABLES = [
    ('AS_권한_행렬', '| 하려는 일 | 부르는 문 | 조건과 정할 사람 |', lambda: [(r['동작'], door(r), r['조건과 정할 사람']) for r in rows('matrix.csv')]),
    ('AS_설계_문서', '| 번호 | 위협 | 들어오는 곳 | 막는 것 | 확인한 시험 | 남는 위험 |', lambda: [(r['번호'], r['위협'], r['들어오는 곳'], r['막는 것'], r['확인하는 시험'], r['남는 위험']) for r in rows('threats.csv')]),
    ('AS_API_계약', '| 앱 | 종류 | 로그인 | 청할 수 있는 범위 | 돌아올 주소 |', lambda: [(f"`{r['이름']}`<br>{r['누가 쓰나']}", r['종류'], r['로그인'], r['청할 수 있는 범위'], r['돌아올 주소']) for r in rows('clients.csv')]),
    ('AS_설계_문서', '| 앱 | 토큰을 두는 곳 | 갱신 | 끊는 법 |', lambda: [(f"`{r['이름']}`", r['토큰을 두는 곳'], r['갱신'], r['끊는 법']) for r in rows('clients.csv')]),
    ('AS_운영_안내서', '| 증상 | 첫 확인 | 먼저 할 것과 하지 말 것 | 다시 여는 조건 | 담당 |', lambda: [(r['증상'], r['첫 확인'], r['먼저 할 것과 하지 말 것'], r['다시 여는 조건'], r['담당']) for r in rows('runbook.csv')]),
]

def main():
    wrong = 0
    for note, head, make in TABLES:
        f = B / (note + '.md')
        if not f.exists(): continue
        text = f.read_text(encoding='utf-8')
        if text.count(head) != 1: raise SystemExit(f'{note}: 이 머리줄이 {text.count(head)}번 있어요: {head}')
        table = '\n'.join([head, '|' + '---|' * (head.count('|') - 1)] + ['| ' + ' | '.join(c.replace('|', '\\|') for c in r) + ' |' for r in make()])
        new = re.sub(re.escape(head) + r'(\n\|[^\n]*)*', lambda m: table, text)
        if new != text:
            wrong += 1
            print(('다름 ' if 'check' in sys.argv else '표를 옮김 ') + note + ': ' + head)
            if 'check' not in sys.argv: f.write_text(new, encoding='utf-8')
    flows = (D / 'flows.md').read_text(encoding='utf-8')
    design = B / 'AS_설계_문서.md'
    if design.exists():
        for g in re.findall(r'```mermaid\n(.*?)```', flows, re.S):
            if g not in design.read_text(encoding='utf-8'): wrong += 1; print('순서도가 flows.md와 달라요:', g.split('\n')[1].strip())
    if 'check' in sys.argv and wrong: sys.exit(1)

if __name__ == '__main__': main()
