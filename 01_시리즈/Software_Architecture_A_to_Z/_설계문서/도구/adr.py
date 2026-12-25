"""SA_설계_결정문의 결정마다 빠진 칸이 없는지 봐요. 규칙은 _실습/models/57_adr.py와 같아요."""
import importlib.util
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('adr', ROOT / '_실습/models/57_adr.py')
rule = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rule)

NEED = ['상태', '결정', '맥락', '대안', '불리한 결과', '가장 불리한 이야기', '되돌리는 방법', '다시 볼 때', '증거', '담당']
text = (ROOT / 'SA_설계_결정문.md').read_text(encoding='utf-8').split('## 아직 결정하지 않은 것')[0]
wrong = 0
for body in re.split(r'^## (?=결정 \d)', text, flags=re.M)[1:]:
    title = re.sub(r' \^\S+$', '', body.split('\n')[0])
    bits = re.split(r'^\*\*([^*]+)\*\*(?=:|$)', body, flags=re.M)
    part = {bits[i]: bits[i + 1].lstrip(':').strip() for i in range(1, len(bits), 2)}
    bad = [f'{k} 칸이 비었어요' for k in NEED if len(part.get(k, '')) < 5]
    rows = [r for r in part.get('대안', '').split('\n') if r.startswith('| ') and not r.startswith('| 안 ')]
    bad += rule.problems(dict(no=title, status=part.get('상태', ''), replaces=[], owner=part.get('담당', ''), part={
        '대안': '\n'.join('- ' + r for r in rows), '불리한 결과': part.get('불리한 결과', ''), '재검토 조건': part.get('다시 볼 때', ''),
        '증거': '\n'.join(re.findall(r'`([^`]+)`', part.get('증거', '')))}), {})
    wrong += len(bad)
    print(title, '걸린 것 없음' if not bad else '')
    for b in bad: print('   ' + b)
raise SystemExit(1 if wrong else 0)
