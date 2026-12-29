"""1장: '30분 뒤 몇 대 남을까?'는 조회가 아니라 예측이에요. 합성 데이터로 두 예측을 비교해요."""
import random


def make_history(days=21, seed=7):
    """30분 간격 재고예요. 출근 시간(8시)에 줄고 낮에 돌아오는 모양에 잡음을 더했어요."""
    rng, rows = random.Random(seed), []
    for day in range(days):
        for slot in range(48):
            hour = slot / 2
            usual = 3 if 8 <= hour < 10 else 6 if 7 <= hour < 8 or 10 <= hour < 12 else 12
            rows.append((day, slot, max(0, round(usual + rng.gauss(0, 1.5)))))
    return rows


def evaluate(rows, first_test_day=14):
    """앞의 14일로 배우고 뒤의 7일로 시험해요. 시간 순서를 섞지 않아요."""
    train = [r for r in rows if r[0] < first_test_day]
    usual = {}
    for slot in range(48):
        seen = [n for _, s, n in train if s == slot]
        usual[slot] = sum(seen) / len(seen)
    errors = {"지금 값이 그대로": [], "같은 시각의 평균": []}
    for now, later in zip(rows, rows[1:]):
        if now[0] >= first_test_day:
            errors["지금 값이 그대로"].append((later[1], abs(later[2] - now[2])))
            errors["같은 시각의 평균"].append((later[1], abs(later[2] - usual[later[1]])))
    return errors


def mae(items):
    return sum(e for _, e in items) / len(items)


if __name__ == "__main__":
    print("예측 방법        | 전체 MAE | 08:00 예측의 MAE")
    for name, items in evaluate(make_history()).items():
        rush = [x for x in items if x[0] == 16]  # 08:00의 값을 07:30에 예측해요
        print(f"{name} | {mae(items):8.2f} | {mae(rush):8.2f}")
