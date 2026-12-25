"""결정문에 적은 재검토 조건을 석 달 치 배포 기록에 넣어 봐요. 기록 두 벌은 지어낸 거예요(40_deploys.csv)."""
import importlib.util
import operator
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
def load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / f'{name}.py'); m = importlib.util.module_from_spec(spec)
    import contextlib, io
    with contextlib.redirect_stdout(io.StringIO()): spec.loader.exec_module(m)
    return m
adr, seen = load('57_adr'), load('40_evidence')
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))
OPS = {'>=': operator.ge, '<=': operator.le, '>': operator.gt, '<': operator.lt}

#region revisit
def conditions(doc):
    """'- 보상만 배포 >= 6' 같은 줄을 (지표, 견줌, 숫자)로 읽어요."""
    lines = doc['part']['재검토 조건'].split('\n')
    return [m.groups() for m in
            (re.match(r'- (.+?) *(>=|<=|>|<) *(\d+)', s) for s in lines) if m]
#endregion

doc = adr.read(next((HERE.parent / 'adr/좋은').glob('ADR-002*')))
print(f"{doc['no']}의 재검토 조건을 두 기간에 넣어 봤어요")
for when, g in seen.got.items():
    facts = {'보상만 배포': g['보상만'], '기다린 배포': g['기다림'], '반납이 멈춘 횟수': g['멈춤']}
    met = 0
    print(f'[{when}]')
    for what, op, limit in conditions(doc):
        hit = OPS[op](facts[what], int(limit)); met += hit
        print(f"  {pad(what, 20)}{pad(f'{facts[what]}번', 8)}{pad(f'{op} {limit}', 8)}{'넘음' if hit else '-'}")
    print(f"  → {'결정을 다시 봐요' if met else '그대로 둬요'}")
