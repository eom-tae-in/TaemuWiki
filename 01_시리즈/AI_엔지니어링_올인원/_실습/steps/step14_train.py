"""14장: 표 하나짜리 언어 모델을 학습하며 손실, 기울기, 과적합을 봐요.

앞 글자를 보고 다음 글자를 맞히는 모델이에요. Transformer가 아니지만
'예측 -> 손실 -> 기울기 -> 갱신'의 순서는 같아요.
"""
import math
import random

TRAIN = ["한 대를 빌려요", "두 대를 빌려요", "세 대를 빌려요", "한 대를 반납해요"]
VALID = ["두 대를 반납해요", "네 대를 빌려요"]


def pairs(texts):
    return [(a, b) for t in texts for a, b in zip("^" + t, t + "$")]


def softmax(xs):
    top = max(xs)
    e = [math.exp(x - top) for x in xs]
    return [x / sum(e) for x in e]


def loss(w, data, ids):
    """정답 글자에 준 확률의 -log 평균이에요. 작을수록 좋아요."""
    return -sum(math.log(softmax(w[ids[a]])[ids[b]]) for a, b in data) / len(data)


def train(steps, lr=1.0):
    chars = sorted({c for t in TRAIN + VALID for c in t} | {"^", "$"})
    ids = {c: i for i, c in enumerate(chars)}
    rng = random.Random(0)
    w = [[rng.gauss(0, 0.01) for _ in chars] for _ in chars]
    train_set, valid_set = pairs(TRAIN), pairs(VALID)
    history = []
    for step in range(steps + 1):
        if step in (0, 1, 10, 50, 200, 1000, 10000):
            history.append((step, loss(w, train_set, ids), loss(w, valid_set, ids)))
        grad = [[0.0] * len(chars) for _ in chars]
        for a, b in train_set:
            p = softmax(w[ids[a]])
            for j in range(len(chars)):  # 기울기 = 예측한 확률 - 정답(1 또는 0)
                grad[ids[a]][j] += (p[j] - (j == ids[b])) / len(train_set)
        for row, g in zip(w, grad):
            for j in range(len(chars)):
                row[j] -= lr * g[j]
    return history, len(chars)


def lora_params(d_out, d_in, r):
    return d_out * r + r * d_in


if __name__ == "__main__":
    history, vocab = train(10_000)
    print(f"글자 종류 {vocab}개, 균등하게 찍을 때 손실 {math.log(vocab):.3f}")
    print(" 단계 | 학습 손실 | 검증 손실")
    for step, a, b in history:
        print(f"{step:5} | {a:9.3f} | {b:9.3f}")
    full, small = 2048 * 2048, lora_params(2048, 2048, 8)
    print(f"2048x2048 행렬: 전체 {full:,}개, LoRA(r=8) {small:,}개, {full / small:.0f}분의 1")
