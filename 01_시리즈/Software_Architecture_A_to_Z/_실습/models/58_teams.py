"""같은 변경 열 건을 팀 나누는 방법 셋에 넣어, 변경 하나에 몇 팀이 모이는지 세요. 변경은 지어낸 거예요(58_changes.csv)."""
import csv
from itertools import product
from pathlib import Path

CHANGES = [(r['바꾼 일'], [tuple(p.split('/')) for p in r['손댄 곳'].split(';')])
           for r in csv.DictReader(Path(__file__).with_name('58_changes.csv').open(encoding='utf-8'))]
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))

#region teams
def by_skill(places):                 # 화면팀, 서버팀, DB팀
    return {layer for _, layer in places}

def by_business(places):              # 대여팀, 보상팀, 지도팀
    return {area for area, _ in places}

def with_platform(places):            # 업무 팀 셋 + 플랫폼팀
    areas = by_business(places)
    layers = by_skill(places)
    # 세 업무에 걸친 같은 일은 플랫폼팀이 맡아요
    if len(areas) == 3 and len(layers) == 1: return {'플랫폼'}
    return areas
#endregion

WAYS = [('기술로 나눔', by_skill), ('업무로 나눔', by_business), ('업무 + 플랫폼', with_platform)]
print(pad('바꾼 일', 24) + ''.join(pad(n, 15) for n, _ in WAYS).rstrip())
for name, places in CHANGES:
    print(pad(name, 24) + ''.join(pad(f'{len(f(places))}팀', 15) for _, f in WAYS).rstrip())
print(pad('한 팀이 끝낸 것', 24) + ''.join(pad(f'{sum(len(f(p)) == 1 for _, p in CHANGES)}건', 15) for _, f in WAYS).rstrip())

#region wait
def days(works, starts, asked):
    """팀마다 정한 요일에만 새 일을 시작해요. 걸린 근무일을 돌려줘요."""
    now = asked
    for work, start in zip(works, starts):
        now += (start - now) % 5      # 그 팀의 요일까지 기다림
        now += work
    return now - asked
#endregion
def average(works):
    all_ = [days(works, starts, asked) for asked in range(5) for starts in product(range(5), repeat=len(works))]
    return sum(all_) / len(all_), max(all_)

print()
print(pad('일은 모두 사흘 치', 24) + pad('평균', 15) + '가장 오래')
for name, works in [('한 팀이 끝까지', [3]), ('두 팀이 차례로', [1, 2]), ('세 팀이 차례로', [1, 1, 1])]:
    mean, worst = average(works); print(pad(name, 24) + pad(f'{mean:.0f}일', 15) + f'{worst}일')
