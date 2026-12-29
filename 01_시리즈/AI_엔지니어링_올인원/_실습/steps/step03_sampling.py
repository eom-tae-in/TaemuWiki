"""3장: 작은 확률 분포에서 temperature와 top-p가 후보를 어떻게 바꾸는지 봐요."""
import math
import random
from collections import Counter

LOGITS = {"도서관": 3.0, "중앙공원": 2.0, "역앞": 1.0, "강변": -1.0}


def probabilities(logits, temperature=1.0):
    scaled = {t: x / temperature for t, x in logits.items()}
    top = max(scaled.values())
    e = {t: math.exp(x - top) for t, x in scaled.items()}
    total = sum(e.values())
    return {t: x / total for t, x in e.items()}


def top_p(probs, p):
    """확률이 큰 순서로 더해 p에 닿을 때까지만 남기고 다시 합을 1로 맞춰요."""
    kept, total = {}, 0.0
    for t, x in sorted(probs.items(), key=lambda kv: -kv[1]):
        kept[t] = x
        total += x
        if total >= p:
            break
    return {t: x / total for t, x in kept.items()}


def sample(probs, rng):
    return rng.choices(list(probs), weights=list(probs.values()))[0]


def show(name, probs):
    print(f"{name:22}", {t: round(x, 3) for t, x in probs.items()})


if __name__ == "__main__":
    base = probabilities(LOGITS)
    show("temperature 1.0", base)
    show("temperature 0.5", probabilities(LOGITS, 0.5))
    show("temperature 2.0", probabilities(LOGITS, 2.0))
    show("top-p 0.9", top_p(base, 0.9))
    print("greedy                ", max(base, key=base.get))

    for seed in (1, 1, 2):
        rng = random.Random(seed)
        print(f"seed {seed}:", [sample(base, rng) for _ in range(5)])

    # 재현성과 사실성은 다른 문제예요. 틀린 답에 확률이 몰려 있으면 늘 똑같이 틀려요.
    wrong = {"역앞": 4.0, "도서관": 2.0}
    always = Counter(max(wrong, key=wrong.get) for _ in range(100))
    print("틀린 분포에서 greedy 100번:", dict(always))
    rng = random.Random(0)
    p = probabilities(wrong)
    print("틀린 분포에서 뽑기 100번:  ", dict(Counter(sample(p, rng) for _ in range(100))))
