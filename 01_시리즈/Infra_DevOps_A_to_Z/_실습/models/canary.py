"""45장: 새 버전에 조금만 보냈을 때 문제를 볼 수 있나. 요청이 몇 번이어야 판단하나."""
import math, pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent))
from table import flush

#region miss
def miss(rate, n): return (1 - rate) ** n                        # 실패율이 rate인데 n번에 한 번도 안 걸릴 확률
def need(rate, sure=0.95): return math.ceil(math.log(1 - sure) / math.log(1 - rate))   # sure만큼의 확률로 한 번은 보려면
#endregion miss

#region judge
def judge(bad, n, old_bad, old_n, least=300, limit=0.01):
    if n < least: return '보류: 요청이 모자라요'        # 적어도 300번
    worse = bad / n - old_bad / old_n                   # 같은 때의 옛 버전과 견줘요
    if worse > limit: return f'중지: {worse * 100:.1f}%p 나빠요'
    return '다음 단계로'
#endregion judge

def show(rows):
    flush([[str(c) for c in r] for r in rows])

if __name__ == '__main__':
    rows = [('새 버전에 보내는 몫', '5분 동안의 요청', '진짜 실패율 5%를 놓칠 확률', '1%', '0.1%')]
    for w in (1, 5, 10, 50):
        n = 20 * 300 * w // 100; rows.append((f'{w}%', f'{n:,}번', *(f'{miss(r, n) * 100:.1f}%' for r in (.05, .01, .001))))
    print('[1초에 20번 오는 서비스]'); show(rows); print()
    print('95%의 확률로 한 번은 보려면, 실패율 ' + ', '.join(f'{r:g}% → {need(r / 100):,}번' for r in (5, 1, 0.1))); print()
    rows = [('새 버전', '옛 버전', '판단')]
    for b, n, bb, bn in ((2, 40, 0, 760), (3, 300, 5, 5700), (12, 300, 5, 5700), (12, 300, 500, 5700)):
        rows.append((f'{b}/{n}', f'{bb}/{bn:,}', judge(b, n, bb, bn)))
    show(rows)
