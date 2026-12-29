"""19장: 필요한 서버 수를 어림하고, 늦게 켜지는 서버가 줄을 얼마나 키우는지 계산해요.

모든 입력은 가정한 값이에요. 우리 부하 시험의 값으로 바꿔서 쓰세요.
"""
import math


def replicas(rate, seconds, slots, target=0.7):
    """초당 rate건이 seconds씩 자리를 쓰면 동시에 rate x seconds건이 있어요(리틀의 법칙)."""
    busy = rate * seconds
    return busy, math.ceil(busy / (slots * target))


def hpa(current, metric, target, tolerance=0.1):
    """HPA 문서의 식이에요. 차이가 10% 안이면 그대로 둬요."""
    ratio = metric / target
    return current if abs(ratio - 1) <= tolerance else math.ceil(current * ratio)


def surge(rate, per_replica, start, added, cold_seconds, minutes=30):
    """수요가 갑자기 뛰고 cold_seconds 뒤에 added대가 켜져요. (가장 긴 줄, 다 비는 초)예요."""
    queue, longest = 0.0, 0.0
    for t in range(minutes * 60):
        ready = start + (added if t >= cold_seconds else 0)
        queue = max(0.0, queue + rate - ready * per_replica)
        longest = max(longest, queue)
        if t >= cold_seconds and queue == 0:
            return longest, t
    return longest, None


if __name__ == "__main__":
    print("초당 요청 | 동시에 처리 중 | 필요한 서버(자리 8개, 70%만 채움)")
    for rate in (0.5, 4, 20):
        busy, n = replicas(rate, 2.0, 8)
        print(f"{rate:9} | {busy:14.0f} | {n}")

    print("HPA: 서버 3대, 서버마다 대기 요청 목표 4건")
    for metric in (4.3, 9, 1):
        print(f"  지금 평균 {metric:3}건 -> {hpa(3, metric, 4)}대")

    print("초당 3건에서 9건으로 뛸 때(서버 1대가 초당 4건, 처음 1대, 2대 추가):")
    for cold in (5, 136, 420):
        longest, empty = surge(9, 4, 1, 2, cold)
        print(f"  켜지는 데 {cold:3}초: 가장 긴 줄 {longest:5.0f}건, 줄이 빌 때까지 {empty}초")
