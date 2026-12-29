# 오류 비율이 r일 때 한 달 예산은 언제 없어지고, 경보는 몇 분 만에 울릴까요
BUDGET, MONTH = 0.001, 30 * 24 * 60                     # 99.9% 목표, 30일을 분으로
# region model
PAGE = [(60, 14.4), (360, 6)]                           # (긴 창의 분, 넘으면 울릴 속도)
SLOW = [(3 * 1440, 1)]

def rings_after(r, rules):                              # 갑자기 r이 시작됐을 때 울리기까지
    waits = [speed * BUDGET / r * window                # 창 안의 평균이 문턱에 닿는 시간
             for window, speed in rules if r > speed * BUDGET]
    return min(waits, default=None)

def spent(r, minutes):                                  # 그때까지 쓴 한 달 예산의 비율
    return r / BUDGET * minutes / MONTH
# endregion
def human(m): return "안 울림" if m is None else f"{m*60:.0f}초" if m < 2 else f"{m:.0f}분" if m < 120 else f"{m/60:.1f}시간" if m < 2880 else f"{m/1440:.1f}일"
if __name__ == "__main__":
    print("나쁜 비율  소진 속도  한 달 치가 없어짐  깨우는 경보   아침 경보   깨울 때까지 쓴 예산")
    for r in (1.0, 0.10, 0.02, 0.01, 0.005, 0.0005):
        p, s = rings_after(r, PAGE), rings_after(r, SLOW)
        print(f"{r:8.2%}  {r/BUDGET:6.1f}배  {human(MONTH*BUDGET/r):>10}  {human(p):>10}  {human(s):>10}  {'-' if p is None else f'{spent(r, p):.1%}':>8}")
