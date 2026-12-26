"""33장: HPA의 셈. 올림, 허용 범위, 최소와 최대까지만 흉내 내요. 준비 안 된 Pod와 빠진 지표의 보정은 넣지 않았어요."""
from math import ceil

#region hpa
def want(now, used, target, low=2, high=10, tolerance=0.1):
    ratio = used / target
    if abs(ratio - 1) <= tolerance: return now, '허용 범위 안이라 그대로'
    n = ceil(now * ratio)
    if n > high: return high, f'{n}개가 필요하지만 최대가 {high}개'
    if n < low: return low, f'{n}개면 되지만 최소가 {low}개'
    said = f'{now * ratio:.1f}'; return n, said + ('를' if said[-1] in '2459' else '을') + ' 올림'
#endregion hpa

if __name__ == '__main__':
    print('지금 Pod  평균 사용률  목표  원하는 Pod  까닭')
    for now, used in ((4, 78), (4, 70), (4, 72), (5, 62), (4, 300), (4, 20)):
        n, why = want(now, used, 65); print(f'{now}개       {used:>3}%         65%   {n}개{" " * (9 - len(str(n)))}{why}')
    print('\n요청을 바꾸면 같은 사용량도 사용률이 달라져요 (Pod 4개, 평균 195m, 목표 65%)')
    for req in (125, 250, 500):
        n, why = want(4, 195 / req * 100, 65); print(f'요청 {req}m: 사용률 {195 / req:.0%} → {n}개 ({why})')
