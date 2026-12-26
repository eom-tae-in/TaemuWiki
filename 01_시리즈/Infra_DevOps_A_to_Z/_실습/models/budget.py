"""50장: 오류 예산. 몇 번까지 틀려도 되나, 지금 속도면 언제 다 쓰나."""
import pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent))
from table import flush

#region budget
def budget(valid, goal):      # 틀려도 되는 요청의 수
    return round(valid * (1 - goal))
def bad(failed, slow, both):  # 둘 다인 것을 두 번 세지 않아요
    return failed + slow - both
def burn(ratio, goal):        # 예산을 몇 배로 빨리 쓰나
    return ratio / (1 - goal)
#endregion budget

if __name__ == '__main__':
    b, n = budget(100_000, 0.999), bad(40, 80, 15)
    print(f'30일 동안 유효한 요청 100,000번, 목표 99.9% → 예산 {b}번')
    print(f'실패 40 + 느림 80 - 둘 다 15 = 나쁜 요청 {n}번 → 예산을 {n - b}번 넘김'); print()
    rows = [('지금 실패율', '예산을 쓰는 빠르기', '30일치를 다 쓰는 때')]
    for r in (0.0005, 0.001, 0.006, 0.0144, 0.05, 1): x = burn(r, 0.999); h = 720 / x; rows.append((f'{r * 100:g}%', f'{x:.1f}배'.replace('.0배', '배'), f'{h / 24:.0f}일' if h >= 48 else f'{h:.0f}시간' if h >= 2 else f'{h * 60:.0f}분'))
    flush([list(r) for r in rows]); print()
    print('[빠르기와 창을 함께 보는 경보: 그동안 쓴 예산]')
    rows = [('보는 창', '빠르기', '그동안 쓴 예산', '할 일')]
    for h, x, do in ((1, 14.4, '깨워요'), (6, 6, '깨워요'), (72, 1, '낮에 볼 일로')): rows.append((f'{h}시간', f'{x:g}배', f'{h * x / 720 * 100:g}%', do))
    flush([list(r) for r in rows]); print()
    rows = [('목표', '30일에 멈춰도 되는 시간', '요청 100,000번에 틀려도 되는 수')]
    for g in (0.99, 0.999, 0.9995, 0.9999): rows.append((f'{g * 100:g}%', f'{720 * 60 * (1 - g):.0f}분', f'{budget(100_000, g):,}번'))
    flush([list(r) for r in rows])
