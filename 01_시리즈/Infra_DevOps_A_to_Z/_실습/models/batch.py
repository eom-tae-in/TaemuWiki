"""59장: 바꾼 것을 모아서 내면 무엇이 커지나. 바꾼 것 하나가 사고를 낼 확률을 2%로 놓고 셈해요. 서로 상관없다고 봐요."""
import math, pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent)); from table import flush
#region batch
def ship(n, p=0.02, total=100):                    # 바꾼 것 100개를 n개씩 묶어서 내요
    times = total // n
    fail = 1 - (1 - p) ** n                        # 한 번 낼 때 사고가 날 확률
    return times, fail, times * fail, n, math.ceil(math.log2(n)) if n > 1 else 0
#endregion batch
if __name__ == '__main__':
    flush([['한 번에', '내는 횟수', '한 번에 사고 날 확률', '사고 (평균)', '의심할 것', '반씩 갈라 찾으면']] + [[f'{n}개', f'{t}번', f'{f:.0%}', f'{e:.1f}번', f'{s}개', f'{h}번 확인'] for n in (1, 5, 25, 100) for t, f, e, s, h in [ship(n)]])
