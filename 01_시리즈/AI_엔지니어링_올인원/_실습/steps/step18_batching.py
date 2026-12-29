"""18장: 요청을 묶는 방법과 추측 디코딩, 메모리 대역폭을 작은 계산으로 비교해요.

한 단계에 요청마다 토큰 하나를 만든다고 쳐요. 실제 엔진의 시간이 아니에요.
"""
import random


def static(jobs, slots):
    """묶음이 다 끝나야 다음 묶음을 받아요. 요청마다 끝난 단계를 돌려줘요."""
    done, now = [], 0
    for i in range(0, len(jobs), slots):
        group = jobs[i:i + slots]
        done += [now + n for n in group]
        now += max(group)
    return done


def continuous(jobs, slots):
    """단계마다 빈자리에 새 요청을 넣어요."""
    waiting, running, done, now = list(enumerate(jobs)), {}, [0] * len(jobs), 0
    while waiting or running:
        while waiting and len(running) < slots:
            i, n = waiting.pop(0)
            running[i] = n
        now += 1
        for i in list(running):
            running[i] -= 1
            if running[i] == 0:
                done[i] = now
                del running[i]
    return done


def accepted(p, k):
    """초안 k개를 확률 p로 하나씩 받아들일 때, 한 번에 나아가는 토큰 수의 기댓값이에요."""
    return sum(p ** i for i in range(k + 1))


def simulate(p, k, rounds=100_000):
    rng, total = random.Random(7), 0
    for _ in range(rounds):
        n = 0
        while n < k and rng.random() < p:
            n += 1
        total += n + 1  # 틀린 자리나 마지막 다음 자리는 큰 모델이 하나를 채워요
    return total / rounds


def token_ms(weight_gb, bandwidth_gb_s):
    """토큰 하나마다 가중치를 한 번 다 읽을 때 걸리는 시간의 아래쪽 한계예요."""
    return weight_gb / bandwidth_gb_s * 1000


if __name__ == "__main__":
    jobs = [3, 20, 4, 5, 18, 3, 4, 6]
    for name, f in (("묶음이 끝날 때까지", static), ("단계마다 교체", continuous)):
        done = f(jobs, 2)
        busy = sum(jobs) / (2 * max(done))
        print(f"{name}: 마지막 {max(done)}단계, 평균 {sum(done) / len(done):.1f}단계, 자리 사용 {busy:.0%}")

    print("추측 디코딩, 초안 4개일 때 큰 모델 한 번에 나아가는 토큰:")
    for p in (0.9, 0.7, 0.3):
        print(f"  받아들일 확률 {p}: 식 {accepted(p, 4):.2f}, 모의 {simulate(p, 4):.2f}")

    print("가정한 대역폭 1,000 GB/s에서 토큰 하나의 시간(아래쪽 한계):")
    for name, gb in (("16비트 16 GB", 16), ("4비트  4 GB", 4)):
        ms = token_ms(gb, 1000)
        print(f"  {name}: {ms:.0f} ms, 요청 1개면 초당 {1000 / ms:.1f}토큰, 8개를 묶으면 {8000 / ms:.0f}토큰")
