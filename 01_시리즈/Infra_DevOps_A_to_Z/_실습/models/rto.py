"""55장: 시각 넷으로 잃은 구간과 멈춘 시간을 셈하고 목표와 견줘요."""
import pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent))
from table import flush

#region rto
def minutes(t): h, m = map(int, t.split(':')); return h * 60 + m
def measure(good, broke, up, open_):          # 믿을 수 있는 마지막 때, 사고, 서버 켜짐, 업무 다시 시작
    return {'잃은 구간': minutes(broke) - minutes(good), '서버가 켜지기까지': minutes(up) - minutes(broke), '업무를 다시 하기까지': minutes(open_) - minutes(broke)}
#endregion rto

if __name__ == '__main__':
    got = measure('10:02', '10:05', '10:12', '10:18'); goal = {'잃은 구간': ('RPO', 1), '업무를 다시 하기까지': ('RTO', 15)}
    rows = [('잰 것', '걸린 시간', '목표', '판정')]
    for k, v in got.items():
        n, g = goal.get(k, ('-', None)); rows.append((k, f'{v}분', f'{n} {g}분' if g else '-', '-' if g is None else f'{v - g}분 넘김' if v > g else f'{g - v}분 남김'))
    flush([list(r) for r in rows])
