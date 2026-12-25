"""배포 기록 석 달 치로 '따로 떼야 할까?'의 증거를 세요. 기록 두 벌은 지어낸 거예요(40_deploys.csv)."""
import csv
from collections import defaultdict
from pathlib import Path

ALL = list(csv.DictReader(Path(__file__).with_name('40_deploys.csv').open(encoding='utf-8')))
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))

#region evidence
def evidence(deploys):
    """보상이 바뀐 배포에서만 세요."""
    mine = [d for d in deploys if '보상' in d['바뀐 모듈'].split('+')]
    alone = [d for d in mine if d['바뀐 모듈'] == '보상']
    held = [d for d in alone if int(d['기다린 날']) > 0]
    contract = [d for d in mine if d['계약이 바뀜'] == 'y']
    hurt = [d for d in mine if d['반납이 멈춘 분'] != '0']
    return dict(배포=len(mine), 보상만=len(alone), 기다림=len(held),
                계약=len(contract), 멈춤=len(hurt))
#endregion

groups = defaultdict(list)
for d in ALL: groups[d['때']].append(d)
got = {k: evidence(v) for k, v in groups.items()}
print(pad('물음', 42) + ''.join(pad(k, 16) for k in got).rstrip())
for key, ask in [('배포', '보상이 바뀐 배포'), ('보상만', '그중 보상만 바뀐 것'), ('기다림', '보상만 바뀌었는데 남 때문에 기다린 것'), ('계약', '대여와 약속을 함께 바꾼 것'), ('멈춤', '보상 때문에 반납이 멈춘 것')]:
    print(pad(ask, 42) + ''.join(pad(f'{g[key]}번', 16) for g in got.values()).rstrip())
