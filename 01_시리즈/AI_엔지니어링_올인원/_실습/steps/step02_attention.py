"""2장: 토큰 네 개로 어텐션의 가중합을 직접 계산해요. 숫자는 설명용으로 정했어요."""
import math

TOKENS = ["가람역", "자전거", "두", "대"]
# 토큰마다 2차원 벡터예요. 실제 모델은 이 값을 학습으로 얻고 차원도 훨씬 커요.
Q = [(1, 0), (0, 1), (1, 1), (1, 1)]
K = [(1, 0), (0, 2), (1, 0), (0, 1)]
V = [(1, 0), (0, 1), (2, 2), (1, 1)]


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def softmax(xs):
    top = max(xs)
    e = [math.exp(x - top) for x in xs]  # 큰 값에서 넘치지 않게 최댓값을 빼요
    return [x / sum(e) for x in e]


def attention(i, masked=True):
    """i번째 위치의 (점수, 가중치, 가중합)이에요."""
    d = len(K[0])
    scores = [dot(Q[i], k) / math.sqrt(d) for k in K]
    if masked:  # 뒤에 오는 토큰은 볼 수 없어요
        scores = [s if j <= i else -math.inf for j, s in enumerate(scores)]
    weights = softmax(scores)
    out = [sum(w * v[c] for w, v in zip(weights, V)) for c in range(len(V[0]))]
    return scores, weights, out


def fmt(xs):
    return "[" + ", ".join(f"{x:.3f}" for x in xs) + "]"


if __name__ == "__main__":
    i = 2
    for masked in (True, False):
        s, w, o = attention(i, masked)
        print("마스크 있음" if masked else "마스크 없음")
        print("  점수  ", fmt(s))
        print("  가중치", fmt(w), "합", round(sum(w), 6))
        print("  가중합", fmt(o))

    logits = {"대": 3.0, "명": 1.0, "개": 0.5}
    probs = softmax(list(logits.values()))
    print("다음 토큰", {t: round(p, 3) for t, p in zip(logits, probs)})
