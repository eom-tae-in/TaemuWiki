"""16장: 가용 영역 하나가 사라져도 버티려면 앱을 몇 개 켜야 하나. 가장 바쁠 때 앱 6개가 필요하다고 봐요."""
import math, pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent)); from table import flush
NEED, POOL, BUDGET, SPARE = 6, 12, 144, 2             # 앱 하나의 DB 연결, 쓸 수 있는 연결, 배포할 때 더 켜지는 수
#region zones
def plan(zones):
    left_zones = max(1, zones - 1)            # 하나를 잃고 남은 곳이 모두 맡으려면
    each = math.ceil(NEED / left_zones)
    total = each * zones; left = total - each
    return each, total, left
#endregion zones
rows = [['영역 수', '영역마다', '모두', '하나를 잃으면', '평소에 노는 몫', 'DB 연결 예산 144개']]
for z in (1, 2, 3, 4):
    each, total, left = plan(z); use = (total + SPARE) * POOL
    rows.append([f'{z}곳', f'{each}개', f'{total}개', f'{left}개 남음' + ('' if left >= NEED else ', 멈춤'), f'{(total - NEED) / total:.0%}', f'{use}개 ' + ('들어가요' if use <= BUDGET else '넘쳐요')])
print(f'[가장 바쁠 때 앱 {NEED}개가 필요해요]'); flush(rows)
print(f'\n[2곳에 3개씩만 두면] 한 곳을 잃을 때 3개가 남아요. 필요한 것의 {3 / NEED:.0%}예요')
