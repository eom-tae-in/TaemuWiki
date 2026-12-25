"""책임표에서 빈칸과 엇갈린 칸을 찾아요. 표는 지어낸 보기예요(58_owners.csv)."""
import csv
from pathlib import Path

rows = list(csv.DictReader(Path(__file__).with_name('58_owners.csv').open(encoding='utf-8')))
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))

#region rules
def problems(r):
    out = []
    if not r['고치는 팀']: out.append('고칠 팀이 없어요')
    if not r['새벽에 깨는 팀']: out.append('고장 나도 깨는 팀이 없어요')
    elif r['새벽에 깨는 팀'] != r['고치는 팀']:
        out.append(f"{r['새벽에 깨는 팀']}이 깨는데 {r['고치는 팀']}만 고칠 수 있어요")
    waits = r['승인하는 팀'].split(';')
    if len(waits) > 1: out.append(f'{len(waits)}팀이 모두 승인해야 해요')
    return out
#endregion

for r in rows:
    for i, p in enumerate(problems(r) or ['-']): print(pad(r['맡을 것'] if i == 0 else '', 18) + p)
