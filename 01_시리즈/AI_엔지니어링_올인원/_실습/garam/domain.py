"""업무 규칙이에요. 네트워크도 모델도 모르는 순수한 함수만 둬요."""
from datetime import datetime

MAX_AGE_SECONDS = 120


class InputError(ValueError):
    """사용자나 모델이 준 값이 규칙에 맞지 않아요."""


class Unavailable(RuntimeError):
    """조회 자체가 실패했어요. '결과 없음'과 달라요."""


def overage_fee(ride_minutes, pass_minutes, unit_minutes, unit_fee_krw):
    """초과한 시간을 단위로 올림해 요금을 계산해요. (구간 수, 원)을 돌려줘요."""
    if type(ride_minutes) is not int or ride_minutes < 0:
        raise InputError("이용 시간은 0 이상의 정수 분이어야 해요")
    over = max(0, ride_minutes - pass_minutes)
    units = (over + unit_minutes - 1) // unit_minutes  # 올림 나눗셈
    return units, units * unit_fee_krw


def age_seconds(observed_at, now):
    """관측 후 지난 시간(초)이에요. 결측값이면 None이에요."""
    if not observed_at:
        return None
    return (now - datetime.fromisoformat(observed_at)).total_seconds()


def is_fresh(observed_at, now, max_age=MAX_AGE_SECONDS):
    """0초 이상 max_age초 이하만 믿어요. 미래 시각과 결측값은 믿지 않아요."""
    age = age_seconds(observed_at, now)
    return age is not None and 0 <= age <= max_age


def pick_station(rows, now, max_walk_m, min_bikes):
    """조건에 맞는 대여소 중 가장 가까운 하나를 골라요. 없으면 None이에요."""
    ok = [
        r for r in rows
        if r["walk_m"] <= max_walk_m
        and type(r["bikes"]) is int and r["bikes"] >= min_bikes
        and is_fresh(r["observed_at"], now)
    ]
    return min(ok, key=lambda r: (r["walk_m"], r["id"]), default=None)


def valid_policy(policies, region, at):
    """그 지역에서 그 시각에 유효한 정책 하나를 찾아요."""
    def covers(p):
        start, end = p["valid_from"], p["valid_to"]
        return (start is None or datetime.fromisoformat(start) <= at) and (
            end is None or at < datetime.fromisoformat(end))

    found = [p for p in policies if p["region"] == region and covers(p)]
    if len(found) > 1:
        raise Unavailable(f"유효한 정책이 {len(found)}개예요. 사람이 확인해야 해요")
    return found[0] if found else None


def freshness(rows, now, max_walk_m):
    """걸어갈 수 있는 곳 중 최근 값이 있는 곳과 없는 곳의 수예요."""
    near = [r for r in rows if r["walk_m"] <= max_walk_m]
    fresh = sum(is_fresh(r["observed_at"], now) for r in near)
    return fresh, len(near) - fresh
