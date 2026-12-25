"""보상을 나누기 전과 뒤의 석 달을 같은 자 여섯 개로 재요. 기록은 지어낸 보기예요(59_log.csv, 59_backlog.csv)."""
import csv
from pathlib import Path
from statistics import median

HERE = Path(__file__).parent
LOG = list(csv.DictReader((HERE / '59_log.csv').open(encoding='utf-8')))
BACKLOG = {r['때']: [int(x) for x in r['주마다 가장 오래된 미처리(분)'].split()] for r in csv.DictReader((HERE / '59_backlog.csv').open(encoding='utf-8'))}
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))

#region rulers
def rulers(log, backlog):
    """값, 단위, 커질 때 좋은지(+1) 나쁜지(-1)."""
    count = lambda ok: sum(1 for r in log if ok(r))
    total = lambda name: sum(int(r[name]) for r in log)
    days = median(int(r['걸린 날']) for r in log)
    of = f'/{len(log)}'
    return {
        '배포한 횟수': (total('배포 수'), '번', +1),
        '두 모듈을 고친 변경': (count(lambda r: r['모듈 수'] == '2'), of, -1),
        '차례를 맞춘 배포': (count(lambda r: r['차례를 맞춤'] == 'y'), of, -1),
        '걸린 날(가운데)': (days, '일', -1),
        '반납이 멈춘 시간': (total('반납이 멈춘 분'), '분', -1),
        '가장 오래된 미처리': (max(backlog), '분', -1),
    }
#endregion

def part(when, only=None): return [r for r in LOG if r['때'] == when and (only is None or r['모듈 수'] == only)]
before, after = (rulers(part(w), BACKLOG[w]) for w in ('한 배포', '보상 분리'))
print(pad('같은 변경 열 건', 32) + pad('한 배포', 12) + '보상 분리')
for k in before:
    (a, unit, good), (b, _, _) = before[k], after[k]
    word = '같음' if a == b else '나아짐' if (b - a) * good > 0 else '나빠짐'
    print(pad(k, 32) + pad(f'{a:g}{unit}', 12) + pad(f'{b:g}{unit}', 12) + word)

print()
print(pad('걸린 날(가운데)을 나눠 보면', 32) + pad('한 배포', 12) + '보상 분리')
for name, only in (('한 모듈만 고친 변경', '1'), ('두 모듈을 고친 변경', '2')):
    print(pad(name, 32) + ''.join(pad(f"{median(int(r['걸린 날']) for r in part(w, only)):g}일", 12) for w in ('한 배포', '보상 분리')).rstrip())
