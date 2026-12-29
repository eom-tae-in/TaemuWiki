"""1분마다 반납 수를 세는데, 기록이 늦게 도착해요. 얼마나 기다렸다 닫을지에 따라 빠지는 수와 늦어지는 시간을 견줘요. 도착 지연은 가정한 분포예요."""
import random

rnd = random.Random(43)
def delay():                                      # 90%는 2초 안, 9%는 1분 안, 1%는 지하에서 10분까지
    x = rnd.random(); return rnd.random() * 2 if x < .90 else rnd.uniform(2, 60) if x < .99 else rnd.uniform(60, 600)
rows = [(t, t + delay()) for t in (rnd.uniform(0, 3600) for _ in range(108_000))]      # 한 시간, 초당 30건

# #region window
def count(wait):
    """일어난 때로 1분 칸에 넣되, 칸이 끝나고 wait초가 지나면 닫아요."""
    inside = late = 0
    for happened, arrived in rows:
        closes = (happened // 60 + 1) * 60 + wait
        if arrived <= closes: inside += 1
        else: late += 1                           # 버리지 않고 따로 적어 보정해요
    return inside, late
# #endregion

if __name__ == '__main__':
    print('일어난 때로 센 진짜 수', f'{len(rows):,}건')
    print('기다리는 시간     칸에 들어감     늦어서 빠짐     숫자가 나오는 때')
    for wait, name in ((0, '기다리지 않음'), (10, '10초'), (60, '1분'), (600, '10분')):
        inside, late = count(wait); w = sum(2 if ord(c) > 0x10ff else 1 for c in name)
        print(f"{name}{' ' * (18 - w)}{inside:>8,}건      {late:>6,}건        칸이 끝나고 {name if wait else '바로'}{' 뒤' if wait else ''}")
    moved = sum(1 for h, r in rows if h // 60 != r // 60)
    print(f'\n도착한 때로 세면 합은 맞지만 {moved:,}건이 다른 1분에 들어가요')
