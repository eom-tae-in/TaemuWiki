"""서버를 자동으로 늘릴 때의 시간과 연결 수를 계산해요. 쿠버네티스의 공식(HPA)과 기본값을 옮긴 모델이고, 클러스터를 돌린 결과가 아니에요."""
from math import ceil, floor

# #region hpa
def want(pods, usage, target):              # HPA의 공식
    ratio = usage / target
    if abs(ratio - 1) <= 0.1: return pods   # 10% 안쪽은 못 본 척해요
    return ceil(pods * ratio)
# #endregion

EACH, TARGET, START, CHECK = 50, 0.5, 40, 15         # 한 대가 초당 50건, 목표 50%, 켜지는 데 40초, 15초마다 봄

def run(title, least, most=40):
    ready, coming, line, lost, asked = least, [], 0, 0, 0
    print(f"[{title}]\n   시각  초당 요청  받는 서버  켜지는 중  줄 선 요청  돌려보냄")
    for t in range(0, 181):
        ready += sum(n for at, n in coming if at == t); coming = [(at, n) for at, n in coming if at > t]
        need = 600 if 15 <= t < 105 else 60          # 행사가 끝난 90초
        asked += need; line += need
        done = min(line, ready * EACH); line -= done
        over = max(0, line - 1000); line -= over; lost += over          # 줄은 1,000명까지
        if t % CHECK == 0:
            usage = min(1.0, need / (ready * EACH) if line == 0 else 1.0)
            pods = ready + sum(n for _, n in coming)
            goal = min(most, want(ready, usage, TARGET))                 # 켜지는 중인 서버는 0%로 세니 분자는 그대로예요
            goal = min(goal, pods + max(4, pods))    # 15초에 네 대나 두 배 가운데 큰 쪽까지
            if goal > pods: coming.append((t + START, goal - pods))
            if t % 15 == 0 and t <= 135: print(f"  {t:3}초  {need:7}  {ready:8}  {sum(n for _, n in coming):8}  {line:9,}  {lost:8,}")
    print(f"  모두 {asked:,}건 가운데 {lost:,}건을 돌려보냄 ({lost / asked:.0%})")

run("평소대로 3대에서 자동으로", 3)
run("행사 전에 미리 14대로", 14)

# #region rolling
def rolling(pods, surge, down, ready_in, leave_in):
    """새 서버가 준비되면 옛 서버를 하나씩 내보내요. 나가는 서버도 연결을 쥐고 있어요."""
    old, new, coming, leaving, most, t = pods, 0, [], [], pods, 0
    while old or coming or leaving:
        new += sum(1 for at in coming if at <= t); coming = [at for at in coming if at > t]
        leaving = [at for at in leaving if at > t]
        while old and old + new > pods - down: old -= 1; leaving += [t + leave_in] if leave_in else []
        while old + new + len(coming) < pods + surge and new + len(coming) < pods: coming.append(t + ready_in)
        most = max(most, old + new + len(coming) + len(leaving)); t += 1
    return most
# #endregion

POOL, ROOM = 12, 200 - 32 - 24                        # 06장에서 정한 풀과, 대여 서비스가 쓸 수 있는 DB 연결 144개
print("\n[배포하는 동안 연결을 쥔 서버. 10대, 두 대씩 더 켜며 교체, 풀 12개]")
print("  켜지는 데  나가는 데   한꺼번에   DB 연결  (쓸 수 있는 것 144)")
for r, l in ((40, 0), (40, 30), (40, 60), (10, 60)):
    m = rolling(10, 2, 0, r, l); print(f"  {r:5}초  {l:6}초  {m:7}대  {m * POOL:6}개  {'넘침' if m * POOL > ROOM else '맞음'}")
m = rolling(10, 2, 0, 40, 60); print(f"  나가는 서버까지 {m}대가 쥔다면 한 대의 풀은 {ROOM} ÷ {m} = {floor(ROOM / m)}개")

print("\n[구역 셋에 나눠 두고 하나를 잃어도 10대가 남으려면]")
for z in (2, 3): each = ceil(10 / (z - 1)); print(f"  구역 {z}곳: 한 곳에 {each}대씩 {each * z}대. 평소에는 {each * z - 10}대가 놀아요")
